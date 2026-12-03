package com.chiezy.filemanager.ui.viewer

import android.content.Context
import android.content.Intent
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TextFormat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.chiezy.filemanager.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private enum class ReaderSurfaceTheme(
    val label: String,
    val canvasBg: Color,
    val surfaceBg: Color,
    val text: Color,
    val subText: Color,
    val accent: Color,
    val border: Color,
    val syntaxKeyword: Color,
    val syntaxString: Color,
    val syntaxNumber: Color,
    val syntaxComment: Color
) {
    PAPER(
        "Light", Color(0xFFF3F4F6), Color(0xFFFFFFFF), Color(0xFF111827), Color(0xFF6B7280),
        Color(0xFF2563EB), Color(0xFFE5E7EB),
        Color(0xFF7C3AED), Color(0xFF047857), Color(0xFFD97706), Color(0xFF9CA3AF)
    ),
    SEPIA(
        "Sepia", Color(0xFFECE2D0), Color(0xFFF8F2E6), Color(0xFF2B2118), Color(0xFF6E5C4A),
        Color(0xFFB45309), Color(0xFFDCCEB8),
        Color(0xFF9333EA), Color(0xFF15803D), Color(0xFFC2410C), Color(0xFF8C7A68)
    ),
    DARK(
        "Dark", Color(0xFF0B0D12), Color(0xFF141821), Color(0xFFF3F4F6), Color(0xFF9CA3AF),
        Color(0xFF38BDF8), Color(0xFF252B3A),
        Color(0xFFC084FC), Color(0xFF34D399), Color(0xFFFBBF24), Color(0xFF6B7280)
    )
}

