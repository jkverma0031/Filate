package com.chiezy.filemanager.ui.editor

import android.graphics.Bitmap
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BorderOuter
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import com.chiezy.filemanager.ui.components.UnifiedSaveDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class EditorTab(val label: String, val icon: ImageVector) {
    CROP("Crop", Icons.Rounded.Crop),
    ADJUST("Adjust", Icons.Rounded.Tune),
    FILTERS("Filters", Icons.Rounded.AutoFixHigh),
    TEXT("Text", Icons.Rounded.TextFields),
    DRAW("Markup", Icons.Rounded.Brush),
    FRAME("Frame", Icons.Rounded.BorderOuter)
}

@Composable
fun ImageEditorScreen(
    filePath: String,
    onNavigateBack: () -> Unit,
    onImageSaved: (savedPath: String) -> Unit = { onNavigateBack() }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var thumbBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var editState by remember { mutableStateOf(ImageEditState()) }
    val undoStack = remember { mutableStateListOf<ImageEditState>() }
    val redoStack = remember { mutableStateListOf<ImageEditState>() }

    val isBlankCanvas = remember(filePath) { filePath.isBlank() || filePath.startsWith("blank:") }
    val isTemporaryCacheInput = remember(filePath) { isBlankCanvas || filePath.startsWith(context.cacheDir.absolutePath) }

    var activeTab by remember { mutableStateOf(EditorTab.CROP) }
    var activeAdjust by remember { mutableStateOf(AdjustParam.BRIGHTNESS) }
    var isComparingOriginal by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val initialName = remember(filePath, isBlankCanvas) {
        if (isBlankCanvas) "Filate_Canvas_${System.currentTimeMillis() % 10000}"
        else "${File(filePath).nameWithoutExtension}_edited"
    }
    var exportFileName by remember(initialName) { mutableStateOf(initialName) }
    var exportDestDir by remember(filePath, isTemporaryCacheInput) {
        mutableStateOf(
            if (!isTemporaryCacheInput) {
                File(filePath).parentFile ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            } else {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            }
        )
    }

    var viewZoom by remember { mutableFloatStateOf(1f) }
    var viewPanX by remember { mutableFloatStateOf(0f) }
    var viewPanY by remember { mutableFloatStateOf(0f) }

    var drawColor by remember { mutableStateOf(DrawPalette.first()) }
    var drawWidthFraction by remember { mutableFloatStateOf(0.012f) }
    var brushStyle by remember { mutableStateOf(BrushStyle.PEN) }
    var liveStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    var selectedTextId by remember { mutableStateOf<Long?>(null) }
    var showTextDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var draftRenameValue by remember { mutableStateOf("") }
    var editingTextId by remember { mutableStateOf<Long?>(null) }
    var draftTextValue by remember { mutableStateOf("") }

    fun pushState(next: ImageEditState, recordUndo: Boolean = true) {
        if (next == editState) return
        if (recordUndo) {
            undoStack.add(editState)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        editState = next
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(editState)
            editState = undoStack.removeAt(undoStack.lastIndex)
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(editState)
            editState = redoStack.removeAt(redoStack.lastIndex)
        }
    }

    LaunchedEffect(filePath) {
        isLoading = true
        val full = ImageEditEngine.loadOrientedBitmap(filePath, maxDimension = 1600)
        val thumb = withContext(Dispatchers.IO) {
            full?.let { bmp ->
                val scale = min(140f / bmp.width, 140f / bmp.height).coerceAtMost(1f)
                Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }
        }
        previewBitmap = full
        thumbBitmap = thumb
        isLoading = false
    }

    BackHandler(enabled = true) {
        when {
            showTextDialog -> showTextDialog = false
            showFolderPicker -> showFolderPicker = false
            showSaveDialog -> showSaveDialog = false
            editState.hasChanges -> showDiscardDialog = true
            else -> onNavigateBack()
        }
    }

    val liveColorMatrix = remember(editState, isComparingOriginal) {
        if (isComparingOriginal) ColorMatrix()
        else ColorMatrix(ImageEditEngine.buildAndroidColorMatrix(editState).array)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
    ) {
        // ── Top Studio Header ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel)
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (editState.hasChanges) showDiscardDialog = true else onNavigateBack() },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        draftRenameValue = exportFileName
                        showRenameDialog = true
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = exportFileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Rounded.Edit, contentDescription = "Rename Image", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(14.dp))
            }

            IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty(), modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(19.dp), tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f))
            }

            IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty(), modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", modifier = Modifier.size(19.dp), tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f))
            }

            if (!isBlankCanvas) {
                IconButton(
                    onClick = {},
                    modifier = Modifier
                        .size(34.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isComparingOriginal = true
                                waitForUpOrCancellation()
                                isComparingOriginal = false
                            }
                        }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Compare,
                        contentDescription = "Hold to Compare Original",
                        modifier = Modifier.size(19.dp),
                        tint = if (isComparingOriginal) StudioAccent else Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Button(
                onClick = { showSaveDialog = true },
                enabled = previewBitmap != null && !isSaving,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text("Save", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }

        // ── Center Studio Canvas ──
        val canZoomPan = activeTab != EditorTab.DRAW && activeTab != EditorTab.CROP && activeTab != EditorTab.TEXT
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp)
                .then(
                    if (canZoomPan) {
                        Modifier
                            .pointerInput(activeTab) {
                                detectTapGestures(onDoubleTap = {
                                    viewZoom = 1f
                                    viewPanX = 0f
                                    viewPanY = 0f
                                })
                            }
                            .pointerInput(activeTab) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        if (event.changes.size >= 2) {
                                            val zoom = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            viewZoom = (viewZoom * zoom).coerceIn(1f, 4f)
                                            if (viewZoom > 1.02f) {
                                                viewPanX += pan.x
                                                viewPanY += pan.y
                                            } else {
                                                viewPanX = 0f
                                                viewPanY = 0f
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            val bmp = previewBitmap
            if (isLoading) {
                CircularProgressIndicator(color = StudioAccent)
            } else if (bmp == null) {
                Text("Unable to load image", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
            } else {
                val quarterTurns = ((editState.rotationQuarterTurns % 4) + 4) % 4
                val isSwapped = quarterTurns % 2 == 1
                val hasCrop = !isComparingOriginal && activeTab != EditorTab.CROP &&
                    (editState.cropLeft > 0.002f || editState.cropTop > 0.002f ||
                        editState.cropRight < 0.998f || editState.cropBottom < 0.998f)
                val cropWFrac = if (hasCrop) (editState.cropRight - editState.cropLeft).coerceIn(0.05f, 1f) else 1f
                val cropHFrac = if (hasCrop) (editState.cropBottom - editState.cropTop).coerceIn(0.05f, 1f) else 1f
                val baseW = (if (isSwapped) bmp.height else bmp.width).toFloat()
                val baseH = (if (isSwapped) bmp.width else bmp.height).toFloat()
                val effectiveW = baseW * cropWFrac
                val effectiveH = baseH * cropHFrac

                val displayBitmap = remember(
                    bmp, hasCrop, editState.cropLeft, editState.cropTop, editState.cropRight, editState.cropBottom, quarterTurns
                ) {
                    if (!hasCrop) bmp else {
                        val rotBmp = if (quarterTurns == 0) bmp else {
                            val m = android.graphics.Matrix().apply { postRotate(quarterTurns * 90f) }
                            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                        }
                        val cx = (editState.cropLeft * rotBmp.width).toInt().coerceIn(0, rotBmp.width - 1)
                        val cy = (editState.cropTop * rotBmp.height).toInt().coerceIn(0, rotBmp.height - 1)
                        val cw = (cropWFrac * rotBmp.width).toInt().coerceIn(1, rotBmp.width - cx)
                        val ch = (cropHFrac * rotBmp.height).toInt().coerceIn(1, rotBmp.height - cy)
                        Bitmap.createBitmap(rotBmp, cx, cy, cw, ch)
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = viewZoom
                            scaleY = viewZoom
                            translationX = viewPanX
                            translationY = viewPanY
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val prelimFit = min(maxW / effectiveW, maxH / effectiveH)
                    val minPrelimSide = min(effectiveW * prelimFit, effectiveH * prelimFit)
                    val padPx = if (!isComparingOriginal && editState.framePaddingFraction > 0.001f) {
                        editState.framePaddingFraction * minPrelimSide
                    } else 0f
                    val innerScale = min(
                        (maxW - padPx * 2f).coerceAtLeast(1f) / effectiveW,
                        (maxH - padPx * 2f).coerceAtLeast(1f) / effectiveH
                    )
                    val innerW = effectiveW * innerScale
                    val innerH = effectiveH * innerScale
                    val outerW = innerW + padPx * 2f
                    val outerH = innerH + padPx * 2f
                    val density = LocalDensity.current
                    val framePadDp = with(density) { padPx.toDp() }
                    val cornerDp = with(density) { (editState.cornerRadiusFraction * min(innerW, innerH) * 0.25f).toDp() }
                    val straightenFillScale = if (isComparingOriginal) 1f else {
                        ImageEditEngine.computeStraightenFillScale(innerW, innerH, editState.straightenDegrees)
                    }

                    Box(
                        modifier = Modifier
                            .size(width = with(density) { outerW.toDp() }, height = with(density) { outerH.toDp() })
                            .background(if (!isComparingOriginal && editState.framePaddingFraction > 0.001f) editState.frameColor else Color.Transparent)
                            .padding(framePadDp)
                            .clip(RoundedCornerShape(if (!isComparingOriginal) cornerDp else 4.dp))
                    ) {
                        val imageBitmap = remember(displayBitmap) { displayBitmap.asImageBitmap() }
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Edited Preview",
                            contentScale = ContentScale.FillBounds,
                            colorFilter = ColorFilter.colorMatrix(liveColorMatrix),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = (if (hasCrop) 0f else quarterTurns * 90f) + if (isComparingOriginal) 0f else editState.straightenDegrees
                                    val flipX = if (!isComparingOriginal && editState.flipHorizontal) -1f else 1f
                                    val flipY = if (!isComparingOriginal && editState.flipVertical) -1f else 1f
                                    scaleX = flipX * straightenFillScale
                                    scaleY = flipY * straightenFillScale
                                }
                        )

                        // Live Vignette Overlay
                        if (!isComparingOriginal && editState.vignette > 0.01f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = maxOf(size.width, size.height) * 0.85f
                                drawRect(
                                    brush = Brush.radialGradient(
                                        0.45f to Color.Transparent,
                                        1f to Color.Black.copy(alpha = (editState.vignette * 0.78f).coerceIn(0f, 0.85f)),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = r
                                    )
                                )
                            }
                        }

                        // Live Markup Strokes, Shapes & Privacy Mosaic Preview
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (activeTab == EditorTab.DRAW && !isComparingOriginal) {
                                        Modifier.pointerInput(activeTab, drawColor, drawWidthFraction, brushStyle) {
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    val nx = (start.x / size.width).coerceIn(0f, 1f)
                                                    val ny = (start.y / size.height).coerceIn(0f, 1f)
                                                    liveStrokePoints = listOf(Offset(nx, ny), Offset((nx + 0.001f).coerceIn(0f, 1f), ny))
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                                    liveStrokePoints = if (brushStyle in setOf(BrushStyle.ARROW, BrushStyle.RECT, BrushStyle.CIRCLE)) {
                                                        listOf(liveStrokePoints.first(), Offset(nx, ny))
                                                    } else {
                                                        liveStrokePoints + Offset(nx, ny)
                                                    }
                                                },
                                                onDragEnd = {
                                                    if (liveStrokePoints.size >= 2) {
                                                        val finished = DrawStroke(
                                                            points = liveStrokePoints,
                                                            color = drawColor,
                                                            strokeWidthFraction = drawWidthFraction,
                                                            style = brushStyle
                                                        )
                                                        pushState(editState.copy(strokes = editState.strokes + finished))
                                                    }
                                                    liveStrokePoints = emptyList()
                                                },
                                                onDragCancel = { liveStrokePoints = emptyList() }
                                            )
                                        }
                                    } else Modifier
                                )
                        ) {
                            if (!isComparingOriginal) {
                                val minDim = min(size.width, size.height)
                                val allStrokes = if (liveStrokePoints.size >= 2) {
                                    editState.strokes + DrawStroke(liveStrokePoints, drawColor, drawWidthFraction, brushStyle)
                                } else {
                                    editState.strokes
                                }
                                allStrokes.forEach { stroke ->
                                    drawStudioStroke(stroke, minDim, displayBitmap)
                                }
                            }
                        }

                        // Text Overlays with Drag + Two-Finger Pinch/Rotate
                        if (!isComparingOriginal && editState.textOverlays.isNotEmpty()) {
                            val currentOverlays by rememberUpdatedState(editState.textOverlays)
                            val currentTab by rememberUpdatedState(activeTab)
                            val boxWState = remember { mutableFloatStateOf(1f) }
                            val boxHState = remember { mutableFloatStateOf(1f) }
                            val baseFontPx = min(boxWState.floatValue, boxHState.floatValue) * 0.065f
                            val baseFontSp = with(density) { baseFontPx.toSp() }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onSizeChanged {
                                        boxWState.floatValue = it.width.toFloat().coerceAtLeast(1f)
                                        boxHState.floatValue = it.height.toFloat().coerceAtLeast(1f)
                                    }
                                    .then(
                                        if (activeTab == EditorTab.TEXT) {
                                            Modifier
                                                .pointerInput(activeTab) {
                                                    detectTapGestures { offset ->
                                                        val bw = size.width.toFloat().coerceAtLeast(1f)
                                                        val bh = size.height.toFloat().coerceAtLeast(1f)
                                                        val hit = currentOverlays.minByOrNull { ov ->
                                                            val dx = ov.xFraction * bw - offset.x
                                                            val dy = ov.yFraction * bh - offset.y
                                                            dx * dx + dy * dy
                                                        }
                                                        if (hit != null) {
                                                            val dx = abs(hit.xFraction * bw - offset.x)
                                                            val dy = abs(hit.yFraction * bh - offset.y)
                                                            if (dx < bw * 0.35f && dy < bh * 0.16f) {
                                                                if (selectedTextId == hit.id && currentTab == EditorTab.TEXT) {
                                                                    editingTextId = hit.id
                                                                    draftTextValue = hit.text
                                                                    showTextDialog = true
                                                                } else {
                                                                    selectedTextId = hit.id
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .pointerInput(activeTab) {
                                                    awaitEachGesture {
                                                        val down = awaitFirstDown(requireUnconsumed = false)
                                                        val bw = size.width.toFloat().coerceAtLeast(1f)
                                                        val bh = size.height.toFloat().coerceAtLeast(1f)
                                                        val hit = currentOverlays.minByOrNull { ov ->
                                                            val dx = ov.xFraction * bw - down.position.x
                                                            val dy = ov.yFraction * bh - down.position.y
                                                            dx * dx + dy * dy
                                                        } ?: return@awaitEachGesture

                                                        val targetId = hit.id
                                                        var dragX = hit.xFraction
                                                        var dragY = hit.yFraction
                                                        var curScale = hit.scale
                                                        var curRot = hit.rotationDegrees
                                                        var recordedUndo = false

                                                        do {
                                                            val event = awaitPointerEvent()
                                                            val pressed = event.changes.filter { it.pressed }
                                                            if (pressed.isNotEmpty()) {
                                                                if (!recordedUndo) {
                                                                    selectedTextId = targetId
                                                                    undoStack.add(editState)
                                                                    if (undoStack.size > 40) undoStack.removeAt(0)
                                                                    redoStack.clear()
                                                                    recordedUndo = true
                                                                }
                                                                val pan = event.calculatePan()
                                                                val zoom = if (pressed.size >= 2) event.calculateZoom() else 1f
                                                                val rot = if (pressed.size >= 2) event.calculateRotation() else 0f

                                                                dragX = (dragX + pan.x / bw).coerceIn(0.05f, 0.95f)
                                                                dragY = (dragY + pan.y / bh).coerceIn(0.05f, 0.95f)
                                                                curScale = (curScale * zoom).coerceIn(0.5f, 2.8f)
                                                                curRot = (curRot + rot) % 360f

                                                                editState = editState.copy(
                                                                    textOverlays = editState.textOverlays.map {
                                                                        if (it.id == targetId) {
                                                                            it.copy(
                                                                                xFraction = dragX,
                                                                                yFraction = dragY,
                                                                                scale = curScale,
                                                                                rotationDegrees = curRot
                                                                            )
                                                                        } else it
                                                                    }
                                                                )
                                                                event.changes.forEach { it.consume() }
                                                            }
                                                        } while (event.changes.any { it.pressed })
                                                    }
                                                }
                                        } else Modifier
                                    )
                            ) {
                                editState.textOverlays.forEach { overlay ->
                                    val isSelected = overlay.id == selectedTextId
                                    val renderedText = if (overlay.font == EditorTextFont.POSTER) overlay.text.uppercase() else overlay.text
                                    val fontFamily = when (overlay.font) {
                                        EditorTextFont.EDITORIAL, EditorTextFont.ITALIC -> FontFamily.Serif
                                        EditorTextFont.TECH -> FontFamily.Monospace
                                        else -> FontFamily.SansSerif
                                    }
                                    val fontWeight = when (overlay.font) {
                                        EditorTextFont.ELEGANT -> FontWeight.Medium
                                        EditorTextFont.POSTER -> FontWeight.ExtraBold
                                        else -> FontWeight.Bold
                                    }
                                    val fontStyle = if (overlay.font == EditorTextFont.ITALIC) FontStyle.Italic else FontStyle.Normal
                                    val textAlign = when (overlay.align) {
                                        EditorTextAlign.LEFT -> TextAlign.Start
                                        EditorTextAlign.CENTER -> TextAlign.Center
                                        EditorTextAlign.RIGHT -> TextAlign.End
                                    }
                                    val realBorder = overlay.borderColor?.let { BorderStroke(1.8.dp, it) }
                                    val showRefOutline = overlay.borderColor == null && isSelected && activeTab == EditorTab.TEXT
                                    val padH = (baseFontPx * overlay.scale * 0.42f).coerceIn(6f, 28f)
                                    val padV = (baseFontPx * overlay.scale * 0.24f).coerceIn(4f, 18f)

                                    Box(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    (overlay.xFraction * boxWState.floatValue).roundToInt(),
                                                    (overlay.yFraction * boxHState.floatValue).roundToInt()
                                                )
                                            }
                                            .graphicsLayer {
                                                translationX = -size.width / 2f
                                                translationY = -size.height / 2f
                                                rotationZ = overlay.rotationDegrees
                                            }
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(overlay.fillColor ?: Color.Transparent, RoundedCornerShape(8.dp))
                                            .then(
                                                if (realBorder != null) {
                                                    Modifier.border(realBorder, RoundedCornerShape(8.dp))
                                                } else if (showRefOutline) {
                                                    Modifier.drawBehind {
                                                        drawRoundRect(
                                                            color = Color.White.copy(alpha = 0.55f),
                                                            cornerRadius = CornerRadius(8.dp.toPx()),
                                                            style = Stroke(
                                                                width = 1.dp.toPx(),
                                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                                            )
                                                        )
                                                    }
                                                } else Modifier
                                            )
                                            .padding(horizontal = with(density) { padH.toDp() }, vertical = with(density) { padV.toDp() })
                                    ) {
                                        Text(
                                            text = renderedText,
                                            color = overlay.color,
                                            fontWeight = fontWeight,
                                            fontStyle = fontStyle,
                                            fontFamily = fontFamily,
                                            textAlign = textAlign,
                                            letterSpacing = if (overlay.font == EditorTextFont.POSTER) 1.6.sp else 0.sp,
                                            fontSize = (baseFontSp.value * overlay.scale).coerceIn(10f, 72f).sp,
                                            style = if (overlay.hasShadow && overlay.fillColor == null) {
                                                TextStyle(shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), offset = Offset(0f, 3f), blurRadius = 6f))
                                            } else TextStyle.Default
                                        )
                                    }
                                }
                            }
                        }

                        // Interactive Crop Overlay
                        if (activeTab == EditorTab.CROP && !isComparingOriginal) {
                            CropOverlay(
                                left = editState.cropLeft,
                                top = editState.cropTop,
                                right = editState.cropRight,
                                bottom = editState.cropBottom,
                                aspectRatio = editState.cropAspect.ratio,
                                imageAspect = baseW / baseH,
                                onCropChange = { l, t, r, b ->
                                    editState = editState.copy(cropLeft = l, cropTop = t, cropRight = r, cropBottom = b)
                                },
                                onCropDragStart = {
                                    undoStack.add(editState)
                                    if (undoStack.size > 40) undoStack.removeAt(0)
                                    redoStack.clear()
                                }
                            )
                        }
                    }
                }
            }
        }

        // ── Edge-to-Edge Flush Bottom Studio Dock ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel)
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.12f))
            )
            Spacer(modifier = Modifier.height(10.dp))

            val bmpForAspect = previewBitmap
            val currentImgAspect = if (bmpForAspect != null) {
                val qt = ((editState.rotationQuarterTurns % 4) + 4) % 4
                val sw = qt % 2 == 1
                val ew = (if (sw) bmpForAspect.height else bmpForAspect.width).toFloat()
                val eh = (if (sw) bmpForAspect.width else bmpForAspect.height).toFloat()
                (ew / eh).coerceAtLeast(0.1f)
            } else 1f

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "editorTabDeck"
            ) { tab ->
                when (tab) {
                    EditorTab.CROP -> CropDeck(
                        state = editState,
                        onSelectAspect = { aspect -> pushState(applyAspectCrop(editState, aspect, currentImgAspect)) },
                        onRotateLeft = { pushState(editState.copy(rotationQuarterTurns = (editState.rotationQuarterTurns + 3) % 4)) },
                        onRotateRight = { pushState(editState.copy(rotationQuarterTurns = (editState.rotationQuarterTurns + 1) % 4)) },
                        onFlipH = { pushState(editState.copy(flipHorizontal = !editState.flipHorizontal)) },
                        onFlipV = { pushState(editState.copy(flipVertical = !editState.flipVertical)) },
                        onStraightenChange = { deg -> editState = editState.copy(straightenDegrees = deg) },
                        onResetCrop = {
                            pushState(
                                editState.copy(
                                    cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f,
                                    cropAspect = CropAspectRatio.FREE, straightenDegrees = 0f
                                )
                            )
                        },
                        onDoneCrop = { activeTab = EditorTab.ADJUST }
                    )

                    EditorTab.ADJUST -> AdjustDeck(
                        state = editState,
                        activeParam = activeAdjust,
                        onSelectParam = { activeAdjust = it },
                        onAutoEnhance = {
                            pushState(
                                editState.copy(
                                    brightness = 0.05f,
                                    contrast = 0.16f,
                                    highlights = -0.10f,
                                    shadows = 0.14f,
                                    vibrance = 0.18f,
                                    sharpness = 0.15f
                                )
                            )
                        },
                        onValueChange = { param, value ->
                            editState = when (param) {
                                AdjustParam.BRIGHTNESS -> editState.copy(brightness = value)
                                AdjustParam.CONTRAST -> editState.copy(contrast = value)
                                AdjustParam.HIGHLIGHTS -> editState.copy(highlights = value)
                                AdjustParam.SHADOWS -> editState.copy(shadows = value)
                                AdjustParam.SATURATION -> editState.copy(saturation = value)
                                AdjustParam.VIBRANCE -> editState.copy(vibrance = value)
                                AdjustParam.WARMTH -> editState.copy(warmth = value)
                                AdjustParam.TINT -> editState.copy(tint = value)
                                AdjustParam.SHARPNESS -> editState.copy(sharpness = value)
                                AdjustParam.FADE -> editState.copy(fade = value)
                                AdjustParam.VIGNETTE -> editState.copy(vignette = value)
                            }
                        },
                        onResetParam = { param ->
                            val next = when (param) {
                                AdjustParam.BRIGHTNESS -> editState.copy(brightness = 0f)
                                AdjustParam.CONTRAST -> editState.copy(contrast = 0f)
                                AdjustParam.HIGHLIGHTS -> editState.copy(highlights = 0f)
                                AdjustParam.SHADOWS -> editState.copy(shadows = 0f)
                                AdjustParam.SATURATION -> editState.copy(saturation = 0f)
                                AdjustParam.VIBRANCE -> editState.copy(vibrance = 0f)
                                AdjustParam.WARMTH -> editState.copy(warmth = 0f)
                                AdjustParam.TINT -> editState.copy(tint = 0f)
                                AdjustParam.SHARPNESS -> editState.copy(sharpness = 0f)
                                AdjustParam.FADE -> editState.copy(fade = 0f)
                                AdjustParam.VIGNETTE -> editState.copy(vignette = 0f)
                            }
                            pushState(next)
                        }
                    )

                    EditorTab.FILTERS -> FiltersDeck(
                        thumbBitmap = thumbBitmap,
                        activePreset = editState.preset,
                        intensity = editState.presetIntensity,
                        onSelectPreset = { preset -> pushState(editState.copy(preset = preset)) },
                        onIntensityChange = { intensity -> editState = editState.copy(presetIntensity = intensity) }
                    )

                    EditorTab.TEXT -> TextDeck(
                        selectedOverlay = editState.textOverlays.firstOrNull { it.id == selectedTextId },
                        onAddText = {
                            editingTextId = null
                            draftTextValue = ""
                            showTextDialog = true
                        },
                        onEditSelected = { overlay ->
                            editingTextId = overlay.id
                            draftTextValue = overlay.text
                            showTextDialog = true
                        },
                        onDeleteSelected = { id ->
                            pushState(editState.copy(textOverlays = editState.textOverlays.filterNot { it.id == id }))
                            selectedTextId = null
                        },
                        onUpdateSelected = { updated ->
                            editState = editState.copy(
                                textOverlays = editState.textOverlays.map { if (it.id == updated.id) updated else it }
                            )
                        },
                        onDoneText = {
                            selectedTextId = null
                            activeTab = EditorTab.CROP
                        }
                    )

                    EditorTab.DRAW -> DrawDeck(
                        selectedColor = drawColor,
                        brushStyle = brushStyle,
                        strokeWidthFraction = drawWidthFraction,
                        hasStrokes = editState.strokes.isNotEmpty(),
                        onSelectColor = { drawColor = it },
                        onSelectStyle = { brushStyle = it },
                        onStrokeWidthChange = { drawWidthFraction = it },
                        onUndoStroke = {
                            if (editState.strokes.isNotEmpty()) {
                                pushState(editState.copy(strokes = editState.strokes.dropLast(1)))
                            }
                        },
                        onClearStrokes = { pushState(editState.copy(strokes = emptyList())) },
                        onDoneDraw = { activeTab = EditorTab.CROP }
                    )

                    EditorTab.FRAME -> FrameDeck(
                        paddingFraction = editState.framePaddingFraction,
                        cornerRadiusFraction = editState.cornerRadiusFraction,
                        frameColor = editState.frameColor,
                        onPaddingChange = { editState = editState.copy(framePaddingFraction = it) },
                        onCornerChange = { editState = editState.copy(cornerRadiusFraction = it) },
                        onColorSelect = { pushState(editState.copy(frameColor = it)) },
                        onDoneFrame = { activeTab = EditorTab.CROP }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.09f))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0D0F15))
            ) {
                EditorTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (selected) StudioAccent.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { activeTab = tab }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) StudioAccent else Color.White.copy(alpha = 0.62f),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) StudioAccent else Color.White.copy(alpha = 0.62f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    // ── Add / Edit Text Dialog ──
    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            containerColor = StudioPanel,
            titleContentColor = Color.White,
            title = { Text(if (editingTextId == null) "Add Text" else "Edit Text", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = draftTextValue,
                    onValueChange = { draftTextValue = it },
                    placeholder = { Text("Type something...", color = Color.White.copy(alpha = 0.45f)) },
                    singleLine = false,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = StudioAccent,
                        focusedBorderColor = StudioAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedContainerColor = StudioSurface,
                        unfocusedContainerColor = StudioSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = draftTextValue.trim()
                        if (trimmed.isNotEmpty()) {
                            if (editingTextId == null) {
                                val newId = System.currentTimeMillis()
                                val overlay = TextOverlay(
                                    id = newId,
                                    text = trimmed,
                                    color = if (isBlankCanvas) Color(0xFF111111) else Color.White,
                                    fillColor = if (isBlankCanvas) null else Color(0xCC000000)
                                )
                                pushState(editState.copy(textOverlays = editState.textOverlays + overlay))
                                selectedTextId = newId
                            } else {
                                pushState(
                                    editState.copy(
                                        textOverlays = editState.textOverlays.map {
                                            if (it.id == editingTextId) it.copy(text = trimmed) else it
                                        }
                                    )
                                )
                            }
                        }
                        showTextDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black)
                ) { Text("Done", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) { Text("Cancel", color = Color.White.copy(alpha = 0.7f)) }
            }
        )
    }

    // ── Save Dialog ──
    if (showSaveDialog) {
        val destDisplay = exportDestDir.absolutePath
            .replace(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage")
        UnifiedSaveDialog(
            title = "Save Image",
            fileNameLabel = "File Name",
            fileName = exportFileName,
            onFileNameChange = { exportFileName = it },
            destinationDisplay = destDisplay,
            onChangeDestination = { showFolderPicker = true },
            isSaving = isSaving,
            primaryButtonLabel = "Save as Copy",
            onPrimarySave = {
                scope.launch {
                    isSaving = true
                    val keepPng = File(filePath).extension.equals("png", true)
                    val res = ImageEditEngine.saveEditedImage(
                        context = context,
                        sourcePath = filePath,
                        state = editState,
                        overwriteOriginal = false,
                        customOutputDir = exportDestDir,
                        customFileName = exportFileName,
                        forcePng = keepPng
                    )
                    isSaving = false
                    showSaveDialog = false
                    res.onSuccess { out ->
                        Toast.makeText(context, "Saved: ${out.name}", Toast.LENGTH_LONG).show()
                        onImageSaved(out.absolutePath)
                    }.onFailure { err ->
                        Toast.makeText(context, "Save failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            secondaryButtonLabel = if (!isTemporaryCacheInput) "Save & Replace" else null,
            onSecondarySave = if (!isTemporaryCacheInput) {
                {
                    scope.launch {
                        isSaving = true
                        val res = ImageEditEngine.saveEditedImage(
                            context = context,
                            sourcePath = filePath,
                            state = editState,
                            overwriteOriginal = true
                        )
                        isSaving = false
                        showSaveDialog = false
                        res.onSuccess { out ->
                            Toast.makeText(context, "Saved: ${out.name}", Toast.LENGTH_LONG).show()
                            onImageSaved(out.absolutePath)
                        }.onFailure { err ->
                            Toast.makeText(context, "Save failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } else null,
            onDismiss = { showSaveDialog = false }
        )
    }

    if (showFolderPicker) {
        StorageFolderPickerDialog(
            title = "Select Image Save Location",
            initialPath = exportDestDir.absolutePath,
            onDismiss = { showFolderPicker = false },
            onFolderSelected = { picked ->
                exportDestDir = picked
                showFolderPicker = false
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = StudioPanel,
            titleContentColor = Color.White,
            title = { Text("Rename Image", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = draftRenameValue,
                    onValueChange = { draftRenameValue = it },
                    label = { Text("File Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = StudioAccent,
                        focusedBorderColor = StudioAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedContainerColor = StudioSurface,
                        unfocusedContainerColor = StudioSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = draftRenameValue.trim()
                        if (trimmed.isNotBlank()) exportFileName = trimmed
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black)
                ) { Text("Done", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel", color = Color.White) }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = StudioPanel,
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.8f),
            title = { Text("Discard Changes?", fontWeight = FontWeight.Bold) },
            text = { Text("You have unsaved edits. Discard them and exit?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing", color = StudioAccent) }
            }
        )
    }
}

private fun DrawScope.drawStudioStroke(stroke: DrawStroke, minDim: Float, sampleBitmap: Bitmap) {
    if (stroke.points.size < 2) return
    val baseW = (stroke.strokeWidthFraction * minDim).coerceAtLeast(3f)
    val first = stroke.points.first()
    val last = stroke.points.last()
    val sx = first.x * size.width
    val sy = first.y * size.height
    val ex = last.x * size.width
    val ey = last.y * size.height

    when (stroke.style) {
        BrushStyle.PIXELATE -> {
            val block = (baseW * 1.4f).coerceAtLeast(10f)
            stroke.points.forEach { pt ->
                val cx = pt.x * size.width
                val cy = pt.y * size.height
                val half = baseW * 1.5f
                var bx = ((cx - half) / block).toInt() * block
                while (bx <= cx + half) {
                    var by = ((cy - half) / block).toInt() * block
                    while (by <= cy + half) {
                        val bmpX = ((bx + block / 2f) / size.width * sampleBitmap.width).toInt().coerceIn(0, sampleBitmap.width - 1)
                        val bmpY = ((by + block / 2f) / size.height * sampleBitmap.height).toInt().coerceIn(0, sampleBitmap.height - 1)
                        drawRect(
                            color = Color(sampleBitmap.getPixel(bmpX, bmpY)),
                            topLeft = Offset(bx, by),
                            size = Size(block, block)
                        )
                        by += block
                    }
                    bx += block
                }
            }
        }

        BrushStyle.ARROW -> {
            drawLine(stroke.color, Offset(sx, sy), Offset(ex, ey), baseW, StrokeCap.Round)
            val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            val headLen = baseW * 3.4f
            val a1 = angle - Math.PI / 6.0
            val a2 = angle + Math.PI / 6.0
            drawLine(stroke.color, Offset(ex, ey), Offset((ex - headLen * cos(a1)).toFloat(), (ey - headLen * sin(a1)).toFloat()), baseW, StrokeCap.Round)
            drawLine(stroke.color, Offset(ex, ey), Offset((ex - headLen * cos(a2)).toFloat(), (ey - headLen * sin(a2)).toFloat()), baseW, StrokeCap.Round)
        }

        BrushStyle.RECT -> {
            drawRoundRect(
                color = stroke.color,
                topLeft = Offset(min(sx, ex), min(sy, ey)),
                size = Size(abs(ex - sx), abs(ey - sy)),
                cornerRadius = CornerRadius(baseW * 1.2f),
                style = Stroke(baseW)
            )
        }

        BrushStyle.CIRCLE -> {
            drawOval(
                color = stroke.color,
                topLeft = Offset(min(sx, ex), min(sy, ey)),
                size = Size(abs(ex - sx), abs(ey - sy)),
                style = Stroke(baseW)
            )
        }

        BrushStyle.PEN, BrushStyle.MARKER, BrushStyle.NEON -> {
            val path = Path().apply {
                moveTo(sx, sy)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val curr = stroke.points[i]
                    val px = prev.x * size.width
                    val py = prev.y * size.height
                    val cx = curr.x * size.width
                    val cy = curr.y * size.height
                    quadraticTo(px, py, (px + cx) / 2f, (py + cy) / 2f)
                }
                lineTo(ex, ey)
            }
            when (stroke.style) {
                BrushStyle.PEN -> drawPath(path, stroke.color, style = Stroke(baseW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                BrushStyle.MARKER -> drawPath(path, stroke.color.copy(alpha = 0.42f), style = Stroke(baseW * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                BrushStyle.NEON -> {
                    drawPath(path, stroke.color.copy(alpha = 0.38f), style = Stroke(baseW * 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(path, Color.White, style = Stroke((baseW * 0.75f).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                else -> Unit
            }
        }
    }
}

private enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT,
    LEFT, RIGHT, TOP, BOTTOM, MOVE
}

@Composable
private fun CropOverlay(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    aspectRatio: Float?,
    imageAspect: Float,
    onCropChange: (Float, Float, Float, Float) -> Unit,
    onCropDragStart: () -> Unit
) {
    val curLeft by rememberUpdatedState(left)
    val curTop by rememberUpdatedState(top)
    val curRight by rememberUpdatedState(right)
    val curBottom by rememberUpdatedState(bottom)
    val curAspect by rememberUpdatedState(aspectRatio)
    val curImageAspect by rememberUpdatedState(imageAspect)
    val curOnCropChange by rememberUpdatedState(onCropChange)
    val curOnDragStart by rememberUpdatedState(onCropDragStart)

    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 30.dp.toPx() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var activeHandle: CropHandle? = null
                var dragL = 0f
                var dragT = 0f
                var dragR = 1f
                var dragB = 1f

                detectDragGestures(
                    onDragStart = { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        dragL = curLeft
                        dragT = curTop
                        dragR = curRight
                        dragB = curBottom

                        val lx = dragL * w
                        val ty = dragT * h
                        val rx = dragR * w
                        val by = dragB * h
                        val midX = (lx + rx) / 2f
                        val midY = (ty + by) / 2f

                        activeHandle = when {
                            abs(offset.x - lx) < hitRadiusPx && abs(offset.y - ty) < hitRadiusPx -> CropHandle.TOP_LEFT
                            abs(offset.x - rx) < hitRadiusPx && abs(offset.y - ty) < hitRadiusPx -> CropHandle.TOP_RIGHT
                            abs(offset.x - lx) < hitRadiusPx && abs(offset.y - by) < hitRadiusPx -> CropHandle.BOTTOM_LEFT
                            abs(offset.x - rx) < hitRadiusPx && abs(offset.y - by) < hitRadiusPx -> CropHandle.BOTTOM_RIGHT
                            abs(offset.x - midX) < hitRadiusPx && abs(offset.y - ty) < hitRadiusPx -> CropHandle.TOP
                            abs(offset.x - midX) < hitRadiusPx && abs(offset.y - by) < hitRadiusPx -> CropHandle.BOTTOM
                            abs(offset.x - lx) < hitRadiusPx && abs(offset.y - midY) < hitRadiusPx -> CropHandle.LEFT
                            abs(offset.x - rx) < hitRadiusPx && abs(offset.y - midY) < hitRadiusPx -> CropHandle.RIGHT
                            offset.x in lx..rx && offset.y in ty..by -> CropHandle.MOVE
                            else -> null
                        }
                        if (activeHandle != null) curOnDragStart()
                    },
                    onDrag = { change, dragAmount ->
                        val handle = activeHandle ?: return@detectDragGestures
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val dx = dragAmount.x / w
                        val dy = dragAmount.y / h
                        val minSpan = 0.14f

                        when (handle) {
                            CropHandle.MOVE -> {
                                val cw = dragR - dragL
                                val ch = dragB - dragT
                                dragL = (dragL + dx).coerceIn(0f, 1f - cw)
                                dragT = (dragT + dy).coerceIn(0f, 1f - ch)
                                dragR = dragL + cw
                                dragB = dragT + ch
                            }
                            CropHandle.TOP_LEFT -> {
                                dragL = (dragL + dx).coerceIn(0f, dragR - minSpan)
                                dragT = (dragT + dy).coerceIn(0f, dragB - minSpan)
                            }
                            CropHandle.TOP_RIGHT -> {
                                dragR = (dragR + dx).coerceIn(dragL + minSpan, 1f)
                                dragT = (dragT + dy).coerceIn(0f, dragB - minSpan)
                            }
                            CropHandle.BOTTOM_LEFT -> {
                                dragL = (dragL + dx).coerceIn(0f, dragR - minSpan)
                                dragB = (dragB + dy).coerceIn(dragT + minSpan, 1f)
                            }
                            CropHandle.BOTTOM_RIGHT -> {
                                dragR = (dragR + dx).coerceIn(dragL + minSpan, 1f)
                                dragB = (dragB + dy).coerceIn(dragT + minSpan, 1f)
                            }
                            CropHandle.LEFT -> dragL = (dragL + dx).coerceIn(0f, dragR - minSpan)
                            CropHandle.RIGHT -> dragR = (dragR + dx).coerceIn(dragL + minSpan, 1f)
                            CropHandle.TOP -> dragT = (dragT + dy).coerceIn(0f, dragB - minSpan)
                            CropHandle.BOTTOM -> dragB = (dragB + dy).coerceIn(dragT + minSpan, 1f)
                        }

                        val ratio = curAspect
                        if (ratio != null && handle != CropHandle.MOVE) {
                            val normRatio = ratio / curImageAspect.coerceAtLeast(0.01f)
                            val targetH = ((dragR - dragL) / normRatio).coerceIn(minSpan, 1f)
                            val clampedW = (targetH * normRatio).coerceIn(minSpan, 1f)
                            if (handle == CropHandle.TOP_LEFT || handle == CropHandle.BOTTOM_LEFT || handle == CropHandle.LEFT) {
                                dragL = (dragR - clampedW).coerceAtLeast(0f)
                            } else {
                                dragR = (dragL + clampedW).coerceAtMost(1f)
                            }
                            val finalH = ((dragR - dragL) / normRatio).coerceIn(minSpan, 1f)
                            if (handle == CropHandle.TOP_LEFT || handle == CropHandle.TOP_RIGHT || handle == CropHandle.TOP) {
                                dragT = (dragB - finalH).coerceAtLeast(0f)
                            } else {
                                dragB = (dragT + finalH).coerceAtMost(1f)
                            }
                        }

                        curOnCropChange(dragL, dragT, dragR, dragB)
                    },
                    onDragEnd = { activeHandle = null },
                    onDragCancel = { activeHandle = null }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val lx = left * w
        val ty = top * h
        val rx = right * w
        val by = bottom * h
        val cw = rx - lx
        val ch = by - ty

        val scrim = Color.Black.copy(alpha = 0.58f)
        drawRect(scrim, Offset.Zero, Size(w, ty))
        drawRect(scrim, Offset(0f, by), Size(w, h - by))
        drawRect(scrim, Offset(0f, ty), Size(lx, ch))
        drawRect(scrim, Offset(rx, ty), Size(w - rx, ch))

        drawRect(Color.White.copy(alpha = 0.9f), Offset(lx, ty), Size(cw, ch), style = Stroke(width = 1.5.dp.toPx()))

        val gridShadowColor = Color.Black.copy(alpha = 0.45f)
        val gridColor = Color.White.copy(alpha = 0.78f)
        val strokeShadow = 1.6.dp.toPx()
        val strokeThin = 1.dp.toPx()
        listOf(gridShadowColor to strokeShadow, gridColor to strokeThin).forEach { (col, sw) ->
            drawLine(col, Offset(lx + cw / 3f, ty), Offset(lx + cw / 3f, by), sw)
            drawLine(col, Offset(lx + cw * 2f / 3f, ty), Offset(lx + cw * 2f / 3f, by), sw)
            drawLine(col, Offset(lx, ty + ch / 3f), Offset(rx, ty + ch / 3f), sw)
            drawLine(col, Offset(lx, ty + ch * 2f / 3f), Offset(rx, ty + ch * 2f / 3f), sw)
        }

        val arm = 18.dp.toPx()
        val thick = 3.2.dp.toPx()
        val handleColor = StudioAccent
        drawLine(handleColor, Offset(lx, ty), Offset(lx + arm, ty), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(lx, ty), Offset(lx, ty + arm), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(rx - arm, ty), Offset(rx, ty), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(rx, ty), Offset(rx, ty + arm), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(lx, by), Offset(lx + arm, by), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(lx, by), Offset(lx, by - arm), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(rx - arm, by), Offset(rx, by), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(rx, by), Offset(rx, by - arm), thick, StrokeCap.Round)

        val bar = 14.dp.toPx()
        val midX = (lx + rx) / 2f
        val midY = (ty + by) / 2f
        drawLine(Color.White, Offset(midX - bar, ty), Offset(midX + bar, ty), thick, StrokeCap.Round)
        drawLine(Color.White, Offset(midX - bar, by), Offset(midX + bar, by), thick, StrokeCap.Round)
        drawLine(Color.White, Offset(lx, midY - bar), Offset(lx, midY + bar), thick, StrokeCap.Round)
        drawLine(Color.White, Offset(rx, midY - bar), Offset(rx, midY + bar), thick, StrokeCap.Round)
    }
}

private fun applyAspectCrop(state: ImageEditState, aspect: CropAspectRatio, imageAspect: Float): ImageEditState {
    val ratio = aspect.ratio ?: return state.copy(
        cropAspect = aspect,
        cropLeft = 0f,
        cropTop = 0f,
        cropRight = 1f,
        cropBottom = 1f
    )
    val normRatio = ratio / imageAspect.coerceAtLeast(0.01f)
    val (nw, nh) = if (normRatio >= 1f) 1f to (1f / normRatio) else normRatio to 1f
    val marginScale = 0.92f
    val w = (nw * marginScale).coerceIn(0.15f, 1f)
    val h = (nh * marginScale).coerceIn(0.15f, 1f)
    val l = ((1f - w) / 2f).coerceIn(0f, 1f - w)
    val t = ((1f - h) / 2f).coerceIn(0f, 1f - h)
    return state.copy(cropAspect = aspect, cropLeft = l, cropTop = t, cropRight = l + w, cropBottom = t + h)
}
