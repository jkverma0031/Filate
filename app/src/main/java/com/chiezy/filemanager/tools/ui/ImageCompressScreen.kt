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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.chiezy.filemanager.ui.components.ModernSleekSlider
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.editor.ImageEditEngine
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
import kotlin.math.roundToInt

private data class BatchImageItem(
    val uri: Uri,
    val cacheFile: File,
    val name: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
)

private enum class ResizePreset(val label: String) {
    QUALITY_ONLY("Compress Only"),
    TARGET_KB("Target Size"),
    SOCIAL_1080("Max 1080px"),
    HD_720("Max 720px"),
    HALF_50("50% Size"),
    CUSTOM_WH("Custom W×H")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageCompressScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedImages = remember { mutableStateListOf<BatchImageItem>() }
    var preset by remember { mutableStateOf(ResizePreset.SOCIAL_1080) }
    var customWidthText by remember { mutableStateOf("1080") }
    var customHeightText by remember { mutableStateOf("1080") }
    var lockAspect by remember { mutableStateOf(true) }
    var quality by remember { mutableIntStateOf(78) }
    var targetKb by remember { mutableIntStateOf(200) }
    var outputFormat by remember { mutableStateOf("JPG") }
    var destDir by remember {
        mutableStateOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Filate_Resized")
        )
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    var resultSummary by remember { mutableStateOf<String?>(null) }
    val compressedOutputs = remember { mutableStateListOf<File>() }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            resultSummary = null
            scope.launch(Dispatchers.IO) {
                val cacheDir = File(context.cacheDir, "batch_resize_in").apply { if (!exists()) mkdirs() }
                var invalidCount = 0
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
                        } else {
                            invalidCount++
                            null
                        }
                    }.getOrNull()
                }
                withContext(Dispatchers.Main) {
                    selectedImages.addAll(added)
                    if (invalidCount > 0) {
                        Toast.makeText(context, "Only image files (JPG, PNG, WEBP) can be selected", Toast.LENGTH_SHORT).show()
                    }
                    added.firstOrNull()?.let { first ->
                        customWidthText = first.width.toString()
                        customHeightText = first.height.toString()
                    }
                }
            }
        }
    }

    val totalOriginalBytes = remember(selectedImages.size) { selectedImages.sumOf { it.sizeBytes } }
    val estimatedCompressedBytes = remember(selectedImages.size, preset, quality, outputFormat, customWidthText, customHeightText) {
        if (totalOriginalBytes <= 0L) 0L else {
            val scaleFactor = when (preset) {
                ResizePreset.QUALITY_ONLY -> 1.0f
                ResizePreset.TARGET_KB -> 0.55f
                ResizePreset.SOCIAL_1080 -> 0.58f
                ResizePreset.HD_720 -> 0.40f
                ResizePreset.HALF_50 -> 0.32f
                ResizePreset.CUSTOM_WH -> 0.55f
            }
            if (preset == ResizePreset.TARGET_KB) {
                return@remember (selectedImages.size.toLong() * targetKb * 1024L).coerceAtMost(totalOriginalBytes)
            }
            val fmtFactor = when (outputFormat) {
                "WEBP" -> 0.65f
                "PNG" -> 1.15f
                else -> (quality / 100f).coerceIn(0.18f, 1.0f) * 0.78f + 0.12f
            }
            (totalOriginalBytes * scaleFactor * fmtFactor).toLong().coerceIn(4096L, totalOriginalBytes)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Batch Image Resizer & Compressor", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (selectedImages.isEmpty()) "Select one or more photos" else "${selectedImages.size} photo(s) · ${FormatUtils.formatBytes(totalOriginalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
            // ── Tall Photo Selection Card + Strip ──
            item {
                TallFilePickerCard(
                    title = if (selectedImages.isEmpty()) "Select Photos to Resize & Compress" else "${selectedImages.size} Photo(s) Selected",
                    subtitle = if (selectedImages.isEmpty()) "Tap to pick multiple photos" else "Current total: ${FormatUtils.formatBytes(totalOriginalBytes)} · Tap to add more",
                    icon = Icons.Rounded.AddPhotoAlternate,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { multiPicker.launch("image/*") }
                )
            }

            if (selectedImages.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(selectedImages, key = { idx, item -> "${idx}_${item.cacheFile.absolutePath}" }) { index, item ->
                            Box(modifier = Modifier.width(94.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(94.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    ) {
                                        AsyncImage(
                                            model = item.cacheFile,
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Surface(
                                            onClick = { selectedImages.removeAt(index) },
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(22.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Close, "Remove", tint = Color.White, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                    Text(
                                        "${item.width}×${item.height}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Resize Mode & Dimensions ──
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Resize Mode", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ResizePreset.entries.size) { idx ->
                                val p = ResizePreset.entries[idx]
                                FilterChip(
                                    selected = preset == p,
                                    onClick = { preset = p },
                                    label = { Text(p.label) }
                                )
                            }
                        }

                                if (preset == ResizePreset.TARGET_KB) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(100, 200, 500, 1024).forEach { kb ->
                                            FilterChip(
                                                selected = targetKb == kb,
                                                onClick = { targetKb = kb },
                                                label = { Text(if (kb == 1024) "1 MB" else "$kb KB") }
                                            )
                                        }
                                    }
                                }
                                if (preset == ResizePreset.CUSTOM_WH) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customWidthText,
                                    onValueChange = { v ->
                                        val digits = v.filter { it.isDigit() }
                                        customWidthText = digits
                                        val base = selectedImages.firstOrNull()
                                        if (lockAspect && base != null && digits.isNotBlank()) {
                                            val w = digits.toIntOrNull() ?: 1
                                            val aspect = base.height.toFloat() / base.width.coerceAtLeast(1)
                                            customHeightText = (w * aspect).roundToInt().coerceAtLeast(1).toString()
                                        }
                                    },
                                    label = { Text("Width (px)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { lockAspect = !lockAspect }) {
                                    Icon(
                                        imageVector = if (lockAspect) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                        contentDescription = "Lock Aspect Ratio",
                                        tint = if (lockAspect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedTextField(
                                    value = customHeightText,
                                    onValueChange = { v ->
                                        val digits = v.filter { it.isDigit() }
                                        customHeightText = digits
                                        val base = selectedImages.firstOrNull()
                                        if (lockAspect && base != null && digits.isNotBlank()) {
                                            val h = digits.toIntOrNull() ?: 1
                                            val aspect = base.width.toFloat() / base.height.coerceAtLeast(1)
                                            customWidthText = (h * aspect).roundToInt().coerceAtLeast(1).toString()
                                        }
                                    },
                                    label = { Text("Height (px)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // ── Compression Quality + Save Destination ──
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Format & Quality", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = {
                                preset = ResizePreset.SOCIAL_1080
                                quality = 78
                                outputFormat = "JPG"
                            }) {
                                Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Default", fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("JPG", "WEBP", "PNG").forEach { fmt ->
                                FilterChip(selected = outputFormat == fmt, onClick = { outputFormat = fmt }, label = { Text(fmt) })
                            }
                        }
                        if (outputFormat != "PNG") {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Compression Quality", style = MaterialTheme.typography.labelLarge)
                                Text("$quality%", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                            }
                            ModernSleekSlider(
                                value = quality.toFloat(),
                                onValueChange = { quality = it.roundToInt() },
                                valueRange = 15f..100f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.FolderOpen, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("Save Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            destDir.absolutePath.replace(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage"),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                TextButton(onClick = { showFolderPicker = true }) {
                                    Text("Change")
                                }
                            }
                        }
                    }
                }
            }

            if (totalOriginalBytes > 0L) {
                item {
                    val estSavedPct = (((totalOriginalBytes - estimatedCompressedBytes).toFloat() / totalOriginalBytes) * 100f).roundToInt().coerceIn(0, 92)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Current Size", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(FormatUtils.formatBytes(totalOriginalBytes), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            Text("→", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Estimated (-$estSavedPct%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                Text("~${FormatUtils.formatBytes(estimatedCompressedBytes)}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            if (isProcessing) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(progressLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                OutlinedButton(onClick = { activeJob?.cancel() }) { Text("Cancel") }
                            }
                        }
                    }
                }
            }

            resultSummary?.let { summary ->
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(summary, modifier = Modifier.padding(14.dp), fontWeight = FontWeight.SemiBold, color = Color(0xFF10B981))
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        activeJob?.cancel()
                        isProcessing = true
                        progress = 0f
                        resultSummary = null
                        compressedOutputs.clear()
                        val snapshot = selectedImages.toList()
                        val customW = customWidthText.toIntOrNull()?.coerceIn(16, 8192) ?: 1080
                        val customH = customHeightText.toIntOrNull()?.coerceIn(16, 8192) ?: 1080

                        activeJob = scope.launch {
                            var totalOutBytes = 0L
                            var completed = 0
                            try {
                                val createdFiles = mutableListOf<File>()
                                withContext(Dispatchers.IO) {
                                    if (!destDir.exists()) destDir.mkdirs()
                                    val outPaths = mutableListOf<String>()
                                    snapshot.forEachIndexed { idx, item ->
                                        if (!isActive) throw CancellationException()
                                        withContext(Dispatchers.Main) {
                                            progressLabel = "Processing ${idx + 1} of ${snapshot.size}: ${item.name}"
                                        }
                                        val srcBmp = ImageEditEngine.loadOrientedBitmap(item.cacheFile.absolutePath, 4096)
                                            ?: return@forEachIndexed
                                        val (tw, th) = when (preset) {
                                            ResizePreset.QUALITY_ONLY, ResizePreset.TARGET_KB -> srcBmp.width to srcBmp.height
                                            ResizePreset.SOCIAL_1080 -> fitMaxDim(srcBmp.width, srcBmp.height, 1080)
                                            ResizePreset.HD_720 -> fitMaxDim(srcBmp.width, srcBmp.height, 720)
                                            ResizePreset.HALF_50 -> (srcBmp.width / 2).coerceAtLeast(1) to (srcBmp.height / 2).coerceAtLeast(1)
                                            ResizePreset.CUSTOM_WH -> customW to customH
                                        }
                                        val resized = if (tw != srcBmp.width || th != srcBmp.height) {
                                            Bitmap.createScaledBitmap(srcBmp, tw, th, true)
                                        } else srcBmp

                                        val ext = if (preset == ResizePreset.TARGET_KB) "jpg" else outputFormat.lowercase()
                                        val fmt = when (if (preset == ResizePreset.TARGET_KB) "JPG" else outputFormat) {
                                            "PNG" -> Bitmap.CompressFormat.PNG
                                            "WEBP" -> Bitmap.CompressFormat.WEBP_LOSSY
                                            else -> Bitmap.CompressFormat.JPEG
                                        }
                                        val outName = "${File(item.name).nameWithoutExtension}_compressed.$ext"
                                        val outFile = FileUtils.getNonConflictingFile(destDir, outName)
                                        if (preset == ResizePreset.TARGET_KB) {
                                            val maxBytes = targetKb * 1024L
                                            var curBmp = resized
                                            var q = 90
                                            var baos = java.io.ByteArrayOutputStream()
                                            while (true) {
                                                baos.reset()
                                                curBmp.compress(Bitmap.CompressFormat.JPEG, q, baos)
                                                if (baos.size() <= maxBytes || q <= 12) break
                                                q -= 12
                                            }
                                            // If still above maxBytes at lowest quality, downscale dimensions cleanly
                                            var scaleStep = 0
                                            while (baos.size() > maxBytes && scaleStep < 3 && curBmp.width > 240 && curBmp.height > 240) {
                                                val down = Bitmap.createScaledBitmap(curBmp, (curBmp.width * 0.75f).roundToInt(), (curBmp.height * 0.75f).roundToInt(), true)
                                                if (curBmp !== resized && curBmp !== srcBmp) curBmp.recycle()
                                                curBmp = down
                                                baos.reset()
                                                curBmp.compress(Bitmap.CompressFormat.JPEG, 60, baos)
                                                scaleStep++
                                            }
                                            FileOutputStream(outFile).use { fos -> fos.write(baos.toByteArray()) }
                                            if (curBmp !== resized && curBmp !== srcBmp) curBmp.recycle()
                                        } else {
                                            FileOutputStream(outFile).use { fos ->
                                                resized.compress(fmt, quality, fos)
                                            }
                                        }
                                        if (resized !== srcBmp) resized.recycle()
                                        srcBmp.recycle()
                                        totalOutBytes += outFile.length()
                                        outPaths.add(outFile.absolutePath)
                                        createdFiles.add(outFile)
                                        completed++
                                        withContext(Dispatchers.Main) {
                                            progress = (idx + 1).toFloat() / snapshot.size.coerceAtLeast(1)
                                        }
                                    }
                                    if (outPaths.isNotEmpty()) {
                                        MediaScannerConnection.scanFile(context, outPaths.toTypedArray(), null, null)
                                    }
                                }
                                compressedOutputs.addAll(createdFiles)
                                isProcessing = false
                                val savedPct = if (totalOriginalBytes > 0) {
                                    (((totalOriginalBytes - totalOutBytes).toFloat() / totalOriginalBytes) * 100f).roundToInt()
                                } else 0
                                resultSummary = "Processed $completed image(s): ${FormatUtils.formatBytes(totalOriginalBytes)} → ${FormatUtils.formatBytes(totalOutBytes)} (${savedPct}% smaller)"
                            } catch (_: CancellationException) {
                                isProcessing = false
                                resultSummary = "Batch resize cancelled ($completed completed)."
                            } catch (e: Exception) {
                                isProcessing = false
                                Toast.makeText(context, "Error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = selectedImages.isNotEmpty() && !isProcessing,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Processing...")
                    } else {
                        Icon(Icons.Rounded.Compress, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Resize & Compress ${selectedImages.size} Photo(s)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (compressedOutputs.isNotEmpty()) {
                item {
                    Text(
                        "Compressed Images (${compressedOutputs.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                itemsIndexed(compressedOutputs, key = { idx, f -> "${idx}_${f.absolutePath}" }) { _, outFile ->
                    Surface(
                        onClick = { FileUtils.openFile(context, outFile) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = outFile,
                                contentDescription = outFile.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(outFile.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${FormatUtils.formatBytes(outFile.length())} · Tap to view",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Destination Folder",
            initialPath = Environment.getExternalStorageDirectory().absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { picked ->
                destDir = picked
                showFolderPicker = false
            }
        )
    }
}

private fun fitMaxDim(w: Int, h: Int, maxDim: Int): Pair<Int, Int> {
    if (w <= maxDim && h <= maxDim) return w to h
    val scale = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
    return (w * scale).roundToInt().coerceAtLeast(1) to (h * scale).roundToInt().coerceAtLeast(1)
}