private enum class ReaderFontChoice(val label: String, val family: FontFamily) {
    SANS("Sans", FontFamily.SansSerif),
    SERIF("Serif", FontFamily.Serif),
    MONO("Mono", FontFamily.Monospace)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun UniversalDocumentViewerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }

    var parsed by remember(filePath) { mutableStateOf<ParsedDocumentContent?>(null) }
    var theme by remember { mutableStateOf(ReaderSurfaceTheme.PAPER) }
    var fontChoice by remember { mutableStateOf(ReaderFontChoice.SANS) }
    var fontScale by remember { mutableFloatStateOf(1.0f) }

    var showChrome by remember { mutableStateOf(true) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    var showLineNumbers by remember { mutableStateOf(true) }
    var wordWrap by remember { mutableStateOf(true) }
    var showHtmlSource by remember { mutableStateOf(false) }

    var selectedSheetIdx by remember { mutableIntStateOf(0) }
    var selectedCellRef by remember { mutableStateOf("A1") }
    var selectedCellValue by remember { mutableStateOf("") }

    LaunchedEffect(filePath) {
        selectedSheetIdx = 0
        selectedCellRef = "A1"
        selectedCellValue = ""
        searchQuery = ""
        showSearch = false
        val loaded = withContext(Dispatchers.IO) { parseDocumentOffline(file) }
        parsed = loaded
        if (loaded is ParsedDocumentContent.CodeOrText && loaded.isCode) {
            theme = ReaderSurfaceTheme.DARK
        }
    }

    val isSheet = parsed is ParsedDocumentContent.Sheets
    val isCode = parsed is ParsedDocumentContent.CodeOrText
    val isWeb = parsed is ParsedDocumentContent.WebPage
    val isSlides = parsed is ParsedDocumentContent.Slides
    val allowImmersiveHide = isSlides

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.canvasBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ── Single Clean Top Bar (Back, Title, Search, Aa, Share) ──
        AnimatedVisibility(
            visible = showChrome || !allowImmersiveHide || showSearch,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it }
        ) {
            Column(modifier = Modifier.fillMaxWidth().background(theme.surfaceBg)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = theme.text)
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = theme.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when (val c = parsed) {
                            is ParsedDocumentContent.Sheets -> "${c.formatLabel} • ${c.sheets.size} sheet(s)"
                            is ParsedDocumentContent.RichDoc -> c.formatLabel
                            is ParsedDocumentContent.Slides -> "${c.formatLabel} • ${c.slides.size} slides"
                            is ParsedDocumentContent.WebPage -> "${c.formatLabel} • Offline Preview"
                            is ParsedDocumentContent.CodeOrText -> "${c.formatLabel} • ${c.lines.size} lines"
                            else -> file.extension.uppercase()
                        }
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = theme.subText, maxLines = 1)
                    }

                    if (isWeb) {
                        IconButton(onClick = { showHtmlSource = !showHtmlSource }) {
                            Icon(
                                imageVector = if (showHtmlSource) Icons.Rounded.Language else Icons.Rounded.Code,
                                contentDescription = "Toggle Source",
                                tint = theme.accent
                            )
                        }
                    } else if (!isSlides) {
                        IconButton(onClick = { showSearch = !showSearch; activeMatchIdx = 0 }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Find", tint = if (showSearch) theme.accent else theme.text)
                        }
                    }

                    IconButton(onClick = { showAppearanceSheet = true }) {
                        Icon(Icons.Rounded.TextFormat, contentDescription = "Display Settings", tint = theme.text)
                    }

                    IconButton(onClick = { shareDocumentFile(context, file) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = theme.text)
                    }
                }
                HorizontalDivider(color = theme.border)
            }
        }

        // ── Viewer Stage ──
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .let { if (!isSlides) it.pinchZoomable() else it }
        ) {
        when (val content = parsed) {
            null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.accent)
                }
            }

            is ParsedDocumentContent.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Description, null, tint = theme.subText, modifier = Modifier.size(48.dp))
                        Text(content.message, style = MaterialTheme.typography.bodyMedium, color = theme.text, textAlign = TextAlign.Center)
                    }
                }
            }

            // 1. RICH DOCUMENT READER (Selectable Text + Interactive Height Scrollbar)
            is ParsedDocumentContent.RichDoc -> {
                val listState = rememberLazyListState()
                val matchIndices = remember(content, searchQuery) {
                    if (searchQuery.isBlank()) emptyList()
                    else content.blocks.mapIndexedNotNull { idx, blk ->
                        val matches = when (blk) {
                            is DocBlock.Heading -> blk.text.contains(searchQuery, true)
                            is DocBlock.Paragraph -> blk.text.contains(searchQuery, true)
                            is DocBlock.TableBlock -> blk.rows.any { r -> r.any { it.contains(searchQuery, true) } }
                            DocBlock.Divider -> false
                        }
                        if (matches) idx else null
                    }
                }

                if (showSearch) {
                    FindInDocumentBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it; activeMatchIdx = 0 },
                        matchCount = matchIndices.size,
                        activeMatch = activeMatchIdx,
                        onPrev = {
                            if (matchIndices.isNotEmpty()) {
                                activeMatchIdx = if (activeMatchIdx > 0) activeMatchIdx - 1 else matchIndices.lastIndex
                                scope.launch { listState.animateScrollToItem(matchIndices[activeMatchIdx]) }
                            }
                        },
                        onNext = {
                            if (matchIndices.isNotEmpty()) {
                                activeMatchIdx = (activeMatchIdx + 1) % matchIndices.size
                                scope.launch { listState.animateScrollToItem(matchIndices[activeMatchIdx]) }
                            }
                        },
                        onClose = { showSearch = false; searchQuery = "" },
                        theme = theme
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(theme.surfaceBg)
                ) {
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 24.dp, top = 20.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(content.blocks) { _, block ->
                                when (block) {
                                    is DocBlock.Heading -> {
                                        val sizeSp = when (block.level) {
                                            1 -> 23f * fontScale
                                            2 -> 19f * fontScale
                                            else -> 16.5f * fontScale
                                        }
                                        Text(
                                            text = highlightQuery(block.text, searchQuery),
                                            fontFamily = fontChoice.family,
                                            fontSize = sizeSp.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = theme.text,
                                            lineHeight = (sizeSp * 1.32f).sp,
                                            modifier = Modifier.padding(top = if (block.level == 1) 6.dp else 4.dp)
                                        )
                                    }

                                    is DocBlock.Paragraph -> {
                                        val bodySp = 15.5f * fontScale
                                        Row(verticalAlignment = Alignment.Top) {
                                            if (block.isBullet) {
                                                Text("•  ", fontSize = bodySp.sp, fontWeight = FontWeight.Bold, color = theme.accent)
                                            }
                                            Text(
                                                text = highlightQuery(block.text, searchQuery),
                                                fontFamily = fontChoice.family,
                                                fontSize = bodySp.sp,
                                                lineHeight = (bodySp * 1.62f).sp,
                                                color = theme.text,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    is DocBlock.TableBlock -> {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = theme.canvasBg,
                                            border = BorderStroke(1.dp, theme.border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column {
                                                block.rows.forEachIndexed { rIdx, row ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(if (rIdx == 0) theme.accent.copy(alpha = 0.10f) else Color.Transparent)
                                                    ) {
                                                        row.forEach { cell ->
                                                            Text(
                                                                text = highlightQuery(cell, searchQuery),
                                                                fontSize = (13f * fontScale).sp,
                                                                fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                                                color = theme.text,
                                                                modifier = Modifier.weight(1f).padding(10.dp)
                                                            )
                                                        }
                                                    }
                                                    if (rIdx < block.rows.lastIndex) HorizontalDivider(color = theme.border)
                                                }
                                            }
                                        }
                                    }

                                    DocBlock.Divider -> HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = theme.border)
                                }
                            }
                        }
                    }

                    // Interactive Vertical Height Scrollbar
                    VerticalLazyScrollbar(
                        listState = listState,
                        totalItems = content.blocks.size,
                        accentColor = theme.accent,
                        trackColor = theme.border,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(vertical = 8.dp, horizontal = 3.dp)
                    )
                }
            }

            // 2. SPREADSHEET WORKBOOK VIEWER (Height + Width Scrollbars + Selectable Inspector)
            is ParsedDocumentContent.Sheets -> {
                val activeSheet = content.sheets.getOrNull(selectedSheetIdx)
                val sheetListState = rememberLazyListState()
                val horizScroll = rememberScrollState()
                val matchRowIndices = remember(activeSheet, searchQuery) {
                    if (activeSheet == null || searchQuery.isBlank()) emptyList()
                    else activeSheet.rows.mapIndexedNotNull { idx, row ->
                        if (row.any { it.contains(searchQuery, true) }) idx else null
                    }
                }

                if (showSearch) {
                    FindInDocumentBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it; activeMatchIdx = 0 },
                        matchCount = matchRowIndices.size,
                        activeMatch = activeMatchIdx,
                        onPrev = {
                            if (matchRowIndices.isNotEmpty()) {
                                activeMatchIdx = if (activeMatchIdx > 0) activeMatchIdx - 1 else matchRowIndices.lastIndex
                                scope.launch { sheetListState.animateScrollToItem(matchRowIndices[activeMatchIdx] + 1) }
                            }
                        },
                        onNext = {
                            if (matchRowIndices.isNotEmpty()) {
                                activeMatchIdx = (activeMatchIdx + 1) % matchRowIndices.size
                                scope.launch { sheetListState.animateScrollToItem(matchRowIndices[activeMatchIdx] + 1) }
                            }
                        },
                        onClose = { showSearch = false; searchQuery = "" },
                        theme = theme
                    )
                }

                // Selectable Cell Inspector Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(theme.surfaceBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = selectedCellRef,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF059669),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    SelectionContainer(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedCellValue.ifEmpty { "Tap any cell to inspect or copy value" },
                            fontSize = 13.sp,
                            color = if (selectedCellValue.isEmpty()) theme.subText else theme.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = theme.border)

                if (activeSheet == null || activeSheet.rows.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Worksheet is empty", color = theme.subText)
                    }
                } else {
                    val colCount = remember(activeSheet) { (activeSheet.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1) }
                    val cellWidth = (128 * fontScale).dp

                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = sheetListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(horizScroll)
                        ) {
                            stickyHeader {
                                Row(modifier = Modifier.background(theme.canvasBg)) {
                                    Box(
                                        modifier = Modifier.width(46.dp).height(32.dp).border(0.5.dp, theme.border),
                                        contentAlignment = Alignment.Center
                                    ) { Text("", fontSize = 11.sp) }
                                    for (c in 0 until colCount) {
                                        Box(
                                            modifier = Modifier.width(cellWidth).height(32.dp).border(0.5.dp, theme.border),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(columnIndexToLetters(c), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = theme.subText)
                                        }
                                    }
                                }
                            }

                            itemsIndexed(activeSheet.rows) { rIdx, row ->
                                val isHeaderRow = rIdx == 0
                                Row(
                                    modifier = Modifier.background(
                                        if (isHeaderRow) Color(0xFF10B981).copy(alpha = 0.10f)
                                        else if (rIdx % 2 == 1) theme.surfaceBg
                                        else theme.canvasBg
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(46.dp)
                                            .background(theme.canvasBg)
                                            .border(0.5.dp, theme.border)
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${rIdx + 1}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = theme.subText)
                                    }
                                    for (c in 0 until colCount) {
                                        val cellVal = row.getOrElse(c) { "" }
                                        val ref = "${columnIndexToLetters(c)}${rIdx + 1}"
                                        val isSelected = ref == selectedCellRef
                                        Box(
                                            modifier = Modifier
                                                .width(cellWidth)
                                                .border(
                                                    width = if (isSelected) 1.8.dp else 0.5.dp,
                                                    color = if (isSelected) Color(0xFF10B981) else theme.border
                                                )
                                                .clickable {
                                                    selectedCellRef = ref
                                                    selectedCellValue = cellVal
                                                }
                                                .padding(horizontal = 9.dp, vertical = 9.dp)
                                        ) {
                                            Text(
                                                text = highlightQuery(cellVal, searchQuery),
                                                fontSize = (12.5f * fontScale).sp,
                                                fontWeight = if (isHeaderRow) FontWeight.Bold else FontWeight.Normal,
                                                color = theme.text,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Vertical Height Scrollbar
                        VerticalLazyScrollbar(
                            listState = sheetListState,
                            totalItems = activeSheet.rows.size + 1,
                            accentColor = Color(0xFF10B981),
                            trackColor = theme.border,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(top = 34.dp, bottom = 14.dp, end = 3.dp)
                        )

                        // Horizontal Width Scrollbar
                        HorizontalScrollIndicator(
                            scrollState = horizScroll,
                            accentColor = Color(0xFF10B981),
                            trackColor = theme.border,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 16.dp, bottom = 4.dp)
                        )
                    }
                }

                // Bottom Workbook Sheet Tabs
                if (content.sheets.size > 1) {
                    HorizontalDivider(color = theme.border)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().background(theme.surfaceBg),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(content.sheets) { idx, sheet ->
                            val selected = idx == selectedSheetIdx
                            Surface(
                                onClick = {
                                    selectedSheetIdx = idx
                                    selectedCellRef = "A1"
                                    selectedCellValue = sheet.rows.firstOrNull()?.firstOrNull().orEmpty()
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) Color(0xFF10B981).copy(alpha = 0.16f) else theme.canvasBg,
                                border = BorderStroke(1.dp, if (selected) Color(0xFF10B981) else theme.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.TableChart, null, tint = if (selected) Color(0xFF059669) else theme.subText, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = sheet.name,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color(0xFF059669) else theme.text
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. PRESENTATION SLIDE DECK (Selectable Text)
            is ParsedDocumentContent.Slides -> {
                val pagerState = rememberPagerState(pageCount = { content.slides.size })
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0E1016))
                        .pointerInput(Unit) { detectTapGestures(onTap = { showChrome = !showChrome }) },
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                            val slide = content.slides[page]
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = theme.surfaceBg,
                                    shadowElevation = 12.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .pinchZoomable()
                                ) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(theme.accent))
                                        SelectionContainer {
                                            LazyColumn(
                                                modifier = Modifier.fillMaxSize().padding(20.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                item {
                                                    Text(
                                                        text = slide.title,
                                                        fontFamily = fontChoice.family,
                                                        fontSize = (20f * fontScale).sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = theme.text
                                                    )
                                                    HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = theme.border)
                                                }
                                                itemsIndexed(slide.bullets) { _, bullet ->
                                                    Row(verticalAlignment = Alignment.Top) {
                                                        Text("•  ", fontSize = (14.5f * fontScale).sp, fontWeight = FontWeight.Bold, color = theme.accent)
                                                        Text(
                                                            text = bullet,
                                                            fontFamily = fontChoice.family,
                                                            fontSize = (14.5f * fontScale).sp,
                                                            lineHeight = (21f * fontScale).sp,
                                                            color = theme.text,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showChrome) {
                        Column(modifier = Modifier.fillMaxWidth().background(Color(0xFF151822))) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(content.slides) { idx, slide ->
                                    val selected = idx == pagerState.currentPage
                                    Surface(
                                        onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) theme.accent.copy(alpha = 0.2f) else Color(0xFF1E2330),
                                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) theme.accent else Color.White.copy(alpha = 0.14f)),
                                        modifier = Modifier.width(86.dp).height(52.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                            Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = theme.accent)
                                            Text(slide.title, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. OFFLINE HTML / MHT VIEWER
            is ParsedDocumentContent.WebPage -> {
                if (showHtmlSource) {
                    IdeCodeViewer(
                        lines = content.rawSourceLines,
                        isCode = true,
                        searchQuery = searchQuery,
                        showSearch = showSearch,
                        activeMatchIdx = activeMatchIdx,
                        onQueryChange = { searchQuery = it; activeMatchIdx = 0 },
                        onActiveMatchChange = { activeMatchIdx = it },
                        onCloseSearch = { showSearch = false; searchQuery = "" },
                        showLineNumbers = showLineNumbers,
                        wordWrap = wordWrap,
                        fontScale = fontScale,
                        theme = theme
                    )
                } else {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = false
                                settings.allowFileAccess = false
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                loadDataWithBaseURL(null, content.html, "text/html", "UTF-8", null)
                            }
                        },
                        modifier = Modifier.fillMaxSize().background(Color.White)
                    )
                }
            }

            // 5. CODE, CONFIG, LOGS & TEXT VIEWER (Selectable + Height/Width Scrollbars)
            is ParsedDocumentContent.CodeOrText -> {
                IdeCodeViewer(
                    lines = content.lines,
                    isCode = content.isCode,
                    searchQuery = searchQuery,
                    showSearch = showSearch,
                    activeMatchIdx = activeMatchIdx,
                    onQueryChange = { searchQuery = it; activeMatchIdx = 0 },
                    onActiveMatchChange = { activeMatchIdx = it },
                    onCloseSearch = { showSearch = false; searchQuery = "" },
                    showLineNumbers = showLineNumbers,
                    wordWrap = wordWrap,
                    fontScale = fontScale,
                    theme = theme
                )
            }
        }
        }
    }

    // ── Modern `Aa` Display Settings Bottom Sheet (With Sleek Modern Slider) ──
    if (showAppearanceSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAppearanceSheet = false },
            sheetState = sheetState,
            containerColor = theme.surfaceBg,
            contentColor = theme.text,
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
                Text("Display Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReaderSurfaceTheme.entries.forEach { t ->
                        val selected = t == theme
                        Surface(
                            onClick = { theme = t },
                            shape = RoundedCornerShape(14.dp),
                            color = t.surfaceBg,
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

                // Modern Minimalist Text Size Slider
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Text Size", style = MaterialTheme.typography.labelLarge, color = theme.subText)
                        Text("${(fontScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = theme.accent)
                    }
                    ModernReaderSlider(
                        value = fontScale,
                        onValueChange = { fontScale = it },
                        valueRange = 0.8f..1.6f,
                        activeColor = theme.accent,
                        trackColor = theme.border,
                        thumbColor = theme.surfaceBg,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!isSheet && !isCode) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReaderFontChoice.entries.forEach { choice ->
                            val selected = choice == fontChoice
                            Surface(
                                onClick = { fontChoice = choice },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) theme.accent.copy(alpha = 0.16f) else theme.canvasBg,
                                border = BorderStroke(1.dp, if (selected) theme.accent else theme.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = choice.label,
                                    fontFamily = choice.family,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) theme.accent else theme.text,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                if (isCode || showHtmlSource) {
                    HorizontalDivider(color = theme.border)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Line Numbers", style = MaterialTheme.typography.bodyMedium, color = theme.text)
                        Switch(checked = showLineNumbers, onCheckedChange = { showLineNumbers = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Word Wrap", style = MaterialTheme.typography.bodyMedium, color = theme.text)
                        Switch(checked = wordWrap, onCheckedChange = { wordWrap = it })
                    }
                }
            }
        }
    }
}

/**
 * Sleek modern slider (slim 5dp pill track + crisp circular ringed thumb — replaces bulky M3 bar thumb).
 */
@Composable
internal fun ModernReaderSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeColor: Color,
    trackColor: Color,
    thumbColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val curOnChange by rememberUpdatedState(onValueChange)
    val minV = valueRange.start
    val maxV = valueRange.endInclusive
    val span = (maxV - minV).coerceAtLeast(0.0001f)
    val norm = ((value - minV) / span).coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }

    Canvas(
        modifier = modifier
            .height(32.dp)
            .pointerInput(minV, maxV) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    curOnChange(minV + frac * span)
                }
            }
            .pointerInput(minV, maxV) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        curOnChange(minV + frac * span)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        curOnChange(minV + frac * span)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false }
                )
            }
    ) {
        val pad = 11.dp.toPx()
        val trackW = (size.width - pad * 2).coerceAtLeast(1f)
        val cy = size.height / 2f
        val trackH = 5.dp.toPx()

        drawLine(trackColor, Offset(pad, cy), Offset(pad + trackW, cy), strokeWidth = trackH, cap = StrokeCap.Round)
        drawLine(activeColor, Offset(pad, cy), Offset(pad + trackW * norm, cy), strokeWidth = trackH, cap = StrokeCap.Round)

        val thumbX = pad + trackW * norm
        val haloR = if (isDragging) 14.dp.toPx() else 10.dp.toPx()
        drawCircle(activeColor.copy(alpha = if (isDragging) 0.22f else 0.14f), radius = haloR, center = Offset(thumbX, cy))
        drawCircle(activeColor, radius = 9.dp.toPx(), center = Offset(thumbX, cy))
        drawCircle(thumbColor, radius = 6.dp.toPx(), center = Offset(thumbX, cy))
    }
}

