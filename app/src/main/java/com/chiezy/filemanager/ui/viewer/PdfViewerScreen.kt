package com.chiezy.filemanager.ui.viewer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.GridView
import com.chiezy.filemanager.ui.components.OcrResultDialog
import com.chiezy.filemanager.util.OcrTextExtractor
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.chiezy.filemanager.util.AppLogger
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private enum class PdfReadingTheme(
    val label: String,
    val stageBg: Color,
    val barBg: Color,
    val text: Color,
    val subText: Color,
    val border: Color,
    val accent: Color
) {
    LIGHT("Light", Color(0xFFE7E9EE), Color(0xFFFFFFFF), Color(0xFF111827), Color(0xFF6B7280), Color(0xFFE5E7EB), Color(0xFF2563EB)),
    SEPIA("Sepia", Color(0xFFE6DCC8), Color(0xFFF6EFE2), Color(0xFF2B2118), Color(0xFF6F5D4B), Color(0xFFDCCEB8), Color(0xFFB45309)),
    DARK("Night", Color(0xFF0A0C10), Color(0xFF13161F), Color(0xFFF3F4F6), Color(0xFF9CA3AF), Color(0xFF262B38), Color(0xFF38BDF8))
}

private enum class PdfLayoutMode(val label: String) {
    CONTINUOUS("Continuous"),
    SINGLE_PAGE("Page by Page")
}

private val SepiaPageFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.96f, 0f, 0f, 0f, 6f,
            0f, 0.91f, 0f, 0f, 2f,
            0f, 0f, 0.80f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

