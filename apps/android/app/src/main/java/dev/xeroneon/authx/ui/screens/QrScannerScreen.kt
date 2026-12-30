package dev.xeroneon.authx.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.core.GoogleMigration
import dev.xeroneon.authx.core.OtpAuthParser
import dev.xeroneon.authx.core.QrDecoder
import dev.xeroneon.authx.ui.components.AxButton
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PaperTicket
import dev.xeroneon.authx.ui.theme.AxCutSmall
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx
import java.util.concurrent.Executors

/**
 * Camera QR scanner for `otpauth://` setup codes. The camera frame's luminance plane is
 * handed to [QrDecoder] (ZXing core); nothing is recorded or transmitted.
 */
@Composable
fun QrScannerScreen(controller: AuthXController) {
    BackHandler { controller.closeScanner() }
    val context = LocalContext.current
    val colors = LocalAx.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }
    var message by remember { mutableStateOf<String?>(null) }
    var handled by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0B09))) {
        if (hasPermission) {
            CameraPreview(
                onDecoded = { raw ->
                    if (!handled) {
                        val text = raw.trim()
                        if (GoogleMigration.isMigrationUri(text)) {
                            val error = controller.importMigrationText(text)
                            if (error != null) {
                                message = error
                            } else {
                                handled = true
                            }
                        } else if (!text.regionMatches(0, "otpauth://", 0, "otpauth://".length, ignoreCase = true)) {
                            message = "That QR code isn't an otpauth:// or Google Authenticator migration link"
                        } else {
                            try {
                                val params = OtpAuthParser.parse(text)
                                handled = true
                                controller.addAccountFromParams(params)
                            } catch (e: IllegalArgumentException) {
                                message = e.message ?: "Couldn't read that otpauth:// QR code"
                            }
                        }
                    }
                },
            )
            ScanReticle(
                modifier = Modifier.align(Alignment.Center).size(250.dp),
                color = colors.signal,
            )
            Surface(
                shape = AxCutSmall,
                color = colors.slab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
            ) {
                Text(
                    text = message ?: "Point the camera at a QR code from your service or an export",
                    style = AxTypography.bodySmall,
                    color = if (message != null) Color(0xFFFF8A7D) else colors.onSlab,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .systemBarsPadding()
                    .padding(6.dp)
                    .clip(AxCutSmall)
                    .background(colors.slab)
                    .border(1.1.dp, colors.onSlabMuted.copy(alpha = 0.45f), AxCutSmall),
            ) {
                GlyphButton(
                    GlyphKind.Back,
                    "Back",
                    onClick = { controller.closeScanner() },
                    tint = colors.onSlab,
                    tonal = false,
                )
            }
        } else {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(top = 10.dp, bottom = 24.dp),
                ) {
                    GlyphButton(
                        GlyphKind.Back,
                        "Back",
                        onClick = { controller.closeScanner() },
                        tint = colors.onSlab,
                        tonal = false,
                    )
                    Text(
                        text = "SCAN QR",
                        style = AxTypography.displayMedium,
                        color = colors.onSlab,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        text = "CAMERA ACCESS / LOCAL ONLY",
                        style = AxTypography.labelSmall,
                        color = colors.onSlabMuted,
                        modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
                    )
                    PaperTicket(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "CAMERA ACCESS NEEDED",
                            style = AxTypography.headlineMedium,
                            color = colors.text,
                        )
                        Text(
                            text = "AuthX uses the camera only to scan otpauth:// or Google Authenticator migration QR codes. Nothing is recorded or uploaded — the app has no INTERNET permission.",
                            style = AxTypography.bodySmall,
                            color = colors.textMuted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        AxButton(
                            label = "Allow camera",
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        )
                    }
                    Text(
                        text = "You can also go back and paste the secret or otpauth:// link instead.",
                        style = AxTypography.bodySmall,
                        color = colors.onSlabMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanReticle(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier) {
        val len = size.minDimension * 0.18f
        val stroke = 3.dp.toPx()
        val w = size.width
        val h = size.height
        // Top-left
        drawLine(color, Offset(0f, 0f), Offset(len, 0f), stroke)
        drawLine(color, Offset(0f, 0f), Offset(0f, len), stroke)
        // Top-right
        drawLine(color, Offset(w, 0f), Offset(w - len, 0f), stroke)
        drawLine(color, Offset(w, 0f), Offset(w, len), stroke)
        // Bottom-left
        drawLine(color, Offset(0f, h), Offset(len, h), stroke)
        drawLine(color, Offset(0f, h), Offset(0f, h - len), stroke)
        // Bottom-right
        drawLine(color, Offset(w, h), Offset(w - len, h), stroke)
        drawLine(color, Offset(w, h), Offset(w, h - len), stroke)
    }
}

@Composable
private fun CameraPreview(onDecoded: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnDecoded = rememberUpdatedState(onDecoded)
    val providerRef = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { providerRef[0]?.unbindAll() }
            executor.shutdown()
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val future = ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                try {
                    val provider = future.get()
                    providerRef[0] = provider
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(executor) { image ->
                        try {
                            decodeQr(image)?.let { text -> currentOnDecoded.value(text) }
                        } finally {
                            image.close()
                        }
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) {
                    // No usable camera on this device/emulator; the user can still go back.
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
    )
}

private fun decodeQr(image: ImageProxy): String? {
    return try {
        val media = image.image ?: return null
        val plane = media.planes[0]
        val buffer = plane.buffer
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return null
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val luminance = ByteArray(width * height)
        if (pixelStride == 1 && rowStride == width) {
            buffer.rewind()
            val count = minOf(width * height, buffer.remaining())
            if (count > 0) buffer.get(luminance, 0, count)
        } else {
            val row = ByteArray(rowStride)
            for (y in 0 until height) {
                val rowStart = y * rowStride
                if (rowStart >= buffer.limit()) break
                buffer.position(rowStart)
                val len = minOf(rowStride, buffer.limit() - rowStart)
                if (len <= 0) break
                buffer.get(row, 0, len)
                if (pixelStride == 1) {
                    System.arraycopy(row, 0, luminance, y * width, minOf(width, len))
                } else {
                    for (x in 0 until width) {
                        val idx = x * pixelStride
                        if (idx < len) luminance[y * width + x] = row[idx]
                    }
                }
            }
        }
        QrDecoder.decode(luminance, width, height)
    } catch (_: Exception) {
        null
    }
}
