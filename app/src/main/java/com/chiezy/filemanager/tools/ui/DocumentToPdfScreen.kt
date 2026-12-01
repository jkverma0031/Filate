package com.chiezy.filemanager.tools.ui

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.chiezy.filemanager.util.DocFontFamily
import com.chiezy.filemanager.util.DocPageSize
import com.chiezy.filemanager.util.DocPdfOptions
import com.chiezy.filemanager.util.DocumentToPdfConverter
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

private data class PickedDocItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DocumentToPdfScreen(
    mode: String, // "word" or "docx"
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit
) {
    val isDocxMode = mode.equals("docx", ignoreCase = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val accentColor = if (isDocxMode) Color(0xFF00897B) else Color(0xFF2B579A)
    val screenTitle = if (isDocxMode) "DOCX to PDF Studio" else "Word (.doc / .rtf) to PDF"

    val selectedDocs = remember { mutableStateListOf<PickedDocItem>() }
    var singleCustomName by remember { mutableStateOf("") }
    var outputDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSeeAllSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    var pageSize by remember { mutableStateOf(DocPageSize.DEFAULT) }
    var fontFamily by remember { mutableStateOf(DocFontFamily.SANS) }

    fun resetToDefaults() {
        pageSize = DocPageSize.DEFAULT
        fontFamily = DocFontFamily.SANS
    }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }
    val currentTool = if (isDocxMode) AppTool.DOCX_TO_PDF else AppTool.WORD_TO_PDF

    var isConverting by remember { mutableStateOf(false) }
    var convertProgress by remember { mutableFloatStateOf(0f) }
    var convertJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    val convertedPdfs = remember { mutableStateListOf<File>() }

    fun performConversion() {
        isConverting = true
        convertProgress = 0f
        cancelFlag.set(false)
        convertedPdfs.clear()

        convertJob = scope.launch {
            val opts = DocPdfOptions(
                pageSize = pageSize,
                fontFamily = fontFamily
            )
            val total = selectedDocs.size

            for ((i, item) in selectedDocs.withIndex()) {
                if (cancelFlag.get()) break
                val baseName = if (total == 1 && singleCustomName.isNotBlank()) singleCustomName.trim() else item.name.substringBeforeLast(".")
                val outFile = File(outputDir, "${baseName}.pdf")
                val res = if (isDocxMode) {
                    DocumentToPdfConverter.convertDocxToPdf(context, item.uri, outFile, opts)
                } else {
                    DocumentToPdfConverter.convertWordDocToPdf(context, item.uri, outFile, opts)
                }
                res.onSuccess { pdf -> convertedPdfs.add(pdf) }
                convertProgress = (i + 1).toFloat() / total
            }

            isConverting = false
            if (!cancelFlag.get() && convertedPdfs.isNotEmpty()) {
                isTaskUnlockedByAd = false
                Toast.makeText(context, "Successfully converted ${convertedPdfs.size} PDF(s)", Toast.LENGTH_LONG).show()
                if (convertedPdfs.size == 1) {
                    onOpenPdf(convertedPdfs.first().absolutePath)
                }
            }
        }
    }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            convertedPdfs.clear()
            var invalidCount = 0
            uris.forEach { uri ->
                if (selectedDocs.none { it.uri == uri }) {
                    var name = if (isDocxMode) "document.docx" else "document.doc"
                    var size = 0L
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                            if (sizeIdx >= 0) size = c.getLong(sizeIdx)
                        }
                    }
                    val ext = name.substringAfterLast(".", "").lowercase()
                    val isValid = if (isDocxMode) {
                        ext == "docx"
                    } else {
                        ext == "doc" || ext == "rtf" || ext == "docx" || ext == "txt"
                    }
                    if (isValid) {
                        selectedDocs.add(PickedDocItem(uri, name, size))
                    } else {
                        invalidCount++
                    }
                }
            }
            if (invalidCount > 0) {
                val allowedMsg = if (isDocxMode) "Only .docx files can be selected" else "Only .doc, .rtf and Word files can be selected"
                Toast.makeText(context, allowedMsg, Toast.LENGTH_SHORT).show()
            }
            if (selectedDocs.size == 1) {
                singleCustomName = selectedDocs.first().name.substringBeforeLast(".")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = accentColor)
                        Text(screenTitle, fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = !showInfoDialog }) {
                        Icon(
                            imageVector = if (showInfoDialog) Icons.Rounded.Info else Icons.Outlined.Info,
                            contentDescription = "Tool Info",
                            tint = accentColor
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
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isDocxMode) "Convert modern .docx documents into clean A4 PDFs instantly." else "Convert Microsoft Word (.doc, .rtf) documents into clean PDF files offline.",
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
                    title = if (selectedDocs.isEmpty()) {
                        if (isDocxMode) "Select DOCX Files" else "Select Word (.doc / .rtf) Files"
                    } else {
                        "${selectedDocs.size} Document(s) Selected"
                    },
                    subtitle = if (selectedDocs.isEmpty()) {
                        "Tap to pick one or multiple files at once"
                    } else {
                        "Total ${FormatUtils.formatBytes(selectedDocs.sumOf { it.sizeBytes })} · Tap to add more"
                    },
                    icon = Icons.Rounded.Description,
                    accentColor = accentColor,
                    enabled = !isConverting,
                    onClick = {
                        val mimes = arrayOf(
                            "application/msword",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/rtf",
                            "text/rtf",
                            "text/plain"
                        )
                        multiPicker.launch(mimes)
                    }
                )
            }

            if (selectedDocs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${selectedDocs.size} Document(s) Selected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = { showSeeAllSheet = true }, enabled = !isConverting) {
                                Text("See All (${selectedDocs.size})", fontWeight = FontWeight.Bold)
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(selectedDocs, key = { idx, d -> "${idx}_${d.uri}" }) { idx, doc ->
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
                                                .background(accentColor.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Description, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                        }
                                        Column {
                                            Text(
                                                text = "${idx + 1}. ${doc.name}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.width(115.dp)
                                            )
                                            Text(
                                                text = FormatUtils.formatBytes(doc.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!isConverting) {
                                            IconButton(
                                                onClick = {
                                                    selectedDocs.removeAt(idx)
                                                    if (selectedDocs.size == 1) {
                                                        singleCustomName = selectedDocs.first().name.substringBeforeLast(".")
                                                    }
                                                },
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

            // ALWAYS VISIBLE: Clean Options Card (Page Size & Font Style) + Default Button
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (isDocxMode) "DOCX to PDF Settings" else "Word to PDF Settings",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { resetToDefaults() }, enabled = !isConverting) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Default (Original)", color = accentColor, fontWeight = FontWeight.Bold)
                            }
                        }

                        Text("Page Size", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DocPageSize.entries.size) { i ->
                                val ps = DocPageSize.entries[i]
                                FilterChip(selected = pageSize == ps, onClick = { pageSize = ps }, enabled = !isConverting, label = { Text(ps.label) })
                            }
                        }

                        Text("Font Style", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DocFontFamily.entries.forEach { ff ->
                                FilterChip(selected = fontFamily == ff, onClick = { fontFamily = ff }, enabled = !isConverting, label = { Text(ff.label) })
                            }
                        }
                    }
                }
            }

            // ALWAYS VISIBLE: Output Custom Name (Pre-configurable)
            item {
                OutlinedTextField(
                    value = singleCustomName,
                    onValueChange = { singleCustomName = it },
                    label = { Text("Output Custom PDF Name (Optional)") },
                    placeholder = { Text("Enter custom PDF name...") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    enabled = !isConverting,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ALWAYS VISIBLE: Save Location Card
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Save Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(outputDir.absolutePath, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                        }
                        TextButton(onClick = { showFolderPicker = true }, enabled = !isConverting) { Text("Change") }
                    }
                }
            }

            if (isConverting) {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Converting documents...", fontWeight = FontWeight.SemiBold)
                                Text("${(convertProgress * 100).toInt()}%", fontWeight = FontWeight.Bold, color = accentColor)
                            }
                            LinearProgressIndicator(progress = { convertProgress }, modifier = Modifier.fillMaxWidth())
                            TextButton(
                                onClick = {
                                    cancelFlag.set(true)
                                    convertJob?.cancel()
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }

            // ALWAYS VISIBLE: Action Button
            item {
                Button(
                    onClick = {
                        if (selectedDocs.isEmpty()) {
                            Toast.makeText(context, "Please select document file(s) first", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val isUnlocked = subscriptionState.isToolUnlocked(currentTool) || isTaskUnlockedByAd
                        if (!isUnlocked) {
                            showExecutionOptionsSheet = true
                            return@Button
                        }
                        performConversion()
                    },
                    enabled = !isConverting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isConverting) "Converting..." else "Convert to PDF", fontWeight = FontWeight.Bold)
                }
            }

            if (convertedPdfs.isNotEmpty()) {
                item {
                    Text("Converted PDF Files", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                itemsIndexed(convertedPdfs, key = { idx, f -> "${idx}_${f.absolutePath}" }) { _, pdf ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Saved ${pdf.name}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(pdf.absolutePath, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onOpenPdf(pdf.absolutePath) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        if (showSeeAllSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val listState = rememberLazyListState()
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
                            Text("Selected Documents (${selectedDocs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Drag handles to reorder sequence", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { selectedDocs.clear(); showSeeAllSheet = false }) {
                            Text("Clear All", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(selectedDocs, key = { idx, d -> "${idx}_${d.uri}" }) { idx, doc ->
                            val isDragging = idx == draggedIndex
                            val rowHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) { 58.dp.toPx() }
                            val hoverTargetIndex = if (draggedIndex != -1) {
                                (draggedIndex + (dragOffsetY / rowHeightPx).roundToInt()).coerceIn(0, selectedDocs.lastIndex)
                            } else -1
                            val isHoverTarget = draggedIndex != -1 && idx == hoverTargetIndex && !isDragging

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isDragging -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                    isHoverTarget -> accentColor.copy(alpha = 0.22f)
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = BorderStroke(
                                    width = if (isDragging || isHoverTarget) 1.5.dp else 1.dp,
                                    color = if (isDragging || isHoverTarget) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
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
                                        tint = accentColor,
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .size(24.dp)
                                            .pointerInput(idx, selectedDocs.size) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggedIndex = idx
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragEnd = {
                                                        if (draggedIndex != -1) {
                                                            val target = (draggedIndex + (dragOffsetY / rowHeightPx).roundToInt()).coerceIn(0, selectedDocs.lastIndex)
                                                            if (target != draggedIndex) {
                                                                val moved = selectedDocs.removeAt(draggedIndex)
                                                                selectedDocs.add(target, moved)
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

                                    Icon(Icons.Rounded.Description, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${idx + 1}. ${doc.name}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(FormatUtils.formatBytes(doc.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { selectedDocs.removeAt(idx) }) {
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
                tool = currentTool,
                onWatchAdToExecute = {
                    isTaskUnlockedByAd = true
                    performConversion()
                },
                onGoPro = {},
                onDismiss = { showExecutionOptionsSheet = false }
            )
        }

        if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Output PDF Directory",
            initialPath = outputDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { dir ->
                outputDir = dir
                showFolderPicker = false
            }
        )
    }
}
