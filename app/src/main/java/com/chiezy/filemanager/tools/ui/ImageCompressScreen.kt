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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.chiezy.filemanager.ui.components.ModernSleekSlider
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
    var compressMode by remember { mutableStateOf("Quality") } // "Quality" or "Target Size"
    var quality by remember { mutableIntStateOf(70) }
    var targetKbText by remember { mutableStateOf("200") }
    var resolutionMax by remember { mutableStateOf("Original") } // Original, 4K, 1080p, 720p
    var outputFormat by remember { mutableStateOf("JPG") } // JPG, WEBP, PNG
    var stripExif by remember { mutableStateOf(true) }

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
    val estimatedCompressedBytes = remember(selectedImages.size, quality, compressMode, targetKbText, outputFormat) {
        if (totalOriginalBytes <= 0L) 0L else {
            if (compressMode == "Target Size") {
                val targetKb = targetKbText.toLongOrNull() ?: 200L
                (targetKb * 1024L * selectedImages.size).coerceAtMost(totalOriginalBytes)
            } else {
                val qRatio = (quality / 100f).coerceIn(0.12f, 0.98f)
                val fmtRatio = when (outputFormat) {
                    "WEBP" -> 0.72f
                    "PNG" -> 1.0f
                    else -> 0.85f
                }
                (totalOriginalBytes * qRatio * fmtRatio).toLong()
            }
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

            val maxDimension = when (resolutionMax) {
                "4K" -> 3840
                "1080p" -> 1920
                "720p" -> 1280
                else -> 4096
            }

            selectedImages.forEachIndexed { idx, item ->
                if (!isActive) return@launch
                withContext(Dispatchers.Main) {
                    progressLabel = "Compressing (${idx + 1}/$count): ${item.name}"
                    progress = (idx.toFloat() / count.toFloat()).coerceIn(0f, 1f)
                }

                var srcBitmap = ImageEditEngine.loadOrientedBitmap(item.cacheFile.absolutePath, maxDimension = maxDimension)
                if (srcBitmap != null) {
                    val isPng = outputFormat == "PNG"
                    val isWebp = outputFormat == "WEBP"
                    val ext = if (isPng) "png" else if (isWebp) "webp" else "jpg"
                    val base = item.name.substringBeforeLast(".")
                    val outFile = FileUtils.getNonConflictingFile(outFolder, "${base}_compressed.$ext")

                    val compressFmt = when {
                        isPng -> Bitmap.CompressFormat.PNG
                        isWebp -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                        else -> Bitmap.CompressFormat.JPEG
                    }

                    var workingBmp: Bitmap = srcBitmap
                    if (compressMode == "Target Size" && !isPng) {
                        val targetBytes = (targetKbText.toLongOrNull() ?: 200L) * 1024L
                        var currentQuality = 95
                        var bestBytes: ByteArray? = null

                        // Binary search over quality (95 down to 15)
                        while (currentQuality >= 15) {
                            val baos = ByteArrayOutputStream()
                            workingBmp.compress(compressFmt, currentQuality, baos)
                            val bytes = baos.toByteArray()
                            bestBytes = bytes
                            if (bytes.size <= targetBytes) break
                            currentQuality -= 15
                        }

                        // If still over target, downscale dimensions
                        var scaleStep = 0
                        while (bestBytes != null && bestBytes.size > targetBytes && scaleStep < 3 && workingBmp.width > 200) {
                            val scaledWidth = (workingBmp.width * 0.85f).roundToInt()
                            val scaledHeight = (workingBmp.height * 0.85f).roundToInt()
                            val scaledBmp = Bitmap.createScaledBitmap(workingBmp, scaledWidth, scaledHeight, true)
                            if (workingBmp != srcBitmap) {
                                workingBmp.recycle()
                            }
                            workingBmp = scaledBmp

                            val baos = ByteArrayOutputStream()
                            workingBmp.compress(compressFmt, 40, baos)
                            bestBytes = baos.toByteArray()
                            scaleStep++
                        }

                        if (bestBytes != null) {
                            FileOutputStream(outFile).use { fos -> fos.write(bestBytes) }
                        }
                    } else {
                        val q = if (isPng) 100 else quality.coerceIn(10, 100)
                        FileOutputStream(outFile).use { fos ->
                            workingBmp.compress(compressFmt, q, fos)
                        }
                    }

                    if (workingBmp != srcBitmap && !workingBmp.isRecycled) {
                        workingBmp.recycle()
                    }
                    if (!srcBitmap.isRecycled) {
                        srcBitmap.recycle()
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                    compressedOutputs.add(outFile)
                }
            }

            withContext(Dispatchers.Main) {
                progress = 1f
                isProcessing = false
                isTaskUnlockedByAd = false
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
        shortDescription = "Compress photo file sizes offline with quality sliders or target KB limits while preserving visual clarity.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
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
                    text = if (isProcessing) "Compressing..." else if (selectedImages.isEmpty()) "Select Photos to Compress" else "Compress ${selectedImages.size} Photo(s)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // File Picker
        TallFilePickerCard(
            title = if (selectedImages.isEmpty()) "Select Photos to Compress" else "${selectedImages.size} Photo(s) Selected",
            subtitle = if (selectedImages.isEmpty()) "Tap to pick images (single or batch)" else "Original total: ${FormatUtils.formatBytes(totalOriginalBytes)}",
            icon = Icons.Rounded.AddPhotoAlternate,
            accentColor = Color(0xFF0EA5E9),
            enabled = !isProcessing,
            onClick = { multiPicker.launch("image/*") }
        )

        // Staged Files Preview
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

        // Settings Card 1: Compression Mode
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Compression Mode", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Quality", "Target Size").forEach { mode ->
                            FilterChip(
                                selected = compressMode == mode,
                                onClick = { compressMode = mode },
                                enabled = !isProcessing,
                                label = { Text(mode, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }

                if (compressMode == "Quality") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("High (85%)" to 85, "Balanced (70%)" to 70, "Small (45%)" to 45).forEach { (label, qVal) ->
                            FilterChip(
                                selected = quality == qVal,
                                onClick = { quality = qVal },
                                enabled = !isProcessing,
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Quality Level", style = MaterialTheme.typography.labelLarge)
                            Text("$quality%", fontWeight = FontWeight.Bold, color = Color(0xFF0EA5E9))
                        }
                        ModernSleekSlider(
                            value = quality.toFloat(),
                            onValueChange = { quality = it.roundToInt() },
                            valueRange = 10f..100f,
                            activeColor = Color(0xFF0EA5E9),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("100 KB", "200 KB", "500 KB", "1 MB").forEach { chip ->
                            val kbVal = when (chip) {
                                "100 KB" -> "100"
                                "200 KB" -> "200"
                                "500 KB" -> "500"
                                else -> "1024"
                            }
                            FilterChip(
                                selected = targetKbText == kbVal,
                                onClick = { targetKbText = kbVal },
                                enabled = !isProcessing,
                                label = { Text(chip, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = targetKbText,
                        onValueChange = { targetKbText = it.filter { c -> c.isDigit() } },
                        label = { Text("Target Max File Size per Image (KB)") },
                        suffix = { Text("KB") },
                        singleLine = true,
                        enabled = !isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Settings Card 2: Resolution & Format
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
                Text("Resolution & Output Format", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Max Resolution", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Original", "4K", "1080p", "720p").forEach { res ->
                            FilterChip(
                                selected = resolutionMax == res,
                                onClick = { resolutionMax = res },
                                enabled = !isProcessing,
                                label = { Text(res) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Format", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("JPG", "WEBP", "PNG").forEach { fmt ->
                            FilterChip(
                                selected = outputFormat == fmt,
                                onClick = { outputFormat = fmt },
                                enabled = !isProcessing,
                                label = { Text(fmt, fontWeight = FontWeight.Bold) }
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
                        Text("Strip EXIF & Location Metadata", fontWeight = FontWeight.SemiBold)
                        Text("Removes camera model & GPS coordinates for privacy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = stripExif, onCheckedChange = { stripExif = it }, enabled = !isProcessing)
                }
            }
        }

        // Save Location Card
        ToolSaveLocationRow(
            dir = destDir,
            accentColor = Color(0xFF0EA5E9),
            enabled = !isProcessing,
            onChangeClick = { showFolderPicker = true }
        )

        // Estimated Size Banner
        if (selectedImages.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0EA5E9).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Original Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(FormatUtils.formatBytes(totalOriginalBytes), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    Text("→", style = MaterialTheme.typography.titleLarge, color = Color(0xFF0EA5E9))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Estimated Total", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0EA5E9), fontWeight = FontWeight.SemiBold)
                        Text("~${FormatUtils.formatBytes(estimatedCompressedBytes)}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = Color(0xFF0EA5E9))
                    }
                }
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
                                Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))) {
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
