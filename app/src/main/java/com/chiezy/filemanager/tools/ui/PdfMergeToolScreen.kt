package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfMergeToolScreen(
    onNavigateBack: () -> Unit,
    onPdfMerged: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selectedPdfs = remember { mutableStateListOf<SelectedPdfItem>() }
    var outputName by remember { mutableStateOf("Merged_${System.currentTimeMillis() % 100000}") }
    var destDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showDeviceMultiPicker by remember { mutableStateOf(false) }
    var devicePdfFiles by remember { mutableStateOf<List<File>>(emptyList()) }

    var isMerging by remember { mutableStateOf(false) }
    var mergeProgress by remember { mutableFloatStateOf(0f) }
    var mergeStatus by remember { mutableStateOf("") }
    var mergeJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }

    val systemPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                var invalidCount = 0
                val added = uris.mapNotNull { uri ->
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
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

    fun openInAppMultiPicker() {
        showDeviceMultiPicker = true
        scope.launch(Dispatchers.IO) {
            val found = mutableListOf<File>()
            fun scan(dir: File, depth: Int) {
                if (depth > 4 || found.size > 150) return
                dir.listFiles()?.forEach { f ->
                    if (f.isDirectory && !f.name.startsWith(".") && f.name != "Android") scan(f, depth + 1)
                    else if (f.isFile && f.extension.equals("pdf", true)) found.add(f)
                }
            }
            scan(Environment.getExternalStorageDirectory(), 0)
            withContext(Dispatchers.Main) {
                devicePdfFiles = found.sortedByDescending { it.lastModified() }
            }
        }
    }

    val totalPages = remember(selectedPdfs.size) { selectedPdfs.sumOf { it.pageCount } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Merge PDFs", fontWeight = FontWeight.Bold)
                        Text(
                            "${selectedPdfs.size} file(s) · $totalPages pages · Originals kept untouched",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (!isMerging) onNavigateBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { openInAppMultiPicker() },
                    enabled = !isMerging,
                    modifier = Modifier.weight(1f).height(60.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Select PDFs", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { systemPickerLauncher.launch(arrayOf("application/pdf")) },
                    enabled = !isMerging,
                    modifier = Modifier.weight(1f).height(60.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Browse System", fontWeight = FontWeight.SemiBold)
                }
            }

            OutlinedTextField(
                value = outputName,
                onValueChange = { outputName = it },
                label = { Text("Merged Copy File Name") },
                singleLine = true,
                enabled = !isMerging,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Save Location (saves a new copy)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            destDir.absolutePath.replace(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage"),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { showFolderPicker = true }, enabled = !isMerging) { Text("Change") }
                }
            }

            var draggedIndex by remember { mutableIntStateOf(-1) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(selectedPdfs, key = { idx, item -> "${idx}_${item.uri}" }) { index, item ->
                    val isDragging = index == draggedIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDragging) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            width = if (isDragging) 1.5.dp else 0.8.dp,
                            color = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 5f else 1f)
                            .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Drag to reorder",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(22.dp)
                                    .pointerInput(index, selectedPdfs.size) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggedIndex = index
                                                dragOffsetY = 0f
                                            },
                                            onDragEnd = {
                                                draggedIndex = -1
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggedIndex = -1
                                                dragOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount.y
                                                val threshold = 70f
                                                if (dragOffsetY > threshold && draggedIndex < selectedPdfs.lastIndex) {
                                                    val curr = draggedIndex
                                                    val target = curr + 1
                                                    val tmp = selectedPdfs[curr]
                                                    selectedPdfs[curr] = selectedPdfs[target]
                                                    selectedPdfs[target] = tmp
                                                    draggedIndex = target
                                                    dragOffsetY = 0f
                                                } else if (dragOffsetY < -threshold && draggedIndex > 0) {
                                                    val curr = draggedIndex
                                                    val target = curr - 1
                                                    val tmp = selectedPdfs[curr]
                                                    selectedPdfs[curr] = selectedPdfs[target]
                                                    selectedPdfs[target] = tmp
                                                    draggedIndex = target
                                                    dragOffsetY = 0f
                                                }
                                            }
                                        )
                                    }
                            )

                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${item.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.pageCount} page(s)" + if (item.sizeBytes > 0) " · ${FormatUtils.formatBytes(item.sizeBytes)}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { selectedPdfs.removeAt(index) }, enabled = !isMerging) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                            }
                            }
                        }
                    }
                }
            }

            if (isMerging) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(progress = { mergeProgress }, modifier = Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mergeStatus, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            OutlinedButton(
                                onClick = {
                                    cancelFlag.set(true)
                                    mergeJob?.cancel()
                                }
                            ) {
                                Icon(Icons.Rounded.Cancel, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cancel Merge")
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = {
                        cancelFlag.set(false)
                        isMerging = true
                        mergeProgress = 0f
                        mergeStatus = "Starting merge..."
                        mergeJob = scope.launch {
                            val result = mergePdfUrisCancellable(
                                context = context,
                                uris = selectedPdfs.map { it.uri },
                                totalPages = totalPages.coerceAtLeast(1),
                                destDir = destDir,
                                rawName = outputName.trim(),
                                cancelFlag = cancelFlag,
                                onProgress = { done, total ->
                                    mergeProgress = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                    mergeStatus = "Merging page $done of $total..."
                                }
                            )
                            isMerging = false
                            result.onSuccess { out ->
                                Toast.makeText(context, "Merged copy saved: ${out.name}", Toast.LENGTH_LONG).show()
                                onPdfMerged(out.absolutePath)
                            }.onFailure { err ->
                                if (err is CancellationException) {
                                    Toast.makeText(context, "Merge cancelled — partial file deleted", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Merge failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    enabled = selectedPdfs.size >= 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Merge ${selectedPdfs.size} PDFs", fontWeight = FontWeight.Bold)
                }
            }
        }

    if (showDeviceMultiPicker) {
        val checked = remember { mutableStateListOf<File>() }
        var pickerQuery by remember { mutableStateOf("") }
        val filteredPdfs = remember(devicePdfFiles, pickerQuery) {
            val q = pickerQuery.trim()
            if (q.isEmpty()) devicePdfFiles else devicePdfFiles.filter { it.name.contains(q, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { showDeviceMultiPicker = false },
            title = { Text("Select PDFs (${checked.size} checked)", fontWeight = FontWeight.Bold) },
            text = {
                if (devicePdfFiles.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Text("Scanning storage for PDF files...")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pickerQuery,
                            onValueChange = { pickerQuery = it },
                            label = { Text("Search PDFs") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                filteredPdfs.forEach { if (!checked.contains(it)) checked.add(it) }
                            }) { Text("Select All") }
                            TextButton(onClick = { checked.clear() }) { Text("Clear") }
                        }
                        LazyColumn(modifier = Modifier.height(300.dp)) {
                            items(filteredPdfs, key = { it.absolutePath }) { f ->
                                val isChecked = checked.contains(f)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isChecked) checked.remove(f) else checked.add(f)
                                        }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = isChecked, onCheckedChange = {
                                        if (it) checked.add(f) else checked.remove(f)
                                    })
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                        Text(FormatUtils.formatBytes(f.length()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val picks = checked.toList()
                        showDeviceMultiPicker = false
                        scope.launch(Dispatchers.IO) {
                            val items = picks.mapNotNull { file ->
                                runCatching {
                                    val pfd = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                                    val count = pfd.use { fd -> PdfRenderer(fd).use { it.pageCount } }
                                    SelectedPdfItem(Uri.fromFile(file), file.name, count, file.length())
                                }.getOrNull()
                            }
                            withContext(Dispatchers.Main) { selectedPdfs.addAll(items) }
                        }
                    },
                    enabled = checked.isNotEmpty()
                ) {
                    Text("Add Selected (${checked.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeviceMultiPicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Merged PDF Location",
            initialPath = Environment.getExternalStorageDirectory().absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { picked ->
                destDir = picked
                showFolderPicker = false
            }
        )
    }
}

private suspend fun mergePdfUrisCancellable(
    context: android.content.Context,
    uris: List<Uri>,
    totalPages: Int,
    destDir: File,
    rawName: String,
    cancelFlag: AtomicBoolean,
    onProgress: (Int, Int) -> Unit
): Result<File> = withContext(Dispatchers.IO) {
    var outFile: File? = null
    val pdfDoc = PdfDocument()
    try {
        if (!destDir.exists()) destDir.mkdirs()
        val safeName = (rawName.ifBlank { "Merged_${System.currentTimeMillis()}" }).let {
            if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf"
        }
        val target = FileUtils.getNonConflictingFile(destDir, safeName)
        outFile = target

        var outPageNum = 1
        uris.forEach { uri ->
            if (cancelFlag.get() || !isActive) throw CancellationException("Cancelled")
            val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@forEach
            pfd.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        if (cancelFlag.get() || !isActive) throw CancellationException("Cancelled")
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            val info = PdfDocument.PageInfo.Builder(page.width, page.height, outPageNum).create()
                            val outPage = pdfDoc.startPage(info)
                            outPage.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, page.width, page.height), null)
                            pdfDoc.finishPage(outPage)
                            bmp.recycle()
                        }
                        val done = outPageNum
                        outPageNum++
                        withContext(Dispatchers.Main) { onProgress(done, totalPages) }
                    }
                }
            }
        }

        if (cancelFlag.get() || !isActive) throw CancellationException("Cancelled")
        FileOutputStream(target).use { fos ->
            if (cancelFlag.get() || !isActive) throw CancellationException("Cancelled")
            pdfDoc.writeTo(fos)
        }
        pdfDoc.close()
        MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf("application/pdf"), null)
        Result.success(target)
    } catch (c: CancellationException) {
        runCatching { pdfDoc.close() }
        outFile?.let { if (it.exists()) it.delete() }
        Result.failure(c)
    } catch (e: Exception) {
        runCatching { pdfDoc.close() }
        outFile?.let { if (it.exists()) it.delete() }
        Result.failure(e)
    }
}
