package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap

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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

private data class SelectedPdfItem(
    val uri: Uri,
    val name: String,
    val pageCount: Int,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PdfMergeToolScreen(
    onNavigateBack: () -> Unit,
    onPdfMerged: (String) -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = Color(0xFFD81B60)

    val selectedPdfs = remember { mutableStateListOf<SelectedPdfItem>() }
    var outputName by remember { mutableStateOf("Merged_${System.currentTimeMillis() % 100000}") }
    var destDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSeeAllSheet by remember { mutableStateOf(false) }

    var isMerging by remember { mutableStateOf(false) }
    var mergeProgress by remember { mutableFloatStateOf(0f) }
    var mergeJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    val mergedOutputs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            mergedOutputs.clear()
            scope.launch(Dispatchers.IO) {
                var invalidCount = 0
                val added = uris.mapNotNull { uri ->
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: uri.lastPathSegment ?: "Document.pdf"
                        val ext = name.substringAfterLast(".", "").lowercase()
                        if (ext == "pdf") {
                            val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@mapNotNull null
                            val size = pfd.statSize.coerceAtLeast(0L)
                            val count = pfd.use { fd -> PdfRenderer(fd).use { it.pageCount } }
                            SelectedPdfItem(uri, name, count, size)
                        } else {
                            invalidCount++
                            null
                        }
                    }.getOrNull()
                }
                withContext(Dispatchers.Main) {
                    selectedPdfs.addAll(added)
                    if (invalidCount > 0) {
                        Toast.makeText(context, "Only .pdf files can be selected", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val totalPages = remember(selectedPdfs.size) { selectedPdfs.sumOf { it.pageCount } }
    val totalBytes = remember(selectedPdfs.size) { selectedPdfs.sumOf { it.sizeBytes } }

    fun performMerge() {
        if (selectedPdfs.size < 2) return
        cancelFlag.set(false)
        isMerging = true
        mergeProgress = 0f
        mergedOutputs.clear()

        mergeJob = scope.launch(Dispatchers.IO) {
            val outFolder = destDir.apply { if (!exists()) mkdirs() }
            val rawName = if (outputName.isNotBlank()) outputName.trim() else "Merged_${System.currentTimeMillis() % 100000}"
            val outFile = FileUtils.getNonConflictingFile(outFolder, "${rawName.removeSuffix(".pdf")}.pdf")

            runCatching {
                val doc = PdfDocument()
                var globalPageCount = 0
                val totalPgs = totalPages.coerceAtLeast(1)

                selectedPdfs.forEach { item ->
                    if (cancelFlag.get()) throw CancellationException()
                    context.contentResolver.openFileDescriptor(item.uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                if (cancelFlag.get()) throw CancellationException()
                                renderer.openPage(i).use { page ->
                                    val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(android.graphics.Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                    globalPageCount++
                                    val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, globalPageCount).create()
                                    val outPage = doc.startPage(pageInfo)
                                    outPage.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, page.width, page.height), null)
                                    doc.finishPage(outPage)
                                    bmp.recycle()
                                }
                                withContext(Dispatchers.Main) { mergeProgress = (globalPageCount.toFloat() / totalPgs).coerceIn(0f, 1f) }
                            }
                        }
                    }
                }

                FileOutputStream(outFile).use { doc.writeTo(it) }
                doc.close()
                MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)

                withContext(Dispatchers.Main) {
                    isMerging = false
                    isTaskUnlockedByAd = false
                    mergedOutputs.add(outFile)
                    selectedPdfs.clear()
                    Toast.makeText(context, "Merged PDF saved: ${outFile.name}", Toast.LENGTH_LONG).show()
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    isMerging = false
                    if (outFile.exists()) outFile.delete()
                    Toast.makeText(context, if (err is CancellationException) "Merge cancelled" else "Merge failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startMerge() {
        if (selectedPdfs.size < 2) {
            Toast.makeText(context, "Please select 2 or more PDFs to merge", Toast.LENGTH_SHORT).show()
            return
        }
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.PDF_MERGE) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performMerge()
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Output Directory",
            initialPath = destDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { picked -> destDir = picked; showFolderPicker = false }
        )
    }

    ToolWorkspaceShell(
        title = "Merge PDFs",
        icon = Icons.Rounded.MergeType,
        accentColor = accentColor,
        shortDescription = "Combine multiple PDF files into one ordered document with custom page reordering.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = AppTool.PDF_MERGE,
        dockedActionContent = {
            Button(
                onClick = { startMerge() },
                enabled = selectedPdfs.size >= 2 && !isMerging,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.MergeType, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isMerging) "Merging PDFs..." else if (selectedPdfs.size < 2) "Select 2+ PDFs to Merge" else "Merge ${selectedPdfs.size} PDFs ($totalPages Pages)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Section 1: File Picker Card
        TallFilePickerCard(
            title = if (selectedPdfs.isEmpty()) "Select PDFs to Merge" else "${selectedPdfs.size} PDF(s) Selected",
            subtitle = if (selectedPdfs.isEmpty()) "Tap to pick 2 or more PDF documents" else "$totalPages page(s) · ${FormatUtils.formatBytes(totalBytes)}",
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = accentColor,
            enabled = !isMerging,
            onClick = { multiPicker.launch(arrayOf("application/pdf")) }
        )

        // Staged Files Strip
        if (selectedPdfs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedPdfs.size} PDF(s) Selected ($totalPages pages)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { showSeeAllSheet = true }, enabled = !isMerging) {
                        Text("Manage / Reorder (${selectedPdfs.size})", fontWeight = FontWeight.Bold)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(selectedPdfs, key = { idx, item -> "${idx}_${item.uri}" }) { idx, item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                }
                                Column {
                                    Text(
                                        text = "${idx + 1}. ${item.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(115.dp)
                                    )
                                    Text(
                                        text = "${item.pageCount} page(s) · ${FormatUtils.formatBytes(item.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!isMerging) {
                                    IconButton(
                                        onClick = { selectedPdfs.removeAt(idx) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Output Settings Card (ALWAYS VISIBLE)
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
                    value = outputName,
                    onValueChange = { outputName = it },
                    label = { Text("Merged PDF Filename") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    enabled = !isMerging,
                    modifier = Modifier.fillMaxWidth()
                )

                ToolSaveLocationRow(
                    dir = destDir,
                    accentColor = accentColor,
                    enabled = !isMerging,
                    onChangeClick = { showFolderPicker = true }
                )
            }
        }

        if (isMerging) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(progress = { mergeProgress }, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Merging pages...", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = { cancelFlag.set(true); mergeJob?.cancel() }) {
                        Text("Cancel", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Section 3: Completed Outputs List
        CompletedOutputsSection(outputs = mergedOutputs, accentColor = accentColor, onOpenPdf = onPdfMerged)
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.PDF_MERGE,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performMerge()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }

    if (showSeeAllSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSeeAllSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Selected PDFs (${selectedPdfs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { selectedPdfs.clear(); showSeeAllSheet = false }) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(selectedPdfs) { idx, item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.pageCount} page(s) · ${FormatUtils.formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { selectedPdfs.removeAt(idx) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { showSeeAllSheet = false },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
