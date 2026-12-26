import base64
import hashlib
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
