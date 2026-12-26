package com.phonemouse.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun PairingScreen(activity: ComponentActivity, model: PadModel) {
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && !model.busy) model.scanning = true
        else if (!granted) model.message = "Camera access is off. Enter the laptop address and code below."
    }
    if (model.scanning) {
        ScanScreen(activity, onScan = {
            model.scanning = false
            model.pendingScan = it
        }, onCancel = {
            model.scanning = false
            model.message = it
        })
        return
    }
    val scan = model.pendingScan
    if (scan != null) {
        AlertDialog(
            onDismissRequest = { model.pendingScan = null },
            title = { Text("Connect to this laptop?") },
            text = {
                Text("Check that ${scan.host} matches your Mouse Mobile window. " +
                    "Only connect to a laptop you control.")
            },
            confirmButton = {
                Button(onClick = {
                    model.ip = scan.host
                    model.code = scan.code
                    model.pendingScan = null
                    model.connect()
                }) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { model.pendingScan = null }) { Text("Cancel") } }
        )
    }
    Column(Modifier.widthIn(max = 600.dp).padding(horizontal = 22.dp, vertical = 10.dp)) {
        Header(false, model.busy)
        PairForm(model.ip, model.code, model.busy, model.message,
            { model.ip = it; model.message = "" },
            { model.code = it; model.message = "" },
            { model.connect() }, { model.disconnect() }) {
            model.message = ""
            if (activity.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                model.scanning = true
            else permission.launch(Manifest.permission.CAMERA)
        }
    }
}

/** Only the on-screen scanner owns a camera and worker thread. Preview frames stay in memory. */
@Composable
private fun ScanScreen(activity: ComponentActivity, onScan: (Pairing) -> Unit, onCancel: (String) -> Unit) {
    val previewView = remember(activity) {
        PreviewView(activity).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    val active = remember { AtomicBoolean(true) }
    fun cancel(reason: String) {
        if (active.getAndSet(false)) onCancel(reason)
    }
    BackHandler { cancel("") }
    LaunchedEffect(Unit) {
        delay(60_000)
        cancel("Scanner closed after one minute. Scan again or pair manually.")
    }
    DisposableEffect(previewView) {
        val ui = activity.mainExecutor
        val worker = Executors.newSingleThreadExecutor()
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        var provider: ProcessCameraProvider? = null
        var nextFrame = 0L
        var plane = ByteArray(0)
        analysis.setAnalyzer(worker) { frame ->
            try {
                val now = SystemClock.elapsedRealtime()
                if (!active.get() || now < nextFrame) return@setAnalyzer
                nextFrame = now + 145L
                plane = luminance(frame, plane) ?: return@setAnalyzer
                val qr = readQr(plane, frame.width, frame.height) ?: return@setAnalyzer
                val pairing = parsePairing(qr)
                ui.execute {
                    if (pairing == null) cancel("Unrecognized QR. Scan the code in Mouse Mobile on Windows.")
                    else if (active.getAndSet(false)) onScan(pairing)
                }
            } catch (_: RuntimeException) {
                ui.execute { cancel("Couldn’t read the camera. Try manual pairing.") }
            } finally {
                frame.close()
            }
        }
        val future = ProcessCameraProvider.getInstance(activity)
        future.addListener({
            if (active.get()) {
                try {
                    val cameras = future.get()
                    provider = cameras
                    cameras.bindToLifecycle(activity, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) {
                    cancel("Rear camera unavailable. Enter the laptop address and code manually.")
                }
            }
        }, ui)
        onDispose {
            active.set(false)
            analysis.clearAnalyzer()
            provider?.unbind(preview, analysis)
            worker.shutdown()
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Scan your laptop", style = MaterialTheme.typography.headlineSmall)
        Text("Fit the entire Mouse Mobile QR inside the view. No photos are saved.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        AndroidView(factory = { previewView }, modifier = Modifier.weight(1f).fillMaxWidth()
            .padding(vertical = 12.dp).clip(RoundedCornerShape(20.dp)))
        OutlinedButton(onClick = { cancel("") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Enter manually instead")
        }
    }
}

private fun luminance(frame: ImageProxy, reusable: ByteArray): ByteArray? {
    val y = frame.planes.firstOrNull() ?: return null
    if (y.pixelStride != 1 || y.rowStride < frame.width) return null
    val count = frame.width * frame.height
    val result = if (reusable.size == count) reusable else ByteArray(count)
    val source = y.buffer
    if (source.limit() < (frame.height - 1) * y.rowStride + frame.width) return null
    for (row in 0 until frame.height) {
        source.position(row * y.rowStride)
        source.get(result, row * frame.width, frame.width)
    }
    return result
}
