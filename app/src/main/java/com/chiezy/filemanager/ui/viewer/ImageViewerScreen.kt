package com.chiezy.filemanager.ui.viewer

import android.app.Activity
import android.app.WallpaperManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.DocumentScanner
import com.chiezy.filemanager.ui.components.OcrResultDialog
import com.chiezy.filemanager.ui.editor.ImageEditEngine
import com.chiezy.filemanager.util.OcrTextExtractor
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.chiezy.filemanager.data.repository.RecycleBinRepository
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val DockedBarSurface = Color(0xEB0B0D12)
private val TopPillSurface = Color(0x9910131A)
private val HairlineBorder = Color.White.copy(alpha = 0.12f)

@Composable
fun ImageViewerScreen(
    folderPath: String,
    startIndex: Int,
    onNavigateBack: () -> Unit = {},
    onNavigateToImageEditor: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }

    val insetsController = remember(activity) {
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView)
        }
    }

    var imageFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var targetPageIndex by remember { mutableIntStateOf(startIndex) }
    var isLoading by remember { mutableStateOf(true) }
    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var isFlippedHorizontal by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var currentZoomScale by remember { mutableFloatStateOf(1f) }
    var dismissDragFraction by remember { mutableFloatStateOf(0f) }
    var isSlideshowPlaying by remember { mutableStateOf(false) }

    // Bottom Sheet States
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var showDeleteSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var ocrText by remember { mutableStateOf<String?>(null) }
    var isOcrExtracting by remember { mutableStateOf(false) }

    LaunchedEffect(showControls) {
        if (showControls) {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
            insetsController?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Load Sibling Images
    LaunchedEffect(folderPath) {
        withContext(Dispatchers.IO) {
            val target = File(folderPath)
            var resolvedIndex = startIndex
            val list = when {
                target.isDirectory -> {
                    target.listFiles()
                        ?.filter { it.isFile && !FileUtils.isHiddenFile(it) && FileUtils.isImage(it) && it.length() > 0 }
                        ?.sortedWith { a, b -> naturalCompare(a.name, b.name) }
                        ?: emptyList()
                }
                target.isFile -> {
                    val siblings = target.parentFile?.listFiles()
                        ?.filter { it.isFile && !FileUtils.isHiddenFile(it) && FileUtils.isImage(it) && it.length() > 0 }
                        ?.sortedWith { a, b -> naturalCompare(a.name, b.name) }
                        ?: emptyList()
                    val idx = siblings.indexOfFirst { it.absolutePath == target.absolutePath }
                    if (idx >= 0) {
                        resolvedIndex = idx
                        siblings
                    } else {
                        resolvedIndex = 0
                        listOf(target)
                    }
                }
                else -> emptyList()
            }
            imageFiles = list
            targetPageIndex = resolvedIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
            isLoading = false
        }
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    if (imageFiles.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Text("No image found", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(6.dp))
                Text("The file no longer exists or is empty.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onNavigateBack) { Text("Go Back") }
            }
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = targetPageIndex.coerceIn(0, (imageFiles.size - 1).coerceAtLeast(0)),
        pageCount = { imageFiles.size }
    )

    LaunchedEffect(targetPageIndex) {
        if (targetPageIndex in imageFiles.indices && pagerState.currentPage != targetPageIndex) {
            pagerState.scrollToPage(targetPageIndex)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        rotationDegrees = 0f
        isFlippedHorizontal = false
        currentZoomScale = 1f
        dismissDragFraction = 0f
    }

    // Slideshow Auto-Advance Loop
    LaunchedEffect(isSlideshowPlaying, imageFiles.size) {
        if (!isSlideshowPlaying || imageFiles.size <= 1) return@LaunchedEffect
        showControls = false
        while (isActive && isSlideshowPlaying) {
            delay(3500)
            val next = (pagerState.currentPage + 1) % imageFiles.size
            pagerState.animateScrollToPage(next)
        }
    }

    val currentFile = imageFiles.getOrNull(pagerState.currentPage)
    val filmstripState = rememberLazyListState()

    LaunchedEffect(pagerState.currentPage, imageFiles.size) {
        if (pagerState.currentPage in imageFiles.indices) {
            filmstripState.animateScrollToItem(
                index = (pagerState.currentPage - 3).coerceAtLeast(0)
            )
        }
    }

    val backdropAlpha = (1f - dismissDragFraction * 0.65f).coerceIn(0.25f, 1f)

    // True Full-Bleed Canvas: image never shifts or resizes when HUD toggles
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = backdropAlpha))
    ) {
        // ── Full-Bleed Interactive Pager ──
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = currentZoomScale <= 1.02f && dismissDragFraction == 0f,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val file = imageFiles[page]
            val isCurrentPage = page == pagerState.currentPage
            InteractiveGalleryPage(
                file = file,
                isCurrentPage = isCurrentPage,
                rotationDegrees = if (isCurrentPage) rotationDegrees else 0f,
                isFlippedHorizontal = if (isCurrentPage) isFlippedHorizontal else false,
                onZoomScaleChanged = { scale ->
                    if (isCurrentPage) {
                        currentZoomScale = scale
                        if (scale > 1.05f) isSlideshowPlaying = false
                    }
                },
                onDismissDragProgress = { fraction ->
                    if (isCurrentPage) dismissDragFraction = fraction
                },
                onDismissTriggered = onNavigateBack,
                onTap = {
                    if (isSlideshowPlaying) {
                        isSlideshowPlaying = false
                        showControls = true
                    } else {
                        showControls = !showControls
                    }
                }
            )
        }

        // ── Top Overlay Header ──
        AnimatedVisibility(
            visible = showControls && dismissDragFraction == 0f,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.82f), Color.Black.copy(alpha = 0.42f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TopGlassCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onNavigateBack
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentFile?.nameWithoutExtension ?: "Image",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        GalleryMetaChip("${pagerState.currentPage + 1} /${imageFiles.size}")
                        if (currentFile != null) {
                            GalleryMetaChip(FormatUtils.formatBytes(currentFile.length()))
                        }
                        if (currentZoomScale > 1.05f) {
                            GalleryMetaChip("${String.format("%.1f", currentZoomScale)}x", highlighted = true)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TopGlassCircleButton(
                        icon = Icons.Rounded.DocumentScanner,
                        contentDescription = "OCR Text",
                        highlighted = isOcrExtracting,
                        onClick = {
                            val file = currentFile ?: return@TopGlassCircleButton
                            isOcrExtracting = true
                            scope.launch(Dispatchers.IO) {
                                val bmp = ImageEditEngine.loadOrientedBitmap(file.absolutePath, 2048)
                                val text = if (bmp != null) {
                                    OcrTextExtractor.recognizeTextFromBitmap(bmp)
                                } else "Unable to load image for OCR"
                                bmp?.recycle()
                                withContext(Dispatchers.Main) {
                                    isOcrExtracting = false
                                    ocrText = text
                                }
                            }
                        }
                    )
                    if (imageFiles.size > 1) {
                        TopGlassCircleButton(
                            icon = if (isSlideshowPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Slideshow",
                            highlighted = isSlideshowPlaying,
                            onClick = { isSlideshowPlaying = !isSlideshowPlaying }
                        )
                    }
                    TopGlassCircleButton(
                        icon = Icons.Rounded.Info,
                        contentDescription = "Photo Details",
                        onClick = { showInfoSheet = true }
                    )
                }
            }
        }

        // ── Edge-to-Edge Docked Bottom Bar (NOT Floating) ──
        AnimatedVisibility(
            visible = showControls && dismissDragFraction == 0f,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DockedBarSurface)
                    .navigationBarsPadding()
            ) {
                // Top hairline divider anchoring the bar cleanly
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(HairlineBorder)
                )

                // Filmstrip Thumbnail Scrubber
                if (imageFiles.size > 1) {
                    LazyRow(
                        state = filmstripState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(imageFiles, key = { _, f -> f.absolutePath }) { idx, file ->
                            val isSelected = idx == pagerState.currentPage
                            val thumbWidth by animateDpAsState(
                                targetValue = if (isSelected) 54.dp else 40.dp,
                                label = "thumbWidth"
                            )
                            val thumbHeight by animateDpAsState(
                                targetValue = if (isSelected) 56.dp else 46.dp,
                                label = "thumbHeight"
                            )

                            Box(
                                modifier = Modifier
                                    .size(width = thumbWidth, height = thumbHeight)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 0.6.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(file)
                                        .size(160, 160)
                                        .build(),
                                    contentDescription = file.name,
                                    contentScale = ContentScale.Crop,
                                    alpha = if (isSelected) 1f else 0.58f,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                // Full-Width Docked Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockedToolItem(
                        icon = Icons.Rounded.Edit,
                        label = "Edit",
                        accent = true,
                        onClick = { currentFile?.let { onNavigateToImageEditor(it.absolutePath) } }
                    )
                    DockedToolItem(
                        icon = Icons.AutoMirrored.Rounded.RotateRight,
                        label = "Rotate",
                        onClick = { rotationDegrees = (rotationDegrees + 90f) % 360f }
                    )
                    DockedToolItem(
                        icon = Icons.Rounded.Flip,
                        label = "Flip",
                        onClick = { isFlippedHorizontal = !isFlippedHorizontal }
                    )
                    DockedToolItem(
                        icon = Icons.Rounded.Wallpaper,
                        label = "Wallpaper",
                        onClick = { showWallpaperSheet = true }
                    )
                    DockedToolItem(
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        onClick = { currentFile?.let { shareSingleImage(context, it) } }
                    )
                    DockedToolItem(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { showDeleteSheet = true }
                    )
                }
            }
        }
    }

    // ── Dark-Glass Bottom Sheets ──
    if (showWallpaperSheet && currentFile != null) {
        val file = currentFile
        ImageWallpaperBottomSheet(
            onSelectTarget = { target ->
                showWallpaperSheet = false
                scope.launch {
                    val flag = when (target) {
                        WallpaperTarget.HOME -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) WallpaperManager.FLAG_SYSTEM else 0
                        WallpaperTarget.LOCK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) WallpaperManager.FLAG_LOCK else 0
                        WallpaperTarget.BOTH -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) (WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK) else 0
                    }
                    setAsWallpaper(context, file, flag)
                }
            },
            onDismiss = { showWallpaperSheet = false }
        )
    }

    if (showDeleteSheet && currentFile != null) {
        val file = currentFile
        ImageDeleteBottomSheet(
            fileName = file.name,
            onConfirmDelete = {
                showDeleteSheet = false
                scope.launch(Dispatchers.IO) {
                    val repo = RecycleBinRepository(context)
                    val res = repo.moveToTrash(file)
                    withContext(Dispatchers.Main) {
                        if (res.isSuccess) {
                            Toast.makeText(context, "Moved to Trash", Toast.LENGTH_SHORT).show()
                            val updated = imageFiles.filter { it.absolutePath != file.absolutePath }
                            imageFiles = updated
                            if (updated.isEmpty()) onNavigateBack()
                        } else {
                            Toast.makeText(context, "Failed to delete: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onDismiss = { showDeleteSheet = false }
        )
    }

    if (showInfoSheet && currentFile != null) {
        ImageDetailsBottomSheet(
            file = currentFile,
            onDismiss = { showInfoSheet = false }
        )
    }

    ocrText?.let { text ->
        OcrResultDialog(
            extractedText = text,
            onDismiss = { ocrText = null }
        )
    }
}

/**
 * Interactive photo page supporting:
 * - Smooth animated double-tap zoom (1x <-> 2.5x centered on tap point)
 * - Multi-touch pinch zoom (1x..5x) + boundary-clamped panning
 * - Vertical swipe-down-to-dismiss when unzoomed
 * - Unblocked horizontal swipe handoff to HorizontalPager when at 1x
 */
@Composable
private fun InteractiveGalleryPage(
    file: File,
    isCurrentPage: Boolean,
    rotationDegrees: Float,
    isFlippedHorizontal: Boolean,
    onZoomScaleChanged: (Float) -> Unit,
    onDismissDragProgress: (Float) -> Unit,
    onDismissTriggered: () -> Unit,
    onTap: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val animScale = remember { Animatable(1f) }
    val animOffsetX = remember { Animatable(0f) }
    val animOffsetY = remember { Animatable(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val animatedRotation by animateFloatAsState(
        targetValue = rotationDegrees,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rotation"
    )

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            animScale.snapTo(1f)
            animOffsetX.snapTo(0f)
            animOffsetY.snapTo(0f)
            onZoomScaleChanged(1f)
            onDismissDragProgress(0f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(file) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            val current = animScale.value
                            val target = if (current > 1.05f) 1f else 2.5f
                            val targetX: Float
                            val targetY: Float
                            if (target == 1f) {
                                targetX = 0f
                                targetY = 0f
                            } else {
                                val cx = containerSize.width / 2f
                                val cy = containerSize.height / 2f
                                val maxX = (containerSize.width * (target - 1f)) / 2f
                                val maxY = (containerSize.height * (target - 1f)) / 2f
                                targetX = ((cx - tapOffset.x) * (target - 1f)).coerceIn(-maxX, maxX)
                                targetY = ((cy - tapOffset.y) * (target - 1f)).coerceIn(-maxY, maxY)
                            }
                            onZoomScaleChanged(target)
                            launch { animScale.animateTo(target, spring(stiffness = Spring.StiffnessMedium)) }
                            launch { animOffsetX.animateTo(targetX, spring(stiffness = Spring.StiffnessMedium)) }
                            launch { animOffsetY.animateTo(targetY, spring(stiffness = Spring.StiffnessMedium)) }
                        }
                    }
                )
            }
            .pointerInput(file) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val originX = down.position.x
                    val originY = down.position.y
                    var isDismissDragging = false

                    do {
                        val event = awaitPointerEvent()
                        val pointers = event.changes.filter { it.pressed }

                        if (pointers.size >= 2) {
                            isDismissDragging = false
                            onDismissDragProgress(0f)
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (animScale.value * zoomChange).coerceIn(1f, 5f)
                            onZoomScaleChanged(newScale)

                            scope.launch {
                                animScale.snapTo(newScale)
                                if (containerSize.width > 0 && containerSize.height > 0) {
                                    val maxX = (containerSize.width * (newScale - 1f)).coerceAtLeast(0f) / 2f
                                    val maxY = (containerSize.height * (newScale - 1f)).coerceAtLeast(0f) / 2f
                                    if (newScale <= 1.02f) {
                                        animOffsetX.snapTo(0f)
                                        animOffsetY.snapTo(0f)
                                    } else {
                                        animOffsetX.snapTo((animOffsetX.value + panChange.x * newScale).coerceIn(-maxX, maxX))
                                        animOffsetY.snapTo((animOffsetY.value + panChange.y * newScale).coerceIn(-maxY, maxY))
                                    }
                                }
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pointers.size == 1) {
                            val change = pointers.first()
                            if (animScale.value > 1.02f) {
                                // Pan zoomed photo
                                val pan = change.position - change.previousPosition
                                if (containerSize.width > 0 && containerSize.height > 0) {
                                    val maxX = (containerSize.width * (animScale.value - 1f)).coerceAtLeast(0f) / 2f
                                    val maxY = (containerSize.height * (animScale.value - 1f)).coerceAtLeast(0f) / 2f
                                    scope.launch {
                                        animOffsetX.snapTo((animOffsetX.value + pan.x).coerceIn(-maxX, maxX))
                                        animOffsetY.snapTo((animOffsetY.value + pan.y).coerceIn(-maxY, maxY))
                                    }
                                }
                                change.consume()
                            } else {
                                // Check for vertical swipe-down-to-dismiss while unzoomed
                                val totalDx = change.position.x - originX
                                val totalDy = change.position.y - originY
                                if (!isDismissDragging && totalDy > 28f && abs(totalDy) > abs(totalDx) * 1.4f) {
                                    isDismissDragging = true
                                }
                                if (isDismissDragging) {
                                    val clampedDy = totalDy.coerceAtLeast(0f)
                                    val h = containerSize.height.toFloat().coerceAtLeast(1f)
                                    val fraction = (clampedDy / (h * 0.45f)).coerceIn(0f, 1f)
                                    onDismissDragProgress(fraction)
                                    scope.launch {
                                        animOffsetY.snapTo(clampedDy * 0.85f)
                                        animOffsetX.snapTo(totalDx * 0.35f)
                                    }
                                    change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (isDismissDragging) {
                        val threshold = (containerSize.height * 0.16f).coerceAtLeast(120f)
                        if (animOffsetY.value > threshold) {
                            onDismissTriggered()
                        } else {
                            onDismissDragProgress(0f)
                            scope.launch {
                                launch { animOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                                launch { animOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val dismissScale = if (animScale.value <= 1.02f && animOffsetY.value > 0f && containerSize.height > 0) {
            (1f - (animOffsetY.value / (containerSize.height * 2.2f))).coerceIn(0.75f, 1f)
        } else {
            1f
        }
        val effectiveScale = animScale.value * dismissScale

        AsyncImage(
            model = file,
            contentDescription = file.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = if (isFlippedHorizontal) -effectiveScale else effectiveScale,
                    scaleY = effectiveScale,
                    translationX = animOffsetX.value,
                    translationY = animOffsetY.value,
                    rotationZ = animatedRotation
                )
        )
    }
}

@Composable
private fun TopGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else TopPillSurface,
        border = BorderStroke(0.8.dp, if (highlighted) MaterialTheme.colorScheme.primary else HairlineBorder),
        modifier = Modifier.size(40.dp)
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (highlighted) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun GalleryMetaChip(text: String, highlighted: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.9f),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DockedToolItem(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val activeColor = if (accent) MaterialTheme.colorScheme.primary else tint
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = activeColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (accent) FontWeight.Bold else FontWeight.Medium,
            color = if (accent) activeColor else if (tint == Color.White) Color.White.copy(alpha = 0.85f) else tint,
            maxLines = 1
        )
    }
}

private fun shareSingleImage(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share image via"))
    } catch (_: Exception) {
        Toast.makeText(context, "Failed to share image", Toast.LENGTH_SHORT).show()
    }
}

private suspend fun setAsWallpaper(context: Context, file: File, flag: Int) = withContext(Dispatchers.IO) {
    try {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
        if (bitmap != null) {
            val wm = WallpaperManager.getInstance(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && flag != 0) {
                wm.setBitmap(bitmap, null, true, flag)
            } else {
                wm.setBitmap(bitmap)
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Wallpaper set successfully!", Toast.LENGTH_SHORT).show()
            }
        }
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "Failed to set wallpaper: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun naturalCompare(a: String, b: String): Int {
    val s1 = a.lowercase()
    val s2 = b.lowercase()
    var i = 0
    var j = 0
    while (i < s1.length && j < s2.length) {
        val c1 = s1[i]
        val c2 = s2[j]
        if (c1.isDigit() && c2.isDigit()) {
            var n1 = 0L
            while (i < s1.length && s1[i].isDigit()) {
                n1 = (n1 * 10) + (s1[i] - '0')
                i++
            }
            var n2 = 0L
            while (j < s2.length && s2[j].isDigit()) {
                n2 = (n2 * 10) + (s2[j] - '0')
                j++
            }
            if (n1 != n2) return n1.compareTo(n2)
        } else {
            if (c1 != c2) return c1.compareTo(c2)
            i++
            j++
        }
    }
    return s1.length.compareTo(s2.length)
}
