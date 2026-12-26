package com.phonemouse.app

import java.io.EOFException
import java.net.ConnectException
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.concurrent.thread

/** At most one pending update. Discard excess travel rather than replay late input. */
internal class MotionBuffer {
    private var x = 0f
    private var y = 0f

    @Synchronized
    fun add(dx: Float, dy: Float) {
        if (!dx.isFinite() || !dy.isFinite()) return
        x = (x + dx).coerceIn(-200f, 200f)
        y = (y + dy).coerceIn(-200f, 200f)
    }

    @Synchronized
    fun take(): Pair<Int, Int> {
        val dx = x.toInt()
        val dy = y.toInt()
        x -= dx
        y -= dy
        return dx to dy
    }
}

internal class Session : AutoCloseable {
    private val transport = Transport()
    private val motion = MotionBuffer()
    private val wake = ArrayBlockingQueue<Unit>(1)
    @Volatile private var paired = false
    @Volatile private var started = false
    @Volatile private var onConnected: (() -> Unit)? = null
    @Volatile private var onFailed: ((String) -> Unit)? = null

    val isConnected: Boolean get() = paired

    fun setCallbacks(connected: () -> Unit, failed: (String) -> Unit) {
        onConnected = connected
        onFailed = failed
        if (paired) connected()
    }
    @Volatile private var running = true

    fun move(dx: Float, dy: Float) {
        if (running) {
            motion.add(dx, dy)
            wake.offer(Unit)
        }
    }

    @Synchronized
    fun start(address: InetAddress, code: String) {
        if (started) return
        started = true
        thread(name = "PhoneMouse", isDaemon = true) {
            try {
                transport.connect(address, code)
                if (!running) return@thread
                paired = true
                onConnected?.invoke()
                var nextPing = System.nanoTime() + 1_000_000_000L
                var lastMove = System.nanoTime() - 16_000_000L
                while (running) {
                    val wait = (nextPing - System.nanoTime()).coerceAtLeast(0L)
                    if (wake.poll(wait, TimeUnit.NANOSECONDS) != null) {
                        val delay = 16_000_000L - (System.nanoTime() - lastMove)
                        if (delay > 0L) TimeUnit.NANOSECONDS.sleep(delay)
                        val (dx, dy) = motion.take()
                        if (!running) break
                        if (dx != 0 || dy != 0) {
                            transport.move(dx, dy)
                            lastMove = System.nanoTime()
                        }
                    }
                    if (running && System.nanoTime() >= nextPing) {
                        transport.ping()
                        nextPing = System.nanoTime() + 1_000_000_000L
                    }
                }
            } catch (e: Exception) {
                if (running) {
                    onFailed?.invoke(when {
                        paired -> "Connection lost. Restart the receiver for a new code."
                        e is SSLException -> "Couldn’t verify the laptop. Check the code and device clocks."
                        e is EOFException -> "Pairing rejected. Check the code or restart the receiver."
                        e is ConnectException || e is SocketTimeoutException ->
                            "Laptop unreachable. Check Wi-Fi, the IPv4 address and receiver."
                        else -> "Couldn’t connect. Check the private network and receiver."
                    })
                }
            } finally {
                close()
            }
        }
    }

    override fun close() {
        running = false
        wake.offer(Unit)
        transport.close()
    }
}
