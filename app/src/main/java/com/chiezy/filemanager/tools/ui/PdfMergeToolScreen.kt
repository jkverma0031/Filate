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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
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
import kotlin.math.roundToInt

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
    val selectedPdfs = remember { mutableStateListOf<SelectedPdfItem>() }
    var outputName by remember { mutableStateOf("Merged_${System.currentTimeMillis() % 100000}") }
    var destDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSeeAllSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())

    var isMerging by remember { mutableStateOf(false) }
    var mergeProgress by remember { mutableFloatStateOf(0f) }
    var mergeStatus by remember { mutableStateOf("") }
    var mergeJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    var lastMergedFile by remember { mutableStateOf<File?>(null) }

    val totalPages = remember(selectedPdfs.size) { selectedPdfs.sumOf { it.pageCount } }

    fun performMerge() {
        cancelFlag.set(false)
        isMerging = true
        mergeProgress = 0f
        mergeStatus = "Starting merge..."
        lastMergedFile = null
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
                isTaskUnlockedByAd = false
                lastMergedFile = out
                Toast.makeText(context, "Merged PDF saved: ${out.name}", Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                if (err is CancellationException) {
                    Toast.makeText(context, "Merge cancelled", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Merge failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val systemPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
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


    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Save Location",
            initialPath = destDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { picked -> destDir = picked; showFolderPicker = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Merge PDFs", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (!isMerging) onNavigateBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = !showInfoDialog }) {
                        Icon(
                            imageVector = if (showInfoDialog) Icons.Rounded.Info else Icons.Outlined.Info,
                            contentDescription = "Tool Info",
                            tint = Color(0xFFEF4444)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (showInfoDialog) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFEF4444).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Combine multiple PDF files into one ordered document with custom page sequence.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item {
                TallFilePickerCard(
                    title = if (selectedPdfs.isEmpty()) "Select PDFs to Merge" else "${selectedPdfs.size} PDF(s) Selected",
                    subtitle = if (selectedPdfs.isEmpty()) "Tap to pick PDF files (2 or more)" else "$totalPages total pages · Tap to add more",
                    icon = Icons.Rounded.PictureAsPdf,
                    accentColor = Color(0xFFEF4444),
                    enabled = !isMerging,
                    onClick = { systemPickerLauncher.launch(arrayOf("application/pdf")) }
                )
            }

            if (selectedPdfs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${selectedPdfs.size} PDF(s) Selected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = { showSeeAllSheet = true }, enabled = !isMerging) {
                                Text("See All / Reorder (${selectedPdfs.size})", fontWeight = FontWeight.Bold)
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(selectedPdfs, key = { idx, item -> "${idx}_${item.uri}" }) { idx, item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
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
                                                .background(Color(0xFFEF4444).copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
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
                                                text = "${item.pageCount} pg · ${FormatUtils.formatBytes(item.sizeBytes)}",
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
            }

            // ALWAYS VISIBLE: Output Settings & Save Location Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Output Settings", fontWeight = FontWeight.Bold)

                        OutlinedTextField(
                            value = outputName,
                            onValueChange = { outputName = it },
                            label = { Text("Merged File Name") },
                            singleLine = true,
                            enabled = !isMerging,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Save Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        destDir.absolutePath.replace(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage"),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = { showFolderPicker = true }, enabled = !isMerging) { Text("Change") }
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
                                    Text(mergeStatus, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    OutlinedButton(onClick = { cancelFlag.set(true); mergeJob?.cancel() }) {
                                        Icon(Icons.Rounded.Cancel, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cancel")
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (selectedPdfs.size < 2) {
                                    Toast.makeText(context, "Please select 2 or more PDFs to merge", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val isUnlocked = subscriptionState.isToolUnlocked(AppTool.PDF_MERGE) || isTaskUnlockedByAd
                                if (!isUnlocked) {
                                    showExecutionOptionsSheet = true
                                    return@Button
                                }
                                performMerge()
                            },
                            enabled = !isMerging,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Merge PDFs", fontWeight = FontWeight.Bold)
                        }

                        lastMergedFile?.let { outFile ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Merged successfully: ${outFile.name}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Button(
                                        onClick = { onPdfMerged(outFile.absolutePath) },
                                        modifier = Modifier.fillMaxWidth().height(40.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Merged PDF", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showSeeAllSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val listState = rememberLazyListState()
            val density = LocalDensity.current
            var draggedIndex by remember { mutableIntStateOf(-1) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }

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
                        Column {
                            Text("Selected PDFs (${selectedPdfs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Drag handles to reorder merge sequence", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { selectedPdfs.clear(); showSeeAllSheet = false }) {
                            Text("Clear All", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(selectedPdfs, key = { idx, item -> "${idx}_${item.uri}" }) { idx, item ->
                            val isDragging = idx == draggedIndex
                            val rowHeightPx = with(density) { 58.dp.toPx() }
                            val hoverTargetIndex = if (draggedIndex != -1) {
                                (draggedIndex + (dragOffsetY / rowHeightPx).roundToInt()).coerceIn(0, selectedPdfs.lastIndex)
                            } else -1
                            val isHoverTarget = draggedIndex != -1 && idx == hoverTargetIndex && !isDragging

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isDragging -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                    isHoverTarget -> Color(0xFFEF4444).copy(alpha = 0.22f)
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = BorderStroke(
                                    width = if (isDragging || isHoverTarget) 1.5.dp else 1.dp,
                                    color = if (isDragging || isHoverTarget) Color(0xFFEF4444) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragging) 10f else 1f)
                                    .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = "Drag handle",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .size(24.dp)
                                            .pointerInput(idx, selectedPdfs.size) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggedIndex = idx
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragEnd = {
                                                        if (draggedIndex != -1) {
                                                            val target = (draggedIndex + (dragOffsetY / rowHeightPx).roundToInt()).coerceIn(0, selectedPdfs.lastIndex)
                                                            if (target != draggedIndex) {
                                                                val moved = selectedPdfs.removeAt(draggedIndex)
                                                                selectedPdfs.add(target, moved)
                                                            }
                                                        }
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
                                                        if (dragOffsetY > 110f) {
                                                            scope.launch { listState.animateScrollBy(40f) }
                                                        } else if (dragOffsetY < -110f) {
                                                            scope.launch { listState.animateScrollBy(-40f) }
                                                        }
                                                    }
                                                )
                                            }
                                    )

                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${idx + 1}. ${item.name}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.pageCount} page(s) · ${FormatUtils.formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
