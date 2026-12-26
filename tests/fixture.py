"""One TLS server for the Android JVM interoperability test. Never inject input."""
import socket
import sys
import time
from pathlib import Path
from threading import Event

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "windows"))
from receiver import handle, new_session

with socket.socket() as server:
    server.bind(("127.0.0.1", 0))
    server.settimeout(10)
    server.listen(1)
    ctx, pin, key = new_session("127.0.0.1")
    print(server.getsockname()[1], pin + key, flush=True)
    raw, _ = server.accept()
    moves, actions = [], []
    paired = Event()
    try:
        with raw, ctx.wrap_socket(raw, server_side=True) as conn:
            handle(conn, key, lambda dx,dy: moves.append((dx,dy)), Event(),
                   paired, time.monotonic() + 10, actions.append)
    except (EOFError, OSError, ValueError):
        pass
    if sys.argv[1] == "ok":
        assert paired.is_set() and moves == [(43, -12)]
        assert actions == ["left", "right", -2, "down", "up", "copy", "paste", "delete", "backspace"]
    else:
        assert not paired.is_set() and moves == []
