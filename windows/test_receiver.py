import base64
import ctypes
import hashlib
import json
import os
import socket
import ssl
import threading
import time
import unittest
from unittest.mock import Mock, patch

from native import Input, Mouse
from receiver import (Frames, RateLimit, WindowGuard, authenticated, handle, local_address,
                      new_session, parse_command)


class ProtocolTests(unittest.TestCase):
    def test_focus_latches_until_original_window_and_resume(self):
        identity = Mock(return_value=(17, 6, 8))
        guard = WindowGuard(identity)
        with self.assertRaises(ValueError):
            guard.check()
        self.assertTrue(guard.control("open"))
        identity.return_value = (17, 7, 8)
        self.assertFalse(guard.check())
        self.assertFalse(guard.control("resume"))
        identity.return_value = (17, 6, 8)
        self.assertFalse(guard.check())
        self.assertTrue(guard.control("resume"))
        self.assertTrue(guard.control("close"))
        identity.return_value = None
        self.assertFalse(guard.control("open"))
        self.assertFalse(guard.check())

    def test_guarded_keyboard_filters(self):
        for name in ("paste", "delete", "run", "ctrl", "alt", ["open"], None):
            with self.assertRaises(ValueError):
                parse_command(dict(type="edit", seq=1, name=name), 0, True)
        for frame in [dict(type="edit", seq=1, name="open", extra=1),
                      dict(type="action", seq=1, name="select_word_left")]:
            with self.assertRaises(ValueError):
                parse_command(frame, 0, True)
        with self.assertRaises(ValueError):
            parse_command(dict(type="edit", seq=1, name="open"), 0)
        for value in ("🙂"*193, "x"*385, "before\nnext"):
            data = base64.b64encode(value.encode()).decode()
            with self.assertRaises(ValueError):
                parse_command(dict(type="text", seq=1, data=data), 0, True)

    def test_guarded_keyboard_fail_closed(self):
        for enabled, commands in [
            (False, [("edit", "open")]), (True, [("edit", "word_left")]),
            (True, [("edit", "open"), ("action", "backspace")]),
            (True, [("action", "enter")]), (True, [("edit", "open"), ("edit", "open")])
        ]:
            fake, pressed, typed = Mock(), Mock(), Mock()
            payload = [dict(type="auth", protocol="pad5", token="abc")]
            payload.extend(dict(type=kind, name=name, seq=i)
                           for i, (kind, name) in enumerate(commands, 1))
            fake.recv.side_effect = [b"".join(json.dumps(x).encode()+b"\n" for x in payload), b""]
            with self.assertRaises(ValueError):
                handle(fake, "abc", Mock(), threading.Event(), threading.Event(), time.monotonic()+4,
                       pressed, typed if enabled else None, lambda: 5)
            pressed.assert_not_called()
            typed.assert_not_called()

    def test_word_and_character_batches_release_modifiers(self):
        mouse = Mouse.__new__(Mouse)
        mouse.key_state = lambda _: 0
        batches = []
        def capture(count, events, size):
            batches.append([(e.key.wVk, e.key.dwFlags) for e in events])
            return count
        mouse.send = capture
        mouse.action("select_word_left")
        mouse.action("char_right")
        self.assertEqual(batches, [
            [(17, 0), (16, 0), (37, 1), (37, 3), (16, 2), (17, 2)],
            [(39, 1), (39, 3)]])
        mouse.key_state = lambda _: 0x8000
        self.assertFalse(mouse.action("select_word_right"))
        self.assertEqual(len(batches), 2)

    def test_auth(self):
        self.assertTrue(authenticated({"type": "auth", "token": "a"}, "a"))
        for value in ("b", 3, None, ["a"], True):
            self.assertFalse(authenticated({"type": "auth", "token": value}, "a"))

    def test_commands(self):
        valid = {"type":"move", "seq":2, "dx":30, "dy":-20}
        self.assertEqual(parse_command(valid, 1), (2, (30, -20)))
        self.assertEqual(parse_command({"type":"ping", "seq":3}, 2), (3, None))
        for field in [{"dx":201}, {"dy":-201}, {"dx":True}, {"dx":0.2}, {"seq":0},
                      {"seq":1}, {"seq":2**63}, {"seq":True}, {"type":"click"}, {"extra":1}]:
            with self.subTest(field=field), self.assertRaises(ValueError):
                parse_command(valid | field, 1)

    def test_allowlist(self):
        for name in ("left", "right", "down", "up", "copy", "paste", "delete", "backspace"):
            self.assertEqual(parse_command(dict(type="action", seq=1, name=name), 0), (1, name))
        for name in ("run", "ctrl", "keyboard", 43, ["copy"], None):
            with self.assertRaises(ValueError):
                parse_command(dict(type="action", seq=1, name=name), 0)
        for value in (7, -7, 0, True, 1.2, "2"):
            with self.assertRaises(ValueError):
                parse_command(dict(type="scroll", seq=1, steps=value), 0)

    def test_release_on_disconnect_and_bad_frame(self):
        for tail in (b"", b"invalid\n", b'{"type":"action","name":"delete","seq":2}\n'):
            conn, stop, paired = Mock(), threading.Event(), threading.Event()
            conn.recv.side_effect = [b'{"type":"auth","protocol":"pad3","token":"abc"}\n'
                                     b'{"type":"action","name":"down","seq":1}\n' + tail, b""]
            sent = []
            with self.assertRaises((EOFError, ValueError)):
                handle(conn, "abc", Mock(), stop, paired, time.monotonic()+4, sent.append)
            self.assertEqual(sent, ["down", "up"])

    def test_exact_protocol_and_heartbeat_lines(self):
        conn = Mock()
        conn.recv.side_effect = [b'{"type":"auth","protocol":"pad3","token":"abc"}\n'
                                 b'{"type":"ping","seq":1}\n', b""]
        with self.assertRaises(EOFError):
            handle(conn, "abc", Mock(), threading.Event(), threading.Event(), time.monotonic()+4)
        self.assertEqual([item.args[0] for item in conn.sendall.call_args_list],
                         [b'{"status":"pad3"}\n', b'{"status":"pong"}\n'])

    def test_native_event_batches(self):
        mouse = Mouse.__new__(Mouse)
        batches = []
        def capture(count, events, size):
            batches.append([(e.type, e.mouse.dwFlags, e.mouse.mouseData) if e.type == 0
                            else (e.type, e.key.wVk, e.key.dwFlags) for e in events])
            return count
        mouse.send, mouse.key_state = capture, lambda vk: 0
        for action in ("left", "right", -2, "copy", "paste", "delete", "backspace"):
            mouse.action(action)
        self.assertEqual(batches, [
            [(0,2,0), (0,4,0)], [(0,8,0), (0,16,0)], [(0,2048,2**32-240)],
            [(1,17,0), (1,67,0), (1,67,2), (1,17,2)],
            [(1,17,0), (1,86,0), (1,86,2), (1,17,2)],
            [(1,46,1), (1,46,3)], [(1,8,0), (1,8,2)]])
        mouse.key_state = lambda vk: 0x8000
        mouse.action("delete")
        self.assertEqual(len(batches), 7)

    def test_unicode_and_enter_native_batches(self):
        mouse = Mouse.__new__(Mouse)
        batches = []

        def capture(count, events, size):
            batches.append([(e.key.wVk, e.key.wScan, e.key.dwFlags) for e in events])
            return count

        mouse.send, mouse.key_state = capture, lambda vk: 0
        mouse.type_text("Aత🙂")
        mouse.action("enter")
        self.assertEqual(batches[0], [(0, unit, flag) for unit in (65, 0x0c24, 0xd83d, 0xde42)
                                      for flag in (4, 6)])
        self.assertEqual(batches[1], [(13, 0, 0), (13, 0, 2)])
        mouse.key_state = lambda vk: 0x8000
        self.assertFalse(mouse.type_text("blocked"))
        mouse.action("enter")
        self.assertEqual(len(batches), 2)

    def test_text_filters(self):
        def parse(data):
            return parse_command(dict(type="text", seq=1, data=data), 0)[1]
        line = "తెలుగు🙂"
        self.assertEqual(parse(base64.b64encode(line.encode()).decode()).value, line)
        for data in (None, 1, "", "*", "a" * 385, ["x"]):
            with self.assertRaises(ValueError):
                parse(data)
        for value in (b"\n", b"\t", b"a\x00b", b"\r", b"\xff", b"x"*97, b"\xed\xa0\x80",
                      "\u2028".encode()):
            with self.assertRaises(ValueError):
                parse(base64.b64encode(value).decode())

    def test_keyboard_requires_protocol_and_permission(self):
        for protocol, enabled in (("pad3", True), ("pad4", False)):
            for cmd in (b'{"type":"text","seq":1,"data":"eA=="}\n',
                        b'{"type":"action","seq":1,"name":"enter"}\n'):
                conn, typed, pressed = Mock(), Mock(), Mock()
                conn.recv.side_effect = [b'{"type":"auth","protocol":"' + protocol.encode() +
                                         b'","token":"abc"}\n' + cmd, b""]
                with self.assertRaises(ValueError):
                    handle(conn, "abc", Mock(), threading.Event(), threading.Event(),
                           time.monotonic() + 4, pressed, typed if enabled else None)
                pressed.assert_not_called()
                typed.assert_not_called()

    @patch("receiver.time.monotonic", return_value=0)
    def test_typing_budget_and_backspace_repeat(self, clock):
        text = RateLimit(512., 192.)
        text.take(384)
        with self.assertRaises(ValueError):
            text.take(129)
        clock.return_value = 1
        text.take(320)
        keys = RateLimit(12., 18.)
        for i in range(100):
            clock.return_value = 1 + i / 10
            keys.take()

    def test_bind(self):
        for ip in ("192.168.1.4", "127.0.0.1", "10.2.3.4", "172.31.1.1"):
            self.assertEqual(local_address(ip), ip)
        for addr in ("0.0.0.0", "8.8.8.8", "169.254.1.2", "172.32.0.1", "example.com"):
            with self.assertRaises(ValueError):
                local_address(addr)

    def test_frame_limits_duplicates_and_utf8(self):
        for line in [b"x"*513, b"[]\n", b'{"a":1,"a":2}\n', b'\xff\n', b'{}\r'*200+b'\n']:
            fake = Mock()
            fake.recv.return_value = line
            with self.assertRaises(ValueError):
                Frames(fake, threading.Event()).read()

    def test_fragmented_stream(self):
        fake = Mock()
        fake.recv.side_effect = [b'{"', b'x":1}\n{"y":2}\n']
        frames = Frames(fake, threading.Event())
        self.assertEqual(frames.read(), {"x":1})
        self.assertEqual(frames.read(), {"y":2})

    def test_no_movement_if_expired_stopped_or_wrong_code(self):
        for expired, stopped, key in ((True, False, "a"), (False, True, "a"), (False, False, "z")):
            fake, mover = Mock(), Mock()
            fake.recv.return_value = b'{"type":"auth","token":"a"}\n{"type":"move","seq":1,"dx":1,"dy":1}\n'
            stop, paired = threading.Event(), threading.Event()
            if stopped:
                stop.set()
            with self.assertRaises((TimeoutError, ValueError)):
                handle(fake, key, mover, stop, paired, time.monotonic() + (-1 if expired else 1))
            mover.assert_not_called()
            self.assertFalse(paired.is_set())

    @patch("receiver.time.monotonic", return_value=0)
    def test_rate_limit(self, clock):
        limit = RateLimit()
        for _ in range(24):
            limit.take()
        with self.assertRaises(ValueError):
            limit.take()
        clock.return_value = 0.01
        limit.take()

    @unittest.skipUnless(os.name == "nt", "Native Windows ABI")
    def test_windows_sendinput_without_moving_cursor(self):
        self.assertEqual(ctypes.sizeof(Input), 40 if ctypes.sizeof(ctypes.c_void_p) == 8 else 28)
        mouse = Mouse()
        recorded = []
        def capture(count, pointer, size):
            event = ctypes.cast(pointer, ctypes.POINTER(Input)).contents
            recorded.append((count, event.type, event.mouse.dx, event.mouse.dy, event.mouse.dwFlags))
            return 1
        mouse.send = capture
        mouse.move(-12, 30)
        self.assertEqual(recorded, [(1, 0, -12, 30, 1)])

    def test_tls_and_replay_rejection(self):
        calls, errors = [], []
        ctx, pin, token = new_session("127.0.0.1")
        self.assertEqual((len(pin), len(token)), (24, 8))
        with socket.socket() as server:
            server.bind(("127.0.0.1", 0))
            server.listen(1)
            def run():
                try:
                    raw, _ = server.accept()
                    with raw, ctx.wrap_socket(raw, server_side=True) as conn:
                        handle(conn, token, lambda x,y:calls.append((x,y)), threading.Event(),
                               threading.Event(), time.monotonic()+5)
                except (ValueError, EOFError, OSError) as error:
                    errors.append(error)
            thread = threading.Thread(target=run, daemon=True)
            thread.start()
            client_ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
            client_ctx.check_hostname = False
            client_ctx.verify_mode = ssl.CERT_NONE  # Pin the fixture certificate below.
            with socket.create_connection(server.getsockname(), timeout=3) as raw:
                with client_ctx.wrap_socket(raw, server_hostname="127.0.0.1") as client:
                    digest = hashlib.sha256(client.getpeercert(binary_form=True)).digest()
                    self.assertEqual(base64.b32encode(digest[:15]).decode(), pin)
                    client.sendall(b'{"type":"auth","token":"' + token.encode() + b'"}\n')
                    self.assertEqual(client.recv(128), b'{"status":"ok"}\n')
                    payload = b'{"type":"move","seq":1,"dx":20,"dy":-10}\n'
                    client.sendall(payload + payload)
                    self.assertEqual(client.recv(128), b'')
            thread.join(3)
            self.assertFalse(thread.is_alive())
            self.assertEqual(calls, [(20, -10)])
            self.assertIsInstance(errors[0], ValueError)


if __name__ == "__main__":
    unittest.main()
