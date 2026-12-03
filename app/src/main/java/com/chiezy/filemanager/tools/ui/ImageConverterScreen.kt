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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Transform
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.toArgb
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
import com.chiezy.filemanager.ui.components.CompactColorPickerRow
import com.chiezy.filemanager.ui.components.FIVE_MAIN_COLORS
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
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private data class PickedImageItem(
    val uri: Uri,
    val cacheFile: File,
    val name: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageConverterScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pickedImages = remember { mutableStateListOf<PickedImageItem>() }
    var targetFormat by remember { mutableStateOf("PNG") } // PNG, JPG, WEBP (Lossy), WEBP (Lossless), BMP
    var quality by remember { mutableFloatStateOf(92f) }
    var backgroundColor by remember { mutableStateOf(FIVE_MAIN_COLORS.first()) }
    var resizeScale by remember { mutableStateOf("Original") } // Original, 75%, 50%, 1080p Max
    var stripExif by remember { mutableStateOf(true) }

    var destDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Filate Converted"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    val convertedOutputs = remember { mutableStateListOf<File>() }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            convertedOutputs.clear()
            scope.launch(Dispatchers.IO) {
                val cacheDir = File(context.cacheDir, "converter_in").apply { if (!exists()) mkdirs() }
                val validExts = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")
                val added = uris.mapNotNull { uri ->
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: "photo_${System.currentTimeMillis()}.png"
                        val ext = name.substringAfterLast(".", "").lowercase()
                        if (ext in validExts) {
                            val dst = File(cacheDir, "in_${System.nanoTime()}_${name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
                            context.contentResolver.openInputStream(uri)?.use { inp -> dst.outputStream().use { it.write(inp.readBytes()) } }
                            PickedImageItem(uri, dst, name, dst.length())
                        } else null
                    }.getOrNull()
                }
                withContext(Dispatchers.Main) {
                    pickedImages.addAll(added)
                }
            }
        }
    }

    val totalBytes = remember(pickedImages.size) { pickedImages.sumOf { it.sizeBytes } }

    fun performConvert() {
        if (pickedImages.isEmpty()) return
        isProcessing = true
        progress = 0f
        convertedOutputs.clear()

        activeJob = scope.launch(Dispatchers.IO) {
            val outFolder = destDir.apply { if (!exists()) mkdirs() }
            val count = pickedImages.size

            val maxDimension = when (resizeScale) {
                "75%" -> 3000
                "50%" -> 2048
                "1080p Max" -> 1920
                else -> 4096
            }

            pickedImages.forEachIndexed { idx, item ->
                if (!isActive) return@launch
                withContext(Dispatchers.Main) {
                    progressLabel = "Converting (${idx + 1}/$count): ${item.name}"
                    progress = (idx.toFloat() / count.toFloat()).coerceIn(0f, 1f)
                }

                val srcBmp = ImageEditEngine.loadOrientedBitmap(item.cacheFile.absolutePath, maxDimension = maxDimension)
                if (srcBmp != null) {
                    val ext = when (targetFormat) {
                        "PNG" -> "png"
                        "JPG" -> "jpg"
                        "BMP" -> "bmp"
                        else -> "webp"
                    }
                    val base = item.name.substringBeforeLast(".")
                    val outFile = FileUtils.getNonConflictingFile(outFolder, "${base}_converted.$ext")

                    // Background fill for JPG or BMP to convert transparent PNGs cleanly without black artifacts
                    val needsBackgroundFill = (targetFormat == "JPG" || targetFormat == "BMP") && srcBmp.hasAlpha()
                    val targetBmp = if (needsBackgroundFill) {
                        val canvasBmp = Bitmap.createBitmap(srcBmp.width, srcBmp.height, Bitmap.Config.ARGB_8888)
                        val canvas = android.graphics.Canvas(canvasBmp)
                        canvas.drawColor(backgroundColor.toArgb())
                        canvas.drawBitmap(srcBmp, 0f, 0f, null)
                        srcBmp.recycle()
                        canvasBmp
                    } else {
                        srcBmp
                    }

                    val compressFmt = when (targetFormat) {
                        "PNG" -> Bitmap.CompressFormat.PNG
                        "WEBP (Lossless)" -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP
                        "WEBP (Lossy)", "WEBP" -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                        else -> Bitmap.CompressFormat.JPEG
                    }

                    val q = if (targetFormat == "PNG" || targetFormat == "WEBP (Lossless)") 100 else quality.roundToInt().coerceIn(10, 100)

                    FileOutputStream(outFile).use { fos ->
                        targetBmp.compress(compressFmt, q, fos)
                    }

                    targetBmp.recycle()
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                    convertedOutputs.add(outFile)
                }
            }

            withContext(Dispatchers.Main) {
                progress = 1f
                isProcessing = false
                isTaskUnlockedByAd = false
                pickedImages.clear()
                Toast.makeText(context, "Successfully converted ${convertedOutputs.size} image(s)", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startConvert() {
        if (pickedImages.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.IMAGE_FORMAT_CONVERTER) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performConvert()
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
        title = "Image Converter",
        icon = Icons.Rounded.Transform,
        accentColor = Color(0xFF0EA5E9),
        shortDescription = "Convert photos between PNG, JPG, WEBP, and BMP formats with custom background fill for transparent images.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        tool = AppTool.IMAGE_FORMAT_CONVERTER,
        dockedActionContent = {
            Button(
                onClick = { startConvert() },
                enabled = pickedImages.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Transform, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Converting..." else if (pickedImages.isEmpty()) "Select Photos to Convert" else "Convert ${pickedImages.size} Image(s) to $targetFormat",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // File Picker Card
        TallFilePickerCard(
            title = if (pickedImages.isEmpty()) "Select Images to Convert" else "${pickedImages.size} Image(s) Selected",
            subtitle = if (pickedImages.isEmpty()) "Tap to pick photos (single or batch)" else "Total ${FormatUtils.formatBytes(totalBytes)}",
            icon = Icons.Rounded.AddPhotoAlternate,
            accentColor = Color(0xFF0EA5E9),
            enabled = !isProcessing,
            onClick = { multiPicker.launch("image/*") }
        )

        // Staged Files Strip
        if (pickedImages.isNotEmpty()) {
            StagedFilesStrip(
                items = pickedImages,
                accentColor = Color(0xFF0EA5E9),
                enabled = !isProcessing,
                onRemoveItem = { idx -> pickedImages.removeAt(idx) }
            )
        }

        // Settings Card: Format & Background Fill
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
                Text("Target Format & Options", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Target Format", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(listOf("PNG", "JPG", "WEBP (Lossy)", "WEBP (Lossless)", "BMP")) { _, fmt ->
                            FilterChip(
                                selected = targetFormat == fmt,
                                onClick = { targetFormat = fmt },
                                enabled = !isProcessing,
                                label = { Text(fmt, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }

                if (targetFormat == "JPG" || targetFormat == "WEBP (Lossy)" || targetFormat == "WEBP") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Encoding Quality", style = MaterialTheme.typography.labelLarge)
                            Text("${quality.roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF0EA5E9))
                        }
                        ModernSleekSlider(
                            value = quality,
                            onValueChange = { quality = it },
                            valueRange = 40f..100f,
                            activeColor = Color(0xFF0EA5E9),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (targetFormat == "JPG" || targetFormat == "BMP") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Alpha Background Fill Color", style = MaterialTheme.typography.labelLarge)
                        CompactColorPickerRow(
                            selectedColor = backgroundColor,
                            onSelectColor = { picked -> if (picked != null) backgroundColor = picked },
                            allowNone = false,
                            accentColor = Color(0xFF0EA5E9),
                            isDarkSurface = false
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Scale Dimensions", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Original", "75%", "50%", "1080p Max").forEach { scale ->
                            FilterChip(
                                selected = resizeScale == scale,
                                onClick = { resizeScale = scale },
                                enabled = !isProcessing,
                                label = { Text(scale) }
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
                        Text("Strip EXIF Metadata", fontWeight = FontWeight.SemiBold)
                        Text("Removes camera info & location for privacy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        CompletedOutputsSection(outputs = convertedOutputs, accentColor = Color(0xFF0EA5E9))
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.IMAGE_FORMAT_CONVERTER,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performConvert()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

@Composable
private fun StagedFilesStrip(
    items: List<PickedImageItem>,
    accentColor: Color,
    enabled: Boolean,
    onRemoveItem: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Selected Images (${items.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(items, key = { idx, item -> "${idx}_${item.cacheFile.absolutePath}" }) { idx, item ->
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
                        if (enabled) {
                            IconButton(
                                onClick = { onRemoveItem(idx) },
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