/**
 * Enterprise auto-hiding fast-scroller (Google Docs / Kindle style):
 * Completely invisible when idle; fades in smoothly while scrolling or dragging the edge,
 * displaying a sleek pill thumb + live percentage readout bubble while dragged.
 */
@Composable
private fun VerticalLazyScrollbar(
    listState: LazyListState,
    totalItems: Int,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    if (totalItems <= 1) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }

    val scrollInfo by remember(listState, totalItems) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val visibleCount = layout.visibleItemsInfo.size.coerceAtLeast(1)
            val canScroll = listState.canScrollForward || listState.canScrollBackward
            val maxFirst = (totalItems - visibleCount).coerceAtLeast(1)
            val progress = (listState.firstVisibleItemIndex.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
            Triple(canScroll, progress, listState.isScrollInProgress)
        }
    }

    val (canScroll, progress, isScrolling) = scrollInfo
    if (!canScroll) return

    LaunchedEffect(isScrolling, isDragging) {
        if (isScrolling || isDragging) {
            isVisible = true
        } else {
            kotlinx.coroutines.delay(1100)
            isVisible = false
        }
    }

    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = if (isVisible) 140 else 320),
        label = "scrollbarAlpha"
    )

    if (alpha <= 0.01f && !isDragging) return

    BoxWithConstraints(
        modifier = modifier
            .width(72.dp)
            .pointerInput(totalItems) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val frac = (offset.y / h).coerceIn(0f, 1f)
                        val target = (frac * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                        scope.launch { listState.scrollToItem(target) }
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val frac = (change.position.y / h).coerceIn(0f, 1f)
                        val target = (frac * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                        scope.launch { listState.scrollToItem(target) }
                    }
                )
            }
    ) {
        val trackH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val thumbH = with(density) { 42.dp.toPx() }
        val maxOffset = (trackH - thumbH).coerceAtLeast(0f)
        val offsetY = (maxOffset * progress).roundToInt()
        val pct = (progress * 100).roundToInt()

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, offsetY) }
                .graphicsLayer { this.alpha = alpha },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isDragging) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xE6181B24),
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = "$pct%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isDragging) accentColor else Color(0x99374151),
                shadowElevation = if (isDragging) 4.dp else 1.dp,
                modifier = Modifier
                    .width(if (isDragging) 6.dp else 4.dp)
                    .height(42.dp)
            ) {}
        }
    }
}