private val NightInvertPageFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -0.88f, 0f, 0f, 0f, 238f,
            0f, -0.88f, 0f, 0f, 240f,
            0f, 0f, -0.88f, 0f, 245f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }

    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var fileDescriptor by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val pageBitmaps = remember { mutableStateMapOf<Int, Bitmap>() }
    val pageLruOrder = remember { mutableListOf<Int>() }
    val thumbBitmaps = remember { mutableStateMapOf<Int, Bitmap>() }

    fun cacheFullPage(index: Int, bmp: Bitmap) {
        pageBitmaps[index] = bmp
        pageLruOrder.remove(index)
        pageLruOrder.add(index)
        while (pageLruOrder.size > 12) {
            val oldest = pageLruOrder.removeAt(0)
            if (oldest != index) pageBitmaps.remove(oldest)
        }
    }

    var readingTheme by remember { mutableStateOf(PdfReadingTheme.LIGHT) }
    var layoutMode by remember { mutableStateOf(PdfLayoutMode.CONTINUOUS) }
    var showChrome by remember { mutableStateOf(true) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }
    val pageTextCache = remember { mutableStateMapOf<Int, String>() }

    LaunchedEffect(showSearch, searchQuery, renderer, pageCount) {
        val r = renderer ?: return@LaunchedEffect
        if (!showSearch || searchQuery.isBlank() || pageCount <= 0) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            for (idx in 0 until pageCount) {
                if (pageTextCache.containsKey(idx)) continue
                val bmp = pageBitmaps[idx] ?: runCatching {
                    synchronized(r) {
                        val page = r.openPage(idx)
                        try {
                            val tw = 720
                            val th = (tw.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                            Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888).also { b ->
                                android.graphics.Canvas(b).drawColor(android.graphics.Color.WHITE)
                                page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        } finally {
                            page.close()
                        }
                    }
                }.getOrNull()
                if (bmp != null) {
                    val extracted = runCatching { OcrTextExtractor.recognizeTextFromBitmap(bmp) }.getOrDefault("")
                    withContext(Dispatchers.Main) {
                        pageTextCache[idx] = extracted
                    }
                }
            }
        }
    }

    val matchPages = remember(pageTextCache.size, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else (0 until pageCount).filter { idx ->
            pageTextCache[idx]?.contains(searchQuery, ignoreCase = true) == true
        }.map { it + 1 }
    }
    var showThumbnailsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffsetX by remember { mutableFloatStateOf(0f) }
    var panOffsetY by remember { mutableFloatStateOf(0f) }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val statusBarTop = androidx.compose.foundation.layout.WindowInsets.statusBars
        .asPaddingValues().calculateTopPadding()
    val topBarClearanceDp = androidx.compose.ui.unit.max(
        with(density) { topBarHeightPx.toDp() },
        statusBarTop + 72.dp
    ) + 12.dp
    var containerWidthPx by remember { mutableFloatStateOf(1f) }
    var containerHeightPx by remember { mutableFloatStateOf(1f) }

    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { pageCount.coerceAtLeast(1) })

    val currentPage by remember(layoutMode, pageCount) {
        derivedStateOf {
            if (pageCount <= 0) 1
            else if (layoutMode == PdfLayoutMode.CONTINUOUS) (listState.firstVisibleItemIndex + 1).coerceIn(1, pageCount)
            else (pagerState.currentPage + 1).coerceIn(1, pageCount)
        }
    }

    fun jumpToPage(oneBasedPage: Int) {
        val targetIdx = (oneBasedPage - 1).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        scope.launch {
            if (layoutMode == PdfLayoutMode.CONTINUOUS) {
                listState.scrollToItem(targetIdx)
            } else {
                pagerState.scrollToPage(targetIdx)
            }
        }
    }

    LaunchedEffect(file) {
        withContext(Dispatchers.IO) {
            try {
                if (!file.exists() || !file.canRead()) {
                    withContext(Dispatchers.Main) {
                        errorMessage = "Cannot access PDF file."
                        isLoading = false
                    }
                    return@withContext
                }
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val pdfRenderer = PdfRenderer(pfd)
                withContext(Dispatchers.Main) {
                    fileDescriptor = pfd
                    renderer = pdfRenderer
                    pageCount = pdfRenderer.pageCount
                    isLoading = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    errorMessage = e.localizedMessage ?: "Failed to open PDF document."
                    isLoading = false
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                renderer?.close()
                fileDescriptor?.close()
                pageBitmaps.clear()
                thumbBitmaps.clear()
            } catch (e: Exception) {
                AppLogger.w("PdfViewerScreen", "Error releasing PDF resources", e)
            }
        }
    }

    val pageColorFilter = when (readingTheme) {
        PdfReadingTheme.LIGHT -> null
        PdfReadingTheme.SEPIA -> SepiaPageFilter
        PdfReadingTheme.DARK -> NightInvertPageFilter
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(readingTheme.stageBg)
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(
                    color = readingTheme.accent,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            errorMessage != null -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(52.dp))
                    Text("Unable to Open PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = readingTheme.text)
                    Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = readingTheme.subText, textAlign = TextAlign.Center)
                }
            }

            pageCount == 0 -> {
                Text("PDF has no pages.", color = readingTheme.subText, modifier = Modifier.align(Alignment.Center))
            }

            else -> {
                val zoomModifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged {
                        containerWidthPx = it.width.toFloat().coerceAtLeast(1f)
                        containerHeightPx = it.height.toFloat().coerceAtLeast(1f)
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { showChrome = !showChrome },
                            onDoubleTap = {
                                if (zoomScale > 1.05f) {
                                    zoomScale = 1f
                                    panOffsetX = 0f
                                    panOffsetY = 0f
                                } else {
                                    zoomScale = 2.0f
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pointerCount = event.changes.count { it.pressed }
                                if (pointerCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val oldZoom = zoomScale
                                    val nextZoom = (oldZoom * zoomChange).coerceIn(0.5f, 4.0f)
                                    zoomScale = nextZoom
                                    if (nextZoom <= 1.02f) {
                                        panOffsetX = 0f
                                        panOffsetY = 0f
                                    } else {
                                        val maxPanX = ((nextZoom - 1f) * containerWidthPx) / 2f
                                        val maxPanY = ((nextZoom - 1f) * containerHeightPx) / 2f
                                        panOffsetX = (panOffsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                        panOffsetY = (panOffsetY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (zoomScale > 1.02f) {
                                    val panChange = event.calculatePan()
                                    val maxPanX = ((zoomScale - 1f) * containerWidthPx) / 2f
                                    val maxPanY = ((zoomScale - 1f) * containerHeightPx) / 2f
                                    val prevX = panOffsetX
                                    val prevY = panOffsetY
                                    panOffsetX = (panOffsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                    panOffsetY = (panOffsetY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                    if (panOffsetX != prevX || panOffsetY != prevY) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffsetX
                        translationY = panOffsetY
                    }

                if (layoutMode == PdfLayoutMode.CONTINUOUS) {
                    LazyColumn(
                        state = listState,
                        modifier = zoomModifier,
                        contentPadding = PaddingValues(top = topBarClearanceDp, bottom = 96.dp, start = 8.dp, end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        items(pageCount) { index ->
                            PdfRenderedPageCard(
                                pageIndex = index,
                                renderer = renderer,
                                cachedBitmap = pageBitmaps[index],
                                colorFilter = pageColorFilter,
                                isDark = readingTheme == PdfReadingTheme.DARK,
                                onRendered = { bmp -> cacheFullPage(index, bmp) }
                            )
                        }
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = zoomScale <= 1.02f,
                        modifier = zoomModifier
                    ) { index ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 8.dp, end = 8.dp, top = topBarClearanceDp, bottom = 96.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PdfRenderedPageCard(
                                pageIndex = index,
                                renderer = renderer,
                                cachedBitmap = pageBitmaps[index],
                                colorFilter = pageColorFilter,
                                isDark = readingTheme == PdfReadingTheme.DARK,
                                onRendered = { bmp -> cacheFullPage(index, bmp) }
                            )
                        }
                    }
                }

                // ── Right-Edge Side Scrollbar with Live Page Number Pill (Adobe Acrobat / Drive Style) ──
                if (pageCount > 1) {
                    PdfSidePageScrollbar(
                        currentPage = currentPage,
                        pageCount = pageCount,
                        theme = readingTheme,
                        onScrubToPage = { target -> jumpToPage(target) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(top = 74.dp, bottom = 78.dp, end = 4.dp)
                    )
                }
            }
        }

        // ── Top Bar ──
        AnimatedVisibility(
            visible = showChrome || showSearch,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(10f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { topBarHeightPx = it.height }
                    .background(readingTheme.barBg)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = readingTheme.text)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.nameWithoutExtension,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = readingTheme.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (pageCount > 0) {
                            Text(
                                text = "Page $currentPage of $pageCount • ${FormatUtils.formatBytes(file.length())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = readingTheme.subText
                            )
                        }
                    }
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    }) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = "Find in PDF",
                            tint = if (showSearch) readingTheme.accent else readingTheme.text
                        )
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "View Options", tint = readingTheme.text)
                    }
                    IconButton(onClick = { sharePdf(context, file) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = readingTheme.text)
                    }
                }
                HorizontalDivider(color = readingTheme.border)
                val findTheme = when (readingTheme) {
                    PdfReadingTheme.LIGHT -> ViewerPaperTheme.LIGHT
                    PdfReadingTheme.SEPIA -> ViewerPaperTheme.SEPIA
                    PdfReadingTheme.DARK -> ViewerPaperTheme.DARK
                }
                ViewerFindBar(
                    visible = showSearch,
                    query = searchQuery,
                    onQueryChange = {
                        searchQuery = it
                        activeMatchIdx = 0
                    },
                    matchCount = matchPages.size,
                    activeMatch = activeMatchIdx,
                    onPrevMatch = {
                        if (matchPages.isNotEmpty()) {
                            activeMatchIdx = (activeMatchIdx - 1 + matchPages.size) % matchPages.size
                            jumpToPage(matchPages[activeMatchIdx])
                        }
                    },
                    onNextMatch = {
                        if (matchPages.isNotEmpty()) {
                            activeMatchIdx = (activeMatchIdx + 1) % matchPages.size
                            jumpToPage(matchPages[activeMatchIdx])
                        }
                    },
                    onClose = {
                        showSearch = false
                        searchQuery = ""
                    },
                    theme = findTheme
                )
            }
        }

        // ── Clean Docked Bottom Action Bar ──
        AnimatedVisibility(
            visible = showChrome && pageCount > 0,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(readingTheme.barBg)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = readingTheme.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PdfDockButton(
                        icon = Icons.Rounded.GridView,
                        label = "Pages",
                        color = readingTheme.text,
                        onClick = { showThumbnailsSheet = true }
                    )
                    PdfDockButton(
                        icon = if (layoutMode == PdfLayoutMode.CONTINUOUS) Icons.Rounded.ViewAgenda else Icons.Rounded.ViewCarousel,
                        label = if (layoutMode == PdfLayoutMode.CONTINUOUS) "Scroll" else "Paged",
                        color = readingTheme.accent,
                        onClick = {
                            val savedPage = currentPage
                            layoutMode = if (layoutMode == PdfLayoutMode.CONTINUOUS) PdfLayoutMode.SINGLE_PAGE else PdfLayoutMode.CONTINUOUS
                            zoomScale = 1f
                            panOffsetX = 0f
                            jumpToPage(savedPage)
                        }
                    )
                    PdfDockButton(
                        icon = Icons.Rounded.AutoStories,
                        label = readingTheme.label,
                        color = readingTheme.text,
                        onClick = {
                            val nextIdx = (readingTheme.ordinal + 1) % PdfReadingTheme.entries.size
                            readingTheme = PdfReadingTheme.entries[nextIdx]
                        }
                    )
                    PdfDockButton(
                        icon = Icons.Rounded.Print,
                        label = "Print",
                        color = readingTheme.text,
                        onClick = { printPdfDocument(context, file) }
                    )
                    PdfDockButton(
                        icon = Icons.Rounded.Info,
                        label = "Info",
                        color = readingTheme.text,
                        onClick = { showInfoSheet = true }
                    )
                }
            }
        }
    }

    // ── Visual 3-Column Page Thumbnails Grid Sheet ──
    if (showThumbnailsSheet && pageCount > 0) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showThumbnailsSheet = false },
            sheetState = sheetState,
            containerColor = readingTheme.barBg,
            contentColor = readingTheme.text,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 18.dp)
            ) {
                Text(
                    text = "All Pages ($pageCount)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = readingTheme.text,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
                ) {
                    items(pageCount) { idx ->
                        val isCurrent = (idx + 1) == currentPage
                        PdfThumbnailTile(
                            pageIndex = idx,
                            isCurrent = isCurrent,
                            renderer = renderer,
                            cachedThumb = thumbBitmaps[idx],
                            accentColor = readingTheme.accent,
                            textColor = readingTheme.text,
                            borderColor = readingTheme.border,
                            onThumbRendered = { bmp ->
                                if (thumbBitmaps.size > 40) thumbBitmaps.clear()
                                thumbBitmaps[idx] = bmp
                            },
                            onClick = {
                                showThumbnailsSheet = false
                                jumpToPage(idx + 1)
                            }
                        )
                    }
                }
            }
        }
    }

    // ── View & Reading Settings Sheet ──
    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = readingTheme.barBg,
            contentColor = readingTheme.text,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Reading Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Page Theme", style = MaterialTheme.typography.labelLarge, color = readingTheme.subText)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PdfReadingTheme.entries.forEach { t ->
                            val selected = t == readingTheme
                            Surface(
                                onClick = { readingTheme = t },
                                shape = RoundedCornerShape(14.dp),
                                color = t.barBg,
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) t.accent else t.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = t.label,
                                    fontWeight = FontWeight.Bold,
                                    color = t.text,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Page Layout", style = MaterialTheme.typography.labelLarge, color = readingTheme.subText)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PdfLayoutMode.entries.forEach { mode ->
                            val selected = mode == layoutMode
                            Surface(
                                onClick = {
                                    val saved = currentPage
                                    layoutMode = mode
                                    zoomScale = 1f
                                    panOffsetX = 0f
                                    panOffsetY = 0f
                                    jumpToPage(saved)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) readingTheme.accent.copy(alpha = 0.16f) else readingTheme.stageBg,
                                border = BorderStroke(1.dp, if (selected) readingTheme.accent else readingTheme.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = mode.label,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) readingTheme.accent else readingTheme.text,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Document Info Sheet ──
    if (showInfoSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = sheetState,
            containerColor = readingTheme.barBg,
            contentColor = readingTheme.text,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("PDF Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                PdfInfoRow("File Name", file.name, readingTheme)
                PdfInfoRow("Pages", "$pageCount pages", readingTheme)
                PdfInfoRow("File Size", FormatUtils.formatBytes(file.length()), readingTheme)
                PdfInfoRow("Modified", FormatUtils.formatDate(file.lastModified()), readingTheme)
                PdfInfoRow("Location", file.parent ?: "", readingTheme)
            }
        }
    }
}

