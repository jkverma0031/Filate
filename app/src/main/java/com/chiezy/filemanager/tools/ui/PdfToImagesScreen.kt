package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap
import android.graphics.Canvas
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
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToImagesScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfFileName by remember { mutableStateOf("") }
    var pdfTotalPages by remember { mutableStateOf(0) }
    var pdfSizeBytes by remember { mutableStateOf(0L) }

    var pageSelectionMode by remember { mutableStateOf("All") } // All, Odd, Even, Custom Range
    var customPageRangeText by remember { mutableStateOf("1-3, 5") }
    var imageFormat by remember { mutableStateOf("PNG") } // PNG, JPG, WEBP
    var quality by remember { mutableFloatStateOf(92f) }
    var resolutionMode by remember { mutableStateOf("HD (2.0x)") } // Standard (1.5x), HD (2.0x), Print (3.0x)
    var outputMode by remember { mutableStateOf("Individual Images") } // Individual Images, Long Stitched Image, ZIP Archive

    var destDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Filate PDF Pages"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val exportedOutputs = remember { mutableStateListOf<File>() }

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
            exportedOutputs.clear()

            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pdfTotalPages = renderer.pageCount
                }
            }
        }
    }

    val pagesToExportIndices = remember(selectedPdfUri, pageSelectionMode, customPageRangeText, pdfTotalPages) {
        if (pdfTotalPages <= 0) emptyList()
        else when (pageSelectionMode) {
            "Odd" -> (0 until pdfTotalPages).filter { (it + 1) % 2 != 0 }
            "Even" -> (0 until pdfTotalPages).filter { (it + 1) % 2 == 0 }
            "Custom Range" -> parsePageIndices(customPageRangeText, pdfTotalPages)
            else -> (0 until pdfTotalPages).toList()
        }
    }

    val renderScale = when (resolutionMode) {
        "Standard (1.5x)" -> 1.5f
        "Print (3.0x)" -> 3.0f
        else -> 2.0f
    }

    fun performExport() {
        val uri = selectedPdfUri ?: return
        if (pagesToExportIndices.isEmpty()) return
        val outFolder = destDir.apply { if (!exists()) mkdirs() }
        isProcessing = true
        progress = 0f
        exportedOutputs.clear()

        scope.launch(Dispatchers.IO) {
            val base = pdfFileName.substringBeforeLast(".")
            val ext = imageFormat.lowercase()
            val compressFmt = when (imageFormat) {
                "PNG" -> Bitmap.CompressFormat.PNG
                "WEBP" -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.JPEG
            }
            val q = if (imageFormat == "PNG") 100 else quality.roundToInt().coerceIn(10, 100)

            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val created = mutableListOf<File>()

                    if (outputMode == "Long Stitched Image") {
                        // RULE 4: OOM Safety for Long Stitched Image mode
                        // Cap combined stitched bitmap height to max 8192px and recycle individual page bitmaps immediately
                        val maxStitchedHeight = 8192
                        var totalRawH = 0
                        var maxRawW = 100

                        val pageDimensions = pagesToExportIndices.map { idx ->
                            renderer.openPage(idx).use { page ->
                                val pw = (page.width * renderScale).roundToInt()
                                val ph = (page.height * renderScale).roundToInt()
                                totalRawH += ph
                                if (pw > maxRawW) maxRawW = pw
                                pw to ph
                            }
                        }

                        val scaleFactor = if (totalRawH > maxStitchedHeight) {
                            maxStitchedHeight.toFloat() / totalRawH.toFloat()
                        } else 1.0f

                        val stitchedW = (maxRawW * scaleFactor).roundToInt().coerceAtLeast(200)
                        val stitchedH = (totalRawH * scaleFactor).roundToInt().coerceAtLeast(200)

                        val stitchedBmp = Bitmap.createBitmap(stitchedW, stitchedH, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(stitchedBmp)
                        canvas.drawColor(android.graphics.Color.WHITE)

                        var currentY = 0f
                        pagesToExportIndices.forEachIndexed { step, pIdx ->
                            renderer.openPage(pIdx).use { page ->
                                val (pw, ph) = pageDimensions[step]
                                val renderW = (pw * scaleFactor).roundToInt().coerceAtLeast(100)
                                val renderH = (ph * scaleFactor).roundToInt().coerceAtLeast(100)

                                val pageBmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                                pageBmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val drawX = (stitchedW - renderW) / 2f
                                canvas.drawBitmap(pageBmp, drawX, currentY, null)
                                currentY += renderH

                                // Recycle page bitmap immediately after drawing onto stitched canvas
                                pageBmp.recycle()
                            }
                            withContext(Dispatchers.Main) { progress = (step + 1f) / pagesToExportIndices.size }
                        }

                        val outFile = FileUtils.getNonConflictingFile(outFolder, "${base}_stitched.$ext")
                        FileOutputStream(outFile).use { fos -> stitchedBmp.compress(compressFmt, q, fos) }
                        stitchedBmp.recycle()
                        created.add(outFile)
                        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                    } else if (outputMode == "ZIP Archive") {
                        val tempFolder = File(context.cacheDir, "pdf_to_img_${System.currentTimeMillis()}").apply { mkdirs() }
                        val tempFiles = mutableListOf<File>()

                        pagesToExportIndices.forEachIndexed { step, pIdx ->
                            renderer.openPage(pIdx).use { page ->
                                val w = (page.width * renderScale).roundToInt()
                                val h = (page.height * renderScale).roundToInt()
                                val pageBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                pageBmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val imgFile = File(tempFolder, "page_${pIdx + 1}.$ext")
                                FileOutputStream(imgFile).use { fos -> pageBmp.compress(compressFmt, q, fos) }
                                pageBmp.recycle()
                                tempFiles.add(imgFile)
                            }
                            withContext(Dispatchers.Main) { progress = (step + 1f) / pagesToExportIndices.size }
                        }

                        val zipOutFile = FileUtils.getNonConflictingFile(outFolder, "${base}_images.zip")
                        val zip = ZipFile(zipOutFile)
                        tempFiles.forEach { zip.addFile(it) }
                        tempFolder.deleteRecursively()
                        created.add(zipOutFile)
                        MediaScannerConnection.scanFile(context, arrayOf(zipOutFile.absolutePath), null, null)
                    } else {
                        // Individual Images
                        pagesToExportIndices.forEachIndexed { step, pIdx ->
                            renderer.openPage(pIdx).use { page ->
                                val w = (page.width * renderScale).roundToInt()
                                val h = (page.height * renderScale).roundToInt()
                                val pageBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                pageBmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val imgFile = FileUtils.getNonConflictingFile(outFolder, "${base}_page_${pIdx + 1}.$ext")
                                FileOutputStream(imgFile).use { fos -> pageBmp.compress(compressFmt, q, fos) }
                                pageBmp.recycle()
                                created.add(imgFile)
                                MediaScannerConnection.scanFile(context, arrayOf(imgFile.absolutePath), null, null)
                            }
                            withContext(Dispatchers.Main) { progress = (step + 1f) / pagesToExportIndices.size }
                        }
                    }

                    withContext(Dispatchers.Main) {
                        isProcessing = false
                        isTaskUnlockedByAd = false
                        exportedOutputs.addAll(created)
                        Toast.makeText(context, "Exported ${created.size} file(s)", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    fun startExport() {
        if (selectedPdfUri == null || pagesToExportIndices.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.PDF_TO_IMAGES) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performExport()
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
        title = "PDF to Images",
        icon = Icons.Rounded.PhotoLibrary,
        accentColor = Color(0xFF0EA5E9),
        shortDescription = "Export PDF pages as PNG, JPG, or WEBP images with page range filters, custom resolution, and OOM-safe long stitched image support.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        dockedActionContent = {
            Button(
                onClick = { startExport() },
                enabled = selectedPdfUri != null && pagesToExportIndices.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Exporting Pages..." else if (selectedPdfUri == null) "Select PDF First" else "Export ${pagesToExportIndices.size} Page(s) as $imageFormat",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // File Picker
        TallFilePickerCard(
            title = if (selectedPdfUri == null) "Select PDF Document" else pdfFileName,
            subtitle = if (selectedPdfUri == null) "Tap to pick a PDF document" else "${pdfTotalPages} page(s) · ${FormatUtils.formatBytes(pdfSizeBytes)}",
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = Color(0xFF0EA5E9),
            enabled = !isProcessing,
            onClick = { pickPdfLauncher.launch(arrayOf("application/pdf")) }
        )

        if (selectedPdfUri != null) {
            // Settings Card: Page Range & Formats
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
                    Text("Page Range & Image Settings", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Page Filter", style = MaterialTheme.typography.labelLarge)
                            Text("Exporting ${pagesToExportIndices.size} of $pdfTotalPages page(s)", fontWeight = FontWeight.Bold, color = Color(0xFF0EA5E9), style = MaterialTheme.typography.labelMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("All", "Odd", "Even", "Custom Range").forEach { mode ->
                                FilterChip(
                                    selected = pageSelectionMode == mode,
                                    onClick = { pageSelectionMode = mode },
                                    enabled = !isProcessing,
                                    label = { Text(mode) }
                                )
                            }
                        }
                    }

                    if (pageSelectionMode == "Custom Range") {
                        OutlinedTextField(
                            value = customPageRangeText,
                            onValueChange = { customPageRangeText = it },
                            label = { Text("Custom Page Range (e.g. 1-3, 5)") },
                            singleLine = true,
                            enabled = !isProcessing,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Image Format", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PNG", "JPG", "WEBP").forEach { fmt ->
                                FilterChip(
                                    selected = imageFormat == fmt,
                                    onClick = { imageFormat = fmt },
                                    enabled = !isProcessing,
                                    label = { Text(fmt, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }

                    if (imageFormat != "PNG") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Quality Level", style = MaterialTheme.typography.labelLarge)
                                Text("${quality.roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF0EA5E9))
                            }
                            ModernSleekSlider(
                                value = quality,
                                onValueChange = { quality = it },
                                valueRange = 40f..100f,
                                activeColor = Color(0xFF0EA5E9),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Render Resolution", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Standard (1.5x)", "HD (2.0x)", "Print (3.0x)").forEach { res ->
                                FilterChip(
                                    selected = resolutionMode == res,
                                    onClick = { resolutionMode = res },
                                    enabled = !isProcessing,
                                    label = { Text(res) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Output Mode", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(listOf("Individual Images", "Long Stitched Image", "ZIP Archive")) { _, mode ->
                                FilterChip(
                                    selected = outputMode == mode,
                                    onClick = { outputMode = mode },
                                    enabled = !isProcessing,
                                    label = { Text(mode, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }
                }
            }

            // Save Location Card
            ToolSaveLocationRow(
                dir = destDir,
                accentColor = Color(0xFF0EA5E9),
                enabled = !isProcessing,
                onChangeClick = { showFolderPicker = true }
            )
        }

        if (isProcessing) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }

        // Completed Outputs List
        CompletedOutputsSection(outputs = exportedOutputs, accentColor = Color(0xFF0EA5E9))
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.PDF_TO_IMAGES,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performExport()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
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
