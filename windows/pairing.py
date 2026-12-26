"""One fixed-format optical transfer. No links, external QR service or files."""
import io
import ipaddress
import re

import segno

from receiver import local_address


def pairing_qr(host, code):
    address = local_address(host)
    if ipaddress.ip_address(address).is_loopback or not re.fullmatch(r"[A-Z2-7]{32}", code):
        raise ValueError("Invalid pairing data")
    return segno.make_qr(f"PHONEMOUSE:1:{address}:{code}", mode="alphanumeric", error="m")


def pairing_png(host, code, scale):
    buffer = io.BytesIO()
    pairing_qr(host, code).save(buffer, kind="png", scale=scale, border=4)
    return buffer.getvalue()