/**
 * Right-edge draggable fast-scroll bar with attached live `Page / Total` badge.
 */
@Composable
private fun PdfSidePageScrollbar(
    currentPage: Int,
    pageCount: Int,
    theme: PdfReadingTheme,
    onScrubToPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(true) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(currentPage, isDragging) {
        isVisible = true
        if (!isDragging) {
            kotlinx.coroutines.delay(1400)
            isVisible = false
        }
    }

    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = if (isVisible) 140 else 350),
        label = "pdfScrollAlpha"
    )

    val activeFraction = if (isDragging) {
        dragFraction
    } else {
        ((currentPage - 1).toFloat() / (pageCount - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    }
    val displayedPage = if (isDragging) {
        (1 + dragFraction * (pageCount - 1)).roundToInt().coerceIn(1, pageCount)
    } else {
        currentPage
    }

    BoxWithConstraints(
        modifier = modifier
            .width(96.dp)
            .pointerInput(pageCount) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        dragFraction = (offset.y / h).coerceIn(0f, 1f)
                        onScrubToPage((1 + dragFraction * (pageCount - 1)).roundToInt().coerceIn(1, pageCount))
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        dragFraction = (change.position.y / h).coerceIn(0f, 1f)
                        onScrubToPage((1 + dragFraction * (pageCount - 1)).roundToInt().coerceIn(1, pageCount))
                    }
                )
            }
    ) {
        if (alpha <= 0.01f && !isDragging) return@BoxWithConstraints

        val trackH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val thumbH = with(density) { 40.dp.toPx() }
        val maxOffset = (trackH - thumbH).coerceAtLeast(0f)
        val offsetY = (maxOffset * activeFraction).roundToInt()

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, offsetY) }
                .graphicsLayer { this.alpha = alpha },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDragging) theme.accent else Color(0xE6141821),
                border = BorderStroke(1.dp, if (isDragging) theme.accent else Color.White.copy(alpha = 0.14f)),
                shadowElevation = if (isDragging) 8.dp else 4.dp
            ) {
                Text(
                    text = "$displayedPage / $pageCount",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = if (isDragging) theme.accent else Color(0xB3374151),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .width(if (isDragging) 6.dp else 4.dp)
                    .height(40.dp)
            ) {}
        }
    }
}