/**
 * Auto-hiding bottom horizontal scroll capsule for wide spreadsheets & unwrapped code.
 */
@Composable
private fun HorizontalScrollIndicator(
    scrollState: ScrollState,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    if (scrollState.maxValue <= 0) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(scrollState.isScrollInProgress, isDragging) {
        if (scrollState.isScrollInProgress || isDragging) {
            isVisible = true
        } else {
            kotlinx.coroutines.delay(1100)
            isVisible = false
        }
    }

    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = if (isVisible) 140 else 320),
        label = "hScrollAlpha"
    )

    if (alpha <= 0.01f && !isDragging) return

    BoxWithConstraints(
        modifier = modifier
            .height(16.dp)
            .pointerInput(scrollState.maxValue) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val frac = (offset.x / w).coerceIn(0f, 1f)
                        scope.launch { scrollState.scrollTo((frac * scrollState.maxValue).roundToInt()) }
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val frac = (change.position.x / w).coerceIn(0f, 1f)
                        scope.launch { scrollState.scrollTo((frac * scrollState.maxValue).roundToInt()) }
                    }
                )
            }
    ) {
        val trackW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val totalContentW = trackW + scrollState.maxValue
        val thumbFraction = (trackW / totalContentW).coerceIn(0.14f, 0.65f)
        val thumbW = (trackW * thumbFraction).coerceAtLeast(with(density) { 44.dp.toPx() })
        val progress = (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
        val offsetX = ((trackW - thumbW).coerceAtLeast(0f) * progress).roundToInt()

        Surface(
            shape = CircleShape,
            color = if (isDragging) accentColor else Color(0x99374151),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(offsetX, 0) }
                .graphicsLayer { this.alpha = alpha }
                .width(with(density) { thumbW.toDp() })
                .height(if (isDragging) 6.dp else 4.dp)
        ) {}
    }
}

