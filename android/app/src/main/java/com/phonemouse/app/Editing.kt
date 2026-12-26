package com.phonemouse.app

internal const val MAX_INSERT = 384
internal const val REPEAT_DELAY = 420L
internal const val REPEAT_INTERVAL = 100L

internal enum class WindowState { CLOSED, CHECKING, READY, PAUSED }

internal enum class EditKey(val wire: String) {
    OPEN("open"), RESUME("resume"), CLOSE("close"),
    BACKSPACE("backspace"), ENTER("enter"), COPY("copy"),
    CHAR_LEFT("char_left"), CHAR_RIGHT("char_right"),
    WORD_LEFT("word_left"), WORD_RIGHT("word_right"),
    SELECT_CHAR_LEFT("select_char_left"), SELECT_CHAR_RIGHT("select_char_right"),
    SELECT_WORD_LEFT("select_word_left"), SELECT_WORD_RIGHT("select_word_right")
}

internal fun arrowKey(words: Boolean, selecting: Boolean, left: Boolean): EditKey = when {
    words && selecting -> if (left) EditKey.SELECT_WORD_LEFT else EditKey.SELECT_WORD_RIGHT
    words -> if (left) EditKey.WORD_LEFT else EditKey.WORD_RIGHT
    selecting -> if (left) EditKey.SELECT_CHAR_LEFT else EditKey.SELECT_CHAR_RIGHT
    else -> if (left) EditKey.CHAR_LEFT else EditKey.CHAR_RIGHT
}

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
internal fun validLine(text: String): Boolean {
    if (text.length !in 1..MAX_INSERT) return false
    var pos = 0
    while (pos < text.length) {
        val code = Character.codePointAt(text, pos)
        if (Character.isISOControl(code) || code in 0xd800..0xdfff ||
            code == 0x2028 || code == 0x2029) return false
        pos += Character.charCount(code)
    }
    return true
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