@Composable
private fun PdfRenderedPageCard(
    pageIndex: Int,
    renderer: PdfRenderer?,
    cachedBitmap: Bitmap?,
    colorFilter: ColorFilter?,
    isDark: Boolean,
    onRendered: (Bitmap) -> Unit
) {
    val context = LocalContext.current

    LaunchedEffect(pageIndex, renderer, cachedBitmap) {
        if (cachedBitmap != null || renderer == null) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val bmp = synchronized(renderer) {
                    val page = renderer.openPage(pageIndex)
                    try {
                        val targetW = (context.resources.displayMetrics.widthPixels * 1.35f).toInt().coerceIn(1080, 1800)
                        val targetH = (targetW.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                        Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).also { bitmap ->
                            android.graphics.Canvas(bitmap).drawColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    } finally {
                        page.close()
                    }
                }
                withContext(Dispatchers.Main) { onRendered(bmp) }
            } catch (_: Exception) {
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isDark) Color(0xFF1A1D26) else Color.White,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (cachedBitmap != null) {
            Image(
                bitmap = cachedBitmap.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f / 1.414f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
        }
    }
}

@Composable
private fun PdfThumbnailTile(
    pageIndex: Int,
    isCurrent: Boolean,
    renderer: PdfRenderer?,
    cachedThumb: Bitmap?,
    accentColor: Color,
    textColor: Color,
    borderColor: Color,
    onThumbRendered: (Bitmap) -> Unit,
    onClick: () -> Unit
) {
    LaunchedEffect(pageIndex, renderer, cachedThumb) {
        if (cachedThumb != null || renderer == null) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val bmp = synchronized(renderer) {
                    val page = renderer.openPage(pageIndex)
                    try {
                        val tw = 240
                        val th = (tw.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                        Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888).also { bitmap ->
                            android.graphics.Canvas(bitmap).drawColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    } finally {
                        page.close()
                    }
                }
                withContext(Dispatchers.Main) { onThumbRendered(bmp) }
            } catch (_: Exception) {
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f / 1.38f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .border(if (isCurrent) 2.5.dp else 1.dp, if (isCurrent) accentColor else borderColor, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (cachedThumb != null) {
                Image(
                    bitmap = cachedThumb.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("${pageIndex + 1}", fontSize = 12.sp, color = Color.Gray)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${pageIndex + 1}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = if (isCurrent) accentColor else textColor
        )
    }
}

@Composable
private fun PdfDockButton(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(21.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PdfInfoRow(label: String, value: String, theme: PdfReadingTheme) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = theme.subText, modifier = Modifier.weight(0.32f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = theme.text, textAlign = TextAlign.End, modifier = Modifier.weight(0.68f))
    }
}

private fun sharePdf(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PDF via"))
    } catch (_: Exception) {
        Toast.makeText(context, "Failed to share PDF", Toast.LENGTH_SHORT).show()
    }
}

private fun printPdfDocument(context: Context, file: File) {
    try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val printAdapter = object : PrintDocumentAdapter() {
            override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?, cancellationSignal: CancellationSignal?, callback: LayoutResultCallback?, extras: Bundle?) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                callback?.onLayoutFinished(
                    PrintDocumentInfo.Builder(file.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(),
                    true
                )
            }
            override fun onWrite(pages: Array<out PageRange>?, destination: ParcelFileDescriptor?, cancellationSignal: CancellationSignal?, callback: WriteResultCallback?) {
                try {
                    file.inputStream().use { input ->
                        destination?.let { dest ->
                            FileOutputStream(dest.fileDescriptor).use { output -> input.copyTo(output) }
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage)
                }
            }
        }
        printManager.print(file.nameWithoutExtension, printAdapter, null)
    } catch (e: Exception) {
        Toast.makeText(context, "Print failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}