@Composable
private fun IdeCodeViewer(
    lines: List<String>,
    isCode: Boolean,
    searchQuery: String,
    showSearch: Boolean,
    activeMatchIdx: Int,
    onQueryChange: (String) -> Unit,
    onActiveMatchChange: (Int) -> Unit,
    onCloseSearch: () -> Unit,
    showLineNumbers: Boolean,
    wordWrap: Boolean,
    fontScale: Float,
    theme: ReaderSurfaceTheme
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val horizScroll = rememberScrollState()
    val fontSizeSp = (if (isCode) 12.5f else 15f) * fontScale

    val matchLineIndices = remember(lines, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else lines.mapIndexedNotNull { idx, s -> if (s.contains(searchQuery, true)) idx else null }
    }

    Column(modifier = Modifier.fillMaxSize().background(theme.surfaceBg)) {
        if (showSearch) {
            FindInDocumentBar(
                query = searchQuery,
                onQueryChange = onQueryChange,
                matchCount = matchLineIndices.size,
                activeMatch = activeMatchIdx,
                onPrev = {
                    if (matchLineIndices.isNotEmpty()) {
                        val prev = if (activeMatchIdx > 0) activeMatchIdx - 1 else matchLineIndices.lastIndex
                        onActiveMatchChange(prev)
                        scope.launch { listState.animateScrollToItem(matchLineIndices[prev]) }
                    }
                },
                onNext = {
                    if (matchLineIndices.isNotEmpty()) {
                        val next = (activeMatchIdx + 1) % matchLineIndices.size
                        onActiveMatchChange(next)
                        scope.launch { listState.animateScrollToItem(matchLineIndices[next]) }
                    }
                },
                onClose = onCloseSearch,
                theme = theme
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            SelectionContainer {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!wordWrap) Modifier.horizontalScroll(horizScroll) else Modifier),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp, end = 16.dp)
                ) {
                    itemsIndexed(lines) { idx, line ->
                        val isCurrentMatchLine = matchLineIndices.getOrNull(activeMatchIdx) == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isCurrentMatchLine) theme.accent.copy(alpha = 0.14f) else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            if (showLineNumbers) {
                                Text(
                                    text = "${idx + 1}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = (11f * fontScale).sp,
                                    color = theme.subText.copy(alpha = 0.55f),
                                    modifier = Modifier.width(44.dp)
                                )
                            }
                            Text(
                                text = if (isCode) highlightCodeLine(line, searchQuery, theme) else highlightQuery(line, searchQuery),
                                fontFamily = if (isCode) FontFamily.Monospace else FontFamily.SansSerif,
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.48f).sp,
                                color = theme.text,
                                softWrap = wordWrap,
                                maxLines = if (wordWrap) Int.MAX_VALUE else 1,
                                modifier = if (wordWrap) Modifier.weight(1f) else Modifier
                            )
                        }
                    }
                }
            }

            VerticalLazyScrollbar(
                listState = listState,
                totalItems = lines.size,
                accentColor = theme.accent,
                trackColor = theme.border,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp, horizontal = 3.dp)
            )

            if (!wordWrap) {
                HorizontalScrollIndicator(
                    scrollState = horizScroll,
                    accentColor = theme.accent,
                    trackColor = theme.border,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 16.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun FindInDocumentBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    activeMatch: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    theme: ReaderSurfaceTheme
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.surfaceBg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Find in file...", fontSize = 13.sp, color = theme.subText) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = theme.text,
                unfocusedTextColor = theme.text,
                focusedBorderColor = theme.accent,
                unfocusedBorderColor = theme.border
            ),
            modifier = Modifier.weight(1f)
        )
        if (query.isNotBlank()) {
            Text(
                text = if (matchCount == 0) "0/0" else "${activeMatch + 1}/$matchCount",
                style = MaterialTheme.typography.labelSmall,
                color = theme.subText,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(onClick = onPrev, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous", tint = theme.text)
            }
            IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next", tint = theme.text)
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Close Search", tint = theme.subText)
        }
    }
    HorizontalDivider(color = theme.border)
}

