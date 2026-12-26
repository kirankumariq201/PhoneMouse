package com.phonemouse.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = darkColorScheme(
    primary = Color(0xFF73E4C1), onPrimary = Color(0xFF00382D),
    background = Color(0xFF10161D), onBackground = Color(0xFFE8F0F6),
    surface = Color(0xFF10161D), onSurface = Color(0xFFE8F0F6),
    surfaceVariant = Color(0xFF1A262E), onSurfaceVariant = Color(0xFFB7C8D1),
    outline = Color(0xFF657781)
)
private val Day = lightColorScheme(
    primary = Color(0xFF006B55), onPrimary = Color.White,
    background = Color(0xFFF5F9FA), onBackground = Color(0xFF17232C),
    surface = Color(0xFFF5F9FA), onSurface = Color(0xFF17232C),
    surfaceVariant = Color(0xFFE1EFEB), onSurfaceVariant = Color(0xFF41565A),
    outline = Color(0xFF6A7D80)
)

class PadModel : ViewModel() {
    private val ui = Handler(Looper.getMainLooper())
    internal var active: Session? = null
        private set
    var connected by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
    var ip by mutableStateOf("")
    var code by mutableStateOf("")
    internal var pendingScan by mutableStateOf<Pairing?>(null)
    var scanning by mutableStateOf(false)
    var manual by mutableStateOf(false)
    var speed by mutableFloatStateOf(1f)

    fun connect() {
        if (active != null) return
        val address = privateIp(ip) ?: return
        if (!validCode(code)) return
        busy = true
        message = ""
        val client = Session()
        active = client
        client.start(address, code, ready = {
            ui.post {
                if (active === client) {
                    connected = true
                    busy = false
                    code = ""
                }
            }
        }, failed = { reason ->
            ui.post {
                if (active === client) {
                    disconnect(clear = false)
                    message = reason
                }
            }
        })
    }

    fun disconnect(clear: Boolean = true) {
        scanning = false
        pendingScan = null
        val old = active
        active = null
        connected = false
        busy = false
        if (clear) code = ""
        old?.close()
    }

    override fun onCleared() {
        disconnect()
    }
}

class MainActivity : ComponentActivity() {
    private val model by lazy { ViewModelProvider(this)[PadModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day) {
                LaunchedEffect(model.connected) {
                    if (!model.connected && model.manual) {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        model.manual = false
                    }
                }
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
                        val session = model.active
                        if (model.connected && session != null) {
                            DisposableEffect(session) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                            }
                            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                            Controls(session, model) {
                                requestedOrientation = when {
                                    requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED ->
                                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                    else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                                model.manual = requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        } else {
                            PairingScreen(this@MainActivity, model)
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            if (model.active != null) model.message = "Session ended. Restart the receiver for a new code."
            model.disconnect()
        }
        super.onStop()
    }
}

@Composable
internal fun Header(connected: Boolean, busy: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(32.dp).background(colors.primary, RoundedCornerShape(10.dp))) {
            val p = Path().apply {
                moveTo(size.width * .28f, size.height * .2f)
                lineTo(size.width * .8f, size.height * .52f)
                lineTo(size.width * .57f, size.height * .59f)
                lineTo(size.width * .48f, size.height * .82f)
                close()
            }
            drawPath(p, colors.onPrimary)
        }
        Spacer(Modifier.width(10.dp))
        Text("PhoneMouse", fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f))
        Box(Modifier.size(8.dp).background(if (connected) colors.primary else colors.outline, CircleShape))
        Spacer(Modifier.width(7.dp))
        Text(if (connected) "Connected" else if (busy) "Pairing" else "Offline",
            style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
    }
}

