package com.phonemouse.app

import java.io.EOFException
import java.net.ConnectException
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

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
    COPY("copy"), PASTE("paste"), DELETE("delete"), BACKSPACE("backspace")
}

internal sealed interface Command {
    class Motion(val delta: MotionBuffer = MotionBuffer()) : Command
    class Wheel(var steps: Int) : Command
    class Button(val key: Action) : Command
    class Key(val key: EditKey, val generation: Long, val created: Long = System.nanoTime()) : Command
    class Text(val value: String, val generation: Long, val ack: ((Boolean) -> Unit)?) : Command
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

    @Synchronized fun insert(text: String, generation: Long, ack: ((Boolean) -> Unit)? = null) =
        validLine(text) && add(Command.Text(text, generation, ack))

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
    private val window = MutableStateFlow(WindowState.CLOSED)
    val windowState = window.asStateFlow()
    @Volatile private var generation = 0L

    @Synchronized fun type(text: String, ack: ((Boolean) -> Unit)? = null): Boolean {
        if (!running || held || !typingAllowed || window.value != WindowState.READY ||
            !inputs.insert(text, generation, ack)) return false
        signal(true)
        return true
    }

    @Synchronized fun edit(key: EditKey) {
        if (!running || !typingAllowed) return
        when (key) {
            EditKey.OPEN -> {
                if (window.value != WindowState.CLOSED) return
                if (held) action(Action.UP)
                generation++
                window.value = WindowState.CHECKING
            }
            EditKey.CLOSE -> {
                if (window.value == WindowState.CLOSED) return
                generation++
                window.value = WindowState.CLOSED
            }
            EditKey.RESUME -> {
                if (window.value != WindowState.PAUSED) return
                generation++
                window.value = WindowState.CHECKING
            }
            else -> if (window.value != WindowState.READY ||
                (key == EditKey.BACKSPACE && tooSoon())) return
        }
        signal(inputs.add(Command.Key(key, generation)))
    }

    private fun tooSoon(): Boolean {
        val now = System.nanoTime()
        if (lastBackspace?.let { now - it < 60_000_000L } == true) return true
        lastBackspace = now
        return false
    }

    @Synchronized private fun result(id: Long, ok: Boolean) {
        if (generation == id && window.value != WindowState.CLOSED) {
            window.value = if (ok) WindowState.READY else WindowState.PAUSED
        }
    }

    @Synchronized fun move(dx: Float, dy: Float) {
        if (window.value == WindowState.CLOSED) signal(inputs.move(dx, dy))
    }
    @Synchronized fun action(key: Action) {
        if (!running || (held && key != Action.UP) || (!held && key == Action.UP)) return
        if (window.value != WindowState.CLOSED || (key == Action.BACKSPACE && tooSoon())) return
        held = key == Action.DOWN
        signal(inputs.add(Command.Button(key)))
    }

    @Synchronized fun scroll(steps: Int) {
        if (!held && window.value == WindowState.CLOSED)
            signal(inputs.add(Command.Wheel(steps.coerceIn(-6, 6))))
    }

    private fun signal(accepted: Boolean) {
        if (!accepted) overflow = true
        wake.offer(Unit)
    }

    fun start(address: InetAddress, code: String, ready: () -> Unit, failed: (String) -> Unit) {
        thread(name = "MouseMobile", isDaemon = true) {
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
                                is Command.Key -> {
                                    val control = command.key == EditKey.OPEN || command.key == EditKey.CLOSE ||
                                        command.key == EditKey.RESUME
                                    // Never replay queued keystrokes after a pause, close or resume.
                                    if (!control && (command.generation != generation ||
                                            window.value != WindowState.READY ||
                                            System.nanoTime() - command.created > 350_000_000L)) continue
                                    result(command.generation, transport.edit(command.key))
                                }
                                is Command.Text -> {
                                    val current = command.generation == generation && window.value == WindowState.READY
                                    val ok = current && transport.text(command.value)
                                    if (current) result(command.generation, ok)
                                    command.ack?.invoke(ok)
                                }
                                is Command.Wheel -> if (command.steps != 0) transport.scroll(command.steps)
                            }
                        }
                        nextFrame = System.nanoTime() + 16_000_000L
                    }
                    if (running && System.nanoTime() >= nextPing) {
                        val id = generation
                        if (!transport.ping() && window.value == WindowState.READY) result(id, false)
                        nextPing = System.nanoTime() + 1_000_000_000L
                    }
                }
            } catch (e: Exception) {
                if (running) failed(when {
                    paired -> "Connection lost. Restart the receiver for a new code."
                    e is SSLException -> "Couldn’t verify the laptop. Check the code and device clocks."
                    e is EOFException -> "Pairing rejected. Check the code and use the Mouse Mobile receiver."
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