private val CodeKeywordRegex = Regex("\\b(fun|val|var|class|interface|object|package|import|return|if|else|when|for|while|try|catch|public|private|internal|override|suspend|true|false|null|def|const|let|async|await|SELECT|FROM|WHERE|INSERT|UPDATE|DELETE)\\b")
private val CodeStringRegex = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'")
private val CodeNumberRegex = Regex("\\b\\d+(\\.\\d+)?\\b")

private fun highlightCodeLine(line: String, query: String, theme: ReaderSurfaceTheme): AnnotatedString {
    val trimmed = line.trimStart()
    return buildAnnotatedString {
        append(line)
        if (trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("/*") || trimmed.startsWith("*")) {
            addStyle(SpanStyle(color = theme.syntaxComment), 0, line.length)
        } else {
            CodeKeywordRegex.findAll(line).forEach { m ->
                addStyle(SpanStyle(color = theme.syntaxKeyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
            }
            CodeNumberRegex.findAll(line).forEach { m ->
                addStyle(SpanStyle(color = theme.syntaxNumber), m.range.first, m.range.last + 1)
            }
            CodeStringRegex.findAll(line).forEach { m ->
                addStyle(SpanStyle(color = theme.syntaxString), m.range.first, m.range.last + 1)
            }
        }
        if (query.isNotBlank()) {
            var idx = line.indexOf(query, ignoreCase = true)
            while (idx >= 0) {
                addStyle(SpanStyle(background = Color(0xFFFACC15), color = Color.Black, fontWeight = FontWeight.Bold), idx, idx + query.length)
                idx = line.indexOf(query, startIndex = idx + query.length, ignoreCase = true)
            }
        }
    }
}

private fun highlightQuery(text: String, query: String): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var idx = text.indexOf(query, ignoreCase = true)
        while (idx >= 0) {
            addStyle(SpanStyle(background = Color(0xFFFACC15), color = Color.Black, fontWeight = FontWeight.Bold), idx, idx + query.length)
            idx = text.indexOf(query, startIndex = idx + query.length, ignoreCase = true)
        }
    }
}

