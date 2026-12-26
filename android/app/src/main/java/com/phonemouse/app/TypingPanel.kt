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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Only this focused field receives keyboard edits. Never query other apps or the clipboard. */
private class PhoneEditor(
    context: Context,
    private val client: Session,
    private val draft: Boolean,
    private val report: (String) -> Unit
) : EditText(context) {
    private var active = true
    private var clearing = false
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
        hint = if (draft) "Review before inserting" else "Type in the active Windows app"
        textSize = 16f
        filters = arrayOf(InputFilter { source, start, end, dest, dstart, dend ->
            if (end == start) return@InputFilter null
            val value = source.subSequence(start, end).toString()
            if (dest.length - (dend - dstart) + value.length > MAX_INSERT || textChunks(value).isEmpty()) {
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
        if (!active) return false
        val value = editableText
        if (value.isEmpty()) return true
        if (!explicit && BaseInputConnection.getComposingSpanStart(value) >= 0) return false
        if (!client.type(value.toString())) {
            report("Text was not queued. Check the connection or shorten the draft.")
            return false
        }
        clearing = true
        try {
            BaseInputConnection.removeComposingSpans(value)
            value.clear()
        } finally {
            clearing = false
        }
        report("")
        return true
    }

    fun enter() {
        if (active && flush(true)) client.action(Action.ENTER)
    }

    private fun remoteBackspace(): Boolean {
        if (!active || !hasFocus() || draft || length() != 0) return false
        client.action(Action.BACKSPACE)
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
internal fun TypingPanel(client: Session, close: () -> Unit) {
    val context = LocalContext.current
    val color = MaterialTheme.colorScheme
    var draft by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val field = remember(context, client, draft) {
        PhoneEditor(context, client, draft) { message = it }
    }
    val exit = { field.dispose(true); close() }
    BackHandler(onBack = exit)
    DisposableEffect(field) { onDispose { field.dispose(false) } }

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
        val compact = maxHeight < 230.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            if (!compact) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center) {
                    Text(if (draft) "Draft on phone" else "Live typing",
                        style = MaterialTheme.typography.headlineSmall)
                    Text(if (draft) "Insert sends your line to the active Windows window."
                        else "Committed text goes to the active Windows window.",
                        style = MaterialTheme.typography.bodyMedium, color = color.onSurfaceVariant)
                }
            }
            if (message.isNotEmpty()) Text(message, color = color.error, style = MaterialTheme.typography.bodySmall)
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
                TextButton(onClick = exit, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Close") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        if (field.length() != 0) {
                            message = if (draft) "Insert or clear your draft first." else "Finish the current word first."
                        } else {
                            message = ""
                            draft = !draft
                        }
                    }, contentPadding = PaddingValues(horizontal = 4.dp)
                ) { Text(if (draft) "Go live" else "Draft") }
                TextButton(onClick = { field.show() }, contentPadding = PaddingValues(horizontal = 2.dp)) {
                    Text("Show keys")
                }
                Spacer(Modifier.weight(1f))
                if (!draft) RepeatBackspace(client, Modifier.size(48.dp))
                Button(onClick = { if (draft) field.flush(true) else field.enter() },
                    contentPadding = PaddingValues(horizontal = 14.dp)) { Text(if (draft) "Insert" else "Enter") }
            }
        }
    }
}