@Composable
internal fun PairForm(
    ip: String, code: String, busy: Boolean, message: String, changeIp: (String) -> Unit,
    changeCode: (String) -> Unit, connect: () -> Unit, cancel: () -> Unit, scan: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val validIp = privateIp(ip) != null
    val ready = validCode(code)
    var reveal by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 20.dp)) {
        Text("Pair your laptop", style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp)
        Spacer(Modifier.height(10.dp))
        Text("Use the same private Wi-Fi or hotspot. Start PhoneMouse on your laptop.",
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(18.dp))
        Button(onClick = scan, enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Scan QR", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Text("Scanned on this phone. Camera access is optional.",
            modifier = Modifier.padding(top = 7.dp), color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 14.dp))
            TextButton(onClick = cancel) { Text("Cancel pairing") }
        }
        if (message.isNotBlank()) Text(message, color = colors.error, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f))
            Text("Or enter manually", Modifier.padding(horizontal = 12.dp),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            HorizontalDivider(Modifier.weight(1f))
        }
        OutlinedTextField(
            value = ip, onValueChange = { value ->
                if (value.length <= 15 && value.all { it in '0'..'9' || it == '.' }) changeIp(value)
            }, modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
            label = { Text("Laptop IPv4 address") }, placeholder = { Text("192.168.1.12") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            shape = RoundedCornerShape(16.dp)
        )
        Spacer(Modifier.height(15.dp))
        OutlinedTextField(
            value = code, onValueChange = { value -> changeCode(cleanCode(value).take(32)) },
            modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false, keyboardType = KeyboardType.Password
            ),
            visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { reveal = !reveal }) { Text(if (reveal) "Hide" else "Show") }
            },
            label = { Text("Pairing code") }, shape = RoundedCornerShape(16.dp),
            isError = code.any { it !in "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567" },
            supportingText = {
                Text(if (code.any { it !in "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567" })
                    "Use letters A–Z and digits 2–7. Check O and I."
                else "Enter all 8 groups without spaces.   " + code.length + "/32")
            }
        )
        if (reveal && code.isNotEmpty()) {
            Text(code.chunked(4).joinToString("  "), fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
        if (ip.isNotEmpty() && !validIp && ready) {
            Text("Use the private IPv4 address shown by the receiver.", color = colors.error)
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = if (busy) cancel else connect, enabled = busy || (validIp && ready),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (busy) "Cancel pairing" else "Connect", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Text("PhoneMouse 0.6 • Leaving the app ends the session.",
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun Controls(session: Session, model: PadModel, rotate: () -> Unit) {
    var keyboard by remember(session) { mutableStateOf(false) }
    val orientation = LocalConfiguration.current.orientation
    val latch = remember(session, orientation) { Selection(session::action) }
    var selecting by remember(latch) { mutableStateOf(false) }
    val lastMotion = remember(latch) { longArrayOf(0L) }
    fun release() {
        latch.finish()
        selecting = false
    }
    fun toggleSelection() {
        if (selecting) release() else {
            lastMotion[0] = SystemClock.uptimeMillis()
            latch.start()
            selecting = true
        }
    }
    DisposableEffect(latch) { onDispose { latch.finish() } }
    LaunchedEffect(selecting, latch) {
        while (selecting) {
            val wait = 20_000L - (SystemClock.uptimeMillis() - lastMotion[0])
            if (wait <= 0L) release() else delay(wait)
        }
    }
    val openKeyboard = {
        release()
        keyboard = true
    }
    if (keyboard) {
        TypingPanel(session) { keyboard = false }
        return
    }
    val activity: () -> Unit = { lastMotion[0] = SystemClock.uptimeMillis() }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp)) {
        val wide = maxWidth > maxHeight && maxWidth >= 500.dp
        val panelHeight = (maxHeight * .42f).coerceAtMost(200.dp)
        if (wide) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    TouchArea(session, model.speed, wide, selecting, activity)
                    ClickBar(session, selecting, ::toggleSelection)
                }
                Column(Modifier.width(224.dp).fillMaxHeight()) {
                    Connection(model) { release(); rotate() }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Shortcuts(session, selecting, ::release)
                        Speed(model)
                        Exit(model)
                    }
                    KeyboardButton(session.typingAllowed, openKeyboard)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Connection(model) { release(); rotate() }
                TouchArea(session, model.speed, wide, selecting, activity)
                ClickBar(session, selecting, ::toggleSelection)
                Row(Modifier.fillMaxWidth().heightIn(max = panelHeight)
                    .verticalScroll(rememberScrollState()).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Speed(model)
                        Exit(model)
                    }
                    Column(Modifier.weight(1.25f)) { Shortcuts(session, selecting, ::release) }
                }
                KeyboardButton(session.typingAllowed, openKeyboard)
            }
        }
    }
}

