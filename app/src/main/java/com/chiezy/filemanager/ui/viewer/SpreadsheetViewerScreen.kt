package com.chiezy.filemanager.ui.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SpreadsheetViewerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }
    val theme = ViewerPaperTheme.LIGHT

    var sheetsContent by remember(filePath) { mutableStateOf<ParsedDocumentContent.Sheets?>(null) }
    var errorMessage by remember(filePath) { mutableStateOf<String?>(null) }
    var activeSheetIdx by remember(filePath) { mutableIntStateOf(0) }
    var selectedCell by remember(filePath) { mutableStateOf<Pair<Int, Int>?>(null) }

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    val zoomState = rememberViewerZoomState(minScale = 0.45f, maxScale = 4.0f)
    val listState = rememberLazyListState()
    val horizScroll = rememberScrollState()

    LaunchedEffect(filePath) {
        withContext(Dispatchers.IO) {
            when (val parsed = parseDocumentOffline(file)) {
                is ParsedDocumentContent.Sheets -> sheetsContent = parsed
                is ParsedDocumentContent.Error -> errorMessage = parsed.message
                else -> errorMessage = "Unsupported spreadsheet format."
            }
        }
    }

    val sheets = sheetsContent?.sheets ?: emptyList()
    val activeSheet = sheets.getOrNull(activeSheetIdx)
    val matchRowIndices = remember(activeSheet, searchQuery) {
        if (activeSheet == null || searchQuery.isBlank()) emptyList()
        else activeSheet.rows.mapIndexedNotNull { rIdx, row ->
            if (row.any { it.contains(searchQuery, true) }) rIdx else null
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
            subtitle = sheetsContent?.let { "${it.formatLabel} · ${sheets.size} sheet(s)" } ?: "Loading...",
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
            matchCount = matchRowIndices.size,
            activeMatch = activeMatchIdx,
            onPrevMatch = {
                if (matchRowIndices.isNotEmpty()) {
                    activeMatchIdx = (activeMatchIdx - 1 + matchRowIndices.size) % matchRowIndices.size
                    scope.launch { listState.animateScrollToItem(matchRowIndices[activeMatchIdx]) }
                }
            },
            onNextMatch = {
                if (matchRowIndices.isNotEmpty()) {
                    activeMatchIdx = (activeMatchIdx + 1) % matchRowIndices.size
                    scope.launch { listState.animateScrollToItem(matchRowIndices[activeMatchIdx]) }
                }
            },
            onClose = { showSearch = false; searchQuery = "" },
            theme = theme
        )

        // Sheet tabs + Formula bar
        if (sheets.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.surfaceBg)
                    .padding(vertical = 6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(sheets) { idx, sheet ->
                    val selected = idx == activeSheetIdx
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) theme.accent.copy(alpha = 0.14f) else theme.cardBg,
                        border = BorderStroke(1.dp, if (selected) theme.accent else theme.border),
                        modifier = Modifier.clickable {
                            activeSheetIdx = idx
                            selectedCell = null
                        }
                    ) {
                        Text(
                            text = sheet.name,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) theme.accent else theme.text,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = theme.border)
        }

        // Selected Cell Formula / Value Bar
        selectedCell?.let { (r, c) ->
            val cellRef = "${colIndexToLetter(c)}${r + 1}"
            val cellValue = activeSheet?.rows?.getOrNull(r)?.getOrNull(c) ?: ""
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.surfaceBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = theme.accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = cellRef,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = theme.accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = cellValue.ifEmpty { "(Empty)" },
                    fontSize = 12.sp,
                    color = theme.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = theme.border)
        }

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
                        Icon(Icons.Rounded.TableChart, null, tint = theme.accent, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(errorMessage ?: "Unable to open spreadsheet", color = theme.text)
                    }
                }
                sheetsContent == null -> {
                    CircularProgressIndicator(color = theme.accent, modifier = Modifier.align(Alignment.Center))
                }
                activeSheet == null || activeSheet.rows.isEmpty() -> {
                    Text("Worksheet is empty", color = theme.subText, modifier = Modifier.align(Alignment.Center))
                }
                else -> {
                    val colCount = remember(activeSheet) {
                        (activeSheet.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
                    }
                    val cellW = 120.dp

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .applyViewerZoomGraphics(zoomState)
                    ) {
                        // Sticky Column Header Row (A, B, C...)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(theme.cardBg)
                                .horizontalScroll(horizScroll)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(30.dp)
                                    .border(0.5.dp, theme.border),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("", fontSize = 11.sp)
                            }
                            for (c in 0 until colCount) {
                                Box(
                                    modifier = Modifier
                                        .width(cellW)
                                        .height(30.dp)
                                        .border(0.5.dp, theme.border),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = colIndexToLetter(c),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = theme.subText
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .horizontalScroll(horizScroll)
                        ) {
                            itemsIndexed(activeSheet.rows) { rIdx, row ->
                                Row(
                                    modifier = Modifier.background(
                                        if (rIdx % 2 == 0) theme.surfaceBg else theme.cardBg.copy(alpha = 0.45f)
                                    )
                                ) {
                                    // Sticky-style Row Number
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(36.dp)
                                            .background(theme.cardBg)
                                            .border(0.5.dp, theme.border),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${rIdx + 1}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = theme.subText,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    for (cIdx in 0 until colCount) {
                                        val value = row.getOrElse(cIdx) { "" }
                                        val isSelected = selectedCell == (rIdx to cIdx)
                                        Box(
                                            modifier = Modifier
                                                .width(cellW)
                                                .height(36.dp)
                                                .border(
                                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                                    color = if (isSelected) theme.accent else theme.border
                                                )
                                                .clickable { selectedCell = rIdx to cIdx }
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = buildHighlightedText(value, searchQuery, theme.accent.copy(alpha = 0.28f)),
                                                fontSize = 12.sp,
                                                fontWeight = if (rIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                                color = theme.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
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
    }
}

private fun colIndexToLetter(index: Int): String {
    var idx = index
    val sb = StringBuilder()
    while (idx >= 0) {
        sb.append(('A' + (idx % 26)))
        idx = idx / 26 - 1
    }
    return sb.reverse().toString()
}
