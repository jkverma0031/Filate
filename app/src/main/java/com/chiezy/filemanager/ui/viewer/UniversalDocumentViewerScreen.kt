package com.chiezy.filemanager.ui.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chiezy.filemanager.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.nio.charset.Charset
import java.util.zip.ZipFile

private data class SheetTable(
    val name: String,
    val rows: List<List<String>>
)

private sealed interface ParsedDocumentContent {
    data class Sheets(val sheets: List<SheetTable>) : ParsedDocumentContent
    data class TextLines(val lines: List<String>, val isMonospace: Boolean, val kindBadge: String) : ParsedDocumentContent
    data class Error(val message: String) : ParsedDocumentContent
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalDocumentViewerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(filePath) { File(filePath) }
    var parsed by remember(filePath) { mutableStateOf<ParsedDocumentContent?>(null) }
    var selectedSheetIdx by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }

    LaunchedEffect(filePath) {
        selectedSheetIdx = 0
        parsed = withContext(Dispatchers.IO) {
            parseDocumentOffline(file)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val badge = when (val c = parsed) {
                            is ParsedDocumentContent.Sheets -> "${c.sheets.size} sheet(s) · Built-in Viewer"
                            is ParsedDocumentContent.TextLines -> "${c.kindBadge} · ${c.lines.size} lines"
                            else -> file.extension.uppercase()
                        }
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Find")
                    }
                    IconButton(
                        onClick = {
                            val textToCopy = when (val c = parsed) {
                                is ParsedDocumentContent.TextLines -> c.lines.joinToString("\n")
                                is ParsedDocumentContent.Sheets -> c.sheets.getOrNull(selectedSheetIdx)?.rows
                                    ?.joinToString("\n") { it.joinToString("\t") }.orEmpty()
                                else -> ""
                            }
                            if (textToCopy.isNotBlank()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(file.name, textToCopy.take(250_000)))
                                Toast.makeText(context, "Copied content to clipboard", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                    }
                    IconButton(onClick = { FileUtils.openFile(context, file) }) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open with external app")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search inside ${file.name}...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            when (val content = parsed) {
                null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is ParsedDocumentContent.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(48.dp))
                            Text(content.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is ParsedDocumentContent.Sheets -> {
                    val activeSheet = content.sheets.getOrNull(selectedSheetIdx)
                    if (content.sheets.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(content.sheets) { idx, sheet ->
                                FilterChip(
                                    selected = idx == selectedSheetIdx,
                                    onClick = { selectedSheetIdx = idx },
                                    leadingIcon = { Icon(Icons.Rounded.TableChart, null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(sheet.name) }
                                )
                            }
                        }
                    }
                    if (activeSheet == null || activeSheet.rows.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Sheet is empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        val filteredRows = remember(activeSheet, searchQuery) {
                            if (searchQuery.isBlank()) activeSheet.rows
                            else activeSheet.rows.filter { row -> row.any { it.contains(searchQuery, ignoreCase = true) } }
                        }
                        val colCount = remember(filteredRows) { (filteredRows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1) }
                        val horizScroll = rememberScrollState()
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(horizScroll),
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            itemsIndexed(filteredRows) { rowIdx, row ->
                                val isHeader = rowIdx == 0 && searchQuery.isBlank()
                                Row(
                                    modifier = Modifier
                                        .background(
                                            when {
                                                isHeader -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                                rowIdx % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                                                else -> MaterialTheme.colorScheme.surface
                                            }
                                        )
                                ) {
                                    Surface(
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                                        modifier = Modifier.width(46.dp)
                                    ) {
                                        Text(
                                            text = "${rowIdx + 1}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                        )
                                    }
                                    for (c in 0 until colCount) {
                                        Surface(
                                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                            color = androidx.compose.ui.graphics.Color.Transparent,
                                            modifier = Modifier.width(128.dp)
                                        ) {
                                            Text(
                                                text = row.getOrElse(c) { "" },
                                                fontSize = 12.sp,
                                                fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is ParsedDocumentContent.TextLines -> {
                    val filteredLines = remember(content, searchQuery) {
                        if (searchQuery.isBlank()) content.lines
                        else content.lines.filter { it.contains(searchQuery, ignoreCase = true) }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(filteredLines) { idx, line ->
                            val isHeading = line.startsWith("#") || line.startsWith("=== ")
                            Text(
                                text = line.removePrefix("#").trimStart(),
                                fontFamily = if (content.isMonospace) FontFamily.Monospace else FontFamily.SansSerif,
                                fontSize = if (isHeading) 16.sp else if (content.isMonospace) 12.sp else 14.sp,
                                lineHeight = if (content.isMonospace) 18.sp else 21.sp,
                                fontWeight = if (isHeading) FontWeight.Bold else FontWeight.Normal,
                                color = if (isHeading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (isHeading && idx < filteredLines.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseDocumentOffline(file: File): ParsedDocumentContent {
    if (!file.exists()) return ParsedDocumentContent.Error("File not found: ${file.name}")
    val ext = file.extension.lowercase()
    return try {
        when (ext) {
            "csv" -> ParsedDocumentContent.Sheets(listOf(SheetTable("CSV", parseDelimitedRows(file, ','))))
            "tsv" -> ParsedDocumentContent.Sheets(listOf(SheetTable("TSV", parseDelimitedRows(file, '\t'))))
            "xlsx" -> parseXlsxFile(file)
            "xls" -> parseBinaryLegacyStrings(file, "Excel (.xls)")
            "docx" -> parseDocxFile(file)
            "doc" -> parseBinaryLegacyStrings(file, "Word (.doc)")
            "rtf" -> parseRtfFile(file)
            "odt" -> parseOdtFile(file)
            "pptx" -> parsePptxFile(file)
            "ppt" -> parseBinaryLegacyStrings(file, "PowerPoint (.ppt)")
            "epub" -> parseEpubFile(file)
            else -> {
                val lines = file.bufferedReader().useLines { seq -> seq.take(8000).toList() }
                val mono = ext in setOf("json", "xml", "html", "htm", "kt", "kts", "java", "py", "js", "ts", "css", "sql", "yaml", "yml", "sh", "ini", "conf", "log")
                ParsedDocumentContent.TextLines(lines, isMonospace = mono, kindBadge = ext.uppercase().ifEmpty { "TEXT" })
            }
        }
    } catch (e: Exception) {
        ParsedDocumentContent.Error("Unable to read ${file.name}: ${e.localizedMessage ?: "Unsupported structure"}")
    }
}

private fun parseDelimitedRows(file: File, delim: Char): List<List<String>> {
    return file.bufferedReader().useLines { seq ->
        seq.take(1500).map { line ->
            val cells = mutableListOf<String>()
            val sb = StringBuilder()
            var inQuotes = false
            for (ch in line) {
                when {
                    ch == '"' -> inQuotes = !inQuotes
                    ch == delim && !inQuotes -> {
                        cells.add(sb.toString())
                        sb.clear()
                    }
                    else -> sb.append(ch)
                }
            }
            cells.add(sb.toString())
            cells
        }.toList()
    }
}

private fun parseXlsxFile(file: File): ParsedDocumentContent {
    val sheets = mutableListOf<SheetTable>()
    ZipFile(file).use { zip ->
        val sharedStrings = mutableListOf<String>()
        zip.getEntry("xl/sharedStrings.xml")?.let { entry ->
            zip.getInputStream(entry).use { ins ->
                val xml = ins.bufferedReader().readText()
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }
                var inSi = false
                var inT = false
                val sb = StringBuilder()
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            if (parser.name == "si") { inSi = true; sb.clear() }
                            else if (parser.name == "t" && inSi) inT = true
                        }
                        XmlPullParser.TEXT -> if (inSi && inT) sb.append(parser.text ?: "")
                        XmlPullParser.END_TAG -> {
                            if (parser.name == "t") inT = false
                            else if (parser.name == "si") { inSi = false; sharedStrings.add(sb.toString()) }
                        }
                    }
                    event = parser.next()
                }
            }
        }

        val sheetEntries = zip.entries().asSequence()
            .filter { it.name.startsWith("xl/worksheets/sheet") && it.name.endsWith(".xml") }
            .sortedBy { it.name }
            .toList()

        sheetEntries.forEachIndexed { idx, entry ->
            val rows = mutableListOf<List<String>>()
            zip.getInputStream(entry).use { ins ->
                val xml = ins.bufferedReader().readText()
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }
                var currentRow = mutableListOf<String>()
                var cellType = ""
                var cellColIdx = 0
                var inV = false
                var inIsT = false
                val valBuf = StringBuilder()
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT && rows.size < 1500) {
                    when (event) {
                        XmlPullParser.START_TAG -> when (parser.name) {
                            "row" -> currentRow = mutableListOf()
                            "c" -> {
                                cellType = parser.getAttributeValue(null, "t") ?: ""
                                val ref = parser.getAttributeValue(null, "r") ?: ""
                                cellColIdx = colIndexFromRef(ref, currentRow.size)
                                valBuf.clear()
                            }
                            "v" -> inV = true
                            "t" -> inIsT = true
                        }
                        XmlPullParser.TEXT -> if (inV || inIsT) valBuf.append(parser.text ?: "")
                        XmlPullParser.END_TAG -> when (parser.name) {
                            "v" -> inV = false
                            "t" -> inIsT = false
                            "c" -> {
                                val raw = valBuf.toString()
                                val text = if (cellType == "s") {
                                    raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                                } else raw
                                while (currentRow.size < cellColIdx) currentRow.add("")
                                currentRow.add(text)
                            }
                            "row" -> if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                        }
                    }
                    event = parser.next()
                }
            }
            sheets.add(SheetTable("Sheet ${idx + 1}", rows))
        }
    }
    return if (sheets.isEmpty()) ParsedDocumentContent.Error("No worksheet data found in ${file.name}") else ParsedDocumentContent.Sheets(sheets)
}

private fun colIndexFromRef(ref: String, fallback: Int): Int {
    val letters = ref.takeWhile { it.isLetter() }.uppercase()
    if (letters.isEmpty()) return fallback
    var idx = 0
    for (ch in letters) {
        idx = idx * 26 + (ch - 'A' + 1)
    }
    return (idx - 1).coerceAtLeast(0)
}

private fun parseDocxFile(file: File): ParsedDocumentContent {
    val lines = mutableListOf<String>()
    ZipFile(file).use { zip ->
        val entry = zip.getEntry("word/document.xml") ?: return ParsedDocumentContent.Error("Invalid DOCX file")
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        val pBuf = StringBuilder()
        var isHeading = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "w:p", "p" -> { pBuf.clear(); isHeading = false }
                    "w:pStyle", "pStyle" -> {
                        val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val") ?: ""
                        if (v.contains("Heading", ignoreCase = true) || v.contains("Title", ignoreCase = true)) isHeading = true
                    }
                }
                XmlPullParser.TEXT -> pBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> if (parser.name == "w:p" || parser.name == "p") {
                    val t = pBuf.toString().trim()
                    if (t.isNotEmpty()) lines.add(if (isHeading) "# $t" else t)
                }
            }
            event = parser.next()
        }
    }
    return ParsedDocumentContent.TextLines(lines.ifEmpty { listOf("(Empty document)") }, false, "DOCX")
}

private fun parseOdtFile(file: File): ParsedDocumentContent {
    val lines = mutableListOf<String>()
    ZipFile(file).use { zip ->
        val entry = zip.getEntry("content.xml") ?: return ParsedDocumentContent.Error("Invalid ODT file")
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        val pBuf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> if (parser.name == "text:p" || parser.name == "p" || parser.name == "h") pBuf.clear()
                XmlPullParser.TEXT -> pBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> if (parser.name == "text:p" || parser.name == "p" || parser.name == "h") {
                    val t = pBuf.toString().trim()
                    if (t.isNotEmpty()) lines.add(t)
                }
            }
            event = parser.next()
        }
    }
    return ParsedDocumentContent.TextLines(lines.ifEmpty { listOf("(Empty ODT)") }, false, "ODT")
}

private fun parsePptxFile(file: File): ParsedDocumentContent {
    val lines = mutableListOf<String>()
    ZipFile(file).use { zip ->
        val slides = zip.entries().asSequence()
            .filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
            .sortedBy { it.name.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 999 }
            .toList()
        slides.forEachIndexed { idx, entry ->
            lines.add("=== Slide ${idx + 1} ===")
            val xml = zip.getInputStream(entry).bufferedReader().readText()
            val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
            val pBuf = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> if (parser.name == "a:p" || parser.name == "p") pBuf.clear()
                    XmlPullParser.TEXT -> pBuf.append(parser.text ?: "")
                    XmlPullParser.END_TAG -> if (parser.name == "a:p" || parser.name == "p") {
                        val t = pBuf.toString().trim()
                        if (t.isNotEmpty()) lines.add(t)
                    }
                }
                event = parser.next()
            }
        }
    }
    return ParsedDocumentContent.TextLines(lines.ifEmpty { listOf("(Empty presentation)") }, false, "PPTX")
}

private fun parseEpubFile(file: File): ParsedDocumentContent {
    val lines = mutableListOf<String>()
    ZipFile(file).use { zip ->
        val htmlEntries = zip.entries().asSequence()
            .filter { it.name.endsWith(".xhtml", true) || it.name.endsWith(".html", true) || it.name.endsWith(".htm", true) }
            .sortedBy { it.name }
            .take(40)
            .toList()
        htmlEntries.forEach { entry ->
            val raw = zip.getInputStream(entry).bufferedReader().readText()
            val plain = raw.replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
                .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
                .replace(Regex("</?(p|div|h[1-6]|li|br)[^>]*>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
            plain.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { lines.add(it) }
        }
    }
    return ParsedDocumentContent.TextLines(lines.ifEmpty { listOf("(Empty EPUB)") }, false, "EPUB")
}

private fun parseRtfFile(file: File): ParsedDocumentContent {
    val raw = file.readText()
    val cleaned = raw
        .replace(Regex("\\{\\\\\\*\\\\[^{}]+\\}"), "")
        .replace("\\par", "\n")
        .replace("\\line", "\n")
        .replace("\\tab", "\t")
        .replace(Regex("\\\\[a-zA-Z]+-?\\d*\\s?"), "")
        .replace("{", "")
        .replace("}", "")
    val lines = cleaned.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
    return ParsedDocumentContent.TextLines(lines.ifEmpty { listOf("(Empty RTF)") }, false, "RTF")
}

private fun parseBinaryLegacyStrings(file: File, label: String): ParsedDocumentContent {
    val bytes = file.readBytes().let { if (it.size > 1_500_000) it.copyOf(1_500_000) else it }
    // Extract readable UTF-16LE and ASCII runs commonly embedded in legacy Office .doc/.xls/.ppt streams
    val utf16 = String(bytes, Charset.forName("UTF-16LE"))
    val lines = utf16.split('\r', '\n', '\u0007')
        .map { segment -> segment.filter { ch -> ch == ' ' || ch in '\u0021'..'\u007E' || ch.code in 0x0900..0x097F }.trim() }
        .filter { it.length >= 4 }
        .take(800)
        .toMutableList()
    if (lines.size < 4) {
        val ascii = String(bytes, Charsets.ISO_8859_1)
            .split('\r', '\n', '\u0000')
            .map { s -> s.filter { it in '\u0020'..'\u007E' }.trim() }
            .filter { it.length >= 5 }
            .take(800)
        lines.addAll(ascii)
    }
    return ParsedDocumentContent.TextLines(lines.ifEmpty { listOf("Legacy binary document preview unavailable.") }, false, label)
}
