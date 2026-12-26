"""A single, foreground, touchpad PhoneMouse session over TLS."""
import argparse
import base64
from dataclasses import dataclass
import hmac
import ipaddress
import json
import os
import secrets
import socket
import ssl
import tempfile
import textwrap
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path
from threading import Event

from native import EDIT_KEYS, Mouse, SHORTCUTS, install_stop_hotkey

PORT = 5050
MAX_LINE = 512
MAX_EDIT_LINE = 1600
PAIR_SECONDS = 300
MAX_ATTEMPTS = 5
PRIVATE = tuple(ipaddress.IPv4Network(x) for x in
                ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16"))


def local_address(value):
    ip = ipaddress.IPv4Address(value)
    if ip.is_loopback or any(ip in network for network in PRIVATE):
        return str(ip)
    raise ValueError("Use a private IPv4 address or 127.0.0.1")


def private_addresses():
    candidates = []
    for _, _, _, _, addr in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
        ip = ipaddress.IPv4Address(addr[0])
        if any(ip in network for network in PRIVATE) and str(ip) not in candidates:
            candidates.append(str(ip))
    return candidates


def choose_address():
    candidates = private_addresses()
    print("Choose the Wi-Fi IPv4 address for your trusted private network.")
    for index, address in enumerate(candidates, 1):
        print(f"  {index}. {address}")
    print("If unsure, use ipconfig and look under Wireless LAN adapter Wi-Fi.")
    choice = input("Enter list number or type the IPv4 address (Enter cancels): ").strip()
    if not choice:
        raise SystemExit(0)
    if choice.isdigit() and 1 <= int(choice) <= len(candidates):
        return candidates[int(choice) - 1]
    return local_address(choice)


def tls_material(directory, host):
    from cryptography import x509
    from cryptography.hazmat.primitives import hashes, serialization
    from cryptography.hazmat.primitives.asymmetric import ec
    from cryptography.x509.oid import NameOID

    key = ec.generate_private_key(ec.SECP256R1())
    name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "PhoneMouse")])
    now = datetime.now(timezone.utc)
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
            .public_key(key.public_key()).serial_number(x509.random_serial_number())
            .not_valid_before(now - timedelta(minutes=5))
            .not_valid_after(now + timedelta(days=1))
            .add_extension(x509.SubjectAlternativeName([x509.IPAddress(ipaddress.ip_address(host))]),
                           critical=False)
            .sign(key, hashes.SHA256()))
    cert_path, key_path = Path(directory) / "cert.pem", Path(directory) / "key.pem"
    password = secrets.token_bytes(32).hex().encode("ascii")
    cert_path.write_bytes(cert.public_bytes(serialization.Encoding.PEM))
    key_path.write_bytes(key.private_bytes(
        serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8,
        serialization.BestAvailableEncryption(password)))
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.minimum_version = ssl.TLSVersion.TLSv1_2
    ctx.load_cert_chain(cert_path, key_path, password=password)
    # 120-bit certificate pin, checked on the phone before sending the secret.
    return ctx, base64.b32encode(cert.fingerprint(hashes.SHA256())[:15]).decode("ascii")


def new_session(host):
    with tempfile.TemporaryDirectory(prefix="phonemouse-") as directory:
        context, pin = tls_material(directory, host)
    return context, pin, base64.b32encode(secrets.token_bytes(5)).decode("ascii")


