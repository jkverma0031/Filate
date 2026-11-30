package com.chiezy.filemanager.ui.scanner

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.chiezy.filemanager.util.PermissionUtils
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BarcodeScanResult(
    val text: String,
    val format: String
)

@Composable
fun BarcodeScannerScreen(
    onNavigateBack: () -> Unit,
    onOpenLocalTransferReceive: (String) -> Unit = {},
    onOpenDownloader: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasCameraPerm by remember { mutableStateOf(PermissionUtils.hasCameraPermission(context)) }
    var torchEnabled by remember { mutableStateOf(false) }
    var scanResult by remember { mutableStateOf<BarcodeScanResult?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPerm) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val decoded = decodeBarcodeFromUri(context, uri)
                withContext(Dispatchers.Main) {
                    if (decoded != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scanResult = decoded
                    } else {
                        Toast.makeText(context, "No barcode or QR code found in image", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPerm) {
            Camera2BarcodePreview(
                isPaused = scanResult != null,
                torchEnabled = torchEnabled,
                onBarcodeDetected = { result ->
                    if (scanResult == null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scanResult = result
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
                Text(
                    text = "Camera permission is required to scan QR codes and barcodes",
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Grant Camera Permission")
                }
            }
        }

        // Viewfinder reticle overlay
        if (hasCameraPerm) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val boxSize = minOf(size.width, size.height) * 0.66f
                val left = (size.width - boxSize) / 2f
                val top = (size.height - boxSize) / 2f
                val right = left + boxSize
                val bottom = top + boxSize

                val scrim = Color.Black.copy(alpha = 0.52f)
                drawRect(scrim, Offset.Zero, Size(size.width, top))
                drawRect(scrim, Offset(0f, bottom), Size(size.width, size.height - bottom))
                drawRect(scrim, Offset(0f, top), Size(left, boxSize))
                drawRect(scrim, Offset(right, top), Size(size.width - right, boxSize))

                val arm = 28.dp.toPx()
                val thick = 4.dp.toPx()
                val accent = Color(0xFF38BDF8)
                drawLine(accent, Offset(left, top), Offset(left + arm, top), thick, StrokeCap.Round)
                drawLine(accent, Offset(left, top), Offset(left, top + arm), thick, StrokeCap.Round)
                drawLine(accent, Offset(right - arm, top), Offset(right, top), thick, StrokeCap.Round)
                drawLine(accent, Offset(right, top), Offset(right, top + arm), thick, StrokeCap.Round)
                drawLine(accent, Offset(left, bottom), Offset(left + arm, bottom), thick, StrokeCap.Round)
                drawLine(accent, Offset(left, bottom), Offset(left, bottom - arm), thick, StrokeCap.Round)
                drawLine(accent, Offset(right - arm, bottom), Offset(right, bottom), thick, StrokeCap.Round)
                drawLine(accent, Offset(right, bottom), Offset(right, bottom - arm), thick, StrokeCap.Round)
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Barcode & QR Scanner",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                IconButton(onClick = { torchEnabled = !torchEnabled }) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = "Torch",
                        tint = if (torchEnabled) Color(0xFFFBBF24) else Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                IconButton(onClick = { galleryPickerLauncher.launch("image/*") }) {
                    Icon(Icons.Rounded.Image, contentDescription = "Scan from Image", tint = Color.White)
                }
            }
        }

        // Scan Result Card
        val result = scanResult
        if (result != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = result.format,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        IconButton(onClick = { scanResult = null }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Scan Again")
                        }
                    }

                    Text(
                        text = result.text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 4
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Scanned Barcode", result.text))
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy")
                        }

                        if (result.text.startsWith("filate-transfer://") || result.text.startsWith("filate-share://")) {
                            Button(
                                onClick = {
                                    val endpoint = result.text
                                        .removePrefix("filate-transfer://")
                                        .removePrefix("filate-share://")
                                    onOpenLocalTransferReceive(endpoint)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Connect & Share")
                            }
                        } else if (result.text.startsWith("http://") || result.text.startsWith("https://")) {
                            Button(
                                onClick = { onOpenDownloader(result.text) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download")
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun Camera2BarcodePreview(
    isPaused: Boolean,
    torchEnabled: Boolean,
    onBarcodeDetected: (BarcodeScanResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cameraDevice by remember { mutableStateOf<CameraDevice?>(null) }
    var captureSession by remember { mutableStateOf<CameraCaptureSession?>(null) }
    var previewBuilder by remember { mutableStateOf<CaptureRequest.Builder?>(null) }

    val reader = remember {
        MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.TRY_HARDER to true))
        }
    }

    LaunchedEffect(torchEnabled, cameraDevice, captureSession) {
        val session = captureSession ?: return@LaunchedEffect
        val builder = previewBuilder ?: return@LaunchedEffect
        runCatching {
            builder.set(
                CaptureRequest.FLASH_MODE,
                if (torchEnabled) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
            )
            session.setRepeatingRequest(builder.build(), null, null)
        }
    }

    val thread = remember { HandlerThread("BarcodeCamThread").apply { start() } }
    val bgHandler = remember(thread) { Handler(thread.looper) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { captureSession?.close() }
            runCatching { cameraDevice?.close() }
            runCatching { thread.quitSafely() }
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                        val camId = cm.cameraIdList.firstOrNull { id ->
                            cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                                CameraCharacteristics.LENS_FACING_BACK
                        } ?: cm.cameraIdList.firstOrNull() ?: return

                        surfaceTexture.setDefaultBufferSize(1280, 720)
                        val previewSurface = Surface(surfaceTexture)
                        val imageReader = ImageReader.newInstance(640, 480, ImageFormat.YUV_420_888, 2)
                        var lastScanMs = 0L

                        imageReader.setOnImageAvailableListener({ ir ->
                            val img = ir.acquireLatestImage() ?: return@setOnImageAvailableListener
                            try {
                                val now = android.os.SystemClock.elapsedRealtime()
                                if (isPaused || now - lastScanMs < 180L) return@setOnImageAvailableListener
                                lastScanMs = now

                                val plane = img.planes[0]
                                val buf = plane.buffer
                                val bytes = ByteArray(buf.remaining())
                                buf.get(bytes)

                                val source = PlanarYUVLuminanceSource(
                                    bytes,
                                    plane.rowStride,
                                    img.height,
                                    0,
                                    0,
                                    img.width.coerceAtMost(plane.rowStride),
                                    img.height,
                                    false
                                )
                                val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
                                val rawResult = runCatching { reader.decodeWithState(binaryBitmap) }.getOrNull()
                                    ?: runCatching { reader.decodeWithState(BinaryBitmap(HybridBinarizer(source.invert()))) }.getOrNull()
                                if (rawResult != null) {
                                    bgHandler.post {
                                        Handler(ctx.mainLooper).post {
                                            onBarcodeDetected(
                                                BarcodeScanResult(
                                                    text = rawResult.text,
                                                    format = rawResult.barcodeFormat.name
                                                )
                                            )
                                        }
                                    }
                                }
                            } finally {
                                reader.reset()
                                img.close()
                            }
                        }, bgHandler)

                        runCatching {
                            cm.openCamera(camId, object : CameraDevice.StateCallback() {
                                override fun onOpened(camera: CameraDevice) {
                                    cameraDevice = camera
                                    val targets = listOf(previewSurface, imageReader.surface)
                                    val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                        addTarget(previewSurface)
                                        addTarget(imageReader.surface)
                                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                    }
                                    previewBuilder = req
                                    @Suppress("DEPRECATION")
                                    camera.createCaptureSession(targets, object : CameraCaptureSession.StateCallback() {
                                        override fun onConfigured(session: CameraCaptureSession) {
                                            captureSession = session
                                            runCatching { session.setRepeatingRequest(req.build(), null, bgHandler) }
                                        }
                                        override fun onConfigureFailed(session: CameraCaptureSession) {}
                                    }, bgHandler)
                                }
                                override fun onDisconnected(camera: CameraDevice) { camera.close() }
                                override fun onError(camera: CameraDevice, error: Int) { camera.close() }
                            }, bgHandler)
                        }
                    }
                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                }
            }
        },
        modifier = modifier
    )
}

private fun decodeBarcodeFromUri(context: Context, uri: Uri): BarcodeScanResult? {
    return runCatching {
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return null
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        val source = RGBLuminanceSource(bmp.width, bmp.height, pixels)
        val reader = MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.TRY_HARDER to true))
        }
        val res = reader.decode(BinaryBitmap(HybridBinarizer(source)))
        BarcodeScanResult(res.text, res.barcodeFormat.name)
    }.getOrNull()
}
