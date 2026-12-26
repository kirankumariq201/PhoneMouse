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
    fun flushInto(other: MotionBuffer) {
        other.add(x, y)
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

internal enum class Action(val wire: String) {
    LEFT("left"), RIGHT("right"), DOWN("down"), UP("up"),
    ENTER("enter"), COPY("copy"), PASTE("paste"), DELETE("delete"), BACKSPACE("backspace")
}

internal sealed interface Command {
    class Motion(val delta: MotionBuffer = MotionBuffer()) : Command
    class Wheel(var steps: Int) : Command
    class Button(val key: Action) : Command
    class Text(val value: String) : Command
}

/** Only adjacent pointer samples merge. A click or drag boundary always keeps its order. */
internal class Inputs {
    private val queue = ArrayDeque<Command>()

    @Synchronized fun add(event: Command): Boolean {
        val tail = queue.lastOrNull()
        if (event is Command.Wheel && tail is Command.Wheel) {
            tail.steps = (tail.steps + event.steps).coerceIn(-6, 6)
            return true
        }
        if (queue.size >= 24) return false
        queue.addLast(event)
        return true
    }

    @Synchronized fun insert(text: String): Boolean {
        val parts = textChunks(text)
        if (parts.isEmpty() || queue.size + parts.size > 24) return false
        for (part in parts) queue.addLast(Command.Text(part))
        return true
    }

    @Synchronized fun move(x: Float, y: Float): Boolean {
        val motion = queue.lastOrNull() as? Command.Motion ?: Command.Motion().also {
            if (!add(it)) return false
        }
        motion.delta.add(x, y)
        return true
    }

    @Synchronized fun drain(): List<Command> = queue.toList().also { queue.clear() }
}

internal class Session : AutoCloseable {
    private val transport = Transport()
    private val inputs = Inputs()
    private val wake = ArrayBlockingQueue<Unit>(1)
    @Volatile private var running = true
    @Volatile private var overflow = false

    val typingAllowed: Boolean get() = transport.typingAllowed

    private var held = false
    private var lastBackspace: Long? = null

    @Synchronized fun type(text: String): Boolean {
        if (!running || held || !typingAllowed || !inputs.insert(text)) return false
        signal(true)
        return true
    }

    fun move(dx: Float, dy: Float) = signal(inputs.move(dx, dy))
    @Synchronized fun action(key: Action) {
        if (!running || (held && key != Action.UP) || (!held && key == Action.UP)) return
        if (key == Action.ENTER && !typingAllowed) return
        if (key == Action.BACKSPACE) {
            // Some phone keyboards accelerate held Delete past the receiver's budget.
            val now = System.nanoTime()
            if (lastBackspace?.let { now - it < 60_000_000L } == true) return
            lastBackspace = now
        }
        held = key == Action.DOWN
        signal(inputs.add(Command.Button(key)))
    }

    @Synchronized fun scroll(steps: Int) {
        if (!held) signal(inputs.add(Command.Wheel(steps.coerceIn(-6, 6))))
    }

    private fun signal(accepted: Boolean) {
        if (!accepted) overflow = true
        wake.offer(Unit)
    }

    fun start(address: InetAddress, code: String, ready: () -> Unit, failed: (String) -> Unit) {
        thread(name = "PhoneMouse", isDaemon = true) {
            var paired = false
            try {
                transport.connect(address, code)
                if (!running) return@thread
                paired = true
                ready()
                var nextPing = System.nanoTime() + 1_000_000_000L
                var nextFrame = System.nanoTime()
                val residual = MotionBuffer()
                while (running) {
                    val wait = (nextPing - System.nanoTime()).coerceAtLeast(0L)
                    if (wake.poll(wait, TimeUnit.NANOSECONDS) != null) {
                        val delay = nextFrame - System.nanoTime()
                        if (delay > 0) TimeUnit.NANOSECONDS.sleep(delay)
                        check(!overflow)
                        for (command in inputs.drain()) {
                            if (!running) return@thread
                            when (command) {
                                is Command.Motion -> {
                                    command.delta.flushInto(residual)
                                    val (x, y) = residual.take()
                                    if (x != 0 || y != 0) transport.move(x, y)
                                }
                                is Command.Button -> transport.action(command.key)
                                is Command.Text -> transport.text(command.value)
                                is Command.Wheel -> if (command.steps != 0) transport.scroll(command.steps)
                            }
                        }
                        nextFrame = System.nanoTime() + 16_000_000L
                    }
                    if (running && System.nanoTime() >= nextPing) {
                        transport.ping()
                        nextPing = System.nanoTime() + 1_000_000_000L
                    }
                }
            } catch (e: Exception) {
                if (running) failed(when {
                    paired -> "Connection lost. Restart the receiver for a new code."
                    e is SSLException -> "Couldn’t verify the laptop. Check the code and device clocks."
                    e is EOFException -> "Pairing rejected. Check the code and use the Windows 0.4 receiver."
                    e is ConnectException || e is SocketTimeoutException ->
                        "Laptop unreachable. Check Wi-Fi, the IPv4 address and receiver."
                    else -> "Couldn’t connect. Check the network and Windows receiver version."
                })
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
