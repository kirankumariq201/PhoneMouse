package com.phonemouse.app

import kotlin.math.hypot

/** One contact sequence, from first finger down until all fingers lift. Units are dp. */
internal class Gesture(
    private val start: Long,
    private val move: (Float, Float) -> Unit,
    private val wheel: (Int) -> Unit,
    private val button: (Action) -> Unit
) {
    private var peak = 1
    private var pendingX = 0f
    private var pendingY = 0f
    private var travel = 0f
    private var wheelY = 0f
    private var moved = false
    private var finished = false
    var dragging = false
        private set

    fun hold() {
        if (finished || moved || peak != 1) return
        moved = true
        dragging = true
        pendingX = 0f
        pendingY = 0f
        button(Action.DOWN)
    }

    fun sample(time: Long, fingers: Int, dx: Float, dy: Float) {
        if (finished) return
        if (fingers >= 3 || (dragging && fingers != 1)) {
            cancel()
            return
        }
        peak = maxOf(peak, fingers)
        if (peak == 2) {
            if (fingers != 2) return // ignore the trailing finger on a two-finger lift
            travel += hypot(dx, dy)
            wheelY += dy
            if (travel >= 6f) moved = true
            val steps = (wheelY / 18f).toInt()
            if (steps != 0) {
                wheel(steps.coerceIn(-6, 6))
                wheelY -= steps * 18f
            }
            return
        }
        pendingX += dx
        pendingY += dy
        if (!moved) {
            if (hypot(pendingX, pendingY) < 4f) return
            moved = true
            if (time - start >= 350) {
                dragging = true
                button(Action.DOWN)
            }
        }
        if (pendingX != 0f || pendingY != 0f) move(pendingX, pendingY)
        pendingX = 0f
        pendingY = 0f
    }

    fun finish(time: Long) {
        if (!finished && !moved && time - start in 0L..300L) {
            button(if (peak == 2) Action.RIGHT else Action.LEFT)
        }
        cancel()
    }

    fun cancel() {
        finished = true
        if (dragging) {
            dragging = false
            button(Action.UP)
        }
    }
}
