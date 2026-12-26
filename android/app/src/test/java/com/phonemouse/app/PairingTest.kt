package com.phonemouse.app

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.math.sqrt

class PairingTest {
    private val code = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    @Test fun acceptsOnlyAnExactPrivatePairing() {
        for (host in listOf("10.0.0.1", "172.31.255.255", "192.168.100.100")) {
            val pairing = parsePairing("PHONEMOUSE:1:$host:$code")!!
            assertEquals(host, pairing.host)
            assertEquals(code, pairing.code)
            assertFalse(pairing.toString().contains(code))
        }
        for (host in listOf("10.0.0.1 ", "8.8.8.8", "127.0.0.1", "192.168.1.1:5050",
            "example.org", "0.0.0.0", "10.01.2.3", "10.0.0.1/path", "10.0.0.1\n")) {
            assertNull(parsePairing("PHONEMOUSE:1:$host:$code"))
        }
    }

    @Test fun rejectsLinksOtherVersionsAndDamagedSecrets() {
        val valid = "PHONEMOUSE:1:192.168.1.12:$code"
        for (payload in listOf("", "https://example.org/", "WIFI:T:WPA;S:foo;;",
            valid.replace(":1:", ":2:"), valid + ":extra", valid + "\n", valid.dropLast(1),
            valid.lowercase(), valid.replace("Z", "0"), "A".repeat(5000))) {
            assertNull(parsePairing(payload))
        }
        assertNull(readQr(ByteArray(128 * 128), 128, 128))
        assertNull(readQr(ByteArray(10), 128, 128))
    }

    @Test fun readsReceiverQrAtFourOrientations() {
        val file = System.getenv("PHONEMOUSE_FIXTURE")
        assumeTrue(!file.isNullOrBlank())
        val process = ProcessBuilder("python", file!!, "qr")
            .redirectError(ProcessBuilder.Redirect.INHERIT).start()
        var pixels = process.inputStream.use { it.readBytes() }
        assertEquals(0, process.waitFor())
        val side = sqrt(pixels.size.toDouble()).toInt()
        assertTrue(side >= 120 && side * side == pixels.size)
        repeat(4) {
            val result = parsePairing(readQr(pixels, side, side)!!)!!
            assertEquals("192.168.100.120", result.host)
            assertEquals(code, result.code)
            pixels = ByteArray(pixels.size) { i -> pixels[(side - 1 - i % side) * side + i / side] }
        }
    }
}
