package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.ModernSleekSlider
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

private data class CompressorPdfItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfCompressorScreen(
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedPdfs = remember { mutableStateListOf<CompressorPdfItem>() }
    var preset by remember { mutableStateOf("Balanced") } // WhatsApp/Email, Balanced, Print HD, Custom
    var renderScale by remember { mutableFloatStateOf(1.15f) }
    var jpegQuality by remember { mutableFloatStateOf(66f) }
    var grayscaleMode by remember { mutableStateOf(false) }
    var outputDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    val savedPdfs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    fun applyPreset(p: String) {
        preset = p
        when (p) {
            "WhatsApp / Email" -> { renderScale = 0.85f; jpegQuality = 44f }
            "Balanced" -> { renderScale = 1.15f; jpegQuality = 66f }
            "Print HD" -> { renderScale = 1.50f; jpegQuality = 84f }
        }
    }

    fun resetDefaults() {
        applyPreset("Balanced")
        grayscaleMode = false
    }

    val totalCurrentBytes = remember(selectedPdfs.size) { selectedPdfs.sumOf { it.sizeBytes } }
    val estimatedRatio = remember(renderScale, jpegQuality, grayscaleMode) {
        val qFactor = (jpegQuality / 100f) * 0.62f + 0.14f
        val dpiFactor = (renderScale / 1.5f).coerceIn(0.45f, 1.0f)
        val grayFactor = if (grayscaleMode) 0.72f else 1.0f
        (qFactor * dpiFactor * grayFactor).coerceIn(0.15f, 0.92f)
    }
    val estimatedOutBytes = remember(totalCurrentBytes, estimatedRatio) {
        (totalCurrentBytes * estimatedRatio).toLong()
    }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            savedPdfs.clear()
            var invalidCount = 0
            uris.forEach { uri ->
                val name = queryUriName(context, uri)
                val ext = name.substringAfterLast(".", "").lowercase()
                if (ext == "pdf") {
                    if (selectedPdfs.none { it.uri == uri }) {
                        selectedPdfs.add(CompressorPdfItem(uri, name, queryUriSize(context, uri)))
                    }
                } else {
                    invalidCount++
                }
            }
            if (invalidCount > 0) {
                Toast.makeText(context, "Only .pdf files can be selected", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun performCompress() {
        if (selectedPdfs.isEmpty()) return
        val dir = outputDir.apply { if (!exists()) mkdirs() }
        cancelFlag.set(false)
        isProcessing = true
        savedPdfs.clear()
        val snapshot = selectedPdfs.toList()

        activeJob = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val grayPaint = if (grayscaleMode) {
                        Paint().apply {
                            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
                        }
                    } else null

                    snapshot.forEachIndexed { fileIdx, item ->
                        if (cancelFlag.get()) throw CancellationException()
                        val base = item.name.substringBeforeLast(".")
                        val outFile = FileUtils.getNonConflictingFile(dir, "${base}_compressed.pdf")

                        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(item.uri, "r")
                            ?: return@forEachIndexed
                        pfd.use {
                            PdfRenderer(it).use { renderer ->
                                val doc = PdfDocument()
                                val totalPgs = renderer.pageCount.coerceAtLeast(1)
                                for (i in 0 until renderer.pageCount) {
                                    if (cancelFlag.get()) throw CancellationException()
                                    renderer.openPage(i).use { page ->
                                        val w = (page.width * renderScale).roundToInt().coerceAtLeast(200)
                                        val h = (page.height * renderScale).roundToInt().coerceAtLeast(200)
                                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(android.graphics.Color.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                        val targetBmp = if (grayPaint != null) {
                                            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { gb ->
                                                Canvas(gb).drawBitmap(bmp, 0f, 0f, grayPaint)
                                                bmp.recycle()
                                            }
                                        } else bmp
                                        val baos = ByteArrayOutputStream()
                                        targetBmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality.roundToInt(), baos)
                                        targetBmp.recycle()
                                        val jpg = BitmapFactory.decodeByteArray(baos.toByteArray(), 0, baos.size())
                                        val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                        val outPage = doc.startPage(pageInfo)
                                        outPage.canvas.drawBitmap(jpg, null, Rect(0, 0, page.width, page.height), null)
                                        doc.finishPage(outPage)
                                        jpg.recycle()
                                    }
                                    val overall = (fileIdx + (i + 1f) / totalPgs) / snapshot.size
                                    withContext(Dispatchers.Main) { progress = overall }
                                }
                                FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
                                doc.close()
                            }
                        }
                        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                        withContext(Dispatchers.Main) { savedPdfs.add(outFile) }
                    }
                }
                withContext(Dispatchers.Main) {
                    isTaskUnlockedByAd = false
                    Toast.makeText(context, "Compressed ${savedPdfs.size} PDF(s)", Toast.LENGTH_LONG).show()
                }
            } catch (_: CancellationException) {
                withContext(Dispatchers.Main) { Toast.makeText(context, "Compression cancelled", Toast.LENGTH_SHORT).show() }
            } finally {
                withContext(Dispatchers.Main) { isProcessing = false }
            }
        }
    }

    fun startCompress() {
        if (selectedPdfs.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.PDF_COMPRESSOR) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performCompress()
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Save Directory",
            initialPath = outputDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { picked -> outputDir = picked; showFolderPicker = false }
        )
    }

    ToolWorkspaceShell(
        title = "PDF Compressor",
        icon = Icons.Rounded.FolderZip,
        accentColor = Color(0xFF10B981),
        shortDescription = "Shrink large PDF file sizes offline with custom DPI scaling, quality presets, and grayscale monochrome print mode.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        dockedActionContent = {
            Button(
                onClick = { startCompress() },
                enabled = selectedPdfs.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Compress, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Compressing..." else if (selectedPdfs.isEmpty()) "Select PDFs to Compress" else "Compress ${selectedPdfs.size} PDF(s)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // File Picker
        TallFilePickerCard(
            title = if (selectedPdfs.isEmpty()) "Select PDFs to Compress" else "${selectedPdfs.size} PDF(s) Selected",
            subtitle = if (selectedPdfs.isEmpty()) "Tap to pick PDFs (single or batch)" else "Current total: ${FormatUtils.formatBytes(totalCurrentBytes)}",
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = Color(0xFF10B981),
            enabled = !isProcessing,
            onClick = { multiPicker.launch(arrayOf("application/pdf")) }
        )

        // Settings Card: Compression Controls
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Compression Controls", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { resetDefaults() }, enabled = !isProcessing) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("WhatsApp / Email", "Balanced", "Print HD").forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = { applyPreset(p) },
                            enabled = !isProcessing,
                            label = { Text(p, fontSize = 11.sp) }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Image Quality", style = MaterialTheme.typography.labelLarge)
                        Text("${jpegQuality.roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                    }
                    ModernSleekSlider(
                        value = jpegQuality,
                        onValueChange = { jpegQuality = it; preset = "Custom" },
                        valueRange = 30f..95f,
                        activeColor = Color(0xFF10B981),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Render Resolution DPI", style = MaterialTheme.typography.labelLarge)
                        Text("${(renderScale * 100).roundToInt()} DPI", fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                    }
                    ModernSleekSlider(
                        value = renderScale,
                        onValueChange = { renderScale = it; preset = "Custom" },
                        valueRange = 0.72f..2.0f,
                        activeColor = Color(0xFF10B981),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Grayscale Monochrome Mode", fontWeight = FontWeight.SemiBold)
                        Text("Convert color pages to compact black & white", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = grayscaleMode, onCheckedChange = { grayscaleMode = it }, enabled = !isProcessing)
                }
            }
        }

        // Live Size Estimate Card
        if (totalCurrentBytes > 0L) {
            val savedPct = (((totalCurrentBytes - estimatedOutBytes).toFloat() / totalCurrentBytes) * 100f).roundToInt().coerceIn(5, 88)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF10B981).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Current Size", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(FormatUtils.formatBytes(totalCurrentBytes), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    Text("→", style = MaterialTheme.typography.titleLarge, color = Color(0xFF10B981))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Estimated Size (-$savedPct%)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
                        Text("~${FormatUtils.formatBytes(estimatedOutBytes)}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = Color(0xFF10B981))
                    }
                }
            }
        }

        // Save Location
        ToolSaveLocationRow(
            dir = outputDir,
            accentColor = Color(0xFF10B981),
            enabled = !isProcessing,
            onChangeClick = { showFolderPicker = true }
        )

        if (isProcessing) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
        }

        // Completed Outputs List
        CompletedOutputsSection(outputs = savedPdfs, accentColor = Color(0xFF10B981), onOpenPdf = onOpenPdf)
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.PDF_COMPRESSOR,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performCompress()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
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