private fun columnIndexToLetters(index: Int): String {
    var n = index + 1
    val sb = StringBuilder()
    while (n > 0) {
        val rem = (n - 1) % 26
        sb.append(('A'.code + rem).toChar())
        n = (n - 1) / 26
    }
    return sb.reverse().toString()
}

private fun shareDocumentFile(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = FileUtils.getMimeType(file)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    } catch (_: Exception) {
        Toast.makeText(context, "Unable to share file", Toast.LENGTH_SHORT).show()
    }
}


@Composable
private fun Modifier.pinchZoomable(
    minScale: Float = 0.5f,
    maxScale: Float = 3.5f
): Modifier {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var containerSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    return this
        .onSizeChanged { containerSize = it }
        .pointerInput(Unit) {
            detectTapGestures(
                onDoubleTap = {
                    if (scale != 1f) {
                        scale = 1f
                        offset = androidx.compose.ui.geometry.Offset.Zero
                    } else {
                        scale = 2f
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
                    if (pointerCount >= 2 || scale > 1.01f) {
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val newScale = (scale * zoomChange).coerceIn(minScale, maxScale)
                        scale = if (newScale in 0.96f..1.04f && zoomChange == 1f) 1f else newScale
                        if (scale <= 1.0f) {
                            offset = androidx.compose.ui.geometry.Offset.Zero
                        } else {
                            val maxX = (containerSize.width * (scale - 1f)) / 2f
                            val maxY = (containerSize.height * (scale - 1f)) / 2f
                            offset = androidx.compose.ui.geometry.Offset(
                                x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                            )
                        }
                        if (pointerCount >= 2 || scale > 1.01f) {
                            event.changes.forEach { it.consume() }
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
        }
}
