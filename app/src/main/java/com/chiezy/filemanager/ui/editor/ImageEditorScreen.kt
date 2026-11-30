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
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BorderOuter
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chiezy.filemanager.ui.components.CompactColorPickerRow
import com.chiezy.filemanager.ui.components.StorageFolderPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTab(val label: String, val icon: ImageVector) {
    CROP("Crop", Icons.Rounded.Crop),
    ADJUST("Adjust", Icons.Rounded.Tune),
    FILTERS("Filters", Icons.Rounded.AutoFixHigh),
    TEXT("Text", Icons.Rounded.TextFields),
    DRAW("Draw", Icons.Rounded.Brush),
    FRAME("Frame", Icons.Rounded.BorderOuter)
}

private enum class AdjustParam(val label: String, val min: Float, val max: Float) {
    BRIGHTNESS("Brightness", -1f, 1f),
    CONTRAST("Contrast", -1f, 1f),
    SATURATION("Saturation", -1f, 1f),
    WARMTH("Warmth", -1f, 1f),
    TINT("Tint", -1f, 1f),
    FADE("Fade", 0f, 1f),
    VIGNETTE("Vignette", 0f, 1f)
}

private val StudioBg = Color(0xFF090A0E)
private val StudioPanel = Color(0xFF13151D)
private val StudioSurface = Color(0xFF1D202B)
private val StudioAccent = Color(0xFF38BDF8)

private val DrawPalette = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF111827),
    Color(0xFFEF4444),
    Color(0xFF2563EB),
    Color(0xFF10B981)
)

private val TextBgPalette = listOf(
    Color(0xFF111827),
    Color(0xFFFFFFFF),
    Color(0xFFBE123C),
    Color(0xFF0369A1),
    Color(0xFFFDE68A)
)

