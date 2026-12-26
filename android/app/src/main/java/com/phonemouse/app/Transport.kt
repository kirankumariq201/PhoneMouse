package com.phonemouse.app

import java.io.BufferedInputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.Base64
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

internal const val PORT = 5050
private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

internal fun privateIp(text: String): InetAddress? {
    val fields = text.trim().split('.')
    if (fields.size != 4) return null
    val parts = fields.map {
        val octet = it.toIntOrNull() ?: return null
        if (octet !in 0..255 || octet.toString() != it) return null
        octet
    }
    if (parts[0] != 10 && !(parts[0] == 172 && parts[1] in 16..31) &&
        !(parts[0] == 192 && parts[1] == 168)) return null
    // Build the address directly to avoid a DNS lookup.
    return InetAddress.getByAddress(ByteArray(4) { parts[it].toByte() })
}

internal fun cleanCode(value: String): String =
    value.filterNot { it.isWhitespace() || it == '-' }.uppercase(Locale.ROOT)

internal fun validCode(value: String): Boolean =
    value.length == 32 && value.all { it in ALPHABET }

internal fun certificatePin(encoded: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(encoded)
    return buildString {
        var bits = 0
        var accumulator = 0
        // Base32 of the first 15 digest bytes, exactly 24 characters.
        for (i in 0 until 15) {
            accumulator = (accumulator shl 8) or (digest[i].toInt() and 255)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                append(ALPHABET[(accumulator ushr bits) and 31])
            }
        }
    }
}

private class PinnedTrust(private val pin: String) : X509TrustManager {
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        throw CertificateException("Client certificates are unsupported")
    }

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("Missing certificate")
        if (certificatePin(leaf.encoded) != pin) throw CertificateException("Pairing pin mismatch")
        leaf.checkValidity()
    }
}

/** Confine all operations except close() to the connection worker. */
internal class Transport : AutoCloseable {
    private val socket = Socket()
    private lateinit var tls: SSLSocket
    private lateinit var input: BufferedInputStream
    private var sequence = 0L
    var typingAllowed = false
        private set

    fun connect(address: InetAddress, code: String, port: Int = PORT) {
        require(validCode(code))
        val context = SSLContext.getInstance("TLS")
        context.init(null, arrayOf(PinnedTrust(code.take(24))), null)
        socket.tcpNoDelay = true
        socket.connect(InetSocketAddress(address, port), 4500)
        socket.soTimeout = 4000
        tls = context.socketFactory.createSocket(socket, address.hostAddress, port, true) as SSLSocket
        tls.enabledProtocols = tls.supportedProtocols.filter {
            it == "TLSv1.2" || it == "TLSv1.3"
        }.toTypedArray()
        tls.soTimeout = 4000
        tls.startHandshake()
        input = BufferedInputStream(tls.inputStream)
        send("""{"type":"auth","protocol":"pad5","token":"%s"}""".replace("%s", code.takeLast(8)))
        typingAllowed = when (response()) {
            """{"status":"kbd5"}""" -> true
            """{"status":"pad5"}""" -> false
            else -> throw IOException("Incompatible receiver")
        }
    }

    fun move(dx: Int, dy: Int) {
        require(dx in -200..200 && dy in -200..200)
        sequence++
        send("""{"type":"move","seq":$sequence,"dx":$dx,"dy":$dy}""")
    }

    fun action(key: Action) {
        sequence++
        val wire = key.wire
        send("""{"type":"action","seq":$sequence,"name":"$wire"}""")
    }

    fun edit(key: EditKey): Boolean {
        check(typingAllowed)
        sequence++
        send("""{"type":"edit","seq":$sequence,"name":"${key.wire}"}""")
        return acknowledged()
    }

    fun text(value: String): Boolean {
        check(typingAllowed)
        require(validLine(value))
        val data = Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))
        sequence++
        send("""{"type":"text","seq":$sequence,"data":"$data"}""")
        return acknowledged()
    }

    private fun acknowledged(): Boolean = when (response()) {
        """{"status":"applied"}""" -> true
        """{"status":"paused"}""" -> false
        else -> throw IOException("Unexpected keyboard reply")
    }

    fun scroll(steps: Int) {
        require(steps != 0 && steps in -6..6)
        sequence++
        send("""{"type":"scroll","seq":$sequence,"steps":$steps}""")
    }

    fun ping(): Boolean {
        sequence++
        send("""{"type":"ping","seq":$sequence}""")
        return when (response()) {
            """{"status":"pong"}""" -> true
            """{"status":"paused"}""" -> false
            else -> throw IOException("Invalid heartbeat")
        }
    }

    private fun send(frame: String) {
        tls.outputStream.write((frame + "\n").toByteArray(Charsets.US_ASCII))
    }

    private fun response(): String {
        val line = StringBuilder()
        repeat(48) {
            when (val next = input.read()) {
                -1 -> throw EOFException("Receiver closed the connection")
                10 -> return line.toString()
                in 32..126 -> line.append(next.toChar())
                else -> throw IOException("Invalid response")
            }
        }
        throw IOException("Response too long")
    }

    override fun close() {
        runCatching { socket.close() }
    }
}
