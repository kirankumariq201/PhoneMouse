package com.phonemouse.app

internal const val MAX_INSERT = 384
internal const val REPEAT_DELAY = 420L
internal const val REPEAT_INTERVAL = 100L

/** Each repeat is a complete tap. Cancelling at either delay leaves no held key. */
internal suspend fun repeatBackspace(
    pause: suspend (Long) -> Unit,
    tap: () -> Unit
) {
    tap()
    pause(REPEAT_DELAY)
    while (true) {
        tap()
        pause(REPEAT_INTERVAL)
    }
}

/** Single-line printable input. Enter is a separate deliberate action. */
internal fun textChunks(text: String): List<String> {
    if (text.length !in 1..MAX_INSERT) return emptyList()
    val chunks = mutableListOf<String>()
    var start = 0
    var pos = 0
    while (pos < text.length) {
        val code = Character.codePointAt(text, pos)
        if (Character.isISOControl(code) || code in 0xd800..0xdfff ||
            code == 0x2028 || code == 0x2029) return emptyList()
        val size = Character.charCount(code)
        if (pos + size - start > 96) {
            chunks.add(text.substring(start, pos))
            start = pos
        }
        pos += size
    }
    chunks.add(text.substring(start))
    return chunks
}

/** Selection keeps the left button down across multiple strokes. */
internal class Selection(private val emit: (Action) -> Unit) {
    var held = false
        private set

    fun start() {
        if (!held) {
            held = true
            emit(Action.DOWN)
        }
    }

    fun finish() {
        if (held) {
            held = false
            emit(Action.UP)
        }
    }
}
