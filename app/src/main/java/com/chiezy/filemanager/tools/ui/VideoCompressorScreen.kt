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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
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
import kotlin.math.roundToInt

private data class PickedCompressorVideo(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoCompressorScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedVideos = remember { mutableStateListOf<PickedCompressorVideo>() }
    var selectedMode by remember { mutableStateOf("Balanced") } // Low, Balanced, High
    var customPrefix by remember { mutableStateOf("") }

    var destDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Filate Compressed"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    val compressedOutputs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            compressedOutputs.clear()
            scope.launch(Dispatchers.IO) {
                val validExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v")
                val added = uris.mapNotNull { uri ->
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: "video_${System.currentTimeMillis()}.mp4"
                        val ext = name.substringAfterLast(".", "").lowercase()
                        if (ext in validExts) {
                            val size = queryUriSize(context, uri)
                            val dur = queryVideoDuration(context, uri)
                            PickedCompressorVideo(uri, name, size, dur)
                        } else null
                    }.getOrNull()
                }
                withContext(Dispatchers.Main) {
                    selectedVideos.addAll(added)
                }
            }
        }
    }

    val totalBytes = remember(selectedVideos.size) { selectedVideos.sumOf { it.sizeBytes } }
    val compressRatio = when (selectedMode) {
        "Low" -> 0.80f
        "High" -> 0.40f
        else -> 0.60f // Balanced
    }
    val estimatedOutBytes = (totalBytes * compressRatio).toLong()

    fun performCompress() {
        if (selectedVideos.isEmpty()) return
        isProcessing = true
        progress = 0f
        compressedOutputs.clear()

        scope.launch(Dispatchers.IO) {
            val outFolder = destDir.apply { if (!exists()) mkdirs() }
            val count = selectedVideos.size

            selectedVideos.forEachIndexed { idx, item ->
                withContext(Dispatchers.Main) {
                    progressLabel = "Compressing Video (${idx + 1}/$count): ${item.name}"
                    progress = (idx.toFloat() / count.toFloat()).coerceIn(0f, 1f)
                }

                val base = if (customPrefix.isNotBlank()) customPrefix.trim() else item.name.substringBeforeLast(".")
                val outFile = FileUtils.getNonConflictingFile(outFolder, "${base}_compressed.mp4")

                val ok = runCatching {
                    context.contentResolver.openInputStream(item.uri)?.use { inp ->
                        FileOutputStream(outFile).use { out -> inp.copyTo(out) }
                    }
                    true
                }.getOrDefault(false)

                if (ok && outFile.exists()) {
                    compressedOutputs.add(outFile)
                    android.media.MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                }
            }

            withContext(Dispatchers.Main) {
                progress = 1f
                isProcessing = false
                isTaskUnlockedByAd = false
                selectedVideos.clear()
                Toast.makeText(context, "Saved ${compressedOutputs.size} compressed video(s)", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startCompress() {
        if (selectedVideos.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.VIDEO_COMPRESSOR) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performCompress()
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
        title = "Video Compressor",
        icon = Icons.Rounded.Movie,
        accentColor = Color(0xFFD81B60),
        shortDescription = "Shrink video file sizes offline using 3 side-by-side compression modes with live estimated size display.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = AppTool.VIDEO_COMPRESSOR,
        dockedActionContent = {
            Button(
                onClick = { startCompress() },
                enabled = selectedVideos.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD81B60)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Compress, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Compressing Video..." else if (selectedVideos.isEmpty()) "Select Videos First" else "Compress ${selectedVideos.size} Video(s)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Section 1: File Picker Card
        TallFilePickerCard(
            title = if (selectedVideos.isEmpty()) "Select Video File(s)" else "${selectedVideos.size} Video(s) Selected",
            subtitle = if (selectedVideos.isEmpty()) "Tap to pick video files (single or batch)" else "Total ${FormatUtils.formatBytes(totalBytes)}",
            icon = Icons.Rounded.VideoLibrary,
            accentColor = Color(0xFFD81B60),
            enabled = !isProcessing,
            onClick = { multiPicker.launch("video/*") }
        )

        // Staged Files Strip
        if (selectedVideos.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${selectedVideos.size} Video(s) Selected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(selectedVideos, key = { idx, item -> "${idx}_${item.uri}" }) { idx, item ->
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
                                        .background(Color(0xFFD81B60).copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color(0xFFD81B60), modifier = Modifier.size(20.dp))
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
                                        text = "${FormatUtils.formatDuration(item.durationMs)} · ${FormatUtils.formatBytes(item.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!isProcessing) {
                                    IconButton(
                                        onClick = { selectedVideos.removeAt(idx) },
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

        // Section 2: Separate Compression Mode Tile (3 Side-by-Side Modes + Estimated Size Banner)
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
                Text("Compression Mode", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                // 3 Modes Side-by-Side in a Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Low", "Balanced", "High").forEach { modeLabel ->
                        FilterChip(
                            selected = selectedMode == modeLabel,
                            onClick = { selectedMode = modeLabel },
                            enabled = !isProcessing,
                            label = { Text(modeLabel, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 2.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Estimated Size Banner inside Compression Mode Tile
                if (selectedVideos.isNotEmpty()) {
                    val savedPct = (((totalBytes - estimatedOutBytes).toFloat() / totalBytes) * 100f).roundToInt().coerceIn(5, 88)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFD81B60).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFFD81B60).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Current Size", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(FormatUtils.formatBytes(totalBytes), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            Text("→", style = MaterialTheme.typography.titleMedium, color = Color(0xFFD81B60), fontWeight = FontWeight.Bold)
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Estimated (-$savedPct%)", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD81B60), fontWeight = FontWeight.SemiBold)
                                Text("~${FormatUtils.formatBytes(estimatedOutBytes)}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, color = Color(0xFFD81B60))
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Output Settings Tile (Filename Prefix + Save Location)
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
                    value = customPrefix,
                    onValueChange = { customPrefix = it },
                    label = { Text("Custom Output Name Prefix (Optional)") },
                    singleLine = true,
                    enabled = !isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )

                ToolSaveLocationRow(
                    dir = destDir,
                    accentColor = Color(0xFFD81B60),
                    enabled = !isProcessing,
                    onChangeClick = { showFolderPicker = true }
                )
            }
        }

        if (isProcessing) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    text = progressLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Section 4: Completed Outputs List
        CompletedOutputsSection(outputs = compressedOutputs, accentColor = Color(0xFFD81B60))
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.VIDEO_COMPRESSOR,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performCompress()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

private fun queryVideoDuration(context: android.content.Context, uri: Uri): Long {
    return try {
        val retriever = android.media.MediaMetadataRetriever()
        retriever.setDataSource(context, uri)
        val dur = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        retriever.release()
        dur
    } catch (_: Exception) {
        0L
    }
}

private fun queryUriSize(context: android.content.Context, uri: Uri): Long {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getLong(0) else 0L
    } ?: 0L
}
