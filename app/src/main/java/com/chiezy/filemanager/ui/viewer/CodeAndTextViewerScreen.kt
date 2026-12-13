package com.chiezy.filemanager.ui.viewer

import android.webkit.WebView
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun CodeAndTextViewerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }
    val ext = remember(filePath) { file.extension.lowercase() }

    var parsed by remember(filePath) { mutableStateOf<ParsedDocumentContent?>(null) }
    var rawLines by remember(filePath) { mutableStateOf<List<String>>(emptyList()) }
    var showRawSource by remember(filePath) { mutableStateOf(false) }
    var wordWrap by remember { mutableStateOf(true) }
    var theme by remember { mutableStateOf(ViewerPaperTheme.DARK) }

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    val zoomState = rememberViewerZoomState(minScale = 0.45f, maxScale = 4.0f)
    val listState = rememberLazyListState()

    LaunchedEffect(filePath) {
        withContext(Dispatchers.IO) {
            val loaded = parseDocumentOffline(file)
            parsed = loaded
            rawLines = when (loaded) {
                is ParsedDocumentContent.CodeOrText -> loaded.lines
                is ParsedDocumentContent.WebPage -> loaded.rawSourceLines
                else -> runCatching { file.readLines().take(10_000) }.getOrDefault(emptyList())
            }
            if (loaded is ParsedDocumentContent.CodeOrText && !loaded.isCode) {
                theme = ViewerPaperTheme.LIGHT
            }
            if (loaded is ParsedDocumentContent.WebPage || loaded is ParsedDocumentContent.RichDoc) {
                theme = ViewerPaperTheme.LIGHT
            }
        }
    }

    val isMarkdown = ext == "md" || ext == "markdown"
    val isWeb = parsed is ParsedDocumentContent.WebPage
    val displayLines = remember(parsed, rawLines, showRawSource) {
        when (val c = parsed) {
            is ParsedDocumentContent.CodeOrText -> c.lines
            is ParsedDocumentContent.WebPage -> c.rawSourceLines
            else -> rawLines
        }
    }

    val matchLineIndices = remember(displayLines, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else displayLines.mapIndexedNotNull { idx, line ->
            if (line.contains(searchQuery, true)) idx else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.canvasBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val subtitle = when (val c = parsed) {
            is ParsedDocumentContent.WebPage -> "${c.formatLabel} · ${if (showRawSource) "Source" else "Preview"}"
            is ParsedDocumentContent.CodeOrText -> "${c.formatLabel} · ${c.lines.size} lines"
            is ParsedDocumentContent.RichDoc -> if (showRawSource) "Markdown Source" else "Markdown Preview"
            else -> ext.uppercase().ifEmpty { "Text" }
        }

        ViewerTopBar(
            title = file.name,
            subtitle = subtitle,
            theme = theme,
            showSearch = showSearch,
            onToggleSearch = {
                showSearch = !showSearch
                if (!showSearch) searchQuery = ""
            },
            onNavigateBack = onNavigateBack,
            onShare = { shareViewerFile(context, file) },
            extraActions = {
                if (isMarkdown || isWeb) {
                    IconButton(onClick = { showRawSource = !showRawSource }) {
                        Icon(
                            imageVector = if (showRawSource) Icons.Rounded.Visibility else Icons.Rounded.Code,
                            contentDescription = "Toggle Source",
                            tint = if (showRawSource) theme.accent else theme.text
                        )
                    }
                }
                IconButton(onClick = { wordWrap = !wordWrap }) {
                    Icon(
                        imageVector = Icons.Rounded.WrapText,
                        contentDescription = "Word Wrap",
                        tint = if (wordWrap) theme.accent else theme.text
                    )
                }
            }
        )

        ViewerFindBar(
            visible = showSearch,
            query = searchQuery,
            onQueryChange = { searchQuery = it; activeMatchIdx = 0 },
            matchCount = matchLineIndices.size,
            activeMatch = activeMatchIdx,
            onPrevMatch = {
                if (matchLineIndices.isNotEmpty()) {
                    activeMatchIdx = (activeMatchIdx - 1 + matchLineIndices.size) % matchLineIndices.size
                    scope.launch { listState.animateScrollToItem(matchLineIndices[activeMatchIdx]) }
                }
            },
            onNextMatch = {
                if (matchLineIndices.isNotEmpty()) {
                    activeMatchIdx = (activeMatchIdx + 1) % matchLineIndices.size
                    scope.launch { listState.animateScrollToItem(matchLineIndices[activeMatchIdx]) }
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
            when (val content = parsed) {
                null -> {
                    CircularProgressIndicator(color = theme.accent, modifier = Modifier.align(Alignment.Center))
                }
                is ParsedDocumentContent.Error -> {
                    Text(content.message, color = theme.text, modifier = Modifier.align(Alignment.Center).padding(24.dp))
                }
                is ParsedDocumentContent.WebPage if !showRawSource -> {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                loadDataWithBaseURL(null, content.html, "text/html", "utf-8", null)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is ParsedDocumentContent.RichDoc if isMarkdown && !showRawSource -> {
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .background(theme.surfaceBg)
                                .applyViewerZoomGraphics(zoomState)
                        ) {
                            itemsIndexed(content.blocks) { _, block ->
                                when (block) {
                                    is DocBlock.Heading -> Text(
                                        text = buildHighlightedText(block.text, searchQuery, theme.accent.copy(alpha = 0.28f)),
                                        fontSize = when (block.level) {
                                            1 -> 22.sp
                                            2 -> 18.sp
                                            else -> 16.sp
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = theme.text
                                    )
                                    is DocBlock.Paragraph -> Text(
                                        text = buildHighlightedText(
                                            if (block.isBullet) "• ${block.text}" else block.text,
                                            searchQuery,
                                            theme.accent.copy(alpha = 0.28f)
                                        ),
                                        fontSize = 14.5.sp,
                                        color = theme.text,
                                        lineHeight = 22.sp
                                    )
                                    is DocBlock.TableBlock -> {
                                        Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                            block.rows.forEach { row ->
                                                Row {
                                                    row.forEach { cell ->
                                                        Text(cell, fontSize = 13.sp, color = theme.text, modifier = Modifier.width(120.dp).padding(6.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    DocBlock.Divider -> Spacer(Modifier.height(1.dp).fillMaxWidth().background(theme.border))
                                    is DocBlock.ImageBlock -> Unit
                                }
                            }
                        }
                    }
                    ViewerZoomControlsPill(zoomState, theme, Modifier.align(Alignment.BottomEnd).padding(14.dp))
                }
                else -> {
                    val horizScroll = rememberScrollState()
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .background(theme.surfaceBg)
                                .let { if (!wordWrap) it.horizontalScroll(horizScroll) else it }
                                .applyViewerZoomGraphics(zoomState)
                        ) {
                            itemsIndexed(displayLines) { idx, line ->
                                val isMatch = searchQuery.isNotBlank() && line.contains(searchQuery, true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isMatch) theme.accent.copy(alpha = 0.14f) else theme.surfaceBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = theme.subText,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(42.dp).padding(end = 10.dp)
                                    )
                                    Text(
                                        text = buildHighlightedText(line, searchQuery, theme.accent.copy(alpha = 0.35f)),
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = theme.text,
                                        lineHeight = 19.sp
                                    )
                                }
                            }
                        }
                    }
                    ViewerZoomControlsPill(zoomState, theme, Modifier.align(Alignment.BottomEnd).padding(14.dp))
                }
            }
        }
    }
}