def unique_keys(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate field")
        result[key] = value
    return result


class Frames:
    def __init__(self, conn, stop):
        self.conn, self.stop, self.buffer = conn, stop, b""

    def read(self, seconds=4, maximum=MAX_LINE):
        deadline = time.monotonic() + seconds
        while b"\n" not in self.buffer:
            remaining = deadline - time.monotonic()
            if self.stop.is_set() or remaining <= 0:
                raise TimeoutError("Frame deadline")
            if len(self.buffer) > maximum:
                raise ValueError("Frame size")
            self.conn.settimeout(min(remaining, 0.25))
            try:
                chunk = self.conn.recv(1024)
            except socket.timeout:
                continue
            if not chunk:
                raise EOFError()
            self.buffer += chunk
        line, self.buffer = self.buffer.split(b"\n", 1)
        if not line or len(line) > maximum:
            raise ValueError("Frame size")
        value = json.loads(line.decode("utf-8"), object_pairs_hook=unique_keys)
        if type(value) is not dict:
            raise ValueError("Expected object")
        return value


def authenticated(frame, token):
    return (set(frame) == {"type", "token"} and frame["type"] == "auth"
            and type(frame["token"]) is str
            and hmac.compare_digest(frame["token"].encode(), token.encode()))


@dataclass(frozen=True, repr=False)
class TextInput:
    value: str


@dataclass(frozen=True)
class Edit:
    name: str


class WindowGuard:
    """Pin the foreground window while the phone's keyboard panel is open."""
    def __init__(self, foreground):
        self.foreground = foreground
        self.opened = False
        self.target = None
        self.paused = False

    def check(self):
        if not self.opened:
            raise ValueError("Open the keyboard first")
        if not self.target or self.paused or self.foreground() != self.target:
            self.paused = True
        return not self.paused

    def control(self, name):
        if name == "close":
            self.opened, self.target, self.paused = False, None, False
            return True
        if name == "open" and not self.opened:
            self.opened = True
            self.target = self.foreground()
        elif name == "resume" and self.opened:
            self.paused = False
        else:
            raise ValueError("Invalid keyboard transition")
        return self.check()


def decode_text(data, units=96):
    if type(data) is not str or not 1 <= len(data) <= units * 4:
        raise ValueError("Invalid text size")
    value = base64.b64decode(data, validate=True).decode("utf-8")
    if not 1 <= len(value.encode("utf-16-le")) // 2 <= units:
        raise ValueError("Invalid character count")
    if any(ord(ch) < 32 or 127 <= ord(ch) <= 159 or ord(ch) in (0x2028, 0x2029) for ch in value):
        raise ValueError("Control characters are not text")
    return TextInput(value)


def parse_command(frame, last, editor=False):
    seq = frame.get("seq")
    if type(seq) is not int or not last < seq < 2**63:
        raise ValueError("Invalid sequence")
    if frame.get("type") == "ping" and set(frame) == {"type", "seq"}:
        return seq, None
    if frame.get("type") == "text" and set(frame) == {"type", "seq", "data"}:
        return seq, decode_text(frame["data"], 384 if editor else 96)
    if editor and frame.get("type") == "edit" and set(frame) == {"type", "seq", "name"}:
        name = frame["name"]
        if type(name) is str and (name in EDIT_KEYS or name in ("open", "resume", "close")):
            return seq, Edit(name)
        raise ValueError("Unsupported edit")
    if frame.get("type") == "action" and set(frame) == {"type", "seq", "name"}:
        name = frame["name"]
        if type(name) is str and (name in ("left", "right", "down", "up", "enter") or name in SHORTCUTS):
            return seq, name
        raise ValueError("Invalid action")
    if frame.get("type") == "scroll" and set(frame) == {"type", "seq", "steps"}:
        steps = frame["steps"]
        if type(steps) is int and 1 <= abs(steps) <= 6:
            return seq, steps
        raise ValueError("Invalid scroll")
    if frame.get("type") != "move" or set(frame) != {"type", "seq", "dx", "dy"}:
        raise ValueError("Unknown command")
    dx, dy = frame["dx"], frame["dy"]
    if type(dx) is not int or type(dy) is not int or max(abs(dx), abs(dy)) > 200:
        raise ValueError("Invalid movement")
    return seq, (dx, dy)


class RateLimit:
    def __init__(self, burst=24., rate=120.):
        self.burst, self.rate = burst, rate
        self.allowance = burst
        self.previous = time.monotonic()

    def take(self, amount=1):
        now = time.monotonic()
        self.allowance = min(self.burst, self.allowance + (now - self.previous) * self.rate)
        self.previous = now
        if self.allowance < amount:
            raise ValueError("Rate limit")
        self.allowance -= amount


def handle(conn, token, move, stop, paired, deadline, action=None, type_text=None, foreground=None,
           notify=None):
    frames = Frames(conn, stop)
    auth = frames.read(min(4, deadline - time.monotonic()))
    protocol = auth.get("protocol")
    upgraded = protocol in ("pad3", "pad4", "pad5")
    typing = protocol == "pad5" and type_text is not None and foreground is not None
    guard = WindowGuard(foreground) if typing else None
    if upgraded:
        del auth["protocol"]
    if stop.is_set() or time.monotonic() >= deadline or not authenticated(auth, token):
        raise ValueError("Authorization failed")
    paired.set()
    status = ("kbd5" if typing else protocol) if upgraded else "ok"
    conn.sendall((json.dumps({"status": status}, separators=(",", ":")) + "\n").encode("ascii"))
    if notify:
        notify("connected")
    else:
        print("Connected. PhoneMouse 0.6 is ready.", flush=True)
    last, limit = 0, RateLimit()
    discrete = RateLimit(12., 18.)
    characters = RateLimit(512., 192.)
    dragging = False
    try:
        while not stop.is_set():
            frame = frames.read(maximum=MAX_EDIT_LINE if typing else MAX_LINE)
            limit.take()
            last, command = parse_command(frame, last, typing)
            if stop.is_set():
                return
            if command is None:
                if guard and guard.opened and not guard.check():
                    conn.sendall(b'{"status":"paused"}\n')
                else:
                    conn.sendall(b'{"status":"pong"}\n')
            elif guard and guard.opened and not isinstance(command, (Edit, TextInput)):
                raise ValueError("Close the keyboard before using touchpad controls")
            elif isinstance(command, tuple):
                move(*command)
            elif not upgraded or action is None:
                raise ValueError("Missing input adapter")
            elif command == "up":
                if dragging:
                    action("up")
                    dragging = False
            elif dragging:
                raise ValueError("Only movement and release are valid during drag")
            elif isinstance(command, (Edit, TextInput)):
                if guard is None:
                    raise ValueError("Typing is disabled")
                if isinstance(command, TextInput):
                    characters.take(len(command.value))
                    ok = guard.check()
                    if ok:
                        ok = type_text(command.value) is not False
                else:
                    discrete.take()
                    if command.name in EDIT_KEYS:
                        ok = guard.check() and action(command.name) is not False
                    else:
                        ok = guard.control(command.name)
                if not ok:
                    guard.paused = True
                conn.sendall(b'{"status":"applied"}\n' if ok else b'{"status":"paused"}\n')
            else:
                if command == "enter":
                    raise ValueError("Enter requires a guarded edit")
                if isinstance(command, str):
                    discrete.take()
                dragging = command == "down"
                action(command)
    finally:
        if dragging:
            action("up")


def serve(host, stop, move, action, type_text=None, foreground=None, notify=None):
    context, pin, token = new_session(host)
    paired = Event()
    with socket.socket() as server:
        if hasattr(socket, "SO_EXCLUSIVEADDRUSE"):
            server.setsockopt(socket.SOL_SOCKET, socket.SO_EXCLUSIVEADDRUSE, 1)
        server.bind((host, PORT))
        server.listen(1)
        server.settimeout(0.25)
        deadline = time.monotonic() + PAIR_SECONDS
        if notify:
            notify("waiting", host, pin + token, deadline)
        else:
            print(f"\nLaptop IPv4    {host}  (TCP {PORT})")
            print("Pairing allows mouse gestures and Copy, Paste, Delete and Backspace.")
            print("PhoneMouse 0.6 keyboard enabled. Focus a document before tapping Keyboard." if type_text else
                  "Mobile typing disabled for this session.")
            print("Pairing code   " + " ".join(textwrap.wrap(pin + token, 4)))
            print("Keep this code private. It expires in 5 minutes or after one session.")
            print("Waiting for your phone. Ctrl+C in this window stops the receiver.", flush=True)
        attempts = 0
        while not stop.is_set() and attempts < MAX_ATTEMPTS and time.monotonic() < deadline:
            try:
                raw, address = server.accept()
            except socket.timeout:
                continue
            try:
                with raw:
                    local_address(address[0])
                    raw.settimeout(4)
                    with context.wrap_socket(raw, server_side=True) as conn:
                        conn.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
                        handle(conn, token, move, stop, paired, deadline, action, type_text, foreground,
                               notify)
            except (OSError, EOFError, ValueError, RecursionError) as error:
                if paired.is_set():
                    if notify:
                        notify("ended", "Windows blocked input. Use a normal desktop window." if
                               isinstance(error, OSError) and str(error).startswith("Windows rejected")
                               else "Session ended. Start a fresh pairing to reconnect.")
                        return
                    if isinstance(error, OSError) and str(error).startswith("Windows rejected"):
                        print(error)
                    print("Session ended. The pairing code is no longer valid.")
                    return
                attempts += 1
                if notify:
                    notify("rejected", MAX_ATTEMPTS-attempts)
                else:
                    print(f"Pairing unsuccessful. {MAX_ATTEMPTS-attempts} attempts left.", flush=True)
        if not stop.is_set():
            if notify:
                notify("ended", "Pairing expired or attempts exhausted. Start again for a new code.")
            else:
                print("Pairing window closed. Restart for a new code.")


def main():
    parser = argparse.ArgumentParser()
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--host", default="127.0.0.1", help="Specific private IPv4 address")
    mode.add_argument("--choose", action="store_true", help="Select a private network adapter")
    mode.add_argument("--test-mouse", action="store_true", help="Run one local movement test")
    parser.add_argument("--keyboard", action="store_true", help="Allow paired phone typing and Enter")
    args = parser.parse_args()
    if os.name != "nt":
        parser.error("The receiver must run on Windows.")
    try:
        mouse = Mouse()
        if args.test_mouse:
            print("Put the cursor near the middle. Moving right in two seconds.")
            time.sleep(2)
            mouse.move(120, 0)
            print("SendInput accepted one movement. Check that you saw the cursor move.")
            return
        host = choose_address() if args.choose else local_address(args.host)
        stop = Event()
        if install_stop_hotkey(stop):
            print("Emergency stop from the desktop: Ctrl+Alt+F10")
        else:
            print("Global stop shortcut unavailable. Use Ctrl+C in this window.")
        serve(host, stop, mouse.move, mouse.action, mouse.type_text if args.keyboard else None,
              mouse.foreground)
    except KeyboardInterrupt:
        pass
    except (ValueError, OSError, ImportError, EOFError) as error:
        parser.exit(1, f"PhoneMouse error: {error}\n")
    print("Receiver stopped.")


if __name__ == "__main__":
    main()
