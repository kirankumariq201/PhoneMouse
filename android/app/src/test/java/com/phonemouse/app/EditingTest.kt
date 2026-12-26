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

    @Test fun unicodeLineIsBoundedAndNeverTearsSurrogates() {
        val line = "x".repeat(95) + "🙂 తెలుగు " + "界".repeat(250)
        assertTrue(validLine(line))
        assertTrue(validLine("🙂".repeat(192)))
        assertFalse(validLine("🙂".repeat(193)))
        for (bad in listOf("", "x".repeat(385), "a\nb", "\r", "\t", "\u0000", "\ud800", "\u2028")) {
            assertFalse(validLine(bad))
        }
    }

    @Test fun textQueueIsAtomicAndOrdered() {
        val queue = Inputs()
        repeat(24) { queue.add(Command.Button(Action.LEFT)) }
        assertFalse(queue.insert("a".repeat(97), 1))
        assertEquals(24, queue.drain().size)
        assertTrue(queue.insert("b".repeat(384), 1))
        queue.add(Command.Key(EditKey.ENTER, 1))
        val parts = queue.drain()
        assertEquals(2, parts.size)
        assertEquals("b".repeat(384), (parts[0] as Command.Text).value)
        assertEquals(EditKey.ENTER, (parts[1] as Command.Key).key)
    }

    @Test fun editorArrowMappings() {
        for (words in listOf(true, false)) for (select in listOf(true, false))
            for (left in listOf(true, false)) {
                val expected = (if (select) "select_" else "") + (if (words) "word_" else "char_") +
                    (if (left) "left" else "right")
                assertEquals(expected, arrowKey(words, select, left).wire)
            }
    }
}
