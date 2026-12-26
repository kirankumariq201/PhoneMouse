import base64
import hashlib
import queue
import socket
import ssl
import threading
import unittest
from unittest.mock import Mock, patch

from pairing import pairing_png, pairing_qr
from receiver import serve


class PairingTests(unittest.TestCase):
    def test_private_addresses_and_code_only(self):
        for ip, code in [("127.0.0.1", "A"*32), ("10.2.3.4", "A"*31),
                         ("10.2.3.4", "a"*32), ("10.2.3.4", "0"*32),
                         ("192.168.0.1:5050", "A"*32), ("example.com", "A"*32),
                         ("8.8.8.8", "A"*32), ("0.0.0.0", "A"*32)]:
            with self.subTest(ip=ip), self.assertRaises(ValueError):
                pairing_qr(ip, code)

    def test_qr_is_a_standard_symbol_and_png(self):
        qr = pairing_qr("192.168.100.255", "A"*32)
        self.assertFalse(qr.is_micro)
        self.assertEqual(qr.mode, "alphanumeric")
        image = pairing_png("192.168.100.255", "A"*32, 6)
        self.assertTrue(image.startswith(b"\x89PNG\r\n\x1a\n"))
        self.assertEqual(int.from_bytes(image[16:20], "big"), qr.symbol_size(scale=6)[0])

    def test_keyboard_requires_tls_and_pairing_before_input(self):
        # Run the actual receiver on loopback with harmless input callbacks.
        stop, events = threading.Event(), queue.Queue()
        move, action, typed = Mock(), Mock(), Mock()
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", 0))
            port = probe.getsockname()[1]
        def notify(name, *values):
            events.put((name, values))
        def rejected():
            self.assertEqual(events.get(timeout=5)[0], "rejected")
            for callback in (move, action, typed):
                callback.assert_not_called()
        keys = (b'{"type":"edit","seq":1,"name":"open"}\n'
                b'{"type":"text","seq":2,"data":"SGk="}\n')
        with patch("receiver.PORT", port):
            worker = threading.Thread(target=serve, daemon=True, args=(
                "127.0.0.1", stop, move, action, typed, lambda: 7, notify))
            worker.start()
            try:
                name, (host, code, _) = events.get(timeout=5)
                self.assertEqual(name, "waiting")
                with socket.create_connection((host, port), timeout=3) as raw:
                    raw.sendall(keys)
                rejected()
                tls = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
                tls.check_hostname = False
                tls.verify_mode = ssl.CERT_NONE  # Match the session pin before sending.
                auth = b'{"type":"auth","protocol":"pad5","token":"%s"}\n'
                wrong = b"BBBBBBBB" if code.endswith("AAAAAAAA") else b"AAAAAAAA"
                for token in (None, wrong, code[-8:].encode()):
                    with socket.create_connection((host, port), timeout=3) as raw:
                        with tls.wrap_socket(raw, server_hostname=host) as peer:
                            self.assertIn(peer.version(), ("TLSv1.2", "TLSv1.3"))
                            digest = hashlib.sha256(peer.getpeercert(binary_form=True)).digest()
                            self.assertTrue(base64.b32encode(digest[:15]).decode() == code[:24])
                            peer.sendall((auth % token if token else b"") + keys)
                            if token is None or token == wrong:
                                rejected()
                                continue
                            self.assertEqual(events.get(timeout=5)[0], "connected")
                            with peer.makefile("rb") as replies:
                                self.assertEqual(replies.readline(), b'{"status":"kbd5"}\n')
                                for _ in range(2):
                                    self.assertEqual(replies.readline(), b'{"status":"applied"}\n')
                            typed.assert_called_once_with("Hi")
                            move.assert_not_called()
                            action.assert_not_called()
            finally:
                stop.set()
                worker.join(5)
                self.assertFalse(worker.is_alive())

    def test_pair_window_events_and_stop(self):
        events = []
        stop, listening, connected = (threading.Event() for _ in range(3))
        def notify(name, *values):
            events.append((name, values))
            if name == "waiting":
                listening.set()
            if name == "connected":
                connected.set()
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", 0))
            port = probe.getsockname()[1]
        with patch("receiver.PORT", port):
            thread = threading.Thread(target=serve, args=("127.0.0.1", stop, Mock(), Mock()),
                                      kwargs={"notify": notify}, daemon=True)
            thread.start()
            try:
                self.assertTrue(listening.wait(5))
                host, code, _ = events[0][1]
                self.assertEqual(len(code), 32)
                tls = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
                tls.check_hostname = False
                tls.verify_mode = ssl.CERT_NONE  # Pin the one-time certificate immediately below.
                with socket.create_connection((host, port), timeout=3) as raw:
                    with tls.wrap_socket(raw, server_hostname=host) as peer:
                        digest = hashlib.sha256(peer.getpeercert(binary_form=True)).digest()
                        self.assertTrue(base64.b32encode(digest[:15]).decode() == code[:24])
                        peer.sendall(b'{"type":"auth","protocol":"pad5","token":"' +
                                     code[-8:].encode() + b'"}\n')
                        self.assertEqual(peer.recv(128), b'{"status":"pad5"}\n')
                        self.assertTrue(connected.wait(2))
                        self.assertEqual(events[1], ("connected", ()))
                        stop.set()
                        thread.join(3)
                        self.assertFalse(thread.is_alive())
            finally:
                stop.set()
                thread.join(3)
