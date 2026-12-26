package com.phonemouse.app

import org.junit.Assert.*
import org.junit.Test

class GestureTest {
    private val output = mutableListOf<Any>()
    private fun touch() = Gesture(0L, { x,y -> output.add(x to y) },
        { output.add(it) }, { output.add(it) })

    @Test fun twoQuickTapsSendTwoLeftClicks() {
        repeat(2) {
            val tap = touch()
            tap.sample(25, 1, .3f, 0f)
            tap.finish(110)
        }
        assertEquals(listOf(Action.LEFT, Action.LEFT), output)
    }

    @Test fun twoFingerTapWithStaggeredLift() {
        val tap = touch()
        tap.sample(50, 2, 0f, .1f)
        tap.sample(120, 1, 15f, 20f)
        tap.finish(140)
        assertEquals(listOf(Action.RIGHT), output)
    }

    @Test fun scrollingNeverClicksOrMoves() {
        val gesture = touch()
        gesture.sample(10, 2, 0f, -19f)
        gesture.sample(20, 2, 1f, 38f)
        gesture.sample(40, 1, 20f, 4f)
        gesture.finish(90)
        assertEquals(listOf(-1, 2), output)
    }

    @Test fun slidingDoesNotClick() {
        val gesture = touch()
        gesture.sample(15, 1, 12f, -5f)
        gesture.finish(100)
        assertEquals(listOf(12f to -5f), output)
    }

    @Test fun dragReleasesOnceOnCancelOrLift() {
        for (cancel in listOf(true, false)) {
            output.clear()
            val drag = touch()
            drag.sample(450, 1, 8f, 0f)
            if (cancel) drag.cancel() else drag.finish(600)
            drag.cancel()
            assertEquals(listOf(Action.DOWN, 8f to 0f, Action.UP), output)
        }
    }

    @Test fun thirdFingerSuppressesClick() {
        val touch = touch()
        touch.sample(40, 3, 0f, 0f)
        touch.finish(180)
        assertTrue(output.isEmpty())
    }

    @Test fun pointerUpdatesKeepTheirOrderAroundClicks() {
        val queue = Inputs()
        queue.move(1f, 2f)
        queue.move(2f, 1f)
        queue.add(Command.Button(Action.LEFT))
        queue.move(-5f, -2f)
        val events = queue.drain()
        assertEquals(3, events.size)
        assertEquals(3 to 3, (events[0] as Command.Motion).delta.take())
        assertEquals(Action.LEFT, (events[1] as Command.Button).key)
        assertEquals(-5 to -2, (events[2] as Command.Motion).delta.take())
        assertTrue(queue.drain().isEmpty())
    }
}
