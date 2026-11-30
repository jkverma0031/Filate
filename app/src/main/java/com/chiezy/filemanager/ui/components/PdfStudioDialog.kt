package com.chiezy.filemanager.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.chiezy.filemanager.util.ImageToPdfConverter
import com.chiezy.filemanager.util.PdfMargin
import com.chiezy.filemanager.util.PdfPageSize
import com.chiezy.filemanager.util.ScanFilter
import com.chiezy.filemanager.util.ScannedPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class StudioTool {
    NONE, CROP, FILTER, ADJUST, REORDER, PAGE_SETUP
}

private enum class CropAspectPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    A4("A4", 210f / 297f),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f)
}

private data class StudioSnapshot(
    val pages: List<ScannedPage>,
    val selectedIndex: Int
)

@Composable
fun PdfStudioDialog(
    title: String,
    pages: SnapshotStateList<ScannedPage>,
    defaultFileName: String,
    defaultFilter: ScanFilter = ScanFilter.ORIGINAL,
    onAddImagesClick: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onDismiss: () -> Unit,
    onExportPdf: (
        pages: List<ScannedPage>,
        fileName: String,
        outputDir: File,
        globalFilter: ScanFilter,
        pageSize: PdfPageSize,
        margin: PdfMargin
    ) -> Unit
) {
    var selectedIndex by remember { mutableIntStateOf(0) }
    if (selectedIndex >= pages.size && pages.isNotEmpty()) {
        selectedIndex = pages.lastIndex
    }

    var activeTool by remember { mutableStateOf(StudioTool.CROP) }
    var globalFilter by remember { mutableStateOf(defaultFilter) }
    var pageSize by remember { mutableStateOf(PdfPageSize.FIT_IMAGE) }
    var margin by remember { mutableStateOf(PdfMargin.NONE) }
    var fileName by remember { mutableStateOf(defaultFileName) }
    var exportDestDir by remember {
        mutableStateOf(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS))
    }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showExportFolderPicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val currentPage = pages.getOrNull(selectedIndex)
    val studioBg = Color(0xFF0E1015)
    val panelBg = Color(0xFF171A22)
    val primaryColor = MaterialTheme.colorScheme.primary

    val undoStack = remember { mutableStateListOf<StudioSnapshot>() }
    val redoStack = remember { mutableStateListOf<StudioSnapshot>() }
    var cropSessionStart by remember { mutableStateOf<ScannedPage?>(pages.firstOrNull()) }
    var cropAspectPreset by remember { mutableStateOf(CropAspectPreset.FREE) }
    var adjustSessionStart by remember { mutableStateOf<ScannedPage?>(null) }
    var showAddPageMenu by remember { mutableStateOf(false) }
    var showReorderPage by remember { mutableStateOf(false) }

    fun recordSnapshot(snapshotPages: List<ScannedPage> = pages.toList(), snapshotIndex: Int = selectedIndex) {
        undoStack.add(StudioSnapshot(snapshotPages, snapshotIndex))
        if (undoStack.size > 30) {
            undoStack.removeAt(0)
        }
        redoStack.clear()
    }

    fun performUndo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.add(StudioSnapshot(pages.toList(), selectedIndex))
        pages.clear()
        pages.addAll(prev.pages)
        selectedIndex = prev.selectedIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        activeTool = StudioTool.NONE
        cropSessionStart = null
        adjustSessionStart = null
    }

    fun performRedo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(StudioSnapshot(pages.toList(), selectedIndex))
        pages.clear()
        pages.addAll(next.pages)
        selectedIndex = next.selectedIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        activeTool = StudioTool.NONE
        cropSessionStart = null
        adjustSessionStart = null
    }

    fun commitCrop() {
        val start = cropSessionStart
        val curr = pages.getOrNull(selectedIndex)
        if (start != null && curr != null && start != curr) {
            val prevList = pages.toMutableList().apply { set(selectedIndex, start) }
            recordSnapshot(prevList, selectedIndex)
        }
        cropSessionStart = null
        activeTool = StudioTool.NONE
    }

    fun cancelCrop() {
        val start = cropSessionStart
        if (start != null && selectedIndex in pages.indices) {
            pages[selectedIndex] = start
        }
        cropSessionStart = null
        activeTool = StudioTool.NONE
    }

    fun toggleTool(target: StudioTool) {
        if (activeTool == StudioTool.CROP && target != StudioTool.CROP) {
            commitCrop()
        }
        if (activeTool == target) {
            if (target == StudioTool.ADJUST) {
                val start = adjustSessionStart
                val curr = pages.getOrNull(selectedIndex)
                if (start != null && curr != null && start != curr) {
                    val prevList = pages.toMutableList().apply { set(selectedIndex, start) }
                    recordSnapshot(prevList, selectedIndex)
                }
                adjustSessionStart = null
            }
            activeTool = StudioTool.NONE
        } else {
            if (target == StudioTool.CROP) {
                cropSessionStart = pages.getOrNull(selectedIndex)
                cropAspectPreset = CropAspectPreset.FREE
            } else if (target == StudioTool.ADJUST) {
                adjustSessionStart = pages.getOrNull(selectedIndex)
            } else if (target == StudioTool.REORDER) {
                showReorderPage = true
            }
            activeTool = target
        }
    }

    fun requestClose() {
        if (pages.isNotEmpty()) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    // Decode & rotate actual Bitmap on IO thread so rotation preserves true dimensions without clipping
    val rotatedBitmap by produceState<Bitmap?>(
        initialValue = null,
        currentPage?.file?.absolutePath,
        currentPage?.rotationDegrees
    ) {
        val page = currentPage
        value = if (page == null) null else withContext(Dispatchers.IO) {
            decodeRotatedBitmap(page.file, page.rotationDegrees)
        }
    }

    // Also compute cropped Bitmap for non-crop preview modes (Filters, Adjust, Layout, etc.)
    val croppedBitmap = remember(
        rotatedBitmap,
        currentPage?.cropLeft,
        currentPage?.cropTop,
        currentPage?.cropRight,
        currentPage?.cropBottom,
        activeTool
    ) {
        val bmp = rotatedBitmap ?: return@remember null
        val p = currentPage ?: return@remember bmp
        if (activeTool == StudioTool.CROP) return@remember bmp
        val l = (p.cropLeft.coerceIn(0f, 0.95f) * bmp.width).roundToInt()
        val t = (p.cropTop.coerceIn(0f, 0.95f) * bmp.height).roundToInt()
        val r = (p.cropRight.coerceIn(0.05f, 1f) * bmp.width).roundToInt().coerceAtLeast(l + 8)
        val b = (p.cropBottom.coerceIn(0.05f, 1f) * bmp.height).roundToInt().coerceAtLeast(t + 8)
        if (l == 0 && t == 0 && r >= bmp.width && b >= bmp.height) {
            bmp
        } else {
            Bitmap.createBitmap(bmp, l, t, (r - l).coerceAtMost(bmp.width - l), (b - t).coerceAtMost(bmp.height - t))
        }
    }

    Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(enabled = true) {
            when (activeTool) {
                StudioTool.CROP -> cancelCrop()
                StudioTool.NONE -> requestClose()
                else -> toggleTool(activeTool)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(studioBg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── Pro Studio Top Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { requestClose() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showRenameDialog = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = fileName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename",
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "$title • ${pages.size} ${if (pages.size == 1) "Page" else "Pages"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }

                IconButton(
                    onClick = { performUndo() },
                    enabled = undoStack.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f)
                    )
                }
                IconButton(
                    onClick = { performRedo() },
                    enabled = redoStack.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Button(
                    onClick = {
                        if (activeTool == StudioTool.CROP) {
                            commitCrop()
                        } else if (activeTool != StudioTool.NONE) {
                            toggleTool(activeTool)
                        }
                        if (pages.isNotEmpty()) {
                            showExportDialog = true
                        }
                    },
                    enabled = pages.isNotEmpty(),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export", fontWeight = FontWeight.Bold)
                }
            }

            // ── Document Stage Preview + Unobstructed Contextual Panel ──
            var cropBoxSize by remember { mutableStateOf(Size(1f, 1f)) }
            val cropImageRect = remember(cropBoxSize, rotatedBitmap) {
                val bmp = rotatedBitmap
                if (bmp != null) computeFittedImageRect(cropBoxSize, bmp.width.toFloat(), bmp.height.toFloat())
                else Rect.Zero
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentPage == null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "Add images or scan pages to begin",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(
                                    onClick = onAddImagesClick,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gallery")
                                }
                                Button(onClick = onTakePhotoClick) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Scan")
                                }
                            }
                        }
                    } else {
                        val effectiveFilter = currentPage.filter ?: globalFilter
                        val androidCm = remember(effectiveFilter, currentPage.brightness, currentPage.contrast) {
                            ImageToPdfConverter.buildColorMatrix(effectiveFilter, currentPage.brightness, currentPage.contrast)
                        }
                        val composeColorFilter = remember(androidCm) {
                            androidCm?.let { ColorFilter.colorMatrix(ColorMatrix(it.array)) }
                        }

                        val displayBmp = if (activeTool == StudioTool.CROP) rotatedBitmap else croppedBitmap

                        if (displayBmp == null) {
                            CircularProgressIndicator(color = primaryColor)
                        } else if (activeTool == StudioTool.CROP) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onSizeChanged { cropBoxSize = Size(it.width.toFloat(), it.height.toFloat()) },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = displayBmp.asImageBitmap(),
                                    contentDescription = "Crop Preview",
                                    contentScale = ContentScale.Fit,
                                    colorFilter = composeColorFilter,
                                    modifier = Modifier.fillMaxSize()
                                )

                                StudioCropOverlay(
                                    left = currentPage.cropLeft,
                                    top = currentPage.cropTop,
                                    right = currentPage.cropRight,
                                    bottom = currentPage.cropBottom,
                                    imageRect = cropImageRect,
                                    aspectRatio = cropAspectPreset.ratio,
                                    onCropChange = { l, t, r, b ->
                                        pages[selectedIndex] = currentPage.copy(
                                            cropLeft = l,
                                            cropTop = t,
                                            cropRight = r,
                                            cropBottom = b
                                        )
                                    }
                                )
                            }
                        } else {
                            // Live Paper & Margin Preview Mode (reflects Size: Fit Image / A4 / Letter & Margins!)
                            val paperAspect = when (pageSize) {
                                PdfPageSize.A4 -> 842f / 1191f
                                PdfPageSize.A3 -> 1191f / 1684f
                                PdfPageSize.A5 -> 595f / 842f
                                PdfPageSize.LETTER -> 850f / 1100f
                                PdfPageSize.LEGAL -> 850f / 1400f
                                PdfPageSize.SQUARE -> 1f
                                PdfPageSize.FIT_IMAGE -> displayBmp.width.toFloat() / displayBmp.height.toFloat().coerceAtLeast(1f)
                            }
                            val previewMarginDp = when (margin) {
                                PdfMargin.NONE -> 0.dp
                                PdfMargin.NARROW -> 10.dp
                                PdfMargin.NORMAL -> 22.dp
                            }

                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.White,
                                    shadowElevation = 14.dp,
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .aspectRatio(paperAspect, matchHeightConstraintsFirst = true)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(previewMarginDp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            bitmap = displayBmp.asImageBitmap(),
                                            contentDescription = "Document Page",
                                            contentScale = ContentScale.Fit,
                                            colorFilter = composeColorFilter,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                // Page number badge
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = "${selectedIndex + 1} / ${pages.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeTool == StudioTool.CROP && currentPage != null) {
                    Surface(
                        color = Color(0xEB151822),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                itemsIndexed(CropAspectPreset.entries) { _, preset ->
                                    val isSelected = cropAspectPreset == preset
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            cropAspectPreset = preset
                                            val targetRatio = preset.ratio
                                            if (targetRatio != null && cropImageRect.width > 1f && cropImageRect.height > 1f) {
                                                val imgAspect = cropImageRect.width / cropImageRect.height
                                                val normAspect = targetRatio / imgAspect
                                                val (w, h) = if (normAspect >= 1f) {
                                                    val cw = 0.9f
                                                    val ch = (cw / normAspect).coerceIn(0.15f, 0.9f)
                                                    (ch * normAspect).coerceAtMost(0.9f) to ch
                                                } else {
                                                    val ch = 0.9f
                                                    val cw = (ch * normAspect).coerceIn(0.15f, 0.9f)
                                                    cw to (cw / normAspect).coerceAtMost(0.9f)
                                                }
                                                val cx = 0.5f
                                                val cy = 0.5f
                                                pages[selectedIndex] = currentPage.copy(
                                                    cropLeft = (cx - w / 2f).coerceIn(0f, 1f),
                                                    cropTop = (cy - h / 2f).coerceIn(0f, 1f),
                                                    cropRight = (cx + w / 2f).coerceIn(0f, 1f),
                                                    cropBottom = (cy + h / 2f).coerceIn(0f, 1f)
                                                )
                                            }
                                        },
                                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            labelColor = Color.White,
                                            selectedContainerColor = primaryColor,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { cancelCrop() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.85f))
                                ) {
                                    Text("Cancel")
                                }

                                TextButton(
                                    onClick = {
                                        cropAspectPreset = CropAspectPreset.FREE
                                        pages[selectedIndex] = currentPage.copy(
                                            cropLeft = 0f,
                                            cropTop = 0f,
                                            cropRight = 1f,
                                            cropBottom = 1f
                                        )
                                    },
                                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.85f))
                                ) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset")
                                }

                                Button(
                                    onClick = { commitCrop() },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primaryColor,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Done", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else if ((activeTool == StudioTool.FILTER || activeTool == StudioTool.ADJUST || activeTool == StudioTool.PAGE_SETUP) && currentPage != null) {
                    Surface(
                        color = Color(0xEB151822),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                when (activeTool) {
                                    StudioTool.FILTER -> {
                                        val activeF = currentPage.filter ?: globalFilter
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Filters", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    if (pages.size > 1) {
                                                        TextButton(
                                                            onClick = {
                                                                recordSnapshot()
                                                                globalFilter = activeF
                                                                for (i in pages.indices) {
                                                                    pages[i] = pages[i].copy(filter = activeF)
                                                                }
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                        ) {
                                                            Text("Apply All", style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                    TextButton(
                                                        onClick = { toggleTool(StudioTool.FILTER) },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                itemsIndexed(ScanFilter.entries) { _, f ->
                                                    val isFSelected = activeF == f
                                                    val cm = remember(f) { ImageToPdfConverter.buildColorMatrix(f, 0f, 1f) }
                                                    val cf = remember(cm) { cm?.let { ColorFilter.colorMatrix(ColorMatrix(it.array)) } }
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable {
                                                                if (currentPage.filter != f) {
                                                                    recordSnapshot()
                                                                    pages[selectedIndex] = currentPage.copy(filter = f)
                                                                }
                                                            }
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(50.dp)
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .border(
                                                                    width = if (isFSelected) 2.dp else 0.8.dp,
                                                                    color = if (isFSelected) primaryColor else Color.White.copy(alpha = 0.2f),
                                                                    shape = RoundedCornerShape(10.dp)
                                                                )
                                                        ) {
                                                            AsyncImage(
                                                                model = currentPage.file,
                                                                contentDescription = f.label,
                                                                contentScale = ContentScale.Crop,
                                                                colorFilter = cf,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(3.dp))
                                                        Text(
                                                            text = f.label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isFSelected) primaryColor else Color.White.copy(alpha = 0.8f),
                                                            fontWeight = if (isFSelected) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    StudioTool.ADJUST -> {
                                        val bVal = currentPage.brightness.roundToInt()
                                        val bText = if (bVal > 0) "+$bVal" else "$bVal"
                                        val cText = String.format(java.util.Locale.US, "%.1fx", currentPage.contrast)
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Adjust", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    TextButton(
                                                        onClick = {
                                                            if (currentPage.brightness != 0f || currentPage.contrast != 1f) {
                                                                recordSnapshot()
                                                                pages[selectedIndex] = currentPage.copy(brightness = 0f, contrast = 1f)
                                                                adjustSessionStart = pages[selectedIndex]
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                    ) {
                                                        Text("Reset", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    TextButton(
                                                        onClick = { toggleTool(StudioTool.ADJUST) },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("Brightness", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(68.dp))
                                                ModernSeekBar(
                                                    value = currentPage.brightness,
                                                    valueRange = -80f..80f,
                                                    onValueChange = { pages[selectedIndex] = currentPage.copy(brightness = it) },
                                                    activeColor = primaryColor,
                                                    inactiveColor = Color.White.copy(alpha = 0.25f),
                                                    thumbColor = Color.White,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(bText, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(38.dp))
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("Contrast", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(68.dp))
                                                ModernSeekBar(
                                                    value = currentPage.contrast,
                                                    valueRange = 0.5f..2.0f,
                                                    onValueChange = { pages[selectedIndex] = currentPage.copy(contrast = it) },
                                                    activeColor = primaryColor,
                                                    inactiveColor = Color.White.copy(alpha = 0.25f),
                                                    thumbColor = Color.White,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(cText, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(38.dp))
                                            }
                                        }
                                    }

                                    StudioTool.PAGE_SETUP -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Page Layout", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                                TextButton(
                                                    onClick = { toggleTool(StudioTool.PAGE_SETUP) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            LazyRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                item {
                                                    Text("Size:", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                                }
                                                PdfPageSize.entries.forEach { sz ->
                                                    item {
                                                        FilterChip(
                                                            selected = pageSize == sz,
                                                            onClick = { pageSize = sz },
                                                            label = { Text(sz.label, style = MaterialTheme.typography.labelSmall) },
                                                            colors = FilterChipDefaults.filterChipColors(
                                                                labelColor = Color.White,
                                                                selectedContainerColor = primaryColor,
                                                                selectedLabelColor = Color.Black
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Margin:", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                                PdfMargin.entries.forEach { mg ->
                                                    FilterChip(
                                                        selected = margin == mg,
                                                        onClick = { margin = mg },
                                                        label = { Text(mg.label, style = MaterialTheme.typography.labelSmall) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            labelColor = Color.White,
                                                            selectedContainerColor = primaryColor,
                                                            selectedLabelColor = Color.Black
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }

                                else -> Unit
                            }
                        }
                    }
                }
            }

            // ── Thumbnail Filmstrip ──
            if (pages.isNotEmpty()) {
                val density = LocalDensity.current
                val stepPx = with(density) { 52.dp.toPx() }
                var draggedIndex by remember { mutableIntStateOf(-1) }
                var dragOffsetX by remember { mutableFloatStateOf(0f) }
                var reorderStartSnapshot by remember { mutableStateOf<StudioSnapshot?>(null) }

                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(pages) { idx, page ->
                        val isSelected = idx == selectedIndex
                        val isDragging = idx == draggedIndex
                        Box(
                            modifier = Modifier
                                .zIndex(if (isDragging) 1f else 0f)
                                .offset { IntOffset(if (isDragging) dragOffsetX.roundToInt() else 0, 0) }
                                .size(width = 46.dp, height = 54.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, primaryColor, RoundedCornerShape(8.dp))
                                    } else {
                                        Modifier.border(0.8.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                    }
                                )
                                .clickable { selectedIndex = idx }
                                .then(
                                    if (activeTool == StudioTool.REORDER) {
                                        Modifier.pointerInput(idx, pages.size) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    reorderStartSnapshot = StudioSnapshot(pages.toList(), selectedIndex)
                                                    draggedIndex = idx
                                                    dragOffsetX = 0f
                                                    selectedIndex = idx
                                                },
                                                onDragEnd = {
                                                    val start = reorderStartSnapshot
                                                    if (start != null && start.pages != pages.toList()) {
                                                        recordSnapshot(start.pages, start.selectedIndex)
                                                    }
                                                    reorderStartSnapshot = null
                                                    draggedIndex = -1
                                                    dragOffsetX = 0f
                                                },
                                                onDragCancel = {
                                                    reorderStartSnapshot = null
                                                    draggedIndex = -1
                                                    dragOffsetX = 0f
                                                },
                                                onDrag = { change, drag ->
                                                    change.consume()
                                                    dragOffsetX += drag.x
                                                    if (dragOffsetX > stepPx && draggedIndex in 0 until pages.lastIndex) {
                                                        val tmp = pages[draggedIndex]
                                                        pages[draggedIndex] = pages[draggedIndex + 1]
                                                        pages[draggedIndex + 1] = tmp
                                                        draggedIndex++
                                                        selectedIndex = draggedIndex
                                                        dragOffsetX -= stepPx
                                                    } else if (dragOffsetX < -stepPx && draggedIndex > 0) {
                                                        val tmp = pages[draggedIndex]
                                                        pages[draggedIndex] = pages[draggedIndex - 1]
                                                        pages[draggedIndex - 1] = tmp
                                                        draggedIndex--
                                                        selectedIndex = draggedIndex
                                                        dragOffsetX += stepPx
                                                    }
                                                }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            AsyncImage(
                                model = page.file,
                                contentDescription = "Page ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { rotationZ = page.rotationDegrees }
                            )
                            if (activeTool == StudioTool.REORDER) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(18.dp)
                                        .clickable {
                                            recordSnapshot()
                                            pages.removeAt(idx)
                                            if (selectedIndex >= pages.size && pages.isNotEmpty()) {
                                                selectedIndex = pages.lastIndex
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // + Add Page tile at end of filmstrip
                    item {
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(width = 46.dp, height = 54.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(8.dp))
                                    .clickable { showAddPageMenu = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add Page",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showAddPageMenu,
                                onDismissRequest = { showAddPageMenu = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Add from Gallery") },
                                    leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null) },
                                    onClick = {
                                        showAddPageMenu = false
                                        onAddImagesClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Scan with Camera") },
                                    leadingIcon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null) },
                                    onClick = {
                                        showAddPageMenu = false
                                        onTakePhotoClick()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ── Bottom Studio Tool Dock ──
            Surface(
                color = Color(0xFF0A0B0F),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioToolButton(
                        icon = Icons.Rounded.Crop,
                        label = "Crop",
                        selected = activeTool == StudioTool.CROP,
                        onClick = { toggleTool(StudioTool.CROP) }
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.FilterBAndW,
                        label = "Filters",
                        selected = activeTool == StudioTool.FILTER,
                        onClick = { toggleTool(StudioTool.FILTER) }
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.Tune,
                        label = "Adjust",
                        selected = activeTool == StudioTool.ADJUST,
                        onClick = { toggleTool(StudioTool.ADJUST) }
                    )
                    StudioToolButton(
                        icon = Icons.AutoMirrored.Rounded.RotateRight,
                        label = "Rotate",
                        selected = false,
                        onClick = {
                            if (currentPage != null) {
                                recordSnapshot()
                                pages[selectedIndex] = currentPage.copy(rotationDegrees = (currentPage.rotationDegrees + 90f) % 360f)
                            }
                        }
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.SwapHoriz,
                        label = "Reorder",
                        selected = activeTool == StudioTool.REORDER,
                        onClick = { toggleTool(StudioTool.REORDER) }
                    )
                    StudioToolButton(
                        icon = Icons.Rounded.GridView,
                        label = "Layout",
                        selected = activeTool == StudioTool.PAGE_SETUP,
                        onClick = { toggleTool(StudioTool.PAGE_SETUP) }
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        var nameInput by remember { mutableStateOf(fileName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("PDF File Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nameInput.isNotBlank()) fileName = nameInput.trim()
                        showRenameDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showExportDialog) {
        val destDisplay = exportDestDir.absolutePath
            .replace(android.os.Environment.getExternalStorageDirectory().absolutePath, "Internal Storage")
        UnifiedSaveDialog(
            title = "Save PDF",
            fileNameLabel = "PDF File Name",
            fileName = fileName,
            onFileNameChange = { fileName = it },
            destinationDisplay = destDisplay,
            onChangeDestination = { showExportFolderPicker = true },
            primaryButtonLabel = "Save as Copy",
            onPrimarySave = {
                showExportDialog = false
                val cleanName = fileName.trim().ifEmpty { defaultFileName }
                onExportPdf(pages.toList(), cleanName, exportDestDir, globalFilter, pageSize, margin)
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (showExportFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select PDF Save Location",
            initialPath = android.os.Environment.getExternalStorageDirectory().absolutePath,
            onDismiss = { showExportFolderPicker = false },
            onFolderSelected = { picked ->
                exportDestDir = picked
                showExportFolderPicker = false
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard Changes?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Going back will discard your PDF edits and ${pages.size} selected page(s).")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDismiss()
                    }
                ) {
                    Text("Discard", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing")
                }
            }
        )
    }

    if (showReorderPage && pages.isNotEmpty()) {
        val reorderableItems = pages.mapIndexed { idx, page ->
            ReorderableImageItem(
                id = "page_${idx}_${page.file.name}_${page.rotationDegrees}",
                file = page.file,
                title = "Page ${idx + 1}",
                rotationDegrees = page.rotationDegrees
            )
        }
        ImageReorderPage(
            title = "Reorder Pages",
            items = reorderableItems,
            onDismiss = {
                showReorderPage = false
                activeTool = StudioTool.NONE
            },
            onConfirmReorder = { reordered ->
                recordSnapshot()
                val newPages = reordered.map { item ->
                    com.chiezy.filemanager.util.ScannedPage(
                        file = item.file,
                        rotationDegrees = item.rotationDegrees
                    )
                }
                pages.clear()
                pages.addAll(newPages)
                if (selectedIndex >= pages.size && pages.isNotEmpty()) {
                    selectedIndex = pages.lastIndex
                }
                showReorderPage = false
                activeTool = StudioTool.NONE
            }
        )
    }
}

@Composable
private fun StudioToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.82f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun StudioCropOverlay(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    imageRect: Rect,
    aspectRatio: Float? = null,
    onCropChange: (Float, Float, Float, Float) -> Unit
) {
    val latestLeft by rememberUpdatedState(left)
    val latestTop by rememberUpdatedState(top)
    val latestRight by rememberUpdatedState(right)
    val latestBottom by rememberUpdatedState(bottom)
    val latestRect by rememberUpdatedState(imageRect)
    val latestAspect by rememberUpdatedState(aspectRatio)
    val latestOnCropChange by rememberUpdatedState(onCropChange)

    var activeHandle by remember { mutableIntStateOf(-1) }
    val accent = MaterialTheme.colorScheme.primary
    val hitRadiusPx = with(LocalDensity.current) { 36.dp.toPx() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(hitRadiusPx) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val rect = latestRect
                        val l = rect.left + latestLeft * rect.width
                        val t = rect.top + latestTop * rect.height
                        val r = rect.left + latestRight * rect.width
                        val b = rect.top + latestBottom * rect.height
                        val mx = (l + r) / 2f
                        val my = (t + b) / 2f
                        // 0..3 = corners (TL, TR, BL, BR), 4..7 = edges (Top, Bottom, Left, Right), 8 = interior pan
                        val handles = listOf(
                            Offset(l, t),
                            Offset(r, t),
                            Offset(l, b),
                            Offset(r, b),
                            Offset(mx, t),
                            Offset(mx, b),
                            Offset(l, my),
                            Offset(r, my)
                        )
                        var bestIdx = -1
                        var bestDist = hitRadiusPx
                        handles.forEachIndexed { idx, c ->
                            val d = hypot(offset.x - c.x, offset.y - c.y)
                            if (d < bestDist) {
                                bestDist = d
                                bestIdx = idx
                            }
                        }
                        if (bestIdx == -1 && offset.x in l..r && offset.y in t..b) {
                            bestIdx = 8
                        }
                        activeHandle = bestIdx
                    },
                    onDragEnd = { activeHandle = -1 },
                    onDragCancel = { activeHandle = -1 },
                    onDrag = { change, drag ->
                        if (activeHandle == -1) return@detectDragGestures
                        change.consume()
                        val rect = latestRect
                        val w = rect.width.coerceAtLeast(1f)
                        val h = rect.height.coerceAtLeast(1f)
                        val dx = drag.x / w
                        val dy = drag.y / h
                        var nl = latestLeft
                        var nt = latestTop
                        var nr = latestRight
                        var nb = latestBottom
                        val minSpan = 0.12f

                        if (activeHandle == 8) {
                            val cw = nr - nl
                            val ch = nb - nt
                            nl = (nl + dx).coerceIn(0f, 1f - cw)
                            nt = (nt + dy).coerceIn(0f, 1f - ch)
                            nr = nl + cw
                            nb = nt + ch
                            latestOnCropChange(nl, nt, nr, nb)
                            return@detectDragGestures
                        }

                        when (activeHandle) {
                            0 -> {
                                nl = (nl + dx).coerceIn(0f, nr - minSpan)
                                nt = (nt + dy).coerceIn(0f, nb - minSpan)
                            }
                            1 -> {
                                nr = (nr + dx).coerceIn(nl + minSpan, 1f)
                                nt = (nt + dy).coerceIn(0f, nb - minSpan)
                            }
                            2 -> {
                                nl = (nl + dx).coerceIn(0f, nr - minSpan)
                                nb = (nb + dy).coerceIn(nt + minSpan, 1f)
                            }
                            3 -> {
                                nr = (nr + dx).coerceIn(nl + minSpan, 1f)
                                nb = (nb + dy).coerceIn(nt + minSpan, 1f)
                            }
                            4 -> nt = (nt + dy).coerceIn(0f, nb - minSpan)
                            5 -> nb = (nb + dy).coerceIn(nt + minSpan, 1f)
                            6 -> nl = (nl + dx).coerceIn(0f, nr - minSpan)
                            7 -> nr = (nr + dx).coerceIn(nl + minSpan, 1f)
                        }

                        val targetRatio = latestAspect
                        if (targetRatio != null) {
                            val normRatio = targetRatio / (w / h)
                            val curW = (nr - nl).coerceAtLeast(minSpan)
                            val desiredH = (curW / normRatio).coerceAtLeast(minSpan)
                            when (activeHandle) {
                                0, 1, 4 -> {
                                    val clampedH = desiredH.coerceAtMost(nb)
                                    nt = (nb - clampedH).coerceAtLeast(0f)
                                    val adjW = ((nb - nt) * normRatio).coerceIn(minSpan, 1f)
                                    if (activeHandle == 0) nl = (nr - adjW).coerceAtLeast(0f) else nr = (nl + adjW).coerceAtMost(1f)
                                }
                                2, 3, 5 -> {
                                    val clampedH = desiredH.coerceAtMost(1f - nt)
                                    nb = (nt + clampedH).coerceAtMost(1f)
                                    val adjW = ((nb - nt) * normRatio).coerceIn(minSpan, 1f)
                                    if (activeHandle == 2) nl = (nr - adjW).coerceAtLeast(0f) else nr = (nl + adjW).coerceAtMost(1f)
                                }
                                6, 7 -> {
                                    val midY = (nt + nb) / 2f
                                    val halfH = (desiredH / 2f).coerceAtMost(min(midY, 1f - midY))
                                    nt = midY - halfH
                                    nb = midY + halfH
                                    val adjW = ((nb - nt) * normRatio).coerceIn(minSpan, 1f)
                                    if (activeHandle == 6) nl = (nr - adjW).coerceAtLeast(0f) else nr = (nl + adjW).coerceAtMost(1f)
                                }
                            }
                        }

                        latestOnCropChange(nl, nt, nr, nb)
                    }
                )
            }
    ) {
        val l = imageRect.left + left * imageRect.width
        val t = imageRect.top + top * imageRect.height
        val r = imageRect.left + right * imageRect.width
        val b = imageRect.top + bottom * imageRect.height
        val cw = r - l
        val ch = b - t

        // Dimmed outside mask
        val scrim = Color.Black.copy(alpha = 0.62f)
        drawRect(scrim, Offset(imageRect.left, imageRect.top), Size(imageRect.width, t - imageRect.top))
        drawRect(scrim, Offset(imageRect.left, b), Size(imageRect.width, imageRect.bottom - b))
        drawRect(scrim, Offset(imageRect.left, t), Size(l - imageRect.left, ch))
        drawRect(scrim, Offset(r, t), Size(imageRect.right - r, ch))

        // Rule-of-thirds gridlines
        val gridColor = Color.White.copy(alpha = 0.35f)
        val gridStroke = 0.8.dp.toPx()
        for (i in 1..2) {
            val gx = l + cw * (i / 3f)
            drawLine(gridColor, Offset(gx, t), Offset(gx, b), strokeWidth = gridStroke)
            val gy = t + ch * (i / 3f)
            drawLine(gridColor, Offset(l, gy), Offset(r, gy), strokeWidth = gridStroke)
        }

        // Crisp outer frame
        drawRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(l, t),
            size = Size(cw, ch),
            style = Stroke(width = 1.2.dp.toPx())
        )

        // L-shaped corner brackets
        val arm = min(22.dp.toPx(), min(cw, ch) * 0.32f)
        val bracketStroke = 3.2.dp.toPx()
        val cap = androidx.compose.ui.graphics.StrokeCap.Round
        val tlColor = if (activeHandle == 0) accent else Color.White
        val trColor = if (activeHandle == 1) accent else Color.White
        val blColor = if (activeHandle == 2) accent else Color.White
        val brColor = if (activeHandle == 3) accent else Color.White

        drawLine(tlColor, Offset(l, t), Offset(l + arm, t), strokeWidth = bracketStroke, cap = cap)
        drawLine(tlColor, Offset(l, t), Offset(l, t + arm), strokeWidth = bracketStroke, cap = cap)

        drawLine(trColor, Offset(r, t), Offset(r - arm, t), strokeWidth = bracketStroke, cap = cap)
        drawLine(trColor, Offset(r, t), Offset(r, t + arm), strokeWidth = bracketStroke, cap = cap)

        drawLine(blColor, Offset(l, b), Offset(l + arm, b), strokeWidth = bracketStroke, cap = cap)
        drawLine(blColor, Offset(l, b), Offset(l, b - arm), strokeWidth = bracketStroke, cap = cap)

        drawLine(brColor, Offset(r, b), Offset(r - arm, b), strokeWidth = bracketStroke, cap = cap)
        drawLine(brColor, Offset(r, b), Offset(r, b - arm), strokeWidth = bracketStroke, cap = cap)

        // Edge midpoint pill bars
        val edgeArm = min(14.dp.toPx(), min(cw, ch) * 0.22f)
        val mx = (l + r) / 2f
        val my = (t + b) / 2f
        drawLine(if (activeHandle == 4) accent else Color.White, Offset(mx - edgeArm / 2f, t), Offset(mx + edgeArm / 2f, t), strokeWidth = bracketStroke, cap = cap)
        drawLine(if (activeHandle == 5) accent else Color.White, Offset(mx - edgeArm / 2f, b), Offset(mx + edgeArm / 2f, b), strokeWidth = bracketStroke, cap = cap)
        drawLine(if (activeHandle == 6) accent else Color.White, Offset(l, my - edgeArm / 2f), Offset(l, my + edgeArm / 2f), strokeWidth = bracketStroke, cap = cap)
        drawLine(if (activeHandle == 7) accent else Color.White, Offset(r, my - edgeArm / 2f), Offset(r, my + edgeArm / 2f), strokeWidth = bracketStroke, cap = cap)
    }
}

private fun computeFittedImageRect(boxSize: Size, imgW: Float, imgH: Float): Rect {
    if (boxSize.width <= 1f || boxSize.height <= 1f || imgW <= 0f || imgH <= 0f) {
        return Rect(0f, 0f, boxSize.width, boxSize.height)
    }
    val scale = min(boxSize.width / imgW, boxSize.height / imgH)
    val drawnW = imgW * scale
    val drawnH = imgH * scale
    val left = (boxSize.width - drawnW) / 2f
    val top = (boxSize.height - drawnH) / 2f
    return Rect(left, top, left + drawnW, top + drawnH)
}

private fun decodeRotatedBitmap(file: File, rotationDegrees: Float): Bitmap? {
    if (!file.exists() || file.length() == 0L) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 1280) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
    if (rotationDegrees == 0f) return bmp

    val matrix = Matrix().apply { postRotate(rotationDegrees) }
    val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
    if (rotated != bmp) bmp.recycle()
    return rotated
}
