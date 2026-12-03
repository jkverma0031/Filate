package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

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

    var imageFormat by remember { mutableStateOf("PNG") } // PNG or JPG
    var customPrefix by remember { mutableStateOf("") }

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
            customPrefix = name.substringBeforeLast(".")
            exportedOutputs.clear()

            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pdfTotalPages = renderer.pageCount
                }
            }
        }
    }

    fun performExport() {
        val uri = selectedPdfUri ?: return
        if (pdfTotalPages <= 0) return
        val outFolder = destDir.apply { if (!exists()) mkdirs() }
        isProcessing = true
        progress = 0f
        exportedOutputs.clear()

        scope.launch(Dispatchers.IO) {
            val base = if (customPrefix.isNotBlank()) customPrefix.trim() else pdfFileName.substringBeforeLast(".")
            val ext = imageFormat.lowercase()
            val compressFmt = if (imageFormat == "PNG") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG

            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val created = mutableListOf<File>()

                    for (pIdx in 0 until renderer.pageCount) {
                        renderer.openPage(pIdx).use { page ->
                            val w = (page.width * 2).coerceIn(600, 2400)
                            val h = (page.height * 2).coerceIn(600, 3200)
                            val pageBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            pageBmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val imgFile = FileUtils.getNonConflictingFile(outFolder, "${base}_page_${pIdx + 1}.$ext")
                            FileOutputStream(imgFile).use { fos -> pageBmp.compress(compressFmt, 92, fos) }
                            pageBmp.recycle()
                            created.add(imgFile)
                            MediaScannerConnection.scanFile(context, arrayOf(imgFile.absolutePath), null, null)
                        }
                        withContext(Dispatchers.Main) { progress = (pIdx + 1f) / renderer.pageCount }
                    }

                    withContext(Dispatchers.Main) {
                        isProcessing = false
                        isTaskUnlockedByAd = false
                        exportedOutputs.addAll(created)
                        selectedPdfUri = null
                        pdfFileName = ""
                        pdfTotalPages = 0
                        Toast.makeText(context, "Exported ${created.size} image(s)", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    fun startExport() {
        if (selectedPdfUri == null || pdfTotalPages <= 0) return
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
        shortDescription = "Export all pages of a PDF document as high-resolution PNG or JPG image files.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = AppTool.PDF_TO_IMAGES,
        dockedActionContent = {
            Button(
                onClick = { startExport() },
                enabled = selectedPdfUri != null && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Exporting Images..." else if (selectedPdfUri == null) "Select PDF First" else "Export $pdfTotalPages Page(s) as $imageFormat",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Section 1: File Picker Card
        TallFilePickerCard(
            title = if (selectedPdfUri == null) "Select PDF Document" else pdfFileName,
            subtitle = if (selectedPdfUri == null) "Tap to pick a PDF document" else "${pdfTotalPages} page(s) · ${FormatUtils.formatBytes(pdfSizeBytes)}",
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = Color(0xFF0EA5E9),
            enabled = !isProcessing,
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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Output Settings", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Image Format", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PNG", "JPG").forEach { fmt ->
                                FilterChip(
                                    selected = imageFormat == fmt,
                                    onClick = { imageFormat = fmt },
                                    enabled = !isProcessing,
                                    label = { Text(fmt, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customPrefix,
                        onValueChange = { customPrefix = it },
                        label = { Text("Custom Image Name Prefix (Optional)") },
                        singleLine = true,
                        enabled = !isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ToolSaveLocationRow(
                        dir = destDir,
                        accentColor = Color(0xFF0EA5E9),
                        enabled = !isProcessing,
                        onChangeClick = { showFolderPicker = true }
                    )
                }
            }
        }

        if (isProcessing) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }

        // Section 3: Completed Outputs List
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
