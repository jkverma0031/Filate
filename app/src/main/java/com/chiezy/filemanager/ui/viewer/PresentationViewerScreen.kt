package com.chiezy.filemanager.ui.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PresentationViewerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }
    val theme = ViewerPaperTheme.LIGHT

    var renderedSlides by remember(filePath) { mutableStateOf<List<RenderedPptxSlide>?>(null) }
    var legacySlides by remember(filePath) { mutableStateOf<List<PresentationSlide>?>(null) }
    var formatLabel by remember(filePath) { mutableStateOf("Presentation") }
    var errorMessage by remember(filePath) { mutableStateOf<String?>(null) }

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    val zoomState = rememberViewerZoomState(minScale = 0.45f, maxScale = 4.0f)
    val listState = rememberLazyListState()

    LaunchedEffect(filePath) {
        withContext(Dispatchers.IO) {
            if (!file.exists()) {
                errorMessage = "File not found: ${file.name}"
                return@withContext
            }
            if (file.extension.equals("pptx", ignoreCase = true)) {
                runCatching {
                    val slides = PptxSlideRenderer.renderAllSlides(file)
                    if (slides.isNotEmpty()) {
                        renderedSlides = slides
                        formatLabel = "PowerPoint (.pptx)"
                    } else {
                        errorMessage = "No slides found in presentation."
                    }
                }.onFailure {
                    errorMessage = it.localizedMessage ?: "Failed to render presentation."
                }
            } else {
                when (val parsed = parseDocumentOffline(file)) {
                    is ParsedDocumentContent.Slides -> {
                        legacySlides = parsed.slides
                        formatLabel = parsed.formatLabel
                    }
                    is ParsedDocumentContent.Error -> errorMessage = parsed.message
                    else -> errorMessage = "Unsupported presentation format."
                }
            }
        }
    }

    val totalCount = renderedSlides?.size ?: legacySlides?.size ?: 0
    val matchIndices = remember(renderedSlides, legacySlides, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else renderedSlides?.mapIndexedNotNull { idx, s ->
            if (s.searchableText.contains(searchQuery, true)) idx else null
        } ?: legacySlides?.mapIndexedNotNull { idx, s ->
            if (s.title.contains(searchQuery, true) || s.bullets.any { it.contains(searchQuery, true) }) idx else null
        } ?: emptyList()
    }

    val currentSlideIndex by remember(totalCount) {
        derivedStateOf {
            listState.firstVisibleItemIndex.coerceIn(0, (totalCount - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.canvasBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ViewerTopBar(
            title = file.name,
            subtitle = if (totalCount > 0) "$formatLabel · $totalCount slides" else "Loading...",
            theme = theme,
            showSearch = showSearch,
            onToggleSearch = {
                showSearch = !showSearch
                if (!showSearch) searchQuery = ""
            },
            onNavigateBack = onNavigateBack,
            onShare = { shareViewerFile(context, file) }
        )

        ViewerFindBar(
            visible = showSearch,
            query = searchQuery,
            onQueryChange = { searchQuery = it; activeMatchIdx = 0 },
            matchCount = matchIndices.size,
            activeMatch = activeMatchIdx,
            onPrevMatch = {
                if (matchIndices.isNotEmpty()) {
                    activeMatchIdx = (activeMatchIdx - 1 + matchIndices.size) % matchIndices.size
                    scope.launch { listState.animateScrollToItem(matchIndices[activeMatchIdx]) }
                }
            },
            onNextMatch = {
                if (matchIndices.isNotEmpty()) {
                    activeMatchIdx = (activeMatchIdx + 1) % matchIndices.size
                    scope.launch { listState.animateScrollToItem(matchIndices[activeMatchIdx]) }
                }
            },
            onClose = { showSearch = false; searchQuery = "" },
            theme = theme
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .freeZoomStage(zoomState)
        ) {
            when {
                errorMessage != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Slideshow, null, tint = theme.accent, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(errorMessage ?: "Unable to open presentation", color = theme.text)
                    }
                }
                renderedSlides == null && legacySlides == null -> {
                    CircularProgressIndicator(color = theme.accent, modifier = Modifier.align(Alignment.Center))
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .applyViewerZoomGraphics(zoomState)
                    ) {
                        renderedSlides?.let { rSlides ->
                            itemsIndexed(rSlides, key = { idx, s -> "r_${s.index}_$idx" }) { idx, slide ->
                                val isActive = idx == currentSlideIndex
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color.White,
                                    border = BorderStroke(
                                        if (isActive) 1.5.dp else 0.5.dp,
                                        if (isActive) Color(0xFFD97706) else Color(0xFF343844)
                                    ),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(slide.aspectRatio)
                                ) {
                                    Image(
                                        bitmap = slide.bitmap.asImageBitmap(),
                                        contentDescription = "Slide ${slide.index}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        } ?: legacySlides?.let { lSlides ->
                            itemsIndexed(lSlides, key = { idx, s -> "l_${s.index}_$idx" }) { idx, slide ->
                                val isActive = idx == currentSlideIndex
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color.White,
                                    border = BorderStroke(
                                        if (isActive) 1.5.dp else 0.5.dp,
                                        if (isActive) Color(0xFFD97706) else Color(0xFF343844)
                                    ),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(slide.aspectRatio)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(18.dp),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = buildHighlightedText(slide.title, searchQuery, Color(0x88FACC15)),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF111827)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        slide.bullets.take(8).forEach { b ->
                                            Text(
                                                text = buildHighlightedText("• $b", searchQuery, Color(0x88FACC15)),
                                                fontSize = 13.sp,
                                                color = Color(0xFF334155),
                                                modifier = Modifier.padding(vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (totalCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xCC111318),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 18.dp, end = 16.dp)
                        ) {
                            Text(
                                text = "Slide ${currentSlideIndex + 1} of $totalCount",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    ViewerZoomControlsPill(
                        zoomState = zoomState,
                        theme = theme,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                    )
                }
            }
        }

        // Bottom Slide Preview Filmstrip
        val rSlides = renderedSlides
        if (rSlides != null && rSlides.size > 1) {
            val stripState = rememberLazyListState()
            LaunchedEffect(currentSlideIndex) {
                stripState.animateScrollToItem(currentSlideIndex)
            }
            LazyRow(
                state = stripState,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.surfaceBg)
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(rSlides) { idx, slide ->
                    val selected = idx == currentSlideIndex
                    Box(
                        modifier = Modifier
                            .width(88.dp)
                            .aspectRatio(slide.aspectRatio)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { scope.launch { listState.animateScrollToItem(idx) } }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White,
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) theme.accent else theme.border
                            ),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Image(
                                bitmap = slide.bitmap.asImageBitmap(),
                                contentDescription = "Slide ${slide.index}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (selected) theme.accent else Color(0xCC111318),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                        ) {
                            Text(
                                text = "${slide.index}",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