private val FramePalette = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF111827),
    Color(0xFFF7F2E7),
    Color(0xFFBE123C),
    Color(0xFF1D4ED8)
)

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

    val isBlankCanvas = remember(filePath) {
        filePath.isBlank() || filePath.startsWith("blank:")
    }
    val isTemporaryCacheInput = remember(filePath) {
        isBlankCanvas || filePath.startsWith(context.cacheDir.absolutePath)
    }

    // Default action in Image Editor is always Cropping
    var activeTab by remember { mutableStateOf(EditorTab.CROP) }
    var activeAdjust by remember { mutableStateOf(AdjustParam.BRIGHTNESS) }
    var isComparingOriginal by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    // Save destination & name defaults (mirrors PdfStudioDialog)
    val initialName = remember(filePath, isBlankCanvas) {
        if (isBlankCanvas) {
            "Filate_Canvas_${System.currentTimeMillis() % 10000}"
        } else {
            "${File(filePath).nameWithoutExtension}_edited"
        }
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
    var exportAsPng by remember(filePath, isBlankCanvas) {
        mutableStateOf(isBlankCanvas || File(filePath).extension.equals("png", true))
    }

    // Viewport pinch-zoom & pan
    var viewZoom by remember { mutableFloatStateOf(1f) }
    var viewPanX by remember { mutableFloatStateOf(0f) }
    var viewPanY by remember { mutableFloatStateOf(0f) }

    // Drawing tool state
    var drawColor by remember { mutableStateOf(DrawPalette.first()) }
    var drawWidthFraction by remember { mutableFloatStateOf(0.012f) }
    var brushStyle by remember { mutableStateOf(BrushStyle.PEN) }
    var liveStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    // Text tool state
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
        if (isComparingOriginal) {
            ColorMatrix()
        } else {
            ColorMatrix(ImageEditEngine.buildAndroidColorMatrix(editState).array)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
    ) {
        // ── Top Studio Bar (with Editable Image Name) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel)
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (editState.hasChanges) showDiscardDialog = true else onNavigateBack()
                },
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
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Rename Image",
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(14.dp)
                )
            }

            IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty(), modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    modifier = Modifier.size(19.dp),
                    tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f)
                )
            }

            IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty(), modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Redo",
                    modifier = Modifier.size(19.dp),
                    tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f)
                )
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
                        contentDescription = "Compare Original",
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioAccent,
                    contentColor = Color.Black
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = "Save",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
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
                                detectTapGestures(
                                    onDoubleTap = {
                                        viewZoom = 1f
                                        viewPanX = 0f
                                        viewPanY = 0f
                                    }
                                )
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
                Text(
                    text = "Unable to load image",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium
                )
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
                    bmp,
                    hasCrop,
                    editState.cropLeft,
                    editState.cropTop,
                    editState.cropRight,
                    editState.cropBottom,
                    quarterTurns
                ) {
                    if (!hasCrop) {
                        bmp
                    } else {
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

                    Box(
                        modifier = Modifier
                            .size(
                                width = with(density) { outerW.toDp() },
                                height = with(density) { outerH.toDp() }
                            )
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
                                    scaleX = if (!isComparingOriginal && editState.flipHorizontal) -1f else 1f
                                    scaleY = if (!isComparingOriginal && editState.flipVertical) -1f else 1f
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

                        // Live Markup Strokes + Interactive Drawing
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
                                                    liveStrokePoints = liveStrokePoints + Offset(nx, ny)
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
                                    if (stroke.points.size >= 2) {
                                        val path = Path()
                                        val first = stroke.points.first()
                                        path.moveTo(first.x * size.width, first.y * size.height)
                                        for (i in 1 until stroke.points.size) {
                                            val prev = stroke.points[i - 1]
                                            val curr = stroke.points[i]
                                            val px = prev.x * size.width
                                            val py = prev.y * size.height
                                            val cx = curr.x * size.width
                                            val cy = curr.y * size.height
                                            path.quadraticTo(px, py, (px + cx) / 2f, (py + cy) / 2f)
                                        }
                                        val last = stroke.points.last()
                                        path.lineTo(last.x * size.width, last.y * size.height)

                                        val baseW = (stroke.strokeWidthFraction * minDim).coerceAtLeast(2f)
                                        when (stroke.style) {
                                            BrushStyle.PEN -> {
                                                drawPath(path, stroke.color, style = Stroke(baseW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                            }
                                            BrushStyle.MARKER -> {
                                                drawPath(path, stroke.color.copy(alpha = 0.40f), style = Stroke(baseW * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                            }
                                            BrushStyle.BRUSH -> {
                                                drawPath(path, stroke.color.copy(alpha = 0.28f), style = Stroke(baseW * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                                drawPath(path, stroke.color.copy(alpha = 0.85f), style = Stroke(baseW * 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                            }
                                            BrushStyle.NEON -> {
                                                drawPath(path, stroke.color.copy(alpha = 0.36f), style = Stroke(baseW * 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                                drawPath(path, Color.White, style = Stroke((baseW * 0.75f).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Text Overlays + Parent-Space Dragging Layer (never suffers from self-offset feedback!)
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
                                                                    activeTab = EditorTab.TEXT
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .pointerInput(activeTab) {
                                                    var dragTargetId: Long? = null
                                                    var dragX = 0.5f
                                                    var dragY = 0.5f
                                                    detectDragGestures(
                                                        onDragStart = { offset ->
                                                            val bw = size.width.toFloat().coerceAtLeast(1f)
                                                            val bh = size.height.toFloat().coerceAtLeast(1f)
                                                            val hit = currentOverlays.minByOrNull { ov ->
                                                                val dx = ov.xFraction * bw - offset.x
                                                                val dy = ov.yFraction * bh - offset.y
                                                                dx * dx + dy * dy
                                                            }
                                                            if (hit != null) {
                                                                dragTargetId = hit.id
                                                                dragX = hit.xFraction
                                                                dragY = hit.yFraction
                                                                selectedTextId = hit.id
                                                                undoStack.add(editState)
                                                                if (undoStack.size > 40) undoStack.removeAt(0)
                                                                redoStack.clear()
                                                            }
                                                        },
                                                        onDrag = { change, drag ->
                                                            val targetId = dragTargetId ?: return@detectDragGestures
                                                            change.consume()
                                                            val bw = size.width.toFloat().coerceAtLeast(1f)
                                                            val bh = size.height.toFloat().coerceAtLeast(1f)
                                                            dragX = (dragX + drag.x / bw).coerceIn(0.05f, 0.95f)
                                                            dragY = (dragY + drag.y / bh).coerceIn(0.05f, 0.95f)
                                                            editState = editState.copy(
                                                                textOverlays = editState.textOverlays.map {
                                                                    if (it.id == targetId) it.copy(xFraction = dragX, yFraction = dragY) else it
                                                                }
                                                            )
                                                        },
                                                        onDragEnd = { dragTargetId = null },
                                                        onDragCancel = { dragTargetId = null }
                                                    )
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
                                            .padding(
                                                horizontal = with(density) { padH.toDp() },
                                                vertical = with(density) { padV.toDp() }
                                            )
                                    ) {
                                        Text(
                                            text = renderedText,
                                            color = overlay.color,
                                            fontWeight = fontWeight,
                                            fontStyle = fontStyle,
                                            fontFamily = fontFamily,
                                            letterSpacing = if (overlay.font == EditorTextFont.POSTER) 1.6.sp else 0.sp,
                                            fontSize = (baseFontSp.value * overlay.scale).coerceIn(10f, 72f).sp
                                        )
                                    }
                                }
                            }
                        }

                        // Interactive Crop Overlay when Crop Tab is active
                        if (activeTab == EditorTab.CROP && !isComparingOriginal) {
                            CropOverlay(
                                left = editState.cropLeft,
                                top = editState.cropTop,
                                right = editState.cropRight,
                                bottom = editState.cropBottom,
                                aspectRatio = editState.cropAspect.ratio,
                                imageAspect = baseW / baseH,
                                onCropChange = { l, t, r, b ->
                                    editState = editState.copy(
                                        cropLeft = l,
                                        cropTop = t,
                                        cropRight = r,
                                        cropBottom = b
                                    )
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

        // ── Flush Rectangular Bottom Studio Dock (anchored above navigation bar) ──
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
                        onSelectAspect = { aspect ->
                            pushState(applyAspectCrop(editState, aspect, currentImgAspect))
                        },
                        onRotateLeft = {
                            pushState(editState.copy(rotationQuarterTurns = (editState.rotationQuarterTurns + 3) % 4))
                        },
                        onRotateRight = {
                            pushState(editState.copy(rotationQuarterTurns = (editState.rotationQuarterTurns + 1) % 4))
                        },
                        onFlipH = {
                            pushState(editState.copy(flipHorizontal = !editState.flipHorizontal))
                        },
                        onFlipV = {
                            pushState(editState.copy(flipVertical = !editState.flipVertical))
                        },
                        onStraightenChange = { deg ->
                            editState = editState.copy(straightenDegrees = deg)
                        },
                        onResetCrop = {
                            pushState(
                                editState.copy(
                                    cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f,
                                    cropAspect = CropAspectRatio.FREE, straightenDegrees = 0f
                                )
                            )
                        },
                        onDoneCrop = {
                            activeTab = EditorTab.ADJUST
                        }
                    )

                    EditorTab.ADJUST -> AdjustDeck(
                        state = editState,
                        activeParam = activeAdjust,
                        onSelectParam = { activeAdjust = it },
                        onAutoEnhance = {
                            pushState(
                                editState.copy(
                                    brightness = 0.06f,
                                    contrast = 0.18f,
                                    saturation = 0.14f,
                                    warmth = 0.06f
                                )
                            )
                        },
                        onValueChange = { param, value ->
                            editState = when (param) {
                                AdjustParam.BRIGHTNESS -> editState.copy(brightness = value)
                                AdjustParam.CONTRAST -> editState.copy(contrast = value)
                                AdjustParam.SATURATION -> editState.copy(saturation = value)
                                AdjustParam.WARMTH -> editState.copy(warmth = value)
                                AdjustParam.TINT -> editState.copy(tint = value)
                                AdjustParam.FADE -> editState.copy(fade = value)
                                AdjustParam.VIGNETTE -> editState.copy(vignette = value)
                            }
                        },
                        onResetParam = { param ->
                            val next = when (param) {
                                AdjustParam.BRIGHTNESS -> editState.copy(brightness = 0f)
                                AdjustParam.CONTRAST -> editState.copy(contrast = 0f)
                                AdjustParam.SATURATION -> editState.copy(saturation = 0f)
                                AdjustParam.WARMTH -> editState.copy(warmth = 0f)
                                AdjustParam.TINT -> editState.copy(tint = 0f)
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
                        onSelectPreset = { preset ->
                            pushState(editState.copy(preset = preset))
                        },
                        onIntensityChange = { intensity ->
                            editState = editState.copy(presetIntensity = intensity)
                        }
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
                                textOverlays = editState.textOverlays.map {
                                    if (it.id == updated.id) updated else it
                                }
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

            // ── Primary Studio Mode Tabs (Flush full-width rectangular strip) ──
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

    // ── Add / Edit Text Dialog (High-contrast white text on dark background) ──
    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            containerColor = StudioPanel,
            titleContentColor = Color.White,
            title = {
                Text(
                    text = if (editingTextId == null) "Add Text" else "Edit Text",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = draftTextValue,
                    onValueChange = { draftTextValue = it },
                    placeholder = { Text("Type something...", color = Color.White.copy(alpha = 0.45f)) },
                    singleLine = false,
                    maxLines = 3,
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
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }

    // ── Unified Save Dialog (Matching PDF Export UI; no manual JPG/PNG toggle) ──
    if (showSaveDialog) {
        val destDisplay = exportDestDir.absolutePath
            .replace(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage")
        com.chiezy.filemanager.ui.components.UnifiedSaveDialog(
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
                            Toast.makeText(context, "Saved: ${out.name}", Toast.LENGTH_SHORT).show()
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
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing", color = StudioAccent)
                }
            }
        )
    }
}

/**
 * Sleek modern minimalist studio slider — replaces M3's bulky bar-thumb slider.
 */
@Composable
private fun StudioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier
) {
    val curOnChange by rememberUpdatedState(onValueChange)
    val minV = valueRange.start
    val maxV = valueRange.endInclusive
    val span = (maxV - minV).coerceAtLeast(0.0001f)
    val norm = ((value - minV) / span).coerceIn(0f, 1f)
    val hasCenterZero = minV < 0f && maxV > 0f
    val zeroNorm = if (hasCenterZero) ((-minV) / span).coerceIn(0f, 1f) else 0f

    var isPressed by remember { mutableStateOf(false) }

    Canvas(
        modifier = modifier
            .height(28.dp)
            .pointerInput(minV, maxV) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    curOnChange(minV + frac * span)
                }
            }
            .pointerInput(minV, maxV) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isPressed = true
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        curOnChange(minV + frac * span)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        curOnChange(minV + frac * span)
                    },
                    onDragEnd = { isPressed = false },
                    onDragCancel = { isPressed = false }
                )
            }
    ) {
        val padX = 10.dp.toPx()
        val trackW = (size.width - padX * 2).coerceAtLeast(1f)
        val cy = size.height / 2f
        val trackH = 3.5.dp.toPx()

        // Background track
        drawLine(
            color = StudioSurface,
            start = Offset(padX, cy),
            end = Offset(padX + trackW, cy),
            strokeWidth = trackH,
            cap = StrokeCap.Round
        )

        // Active fill (from zero mark if bipolar, else from left)
        val startFrac = if (hasCenterZero) minOf(zeroNorm, norm) else 0f
        val endFrac = if (hasCenterZero) maxOf(zeroNorm, norm) else norm
        drawLine(
            brush = Brush.horizontalGradient(listOf(StudioAccent, Color(0xFF7DD3FC))),
            start = Offset(padX + trackW * startFrac, cy),
            end = Offset(padX + trackW * endFrac, cy),
            strokeWidth = trackH,
            cap = StrokeCap.Round
        )

        // Center zero tick dot for bipolar sliders
        if (hasCenterZero) {
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = 2.5.dp.toPx(),
                center = Offset(padX + trackW * zeroNorm, cy)
            )
        }

        // Crisp circular glowing thumb
        val thumbX = padX + trackW * norm
        val outerR = if (isPressed) 11.dp.toPx() else 9.dp.toPx()
        drawCircle(
            color = StudioAccent.copy(alpha = if (isPressed) 0.34f else 0.22f),
            radius = outerR,
            center = Offset(thumbX, cy)
        )
        drawCircle(
            color = Color.White,
            radius = if (isPressed) 7.dp.toPx() else 6.dp.toPx(),
            center = Offset(thumbX, cy)
        )
    }
}

@Composable
private fun AdjustDeck(
    state: ImageEditState,
    activeParam: AdjustParam,
    onSelectParam: (AdjustParam) -> Unit,
    onAutoEnhance: () -> Unit,
    onValueChange: (AdjustParam, Float) -> Unit,
    onResetParam: (AdjustParam) -> Unit
) {
    val currentValue = when (activeParam) {
        AdjustParam.BRIGHTNESS -> state.brightness
        AdjustParam.CONTRAST -> state.contrast
        AdjustParam.SATURATION -> state.saturation
        AdjustParam.WARMTH -> state.warmth
        AdjustParam.TINT -> state.tint
        AdjustParam.FADE -> state.fade
        AdjustParam.VIGNETTE -> state.vignette
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = activeParam.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Surface(
                    onClick = onAutoEnhance,
                    shape = CircleShape,
                    color = StudioAccent.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = StudioAccent, modifier = Modifier.size(13.dp))
                        Text("Auto", style = MaterialTheme.typography.labelSmall, color = StudioAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val displayInt = (currentValue * 100f).roundToInt()
                Text(
                    text = if (displayInt > 0) "+$displayInt" else "$displayInt",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (displayInt != 0) StudioAccent else Color.White.copy(alpha = 0.6f)
                )
                if (abs(currentValue) > 0.01f) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onResetParam(activeParam) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        StudioSlider(
            value = currentValue,
            onValueChange = { onValueChange(activeParam, it) },
            valueRange = activeParam.min..activeParam.max,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdjustParam.entries) { param ->
                val v = when (param) {
                    AdjustParam.BRIGHTNESS -> state.brightness
                    AdjustParam.CONTRAST -> state.contrast
                    AdjustParam.SATURATION -> state.saturation
                    AdjustParam.WARMTH -> state.warmth
                    AdjustParam.TINT -> state.tint
                    AdjustParam.FADE -> state.fade
                    AdjustParam.VIGNETTE -> state.vignette
                }
                val isSelected = param == activeParam
                val isModified = abs(v) > 0.01f
                Surface(
                    onClick = { onSelectParam(param) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) StudioAccent.copy(alpha = 0.18f) else StudioSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = when {
                            isSelected -> StudioAccent
                            isModified -> StudioAccent.copy(alpha = 0.4f)
                            else -> Color.Transparent
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = param.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) StudioAccent else Color.White.copy(alpha = 0.85f)
                        )
                        if (isModified) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(StudioAccent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FiltersDeck(
    thumbBitmap: Bitmap?,
    activePreset: ImageFilterPreset,
    intensity: Float,
    onSelectPreset: (ImageFilterPreset) -> Unit,
    onIntensityChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (activePreset != ImageFilterPreset.ORIGINAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Intensity", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(modifier = Modifier.width(12.dp))
                StudioSlider(
                    value = intensity,
                    onValueChange = onIntensityChange,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${(intensity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = StudioAccent
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(ImageFilterPreset.entries) { preset ->
                val selected = preset == activePreset
                val filterMatrix = remember(preset) {
                    ColorMatrix(
                        ImageEditEngine.buildAndroidColorMatrix(
                            ImageEditState(preset = preset, presetIntensity = 1f)
                        ).array
                    )
                }
                Column(
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectPreset(preset) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (selected) 2.dp else 0.8.dp,
                                color = if (selected) StudioAccent else Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .background(StudioSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumbBitmap != null) {
                            Image(
                                bitmap = remember(thumbBitmap) { thumbBitmap.asImageBitmap() },
                                contentDescription = preset.displayName,
                                contentScale = ContentScale.Crop,
                                colorFilter = ColorFilter.colorMatrix(filterMatrix),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = preset.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) StudioAccent else Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CropDeck(
    state: ImageEditState,
    onSelectAspect: (CropAspectRatio) -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onStraightenChange: (Float) -> Unit,
    onResetCrop: () -> Unit,
    onDoneCrop: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Straighten slider + Done / Reset actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Straighten ${state.straightenDegrees.roundToInt()}°",
                style = MaterialTheme.typography.labelSmall,
                color = if (abs(state.straightenDegrees) > 0.5f) StudioAccent else Color.White.copy(alpha = 0.78f),
                modifier = Modifier.width(86.dp)
            )
            StudioSlider(
                value = state.straightenDegrees,
                onValueChange = onStraightenChange,
                valueRange = -45f..45f,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onResetCrop,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Text("Reset", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
            }
            Button(
                onClick = onDoneCrop,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TransformActionChip(Icons.AutoMirrored.Rounded.RotateLeft, "Left 90°", onRotateLeft)
            TransformActionChip(Icons.AutoMirrored.Rounded.RotateRight, "Right 90°", onRotateRight)
            TransformActionChip(Icons.Rounded.Flip, "Flip H", onFlipH)
            TransformActionChip(Icons.Rounded.Flip, "Flip V", onFlipV, rotateIcon90 = true)
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CropAspectRatio.entries) { ratio ->
                val selected = ratio == state.cropAspect
                Surface(
                    onClick = { onSelectAspect(ratio) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) StudioAccent else StudioSurface
                ) {
                    Text(
                        text = ratio.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransformActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    rotateIcon90: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = StudioSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { if (rotateIcon90) rotationZ = 90f }
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}

private enum class TextSubMode(val label: String) {
    COLOR("Text Color"),
    FILL("Background"),
    BORDER("Border"),
    FONT("Font")
}

@Composable
private fun TextDeck(
    selectedOverlay: TextOverlay?,
    onAddText: () -> Unit,
    onEditSelected: (TextOverlay) -> Unit,
    onDeleteSelected: (Long) -> Unit,
    onUpdateSelected: (TextOverlay) -> Unit,
    onDoneText: () -> Unit
) {
    var subMode by remember { mutableStateOf(TextSubMode.COLOR) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAddText,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Text", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }

            if (selectedOverlay != null) {
                Surface(
                    onClick = { onEditSelected(selectedOverlay) },
                    shape = RoundedCornerShape(10.dp),
                    color = StudioSurface
                ) {
                    Text("Edit", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { onDeleteSelected(selectedOverlay.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete Text", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Button(
                onClick = onDoneText,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Done", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (selectedOverlay != null) {
            // Size slider
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Size", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(modifier = Modifier.width(10.dp))
                StudioSlider(
                    value = selectedOverlay.scale,
                    onValueChange = { onUpdateSelected(selectedOverlay.copy(scale = it)) },
                    valueRange = 0.5f..2.5f,
                    modifier = Modifier.weight(1f)
                )
            }

            // Submode selector: Text Color | Background | Border | Font
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TextSubMode.entries) { mode ->
                    val sel = mode == subMode
                    Surface(
                        onClick = { subMode = mode },
                        shape = CircleShape,
                        color = if (sel) StudioAccent else StudioSurface
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) Color.Black else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            when (subMode) {
                TextSubMode.COLOR -> CompactColorPickerRow(
                    selectedColor = selectedOverlay.color,
                    onSelectColor = { picked -> if (picked != null) onUpdateSelected(selectedOverlay.copy(color = picked)) },
                    allowNone = false,
                    mainColors = DrawPalette,
                    accentColor = StudioAccent,
                    isDarkSurface = true,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                TextSubMode.FILL -> CompactColorPickerRow(
                    selectedColor = selectedOverlay.fillColor,
                    onSelectColor = { picked -> onUpdateSelected(selectedOverlay.copy(fillColor = picked)) },
                    allowNone = true,
                    mainColors = TextBgPalette,
                    accentColor = StudioAccent,
                    isDarkSurface = true,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                TextSubMode.BORDER -> CompactColorPickerRow(
                    selectedColor = selectedOverlay.borderColor,
                    onSelectColor = { picked -> onUpdateSelected(selectedOverlay.copy(borderColor = picked)) },
                    allowNone = true,
                    mainColors = TextBgPalette,
                    accentColor = StudioAccent,
                    isDarkSurface = true,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                TextSubMode.FONT -> LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(EditorTextFont.entries) { font ->
                        val sel = font == selectedOverlay.font
                        Surface(
                            onClick = { onUpdateSelected(selectedOverlay.copy(font = font)) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) StudioAccent.copy(alpha = 0.22f) else StudioSurface,
                            border = BorderStroke(1.dp, if (sel) StudioAccent else Color.Transparent)
                        ) {
                            Text(
                                text = font.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sel) StudioAccent else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Text(
                text = "Tap 'Add Text', then drag text anywhere on the image to move it.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun DrawDeck(
    selectedColor: Color,
    brushStyle: BrushStyle,
    strokeWidthFraction: Float,
    hasStrokes: Boolean,
    onSelectColor: (Color) -> Unit,
    onSelectStyle: (BrushStyle) -> Unit,
    onStrokeWidthChange: (Float) -> Unit,
    onClearStrokes: () -> Unit,
    onDoneDraw: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Real draw types + Clear + Done
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(BrushStyle.entries) { style ->
                    val sel = style == brushStyle
                    Surface(
                        onClick = { onSelectStyle(style) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) StudioAccent else StudioSurface
                    ) {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) Color.Black else Color.White,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            if (hasStrokes) {
                TextButton(onClick = onClearStrokes, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = Color(0xFFEF4444))
                }
            }
            Button(
                onClick = onDoneDraw,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Size", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
            Spacer(modifier = Modifier.width(12.dp))
            StudioSlider(
                value = strokeWidthFraction,
                onValueChange = onStrokeWidthChange,
                valueRange = 0.004f..0.038f,
                modifier = Modifier.weight(1f)
            )
        }

        CompactColorPickerRow(
            selectedColor = selectedColor,
            onSelectColor = { picked -> if (picked != null) onSelectColor(picked) },
            allowNone = false,
            mainColors = DrawPalette,
            accentColor = StudioAccent,
            isDarkSurface = true,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

@Composable
private fun FrameDeck(
    paddingFraction: Float,
    cornerRadiusFraction: Float,
    frameColor: Color,
    onPaddingChange: (Float) -> Unit,
    onCornerChange: (Float) -> Unit,
    onColorSelect: (Color) -> Unit,
    onDoneFrame: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Frame Border & Corners", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Button(
                onClick = onDoneFrame,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Border", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(56.dp))
            StudioSlider(
                value = paddingFraction,
                onValueChange = onPaddingChange,
                valueRange = 0f..0.12f,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Radius", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(56.dp))
            StudioSlider(
                value = cornerRadiusFraction,
                onValueChange = onCornerChange,
                valueRange = 0f..0.35f,
                modifier = Modifier.weight(1f)
            )
        }

        CompactColorPickerRow(
            selectedColor = frameColor,
            onSelectColor = { picked -> if (picked != null) onColorSelect(picked) },
            allowNone = false,
            mainColors = FramePalette,
            accentColor = StudioAccent,
            isDarkSurface = true,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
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
                            CropHandle.LEFT -> {
                                dragL = (dragL + dx).coerceIn(0f, dragR - minSpan)
                            }
                            CropHandle.RIGHT -> {
                                dragR = (dragR + dx).coerceIn(dragL + minSpan, 1f)
                            }
                            CropHandle.TOP -> {
                                dragT = (dragT + dy).coerceIn(0f, dragB - minSpan)
                            }
                            CropHandle.BOTTOM -> {
                                dragB = (dragB + dy).coerceIn(dragT + minSpan, 1f)
                            }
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
    // Exact centered normalized box whose pixel aspect ratio = `ratio` on an image of `imageAspect`
    val normRatio = ratio / imageAspect.coerceAtLeast(0.01f)
    val (nw, nh) = if (normRatio >= 1f) {
        1f to (1f / normRatio)
    } else {
        normRatio to 1f
    }
    val marginScale = 0.92f
    val w = (nw * marginScale).coerceIn(0.15f, 1f)
    val h = (nh * marginScale).coerceIn(0.15f, 1f)
    val l = ((1f - w) / 2f).coerceIn(0f, 1f - w)
    val t = ((1f - h) / 2f).coerceIn(0f, 1f - h)
    return state.copy(
        cropAspect = aspect,
        cropLeft = l,
        cropTop = t,
        cropRight = l + w,
        cropBottom = t + h
    )
}
