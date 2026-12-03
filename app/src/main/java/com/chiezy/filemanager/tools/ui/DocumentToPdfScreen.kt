package com.chiezy.filemanager.tools.ui

import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.chiezy.filemanager.util.DocFontFamily
import com.chiezy.filemanager.util.DocPageSize
import com.chiezy.filemanager.util.DocPdfOptions
import com.chiezy.filemanager.util.DocumentToPdfConverter
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

private data class PickedDocItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentToPdfScreen(
    mode: String, // "word" or "docx"
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val isDocxMode = mode.equals("docx", ignoreCase = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val accentColor = if (isDocxMode) Color(0xFF00897B) else Color(0xFF2B579A)
    val currentTool = if (isDocxMode) AppTool.DOCX_TO_PDF else AppTool.WORD_TO_PDF

    val selectedDocs = remember { mutableStateListOf<PickedDocItem>() }
    var singleCustomName by remember { mutableStateOf("") }
    var outputDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSeeAllSheet by remember { mutableStateOf(false) }

    var isConverting by remember { mutableStateOf(false) }
    var convertProgress by remember { mutableFloatStateOf(0f) }
    var convertJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    val convertedPdfs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            convertedPdfs.clear()
            var invalidCount = 0
            uris.forEach { uri ->
                if (selectedDocs.none { it.uri == uri }) {
                    var name = "document.docx"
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

    fun performConversion() {
        isConverting = true
        convertProgress = 0f
        cancelFlag.set(false)
        convertedPdfs.clear()

        convertJob = scope.launch {
            val opts = DocPdfOptions(
                pageSize = DocPageSize.A4,
                fontFamily = DocFontFamily.SANS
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
                selectedDocs.clear()
                Toast.makeText(context, "Successfully converted ${convertedPdfs.size} PDF(s)", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startConversion() {
        if (selectedDocs.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(currentTool) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performConversion()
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

    ToolWorkspaceShell(
        title = if (isDocxMode) "DOCX to PDF" else "Word to PDF",
        icon = Icons.Rounded.Description,
        accentColor = accentColor,
        shortDescription = if (isDocxMode) "Convert modern .docx documents into clean, beautifully formatted A4 PDF files offline." else "Convert Word (.doc, .rtf) documents into clean PDF files offline.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = currentTool,
        dockedActionContent = {
            Button(
                onClick = { startConversion() },
                enabled = selectedDocs.isNotEmpty() && !isConverting,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isConverting) "Converting to PDF..." else if (selectedDocs.isEmpty()) "Select Files First" else "Convert ${selectedDocs.size} Document(s) to PDF",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Section 1: File Picker Card
        TallFilePickerCard(
            title = if (selectedDocs.isEmpty()) {
                if (isDocxMode) "Select DOCX Files" else "Select Word (.doc / .rtf) Files"
            } else {
                "${selectedDocs.size} Document(s) Selected"
            },
            subtitle = if (selectedDocs.isEmpty()) {
                "Tap to pick one or multiple files at once"
            } else {
                "Total ${FormatUtils.formatBytes(selectedDocs.sumOf { it.sizeBytes })}"
            },
            icon = Icons.Rounded.Description,
            accentColor = accentColor,
            enabled = !isConverting,
            onClick = {
                val mimes = if (isDocxMode) {
                    arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                } else {
                    arrayOf(
                        "application/msword",
                        "application/rtf",
                        "text/rtf",
                        "text/plain",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    )
                }
                multiPicker.launch(mimes)
            }
        )

        // Staged Files Strip
        if (selectedDocs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedDocs.size} Document(s) Selected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { showSeeAllSheet = true }, enabled = !isConverting) {
                        Text("Manage (${selectedDocs.size})", fontWeight = FontWeight.Bold)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(selectedDocs, key = { idx, item -> "${idx}_${item.uri}" }) { idx, doc ->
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

        // Section 2: Output Settings Card (Filename + Save Location)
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
                    value = singleCustomName,
                    onValueChange = { singleCustomName = it },
                    label = { Text("Custom Output PDF Name (Optional)") },
                    placeholder = { Text("Enter custom PDF name...") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    enabled = !isConverting,
                    modifier = Modifier.fillMaxWidth()
                )

                ToolSaveLocationRow(
                    dir = outputDir,
                    accentColor = accentColor,
                    enabled = !isConverting,
                    onChangeClick = { showFolderPicker = true }
                )
            }
        }

        if (isConverting) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

        // Section 3: Completed Outputs List
        CompletedOutputsSection(outputs = convertedPdfs, accentColor = accentColor, onOpenPdf = onOpenPdf)
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = currentTool,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performConversion()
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
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Selected Documents (${selectedDocs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { selectedDocs.clear(); showSeeAllSheet = false }) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(selectedDocs, key = { idx, d -> "${idx}_${d.uri}" }) { idx, doc ->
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
                                    Icon(Icons.Rounded.Description, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(FormatUtils.formatBytes(doc.sizeBytes), style = MaterialTheme.typography.labelSmall)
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