@Composable
private fun KeyboardButton(allowed: Boolean, open: () -> Unit) {
    if (allowed) {
        Button(onClick = open, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp)) {
            Text("Keyboard", fontWeight = FontWeight.Bold)
        }
    } else {
        Text("Choose 1 on Windows to allow typing", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Connection(model: PadModel, rotate: () -> Unit) {
    Row(Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Text("Connected", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        TextButton(onClick = rotate, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text(if (model.manual) "Auto" else "Rotate", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Exit(model: PadModel) {
    OutlinedButton(onClick = { model.disconnect() },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 4.dp), shape = RoundedCornerShape(14.dp)) {
        Text("Disconnect")
    }
}

@Composable
private fun Speed(model: PadModel) {
    Text("Speed  %.1f×".format(model.speed), style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 4.dp))
    Slider(value = model.speed, onValueChange = { model.speed = it }, valueRange = .5f..3f,
        modifier = Modifier.semantics { contentDescription = "Pointer speed" })
}

@Composable
private fun ClickBar(session: Session, selecting: Boolean, toggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((key, label) in listOf(Action.LEFT to "Left", null to "Select", Action.RIGHT to "Right")) {
            val style = Modifier.weight(1f).heightIn(min = 48.dp)
            if (key == null) {
                if (selecting) {
                    Button(onClick = toggle, modifier = style, shape = RoundedCornerShape(14.dp)) {
                        Text("Done")
                    }
                } else {
                    OutlinedButton(onClick = toggle, modifier = style,
                        contentPadding = PaddingValues(horizontal = 4.dp), shape = RoundedCornerShape(14.dp)) {
                        Text(label)
                    }
                }
            } else {
                FilledTonalButton(onClick = { session.action(key) }, enabled = !selecting,
                    modifier = style, shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)) { Text(label) }
            }
        }
    }
}

@Composable
private fun Shortcuts(session: Session, selecting: Boolean, release: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (pair in listOf(listOf(Action.COPY to "Copy", Action.PASTE to "Paste"),
                listOf(Action.DELETE to "Delete", Action.BACKSPACE to "⌫"))) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((key, label) in pair) {
                    val colors = MaterialTheme.colorScheme
                    val style = Modifier.weight(1f).heightIn(min = 52.dp)
                    if (key == Action.BACKSPACE) {
                        RepeatBackspace(session, style, enabled = !selecting)
                    } else {
                        Button(onClick = { release(); session.action(key) },
                            enabled = !selecting || key == Action.COPY,
                            shape = RoundedCornerShape(13.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceVariant,
                                contentColor = if (key == Action.DELETE) colors.error else colors.onSurface),
                            contentPadding = PaddingValues(horizontal = 2.dp), modifier = style) {
                            Text(label, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RepeatBackspace(session: Session, modifier: Modifier, enabled: Boolean = true,
                            inKeyboard: Boolean = false) {
    fun erase() {
        if (inKeyboard) session.edit(EditKey.BACKSPACE) else session.action(Action.BACKSPACE)
    }
    var pressed by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val input = if (!enabled) Modifier else Modifier
        .semantics {
            contentDescription = "Backspace, hold to repeat"
            role = Role.Button
            onClick { erase(); true }
        }
        .pointerInput(session, inKeyboard) {
            detectTapGestures(onPress = {
                coroutineScope {
                    pressed = true
                    val repeats = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                        repeatBackspace({ delay(it) }) { erase() }
                    }
                    try {
                        tryAwaitRelease()
                    } finally {
                        repeats.cancel()
                        pressed = false
                    }
                }
            })
        }
    Box(modifier.clip(RoundedCornerShape(13.dp))
        .background(if (pressed) colors.primary else colors.surfaceVariant)
        .then(input), contentAlignment = Alignment.Center) {
        Text("⌫", fontSize = 21.sp, color = when {
            !enabled -> colors.onSurface.copy(alpha = .35f)
            pressed -> colors.onPrimary
            else -> colors.onSurface
        })
    }
}

@Composable
private fun ColumnScope.TouchArea(
    session: Session, speed: Float, wide: Boolean, selecting: Boolean, activity: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val gain by rememberUpdatedState(speed * 1.65f)
    val shape = RoundedCornerShape(22.dp)
    var contact by remember { mutableStateOf<Offset?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val held = dragging || selecting
    Box(
        Modifier.fillMaxWidth().weight(1f).clip(shape).background(colors.surfaceVariant)
            .border(if (held) 2.dp else 1.dp,
                colors.primary.copy(alpha = if (held) 1f else .35f), shape)
            .semantics { contentDescription = "Touchpad. Tap to click. Slide two fingers to scroll." }
            .pointerInput(session, wide, density, selecting) {
                awaitEachGesture {
                    val start = awaitFirstDown()
                    start.consume()
                    contact = start.position
                    activity()
                    val gesture = Gesture(start.uptimeMillis,
                        { x, y -> session.move(x * gain, y * gain) },
                        { if (!selecting) session.scroll(it) },
                        { action ->
                            if (!selecting) {
                                session.action(action)
                                if (action == Action.DOWN) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        })
                    var timer = !selecting
                    try {
                        while (true) {
                            var event = if (timer) {
                                val left = (start.uptimeMillis + 350 - SystemClock.uptimeMillis()).coerceAtLeast(1L)
                                withTimeoutOrNull(left) { awaitPointerEvent() }
                            } else awaitPointerEvent()
                            if (event == null) {
                                timer = false
                                gesture.hold()
                                dragging = gesture.dragging
                                event = awaitPointerEvent()
                            }
                            if (event.changes.any { it.isConsumed }) break
                            val touches = event.changes.filter { it.pressed }
                            val time = event.changes.first().uptimeMillis
                            if (touches.isEmpty()) {
                                gesture.finish(time)
                                break
                            }
                            if (touches.size > 1) timer = false
                            activity()
                            contact = touches.first().position
                            // Ignore centroid jumps when a second finger touches or lifts.
                            var delta = Offset.Zero
                            if (event.changes.all { it.pressed && it.previousPressed }) {
                                for (touch in touches) delta += touch.position - touch.previousPosition
                                delta /= touches.size.toFloat()
                            }
                            gesture.sample(time, touches.size, delta.x / density, delta.y / density)
                            dragging = gesture.dragging
                            event.changes.forEach { it.consume() }
                        }
                    } finally {
                        gesture.cancel()
                        contact = null
                        dragging = false
                    }
                }
            }, contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().drawWithCache {
            val dots = Path()
            val step = 22.dp.toPx()
            val radius = 1.dp.toPx()
            for (x in 1..(size.width / step).toInt()) {
                for (y in 1..(size.height / step).toInt()) {
                    dots.addOval(androidx.compose.ui.geometry.Rect(Offset(x*step, y*step), radius))
                }
            }
            onDrawBehind { drawPath(dots, colors.onSurfaceVariant.copy(alpha = .16f)) }
        })
        Canvas(Modifier.fillMaxSize()) {
            contact?.let { here ->
                drawCircle(colors.primary.copy(alpha = .16f), 36.dp.toPx(), here)
                drawCircle(colors.primary, 28.dp.toPx(), here, style = Stroke(2.dp.toPx()))
            }
        }
        if (contact == null) {
            Column(Modifier.background(colors.surfaceVariant, shape).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(if (selecting) "Selecting text" else "Tap to click", fontWeight = FontWeight.SemiBold)
                Text(if (selecting) "Swipe again to extend" else "Two fingers to scroll or right-click",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(if (selecting) "Tap Done or Copy to release" else "Hold, then slide to drag",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
