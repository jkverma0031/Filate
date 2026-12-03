package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.chiezy.filemanager.ui.editor.ImageEditEngine
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private data class BatchImageItem(
    val uri: Uri,
    val cacheFile: File,
    val name: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageCompressScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedImages = remember { mutableStateListOf<BatchImageItem>() }
    var selectedMode by remember { mutableStateOf("Balanced") } // Low, Balanced, High
    var customPrefix by remember { mutableStateOf("") }

    var destDir by remember {
        mutableStateOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Filate Compressed")
        )
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSeeAllSheet by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    val compressedOutputs = remember { mutableStateListOf<File>() }
    var activeJob by remember { mutableStateOf<Job?>(null) }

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
                val cacheDir = File(context.cacheDir, "batch_compress_in").apply { if (!exists()) mkdirs() }
                val validExts = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")
                val added = uris.mapNotNull { uri ->
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: "image_${System.currentTimeMillis()}.jpg"
                        val ext = name.substringAfterLast(".", "").lowercase()
                        if (ext in validExts) {
                            val dst = File(cacheDir, "in_${System.nanoTime()}_${name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
                            context.contentResolver.openInputStream(uri)?.use { inp -> dst.outputStream().use { it.write(inp.readBytes()) } }
                            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            android.graphics.BitmapFactory.decodeFile(dst.absolutePath, opts)
                            BatchImageItem(uri, dst, name, opts.outWidth.coerceAtLeast(1), opts.outHeight.coerceAtLeast(1), dst.length())
                        } else null
                    }.getOrNull()
                }
                withContext(Dispatchers.Main) {
                    selectedImages.addAll(added)
                }
            }
        }
    }

    val totalOriginalBytes = remember(selectedImages.size) { selectedImages.sumOf { it.sizeBytes } }
    val qualityValue = when (selectedMode) {
        "Low" -> 85
        "High" -> 45
        else -> 70 // Balanced
    }

    val estimatedCompressedBytes = remember(selectedImages.size, selectedMode, totalOriginalBytes) {
        if (totalOriginalBytes <= 0L) 0L else {
            val qRatio = (qualityValue / 100f).coerceIn(0.15f, 0.90f)
            (totalOriginalBytes * qRatio).toLong()
        }
    }

    fun performCompress() {
        if (selectedImages.isEmpty()) return
        isProcessing = true
        progress = 0f
        compressedOutputs.clear()

        activeJob = scope.launch(Dispatchers.IO) {
            val outFolder = destDir.apply { if (!exists()) mkdirs() }
            val count = selectedImages.size

            selectedImages.forEachIndexed { idx, item ->
                if (!isActive) return@launch
                withContext(Dispatchers.Main) {
                    progressLabel = "Compressing (${idx + 1}/$count): ${item.name}"
                    progress = (idx.toFloat() / count.toFloat()).coerceIn(0f, 1f)
                }

                val srcBmp = ImageEditEngine.loadOrientedBitmap(item.cacheFile.absolutePath, maxDimension = 3840)
                if (srcBmp != null) {
                    val base = if (customPrefix.isNotBlank()) customPrefix.trim() else item.name.substringBeforeLast(".")
                    val outFile = FileUtils.getNonConflictingFile(outFolder, "${base}_compressed.jpg")

                    FileOutputStream(outFile).use { fos ->
                        srcBmp.compress(Bitmap.CompressFormat.JPEG, qualityValue, fos)
                    }

                    srcBmp.recycle()
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                    compressedOutputs.add(outFile)
                }
            }

            withContext(Dispatchers.Main) {
                progress = 1f
                isProcessing = false
                isTaskUnlockedByAd = false
                selectedImages.clear()
                Toast.makeText(context, "Saved ${compressedOutputs.size} compressed photos", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startCompress() {
        if (selectedImages.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.IMAGE_COMPRESS) || isTaskUnlockedByAd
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
            onFolderSelected = { picked -> destDir = picked; showFolderPicker = false }
        )
    }

    ToolWorkspaceShell(
        title = "Image Compressor",
        icon = Icons.Rounded.PhotoSizeSelectLarge,
        accentColor = Color(0xFF0EA5E9),
        shortDescription = "Compress photo file sizes offline using 3 side-by-side compression modes with live estimated size display.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = AppTool.IMAGE_COMPRESS,
        dockedActionContent = {
            Button(
                onClick = { startCompress() },
                enabled = selectedImages.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Compress, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Compressing..." else if (selectedImages.isEmpty()) "Select Photos First" else "Compress ${selectedImages.size} Photo(s)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Section 1: File Picker Card
        TallFilePickerCard(
            title = if (selectedImages.isEmpty()) "Select Photos to Compress" else "${selectedImages.size} Photo(s) Selected",
            subtitle = if (selectedImages.isEmpty()) "Tap to pick images (single or batch)" else "Original total: ${FormatUtils.formatBytes(totalOriginalBytes)}",
            icon = Icons.Rounded.AddPhotoAlternate,
            accentColor = Color(0xFF0EA5E9),
            enabled = !isProcessing,
            onClick = { multiPicker.launch("image/*") }
        )

        // Staged Files Strip
        if (selectedImages.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedImages.size} Photo(s) Selected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { showSeeAllSheet = true }, enabled = !isProcessing) {
                        Text("Manage (${selectedImages.size})", fontWeight = FontWeight.Bold)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(selectedImages, key = { idx, item -> "${idx}_${item.cacheFile.absolutePath}" }) { idx, item ->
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
                                Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp))) {
                                    AsyncImage(
                                        model = item.cacheFile,
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column {
                                    Text(
                                        text = "${idx + 1}. ${item.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(110.dp)
                                    )
                                    Text(
                                        text = FormatUtils.formatBytes(item.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!isProcessing) {
                                    IconButton(
                                        onClick = { selectedImages.removeAt(idx) },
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
                if (selectedImages.isNotEmpty()) {
                    val savedPct = (((totalOriginalBytes - estimatedCompressedBytes).toFloat() / totalOriginalBytes) * 100f).roundToInt().coerceIn(5, 88)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0EA5E9).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Original Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(FormatUtils.formatBytes(totalOriginalBytes), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            Text("→", style = MaterialTheme.typography.titleMedium, color = Color(0xFF0EA5E9), fontWeight = FontWeight.Bold)
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Estimated (-$savedPct%)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0EA5E9), fontWeight = FontWeight.SemiBold)
                                Text("~${FormatUtils.formatBytes(estimatedCompressedBytes)}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, color = Color(0xFF0EA5E9))
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Separate Output Settings Tile (Filename Prefix + Save Location)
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
                    accentColor = Color(0xFF0EA5E9),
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

        // Completed Outputs List
        CompletedOutputsSection(outputs = compressedOutputs, accentColor = Color(0xFF0EA5E9))
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.IMAGE_COMPRESS,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performCompress()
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
                    Text("Selected Photos (${selectedImages.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { selectedImages.clear(); showSeeAllSheet = false }) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(selectedImages) { idx, item ->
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
                                Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp))) {
                                    AsyncImage(
                                        model = item.cacheFile,
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(FormatUtils.formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { selectedImages.removeAt(idx) }) {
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
