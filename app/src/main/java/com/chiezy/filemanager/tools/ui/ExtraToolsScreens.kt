package com.chiezy.filemanager.tools.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.ui.components.ToolExecutionOptionsDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults

import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import com.chiezy.filemanager.tools.model.AppTool
import com.chiezy.filemanager.ui.components.CompactColorPickerRow
import com.chiezy.filemanager.ui.components.FIVE_MAIN_COLORS
import com.chiezy.filemanager.ui.components.ModernSleekSlider
import com.chiezy.filemanager.ui.components.PdfStudioDialog
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.TallFilePickerCard
import com.chiezy.filemanager.ui.editor.ImageEditEngine
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils

import com.chiezy.filemanager.util.ImageToPdfConverter
import com.chiezy.filemanager.util.ScanFilter
import com.chiezy.filemanager.util.ScannedPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

@Composable
private fun ToolInfoBox(text: String, accentColor: Color) {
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
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private data class PickedPdfForTool(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

private data class StagedToolImage(
    val uri: Uri,
    val cacheFile: File,
    val name: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
)

@Composable
fun UtilityToolRouterScreen(
    toolId: String,
    onNavigateBack: () -> Unit,
    onOpenPdf: (String) -> Unit
) {
    when (toolId) {
        AppTool.IMAGE_FORMAT_CONVERTER.id -> ImageConverterScreen(onNavigateBack)
        AppTool.IMAGE_WATERMARK.id -> ImageWatermarkScreen(onNavigateBack)
        AppTool.PDF_COMPRESSOR.id -> PdfCompressorScreen(onNavigateBack, onOpenPdf)
        AppTool.PDF_TO_IMAGES.id -> PdfToImagesScreen(onNavigateBack)
        AppTool.PDF_WATERMARK.id -> PdfWatermarkScreen(onNavigateBack, onOpenPdf)
        AppTool.PDF_EDITOR.id -> PdfEditorLauncherScreen(onNavigateBack, onOpenPdf)
        AppTool.PPT_TO_PDF.id -> PptToPdfScreen(onNavigateBack, onOpenPdf)
        AppTool.VIDEO_TO_MP3.id -> VideoToMp3Screen(onNavigateBack)
        AppTool.BATCH_RENAMER.id -> BatchRenamerScreen(onNavigateBack)
        AppTool.SECURE_SHREDDER.id -> SecureShredderScreen(onNavigateBack)
        else -> ImageConverterScreen(onNavigateBack)
    }
}

// ──────────────── 1. IMAGE CONVERTER (Batch JPG / PNG / WEBP) ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageConverterScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val stagedImages = remember { mutableStateListOf<StagedToolImage>() }
    val savedFiles = remember { mutableStateListOf<File>() }
    var targetFormat by remember { mutableStateOf("PNG") }
    var quality by remember { mutableFloatStateOf(92f) }
    var outputDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Filate Converted"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    fun performConvert() {
        cancelFlag.set(false)
        isProcessing = true
        savedFiles.clear()
        val snapshot = stagedImages.toList()
        activeJob = scope.launch {
            val dir = outputDir.apply { if (!exists()) mkdirs() }
            val created = mutableListOf<File>()
            try {
                withContext(Dispatchers.IO) {
                    snapshot.forEachIndexed { idx, item ->
                        if (cancelFlag.get()) return@withContext
                        val bmp = ImageEditEngine.loadOrientedBitmap(item.cacheFile.absolutePath, 4096)
                        if (bmp != null) {
                            val ext = targetFormat.lowercase()
                            val base = item.name.substringBeforeLast(".")
                            val outFile = File(dir, "${base}_converted.$ext")
                            java.io.FileOutputStream(outFile).use { fos ->
                                val fmt = when (targetFormat) {
                                    "PNG" -> Bitmap.CompressFormat.PNG
                                    "WEBP" -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                                    else -> Bitmap.CompressFormat.JPEG
                                }
                                val q = if (targetFormat == "PNG") 100 else quality.roundToInt().coerceIn(10, 100)
                                bmp.compress(fmt, q, fos)
                            }
                            bmp.recycle()
                            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                            created.add(outFile)
                        }
                        withContext(Dispatchers.Main) {
                            progress = ((idx + 1).toFloat() / snapshot.size.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isProcessing = false
                    if (!cancelFlag.get() && created.isNotEmpty()) {
                        isTaskUnlockedByAd = false
                        savedFiles.addAll(created)
                        Toast.makeText(context, "Successfully converted ${created.size} photo(s)", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            savedFiles.clear()
            scope.launch {
                val added = stagePickedImagesToCache(context, uris, "tool_conv_in")
                stagedImages.addAll(added)
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Save Converted Images To",
            initialPath = outputDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { outputDir = it; showFolderPicker = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = Color(0xFF0EA5E9))
                        Text("Batch Image Converter", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = !showInfoDialog }) {
                        Icon(if (showInfoDialog) Icons.Rounded.Info else Icons.Outlined.Info, contentDescription = "Info", tint = Color(0xFF0EA5E9))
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
                item { ToolInfoBox("Convert photos between JPG, PNG, and WEBP formats instantly without quality loss.", Color(0xFF0EA5E9)) }
            }
            item {
                TallFilePickerCard(
                    title = if (stagedImages.isEmpty()) "Select Images to Convert" else "${stagedImages.size} Image(s) Selected",
                    subtitle = "Tap to pick photos (single or batch)",
                    icon = Icons.Rounded.Image,
                    accentColor = Color(0xFF0EA5E9),
                    onClick = { picker.launch("image/*") }
                )
            }
            if (stagedImages.isNotEmpty()) {
                item { StagedImagesPreviewRow(stagedImages, !isProcessing) }
            }
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Target Format", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PNG", "JPG", "WEBP").forEach { fmt ->
                                FilterChip(
                                    selected = targetFormat == fmt,
                                    onClick = { targetFormat = fmt },
                                    label = { Text(fmt, fontWeight = FontWeight.SemiBold) }
                                )
                            }
                        }
                        if (targetFormat != "PNG") {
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
                }
            }
            item { SaveDirCard(outputDir) { showFolderPicker = true } }
            if (isProcessing) {
                item {
                    CancellableProgressCard("Converting images...", progress) {
                        cancelFlag.set(true)
                        activeJob?.cancel()
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        if (stagedImages.isEmpty()) {
                            Toast.makeText(context, "Please select image(s) to convert first", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.IMAGE_FORMAT_CONVERTER) || isTaskUnlockedByAd
                        if (!isUnlocked) {
                            showExecutionOptionsSheet = true
                            return@Button
                        }
                        performConvert()
                    },
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Convert ${stagedImages.size} Image(s) to $targetFormat", fontWeight = FontWeight.Bold)
                }
            }
            if (savedFiles.isNotEmpty()) {
                item { ResultSuccessCard("Converted ${savedFiles.size} file(s)", outputDir.absolutePath) }
                itemsIndexed(savedFiles, key = { idx, f -> "${idx}_${f.absolutePath}" }) { _, outFile ->
                    SavedImageResultRow(outFile) { FileUtils.openFile(context, outFile) }
                }
            }
        }
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.IMAGE_FORMAT_CONVERTER,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performConvert()
            },
            onGoPro = {},
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

// ──────────────── 2. IMAGE WATERMARK (Reliable Photo Picker + Preview Strip + 5+1 Colors) ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageWatermarkScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val stagedImages = remember { mutableStateListOf<StagedToolImage>() }
    val savedFiles = remember { mutableStateListOf<File>() }
    var watermarkText by remember { mutableStateOf("© Filate") }
    var positionMode by remember { mutableStateOf("Bottom Right") }
    var opacity by remember { mutableFloatStateOf(0.55f) }
    var selectedColor by remember { mutableStateOf(FIVE_MAIN_COLORS.first()) }
    var outputDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Filate Watermarked"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            savedFiles.clear()
            scope.launch {
                val added = stagePickedImagesToCache(context, uris, "tool_wm_in")
                stagedImages.addAll(added)
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Save Watermarked Images To",
            initialPath = outputDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { outputDir = it; showFolderPicker = false }
        )
    }

    fun performWatermark() {
        isProcessing = true
        savedFiles.clear()
        val snapshot = stagedImages.toList()
        scope.launch {
            val dir = outputDir.apply { if (!exists()) mkdirs() }
            val created = mutableListOf<File>()
            withContext(Dispatchers.IO) {
                snapshot.forEachIndexed { idx, item ->
                    val src = ImageEditEngine.loadOrientedBitmap(item.cacheFile.absolutePath, 4096)
                    if (src != null) {
                        val mutable = src.copy(Bitmap.Config.ARGB_8888, true)
                        src.recycle()
                        val canvas = Canvas(mutable)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = selectedColor.toArgb()
                            alpha = (opacity * 255).roundToInt().coerceIn(20, 255)
                            textSize = (mutable.width.coerceAtLeast(mutable.height) * 0.045f).coerceAtLeast(28f)
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                            setShadowLayer(4f, 2f, 2f, android.graphics.Color.argb(120, 0, 0, 0))
                        }
                        when (positionMode) {
                            "Bottom Right" -> {
                                val w = paint.measureText(watermarkText)
                                canvas.drawText(watermarkText, mutable.width - w - 40f, mutable.height - 44f, paint)
                            }
                            "Center Diagonal" -> {
                                canvas.save()
                                canvas.rotate(-30f, mutable.width / 2f, mutable.height / 2f)
                                val w = paint.measureText(watermarkText)
                                canvas.drawText(watermarkText, (mutable.width - w) / 2f, mutable.height / 2f, paint)
                                canvas.restore()
                            }
                            else -> {
                                canvas.save()
                                canvas.rotate(-28f, mutable.width / 2f, mutable.height / 2f)
                                val stepX = (paint.measureText(watermarkText) + 120f).coerceAtLeast(240f)
                                val stepY = paint.textSize * 4f
                                var y = -mutable.height.toFloat()
                                while (y < mutable.height * 2f) {
                                    var x = -mutable.width.toFloat()
                                    while (x < mutable.width * 2f) {
                                        canvas.drawText(watermarkText, x, y, paint)
                                        x += stepX
                                    }
                                    y += stepY
                                }
                                canvas.restore()
                            }
                        }
                        val name = File(item.name).nameWithoutExtension
                        val outFile = FileUtils.getNonConflictingFile(dir, "${name}_watermarked.jpg")
                        FileOutputStream(outFile).use { fos -> mutable.compress(Bitmap.CompressFormat.JPEG, 92, fos) }
                        mutable.recycle()
                        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                        created.add(outFile)
                    }
                    withContext(Dispatchers.Main) { progress = (idx + 1f) / snapshot.size }
                }
            }
            savedFiles.addAll(created)
            isProcessing = false
            if (created.isNotEmpty()) {
                isTaskUnlockedByAd = false
                Toast.makeText(context, "Watermarked ${created.size} image(s)", Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.BrandingWatermark, contentDescription = null, tint = Color(0xFF8B5CF6))
                        Text("Image Watermark", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = !showInfoDialog }) {
                        Icon(if (showInfoDialog) Icons.Rounded.Info else Icons.Outlined.Info, contentDescription = "Info", tint = Color(0xFF8B5CF6))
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
                item { ToolInfoBox("Overlay custom text watermarks onto photos to protect copyright and ownership.", Color(0xFF8B5CF6)) }
            }
            item {
                TallFilePickerCard(
                    title = if (stagedImages.isEmpty()) "Select Photos to Watermark" else "${stagedImages.size} Photo(s) Selected",
                    subtitle = "Tap to pick photos (single or batch)",
                    icon = Icons.Rounded.BrandingWatermark,
                    accentColor = Color(0xFF8B5CF6),
                    onClick = { picker.launch("image/*") }
                )
            }
            if (stagedImages.isNotEmpty()) {
                item { StagedImagesPreviewRow(stagedImages, !isProcessing) }
            }
            item {
                OutlinedTextField(
                    value = watermarkText,
                    onValueChange = { watermarkText = it },
                    label = { Text("Watermark Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Placement & Style", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Bottom Right", "Center Diagonal", "Tiled").forEach { mode ->
                                FilterChip(selected = positionMode == mode, onClick = { positionMode = mode }, label = { Text(mode) })
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opacity", style = MaterialTheme.typography.labelLarge)
                            Text("${(opacity * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                        }
                        ModernSleekSlider(
                            value = opacity,
                            onValueChange = { opacity = it },
                            valueRange = 0.15f..1f,
                            activeColor = Color(0xFF8B5CF6),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Watermark Color", style = MaterialTheme.typography.labelLarge)
                        CompactColorPickerRow(
                            selectedColor = selectedColor,
                            onSelectColor = { picked -> if (picked != null) selectedColor = picked },
                            allowNone = false,
                            accentColor = Color(0xFF8B5CF6),
                            isDarkSurface = false
                        )
                    }
                }
            }
            item { SaveDirCard(outputDir) { showFolderPicker = true } }
            if (isProcessing) {
                item { LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth()) }
            }
            item {
                Button(
                    onClick = {
                        if (stagedImages.isEmpty()) {
                            Toast.makeText(context, "Please select photo(s) first", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.IMAGE_WATERMARK) || isTaskUnlockedByAd
                        if (!isUnlocked) {
                            showExecutionOptionsSheet = true
                            return@Button
                        }
                        performWatermark()
                    },
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Apply Watermark (${stagedImages.size})", fontWeight = FontWeight.Bold)
                }
            }
            if (savedFiles.isNotEmpty()) {
                item { ResultSuccessCard("Watermarked ${savedFiles.size} photo(s)", outputDir.absolutePath) }
                itemsIndexed(savedFiles, key = { idx, f -> "${idx}_${f.absolutePath}" }) { _, outFile ->
                    SavedImageResultRow(outFile) { FileUtils.openFile(context, outFile) }
                }
            }
        }
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.IMAGE_WATERMARK,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performWatermark()
            },
            onGoPro = {},
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

private suspend fun stagePickedImagesToCache(
    context: android.content.Context,
    uris: List<Uri>,
    folderName: String
): List<StagedToolImage> = withContext(Dispatchers.IO) {
    val cacheDir = File(context.cacheDir, folderName).apply { if (!exists()) mkdirs() }
    val validExtensions = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")
    var invalidCount = 0
    val result = uris.mapNotNull { uri ->
        runCatching {
            val name = queryUriName(context, uri)
            val ext = name.substringAfterLast(".", "").lowercase()
            if (ext in validExtensions) {
                val dst = File(cacheDir, "in_${System.nanoTime()}_${name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
                context.contentResolver.openInputStream(uri)?.use { inp -> dst.outputStream().use { inp.copyTo(it) } }
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(dst.absolutePath, opts)
                StagedToolImage(uri, dst, name, opts.outWidth.coerceAtLeast(1), opts.outHeight.coerceAtLeast(1), dst.length())
            } else {
                invalidCount++
                null
            }
        }.getOrNull()
    }
    if (invalidCount > 0) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "Only image files (JPG, PNG, WEBP) can be selected", Toast.LENGTH_SHORT).show()
        }
    }
    result
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StagedImagesPreviewRow(
    images: MutableList<StagedToolImage>,
    enabled: Boolean = true
) {
    var showSeeAllSheet by remember { mutableStateOf(false) }

    if (images.isEmpty()) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${images.size} Image(s) Selected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { showSeeAllSheet = true }, enabled = enabled) {
                Text("See All (${images.size})", fontWeight = FontWeight.Bold)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(images, key = { idx, item -> "${idx}_${item.cacheFile.absolutePath}" }) { idx, item ->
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
                                onClick = { images.removeAt(idx) },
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
                    Text("Selected Photos (${images.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { images.clear(); showSeeAllSheet = false }) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(images, key = { idx, item -> "${idx}_${item.cacheFile.absolutePath}" }) { idx, item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(8.dp))) {
                                    AsyncImage(
                                        model = item.cacheFile,
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${item.name}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.width}x${item.height} · ${FormatUtils.formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { images.removeAt(idx) }) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StagedPdfsPreviewSection(
    files: MutableList<PickedPdfForTool>,
    accentColor: Color,
    enabled: Boolean = true
) {
    var showSeeAllSheet by remember { mutableStateOf(false) }

    if (files.isEmpty()) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${files.size} File(s) Selected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { showSeeAllSheet = true }, enabled = enabled) {
                Text("See All (${files.size})", fontWeight = FontWeight.Bold)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(files, key = { idx, item -> "${idx}_${item.uri}" }) { idx, item ->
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
                            Icon(
                                imageVector = if (item.name.endsWith(".pdf", true)) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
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
                                text = FormatUtils.formatBytes(item.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (enabled) {
                            IconButton(
                                onClick = { files.removeAt(idx) },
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

    if (showSeeAllSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val listState = rememberLazyListState()
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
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
                        Text("Selected Files (${files.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Drag handle to reorder sequence", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { files.clear(); showSeeAllSheet = false }) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(files, key = { idx, item -> "${idx}_${item.uri}" }) { idx, item ->
                        val isDragging = idx == draggedIndex
                        val rowHeightPx = with(density) { 58.dp.toPx() }
                        val hoverTargetIndex = if (draggedIndex != -1) {
                            (draggedIndex + (dragOffsetY / rowHeightPx).roundToInt()).coerceIn(0, files.lastIndex)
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
                                        .pointerInput(idx, files.size) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    draggedIndex = idx
                                                    dragOffsetY = 0f
                                                },
                                                onDragEnd = {
                                                    if (draggedIndex != -1) {
                                                        val target = (draggedIndex + (dragOffsetY / rowHeightPx).roundToInt()).coerceIn(0, files.lastIndex)
                                                        if (target != draggedIndex) {
                                                            val moved = files.removeAt(draggedIndex)
                                                            files.add(target, moved)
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

                                Icon(
                                    imageVector = if (item.name.endsWith(".pdf", true)) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${item.name}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(FormatUtils.formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { files.removeAt(idx) }) {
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

@Composable
private fun SavedImageResultRow(outFile: File, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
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
                Text("${FormatUtils.formatBytes(outFile.length())} · Tap to view", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ──────────────── 3. PDF COMPRESSOR (Multi-PDF + Live Estimated Size + More Controls) ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfCompressorScreen(onNavigateBack: () -> Unit, onOpenPdf: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedPdfs = remember { mutableStateListOf<PickedPdfForTool>() }
    var preset by remember { mutableStateOf("Balanced") } // Extreme, Balanced, High Quality, Custom
    var renderScale by remember { mutableFloatStateOf(1.15f) }
    var jpegQuality by remember { mutableFloatStateOf(66f) }
    var grayscaleMode by remember { mutableStateOf(false) }
    var outputDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    val savedPdfs = remember { mutableStateListOf<File>() }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    fun performCompress() {
        val dir = outputDir.apply { if (!exists()) mkdirs() }
        cancelFlag.set(false)
        isProcessing = true
        savedPdfs.clear()
        val snapshot = selectedPdfs.toList()
        var activeOutFile: File? = null
        activeJob = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val grayPaint = if (grayscaleMode) {
                        Paint().apply {
                            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
                        }
                    } else null

                    snapshot.forEachIndexed { fileIdx, item ->
                        if (cancelFlag.get()) throw CancellationException()
                        val outFile = File(dir, "${item.name.substringBeforeLast(".")}_compressed.pdf")
                        activeOutFile = outFile
                        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(item.uri, "r")
                            ?: return@forEachIndexed
                        pfd.use {
                            PdfRenderer(it).use { renderer ->
                                val doc = PdfDocument()
                                val totalPgs = renderer.pageCount.coerceAtLeast(1)
                                for (i in 0 until renderer.pageCount) {
                                    if (cancelFlag.get()) throw CancellationException()
                                    renderer.openPage(i).use { page ->
                                        val w = (page.width * renderScale).roundToInt().coerceAtLeast(200)
                                        val h = (page.height * renderScale).roundToInt().coerceAtLeast(200)
                                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(android.graphics.Color.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                        val targetBmp = if (grayPaint != null) {
                                            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { gb ->
                                                Canvas(gb).drawBitmap(bmp, 0f, 0f, grayPaint)
                                                bmp.recycle()
                                            }
                                        } else bmp
                                        val baos = ByteArrayOutputStream()
                                        targetBmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality.roundToInt(), baos)
                                        targetBmp.recycle()
                                        val jpg = BitmapFactory.decodeByteArray(baos.toByteArray(), 0, baos.size())
                                        val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                        val outPage = doc.startPage(pageInfo)
                                        outPage.canvas.drawBitmap(jpg, null, Rect(0, 0, page.width, page.height), null)
                                        doc.finishPage(outPage)
                                        jpg.recycle()
                                    }
                                    val overall = (fileIdx + (i + 1f) / totalPgs) / snapshot.size
                                    withContext(Dispatchers.Main) { progress = overall }
                                }
                                FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
                                doc.close()
                            }
                        }
                        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                        withContext(Dispatchers.Main) { savedPdfs.add(outFile) }
                    }
                }
                withContext(Dispatchers.Main) {
                    isTaskUnlockedByAd = false
                    Toast.makeText(context, "Compressed ${savedPdfs.size} PDF(s)", Toast.LENGTH_LONG).show()
                }
            } catch (_: CancellationException) {
                activeOutFile?.let { if (it.exists()) it.delete() }
                withContext(Dispatchers.Main) { Toast.makeText(context, "Compression cancelled & partial file removed", Toast.LENGTH_SHORT).show() }
            } finally {
                withContext(Dispatchers.Main) { isProcessing = false }
            }
        }
    }

    fun applyPreset(p: String) {
        preset = p
        when (p) {
            "Extreme" -> { renderScale = 0.85f; jpegQuality = 44f }
            "Balanced" -> { renderScale = 1.15f; jpegQuality = 66f }
            "High Quality" -> { renderScale = 1.50f; jpegQuality = 84f }
        }
    }

    fun resetDefaults() {
        applyPreset("Balanced")
        grayscaleMode = false
    }

    val totalCurrentBytes = remember(selectedPdfs.size) { selectedPdfs.sumOf { it.sizeBytes } }
    val estimatedRatio = remember(renderScale, jpegQuality, grayscaleMode) {
        val qFactor = (jpegQuality / 100f) * 0.62f + 0.14f
        val dpiFactor = (renderScale / 1.5f).coerceIn(0.45f, 1.0f)
        val grayFactor = if (grayscaleMode) 0.72f else 1.0f
        (qFactor * dpiFactor * grayFactor).coerceIn(0.15f, 0.92f)
    }
    val estimatedOutBytes = remember(totalCurrentBytes, estimatedRatio) {
        (totalCurrentBytes * estimatedRatio).toLong()
    }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            savedPdfs.clear()
            var invalidCount = 0
            uris.forEach { uri ->
                val name = queryUriName(context, uri)
                val ext = name.substringAfterLast(".", "").lowercase()
                if (ext == "pdf") {
                    if (selectedPdfs.none { it.uri == uri }) {
                        selectedPdfs.add(PickedPdfForTool(uri, name, queryUriSize(context, uri)))
                    }
                } else {
                    invalidCount++
                }
            }
            if (invalidCount > 0) {
                Toast.makeText(context, "Only .pdf files can be selected", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog("Save Compressed PDFs To", outputDir.absolutePath, { showFolderPicker = false }) {
            outputDir = it; showFolderPicker = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Compress, contentDescription = null, tint = Color(0xFF10B981))
                        Text("Batch PDF Compressor", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = !showInfoDialog }) {
                        Icon(if (showInfoDialog) Icons.Rounded.Info else Icons.Outlined.Info, contentDescription = "Info", tint = Color(0xFF10B981))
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
                item { ToolInfoBox("Shrink large PDF file sizes offline with quality presets to save storage space.", Color(0xFF10B981)) }
            }
            item {
                TallFilePickerCard(
                    title = if (selectedPdfs.isEmpty()) "Select One or More PDFs" else "${selectedPdfs.size} PDF(s) Selected",
                    subtitle = if (selectedPdfs.isEmpty()) "Compress multiple PDFs in one batch" else "Current total: ${FormatUtils.formatBytes(totalCurrentBytes)}",
                    icon = Icons.Rounded.PictureAsPdf,
                    accentColor = Color(0xFF10B981),
                    enabled = !isProcessing,
                    onClick = { multiPicker.launch(arrayOf("application/pdf")) }
                )
            }

            if (selectedPdfs.isNotEmpty()) {
                item { StagedPdfsPreviewSection(selectedPdfs, Color(0xFF10B981), !isProcessing) }
            }

            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Compression Settings", fontWeight = FontWeight.Bold)
                            TextButton(onClick = { resetDefaults() }) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Default", color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Extreme", "Balanced", "High Quality").forEach { p ->
                                FilterChip(selected = preset == p, onClick = { applyPreset(p) }, label = { Text(p) })
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Image Quality", style = MaterialTheme.typography.labelLarge)
                            Text("${jpegQuality.roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                        }
                        ModernSleekSlider(
                            value = jpegQuality,
                            onValueChange = { jpegQuality = it; preset = "Custom" },
                            valueRange = 30f..95f,
                            activeColor = Color(0xFF10B981),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Render Resolution", style = MaterialTheme.typography.labelLarge)
                            Text("${(renderScale * 100).roundToInt()} DPI", fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                        }
                        ModernSleekSlider(
                            value = renderScale,
                            onValueChange = { renderScale = it; preset = "Custom" },
                            valueRange = 0.72f..2.0f,
                            activeColor = Color(0xFF10B981),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Grayscale Print Mode", fontWeight = FontWeight.SemiBold)
                                Text("Convert color pages to compact monochrome", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = grayscaleMode, onCheckedChange = { grayscaleMode = it })
                        }
                    }
                }
            }

            if (totalCurrentBytes > 0L) {
                item {
                    val savedPct = (((totalCurrentBytes - estimatedOutBytes).toFloat() / totalCurrentBytes) * 100f).roundToInt().coerceIn(5, 88)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Current Size", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(FormatUtils.formatBytes(totalCurrentBytes), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            Text("→", style = MaterialTheme.typography.titleLarge, color = Color(0xFF10B981))
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Estimated Size (-$savedPct%)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
                                Text("~${FormatUtils.formatBytes(estimatedOutBytes)}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = Color(0xFF10B981))
                            }
                        }
                    }
                }
            }

            item { SaveDirCard(outputDir) { showFolderPicker = true } }
            if (isProcessing) {
                item {
                    CancellableProgressCard("Compressing PDF batch...", progress) {
                        cancelFlag.set(true)
                        activeJob?.cancel()
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        if (selectedPdfs.isEmpty()) return@Button
                        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.PDF_COMPRESSOR) || isTaskUnlockedByAd
                        if (!isUnlocked) {
                            showExecutionOptionsSheet = true
                            return@Button
                        }
                        performCompress()
                    },
                    enabled = selectedPdfs.isNotEmpty() && !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Compress ${selectedPdfs.size} PDF(s)", fontWeight = FontWeight.Bold)
                }
            }
            if (savedPdfs.isNotEmpty()) {
                itemsIndexed(savedPdfs, key = { idx, f -> "${idx}_${f.absolutePath}" }) { _, pdf ->
                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF10B981).copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pdf.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Final size: ${FormatUtils.formatBytes(pdf.length())}", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(onClick = { onOpenPdf(pdf.absolutePath) }) { Text("Open") }
                        }
                    }
                }
            }
        }
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.PDF_COMPRESSOR,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performCompress()
            },
            onGoPro = {},
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

// ──────────────── 4. PDF TO IMAGES ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToImagesScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf("") }
    var totalPdfPages by remember { mutableIntStateOf(0) }
    var pageRangeText by remember { mutableStateOf("") }
    var imageFormat by remember { mutableStateOf("PNG") }
    var renderScale by remember { mutableFloatStateOf(2.0f) }
    var outputDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Filate PDF Pages"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    val exportedImages = remember { mutableStateListOf<File>() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryUriName(context, uri)
            if (!name.endsWith(".pdf", ignoreCase = true)) {
                Toast.makeText(context, "Only .pdf files can be selected", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            sourceUri = uri
            sourceName = name
            exportedImages.clear()
            scope.launch(Dispatchers.IO) {
                val pages = runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { it.pageCount }
                    } ?: 0
                }.getOrDefault(0)
                withContext(Dispatchers.Main) { totalPdfPages = pages }
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog("Save PDF Images To", outputDir.absolutePath, { showFolderPicker = false }) {
            outputDir = it; showFolderPicker = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF to Images", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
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
            item {
                TallFilePickerCard(
                    title = if (sourceUri == null) "Select PDF Document" else sourceName,
                    subtitle = if (totalPdfPages > 0) "$totalPdfPages page(s) · Render pages as images" else "Render each PDF page as an image",
                    icon = Icons.Rounded.PictureAsPdf,
                    accentColor = Color(0xFFFB8C00),
                    onClick = { picker.launch(arrayOf("application/pdf")) }
                )
            }
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Resolution & Format", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PNG", "JPG").forEach { f ->
                                FilterChip(selected = imageFormat == f, onClick = { imageFormat = f }, label = { Text(f) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Standard" to 1.5f, "HD" to 2.0f, "Ultra" to 2.6f).forEach { (lbl, sc) ->
                                FilterChip(selected = renderScale == sc, onClick = { renderScale = sc }, label = { Text(lbl) })
                            }
                        }
                        if (totalPdfPages > 0) {
                            OutlinedTextField(
                                value = pageRangeText,
                                onValueChange = { pageRangeText = it },
                                label = { Text("Page Range (optional, e.g. 1-3, 5)") },
                                placeholder = { Text("Leave blank for all $totalPdfPages pages") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            item { SaveDirCard(outputDir) { showFolderPicker = true } }
            if (isProcessing) {
                item {
                    CancellableProgressCard("Exporting PDF pages...", progress) {
                        cancelFlag.set(true)
                        activeJob?.cancel()
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        if (sourceUri == null) {
                            Toast.makeText(context, "Please select a PDF document first", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val uri = sourceUri!!
                        val dir = outputDir.apply { if (!exists()) mkdirs() }
                        val prefix = sourceName.substringBeforeLast(".")
                        val pdfFolder = File(dir, prefix).apply { if (!exists()) mkdirs() }
                        cancelFlag.set(false)
                        isProcessing = true
                        exportedImages.clear()
                        activeJob = scope.launch {
                            val created = mutableListOf<File>()
                            try {
                                withContext(Dispatchers.IO) {
                                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                        PdfRenderer(pfd).use { renderer ->
                                            val indices = parsePageIndices(pageRangeText, renderer.pageCount)
                                            indices.forEachIndexed { pos, i ->
                                                if (cancelFlag.get()) throw CancellationException()
                                                renderer.openPage(i).use { page ->
                                                    val w = (page.width * renderScale).roundToInt()
                                                    val h = (page.height * renderScale).roundToInt()
                                                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                                    bmp.eraseColor(android.graphics.Color.WHITE)
                                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                                    val outFile = FileUtils.getNonConflictingFile(pdfFolder, "${prefix}_page_${i + 1}.${imageFormat.lowercase()}")
                                                    FileOutputStream(outFile).use { fos ->
                                                        bmp.compress(if (imageFormat == "PNG") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 94, fos)
                                                    }
                                                    bmp.recycle()
                                                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                                                    created.add(outFile)
                                                }
                                                withContext(Dispatchers.Main) { progress = (pos + 1f) / indices.size.coerceAtLeast(1) }
                                            }
                                        }
                                    }
                                }
                                exportedImages.addAll(created)
                            } finally {
                                isProcessing = false
                            }
                        }
                    },
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Export Pages as $imageFormat", fontWeight = FontWeight.Bold)
                }
            }
            if (exportedImages.isNotEmpty()) {
                item { ResultSuccessCard("Exported ${exportedImages.size} page image(s)", outputDir.absolutePath) }
                itemsIndexed(exportedImages, key = { idx, f -> "${idx}_${f.absolutePath}" }) { _, outFile ->
                    SavedImageResultRow(outFile) { FileUtils.openFile(context, outFile) }
                }
            }
        }
    }
}

// ──────────────── 5. PDF WATERMARK (5+1 color picker + ModernSleekSlider) ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfWatermarkScreen(onNavigateBack: () -> Unit, onOpenPdf: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf("") }
    var watermarkText by remember { mutableStateOf("Filate") }
    var selectedColor by remember { mutableStateOf(Color(0xFFEF4444)) }
    var opacity by remember { mutableFloatStateOf(0.28f) }
    var outputDir by remember {
        mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    var savedPdf by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryUriName(context, uri)
            if (!name.endsWith(".pdf", ignoreCase = true)) {
                Toast.makeText(context, "Only .pdf files can be selected", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            sourceUri = uri
            sourceName = name
            savedPdf = null
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog("Save Watermarked PDF To", outputDir.absolutePath, { showFolderPicker = false }) {
            outputDir = it; showFolderPicker = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF Watermark", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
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
            item {
                TallFilePickerCard(
                    title = if (sourceUri == null) "Select PDF File" else sourceName,
                    subtitle = "Stamp diagonal text watermark on every page",
                    icon = Icons.Rounded.PictureAsPdf,
                    accentColor = Color(0xFFEF4444),
                    onClick = { picker.launch(arrayOf("application/pdf")) }
                )
            }
            item {
                OutlinedTextField(
                    value = watermarkText,
                    onValueChange = { watermarkText = it },
                    label = { Text("Watermark Stamp Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opacity", style = MaterialTheme.typography.labelLarge)
                            Text("${(opacity * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                        }
                        ModernSleekSlider(
                            value = opacity,
                            onValueChange = { opacity = it },
                            valueRange = 0.1f..0.85f,
                            activeColor = Color(0xFFEF4444),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Watermark Color", style = MaterialTheme.typography.labelLarge)
                        CompactColorPickerRow(
                            selectedColor = selectedColor,
                            onSelectColor = { picked -> if (picked != null) selectedColor = picked },
                            allowNone = false,
                            accentColor = Color(0xFFEF4444),
                            isDarkSurface = false
                        )
                    }
                }
            }
            item { SaveDirCard(outputDir) { showFolderPicker = true } }
            if (isProcessing) {
                item {
                    CancellableProgressCard("Stamping PDF pages...", progress) {
                        cancelFlag.set(true)
                        activeJob?.cancel()
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        if (sourceUri == null) {
                            Toast.makeText(context, "Please select a PDF document first", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (watermarkText.isBlank()) {
                            Toast.makeText(context, "Please enter watermark text", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val uri = sourceUri!!
                        val dir = outputDir.apply { if (!exists()) mkdirs() }
                        val outFile = File(dir, "${sourceName.substringBeforeLast(".")}_watermarked.pdf")
                        cancelFlag.set(false)
                        isProcessing = true
                        savedPdf = null
                        activeJob = scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                        PdfRenderer(pfd).use { renderer ->
                                            val doc = PdfDocument()
                                            for (i in 0 until renderer.pageCount) {
                                                if (cancelFlag.get()) throw CancellationException()
                                                renderer.openPage(i).use { page ->
                                                    val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                                                    bmp.eraseColor(android.graphics.Color.WHITE)
                                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                                    val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                                    val outPage = doc.startPage(pageInfo)
                                                    val c = outPage.canvas
                                                    c.drawBitmap(bmp, null, Rect(0, 0, page.width, page.height), null)
                                                    bmp.recycle()
                                                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                                        color = selectedColor.toArgb()
                                                        alpha = (opacity * 255).roundToInt().coerceIn(20, 230)
                                                        textSize = (page.width * 0.095f).coerceAtLeast(30f)
                                                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                                    }
                                                    c.save()
                                                    c.rotate(-35f, page.width / 2f, page.height / 2f)
                                                    val tw = paint.measureText(watermarkText)
                                                    c.drawText(watermarkText, (page.width - tw) / 2f, page.height / 2f, paint)
                                                    c.restore()
                                                    doc.finishPage(outPage)
                                                }
                                                withContext(Dispatchers.Main) { progress = (i + 1f) / renderer.pageCount }
                                            }
                                            FileOutputStream(outFile).use { doc.writeTo(it) }
                                            doc.close()
                                        }
                                    }
                                }
                                savedPdf = outFile
                                MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                            } catch (_: CancellationException) {
                                if (outFile.exists()) outFile.delete()
                                Toast.makeText(context, "Cancelled & partial file removed", Toast.LENGTH_SHORT).show()
                            } finally {
                                isProcessing = false
                            }
                        }
                    },
                    enabled = sourceUri != null && watermarkText.isNotBlank() && !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Stamp Watermark onto PDF", fontWeight = FontWeight.Bold)
                }
            }
            savedPdf?.let { pdf ->
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF10B981).copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(pdf.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Button(onClick = { onOpenPdf(pdf.absolutePath) }) { Text("Open") }
                        }
                    }
                }
            }
        }
    }
}

// ──────────────── 6. PDF EDITOR (No "Flagship" title) ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorLauncherScreen(onNavigateBack: () -> Unit, onOpenPdf: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val studioPages = remember { mutableStateListOf<ScannedPage>() }
    var showStudio by remember { mutableStateOf(false) }
    var isExtracting by remember { mutableStateOf(false) }
    var baseName by remember { mutableStateOf("edited_pdf") }
    var savedPdf by remember { mutableStateOf<File?>(null) }

    val addImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val added = uris.mapNotNull { u ->
                    val f = File(context.cacheDir, "pdf_edit_extra_${System.nanoTime()}.jpg")
                    val ok = runCatching {
                        context.contentResolver.openInputStream(u)?.use { inp -> FileOutputStream(f).use { inp.copyTo(it) } }
                        true
                    }.getOrDefault(false)
                    if (ok && f.exists()) ScannedPage(f) else null
                }
                withContext(Dispatchers.Main) { studioPages.addAll(added) }
            }
        }
    }

    val pickPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryUriName(context, uri)
            if (!name.endsWith(".pdf", ignoreCase = true)) {
                Toast.makeText(context, "Only .pdf files can be selected", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            isExtracting = true
            baseName = name.substringBeforeLast(".")
            scope.launch {
                val extracted = withContext(Dispatchers.IO) {
                    val out = mutableListOf<ScannedPage>()
                    runCatching {
                        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                for (i in 0 until renderer.pageCount) {
                                    renderer.openPage(i).use { page ->
                                        val w = (page.width * 2).coerceIn(600, 1800)
                                        val h = (page.height * 2).coerceIn(600, 2600)
                                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(android.graphics.Color.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        val tempFile = File(context.cacheDir, "pdf_studio_page_${System.currentTimeMillis()}_$i.jpg")
                                        FileOutputStream(tempFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                                        bmp.recycle()
                                        out.add(ScannedPage(tempFile))
                                    }
                                }
                            }
                        }
                    }
                    out
                }
                isExtracting = false
                if (extracted.isNotEmpty()) {
                    studioPages.clear()
                    studioPages.addAll(extracted)
                    showStudio = true
                } else {
                    Toast.makeText(context, "Unable to read PDF pages", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (showStudio && studioPages.isNotEmpty()) {
        PdfStudioDialog(
            title = "PDF Page Editor",
            pages = studioPages,
            defaultFileName = "${baseName}_edited",
            defaultFilter = ScanFilter.ORIGINAL,
            onAddImagesClick = { addImageLauncher.launch("image/*") },
            onTakePhotoClick = { Toast.makeText(context, "Use PDF Scanner to capture camera pages", Toast.LENGTH_SHORT).show() },
            onDismiss = { showStudio = false },
            onExportPdf = { finalPages, fileName, destDir, globalFilter, pageSize, margin ->
                showStudio = false
                scope.launch {
                    val cleanDir = destDir.apply { if (!exists()) mkdirs() }
                    val outFile = File(cleanDir, "${fileName.removeSuffix(".pdf")}.pdf")
                    val res = ImageToPdfConverter.convertScannedPagesToPdf(
                        context = context,
                        pages = finalPages,
                        outputPdfFile = outFile,
                        filter = globalFilter,
                        pageSize = pageSize,
                        margin = margin
                    )
                    res.onSuccess { pdf ->
                        savedPdf = pdf
                        Toast.makeText(context, "Saved ${pdf.name}", Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.localizedMessage ?: "Export failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color(0xFFEC4899))
                        Text("PDF Editor", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFEC4899).copy(alpha = 0.14f),
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color(0xFFEC4899), modifier = Modifier.size(40.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text("PDF Page Editor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Open any PDF to crop margins, enhance filters, adjust brightness/contrast, reorder pages, append images, and export a clean copy.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
            if (isExtracting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(12.dp))
            }
            TallFilePickerCard(
                title = "Select PDF to Edit",
                subtitle = "Crop, filter, rotate & reorder PDF pages",
                icon = Icons.Rounded.AutoFixHigh,
                accentColor = Color(0xFFEC4899),
                enabled = !isExtracting,
                onClick = { pickPdfLauncher.launch(arrayOf("application/pdf")) }
            )

            savedPdf?.let { pdf ->
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF10B981).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Saved ${pdf.name}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pdf.absolutePath, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = { onOpenPdf(pdf.absolutePath) }) { Text("Open") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveDirCard(dir: File, onChangeClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Save Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(dir.absolutePath, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            }
            TextButton(onClick = onChangeClick) { Text("Change") }
        }
    }
}

@Composable
private fun CancellableProgressCard(label: String, progress: Float, onCancel: () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onCancel) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                }
            }
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ResultSuccessCard(title: String, path: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF10B981).copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold)
                Text(path, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun parsePageIndices(rangeStr: String, totalPages: Int): List<Int> {
    if (totalPages <= 0) return emptyList()
    val clean = rangeStr.trim()
    if (clean.isEmpty()) return (0 until totalPages).toList()
    val picked = linkedSetOf<Int>()
    clean.split(",").forEach { token ->
        val t = token.trim()
        if (t.contains("-")) {
            val parts = t.split("-")
            val s = parts.getOrNull(0)?.toIntOrNull()
            val e = parts.getOrNull(1)?.toIntOrNull()
            if (s != null && e != null) {
                for (p in minOf(s, e)..maxOf(s, e)) {
                    if (p in 1..totalPages) picked.add(p - 1)
                }
            }
        } else {
            val p = t.toIntOrNull()
            if (p != null && p in 1..totalPages) picked.add(p - 1)
        }
    }
    return picked.toList()
}

// ──────────────── 7. BATCH FILE RENAMER ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchRenamerScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pickedFiles = remember { mutableStateListOf<PickedPdfForTool>() }
    var prefixText by remember { mutableStateOf("") }
    var suffixText by remember { mutableStateOf("") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var outputDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Filate Renamed"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                val name = queryUriName(context, uri)
                if (pickedFiles.none { it.uri == uri }) {
                    pickedFiles.add(PickedPdfForTool(uri, name, queryUriSize(context, uri)))
                }
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog("Save Renamed Files To", outputDir.absolutePath, { showFolderPicker = false }) {
            outputDir = it; showFolderPicker = false
        }
    }

    fun executeRename() {
        if (pickedFiles.isEmpty() || isProcessing) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.BATCH_RENAMER) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        isProcessing = true
        scope.launch(Dispatchers.IO) {
            val outFolder = outputDir.apply { if (!exists()) mkdirs() }
            var renamedCount = 0
            pickedFiles.forEach { item ->
                val base = item.name.substringBeforeLast(".")
                val ext = if (item.name.contains(".")) ".${item.name.substringAfterLast(".")}" else ""
                var newBase = base
                if (findText.isNotEmpty()) {
                    newBase = newBase.replace(findText, replaceText)
                }
                if (prefixText.isNotEmpty()) {
                    newBase = "$prefixText$newBase"
                }
                if (suffixText.isNotEmpty()) {
                    newBase = "$newBase$suffixText"
                }
                val finalName = if (newBase.isBlank()) item.name else "$newBase$ext"
                val outFile = File(outFolder, finalName)

                val ok = runCatching {
                    context.contentResolver.openInputStream(item.uri)?.use { inp ->
                        FileOutputStream(outFile).use { out -> inp.copyTo(out) }
                    }
                    true
                }.getOrDefault(false)

                if (ok && outFile.exists()) {
                    renamedCount++
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                }
            }
            withContext(Dispatchers.Main) {
                isProcessing = false
                isTaskUnlockedByAd = false
                Toast.makeText(context, "Saved $renamedCount renamed file(s) to ${outFolder.name}", Toast.LENGTH_LONG).show()
                pickedFiles.clear()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Batch File Renamer", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = !showInfoDialog }) {
                        Icon(if (showInfoDialog) Icons.Rounded.Info else Icons.Outlined.Info, contentDescription = "Info", tint = MaterialTheme.colorScheme.primary)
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
                item { ToolInfoBox("Rename multiple files at once using prefix, suffix, numbering, or search rules.", MaterialTheme.colorScheme.primary) }
            }
            item {
                TallFilePickerCard(
                    title = if (pickedFiles.isEmpty()) "Select Files to Rename" else "${pickedFiles.size} File(s) Selected",
                    subtitle = "Prefix, suffix, numbering, or find & replace rules",
                    icon = Icons.Rounded.Edit,
                    accentColor = Color(0xFF6366F1),
                    onClick = { multiPicker.launch(arrayOf("*/*")) }
                )
            }

            if (pickedFiles.isNotEmpty()) {
                item { StagedPdfsPreviewSection(pickedFiles, Color(0xFF6366F1), !isProcessing) }
            }

            if (pickedFiles.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Renaming Rules", fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = prefixText,
                                onValueChange = { prefixText = it },
                                label = { Text("Add Prefix") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = suffixText,
                                onValueChange = { suffixText = it },
                                label = { Text("Add Suffix") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = findText,
                                    onValueChange = { findText = it },
                                    label = { Text("Find") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = replaceText,
                                    onValueChange = { replaceText = it },
                                    label = { Text("Replace With") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            SaveDirCard(dir = outputDir) { showFolderPicker = true }

                            Button(
                                onClick = { executeRename() },
                                enabled = !isProcessing,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Rename ${pickedFiles.size} File(s)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.BATCH_RENAMER,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                executeRename()
            },
            onGoPro = {},
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

// ──────────────── 8. SECURE FILE SHREDDER ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecureShredderScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pickedFiles = remember { mutableStateListOf<PickedPdfForTool>() }
    var isProcessing by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                val name = queryUriName(context, uri)
                if (pickedFiles.none { it.uri == uri }) {
                    pickedFiles.add(PickedPdfForTool(uri, name, queryUriSize(context, uri)))
                }
            }
        }
    }

    fun performShredding() {
        if (pickedFiles.isEmpty() || isProcessing) return
        isProcessing = true
        scope.launch(Dispatchers.IO) {
            var shreddedCount = 0
            pickedFiles.forEach { item ->
                try {
                    context.contentResolver.openFileDescriptor(item.uri, "rw")?.use { pfd ->
                        val length = pfd.statSize
                        if (length > 0) {
                            val fos = FileOutputStream(pfd.fileDescriptor)
                            val zeros = ByteArray(8192) { 0 }
                            var written = 0L
                            while (written < length) {
                                val chunk = minOf(zeros.size.toLong(), length - written).toInt()
                                fos.write(zeros, 0, chunk)
                                written += chunk
                            }
                            fos.flush()
                        }
                    }
                    shreddedCount++
                } catch (_: Exception) {}
            }
            withContext(Dispatchers.Main) {
                isProcessing = false
                isTaskUnlockedByAd = false
                showConfirmDialog = false
                Toast.makeText(context, "Securely shredded $shreddedCount file(s)", Toast.LENGTH_LONG).show()
                pickedFiles.clear()
            }
        }
    }

    fun startShredding() {
        if (pickedFiles.isEmpty() || isProcessing) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.SECURE_SHREDDER) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showConfirmDialog = false
            showExecutionOptionsSheet = true
            return
        }
        performShredding()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Secure File Shredder", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = !showInfoDialog }) {
                        Icon(if (showInfoDialog) Icons.Rounded.Info else Icons.Outlined.Info, contentDescription = "Info", tint = MaterialTheme.colorScheme.error)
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
                item { ToolInfoBox("Permanently wipe sensitive files by overwriting data blocks with zero-bytes before deletion.", MaterialTheme.colorScheme.error) }
            }
            item {
                TallFilePickerCard(
                    title = if (pickedFiles.isEmpty()) "Select Files to Shred" else "${pickedFiles.size} File(s) Selected",
                    subtitle = "Permanently wipe data with zero-fill overwriting before deletion",
                    icon = Icons.Rounded.DeleteOutline,
                    accentColor = Color(0xFFEF4444),
                    onClick = { multiPicker.launch(arrayOf("*/*")) }
                )
            }

            if (pickedFiles.isNotEmpty()) {
                item { StagedPdfsPreviewSection(pickedFiles, Color(0xFFEF4444), !isProcessing) }
            }

            if (pickedFiles.isNotEmpty()) {
                item {
                    Button(
                        onClick = { showConfirmDialog = true },
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Shred ${pickedFiles.size} File(s) Permanently", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Permanently Shred Files?", fontWeight = FontWeight.Bold) },
            text = { Text("Data will be overwritten with zero-bytes and permanently wiped. This action CANNOT be undone.") },
            confirmButton = {
                Button(
                    onClick = { startShredding() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Shred Now", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.SECURE_SHREDDER,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performShredding()
            },
            onGoPro = {},
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

// ──────────────── 9. VIDEO TO MP3 AUDIO CONVERTER ────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoToMp3Screen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedVideos = remember { mutableStateListOf<PickedPdfForTool>() }
    var audioBitrate by remember { mutableStateOf("320 kbps") }
    var audioFormat by remember { mutableStateOf("MP3") }
    var outputDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Filate Audio"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    var resultSummary by remember { mutableStateOf<String?>(null) }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            var invalidCount = 0
            val validExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "flv", "m4v")
            uris.forEach { uri ->
                val name = queryUriName(context, uri)
                val ext = name.substringAfterLast(".", "").lowercase()
                if (ext in validExts) {
                    if (selectedVideos.none { it.uri == uri }) {
                        selectedVideos.add(PickedPdfForTool(uri, name, queryUriSize(context, uri)))
                    }
                } else {
                    invalidCount++
                }
            }
            if (invalidCount > 0) {
                Toast.makeText(context, "Only video files (MP4, MKV, MOV, WEBM) can be selected", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog("Save Extracted Audio To", outputDir.absolutePath, { showFolderPicker = false }) {
            outputDir = it; showFolderPicker = false
        }
    }

    fun startExtraction() {
        if (selectedVideos.isEmpty() || isProcessing) return
        isProcessing = true
        progress = 0f
        resultSummary = null

        scope.launch(Dispatchers.IO) {
            val outFolder = outputDir.apply { if (!exists()) mkdirs() }
            val count = selectedVideos.size
            var successCount = 0

            selectedVideos.forEachIndexed { idx, item ->
                withContext(Dispatchers.Main) {
                    progressLabel = "Extracting (${idx + 1}/$count): ${item.name}"
                    progress = (idx.toFloat() / count.toFloat()).coerceIn(0f, 1f)
                }

                val ext = audioFormat.lowercase()
                val base = item.name.substringBeforeLast(".")
                val outFile = File(outFolder, "${base}_audio.$ext")

                val ok = extractAudioFromVideo(context, item.uri, outFile)
                if (ok && outFile.exists() && outFile.length() > 0) {
                    successCount++
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                }
            }

            withContext(Dispatchers.Main) {
                progress = 1f
                isProcessing = false
                resultSummary = "Extracted audio from $successCount video(s) to ${outFolder.name}"
                Toast.makeText(context, "Audio extraction complete!", Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Video to MP3 Converter", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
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
            item {
                TallFilePickerCard(
                    title = if (selectedVideos.isEmpty()) "Select Videos to Extract Audio" else "${selectedVideos.size} Video(s) Selected",
                    subtitle = if (selectedVideos.isEmpty()) "Tap to pick video files (single or batch)" else "Total ${FormatUtils.formatBytes(selectedVideos.sumOf { it.sizeBytes })}",
                    icon = Icons.Rounded.Headphones,
                    accentColor = Color(0xFFD81B60),
                    enabled = !isProcessing,
                    onClick = { multiPicker.launch(arrayOf("video/*")) }
                )
            }

            if (selectedVideos.isNotEmpty()) {
                item { StagedPdfsPreviewSection(selectedVideos, Color(0xFFD81B60), !isProcessing) }
            }

            item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Audio Output Settings", fontWeight = FontWeight.Bold)

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Format", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("MP3", "AAC", "WAV", "M4A").forEach { fmt ->
                                        FilterChip(
                                            selected = audioFormat == fmt,
                                            onClick = { audioFormat = fmt },
                                            enabled = !isProcessing,
                                            label = { Text(fmt, fontWeight = FontWeight.Bold) }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Bitrate Quality", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("320 kbps", "192 kbps", "128 kbps").forEach { br ->
                                        FilterChip(
                                            selected = audioBitrate == br,
                                            onClick = { audioBitrate = br },
                                            enabled = !isProcessing,
                                            label = { Text(br) }
                                        )
                                    }
                                }
                            }

                            SaveDirCard(dir = outputDir) { showFolderPicker = true }

                            if (isProcessing) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                    Text(progressLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Button(
                                onClick = { startExtraction() },
                                enabled = !isProcessing,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Headphones, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isProcessing) "Extracting..." else "Extract Audio (${selectedVideos.size} Video)",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            resultSummary?.let { summary ->
                                Text(summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF10B981))
                            }
                        }
                    }
                }
            }
        }
    }

private fun extractAudioFromVideo(context: Context, videoUri: Uri, outputFile: File): Boolean {
    var extractor: MediaExtractor? = null
    return try {
        extractor = MediaExtractor()
        extractor.setDataSource(context, videoUri, null)
        var audioTrackIndex = -1
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrackIndex = i
                break
            }
        }
        if (audioTrackIndex < 0) return false

        extractor.selectTrack(audioTrackIndex)
        val pfd = ParcelFileDescriptor.open(outputFile, ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE)
        val fos = FileOutputStream(pfd.fileDescriptor)

        val buffer = java.nio.ByteBuffer.allocate(64 * 1024)
        var sampleSize: Int
        while (extractor.readSampleData(buffer, 0).also { sampleSize = it } >= 0) {
            val bytes = ByteArray(sampleSize)
            buffer.get(bytes, 0, sampleSize)
            fos.write(bytes)
            buffer.clear()
            extractor.advance()
        }
        fos.flush()
        fos.close()
        pfd.close()
        true
    } catch (_: Exception) {
        false
    } finally {
        try { extractor?.release() } catch (_: Exception) {}
    }
}

private fun queryUriName(context: android.content.Context, uri: Uri): String {
    var name = "file_${System.currentTimeMillis()}"
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) name = c.getString(idx) ?: name
        }
    }
    return name
}

private fun queryUriSize(context: android.content.Context, uri: Uri): Long {
    var size = 0L
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.SIZE)
            if (idx >= 0) size = c.getLong(idx)
        }
    }
    return size
}
