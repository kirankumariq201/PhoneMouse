package com.phonemouse.app

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class EditingTest {
    @Test fun selectionStaysDownAcrossStrokesAndEndsOnce() {
        val output = mutableListOf<Any>()
        val selection = Selection { output.add(it) }
        selection.start()
        selection.start()
        repeat(2) {
            val stroke = Gesture(0, { dx, _ -> output.add(dx) }, {}, {})
            stroke.sample(32, 1, 16f, 0f)
            stroke.finish(140)
            assertTrue(selection.held)
        }
        selection.finish()
        selection.finish()
        assertEquals(listOf(Action.DOWN, 16f, 16f, Action.UP), output)
    }

    @Test fun stillHoldBeforeMotionAndCancellation() {
        val output = mutableListOf<Any>()
        val g = Gesture(0, { dx, _ -> output.add(dx) }, {}, { output.add(it) })
        g.sample(40, 1, 1f, 0f)
        g.hold()
        g.hold()
        assertTrue(g.dragging)
        g.sample(440, 1, 2f, 0f)
        g.cancel()
        g.finish(600)
        assertEquals(listOf(Action.DOWN, 2f, Action.UP), output)
    }

    @Test fun backspaceTapHoldAndRelease() = runBlocking {
        for (count in listOf(1, 5)) {
            val waits = mutableListOf<Long>()
            var taps = 0
            val held = launch(start = CoroutineStart.UNDISPATCHED) {
                repeatBackspace({ wait ->
                    waits.add(wait)
                    if (waits.size == count) awaitCancellation()
                }) { taps++ }
            }
            held.cancelAndJoin()
            assertEquals(count, taps)
            assertEquals(listOf(420L) + List(count - 1) { 100L }, waits)
        }
    }

    @Test fun unicodeChunksNeverTearSurrogates() {
        val line = "x".repeat(95) + "🙂 తెలుగు " + "界".repeat(250)
        val parts = textChunks(line)
        assertEquals(line, parts.joinToString(""))
        assertTrue(parts.all { it.length <= 96 && it.toByteArray().size <= 288 })
        assertTrue(parts[1].startsWith("🙂"))
        for (bad in listOf("", "x".repeat(385), "a\nb", "\r", "\t", "\u0000", "\ud800", "\u2028")) {
            assertTrue(textChunks(bad).isEmpty())
        }
    }

    @Test fun textQueueIsAtomicAndOrdered() {
        val queue = Inputs()
        repeat(23) { queue.add(Command.Button(Action.LEFT)) }
        assertFalse(queue.insert("a".repeat(97)))
        assertEquals(23, queue.drain().size)
        assertTrue(queue.insert("b".repeat(97)))
        queue.add(Command.Button(Action.ENTER))
        val parts = queue.drain()
        assertEquals(3, parts.size)
        assertEquals("b".repeat(96), (parts[0] as Command.Text).value)
        assertEquals("b", (parts[1] as Command.Text).value)
        assertEquals(Action.ENTER, (parts[2] as Command.Button).key)
    }
}
