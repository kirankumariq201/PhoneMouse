package com.phonemouse.app

import android.content.Context
import android.graphics.Color as AndroidColor
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Only this focused field receives keyboard edits. Never query other apps or the clipboard. */
private class PhoneEditor(
    context: Context,
    private val client: Session,
    private val draft: Boolean,
    private val busy: (Boolean) -> Unit,
    private val report: (String) -> Unit
) : EditText(context) {
    private var active = true
    private var clearing = false
    private var pending = false
    private val commit = Runnable { if (!draft && hasFocus()) flush(false) }

    init {
        isSaveEnabled = false
        importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        importantForContentCapture = IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
        setSingleLine(true)
        inputType = InputType.TYPE_CLASS_TEXT or
            (if (draft) InputType.TYPE_TEXT_FLAG_AUTO_CORRECT else InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        setBackgroundColor(AndroidColor.TRANSPARENT)
        hint = if (draft) "Draft • Review before inserting" else "Live • Type on Windows"
        setPadding((12 * resources.displayMetrics.density).toInt(), 0, 8, 0)
        textSize = 16f
        filters = arrayOf(InputFilter { source, start, end, dest, dstart, dend ->
            if (clearing || !active) return@InputFilter null
            if (pending || (!draft && client.windowState.value != WindowState.READY))
                return@InputFilter dest.subSequence(dstart, dend)
            if (end == start) return@InputFilter null
            val value = source.subSequence(start, end).toString()
            if (dest.length - (dend - dstart) + value.length > MAX_INSERT || !validLine(value)) {
                report("Use one line of up to 384 characters.")
                dest.subSequence(dstart, dend)
            } else null
        })
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (active && !clearing && !draft) {
                    removeCallbacks(commit)
                    post(commit)
                }
            }
        })
        setOnEditorActionListener { _, action, event ->
            if (action == EditorInfo.IME_ACTION_DONE || event?.keyCode == KeyEvent.KEYCODE_ENTER) {
                if (event == null || event.action == KeyEvent.ACTION_DOWN) {
                    // The IME's Done must never submit a form or send a chat on Windows.
                    if (!draft) flush(true)
                    context.getSystemService(InputMethodManager::class.java)
                        ?.hideSoftInputFromWindow(windowToken, 0)
                }
                true
            } else false
        }
    }

    fun show() {
        if (!active || !isAttachedToWindow) return
        requestFocus()
        context.getSystemService(InputMethodManager::class.java)?.showSoftInput(this, 0)
    }

    fun flush(explicit: Boolean): Boolean {
        if (!active || pending || client.windowState.value != WindowState.READY) return false
        val value = editableText
        if (value.isEmpty()) return true
        if (!explicit && BaseInputConnection.getComposingSpanStart(value) >= 0) return false
        if (draft) {
            val sent = value.toString()
            val queued = client.type(sent) { applied ->
                post {
                    if (active) {
                        pending = false
                        busy(false)
                        if (!applied) report("Draft kept on phone. Check the window and retry.")
                        else if (sent == editableText.toString()) resetField()
                        else report("Earlier draft sent. Review your changes.")
                    }
                }
            }
            pending = queued
            busy(queued)
            report(if (queued) "" else "Draft kept on phone. Try again.")
            return queued
        }
        if (!client.type(value.toString())) {
            report("Text was not queued. Check the connection or shorten the draft.")
            return false
        }
        resetField()
        return true
    }

    private fun resetField() {
        clearing = true
        try {
            BaseInputConnection.removeComposingSpans(editableText)
            editableText.clear()
        } finally {
            clearing = false
        }
        report("")
    }

    fun enter() {
        if (active && !draft && flush(true)) client.edit(EditKey.ENTER)
    }

    private fun remoteBackspace(): Boolean {
        if (!active || !hasFocus() || draft || length() != 0) return false
        client.edit(EditKey.BACKSPACE)
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DEL && remoteBackspace()) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onCreateInputConnection(info: EditorInfo): InputConnection? {
        val target = super.onCreateInputConnection(info) ?: return null
        return object : InputConnectionWrapper(target, false) {
            override fun finishComposingText(): Boolean {
                val done = super.finishComposingText()
                if (!draft && active) post(commit)
                return done
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (beforeLength == 1 && afterLength == 0 && remoteBackspace()) return true
                return super.deleteSurroundingText(beforeLength, afterLength)
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                if (beforeLength == 1 && afterLength == 0 && remoteBackspace()) return true
                return super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
            }
        }
    }

    fun dispose(hide: Boolean) {
        if (!active) return
        active = false
        removeCallbacks(commit)
        if (hide) context.getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(windowToken, 0)
        clearFocus()
        text.clear()
    }
}

