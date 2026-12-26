package com.phonemouse.app

import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/** Keep secrets out of the default toString, logs and saved instance state. */
internal class Pairing(val host: String, val code: String)

internal fun parsePairing(payload: String): Pairing? {
    if (payload.length !in 53..61 || !payload.startsWith("PHONEMOUSE:1:")) return null
    val parts = payload.split(':', limit = 5)
    if (parts.size != 4 || !validCode(parts[3])) return null
    val host = parts[2]
    if (!host.all { it in '0'..'9' || it == '.' } || privateIp(host)?.hostAddress != host) return null
    return Pairing(host, parts[3])
}

/** Decode a grayscale camera plane. A QR is data only, never an intent or a URL. */
internal fun readQr(bytes: ByteArray, width: Int, height: Int): String? {
    if (width <= 0 || height <= 0 || bytes.size.toLong() != width.toLong() * height) return null
    val image = PlanarYUVLuminanceSource(bytes, width, height, 0, 0, width, height, false)
    return try {
        QRCodeReader().decode(BinaryBitmap(HybridBinarizer(image))).text
    } catch (_: ReaderException) {
        null
    }
}
