package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.PdfStudioDialog
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import com.chiezy.filemanager.util.ImageToPdfConverter
import com.chiezy.filemanager.util.ScanFilter
import com.chiezy.filemanager.util.ScannedPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorLauncherScreen(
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
    var customName by remember { mutableStateOf("") }

    val studioPages = remember { mutableStateListOf<ScannedPage>() }
    var showStudio by remember { mutableStateOf(false) }
    var isExtracting by remember { mutableStateOf(false) }

    var destDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    val editedOutputs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val addImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val added = uris.mapNotNull { u ->
                    val f = File(context.cacheDir, "pdf_edit_extra_${System.nanoTime()}.jpg")
                    val ok = runCatching {
                        context.contentResolver.openInputStream(u)?.use { inp -> FileOutputStream(f).use { inp.copyTo(it) } }
                        true
                    }.getOrDefault(false)
                    if (ok && f.exists()) ScannedPage(f) else null
                }
                withContext(Dispatchers.Main) { studioPages.addAll(added) }
            }
        }
    }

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
            customName = name.substringBeforeLast(".")
            editedOutputs.clear()

            isExtracting = true
            scope.launch {
                val extracted = withContext(Dispatchers.IO) {
                    val out = mutableListOf<ScannedPage>()
                    runCatching {
                        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                pdfTotalPages = renderer.pageCount
                                for (i in 0 until renderer.pageCount) {
                                    renderer.openPage(i).use { page ->
                                        val w = (page.width * 2).coerceIn(600, 1800)
                                        val h = (page.height * 2).coerceIn(600, 2600)
                                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(android.graphics.Color.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        val tempFile = File(context.cacheDir, "pdf_studio_page_${System.currentTimeMillis()}_$i.jpg")
                                        FileOutputStream(tempFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                                        bmp.recycle()
                                        out.add(ScannedPage(tempFile))
                                    }
                                }
                            }
                        }
                    }
                    out
                }
                isExtracting = false
                if (extracted.isNotEmpty()) {
                    studioPages.clear()
                    studioPages.addAll(extracted)
                } else {
                    Toast.makeText(context, "Unable to read PDF pages", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startEditor() {
        if (selectedPdfUri == null) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.PDF_EDITOR) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        if (studioPages.isNotEmpty()) showStudio = true
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Save Location",
            initialPath = destDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { dir -> destDir = dir; showFolderPicker = false }
        )
    }

    if (showStudio && studioPages.isNotEmpty()) {
        PdfStudioDialog(
            title = "PDF Page Editor",
            pages = studioPages,
            defaultFileName = if (customName.isNotBlank()) customName.trim() else "${pdfFileName.substringBeforeLast(".")}_edited",
            defaultFilter = ScanFilter.ORIGINAL,
            onAddImagesClick = { addImageLauncher.launch("image/*") },
            onTakePhotoClick = { Toast.makeText(context, "Use PDF Scanner to capture camera pages", Toast.LENGTH_SHORT).show() },
            onDismiss = { showStudio = false },
            onExportPdf = { finalPages, fileName, exportDir, globalFilter, pageSize, margin ->
                showStudio = false
                scope.launch {
                    val cleanDir = exportDir.apply { if (!exists()) mkdirs() }
                    val outFile = FileUtils.getNonConflictingFile(cleanDir, "${fileName.removeSuffix(".pdf")}.pdf")
                    val res = ImageToPdfConverter.convertScannedPagesToPdf(
                        context = context,
                        pages = finalPages,
                        outputPdfFile = outFile,
                        filter = globalFilter,
                        pageSize = pageSize,
                        margin = margin
                    )
                    res.onSuccess { pdf ->
                        isTaskUnlockedByAd = false
                        editedOutputs.add(pdf)
                        selectedPdfUri = null
                        pdfFileName = ""
                        pdfTotalPages = 0
                        studioPages.clear()
                        MediaScannerConnection.scanFile(context, arrayOf(pdf.absolutePath), null, null)
                        Toast.makeText(context, "Saved ${pdf.name}", Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.localizedMessage ?: "Export failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    ToolWorkspaceShell(
        title = "PDF Studio & Editor",
        icon = Icons.Rounded.Edit,
        accentColor = Color(0xFFEC4899),
        shortDescription = "Crop margins, apply scan filters, adjust brightness/contrast, reorder pages, append new images, and export clean PDF copies.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = AppTool.PDF_EDITOR,
        dockedActionContent = {
            Button(
                onClick = { startEditor() },
                enabled = selectedPdfUri != null && !isExtracting,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isExtracting) "Loading PDF Pages..." else if (selectedPdfUri == null) "Select PDF First" else "Open PDF Page Editor",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Section 1: File Picker Card
        TallFilePickerCard(
            title = if (selectedPdfUri == null) "Select PDF to Edit" else pdfFileName,
            subtitle = if (selectedPdfUri == null) "Crop, filter, rotate, annotate & reorder PDF pages" else "${pdfTotalPages} page(s) · ${FormatUtils.formatBytes(pdfSizeBytes)}",
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = Color(0xFFEC4899),
            enabled = !isExtracting,
            onClick = { pickPdfLauncher.launch(arrayOf("application/pdf")) }
        )

        if (selectedPdfUri != null) {
            // Section 2: Output Settings Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Output Settings", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Output PDF Name (Optional)") },
                        singleLine = true,
                        enabled = !isExtracting,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ToolSaveLocationRow(
                        dir = destDir,
                        accentColor = Color(0xFFEC4899),
                        enabled = !isExtracting,
                        onChangeClick = { showFolderPicker = true }
                    )
                }
            }
        }

        if (isExtracting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Section 3: Completed Outputs List
        CompletedOutputsSection(outputs = editedOutputs, accentColor = Color(0xFFEC4899), onOpenPdf = onOpenPdf)
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.PDF_EDITOR,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                startEditor()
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
