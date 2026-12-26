"""Portable Windows receiver. Keep all tkinter access on the UI thread."""
import base64
import math
import queue
import sys
import textwrap
import threading
import time
import tkinter as tk
from pathlib import Path
from tkinter import ttk

from native import Mouse, install_stop_hotkey
from pairing import pairing_png
from receiver import local_address, private_addresses, serve

BG, PANEL, INK, QUIET = "#10161d", "#1a262e", "#f2f6f8", "#b7c8d1"
MINT, DARK, ALERT = "#73e4c1", "#00382d", "#ffb4ab"


class Desktop:
    def __init__(self, root, testing=False):
        self.root = root
        self.stop = threading.Event()
        self.events = queue.SimpleQueue()
        self.worker = None
        self.closing = False
        self.hotkey = False if testing else install_stop_hotkey(self.stop, repeat=True)
        self.mouse = Mouse()
        self.host = ""
        self.mode = ""
        self.outcome = ""
        self.deadline = None
        self.photo = None
        self.status = tk.StringVar(root)
        self.clock = tk.StringVar(root)
        self.hint = tk.StringVar(root)
        root.title("Mouse Mobile  •  0.7")
        self.mark = tk.PhotoImage(file=str(Path(__file__).with_name("mark.png")))
        root.iconphoto(True, self.mark)
        root.configure(bg=BG)
        root.resizable(False, False)
        root.protocol("WM_DELETE_WINDOW", self.close)
        shell = tk.Frame(root, bg=BG, padx=23, pady=16)
        shell.pack(fill="both", expand=True)
        header = tk.Frame(shell, bg=BG)
        header.pack(fill="x", pady=(0, 14))
        tk.Label(header, image=self.mark, bg=BG, bd=0).pack(side="left", padx=(0, 8))
        tk.Label(header, text="Mouse Mobile", bg=BG, fg=INK,
                 font=("Segoe UI", 15, "bold")).pack(side="left")
        tk.Label(header, textvariable=self.status, bg=BG, fg=MINT,
                 font=("Segoe UI", 10, "bold")).pack(side="right")
        self.body = tk.Frame(shell, bg=PANEL, padx=18, pady=14)
        self.body.pack(fill="x")
        tk.Label(shell, textvariable=self.hint, bg=BG, fg=QUIET,
                 font=("Segoe UI", 9)).pack(pady=(12, 0))
        self.setup()

    def page(self, status):
        self.status.set("●  " + status)
        self.deadline = None
        for widget in self.body.winfo_children():
            widget.destroy()
        self.photo = None
        self.hint.set("Emergency stop    Ctrl + Alt + F10" if self.hotkey else
                      "Use Stop or close this window to end the session.")

    def label(self, text="", tone=QUIET, size=10, bold=False, **kwargs):
        widget = tk.Label(self.body, text=text, bg=PANEL, fg=tone, justify="left",
                          anchor="w", font=("Segoe UI", size, "bold" if bold else "normal"),
                          wraplength=390, **kwargs)
        widget.pack(fill="x", pady=3)
        return widget

    def button(self, title, command, primary=False):
        style = dict(bg=MINT, fg=DARK) if primary else dict(bg="#2d404b", fg=INK)
        tk.Button(self.body, text=title, command=command, font=("Segoe UI", 11, "bold"),
                  cursor="hand2", relief="flat", borderwidth=0, pady=8, **style,
                  activebackground=INK, activeforeground=DARK).pack(fill="x", pady=(10, 0))

    def setup(self):
        self.page("Offline")
        self.label("Pair your phone", INK, 16, True)
        self.label("Connect to the same private Wi-Fi or phone hotspot. Choose this PC’s Wi-Fi address.")
        try:
            choices = private_addresses()
        except OSError:
            choices = []
        self.label("Laptop IPv4 address", MINT, 10, True)
        self.address = ttk.Combobox(self.body, values=choices, width=34, font=("Segoe UI", 12))
        self.address.pack(fill="x", ipady=4, pady=(0, 6))
        self.address.set(self.host if self.host in choices else choices[0] if len(choices) == 1 else "")
        self.notice = self.label(self.outcome or "You can also type the Wi-Fi address from ipconfig.")
        self.button("Touchpad + keyboard", lambda: self.start(True), True)
        self.button("Touchpad only", lambda: self.start(False))
        self.label("Both modes include Copy, Paste, Delete and Backspace. Only pair a phone you control.", size=9)

    def start(self, keyboard):
        if self.worker is not None:
            return
        try:
            host = local_address(self.address.get().strip())
            if host.startswith("127."):
                raise ValueError
        except ValueError:
            self.notice.config(text="Choose a private Wi-Fi IPv4 address on this PC.", fg=ALERT)
            return
        self.host = host
        self.mode = "Touchpad + keyboard" if keyboard else "Touchpad only"
        self.outcome = "Receiver stopped. Choose a mode to pair again."
        self.stop.clear()
        self.page("Starting")
        self.label("Preparing your private session…", INK, 12, True)
        self.button("Stop", self.cancel)
        self.worker = threading.Thread(target=self.run, args=(host, keyboard), name="Receiver")
        self.worker.start()
        self.root.after(50, self.poll)

    def notify(self, *event):
        self.events.put(event)

    def run(self, host, keyboard):
        try:
            serve(host, self.stop, self.mouse.move, self.mouse.action,
                  self.mouse.type_text if keyboard else None, self.mouse.foreground, self.notify)
        except OSError:
            self.notify("ended", "Check the address and close any other receiver using port 5050.")
        except Exception:
            self.notify("ended", "Could not start the receiver. Check the extracted files.")
        finally:
            self.notify("done")

    def waiting(self, host, code, deadline):
        self.page("Pairing")
        self.deadline = deadline
        self.label("Scan with Mouse Mobile", INK, 14, True)
        self.label("Open the phone app, tap Scan QR and then Connect.")
        try:
            scale = 6 if self.root.winfo_screenheight() >= 800 else 4
            png = pairing_png(host, code, scale)
            self.photo = tk.PhotoImage(data=base64.b64encode(png).decode("ascii"), format="png")
            tk.Label(self.body, image=self.photo, bd=0, bg="white").pack(pady=7)
        except (ValueError, tk.TclError):
            self.label("QR unavailable. Use the address and code below.", ALERT)
        self.label(f"{self.mode}    •    {host}", MINT, 10, True)
        self.label("Manual pairing code    •    Keep private", size=9)
        tk.Label(self.body, text="  ".join(textwrap.wrap(code, 4)), font=("Consolas", 11, "bold"),
                 bg=PANEL, fg=INK).pack()
        self.label(textvariable=self.clock)
        self.button("Stop pairing", self.cancel)

    def connected(self):
        self.page("Connected")
        self.label("Your phone is connected", INK, 15, True)
        self.label(self.mode + "    •    " + self.host, MINT, 10, True)
        self.label("Keep Mouse Mobile open on your phone. You can minimize this window.")
        self.label("Check the active document and field before typing or using shortcuts.")
        self.button("Stop and disconnect", self.cancel, True)

    def cancel(self):
        self.stop.set()
        self.page("Stopping")
        self.label("Ending the session…", INK, 12, True)

    def close(self):
        if self.worker is None:
            self.root.destroy()
        else:
            self.closing = True
            self.cancel()

    def poll(self):
        if self.stop.is_set() and self.deadline is not None:
            self.cancel()
        while True:
            try:
                name, *args = self.events.get_nowait()
            except queue.Empty:
                break
            if name == "done":
                self.worker = None
                if self.closing:
                    self.root.destroy()
                else:
                    self.setup()
                return
            if self.stop.is_set():
                continue
            if name == "waiting":
                self.waiting(*args)
            elif name == "connected":
                self.connected()
            elif name == "rejected":
                self.hint.set(f"Pairing failed. {args[0]} attempts left.")
            elif name == "ended":
                self.outcome = args[0]
        if self.deadline is not None:
            remaining = max(0, math.ceil(self.deadline - time.monotonic()))
            self.clock.set(f"Code expires in {remaining // 60}:{remaining % 60:02}")
            if remaining == 0:
                self.outcome = "Pairing expired. Choose a mode for a new code."
                self.cancel()
        self.root.after(120 if self.deadline is not None else 250, self.poll)


def smoke_test(root, app):
    """Exercise the bundled GUI, PNG decoder, TLS dependencies and Windows bindings offline."""
    from receiver import new_session
    _, pin, token = new_session("127.0.0.1")
    app.host, app.mode = "192.168.1.12", "Touchpad only"
    app.waiting(app.host, pin + token, time.monotonic() + 300)
    root.update_idletasks()
    if app.photo is None or app.photo.width() < 100:
        raise RuntimeError("Cannot display QR")
    app.connected()
    if app.photo is not None:
        raise RuntimeError("QR still displayed")
    app.setup()
    root.destroy()


def main():
    testing = sys.argv[1:] == ["--self-test"]
    root = tk.Tk()
    if testing:
        root.withdraw()
    app = Desktop(root, testing)
    if testing:
        smoke_test(root, app)
    else:
        root.mainloop()


if __name__ == "__main__":
    try:
        main()
    except Exception:
        if sys.argv[1:] == ["--self-test"]:
            sys.exit(1)
        raise
