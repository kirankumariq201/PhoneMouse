"""Local Windows adapters. No mouse hooks, drivers or background services."""
import ctypes
from ctypes import wintypes
from threading import Event, Thread


class MouseInput(ctypes.Structure):
    _fields_ = [("dx", wintypes.LONG), ("dy", wintypes.LONG),
                ("mouseData", wintypes.DWORD), ("dwFlags", wintypes.DWORD),
                ("time", wintypes.DWORD), ("dwExtraInfo", ctypes.c_size_t)]


class KeyboardInput(ctypes.Structure):
    _fields_ = [("wVk", wintypes.WORD), ("wScan", wintypes.WORD),
                ("dwFlags", wintypes.DWORD), ("time", wintypes.DWORD),
                ("dwExtraInfo", ctypes.c_size_t)]


class InputData(ctypes.Union):
    _fields_ = [("mouse", MouseInput), ("key", KeyboardInput)]


class Input(ctypes.Structure):
    _anonymous_ = ("data",)
    _fields_ = [("type", wintypes.DWORD), ("data", InputData)]


def pointer(flag, dx=0, dy=0, data=0):
    return Input(0, InputData(mouse=MouseInput(dx, dy, data & 0xffffffff, flag, 0, 0)))


def key_event(vk, up=False):
    # Windows distinguishes the dedicated navigation keys from the keypad.
    flags = (2 if up else 0) | (1 if vk in (0x25, 0x27, 0x2E) else 0)
    return Input(1, InputData(key=KeyboardInput(vk, 0, flags, 0, 0)))


def unicode_events(value):
    """Windows expects key down/up pairs for UTF-16 code units, including surrogate pairs."""
    encoded = value.encode("utf-16-le")
    for index in range(0, len(encoded), 2):
        unit = encoded[index] | (encoded[index + 1] << 8)
        for flags in (4, 6):  # KEYEVENTF_UNICODE with optional KEYEVENTF_KEYUP
            yield Input(1, InputData(key=KeyboardInput(0, unit, flags, 0, 0)))


SHORTCUTS = {"copy": (0x11, 0x43), "paste": (0x11, 0x56),
             "delete": (0x2E,), "backspace": (0x08,)}

# This allowlist has no mechanism to specify arbitrary virtual keys.
EDIT_KEYS = {
    "char_left": (0x25,), "char_right": (0x27,),
    "word_left": (0x11, 0x25), "word_right": (0x11, 0x27),
    "select_char_left": (0x10, 0x25), "select_char_right": (0x10, 0x27),
    "select_word_left": (0x11, 0x10, 0x25), "select_word_right": (0x11, 0x10, 0x27),
    "copy": SHORTCUTS["copy"], "backspace": SHORTCUTS["backspace"], "enter": (0x0D,),
}


class Mouse:
    def __init__(self):
        user = ctypes.WinDLL("user32", use_last_error=True)
        self.send = user.SendInput
        self.send.argtypes = [wintypes.UINT, ctypes.POINTER(Input), ctypes.c_int]
        self.send.restype = wintypes.UINT
        self.key_state = user.GetAsyncKeyState
        self.key_state.argtypes = [ctypes.c_int]
        self.key_state.restype = ctypes.c_short
        self.get_window = user.GetForegroundWindow
        self.get_window.argtypes = []
        self.get_window.restype = wintypes.HWND
        self.get_owner = user.GetWindowThreadProcessId
        self.get_owner.argtypes = [wintypes.HWND, ctypes.POINTER(wintypes.DWORD)]
        self.get_owner.restype = wintypes.DWORD

    def foreground(self):
        """Local identity only. Never read window titles, documents or field contents."""
        hwnd = self.get_window()
        pid = wintypes.DWORD()
        if not hwnd:
            return None
        thread = self.get_owner(hwnd, ctypes.byref(pid))
        return (hwnd, pid.value, thread) if thread and pid.value else None

    def _send(self, *events):
        batch = (Input * len(events))(*events)
        count = self.send(len(batch), batch, ctypes.sizeof(Input))
        if count != len(batch):
            # Best effort if Windows accepted only a prefix of an atomic click/chord.
            for event in events[count:]:
                if ((event.type == 1 and event.key.dwFlags & 2) or
                        (event.type == 0 and event.mouse.dwFlags in (4, 16))):
                    self.send(1, ctypes.byref(event), ctypes.sizeof(Input))
            raise OSError("Windows rejected SendInput. Use a normal desktop window.")

    def move(self, dx, dy):
        self._send(pointer(1, dx, dy))

    def _modifier_held(self):
        return any(self.key_state(vk) & 0x8000 for vk in (0x10, 0x11, 0x12, 0x5B, 0x5C))

    def type_text(self, value):
        if self._modifier_held():
            return False
        self._send(*unicode_events(value))

    def action(self, command):
        if type(command) is int and 1 <= abs(command) <= 6:
            self._send(pointer(0x0800, data=120 * command))
        elif command == "left":
            self._send(pointer(2), pointer(4))
        elif command == "right":
            self._send(pointer(8), pointer(16))
        elif command == "down":
            self._send(pointer(2))
        elif command == "up":
            self._send(pointer(4))
        elif command in SHORTCUTS or command in EDIT_KEYS:
            # A held physical modifier must never turn Delete into Shift+Delete.
            if self._modifier_held():
                print("Shortcut skipped. Release keyboard modifiers.", flush=True)
                return False
            keys = EDIT_KEYS[command] if command in EDIT_KEYS else SHORTCUTS[command]
            self._send(*(key_event(k) for k in keys),
                       *(key_event(k, up=True) for k in reversed(keys)))
        else:
            raise ValueError("Unsupported action")


def install_stop_hotkey(stop, repeat=False):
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
                    if not repeat:
                        break
        finally:
            user.UnregisterHotKey(None, 1)

    Thread(target=listen, daemon=True, name="StopShortcut").start()
    ready.wait(2)
    return registered.is_set()
