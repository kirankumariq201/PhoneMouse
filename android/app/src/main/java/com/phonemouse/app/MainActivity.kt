package com.phonemouse.app

import android.os.Bundle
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

class MainActivity : ComponentActivity() {
    private var active: Session? = null
    private var connected by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf("")
    private var ip by mutableStateOf("")
    private var code by mutableStateOf("")

    override fun onRetainCustomNonConfigurationInstance(): Any? = active

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        (lastCustomNonConfigurationInstance as? Session)?.let { session ->
            active = session
            connected = session.isConnected
            busy = !session.isConnected
            if (session.isConnected) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            session.setCallbacks(connected = {
                runOnUiThread {
                    if (active === session) {
                        connected = true
                        busy = false
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }, failed = { reason ->
                runOnUiThread {
                    if (active === session) {
                        disconnect(clear = false)
                        message = reason
                    }
                }
            })
        }
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().imePadding()
                            .widthIn(max = 600.dp).padding(horizontal = 22.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Header(connected, busy)
                        if (connected) {
                            Pad(ip, { dx, dy -> active?.move(dx, dy) }, { disconnect() })
                        } else {
                            PairForm(ip, code, busy, message,
                                { ip = it; message = "" }, { code = it; message = "" },
                                { connect() }, { disconnect() })
                        }
                    }
                }
            }
        }
    }

    private fun connect() {
        if (busy || active != null) return
        val address = privateIp(ip) ?: return
        if (!validCode(code)) return
        busy = true
        message = ""
        val session = Session()
        active = session
        session.setCallbacks(connected = {
            runOnUiThread {
                if (active === session) {
                    connected = true
                    busy = false
                    code = ""
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }, failed = { reason ->
            runOnUiThread {
                if (active === session) {
                    disconnect(clear = false)
                    message = reason
                }
            }
        })
        session.start(address, code)
    }

    private fun disconnect(clear: Boolean = true) {
        val old = active
        active = null
        connected = false
        busy = false
        if (clear) code = ""
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        old?.close()
    }

    override fun onDestroy() {
        if (isFinishing) disconnect()
        super.onDestroy()
    }
}

@Composable
private fun Header(connected: Boolean, busy: Boolean) {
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
private fun PairForm(
    ip: String, code: String, busy: Boolean, message: String, changeIp: (String) -> Unit,
    changeCode: (String) -> Unit, connect: () -> Unit, cancel: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val validIp = privateIp(ip) != null
    val ready = validCode(code)
    var reveal by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 20.dp)) {
        Text("Pair your laptop", style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp)
        Spacer(Modifier.height(10.dp))
        Text("Join the same private Wi-Fi and start PhoneMouse on Windows.",
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(24.dp))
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
        if (message.isNotBlank()) Text(message, color = colors.error, modifier = Modifier.padding(top = 12.dp))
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
        Text("Only cursor movement is enabled. Leaving this app ends the session.",
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun ColumnScope.Pad(ip: String, move: (Float, Float) -> Unit, stop: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var speed by remember { mutableFloatStateOf(1f) }
    val gain by rememberUpdatedState(speed * 1.65f / LocalDensity.current.density)
    val shape = RoundedCornerShape(26.dp)
    var contact by remember { mutableStateOf<Offset?>(null) }
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Touchpad", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f))
        Text(ip, color = colors.onSurfaceVariant, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
    }
    Box(
        Modifier.fillMaxWidth().weight(1f).clip(shape).background(colors.surfaceVariant)
            .border(1.dp, colors.primary.copy(alpha = .35f), shape)
            .semantics { contentDescription = "Touchpad. Slide one finger to move the laptop cursor." }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val start = awaitFirstDown(requireUnconsumed = false)
                    var previous = start.position
                    contact = previous
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.singleOrNull() ?: break
                            if (change.id != start.id || !change.pressed) break
                            val delta = change.position - previous
                            previous = change.position
                            contact = previous
                            change.consume()
                            if (delta != Offset.Zero) move(delta.x * gain, delta.y * gain)
                        }
                    } finally {
                        contact = null
                    }
                }
            }, contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 22.dp.toPx()
            for (x in 1..(size.width / step).toInt()) {
                for (y in 1..(size.height / step).toInt()) {
                    drawCircle(colors.onSurfaceVariant.copy(alpha = .18f), 1.dp.toPx(), Offset(x*step, y*step))
                }
            }
            contact?.let { here ->
                drawCircle(colors.primary.copy(alpha = .16f), 36.dp.toPx(), here)
                drawCircle(colors.primary, 28.dp.toPx(), here, style = Stroke(2.dp.toPx()))
            }
        }
        if (contact == null) Text("Slide one finger to move", color = colors.onSurfaceVariant,
            modifier = Modifier.background(colors.surfaceVariant, shape).padding(12.dp))
    }
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Pointer speed", fontWeight = FontWeight.Medium)
        Text("%.1f×".format(speed), color = colors.primary)
    }
    Slider(value = speed, onValueChange = { speed = it }, valueRange = .5f..3f)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { move(120f, 0f) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
            Text("Test move →")
        }
        Button(onClick = stop, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Disconnect") }
    }
}
