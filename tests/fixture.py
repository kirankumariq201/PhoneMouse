"""One TLS server for the Android JVM interoperability test. Never inject input."""
import socket
import sys
import time
from pathlib import Path
from threading import Event

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "windows"))
from receiver import handle, new_session

if sys.argv[1] == "qr":
    from pairing import pairing_qr
    # Fixed, non-secret test pattern. The Kotlin decoder receives only grayscale pixels.
    qr = pairing_qr("192.168.100.120", "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567")
    for row in qr.matrix_iter(scale=6, border=4):
        sys.stdout.buffer.write(bytes(0 if dot else 255 for dot in row))
    sys.exit(0)

with socket.socket() as server:
    server.bind(("127.0.0.1", 0))
    server.settimeout(10)
    server.listen(1)
    ctx, pin, key = new_session("127.0.0.1")
    print(server.getsockname()[1], pin + key, flush=True)
    raw, _ = server.accept()
    moves, actions, typed = [], [], []
    paired = Event()
    # OPEN captures and rechecks A. Text sees B. Resume first sees B, then A.
    windows = iter(["A", "A", "B", "B", "A", "A"])
    def foreground():
        return next(windows) if sys.argv[1] == "switch" else "A"
    try:
        with raw, ctx.wrap_socket(raw, server_side=True) as conn:
            handle(conn, key, lambda dx,dy: moves.append((dx,dy)), Event(),
                   paired, time.monotonic() + 10, actions.append,
                   None if sys.argv[1] == "touch" else typed.append, foreground)
    except (EOFError, OSError, ValueError):
        pass
    if sys.argv[1] == "ok":
        assert paired.is_set() and moves == [(43, -12)]
        assert actions == ["left", "right", -2, "down", "up", "copy", "paste", "delete",
                           "backspace", "select_word_left", "enter"]
        assert typed == ["Hi తెలుగు 🙂", "త" * 384]
    elif sys.argv[1] == "switch":
        assert paired.is_set() and not actions and typed == ["confirmed"]
    elif sys.argv[1] == "touch":
        assert paired.is_set() and not (moves or actions or typed)
    else:
        assert not paired.is_set() and moves == []
