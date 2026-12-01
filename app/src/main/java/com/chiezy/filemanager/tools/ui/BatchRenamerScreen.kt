package com.chiezy.filemanager.tools.ui

import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.sp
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PickedRenamerItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchRenamerScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pickedFiles = remember { mutableStateListOf<PickedRenamerItem>() }
    var prefixText by remember { mutableStateOf("") }
    var suffixText by remember { mutableStateOf("") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }

    var addNumbering by remember { mutableStateOf(false) }
    var zeroPadding by remember { mutableStateOf("001") } // "1", "01", "001"
    var textCaseMode by remember { mutableStateOf("Original") } // Original, lowercase, UPPERCASE, Title Case, snake_case
    var appendDate by remember { mutableStateOf(false) }

    var destDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Filate Renamed"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    val renamedOutputs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            renamedOutputs.clear()
            uris.forEach { uri ->
                val name = queryUriName(context, uri)
                if (pickedFiles.none { it.uri == uri }) {
                    pickedFiles.add(PickedRenamerItem(uri, name, queryUriSize(context, uri)))
                }
            }
        }
    }

    val dateStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }

    fun computeNewName(originalName: String, index: Int): String {
        val base = originalName.substringBeforeLast(".")
        val ext = if (originalName.contains(".")) ".${originalName.substringAfterLast(".")}" else ""
        var newBase = base

        if (findText.isNotEmpty()) {
            newBase = newBase.replace(findText, replaceText, ignoreCase = false)
        }

        newBase = when (textCaseMode) {
            "lowercase" -> newBase.lowercase(Locale.ROOT)
            "UPPERCASE" -> newBase.uppercase(Locale.ROOT)
            "Title Case" -> newBase.split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.titlecase(Locale.ROOT) } }
            "snake_case" -> newBase.lowercase(Locale.ROOT).replace(Regex("[\\s-]+"), "_")
            else -> newBase
        }

        if (prefixText.isNotEmpty()) {
            newBase = "$prefixText$newBase"
        }

        if (suffixText.isNotEmpty()) {
            newBase = "$newBase$suffixText"
        }

        if (addNumbering) {
            val numStr = when (zeroPadding) {
                "01" -> String.format(Locale.ROOT, "%02d", index + 1)
                "001" -> String.format(Locale.ROOT, "%03d", index + 1)
                else -> "${index + 1}"
            }
            newBase = "${newBase}_$numStr"
        }

        if (appendDate) {
            newBase = "${newBase}_$dateStr"
        }

        return if (newBase.isBlank()) originalName else "$newBase$ext"
    }

    fun performRename() {
        if (pickedFiles.isEmpty() || isProcessing) return
        isProcessing = true
        renamedOutputs.clear()

        scope.launch(Dispatchers.IO) {
            val outFolder = destDir.apply { if (!exists()) mkdirs() }
            val created = mutableListOf<File>()

            pickedFiles.forEachIndexed { idx, item ->
                val finalName = computeNewName(item.name, idx)
                val outFile = FileUtils.getNonConflictingFile(outFolder, finalName)

                val ok = runCatching {
                    context.contentResolver.openInputStream(item.uri)?.use { inp ->
                        FileOutputStream(outFile).use { out -> inp.copyTo(out) }
                    }
                    true
                }.getOrDefault(false)

                if (ok && outFile.exists()) {
                    created.add(outFile)
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                }
            }

            withContext(Dispatchers.Main) {
                isProcessing = false
                isTaskUnlockedByAd = false
                renamedOutputs.addAll(created)
                Toast.makeText(context, "Saved ${created.size} renamed file(s) to ${outFolder.name}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startRename() {
        if (pickedFiles.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.BATCH_RENAMER) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performRename()
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog("Save Renamed Files To", destDir.absolutePath, { showFolderPicker = false }) {
            destDir = it; showFolderPicker = false
        }
    }

    ToolWorkspaceShell(
        title = "Batch File Renamer",
        icon = Icons.Rounded.DriveFileRenameOutline,
        accentColor = Color(0xFF00897B),
        shortDescription = "Rename multiple files at once using prefix, suffix, sequential numbering, text case rules, or find & replace.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        dockedActionContent = {
            Button(
                onClick = { startRename() },
                enabled = pickedFiles.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Renaming Files..." else if (pickedFiles.isEmpty()) "Select Files to Rename" else "Rename ${pickedFiles.size} File(s)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // File Picker Card
        TallFilePickerCard(
            title = if (pickedFiles.isEmpty()) "Select Files to Rename" else "${pickedFiles.size} File(s) Selected",
            subtitle = if (pickedFiles.isEmpty()) "Prefix, suffix, numbering, or find & replace rules" else "Total ${FormatUtils.formatBytes(pickedFiles.sumOf { it.sizeBytes })}",
            icon = Icons.Rounded.Edit,
            accentColor = Color(0xFF00897B),
            enabled = !isProcessing,
            onClick = { multiPicker.launch(arrayOf("*/*")) }
        )

        if (pickedFiles.isNotEmpty()) {
            // Live Before -> After Preview Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF00897B).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Color(0xFF00897B).copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Live Name Preview (First ${minOf(5, pickedFiles.size)} Files)", fontWeight = FontWeight.Bold, color = Color(0xFF00897B), style = MaterialTheme.typography.labelMedium)

                    pickedFiles.take(5).forEachIndexed { idx, item ->
                        val newName = computeNewName(item.name, idx)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(" → ", fontWeight = FontWeight.Bold, color = Color(0xFF00897B))
                            Text(newName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFF00897B), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Settings Card: Rules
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
                    Text("Renaming Rules", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = prefixText,
                        onValueChange = { prefixText = it },
                        label = { Text("Add Prefix") },
                        singleLine = true,
                        enabled = !isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = suffixText,
                        onValueChange = { suffixText = it },
                        label = { Text("Add Suffix") },
                        singleLine = true,
                        enabled = !isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = findText,
                            onValueChange = { findText = it },
                            label = { Text("Find Text") },
                            singleLine = true,
                            enabled = !isProcessing,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = replaceText,
                            onValueChange = { replaceText = it },
                            label = { Text("Replace With") },
                            singleLine = true,
                            enabled = !isProcessing,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Text Case", style = MaterialTheme.typography.labelLarge)
                        LazyColumn(modifier = Modifier.height(110.dp)) {
                            itemsIndexed(listOf("Original", "lowercase", "UPPERCASE", "Title Case", "snake_case")) { _, cCase ->
                                FilterChip(
                                    selected = textCaseMode == cCase,
                                    onClick = { textCaseMode = cCase },
                                    enabled = !isProcessing,
                                    label = { Text(cCase) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sequential Numbering (_001)", fontWeight = FontWeight.SemiBold)
                            Text("Appends index suffix to avoid duplicate filename collisions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = addNumbering, onCheckedChange = { addNumbering = it }, enabled = !isProcessing)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Append Current Date", fontWeight = FontWeight.SemiBold)
                            Text("Appends _$dateStr to filenames", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = appendDate, onCheckedChange = { appendDate = it }, enabled = !isProcessing)
                    }
                }
            }

            // Save Location Card
            ToolSaveLocationRow(
                dir = destDir,
                accentColor = Color(0xFF00897B),
                enabled = !isProcessing,
                onChangeClick = { showFolderPicker = true }
            )
        }

        // Completed Outputs List
        CompletedOutputsSection(outputs = renamedOutputs, accentColor = Color(0xFF00897B))
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.BATCH_RENAMER,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performRename()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

private fun queryUriName(context: android.content.Context, uri: Uri): String {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    } ?: uri.lastPathSegment ?: "file"
}

private fun queryUriSize(context: android.content.Context, uri: Uri): Long {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getLong(0) else 0L
    } ?: 0L
}
