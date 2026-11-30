package com.chiezy.filemanager.ui.viewer

import android.app.WallpaperManager
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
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

    // Dialog States
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    // System Bars auto-hide sync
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

    // Discover All Sibling Images in the Directory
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
            CircularProgressIndicator(color = Color.White)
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
                Text(
                    text = "No image found",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "The file no longer exists or is empty.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onNavigateBack) {
                    Text("Go Back")
                }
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

    // Reset rotation and flip when changing page
    LaunchedEffect(pagerState.currentPage) {
        rotationDegrees = 0f
        isFlippedHorizontal = false
        currentZoomScale = 1f
    }

    val currentFile = imageFiles.getOrNull(pagerState.currentPage)
    val filmstripState = rememberLazyListState()

    LaunchedEffect(pagerState.currentPage, imageFiles.size) {
        if (pagerState.currentPage in imageFiles.indices) {
            filmstripState.animateScrollToItem(
                index = (pagerState.currentPage - 2).coerceAtLeast(0)
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // ── Top Bar (Positioned cleanly ABOVE the image) ──
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0A0D))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentFile?.name ?: "Image",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pagerState.currentPage + 1} of ${imageFiles.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }

                // Edit Image (to the left of Info)
                IconButton(
                    onClick = { currentFile?.let { onNavigateToImageEditor(it.absolutePath) } },
                    enabled = currentFile != null
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Image", tint = Color.White)
                }

                // Details Dialog
                IconButton(onClick = { showInfoDialog = true }) {
                    Icon(Icons.Default.Info, contentDescription = "Details", tint = Color.White)
                }
            }
        }

        // ── Image Pager Area (Strictly below the Top Bar) ──
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = currentZoomScale <= 1.02f,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val file = imageFiles[page]
                val isCurrentPage = page == pagerState.currentPage
                ZoomableImage(
                    file = file,
                    isCurrentPage = isCurrentPage,
                    rotationDegrees = if (isCurrentPage) rotationDegrees else 0f,
                    isFlippedHorizontal = if (isCurrentPage) isFlippedHorizontal else false,
                    onZoomScaleChanged = { scale ->
                        if (isCurrentPage) {
                            currentZoomScale = scale
                        }
                    },
                    onTap = { showControls = !showControls }
                )
            }
        }

        // ── Thumbnail Filmstrip Slider + Bottom Dock Action Bar ──
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0A0D))
                    .navigationBarsPadding()
            ) {
                if (imageFiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        state = filmstripState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(imageFiles, key = { _, f -> f.absolutePath }) { idx, file ->
                            val isSelected = idx == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(width = 46.dp, height = 54.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.5.dp, Color.White, RoundedCornerShape(8.dp))
                                        } else {
                                            Modifier.border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                        }
                                    )
                                    .clickable {
                                        scope.launch {
                                            pagerState.animateScrollToPage(idx)
                                        }
                                    }
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(file)
                                        .size(160, 160)
                                        .build(),
                                    contentDescription = file.name,
                                    contentScale = ContentScale.Crop,
                                    alpha = if (isSelected) 1f else 0.65f,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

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
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ImageActionButton(
                        icon = Icons.AutoMirrored.Filled.RotateRight,
                        label = "Rotate",
                        onClick = { rotationDegrees = (rotationDegrees + 90f) % 360f }
                    )

                    ImageActionButton(
                        icon = Icons.Default.Flip,
                        label = "Flip",
                        onClick = { isFlippedHorizontal = !isFlippedHorizontal }
                    )

                    ImageActionButton(
                        icon = Icons.Default.Wallpaper,
                        label = "Wallpaper",
                        onClick = { showWallpaperDialog = true }
                    )

                    ImageActionButton(
                        icon = Icons.Default.Share,
                        label = "Share",
                        onClick = {
                            currentFile?.let { shareSingleImage(context, it) }
                        }
                    )

                    ImageActionButton(
                        icon = Icons.Default.Delete,
                        label = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { showDeleteDialog = true }
                    )
                }
            }
        }
    }

    // ── Modern Wallpaper Destination Bottom Sheet (Home / Lock / Both) ──
    if (showWallpaperDialog && currentFile != null) {
        val file = currentFile
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { showWallpaperDialog = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Wallpaper,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Set as Wallpaper",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Choose where to apply this image",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                WallpaperOptionCard(
                    icon = Icons.Default.Home,
                    title = "Home Screen",
                    subtitle = "Set as your launcher background",
                    onClick = {
                        showWallpaperDialog = false
                        scope.launch {
                            val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) WallpaperManager.FLAG_SYSTEM else 0
                            setAsWallpaper(context, file, flag)
                        }
                    }
                )

                WallpaperOptionCard(
                    icon = Icons.Default.Lock,
                    title = "Lock Screen",
                    subtitle = "Show when your device is locked",
                    onClick = {
                        showWallpaperDialog = false
                        scope.launch {
                            val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) WallpaperManager.FLAG_LOCK else 0
                            setAsWallpaper(context, file, flag)
                        }
                    }
                )

                WallpaperOptionCard(
                    icon = Icons.Default.PhoneAndroid,
                    title = "Home & Lock Screen",
                    subtitle = "Apply to both screens simultaneously",
                    onClick = {
                        showWallpaperDialog = false
                        scope.launch {
                            val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) (WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK) else 0
                            setAsWallpaper(context, file, flag)
                        }
                    }
                )
            }
        }
    }

    // ── Delete Confirmation Dialog (Always to 30-day Trash) ──
    if (showDeleteDialog && currentFile != null) {
        val file = currentFile
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Move to Trash?", fontWeight = FontWeight.Bold) },
            text = {
                Text("\"${file.name}\" will be moved to Trash and kept for 30 days before permanent deletion.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        scope.launch(Dispatchers.IO) {
                            val repo = RecycleBinRepository(context)
                            val res = repo.moveToTrash(file)
                            withContext(Dispatchers.Main) {
                                if (res.isSuccess) {
                                    Toast.makeText(context, "Moved to Trash", Toast.LENGTH_SHORT).show()
                                    val updated = imageFiles.filter { it.absolutePath != file.absolutePath }
                                    imageFiles = updated
                                    if (updated.isEmpty()) {
                                        onNavigateBack()
                                    }
                                } else {
                                    Toast.makeText(context, "Failed to delete: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // ── Image Details / EXIF Info Dialog ──
    if (showInfoDialog && currentFile != null) {
        val options = remember(currentFile) {
            BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                BitmapFactory.decodeFile(currentFile.absolutePath, this)
            }
        }

        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Image Details", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageDetailRow(label = "File Name", value = currentFile.name)
                    if (options.outWidth > 0 && options.outHeight > 0) {
                        val mp = (options.outWidth * options.outHeight) / 1_000_000f
                        ImageDetailRow(label = "Resolution", value = "${options.outWidth} × ${options.outHeight} px (${String.format("%.1f", mp)} MP)")
                    }
                    ImageDetailRow(label = "File Size", value = FormatUtils.formatBytes(currentFile.length()))
                    ImageDetailRow(label = "Last Modified", value = FormatUtils.formatDate(currentFile.lastModified()))
                    ImageDetailRow(label = "Storage Path", value = currentFile.absolutePath)
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

/**
 * Zoomable image with non-blocking pan.
 * When scale is near 1f (not zoomed), pan gestures are NOT consumed, allowing
 * HorizontalPager to handle left/right swipes freely and smoothly between images!
 */
@Composable
private fun ZoomableImage(
    file: File,
    isCurrentPage: Boolean,
    rotationDegrees: Float,
    isFlippedHorizontal: Boolean = false,
    onZoomScaleChanged: (Float) -> Unit,
    onTap: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    // Reset zoom when leaving page
    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            scale = 1f
            offsetX = 0f
            offsetY = 0f
            onZoomScaleChanged(1f)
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
                        val targetScale = if (scale > 1.05f) 1f else 2.5f
                        scale = targetScale
                        if (targetScale == 1f) {
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            val centerX = containerSize.width / 2f
                            val centerY = containerSize.height / 2f
                            val maxPanX = (containerSize.width * (targetScale - 1f)) / 2f
                            val maxPanY = (containerSize.height * (targetScale - 1f)) / 2f
                            offsetX = ((centerX - tapOffset.x) * (targetScale - 1f)).coerceIn(-maxPanX, maxPanX)
                            offsetY = ((centerY - tapOffset.y) * (targetScale - 1f)).coerceIn(-maxPanY, maxPanY)
                        }
                        onZoomScaleChanged(targetScale)
                    }
                )
            }
            .pointerInput(file) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }

                        if (pointerCount >= 2) {
                            // Pinch zoom
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()

                            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                            scale = newScale
                            onZoomScaleChanged(newScale)

                            if (containerSize.width > 0 && containerSize.height > 0) {
                                val maxPanX = (containerSize.width * (newScale - 1f)).coerceAtLeast(0f) / 2f
                                val maxPanY = (containerSize.height * (newScale - 1f)).coerceAtLeast(0f) / 2f
                                if (newScale <= 1.02f) {
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    offsetX = (offsetX + panChange.x * newScale).coerceIn(-maxPanX, maxPanX)
                                    offsetY = (offsetY + panChange.y * newScale).coerceIn(-maxPanY, maxPanY)
                                }
                            }

                            event.changes.forEach { it.consume() }
                        } else if (pointerCount == 1 && scale > 1.02f) {
                            // Pan zoomed image
                            val change = event.changes.firstOrNull { it.pressed }
                            if (change != null) {
                                val panChange = change.position - change.previousPosition
                                if (containerSize.width > 0 && containerSize.height > 0) {
                                    val maxPanX = (containerSize.width * (scale - 1f)).coerceAtLeast(0f) / 2f
                                    val maxPanY = (containerSize.height * (scale - 1f)).coerceAtLeast(0f) / 2f
                                    offsetX = (offsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                    offsetY = (offsetY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                }
                                change.consume()
                            }
                        }
                        // When pointerCount == 1 && scale <= 1.02f: do NOT consume!
                        // Allows HorizontalPager to receive swipe gesture seamlessly.
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = file,
            contentDescription = file.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = if (isFlippedHorizontal) -scale else scale,
                    scaleY = scale,
                    translationX = offsetX,
                    translationY = offsetY,
                    rotationZ = rotationDegrees
                )
        )
    }
}

@Composable
private fun ImageActionButton(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (tint == Color.White) Color.LightGray else tint,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ImageDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.35f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.65f)
        )
    }
}

private fun shareSingleImage(context: android.content.Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share image via"))
    } catch (e: Exception) {
        Toast.makeText(context, "Failed to share image", Toast.LENGTH_SHORT).show()
    }
}

private suspend fun setAsWallpaper(context: android.content.Context, file: File, flag: Int) = withContext(Dispatchers.IO) {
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

@Composable
private fun WallpaperOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