@Composable
private fun EditStrip(client: Session, enabled: Boolean, beforeEdit: () -> Boolean) {
    var words by remember { mutableStateOf(true) }
    var selecting by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme
    val unit = if (words) "word" else "character"
    val verb = if (selecting) "Select" else "Move"
    @Composable fun Arrow(left: Boolean) {
        val direction = if (left) "left" else "right"
        FilledTonalButton(
            onClick = { if (beforeEdit()) client.edit(arrowKey(words, selecting, left)) },
            enabled = enabled, contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(48.dp).semantics { contentDescription = "$verb one $unit $direction" },
            shape = RoundedCornerShape(14.dp)
        ) { Text(if (left) "←" else "→", fontSize = 22.sp) }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        Arrow(true)
        TextButton(onClick = { words = !words }, contentPadding = PaddingValues(horizontal = 7.dp),
            modifier = Modifier.semantics { contentDescription = "Step by $unit. Tap to change." }) {
            Text(if (words) "Word" else "Char")
        }
        FilledTonalButton(onClick = { selecting = !selecting },
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = if (selecting) color.primary else color.surfaceVariant,
                contentColor = if (selecting) color.onPrimary else color.onSurface),
            contentPadding = PaddingValues(horizontal = 10.dp),
            shape = RoundedCornerShape(14.dp)) {
            Text(if (selecting) "✓ Select" else "Select")
        }
        Arrow(false)
        TextButton(onClick = { if (beforeEdit()) client.edit(EditKey.COPY) }, enabled = enabled,
            contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Copy") }
    }
}

@Composable
internal fun TypingPanel(client: Session, close: () -> Unit) {
    val context = LocalContext.current
    val color = MaterialTheme.colorScheme
    var draft by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }
    val state by client.windowState.collectAsState()
    val ready = state == WindowState.READY && !pending
    DisposableEffect(client) {
        client.edit(EditKey.OPEN)
        onDispose { client.edit(EditKey.CLOSE) }
    }
    val field = remember(context, client, draft) {
        PhoneEditor(context, client, draft, { pending = it }) { message = it }
    }
    val exit = { field.dispose(true); close() }
    BackHandler(onBack = exit)
    DisposableEffect(field) { onDispose { field.dispose(false) } }

    if (state == WindowState.PAUSED) {
        AlertDialog(onDismissRequest = {},
            title = { Text("Typing paused") },
            text = {
                Text("Return to the original Windows window and release keyboard modifiers. " +
                    (if (draft) "Check the draft before inserting again." else "Check your last few letters. Blocked input won’t replay.") +
                    " To change windows, close and reopen Keyboard.")
            },
            confirmButton = { TextButton(onClick = { client.edit(EditKey.RESUME) }) { Text("Resume") } },
            dismissButton = { TextButton(onClick = exit) { Text(if (draft) "Discard & close" else "Close") } })
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 2.dp)) {
        val compact = maxHeight < 260.dp
        val showStatus = maxHeight >= 186.dp
        val short = maxHeight < 164.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            if (!compact) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center) {
                    Text(if (draft) "Draft on phone" else "Live typing",
                        style = MaterialTheme.typography.headlineSmall)
                    Text(if (draft) "Review a line on your phone. Insert replaces selected text."
                        else "Committed text goes to the Windows window you started in.",
                        style = MaterialTheme.typography.bodyMedium, color = color.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    Text("Use the arrows to move by word. Turn on Select to highlight. Tap Word for smaller steps.",
                        style = MaterialTheme.typography.bodyMedium, color = color.onSurfaceVariant)
                }
            }
            if (showStatus) {
                Text(when {
                    message.isNotEmpty() -> message
                    pending -> "Waiting for Windows…"
                    ready -> "Window linked  •  Check the active tab and field"
                    else -> "Checking window…"
                }, color = if (message.isNotEmpty()) color.error else color.primary,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                key(field) {
                    AndroidView(factory = {
                        field.apply { post { field.show() } }
                    }, update = {
                        it.setTextColor(color.onSurface.toArgb())
                        it.setHintTextColor(color.onSurfaceVariant.toArgb())
                    }, modifier = Modifier.weight(1f).height(52.dp)
                        .background(color.surfaceVariant, RoundedCornerShape(14.dp)))
                }
                TextButton(onClick = exit, enabled = !pending, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Close") }
            }
            val beforeEdit = { draft || field.flush(true) }
            if (!short) EditStrip(client, ready, beforeEdit)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        if (field.length() != 0) {
                            message = if (draft) "Insert or clear your draft first." else "Finish the current word first."
                        } else {
                            message = ""
                            draft = !draft
                        }
                    }, enabled = !pending, contentPadding = PaddingValues(horizontal = 4.dp)
                ) { Text(if (draft) "Go live" else "Draft") }
                TextButton(onClick = { field.show() }, contentPadding = PaddingValues(horizontal = 2.dp)) {
                    Text("Show keys")
                }
                if (!draft) RepeatBackspace(client, Modifier.size(48.dp), enabled = ready, inKeyboard = true)
                Button(onClick = { if (draft) field.flush(true) else field.enter() }, enabled = ready,
                    contentPadding = PaddingValues(horizontal = 14.dp)) { Text(if (draft) "Insert" else "Enter") }
                if (short) Box(Modifier.width(330.dp)) { EditStrip(client, ready, beforeEdit) }
            }
        }
    }
}
