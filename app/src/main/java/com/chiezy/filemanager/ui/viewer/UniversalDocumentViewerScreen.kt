package com.chiezy.filemanager.ui.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebView
import android.widget.Toast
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.chiezy.filemanager.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ReaderPaperTheme(
    val label: String,
    val bg: Color,
    val cardBg: Color,
    val text: Color,
    val subText: Color,
    val accent: Color,
    val border: Color
) {
    PAPER("Paper", Color(0xFFF4F5F7), Color(0xFFFFFFFF), Color(0xFF111827), Color(0xFF4B5563), Color(0xFF1D4ED8), Color(0xFFE5E7EB)),
    SEPIA("Sepia", Color(0xFFEDE4D3), Color(0xFFF8F1E3), Color(0xFF2C2217), Color(0xFF6B5844), Color(0xFFB45309), Color(0xFFDCCEB8)),
    DARK("Dark", Color(0xFF0E1015), Color(0xFF161922), Color(0xFFF3F4F6), Color(0xFF9CA3AF), Color(0xFF38BDF8), Color(0xFF282D3C))
}

@Composable
fun UniversalDocumentViewerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }

    var parsed by remember(filePath) { mutableStateOf<ParsedDocumentContent?>(null) }
    var paperTheme by remember { mutableStateOf(ReaderPaperTheme.PAPER) }
    var fontScale by remember { mutableFloatStateOf(1.0f) }

    // Search & View Toggles
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showLineNumbers by remember { mutableStateOf(true) }
    var wordWrap by remember { mutableStateOf(true) }
    var showHtmlSource by remember { mutableStateOf(false) }

    // Spreadsheet State
    var selectedSheetIdx by remember { mutableIntStateOf(0) }
    var selectedCellRef by remember { mutableStateOf("A1") }
    var selectedCellValue by remember { mutableStateOf("") }

    LaunchedEffect(filePath) {
        selectedSheetIdx = 0
        selectedCellRef = "A1"
        selectedCellValue = ""
        parsed = withContext(Dispatchers.IO) {
            parseDocumentOffline(file)
        }
    }

    // 100% Opaque Root Surface — blocks transparent theme wallpaper bleed-through completely
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(paperTheme.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ── Opaque Top Header Bar ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(paperTheme.cardBg)
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = paperTheme.text)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = paperTheme.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when (val c = parsed) {
                    is ParsedDocumentContent.Sheets -> "${c.formatLabel} • ${c.sheets.size} sheet(s)"
                    is ParsedDocumentContent.RichDoc -> "${c.formatLabel} • Document Reader"
                    is ParsedDocumentContent.Slides -> "${c.formatLabel} • ${c.slides.size} slides"
                    is ParsedDocumentContent.WebPage -> "${c.formatLabel} • Offline Preview"
                    is ParsedDocumentContent.CodeOrText -> "${c.formatLabel} • ${c.lines.size} lines"
                    else -> file.extension.uppercase()
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = paperTheme.subText,
                    maxLines = 1
                )
            }

            if (parsed is ParsedDocumentContent.WebPage) {
                IconButton(onClick = { showHtmlSource = !showHtmlSource }) {
                    Icon(
                        imageVector = if (showHtmlSource) Icons.Rounded.Language else Icons.Rounded.Code,
                        contentDescription = "Toggle Source",
                        tint = paperTheme.accent
                    )
                }
            } else if (parsed !is ParsedDocumentContent.Slides) {
                IconButton(onClick = { showSearch = !showSearch }) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = if (showSearch) paperTheme.accent else paperTheme.text
                    )
                }
            }

            IconButton(
                onClick = {
                    val copyText = extractCopyableText(parsed, selectedSheetIdx)
                    if (copyText.isNotBlank()) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(file.name, copyText.take(250_000)))
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = paperTheme.text)
            }

            IconButton(onClick = { FileUtils.openFile(context, file) }) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open Externally", tint = paperTheme.text)
            }
        }

        HorizontalDivider(color = paperTheme.border)

        // ── Reader Appearance & Typography Toolbar ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(paperTheme.cardBg)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Paper / Sepia / Dark Theme Switcher Pills
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReaderPaperTheme.entries.forEach { t ->
                    val selected = t == paperTheme
                    Surface(
                        onClick = { paperTheme = t },
                        shape = CircleShape,
                        color = t.cardBg,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) t.accent else t.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(t.accent)
                            )
                            Text(
                                text = t.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = t.text
                            )
                        }
                    }
                }
            }

            // Contextual Right Controls (Font size or Code toggles)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (parsed is ParsedDocumentContent.CodeOrText) {
                    IconButton(onClick = { showLineNumbers = !showLineNumbers }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.FormatListNumbered,
                            contentDescription = "Line Numbers",
                            tint = if (showLineNumbers) paperTheme.accent else paperTheme.subText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { wordWrap = !wordWrap }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.WrapText,
                            contentDescription = "Word Wrap",
                            tint = if (wordWrap) paperTheme.accent else paperTheme.subText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { fontScale = (fontScale - 0.1f).coerceAtLeast(0.8f) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Rounded.TextDecrease, contentDescription = "Smaller Text", tint = paperTheme.text, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { fontScale = (fontScale + 0.1f).coerceAtMost(1.6f) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Rounded.TextIncrease, contentDescription = "Larger Text", tint = paperTheme.text, modifier = Modifier.size(18.dp))
                }
            }
        }

        HorizontalDivider(color = paperTheme.border)

        // ── Search Bar ──
        if (showSearch) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(paperTheme.cardBg)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Find in ${file.name}...", color = paperTheme.subText) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = paperTheme.text,
                        unfocusedTextColor = paperTheme.text,
                        focusedBorderColor = paperTheme.accent,
                        unfocusedBorderColor = paperTheme.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            HorizontalDivider(color = paperTheme.border)
        }

        // ── Dedicated Viewer Content Area ──
        when (val content = parsed) {
            null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = paperTheme.accent)
                }
            }

            is ParsedDocumentContent.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Description, null, tint = paperTheme.subText, modifier = Modifier.size(48.dp))
                        Text(content.message, style = MaterialTheme.typography.bodyMedium, color = paperTheme.text)
                    }
                }
            }

            // 1. RICH DOCUMENT & EBOOK PAPER VIEWER (.docx, .odt, .doc, .rtf, .epub, .md)
            is ParsedDocumentContent.RichDoc -> {
                val filteredBlocks = remember(content, searchQuery) {
                    if (searchQuery.isBlank()) content.blocks
                    else content.blocks.filter { blk ->
                        when (blk) {
                            is DocBlock.Heading -> blk.text.contains(searchQuery, true)
                            is DocBlock.Paragraph -> blk.text.contains(searchQuery, true)
                            is DocBlock.TableBlock -> blk.rows.any { r -> r.any { it.contains(searchQuery, true) } }
                            DocBlock.Divider -> false
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = paperTheme.cardBg,
                            border = BorderStroke(1.dp, paperTheme.border),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                filteredBlocks.forEach { block ->
                                    when (block) {
                                        is DocBlock.Heading -> {
                                            val sizeSp = when (block.level) {
                                                1 -> 21f * fontScale
                                                2 -> 18f * fontScale
                                                else -> 16f * fontScale
                                            }
                                            Text(
                                                text = block.text,
                                                fontSize = sizeSp.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = paperTheme.text,
                                                lineHeight = (sizeSp * 1.3f).sp
                                            )
                                        }
                                        is DocBlock.Paragraph -> {
                                            val bodySp = 14.5f * fontScale
                                            Row(verticalAlignment = Alignment.Top) {
                                                if (block.isBullet) {
                                                    Text(
                                                        text = "•  ",
                                                        fontSize = bodySp.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = paperTheme.accent
                                                    )
                                                }
                                                Text(
                                                    text = block.text,
                                                    fontSize = bodySp.sp,
                                                    lineHeight = (bodySp * 1.48f).sp,
                                                    color = paperTheme.text,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        is DocBlock.TableBlock -> {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(1.dp, paperTheme.border, RoundedCornerShape(8.dp))
                                            ) {
                                                block.rows.forEachIndexed { rIdx, row ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(if (rIdx == 0) paperTheme.accent.copy(alpha = 0.12f) else Color.Transparent)
                                                    ) {
                                                        row.forEach { cell ->
                                                            Text(
                                                                text = cell,
                                                                fontSize = (12.5f * fontScale).sp,
                                                                fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                                                color = paperTheme.text,
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .padding(8.dp)
                                                            )
                                                        }
                                                    }
                                                    if (rIdx < block.rows.lastIndex) {
                                                        HorizontalDivider(color = paperTheme.border)
                                                    }
                                                }
                                            }
                                        }
                                        DocBlock.Divider -> {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                color = paperTheme.border
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. SPREADSHEET WORKBOOK VIEWER (.xlsx, .xls, .ods, .csv, .tsv)
            is ParsedDocumentContent.Sheets -> {
                val activeSheet = content.sheets.getOrNull(selectedSheetIdx)
                Column(modifier = Modifier.fillMaxSize()) {
                    // Formula / Selected Cell Inspector Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(paperTheme.cardBg)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = paperTheme.accent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = selectedCellRef,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = paperTheme.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = selectedCellValue.ifEmpty { "Tap any cell to inspect full value" },
                            fontSize = 12.sp,
                            color = if (selectedCellValue.isEmpty()) paperTheme.subText else paperTheme.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = paperTheme.border)

                    if (activeSheet == null || activeSheet.rows.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Worksheet is empty", color = paperTheme.subText)
                        }
                    } else {
                        val filteredRows = remember(activeSheet, searchQuery) {
                            if (searchQuery.isBlank()) activeSheet.rows
                            else activeSheet.rows.filter { r -> r.any { it.contains(searchQuery, true) } }
                        }
                        val colCount = remember(filteredRows) { (filteredRows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1) }
                        val horizScroll = rememberScrollState()
                        val cellWidth = (122 * fontScale).dp

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .horizontalScroll(horizScroll)
                        ) {
                            // Sticky Column Letter Header (A, B, C, ...)
                            stickyHeader {
                                Row(modifier = Modifier.background(paperTheme.cardBg)) {
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(30.dp)
                                            .border(0.5.dp, paperTheme.border),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("#", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = paperTheme.subText)
                                    }
                                    for (c in 0 until colCount) {
                                        Box(
                                            modifier = Modifier
                                                .width(cellWidth)
                                                .height(30.dp)
                                                .border(0.5.dp, paperTheme.border),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = columnIndexToLetters(c),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = paperTheme.subText
                                            )
                                        }
                                    }
                                }
                            }

                            itemsIndexed(filteredRows) { rIdx, row ->
                                val isHeaderRow = rIdx == 0 && searchQuery.isBlank()
                                Row(
                                    modifier = Modifier.background(
                                        if (isHeaderRow) paperTheme.accent.copy(alpha = 0.12f)
                                        else if (rIdx % 2 == 1) paperTheme.cardBg
                                        else paperTheme.bg
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .background(paperTheme.cardBg)
                                            .border(0.5.dp, paperTheme.border)
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${rIdx + 1}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = paperTheme.subText)
                                    }
                                    for (c in 0 until colCount) {
                                        val cellVal = row.getOrElse(c) { "" }
                                        val ref = "${columnIndexToLetters(c)}${rIdx + 1}"
                                        val isSelectedCell = ref == selectedCellRef
                                        Box(
                                            modifier = Modifier
                                                .width(cellWidth)
                                                .border(
                                                    width = if (isSelectedCell) 1.5.dp else 0.5.dp,
                                                    color = if (isSelectedCell) paperTheme.accent else paperTheme.border
                                                )
                                                .clickable {
                                                    selectedCellRef = ref
                                                    selectedCellValue = cellVal
                                                }
                                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = cellVal,
                                                fontSize = (12f * fontScale).sp,
                                                fontWeight = if (isHeaderRow) FontWeight.Bold else FontWeight.Normal,
                                                color = paperTheme.text,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Sheet Tabs Bar (Excel / Calc style)
                    if (content.sheets.size > 1) {
                        HorizontalDivider(color = paperTheme.border)
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(paperTheme.cardBg),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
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
                                    color = if (selected) paperTheme.accent.copy(alpha = 0.16f) else paperTheme.bg,
                                    border = BorderStroke(1.dp, if (selected) paperTheme.accent else paperTheme.border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.TableChart, null, tint = if (selected) paperTheme.accent else paperTheme.subText, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = sheet.name,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) paperTheme.accent else paperTheme.text
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. PRESENTATION SLIDE DECK VIEWER (.pptx, .odp, .ppt)
            is ParsedDocumentContent.Slides -> {
                val pagerState = rememberPagerState(pageCount = { content.slides.size })
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val slide = content.slides[page]
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = paperTheme.cardBg,
                                    border = BorderStroke(1.dp, paperTheme.border),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                ) {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        item {
                                            Text(
                                                text = "SLIDE ${slide.index} OF ${content.slides.size}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = paperTheme.accent
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = slide.title,
                                                fontSize = (19f * fontScale).sp,
                                                fontWeight = FontWeight.Bold,
                                                color = paperTheme.text
                                            )
                                            HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = paperTheme.border)
                                        }
                                        itemsIndexed(slide.bullets) { _, bullet ->
                                            Row(verticalAlignment = Alignment.Top) {
                                                Text("•  ", fontSize = (14f * fontScale).sp, fontWeight = FontWeight.Bold, color = paperTheme.accent)
                                                Text(
                                                    text = bullet,
                                                    fontSize = (14f * fontScale).sp,
                                                    lineHeight = (20f * fontScale).sp,
                                                    color = paperTheme.text,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Slide Thumbnail Strip
                    HorizontalDivider(color = paperTheme.border)
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(paperTheme.cardBg),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(content.slides) { idx, slide ->
                            val selected = idx == pagerState.currentPage
                            Surface(
                                onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) paperTheme.accent.copy(alpha = 0.16f) else paperTheme.bg,
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) paperTheme.accent else paperTheme.border),
                                modifier = Modifier.width(84.dp).height(52.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = paperTheme.accent)
                                    Text(slide.title, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = paperTheme.text)
                                }
                            }
                        }
                    }
                }
            }

            // 4. OFFLINE HTML / WEB PAGE VIEWER (.html, .htm, .xhtml, .mht)
            is ParsedDocumentContent.WebPage -> {
                if (showHtmlSource) {
                    CodeTextViewerBody(
                        lines = content.rawSourceLines,
                        isCode = true,
                        searchQuery = searchQuery,
                        showLineNumbers = showLineNumbers,
                        wordWrap = wordWrap,
                        fontScale = fontScale,
                        theme = paperTheme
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
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 5. CODE, CONFIG, LOGS, TEXT, VCARD & CALENDAR VIEWER
            is ParsedDocumentContent.CodeOrText -> {
                CodeTextViewerBody(
                    lines = content.lines,
                    isCode = content.isCode,
                    searchQuery = searchQuery,
                    showLineNumbers = showLineNumbers,
                    wordWrap = wordWrap,
                    fontScale = fontScale,
                    theme = paperTheme
                )
            }
        }
    }
}

@Composable
private fun CodeTextViewerBody(
    lines: List<String>,
    isCode: Boolean,
    searchQuery: String,
    showLineNumbers: Boolean,
    wordWrap: Boolean,
    fontScale: Float,
    theme: ReaderPaperTheme
) {
    val displayedLines = remember(lines, searchQuery) {
        if (searchQuery.isBlank()) lines.mapIndexed { idx, s -> (idx + 1) to s }
        else lines.mapIndexedNotNull { idx, s -> if (s.contains(searchQuery, true)) (idx + 1) to s else null }
    }
    val horizScroll = rememberScrollState()
    val fontSizeSp = (if (isCode) 12.5f else 14.5f) * fontScale

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!wordWrap) Modifier.horizontalScroll(horizScroll) else Modifier),
        contentPadding = PaddingValues(vertical = 10.dp)
    ) {
        itemsIndexed(displayedLines) { _, (lineNum, text) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (showLineNumbers) {
                    Text(
                        text = "$lineNum",
                        fontFamily = FontFamily.Monospace,
                        fontSize = (11f * fontScale).sp,
                        color = theme.subText.copy(alpha = 0.65f),
                        modifier = Modifier.width(42.dp)
                    )
                }
                Text(
                    text = text,
                    fontFamily = if (isCode) FontFamily.Monospace else FontFamily.SansSerif,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.45f).sp,
                    color = theme.text,
                    softWrap = wordWrap,
                    maxLines = if (wordWrap) Int.MAX_VALUE else 1,
                    modifier = if (wordWrap) Modifier.weight(1f) else Modifier
                )
            }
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

private fun extractCopyableText(parsed: ParsedDocumentContent?, sheetIdx: Int): String = when (parsed) {
    is ParsedDocumentContent.CodeOrText -> parsed.lines.joinToString("\n")
    is ParsedDocumentContent.WebPage -> parsed.rawSourceLines.joinToString("\n")
    is ParsedDocumentContent.Sheets -> parsed.sheets.getOrNull(sheetIdx)?.rows
        ?.joinToString("\n") { it.joinToString("\t") }.orEmpty()
    is ParsedDocumentContent.RichDoc -> parsed.blocks.joinToString("\n\n") { blk ->
        when (blk) {
            is DocBlock.Heading -> blk.text
            is DocBlock.Paragraph -> blk.text
            is DocBlock.TableBlock -> blk.rows.joinToString("\n") { it.joinToString("\t") }
            DocBlock.Divider -> "---"
        }
    }
    is ParsedDocumentContent.Slides -> parsed.slides.joinToString("\n\n") { s ->
        "Slide ${s.index}: ${s.title}\n" + s.bullets.joinToString("\n") { "• $it" }
    }
    else -> ""
}
