package com.phonemouse.app

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.TimeUnit

class TransportTest {
    @Test fun privateAddressOnly() {
        for (ip in listOf("10.0.0.1", "172.16.0.1", "192.168.8.1")) {
            assertEquals(ip, privateIp(ip)?.hostAddress)
        }
        for (ip in listOf("127.0.0.1", "0.0.0.0", "example.com", "8.8.8.8", "172.32.0.1",
            "10.0.256.1", "10.2.3", "10.0.0.-1", "10.01.0.1")) {
            assertNull(privateIp(ip))
        }
    }

    @Test fun codeAndPin() {
        assertTrue(validCode(cleanCode("abcd efgh-ijkl mnop qrst uvwx yz23 4567")))
        assertFalse(validCode("0".repeat(32)))
        assertFalse(validCode("A".repeat(31)))
        assertEquals("XJ4BNP4PAHH6UQKBIDPF3LRC", certificatePin("abc".toByteArray()))
    }

    @Test fun motionBuffer() {
        val buffer = MotionBuffer()
        buffer.add(.25f, -.5f)
        assertEquals(0 to 0, buffer.take())
        buffer.add(.75f, -.5f)
        assertEquals(1 to -1, buffer.take())
        buffer.add(500f, -220f)
        assertEquals(200 to -200, buffer.take())
        assertEquals(0 to 0, buffer.take())
    }

    @Test fun movementAndHeartbeat() = fixture("ok")
    @Test fun typingDisabled() = fixture("touch")
    @Test fun pauseWithoutReplayAndExplicitResume() = fixture("switch")
    @Test fun incorrectPin() = fixture("pin")
    @Test fun incorrectToken() = fixture("token")

    private fun fixture(mode: String) {
        val file = System.getenv("PHONEMOUSE_FIXTURE")
        assumeTrue("Set PHONEMOUSE_FIXTURE to tests/fixture.py to run with Python", !file.isNullOrBlank())
        val server = ProcessBuilder("python", file!!, mode)
            .redirectError(ProcessBuilder.Redirect.INHERIT).start()
        try {
            val parts = server.inputStream.bufferedReader().readLine().split(" ")
            val port = parts[0].toInt()
            val code = parts[1].toCharArray()
            if (mode == "pin" || mode == "token") {
                val i = if (mode == "pin") 0 else 31
                code[i] = if (code[i] == 'A') 'B' else 'A'
            }
            Transport().use { client ->
                val connect = { client.connect(InetAddress.getByName("127.0.0.1"), String(code), port) }
                if (mode == "ok") {
                    connect()
                    client.move(43, -12)
                    client.action(Action.LEFT)
                    client.action(Action.RIGHT)
                    client.scroll(-2)
                    client.action(Action.DOWN)
                    client.action(Action.UP)
                    client.action(Action.COPY)
                    client.action(Action.PASTE)
                    client.action(Action.DELETE)
                    client.action(Action.BACKSPACE)
                    assertTrue(client.typingAllowed)
                    assertTrue(client.edit(EditKey.OPEN))
                    assertTrue(client.edit(EditKey.SELECT_WORD_LEFT))
                    assertTrue(client.text("Hi తెలుగు 🙂"))
                    assertTrue(client.text("త".repeat(384)))
                    assertTrue(client.edit(EditKey.ENTER))
                    assertTrue(client.edit(EditKey.CLOSE))
                    assertTrue(client.ping())
                } else if (mode == "switch") {
                    connect()
                    assertTrue(client.edit(EditKey.OPEN))
                    assertFalse(client.text("blocked"))
                    assertFalse(client.edit(EditKey.BACKSPACE))
                    assertFalse(client.ping())
                    assertFalse(client.edit(EditKey.RESUME))
                    assertTrue(client.edit(EditKey.RESUME))
                    assertTrue(client.text("confirmed"))
                    assertTrue(client.edit(EditKey.CLOSE))
                    assertTrue(client.ping())
                } else if (mode == "touch") {
                    connect()
                    assertFalse(client.typingAllowed)
                    assertThrows(IllegalStateException::class.java) { client.text("blocked") }
                    assertThrows(IllegalStateException::class.java) { client.edit(EditKey.OPEN) }
                    client.ping()
                } else {
                    assertThrows(IOException::class.java) { connect() }
                }
            }
            assertTrue(server.waitFor(6, TimeUnit.SECONDS))
            assertEquals(0, server.exitValue())
        } finally {
            server.destroyForcibly()
        }
    }
}
