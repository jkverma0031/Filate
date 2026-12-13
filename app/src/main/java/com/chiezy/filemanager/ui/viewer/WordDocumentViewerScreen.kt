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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordDocumentViewerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }

    var theme by remember { mutableStateOf(ViewerPaperTheme.LIGHT) }
    var fontScale by remember { mutableFloatStateOf(1.0f) }
    var showAppearanceSheet by remember { mutableStateOf(false) }

    var docContent by remember(filePath) { mutableStateOf<ParsedDocumentContent.RichDoc?>(null) }
    var errorMessage by remember(filePath) { mutableStateOf<String?>(null) }

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    val zoomState = rememberViewerZoomState(minScale = 0.45f, maxScale = 4.0f)
    val listState = rememberLazyListState()

    LaunchedEffect(filePath) {
        withContext(Dispatchers.IO) {
            when (val parsed = parseDocumentOffline(file)) {
                is ParsedDocumentContent.RichDoc -> docContent = parsed
                is ParsedDocumentContent.Error -> errorMessage = parsed.message
                else -> errorMessage = "Unsupported document format."
            }
        }
    }

    val blocks = docContent?.blocks ?: emptyList()
    val matchIndices = remember(blocks, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else blocks.mapIndexedNotNull { idx, blk ->
            val matched = when (blk) {
                is DocBlock.Heading -> blk.text.contains(searchQuery, true)
                is DocBlock.Paragraph -> blk.text.contains(searchQuery, true)
                is DocBlock.TableBlock -> blk.rows.any { row -> row.any { it.contains(searchQuery, true) } }
                is DocBlock.ImageBlock -> false
                DocBlock.Divider -> false
            }
            if (matched) idx else null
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
            subtitle = docContent?.formatLabel ?: "Loading...",
            theme = theme,
            showSearch = showSearch,
            onToggleSearch = {
                showSearch = !showSearch
                if (!showSearch) searchQuery = ""
            },
            onNavigateBack = onNavigateBack,
            onShare = { shareViewerFile(context, file) },
            extraActions = {
                IconButton(onClick = { showAppearanceSheet = true }) {
                    Text("Aa", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = theme.text)
                }
            }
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
                        Icon(Icons.Rounded.Description, null, tint = theme.accent, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(errorMessage ?: "Unable to open document", color = theme.text)
                    }
                }
                docContent == null -> {
                    CircularProgressIndicator(color = theme.accent, modifier = Modifier.align(Alignment.Center))
                }
                else -> {
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .applyViewerZoomGraphics(zoomState)
                        ) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = theme.surfaceBg,
                                    border = BorderStroke(1.dp, theme.border),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        blocks.forEach { block ->
                                            when (block) {
                                                is DocBlock.Heading -> {
                                                    val sizeSp = when (block.level) {
                                                        1 -> 22f * fontScale
                                                        2 -> 18.5f * fontScale
                                                        else -> 16f * fontScale
                                                    }
                                                    Text(
                                                        text = buildHighlightedText(block.text, searchQuery, theme.accent.copy(alpha = 0.28f)),
                                                        fontSize = sizeSp.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = theme.text,
                                                        lineHeight = (sizeSp * 1.35f).sp,
                                                        modifier = Modifier.padding(top = 6.dp)
                                                    )
                                                }
                                                is DocBlock.Paragraph -> {
                                                    val bodySp = 15f * fontScale
                                                    Row(modifier = Modifier.fillMaxWidth()) {
                                                        if (block.isBullet) {
                                                            Text(
                                                                text = "•",
                                                                fontSize = bodySp.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = theme.accent,
                                                                modifier = Modifier.padding(end = 8.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = buildHighlightedText(block.text, searchQuery, theme.accent.copy(alpha = 0.28f)),
                                                            fontSize = bodySp.sp,
                                                            color = theme.text.copy(alpha = 0.92f),
                                                            lineHeight = (bodySp * 1.55f).sp
                                                        )
                                                    }
                                                }
                                                is DocBlock.TableBlock -> {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState())
                                                            .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                                                    ) {
                                                        block.rows.forEachIndexed { rIdx, row ->
                                                            Row(
                                                                modifier = Modifier.background(
                                                                    if (rIdx == 0) theme.cardBg else Color.Transparent
                                                                )
                                                            ) {
                                                                row.forEach { cell ->
                                                                    Text(
                                                                        text = buildHighlightedText(cell, searchQuery, theme.accent.copy(alpha = 0.28f)),
                                                                        fontSize = (13f * fontScale).sp,
                                                                        fontWeight = if (rIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                                                        color = theme.text,
                                                                        modifier = Modifier
                                                                            .width(126.dp)
                                                                            .border(0.5.dp, theme.border)
                                                                            .padding(8.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                is DocBlock.ImageBlock -> {
                                                    val bmp = remember(block.bytes) {
                                                        android.graphics.BitmapFactory.decodeByteArray(
                                                            block.bytes,
                                                            0,
                                                            block.bytes.size
                                                        )?.asImageBitmap()
                                                    }
                                                    if (bmp != null) {
                                                        androidx.compose.foundation.Image(
                                                            bitmap = bmp,
                                                            contentDescription = "Document Image",
                                                            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                                DocBlock.Divider -> HorizontalDivider(color = theme.border)
                                            }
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

    if (showAppearanceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAppearanceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = theme.surfaceBg,
            contentColor = theme.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Reader Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ViewerPaperTheme.entries.forEach { option ->
                        val selected = option == theme
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = option.surfaceBg,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) theme.accent else option.border),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { theme = option }
                        ) {
                            Text(
                                text = option.label,
                                fontWeight = FontWeight.SemiBold,
                                color = option.text,
                                modifier = Modifier.padding(vertical = 10.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
                Text("Text Size (${(fontScale * 100).toInt()}%)", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = fontScale,
                    onValueChange = { fontScale = it },
                    valueRange = 0.75f..1.65f
                )
            }
        }
    }
}
