package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.CompactColorPickerRow
import com.chiezy.filemanager.ui.components.FIVE_MAIN_COLORS
import com.chiezy.filemanager.ui.components.ModernSleekSlider
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfWatermarkScreen(
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfFileName by remember { mutableStateOf("") }
    var pdfTotalPages by remember { mutableStateOf(0) }
    var pdfSizeBytes by remember { mutableStateOf(0L) }

    var watermarkText by remember { mutableStateOf("CONFIDENTIAL") }
    var placementMode by remember { mutableStateOf("Center Diagonal") } // Center Diagonal, Tiled Grid, Header, Footer, Bottom Right
    var fontSizePt by remember { mutableFloatStateOf(36f) }
    var rotationAngle by remember { mutableFloatStateOf(-35f) }
    var opacity by remember { mutableFloatStateOf(0.40f) }
    var selectedColor by remember { mutableStateOf(FIVE_MAIN_COLORS.first()) }
    var applyToPagesMode by remember { mutableStateOf("All Pages") } // All Pages, First Page, Skip Page 1, Custom Range
    var customPageRangeText by remember { mutableStateOf("1-3") }

    var destDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val watermarkOutputs = remember { mutableStateListOf<File>() }
    val cancelFlag = remember { AtomicBoolean(false) }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val pickPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryUriName(context, uri)
            if (!name.endsWith(".pdf", ignoreCase = true)) {
                Toast.makeText(context, "Only .pdf files can be selected", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            selectedPdfUri = uri
            pdfFileName = name
            pdfSizeBytes = queryUriSize(context, uri)
            watermarkOutputs.clear()

            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pdfTotalPages = renderer.pageCount
                }
            }
        }
    }

    // RULE 4: OOM-Safe Page 1 Live Preview (Downscaled maxDimension = 1080)
    LaunchedEffect(
        selectedPdfUri,
        watermarkText,
        placementMode,
        fontSizePt,
        rotationAngle,
        opacity,
        selectedColor
    ) {
        val uri = selectedPdfUri
        if (uri != null && watermarkText.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            if (renderer.pageCount > 0) {
                                renderer.openPage(0).use { page ->
                                    val scale = 1080f / page.width.coerceAtLeast(page.height).toFloat()
                                    val pw = (page.width * scale).roundToInt().coerceAtLeast(300)
                                    val ph = (page.height * scale).roundToInt().coerceAtLeast(300)

                                    val bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(android.graphics.Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                    val canvas = Canvas(bmp)
                                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = selectedColor.toArgb()
                                        alpha = (opacity * 255).roundToInt().coerceIn(15, 230)
                                        textSize = fontSizePt * scale
                                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                    }

                                    applyPdfWatermarkToCanvas(canvas, pw, ph, watermarkText, placementMode, rotationAngle, paint)

                                    withContext(Dispatchers.Main) {
                                        previewBitmap?.recycle()
                                        previewBitmap = bmp
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            previewBitmap?.recycle()
            previewBitmap = null
        }
    }

    fun performWatermark() {
        val uri = selectedPdfUri ?: return
        if (watermarkText.isBlank()) return
        val outFolder = destDir.apply { if (!exists()) mkdirs() }
        val base = pdfFileName.substringBeforeLast(".")
        val outFile = FileUtils.getNonConflictingFile(outFolder, "${base}_watermarked.pdf")

        cancelFlag.set(false)
        isProcessing = true
        watermarkOutputs.clear()

        scope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val doc = PdfDocument()
                        val totalPgs = renderer.pageCount.coerceAtLeast(1)

                        val applyIndices = when (applyToPagesMode) {
                            "First Page" -> setOf(0)
                            "Skip Page 1" -> (1 until totalPgs).toSet()
                            "Custom Range" -> parsePageIndices(customPageRangeText, totalPgs).toSet()
                            else -> (0 until totalPgs).toSet()
                        }

                        for (i in 0 until totalPgs) {
                            if (cancelFlag.get()) throw CancellationException()
                            renderer.openPage(i).use { page ->
                                val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                val outPage = doc.startPage(pageInfo)
                                val canvas = outPage.canvas
                                canvas.drawBitmap(bmp, null, Rect(0, 0, page.width, page.height), null)
                                bmp.recycle()

                                if (i in applyIndices) {
                                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = selectedColor.toArgb()
                                        alpha = (opacity * 255).roundToInt().coerceIn(15, 230)
                                        textSize = fontSizePt
                                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                    }
                                    applyPdfWatermarkToCanvas(canvas, page.width, page.height, watermarkText, placementMode, rotationAngle, paint)
                                }

                                doc.finishPage(outPage)
                            }
                            withContext(Dispatchers.Main) { progress = (i + 1f) / totalPgs }
                        }

                        FileOutputStream(outFile).use { doc.writeTo(it) }
                        doc.close()
                    }
                }

                MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                withContext(Dispatchers.Main) {
                    isProcessing = false
                    isTaskUnlockedByAd = false
                    watermarkOutputs.add(outFile)
                    Toast.makeText(context, "Saved watermarked PDF: ${outFile.name}", Toast.LENGTH_LONG).show()
                }
            } catch (_: CancellationException) {
                if (outFile.exists()) outFile.delete()
                withContext(Dispatchers.Main) {
                    isProcessing = false
                    Toast.makeText(context, "Watermark cancelled", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startWatermark() {
        if (selectedPdfUri == null || watermarkText.isBlank()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.PDF_WATERMARK) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performWatermark()
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Save Directory",
            initialPath = destDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { dir -> destDir = dir; showFolderPicker = false }
        )
    }

    ToolWorkspaceShell(
        title = "PDF Watermark",
        icon = Icons.Rounded.Security,
        accentColor = Color(0xFF8B5CF6),
        shortDescription = "Stamp diagonal text watermarks, headers, or footers across PDF pages with live preview, font size, and page range filters.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        dockedActionContent = {
            Button(
                onClick = { startWatermark() },
                enabled = selectedPdfUri != null && watermarkText.isNotBlank() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Stamping Watermark..." else if (selectedPdfUri == null) "Select PDF First" else "Stamp Watermark onto PDF",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Live Page 1 Preview
        if (previewBitmap != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Live Page 1 Watermark Preview", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.4f)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        AsyncImage(
                            model = previewBitmap,
                            contentDescription = "PDF Live Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // File Picker
        TallFilePickerCard(
            title = if (selectedPdfUri == null) "Select PDF Document" else pdfFileName,
            subtitle = if (selectedPdfUri == null) "Tap to pick a PDF document" else "${pdfTotalPages} page(s) · ${FormatUtils.formatBytes(pdfSizeBytes)}",
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = Color(0xFF8B5CF6),
            enabled = !isProcessing,
            onClick = { pickPdfLauncher.launch(arrayOf("application/pdf")) }
        )

        if (selectedPdfUri != null) {
            // Settings Card: Controls
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Watermark Controls", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = watermarkText,
                        onValueChange = { watermarkText = it },
                        label = { Text("Watermark Text") },
                        singleLine = true,
                        enabled = !isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Placement", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(listOf("Center Diagonal", "Tiled Grid", "Header", "Footer", "Bottom Right")) { _, mode ->
                                FilterChip(
                                    selected = placementMode == mode,
                                    onClick = { placementMode = mode },
                                    enabled = !isProcessing,
                                    label = { Text(mode) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Font Size", style = MaterialTheme.typography.labelLarge)
                            Text("${fontSizePt.roundToInt()} pt", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                        }
                        ModernSleekSlider(
                            value = fontSizePt,
                            onValueChange = { fontSizePt = it },
                            valueRange = 18f..72f,
                            activeColor = Color(0xFF8B5CF6),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Rotation Angle", style = MaterialTheme.typography.labelLarge)
                            Text("${rotationAngle.roundToInt()}°", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                        }
                        ModernSleekSlider(
                            value = rotationAngle,
                            onValueChange = { rotationAngle = it },
                            valueRange = -90f..90f,
                            activeColor = Color(0xFF8B5CF6),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opacity", style = MaterialTheme.typography.labelLarge)
                            Text("${(opacity * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                        }
                        ModernSleekSlider(
                            value = opacity,
                            onValueChange = { opacity = it },
                            valueRange = 0.10f..0.85f,
                            activeColor = Color(0xFF8B5CF6),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Watermark Color", style = MaterialTheme.typography.labelLarge)
                        CompactColorPickerRow(
                            selectedColor = selectedColor,
                            onSelectColor = { picked -> if (picked != null) selectedColor = picked },
                            allowNone = false,
                            accentColor = Color(0xFF8B5CF6),
                            isDarkSurface = false
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Apply to Pages", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("All Pages", "First Page", "Skip Page 1", "Custom Range").forEach { mode ->
                                FilterChip(
                                    selected = applyToPagesMode == mode,
                                    onClick = { applyToPagesMode = mode },
                                    enabled = !isProcessing,
                                    label = { Text(mode) }
                                )
                            }
                        }
                    }

                    if (applyToPagesMode == "Custom Range") {
                        OutlinedTextField(
                            value = customPageRangeText,
                            onValueChange = { customPageRangeText = it },
                            label = { Text("Page Range (e.g. 1-3, 5)") },
                            singleLine = true,
                            enabled = !isProcessing,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Save Location Card
            ToolSaveLocationRow(
                dir = destDir,
                accentColor = Color(0xFF8B5CF6),
                enabled = !isProcessing,
                onChangeClick = { showFolderPicker = true }
            )
        }

        if (isProcessing) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }

        // Completed Outputs List
        CompletedOutputsSection(outputs = watermarkOutputs, accentColor = Color(0xFF8B5CF6), onOpenPdf = onOpenPdf)
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.PDF_WATERMARK,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performWatermark()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

private fun applyPdfWatermarkToCanvas(
    canvas: Canvas,
    pw: Int,
    ph: Int,
    text: String,
    placementMode: String,
    rotationAngle: Float,
    paint: Paint
) {
    val tw = paint.measureText(text)
    when (placementMode) {
        "Header" -> {
            canvas.drawText(text, (pw - tw) / 2f, paint.textSize + 20f, paint)
        }
        "Footer" -> {
            canvas.drawText(text, (pw - tw) / 2f, ph - 30f, paint)
        }
        "Bottom Right" -> {
            canvas.drawText(text, pw - tw - 30f, ph - 30f, paint)
        }
        "Tiled Grid" -> {
            canvas.save()
            canvas.rotate(rotationAngle, pw / 2f, ph / 2f)
            val stepX = (tw + 80f).coerceAtLeast(180f)
            val stepY = paint.textSize * 3.5f
            var y = -ph.toFloat()
            while (y < ph * 2f) {
                var x = -pw.toFloat()
                while (x < pw * 2f) {
                    canvas.drawText(text, x, y, paint)
                    x += stepX
                }
                y += stepY
            }
            canvas.restore()
        }
        else -> {
            // Center Diagonal
            canvas.save()
            canvas.rotate(rotationAngle, pw / 2f, ph / 2f)
            canvas.drawText(text, (pw - tw) / 2f, ph / 2f, paint)
            canvas.restore()
        }
    }
}

private fun parsePageIndices(rangeStr: String, totalPages: Int): List<Int> {
    if (totalPages <= 0) return emptyList()
    val clean = rangeStr.trim()
    if (clean.isEmpty()) return (0 until totalPages).toList()
    val picked = linkedSetOf<Int>()
    clean.split(",").forEach { token ->
        val t = token.trim()
        if (t.contains("-")) {
            val parts = t.split("-")
            val s = parts.getOrNull(0)?.toIntOrNull()
            val e = parts.getOrNull(1)?.toIntOrNull()
            if (s != null && e != null) {
                for (p in minOf(s, e)..maxOf(s, e)) {
                    if (p in 1..totalPages) picked.add(p - 1)
                }
            }
        } else {
            val p = t.toIntOrNull()
            if (p != null && p in 1..totalPages) picked.add(p - 1)
        }
    }
    return picked.toList()
}

private fun queryUriName(context: android.content.Context, uri: Uri): String {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    } ?: uri.lastPathSegment ?: "document.pdf"
}

private fun queryUriSize(context: android.content.Context, uri: Uri): Long {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getLong(0) else 0L
    } ?: 0L
}
