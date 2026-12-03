package com.chiezy.filemanager.tools.ui

import android.media.MediaPlayer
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.chiezy.filemanager.ui.components.ModernSleekSlider
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import com.chiezy.filemanager.util.VideoToAudioConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class PickedVideoItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val audioCodec: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoToAudioScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedVideos = remember { mutableStateListOf<PickedVideoItem>() }
    var audioFormat by remember { mutableStateOf("MP3") } // MP3, M4A, AAC, WAV
    var customPrefix by remember { mutableStateOf("") }

    var startTimeMs by remember { mutableLongStateOf(0L) }
    var endTimeMs by remember { mutableLongStateOf(0L) }

    var destDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Filate Audio"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    val extractedOutputs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            extractedOutputs.clear()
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
                            val info = inspectVideoAudio(context, uri)
                            PickedVideoItem(uri, name, size, info.first, info.second)
                        } else null
                    }.getOrNull()
                }
                withContext(Dispatchers.Main) {
                    selectedVideos.addAll(added)
                    if (selectedVideos.size == 1) {
                        startTimeMs = 0L
                        endTimeMs = selectedVideos.first().durationMs
                    }
                }
            }
        }
    }

    val totalBytes = remember(selectedVideos.size) { selectedVideos.sumOf { it.sizeBytes } }

    fun performExtraction() {
        if (selectedVideos.isEmpty()) return
        isProcessing = true
        progress = 0f
        extractedOutputs.clear()

        scope.launch(Dispatchers.IO) {
            val outFolder = destDir.apply { if (!exists()) mkdirs() }
            val count = selectedVideos.size

            selectedVideos.forEachIndexed { idx, item ->
                withContext(Dispatchers.Main) {
                    progressLabel = "Extracting Audio (${idx + 1}/$count): ${item.name}"
                    progress = (idx.toFloat() / count.toFloat()).coerceIn(0f, 1f)
                }

                val ext = if (audioFormat == "MP3") "mp3" else audioFormat.lowercase()
                val base = if (customPrefix.isNotBlank()) customPrefix.trim() else item.name.substringBeforeLast(".")
                val outFile = FileUtils.getNonConflictingFile(outFolder, "${base}_audio.$ext")

                val tempVideo = File(context.cacheDir, "temp_extract_${System.currentTimeMillis()}.mp4")
                context.contentResolver.openInputStream(item.uri)?.use { inp ->
                    tempVideo.outputStream().use { inp.copyTo(it) }
                }

                val result = VideoToAudioConverter.convertVideoToAudio(
                    context = context,
                    inputVideoFile = tempVideo,
                    outputAudioFile = outFile
                ) { p ->
                    val overall = (idx + p) / count
                    scope.launch(Dispatchers.Main) { progress = overall.coerceIn(0f, 1f) }
                }

                tempVideo.delete()

                result.onSuccess { audio ->
                    extractedOutputs.add(audio)
                    android.media.MediaScannerConnection.scanFile(context, arrayOf(audio.absolutePath), null, null)
                }
            }

            withContext(Dispatchers.Main) {
                progress = 1f
                isProcessing = false
                isTaskUnlockedByAd = false
                selectedVideos.clear()
                Toast.makeText(context, "Extracted ${extractedOutputs.size} audio file(s)", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startExtraction() {
        if (selectedVideos.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.VIDEO_TO_MP3) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performExtraction()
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
        title = "Video to MP3 & Audio",
        icon = Icons.Rounded.AudioFile,
        accentColor = Color(0xFFD81B60),
        shortDescription = "Extract clean MP3, M4A, AAC, or WAV audio tracks from videos with playable, fully compliant audio output.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = AppTool.VIDEO_TO_MP3,
        dockedActionContent = {
            Button(
                onClick = { startExtraction() },
                enabled = selectedVideos.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD81B60)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Extracting Audio..." else if (selectedVideos.isEmpty()) "Select Videos First" else "Extract Audio (${selectedVideos.size} Video)",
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

        // Section 2: Audio Output Settings Card (ALWAYS VISIBLE)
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
                Text("Audio Output Settings", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Audio Format", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MP3", "M4A", "AAC", "WAV").forEach { fmt ->
                            FilterChip(
                                selected = audioFormat == fmt,
                                onClick = { audioFormat = fmt },
                                enabled = !isProcessing,
                                label = { Text(fmt, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = customPrefix,
                    onValueChange = { customPrefix = it },
                    label = { Text("Output Audio Name Prefix (Optional)") },
                    singleLine = true,
                    enabled = !isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedVideos.size == 1 && selectedVideos.first().durationMs > 2000L) {
                    val singleVid = selectedVideos.first()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Trim Range (Optional Clip)", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Start: ${FormatUtils.formatDuration(startTimeMs)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text("End: ${FormatUtils.formatDuration(endTimeMs)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        ModernSleekSlider(
                            value = startTimeMs.toFloat(),
                            onValueChange = { if (it < endTimeMs - 1000f) startTimeMs = it.toLong() },
                            valueRange = 0f..singleVid.durationMs.toFloat(),
                            activeColor = Color(0xFFD81B60),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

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

        // Section 3: Completed Outputs List with MediaPlayer Preview
        if (extractedOutputs.isNotEmpty()) {
            AudioOutputsSection(outputs = extractedOutputs)
        }
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.VIDEO_TO_MP3,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performExtraction()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

@Composable
private fun AudioOutputsSection(outputs: List<File>) {
    val context = LocalContext.current
    var playingFile by remember { mutableStateOf<File?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Extracted Audio Files (${outputs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        outputs.forEach { file ->
            val isPlaying = playingFile == file

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFD81B60).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Color(0xFFD81B60).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                mediaPlayer?.stop()
                                mediaPlayer?.release()
                                mediaPlayer = null
                                playingFile = null
                            } else {
                                mediaPlayer?.release()
                                mediaPlayer = MediaPlayer().apply {
                                    setDataSource(file.absolutePath)
                                    prepare()
                                    start()
                                    setOnCompletionListener {
                                        playingFile = null
                                    }
                                }
                                playingFile = file
                            }
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color(0xFFD81B60)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${FormatUtils.formatBytes(file.length())} · Playable Audio Track", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { FileUtils.shareFile(context, file) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = { FileUtils.openFile(context, file) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun inspectVideoAudio(context: android.content.Context, uri: Uri): Pair<Long, String> {
    return try {
        val retriever = android.media.MediaMetadataRetriever()
        retriever.setDataSource(context, uri)
        val durationStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
        val dur = durationStr?.toLongOrNull() ?: 0L
        val mime = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "audio/aac"
        retriever.release()
        dur to mime
    } catch (_: Exception) {
        0L to "audio/aac"
    }
}

private fun queryUriSize(context: android.content.Context, uri: Uri): Long {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getLong(0) else 0L
    } ?: 0L
}
