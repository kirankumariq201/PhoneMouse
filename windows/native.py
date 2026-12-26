"""Local Windows adapters. No mouse hooks, drivers or background services."""
import ctypes
from ctypes import wintypes
from threading import Event, Thread


class MouseInput(ctypes.Structure):
    _fields_ = [("dx", wintypes.LONG), ("dy", wintypes.LONG),
                ("mouseData", wintypes.DWORD), ("dwFlags", wintypes.DWORD),
                ("time", wintypes.DWORD), ("dwExtraInfo", ctypes.c_size_t)]


# MOUSEINPUT is the largest member of the native INPUT union.
class Input(ctypes.Structure):
    _fields_ = [("type", wintypes.DWORD), ("mouse", MouseInput)]


class Mouse:
    def __init__(self):
        self.send = ctypes.WinDLL("user32", use_last_error=True).SendInput
        self.send.argtypes = [wintypes.UINT, ctypes.POINTER(Input), ctypes.c_int]
        self.send.restype = wintypes.UINT

    def move(self, dx, dy):
        event = Input(0, MouseInput(dx, dy, 0, 0x0001, 0, 0))
        if self.send(1, ctypes.byref(event), ctypes.sizeof(event)) != 1:
            raise OSError("Windows rejected SendInput. Use a normal desktop window.")


def install_stop_hotkey(stop):
    """Register one local shortcut for the lifetime of the receiver process."""
    ready, registered = Event(), Event()

    def listen():
        user = ctypes.WinDLL("user32", use_last_error=True)
        # MOD_NOREPEAT | MOD_CONTROL | MOD_ALT and VK_F10
        if not user.RegisterHotKey(None, 1, 0x4003, 0x79):
            ready.set()
            return
        registered.set()
        ready.set()
        try:
            msg = wintypes.MSG()
            while user.GetMessageW(ctypes.byref(msg), None, 0, 0) > 0:
                if msg.message == 0x0312 and msg.wParam == 1:
                    stop.set()
                    break
        finally:
            user.UnregisterHotKey(None, 1)

    Thread(target=listen, daemon=True, name="StopShortcut").start()
    ready.wait(2)
    return registered.is_set()
