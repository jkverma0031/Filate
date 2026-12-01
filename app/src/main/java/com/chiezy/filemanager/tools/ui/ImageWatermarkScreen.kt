package com.chiezy.filemanager.tools.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.asImageBitmap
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

private data class WatermarkImageItem(
    val uri: Uri,
    val cacheFile: File,
    val name: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageWatermarkScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val stagedImages = remember { mutableStateListOf<WatermarkImageItem>() }
    val watermarkedOutputs = remember { mutableStateListOf<File>() }

    var watermarkType by remember { mutableStateOf("Text") } // "Text" vs "Logo Image"
    var watermarkText by remember { mutableStateOf("© Filate Watermark") }
    var fontSizeRatio by remember { mutableFloatStateOf(0.05f) }
    var isBold by remember { mutableStateOf(true) }
    var addShadow by remember { mutableStateOf(true) }
    var textSelectedColor by remember { mutableStateOf(FIVE_MAIN_COLORS.first()) }

    var logoFile by remember { mutableStateOf<File?>(null) }
    var logoScaleRatio by remember { mutableFloatStateOf(0.25f) }

    var placementMode by remember { mutableStateOf("Anchor Grid") } // "Anchor Grid", "Center Diagonal", "Tiled Pattern"
    var selectedAnchorIndex by remember { mutableStateOf(8) } // Default: Bottom Right (8)
    var opacity by remember { mutableFloatStateOf(0.70f) }
    var rotationAngle by remember { mutableFloatStateOf(0f) }
    var tileDensity by remember { mutableFloatStateOf(1.0f) }

    var destDir by remember {
        mutableStateOf(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Filate Watermarked"))
    }
    var showFolderPicker by remember { mutableStateOf(false) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressLabel by remember { mutableStateOf("") }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val prefs = remember { ThemePreferences.getInstance(context) }
    val subscriptionState by prefs.subscriptionStateFlow.collectAsStateWithLifecycle(initialValue = SubscriptionState())
    var isTaskUnlockedByAd by remember { mutableStateOf(false) }
    var showExecutionOptionsSheet by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            watermarkedOutputs.clear()
            scope.launch(Dispatchers.IO) {
                val cacheDir = File(context.cacheDir, "wm_in").apply { if (!exists()) mkdirs() }
                val validExts = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")
                val added = uris.mapNotNull { uri ->
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: "photo_${System.currentTimeMillis()}.jpg"
                        val ext = name.substringAfterLast(".", "").lowercase()
                        if (ext in validExts) {
                            val dst = File(cacheDir, "in_${System.nanoTime()}_${name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
                            context.contentResolver.openInputStream(uri)?.use { inp -> dst.outputStream().use { it.write(inp.readBytes()) } }
                            WatermarkImageItem(uri, dst, name, dst.length())
                        } else null
                    }.getOrNull()
                }
                withContext(Dispatchers.Main) {
                    stagedImages.addAll(added)
                }
            }
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val dst = File(context.cacheDir, "watermark_logo_${System.currentTimeMillis()}.png")
                context.contentResolver.openInputStream(uri)?.use { inp -> dst.outputStream().use { it.write(inp.readBytes()) } }
                withContext(Dispatchers.Main) { logoFile = dst }
            }
        }
    }

    // RULE 4: OOM-Safe Live Preview Bitmap (maxDimension = 1080)
    LaunchedEffect(
        stagedImages.firstOrNull()?.cacheFile?.absolutePath,
        watermarkType,
        watermarkText,
        fontSizeRatio,
        isBold,
        addShadow,
        textSelectedColor,
        logoFile,
        logoScaleRatio,
        placementMode,
        selectedAnchorIndex,
        opacity,
        rotationAngle,
        tileDensity
    ) {
        val firstItem = stagedImages.firstOrNull()
        if (firstItem != null) {
            withContext(Dispatchers.IO) {
                // Downscaled OOM-safe preview bitmap max 1080px
                val base = ImageEditEngine.loadOrientedBitmap(firstItem.cacheFile.absolutePath, maxDimension = 1080)
                if (base != null) {
                    val mutableBmp = base.copy(Bitmap.Config.ARGB_8888, true)
                    base.recycle()
                    applyWatermarkToCanvas(
                        canvasBmp = mutableBmp,
                        watermarkType = watermarkType,
                        watermarkText = watermarkText,
                        fontSizeRatio = fontSizeRatio,
                        isBold = isBold,
                        addShadow = addShadow,
                        color = textSelectedColor,
                        logoFile = logoFile,
                        logoScaleRatio = logoScaleRatio,
                        placementMode = placementMode,
                        selectedAnchorIndex = selectedAnchorIndex,
                        opacity = opacity,
                        rotationAngle = rotationAngle,
                        tileDensity = tileDensity
                    )
                    withContext(Dispatchers.Main) {
                        previewBitmap?.recycle()
                        previewBitmap = mutableBmp
                    }
                }
            }
        } else {
            previewBitmap?.recycle()
            previewBitmap = null
        }
    }

    val totalBytes = remember(stagedImages.size) { stagedImages.sumOf { it.sizeBytes } }

    fun performWatermark() {
        if (stagedImages.isEmpty()) return
        isProcessing = true
        progress = 0f
        watermarkedOutputs.clear()

        activeJob = scope.launch(Dispatchers.IO) {
            val outFolder = destDir.apply { if (!exists()) mkdirs() }
            val count = stagedImages.size

            stagedImages.forEachIndexed { idx, item ->
                if (!isActive) return@launch
                withContext(Dispatchers.Main) {
                    progressLabel = "Watermarking (${idx + 1}/$count): ${item.name}"
                    progress = (idx.toFloat() / count.toFloat()).coerceIn(0f, 1f)
                }

                // Full Resolution for final export
                val fullBmp = ImageEditEngine.loadOrientedBitmap(item.cacheFile.absolutePath, maxDimension = 4096)
                if (fullBmp != null) {
                    val mutableBmp = fullBmp.copy(Bitmap.Config.ARGB_8888, true)
                    fullBmp.recycle()

                    applyWatermarkToCanvas(
                        canvasBmp = mutableBmp,
                        watermarkType = watermarkType,
                        watermarkText = watermarkText,
                        fontSizeRatio = fontSizeRatio,
                        isBold = isBold,
                        addShadow = addShadow,
                        color = textSelectedColor,
                        logoFile = logoFile,
                        logoScaleRatio = logoScaleRatio,
                        placementMode = placementMode,
                        selectedAnchorIndex = selectedAnchorIndex,
                        opacity = opacity,
                        rotationAngle = rotationAngle,
                        tileDensity = tileDensity
                    )

                    val base = item.name.substringBeforeLast(".")
                    val outFile = FileUtils.getNonConflictingFile(outFolder, "${base}_watermarked.jpg")
                    FileOutputStream(outFile).use { fos ->
                        mutableBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                    }
                    mutableBmp.recycle()
                    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
                    watermarkedOutputs.add(outFile)
                }
            }

            withContext(Dispatchers.Main) {
                progress = 1f
                isProcessing = false
                isTaskUnlockedByAd = false
                Toast.makeText(context, "Successfully watermarked ${watermarkedOutputs.size} photo(s)", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startWatermark() {
        if (stagedImages.isEmpty()) return
        val isUnlocked = subscriptionState.isToolUnlocked(AppTool.IMAGE_WATERMARK) || isTaskUnlockedByAd
        if (!isUnlocked) {
            showExecutionOptionsSheet = true
            return
        }
        performWatermark()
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
        title = "Image Watermark",
        icon = Icons.AutoMirrored.Rounded.BrandingWatermark,
        accentColor = Color(0xFF8B5CF6),
        shortDescription = "Overlay custom text or logo image watermarks on photos with live preview, opacity, rotation, and 3x3 anchor grid placement.",
        onNavigateBack = onNavigateBack,
        onNavigateToPremium = onNavigateToPremium,
        dockedActionContent = {
            Button(
                onClick = { startWatermark() },
                enabled = stagedImages.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.BrandingWatermark, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isProcessing) "Applying Watermark..." else if (stagedImages.isEmpty()) "Select Photos to Watermark" else "Apply Watermark (${stagedImages.size})",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    ) {
        // Live Preview Container (Top)
        if (previewBitmap != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Live Watermark Preview", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.6f)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        AsyncImage(
                            model = previewBitmap,
                            contentDescription = "Live Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // File Picker
        TallFilePickerCard(
            title = if (stagedImages.isEmpty()) "Select Photos to Watermark" else "${stagedImages.size} Photo(s) Selected",
            subtitle = if (stagedImages.isEmpty()) "Tap to pick photos (single or batch)" else "Total ${FormatUtils.formatBytes(totalBytes)}",
            icon = Icons.Rounded.AddPhotoAlternate,
            accentColor = Color(0xFF8B5CF6),
            enabled = !isProcessing,
            onClick = { multiPicker.launch("image/*") }
        )

        // Settings Card 1: Watermark Content (Text vs Logo)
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
                Text("Watermark Type & Controls", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Text", "Logo Image").forEach { type ->
                        FilterChip(
                            selected = watermarkType == type,
                            onClick = { watermarkType = type },
                            enabled = !isProcessing,
                            label = { Text(type, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                if (watermarkType == "Text") {
                    OutlinedTextField(
                        value = watermarkText,
                        onValueChange = { watermarkText = it },
                        label = { Text("Watermark Text") },
                        singleLine = true,
                        enabled = !isProcessing,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Font Size", style = MaterialTheme.typography.labelLarge)
                            Text("${(fontSizeRatio * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                        }
                        ModernSleekSlider(
                            value = fontSizeRatio,
                            onValueChange = { fontSizeRatio = it },
                            valueRange = 0.02f..0.12f,
                            activeColor = Color(0xFF8B5CF6),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Bold Font", fontWeight = FontWeight.SemiBold)
                            Switch(checked = isBold, onCheckedChange = { isBold = it }, enabled = !isProcessing)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Text Shadow", fontWeight = FontWeight.SemiBold)
                            Switch(checked = addShadow, onCheckedChange = { addShadow = it }, enabled = !isProcessing)
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Text Color", style = MaterialTheme.typography.labelLarge)
                        CompactColorPickerRow(
                            selectedColor = textSelectedColor,
                            onSelectColor = { picked -> if (picked != null) textSelectedColor = picked },
                            allowNone = false,
                            accentColor = Color(0xFF8B5CF6),
                            isDarkSurface = false
                        )
                    }
                } else {
                    Button(
                        onClick = { logoPicker.launch("image/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (logoFile != null) "Change Logo Image (${logoFile?.name})" else "Select Transparent PNG Logo")
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Logo Scale", style = MaterialTheme.typography.labelLarge)
                            Text("${(logoScaleRatio * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                        }
                        ModernSleekSlider(
                            value = logoScaleRatio,
                            onValueChange = { logoScaleRatio = it },
                            valueRange = 0.10f..0.50f,
                            activeColor = Color(0xFF8B5CF6),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Settings Card 2: Placement & Opacity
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
                Text("Placement & Opacity", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Anchor Grid", "Center Diagonal", "Tiled Pattern").forEach { mode ->
                        FilterChip(
                            selected = placementMode == mode,
                            onClick = { placementMode = mode },
                            enabled = !isProcessing,
                            label = { Text(mode) }
                        )
                    }
                }

                if (placementMode == "Anchor Grid") {
                    Text("3x3 Position Grid", style = MaterialTheme.typography.labelLarge)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            listOf(0 to "Top-Left", 1 to "Top-Center", 2 to "Top-Right"),
                            listOf(3 to "Mid-Left", 4 to "Center", 5 to "Mid-Right"),
                            listOf(6 to "Bottom-Left", 7 to "Bottom-Center", 8 to "Bottom-Right")
                        ).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { (gridIdx, label) ->
                                    val isSelected = selectedAnchorIndex == gridIdx
                                    Surface(
                                        onClick = { selectedAnchorIndex = gridIdx },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, if (isSelected) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f).height(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label.substringBefore(" "),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (placementMode == "Tiled Pattern") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tile Density", style = MaterialTheme.typography.labelLarge)
                            Text("${String.format("%.1f", tileDensity)}x", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                        }
                        ModernSleekSlider(
                            value = tileDensity,
                            onValueChange = { tileDensity = it },
                            valueRange = 0.5f..2.0f,
                            activeColor = Color(0xFF8B5CF6),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Opacity", style = MaterialTheme.typography.labelLarge)
                        Text("${(opacity * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                    }
                    ModernSleekSlider(
                        value = opacity,
                        onValueChange = { opacity = it },
                        valueRange = 0.15f..1.0f,
                        activeColor = Color(0xFF8B5CF6),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rotation Angle", style = MaterialTheme.typography.labelLarge)
                        Text("${rotationAngle.roundToInt()}°", fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                    }
                    ModernSleekSlider(
                        value = rotationAngle,
                        onValueChange = { rotationAngle = it },
                        valueRange = -180f..180f,
                        activeColor = Color(0xFF8B5CF6),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Save Location Card
        ToolSaveLocationRow(
            dir = destDir,
            accentColor = Color(0xFF8B5CF6),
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
        CompletedOutputsSection(outputs = watermarkedOutputs, accentColor = Color(0xFF8B5CF6))
    }

    if (showExecutionOptionsSheet) {
        ToolExecutionOptionsDialog(
            tool = AppTool.IMAGE_WATERMARK,
            onWatchAdToExecute = {
                isTaskUnlockedByAd = true
                performWatermark()
            },
            onGoPro = onNavigateToPremium,
            onDismiss = { showExecutionOptionsSheet = false }
        )
    }
}

private fun applyWatermarkToCanvas(
    canvasBmp: Bitmap,
    watermarkType: String,
    watermarkText: String,
    fontSizeRatio: Float,
    isBold: Boolean,
    addShadow: Boolean,
    color: Color,
    logoFile: File?,
    logoScaleRatio: Float,
    placementMode: String,
    selectedAnchorIndex: Int,
    opacity: Float,
    rotationAngle: Float,
    tileDensity: Float
) {
    val canvas = Canvas(canvasBmp)
    val alphaInt = (opacity * 255).roundToInt().coerceIn(20, 255)

    if (watermarkType == "Text") {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            this.alpha = alphaInt
            this.textSize = (canvasBmp.width.coerceAtLeast(canvasBmp.height) * fontSizeRatio).coerceAtLeast(20f)
            this.typeface = Typeface.create(Typeface.DEFAULT, if (isBold) Typeface.BOLD else Typeface.NORMAL)
            if (addShadow) {
                setShadowLayer(5f, 2f, 2f, android.graphics.Color.argb(140, 0, 0, 0))
            }
        }

        if (placementMode == "Anchor Grid") {
            val textWidth = paint.measureText(watermarkText)
            val textBounds = Rect()
            paint.getTextBounds(watermarkText, 0, watermarkText.length, textBounds)
            val textHeight = textBounds.height().toFloat().coerceAtLeast(20f)

            val x = when (selectedAnchorIndex % 3) {
                0 -> 40f
                1 -> (canvasBmp.width - textWidth) / 2f
                else -> canvasBmp.width - textWidth - 40f
            }

            val y = when (selectedAnchorIndex / 3) {
                0 -> textHeight + 40f
                1 -> (canvasBmp.height + textHeight) / 2f
                else -> canvasBmp.height - 40f
            }

            if (rotationAngle != 0f) {
                canvas.save()
                canvas.rotate(rotationAngle, x + textWidth / 2f, y - textHeight / 2f)
                canvas.drawText(watermarkText, x, y, paint)
                canvas.restore()
            } else {
                canvas.drawText(watermarkText, x, y, paint)
            }
        } else if (placementMode == "Center Diagonal") {
            canvas.save()
            canvas.rotate(-30f + rotationAngle, canvasBmp.width / 2f, canvasBmp.height / 2f)
            val textWidth = paint.measureText(watermarkText)
            canvas.drawText(watermarkText, (canvasBmp.width - textWidth) / 2f, canvasBmp.height / 2f, paint)
            canvas.restore()
        } else {
            // Tiled Pattern
            canvas.save()
            canvas.rotate(-25f + rotationAngle, canvasBmp.width / 2f, canvasBmp.height / 2f)
            val stepX = ((paint.measureText(watermarkText) + 100f) / tileDensity).coerceAtLeast(180f)
            val stepY = (paint.textSize * 3.5f) / tileDensity
            var y = -canvasBmp.height.toFloat()
            while (y < canvasBmp.height * 2f) {
                var x = -canvasBmp.width.toFloat()
                while (x < canvasBmp.width * 2f) {
                    canvas.drawText(watermarkText, x, y, paint)
                    x += stepX
                }
                y += stepY
            }
            canvas.restore()
        }
    } else if (logoFile != null && logoFile.exists()) {
        val logoSrc = android.graphics.BitmapFactory.decodeFile(logoFile.absolutePath)
        if (logoSrc != null) {
            val targetLogoW = (canvasBmp.width * logoScaleRatio).roundToInt().coerceAtLeast(80)
            val targetLogoH = (targetLogoW * (logoSrc.height.toFloat() / logoSrc.width.toFloat())).roundToInt().coerceAtLeast(80)
            val scaledLogo = Bitmap.createScaledBitmap(logoSrc, targetLogoW, targetLogoH, true)
            if (scaledLogo != logoSrc) logoSrc.recycle()

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.alpha = alphaInt
            }

            if (placementMode == "Anchor Grid") {
                val x = when (selectedAnchorIndex % 3) {
                    0 -> 30f
                    1 -> (canvasBmp.width - targetLogoW) / 2f
                    else -> (canvasBmp.width - targetLogoW - 30).toFloat()
                }

                val y = when (selectedAnchorIndex / 3) {
                    0 -> 30f
                    1 -> (canvasBmp.height - targetLogoH) / 2f
                    else -> (canvasBmp.height - targetLogoH - 30).toFloat()
                }

                if (rotationAngle != 0f) {
                    canvas.save()
                    canvas.rotate(rotationAngle, x + targetLogoW / 2f, y + targetLogoH / 2f)
                    canvas.drawBitmap(scaledLogo, x, y, paint)
                    canvas.restore()
                } else {
                    canvas.drawBitmap(scaledLogo, x, y, paint)
                }
            } else {
                canvas.save()
                canvas.rotate(rotationAngle, canvasBmp.width / 2f, canvasBmp.height / 2f)
                val x = (canvasBmp.width - targetLogoW) / 2f
                val y = (canvasBmp.height - targetLogoH) / 2f
                canvas.drawBitmap(scaledLogo, x, y, paint)
                canvas.restore()
            }

            scaledLogo.recycle()
        }
    }
}
