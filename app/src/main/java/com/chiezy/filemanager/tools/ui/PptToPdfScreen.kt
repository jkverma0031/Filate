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
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.chiezy.filemanager.util.DocumentToPdfConverter
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private data class PickedPptItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PptToPdfScreen(
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = Color(0xFFD97706)

    val selectedPpts = remember { mutableStateListOf<PickedPptItem>() }
    var singleCustomName by remember { mutableStateOf("") }
    var outputDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSeeAllSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    var isConverting by remember { mutableStateOf(false) }
    var convertProgress by remember { mutableFloatStateOf(0f) }
    var lastCreatedPdfFile by remember { mutableStateOf<File?>(null) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            lastCreatedPdfFile = null
            var invalidCount = 0
            uris.forEach { uri ->
                if (selectedPpts.none { it.uri == uri }) {
                    var name = "presentation.pptx"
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
                    if (ext == "ppt" || ext == "pptx") {
                        selectedPpts.add(PickedPptItem(uri, name, size))
                    } else {
                        invalidCount++
                    }
                }
            }
            if (invalidCount > 0) {
                Toast.makeText(context, "Only .ppt and .pptx files can be selected", Toast.LENGTH_SHORT).show()
            }
            if (selectedPpts.size == 1) {
                singleCustomName = selectedPpts.first().name.substringBeforeLast(".")
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select PDF Save Directory",
            initialPath = outputDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { picked -> outputDir = picked; showFolderPicker = false }
        )
    }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    fun performConversion() {
        isConverting = true
        convertProgress = 0f
        lastCreatedPdfFile = null

        scope.launch {
            val cleanDir = outputDir.apply { if (!exists()) mkdirs() }
            val count = selectedPpts.size
            var lastPdf: File? = null

            for ((idx, ppt) in selectedPpts.withIndex()) {
                convertProgress = ((idx + 0.3f) / count.toFloat()).coerceIn(0f, 1f)
                val rawName = if (count == 1 && singleCustomName.isNotBlank()) {
                    singleCustomName.trim()
                } else {
                    ppt.name.substringBeforeLast(".")
                }
                val cleanName = "${rawName.removeSuffix(".pdf")}.pdf"
                val outFile = File(cleanDir, cleanName)

                val res = DocumentToPdfConverter.convertPptToPdf(context, ppt.uri, outFile)
                res.onSuccess { lastPdf = it }
            }

            isConverting = false
            convertProgress = 1f
            lastCreatedPdfFile = lastPdf

            if (lastPdf != null) {
                isTaskUnlockedByAd = false
                Toast.makeText(context, "PPT to PDF Conversion Complete!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Conversion failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun startConversion() {
        if (selectedPpts.isEmpty()) {
            Toast.makeText(context, "Please select presentation file(s) first", Toast.LENGTH_SHORT).show()
            return
        }
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.PPT_TO_PDF) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performConversion()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Slideshow, contentDescription = null, tint = accentColor)
                        Text("PPT / PPTX to PDF", fontWeight = FontWeight.Bold)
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
                                text = "Convert PowerPoint presentations (.ppt, .pptx) into multi-page PDF documents.",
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
                    title = if (selectedPpts.isEmpty()) "Select PPT / PPTX Presentations" else "${selectedPpts.size} Presentation(s) Selected",
                    subtitle = if (selectedPpts.isEmpty()) "Tap to pick PowerPoint files (.ppt, .pptx)" else "Total ${FormatUtils.formatBytes(selectedPpts.sumOf { it.sizeBytes })} · Tap to add more",
                    icon = Icons.Rounded.Slideshow,
                    accentColor = accentColor,
                    enabled = !isConverting,
                    onClick = {
                        val mimes = arrayOf(
                            "application/vnd.ms-powerpoint",
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                        )
                        multiPicker.launch(mimes)
                    }
                )
            }

            if (selectedPpts.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${selectedPpts.size} Presentation(s) Selected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = { showSeeAllSheet = true }, enabled = !isConverting) {
                                Text("See All (${selectedPpts.size})", fontWeight = FontWeight.Bold)
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(selectedPpts, key = { idx, d -> "${idx}_${d.uri}" }) { idx, ppt ->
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
                                            Icon(Icons.Rounded.Slideshow, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                        }
                                        Column {
                                            Text(
                                                text = "${idx + 1}. ${ppt.name}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.width(115.dp)
                                            )
                                            Text(
                                                text = FormatUtils.formatBytes(ppt.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!isConverting) {
                                            IconButton(
                                                onClick = {
                                                    selectedPpts.removeAt(idx)
                                                    if (selectedPpts.size == 1) {
                                                        singleCustomName = selectedPpts.first().name.substringBeforeLast(".")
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

            // ALWAYS VISIBLE: Output Settings & Save Location Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = singleCustomName,
                            onValueChange = { singleCustomName = it },
                            label = { Text("Output Custom PDF Name (Optional)") },
                            placeholder = { Text("Enter custom PDF name...") },
                            singleLine = true,
                            enabled = !isConverting,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Save Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        outputDir.absolutePath.replace(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = { showFolderPicker = true }, enabled = !isConverting) {
                                    Text("Change")
                                }
                            }
                        }

                        if (isConverting) {
                            LinearProgressIndicator(
                                progress = { convertProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = { startConversion() },
                            enabled = !isConverting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isConverting) "Converting to PDF..." else "Convert Presentation(s) to PDF",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        lastCreatedPdfFile?.let { pdfFile ->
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
                                        Text("Saved ${pdfFile.name}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(pdfFile.absolutePath, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { onOpenPdf(pdfFile.absolutePath) },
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
                            Text("Selected Presentations (${selectedPpts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Drag handles to reorder sequence", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { selectedPpts.clear(); showSeeAllSheet = false }) {
                            Text("Clear All", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(selectedPpts, key = { idx, d -> "${idx}_${d.uri}" }) { idx, ppt ->
                            val isDragging = idx == draggedIndex
                            val rowHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) { 58.dp.toPx() }
                            val hoverTargetIndex = if (draggedIndex != -1) {
                                (draggedIndex + (dragOffsetY / rowHeightPx).roundToInt()).coerceIn(0, selectedPpts.lastIndex)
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
                                            .pointerInput(idx, selectedPpts.size) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggedIndex = idx
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragEnd = {
                                                        if (draggedIndex != -1) {
                                                            val target = (draggedIndex + (dragOffsetY / rowHeightPx).roundToInt()).coerceIn(0, selectedPpts.lastIndex)
                                                            if (target != draggedIndex) {
                                                                val moved = selectedPpts.removeAt(draggedIndex)
                                                                selectedPpts.add(target, moved)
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

                                    Icon(Icons.Rounded.Slideshow, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${idx + 1}. ${ppt.name}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(FormatUtils.formatBytes(ppt.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { selectedPpts.removeAt(idx) }) {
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
            tool = AppTool.PPT_TO_PDF,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performConversion()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}
