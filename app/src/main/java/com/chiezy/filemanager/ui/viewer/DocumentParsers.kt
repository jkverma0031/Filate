package com.chiezy.filemanager.ui.viewer

import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.zip.ZipFile

internal data class SheetTable(
    val name: String,
    val rows: List<List<String>>
)

internal sealed interface DocBlock {
    data class Heading(val text: String, val level: Int) : DocBlock
    data class Paragraph(val text: String, val isBullet: Boolean = false) : DocBlock
    data class TableBlock(val rows: List<List<String>>) : DocBlock
    data class ImageBlock(val bytes: ByteArray) : DocBlock
    data object Divider : DocBlock
}

internal data class SlideRun(
    val text: String,
    val colorHex: String? = null,
    val fontSizePt: Float = 16f,
    val bold: Boolean = false,
    val italic: Boolean = false
)

internal data class SlideParagraph(
    val runs: List<SlideRun>,
    val align: String = "l",
    val isBullet: Boolean = false
) {
    val plainText: String get() = runs.joinToString("") { it.text }
}

internal sealed interface SlideElement {
    val x: Float
    val y: Float
    val w: Float
    val h: Float

    data class TextBox(
        override val x: Float,
        override val y: Float,
        override val w: Float,
        override val h: Float,
        val paragraphs: List<SlideParagraph>,
        val bgHex: String? = null
    ) : SlideElement

    data class ImageBox(
        override val x: Float,
        override val y: Float,
        override val w: Float,
        override val h: Float,
        val bitmap: android.graphics.Bitmap
    ) : SlideElement

    data class ShapeBox(
        override val x: Float,
        override val y: Float,
        override val w: Float,
        override val h: Float,
        val fillHex: String? = null,
        val strokeHex: String? = null,
        val isRounded: Boolean = false
    ) : SlideElement
}

internal data class PresentationSlide(
    val index: Int,
    val title: String,
    val bullets: List<String>,
    val aspectRatio: Float = 16f / 9f,
    val slideWidthPt: Float = 960f,
    val bgColorHex: String? = null,
    val elements: List<SlideElement> = emptyList(),
    val notes: String = ""
)

internal sealed interface ParsedDocumentContent {
    data class Sheets(val sheets: List<SheetTable>, val formatLabel: String) : ParsedDocumentContent
    data class RichDoc(val blocks: List<DocBlock>, val formatLabel: String) : ParsedDocumentContent
    data class Slides(val slides: List<PresentationSlide>, val formatLabel: String) : ParsedDocumentContent
    data class WebPage(val html: String, val rawSourceLines: List<String>, val formatLabel: String) : ParsedDocumentContent
    data class CodeOrText(val lines: List<String>, val isCode: Boolean, val formatLabel: String) : ParsedDocumentContent
    data class Error(val message: String) : ParsedDocumentContent
}

internal fun parseDocumentOffline(file: File): ParsedDocumentContent {
    if (!file.exists()) return ParsedDocumentContent.Error("File not found: ${file.name}")
    val ext = file.extension.lowercase()
    return try {
        when (ext) {
            "csv" -> ParsedDocumentContent.Sheets(listOf(SheetTable("CSV", parseDelimitedRows(file, ','))), "CSV Spreadsheet")
            "tsv" -> ParsedDocumentContent.Sheets(listOf(SheetTable("TSV", parseDelimitedRows(file, '\t'))), "TSV Spreadsheet")
            "xlsx" -> parseXlsxFile(file)
            "ods" -> parseOdsFile(file)
            "xls" -> parseLegacyExcel(file)
            "docx" -> parseDocxRich(file)
            "odt" -> parseOdtRich(file)
            "doc" -> parseLegacyWord(file)
            "rtf" -> parseRtfRich(file)
            "epub" -> parseEpubRich(file)
            "md", "markdown" -> parseMarkdownRich(file)
            "pptx" -> parsePptxSlides(file)
            "odp" -> parseOdpSlides(file)
            "ppt" -> parseLegacySlides(file)
            "html", "htm", "xhtml", "mht", "mhtml" -> parseHtmlDocument(file, ext.uppercase())
            "json" -> parseJsonFormatted(file)
            else -> {
                val lines = file.bufferedReader().useLines { seq -> seq.take(10_000).toList() }
                val isCode = ext in setOf(
                    "xml", "svg", "yaml", "yml", "toml", "ini", "cfg", "conf", "env", "properties", "gradle",
                    "kt", "kts", "java", "py", "js", "mjs", "cjs", "ts", "tsx", "jsx",
                    "c", "cpp", "cc", "h", "hpp", "cs", "go", "rs", "swift", "dart", "php", "rb", "lua", "r",
                    "sh", "bash", "zsh", "bat", "cmd", "ps1", "sql", "css", "scss", "less"
                )
                val badge = when (ext) {
                    "txt" -> "Plain Text"
                    "log" -> "System Log"
                    "vcf" -> "Contact vCard"
                    "ics" -> "Calendar Event"
                    "eml" -> "Email Message"
                    "" -> "Text Document"
                    else -> "${ext.uppercase()} File"
                }
                ParsedDocumentContent.CodeOrText(lines.ifEmpty { listOf("(Empty file)") }, isCode = isCode, formatLabel = badge)
            }
        }
    } catch (e: Exception) {
        ParsedDocumentContent.Error("Unable to read ${file.name}:${e.localizedMessage ?: "Unsupported file structure"}")
    }
}

private fun parseJsonFormatted(file: File): ParsedDocumentContent {
    val raw = file.readText().trim()
    val pretty = try {
        when {
            raw.startsWith("{") -> JSONObject(raw).toString(2)
            raw.startsWith("[") -> JSONArray(raw).toString(2)
            else -> raw
        }
    } catch (_: Exception) {
        raw
    }
    return ParsedDocumentContent.CodeOrText(pretty.lines().take(10_000), isCode = true, formatLabel = "JSON")
}

private fun parseHtmlDocument(file: File, label: String): ParsedDocumentContent {
    val raw = file.readText()
    val extractedHtml = if (label == "MHT" || label == "MHTML") {
        val htmlStart = raw.indexOf("<html", ignoreCase = true)
        if (htmlStart >= 0) raw.substring(htmlStart) else raw
    } else raw
    return ParsedDocumentContent.WebPage(
        html = extractedHtml,
        rawSourceLines = raw.lines().take(8000),
        formatLabel = label
    )
}

private fun parseMarkdownRich(file: File): ParsedDocumentContent {
    val blocks = mutableListOf<DocBlock>()
    file.bufferedReader().useLines { seq ->
        seq.take(6000).forEach { rawLine ->
            val line = rawLine.trimEnd()
            when {
                line.isBlank() -> Unit
                line == "---" || line == "***" -> blocks.add(DocBlock.Divider)
                line.startsWith("### ") -> blocks.add(DocBlock.Heading(line.removePrefix("### ").trim(), 3))
                line.startsWith("## ") -> blocks.add(DocBlock.Heading(line.removePrefix("## ").trim(), 2))
                line.startsWith("# ") -> blocks.add(DocBlock.Heading(line.removePrefix("# ").trim(), 1))
                line.startsWith("- ") || line.startsWith("* ") ->
                    blocks.add(DocBlock.Paragraph(line.drop(2).trim(), isBullet = true))
                else -> blocks.add(DocBlock.Paragraph(line))
            }
        }
    }
    return ParsedDocumentContent.RichDoc(blocks.ifEmpty { listOf(DocBlock.Paragraph("(Empty Markdown document)")) }, "Markdown")
}

private fun parseDelimitedRows(file: File, delim: Char): List<List<String>> {
    return file.bufferedReader().useLines { seq ->
        seq.take(2000).map { line ->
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
            val xml = zip.getInputStream(entry).bufferedReader().readText()
            val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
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

        val sheetNames = mutableListOf<String>()
        zip.getEntry("xl/workbook.xml")?.let { entry ->
            val xml = zip.getInputStream(entry).bufferedReader().readText()
            val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "sheet") {
                    parser.getAttributeValue(null, "name")?.let { sheetNames.add(it) }
                }
                event = parser.next()
            }
        }

        val sheetEntries = zip.entries().asSequence()
            .filter { it.name.startsWith("xl/worksheets/sheet") && it.name.endsWith(".xml") }
            .sortedBy { it.name.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: 999 }
            .toList()

        sheetEntries.forEachIndexed { idx, entry ->
            val rows = mutableListOf<List<String>>()
            val xml = zip.getInputStream(entry).bufferedReader().readText()
            val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
            var currentRow = mutableListOf<String>()
            var cellType = ""
            var cellColIdx = 0
            var inV = false
            var inIsT = false
            val valBuf = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && rows.size < 2000) {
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
            val title = sheetNames.getOrNull(idx) ?: "Sheet ${idx + 1}"
            sheets.add(SheetTable(title, rows))
        }
    }
    return if (sheets.isEmpty()) ParsedDocumentContent.Error("No worksheet data found in ${file.name}")
    else ParsedDocumentContent.Sheets(sheets, "Excel (.xlsx)")
}

private fun parseOdsFile(file: File): ParsedDocumentContent {
    val sheets = mutableListOf<SheetTable>()
    ZipFile(file).use { zip ->
        val entry = zip.getEntry("content.xml") ?: return ParsedDocumentContent.Error("Invalid ODS spreadsheet")
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        var sheetName = "Sheet 1"
        var rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val cellBuf = StringBuilder()
        var inCell = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when {
                    parser.name.endsWith("table") -> {
                        sheetName = parser.getAttributeValue(null, "table:name")
                            ?: parser.getAttributeValue(null, "name")
                            ?: "Sheet ${sheets.size + 1}"
                        rows = mutableListOf()
                    }
                    parser.name.endsWith("table-row") -> currentRow = mutableListOf()
                    parser.name.endsWith("table-cell") -> { inCell = true; cellBuf.clear() }
                }
                XmlPullParser.TEXT -> if (inCell) cellBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when {
                    parser.name.endsWith("table-cell") -> {
                        inCell = false
                        currentRow.add(cellBuf.toString().trim())
                    }
                    parser.name.endsWith("table-row") -> {
                        while (currentRow.isNotEmpty() && currentRow.last().isEmpty()) currentRow.removeAt(currentRow.lastIndex)
                        if (currentRow.isNotEmpty()) rows.add(currentRow)
                    }
                    parser.name.endsWith("table") -> {
                        if (rows.isNotEmpty()) sheets.add(SheetTable(sheetName, rows))
                    }
                }
            }
            event = parser.next()
        }
    }
    return if (sheets.isEmpty()) ParsedDocumentContent.Error("No spreadsheet tables found in ${file.name}")
    else ParsedDocumentContent.Sheets(sheets, "OpenDocument (.ods)")
}

private fun colIndexFromRef(ref: String, fallback: Int): Int {
    val letters = ref.takeWhile { it.isLetter() }.uppercase()
    if (letters.isEmpty()) return fallback
    var idx = 0
    for (ch in letters) idx = idx * 26 + (ch - 'A' + 1)
    return (idx - 1).coerceAtLeast(0)
}

private fun parseDocxRich(file: File): ParsedDocumentContent {
    val blocks = mutableListOf<DocBlock>()
    ZipFile(file).use { zip ->
        val rels = parsePptxRels(zip, "word/_rels/document.xml.rels", "word")
        val entry = zip.getEntry("word/document.xml") ?: return ParsedDocumentContent.Error("Invalid DOCX file")
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        val pBuf = StringBuilder()
        val cellBuf = StringBuilder()
        var headingLevel = 0
        var isBullet = false
        var hasBottomBorder = false
        var inTable = false
        var inCell = false
        var tableRows = mutableListOf<List<String>>()
        var tableRow = mutableListOf<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "w:tbl", "tbl" -> { inTable = true; tableRows = mutableListOf() }
                    "w:tr", "tr" -> if (inTable) tableRow = mutableListOf()
                    "w:tc", "tc" -> if (inTable) { inCell = true; cellBuf.clear() }
                    "w:p", "p" -> { pBuf.clear(); headingLevel = 0; isBullet = false; hasBottomBorder = false }
                    "w:pStyle", "pStyle" -> {
                        val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val") ?: ""
                        headingLevel = when {
                            v.contains("Title", true) || v.contains("Heading1", true) -> 1
                            v.contains("Heading2", true) -> 2
                            v.contains("Heading", true) -> 3
                            else -> 0
                        }
                    }
                    "w:numPr", "numPr" -> isBullet = true
                    "w:bottom", "bottom", "w:hr", "hr" -> if (!inTable) hasBottomBorder = true
                    "a:blip", "blip", "v:imagedata", "imagedata" -> {
                        val rId = parser.getAttributeValue(null, "r:embed")
                            ?: parser.getAttributeValue(null, "r:id")
                            ?: parser.getAttributeValue(null, "embed")
                            ?: parser.getAttributeValue(null, "id")
                        if (rId != null) {
                            val target = rels[rId]?.first
                            if (target != null) {
                                val imgEntry = zip.getEntry(target)
                                if (imgEntry != null) {
                                    runCatching {
                                        zip.getInputStream(imgEntry).use { it.readBytes() }
                                    }.getOrNull()?.let { bytes ->
                                        if (bytes.isNotEmpty()) blocks.add(DocBlock.ImageBlock(bytes))
                                    }
                                }
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> pBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when (parser.name) {
                    "w:p", "p" -> {
                        val t = pBuf.toString().trim()
                        if (inCell) {
                            if (t.isNotEmpty()) {
                                if (cellBuf.isNotEmpty()) cellBuf.append('\n')
                                cellBuf.append(t)
                            }
                        } else if (!inTable) {
                            if (t.isNotEmpty()) {
                                if (headingLevel > 0) blocks.add(DocBlock.Heading(t, headingLevel))
                                else blocks.add(DocBlock.Paragraph(t, isBullet = isBullet))
                            }
                            if (hasBottomBorder) {
                                blocks.add(DocBlock.Divider)
                            }
                        }
                    }
                    "w:tc", "tc" -> if (inCell) {
                        tableRow.add(cellBuf.toString())
                        inCell = false
                    }
                    "w:tr", "tr" -> if (inTable && tableRow.isNotEmpty()) tableRows.add(tableRow)
                    "w:tbl", "tbl" -> {
                        inTable = false
                        if (tableRows.isNotEmpty()) blocks.add(DocBlock.TableBlock(tableRows))
                    }
                }
            }
            event = parser.next()
        }
    }
    return ParsedDocumentContent.RichDoc(blocks.ifEmpty { listOf(DocBlock.Paragraph("(Empty Word document)")) }, "Word (.docx)")
}

private fun parseOdtRich(file: File): ParsedDocumentContent {
    val blocks = mutableListOf<DocBlock>()
    ZipFile(file).use { zip ->
        val entry = zip.getEntry("content.xml") ?: return ParsedDocumentContent.Error("Invalid ODT file")
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        val pBuf = StringBuilder()
        var isHeading = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when {
                    parser.name.endsWith(":h") || parser.name == "h" -> { pBuf.clear(); isHeading = true }
                    parser.name.endsWith(":p") || parser.name == "p" -> { pBuf.clear(); isHeading = false }
                }
                XmlPullParser.TEXT -> pBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> if (parser.name.endsWith(":p") || parser.name == "p" || parser.name.endsWith(":h") || parser.name == "h") {
                    val t = pBuf.toString().trim()
                    if (t.isNotEmpty()) {
                        blocks.add(if (isHeading) DocBlock.Heading(t, 2) else DocBlock.Paragraph(t))
                    }
                }
            }
            event = parser.next()
        }
    }
    return ParsedDocumentContent.RichDoc(blocks.ifEmpty { listOf(DocBlock.Paragraph("(Empty ODT document)")) }, "OpenDocument (.odt)")
}

private fun resolvePptxRelTarget(baseDir: String, target: String): String {
    val clean = target.trimStart('/')
    return when {
        clean.startsWith("ppt/") -> clean
        clean.startsWith("../") -> "ppt/" + clean.removePrefix("../")
        else -> "$baseDir$clean"
    }
}

private fun parsePptxRels(zip: ZipFile, relsPath: String, baseDir: String): Map<String, Pair<String, String>> {
    val map = mutableMapOf<String, Pair<String, String>>()
    val entry = zip.getEntry(relsPath) ?: return map
    runCatching {
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val rp = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        var ev = rp.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && rp.name == "Relationship") {
                val id = rp.getAttributeValue(null, "Id")
                val type = rp.getAttributeValue(null, "Type") ?: ""
                val target = rp.getAttributeValue(null, "Target")
                if (!id.isNullOrEmpty() && !target.isNullOrEmpty()) {
                    map[id] = type to resolvePptxRelTarget(baseDir, target)
                }
            }
            ev = rp.next()
        }
    }
    return map
}

private fun parsePptxThemeColors(zip: ZipFile): Map<String, String> {
    val colors = mutableMapOf(
        "dk1" to "000000", "tx1" to "000000",
        "lt1" to "FFFFFF", "bg1" to "FFFFFF",
        "dk2" to "1F2937", "tx2" to "1F2937",
        "lt2" to "F3F4F6", "bg2" to "F3F4F6"
    )
    val entry = zip.getEntry("ppt/theme/theme1.xml") ?: return colors
    runCatching {
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val p = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        var currentSlot: String? = null
        var inClrScheme = false
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    val local = p.name.substringAfter(':')
                    if (local == "clrScheme") inClrScheme = true
                    else if (inClrScheme && currentSlot == null && local in setOf(
                            "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6"
                        )
                    ) {
                        currentSlot = local
                    } else if (currentSlot != null && local == "srgbClr") {
                        p.getAttributeValue(null, "val")?.let { colors[currentSlot!!] = it }
                    } else if (currentSlot != null && local == "sysClr") {
                        p.getAttributeValue(null, "lastClr")?.let { colors[currentSlot!!] = it }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val local = p.name.substringAfter(':')
                    if (local == "clrScheme") inClrScheme = false
                    else if (local == currentSlot) currentSlot = null
                }
            }
            ev = p.next()
        }
        colors["dk1"]?.let { colors["tx1"] = it }
        colors["lt1"]?.let { colors["bg1"] = it }
        colors["dk2"]?.let { colors["tx2"] = it }
        colors["lt2"]?.let { colors["bg2"] = it }
    }
    return colors
}

private fun decodePptxBitmap(
    zip: ZipFile,
    mediaPath: String,
    cache: MutableMap<String, android.graphics.Bitmap?>
): android.graphics.Bitmap? {
    return cache.getOrPut(mediaPath) {
        val entry = zip.getEntry(mediaPath) ?: return@getOrPut null
        runCatching {
            val bytes = zip.getInputStream(entry).readBytes()
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            var sample = 1
            while (opts.outWidth / sample > 1280 || opts.outHeight / sample > 1280) {
                sample *= 2
            }
            val decOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decOpts)
        }.getOrNull()
    }
}

private fun parsePptxXmlElements(
    xml: String,
    zip: ZipFile,
    relMap: Map<String, Pair<String, String>>,
    themeColors: Map<String, String>,
    mediaCache: MutableMap<String, android.graphics.Bitmap?>,
    slideCx: Float,
    slideCy: Float,
    skipPlaceholders: Boolean,
    outElements: MutableList<SlideElement>,
    outPlainParagraphs: MutableList<String>
): String? {
    val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
    var slideBgHex: String? = null

    var inBg = false
    var inSp = false
    var inPic = false
    var inNvPr = false
    var isPlaceholder = false
    var inSpPr = false
    var inLn = false
    var inXfrm = false
    var inTxBody = false
    var inParagraph = false
    var inPPr = false
    var inDefRPr = false
    var inRun = false
    var inRPr = false
    var inText = false

    var boxX = 0f; var boxY = 0f; var boxW = 0f; var boxH = 0f
    var boxBgHex: String? = null
    var boxStrokeHex: String? = null
    var boxRounded = false
    var curParagraphs = mutableListOf<SlideParagraph>()
    var curAlign = "l"
    var curIsBullet = false
    var defSizePt = 16f
    var defColorHex: String? = null
    var defBold = false
    var curRuns = mutableListOf<SlideRun>()
    var runBold = false
    var runItalic = false
    var runSizePt = 16f
    var runColorHex: String? = null
    val runBuf = StringBuilder()
    var picEmbedId: String? = null

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
            XmlPullParser.START_TAG -> {
                val local = parser.name.substringAfter(':')
                when (local) {
                    "bg" -> inBg = true
                    "sp" -> {
                        inSp = true
                        isPlaceholder = false
                        boxX = 0f; boxY = 0f; boxW = 0f; boxH = 0f
                        boxBgHex = null; boxStrokeHex = null; boxRounded = false
                        curParagraphs = mutableListOf()
                    }
                    "pic" -> {
                        inPic = true
                        isPlaceholder = false
                        boxX = 0f; boxY = 0f; boxW = 0f; boxH = 0f
                        picEmbedId = null
                    }
                    "nvPr" -> if (inSp || inPic) inNvPr = true
                    "ph" -> if (inNvPr) isPlaceholder = true
                    "spPr" -> if (inSp || inPic) inSpPr = true
                    "ln" -> if (inSpPr) inLn = true
                    "prstGeom" -> if (inSpPr) {
                        val prst = parser.getAttributeValue(null, "prst")
                        boxRounded = prst == "roundRect" || prst == "ellipse"
                    }
                    "xfrm" -> if (inSpPr) inXfrm = true
                    "off" -> if (inXfrm) {
                        boxX = (parser.getAttributeValue(null, "x")?.toFloatOrNull() ?: 0f) / slideCx
                        boxY = (parser.getAttributeValue(null, "y")?.toFloatOrNull() ?: 0f) / slideCy
                    }
                    "ext" -> if (inXfrm) {
                        boxW = (parser.getAttributeValue(null, "cx")?.toFloatOrNull() ?: 0f) / slideCx
                        boxH = (parser.getAttributeValue(null, "cy")?.toFloatOrNull() ?: 0f) / slideCy
                    }
                    "blip" -> if (inPic) {
                        picEmbedId = parser.getAttributeValue(null, "r:embed")
                            ?: parser.getAttributeValue("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "embed")
                            ?: (0 until parser.attributeCount).firstOrNull { parser.getAttributeName(it).endsWith("embed") }
                                ?.let { parser.getAttributeValue(it) }
                    }
                    "txBody" -> if (inSp) inTxBody = true
                    "p" -> if (inTxBody) {
                        inParagraph = true
                        curAlign = "l"
                        curIsBullet = false
                        defSizePt = 16f
                        defColorHex = null
                        defBold = false
                        curRuns = mutableListOf()
                    }
                    "pPr" -> if (inParagraph) {
                        inPPr = true
                        curAlign = parser.getAttributeValue(null, "algn") ?: "l"
                    }
                    "defRPr" -> if (inPPr) {
                        inDefRPr = true
                        defBold = parser.getAttributeValue(null, "b") == "1"
                        parser.getAttributeValue(null, "sz")?.toFloatOrNull()?.let { sz ->
                            defSizePt = (sz / 100f).coerceIn(8f, 64f)
                        }
                    }
                    "buChar", "buAutoNum" -> if (inPPr) curIsBullet = true
                    "buNone" -> if (inPPr) curIsBullet = false
                    "r", "fld" -> if (inParagraph) {
                        inRun = true
                        runBold = defBold
                        runItalic = false
                        runSizePt = defSizePt
                        runColorHex = defColorHex
                        runBuf.clear()
                    }
                    "br" -> if (inParagraph) {
                        curRuns.add(SlideRun("\n", defColorHex, defSizePt, false, false))
                    }
                    "rPr" -> if (inRun) {
                        inRPr = true
                        if (parser.getAttributeValue(null, "b") == "1") runBold = true
                        if (parser.getAttributeValue(null, "i") == "1") runItalic = true
                        parser.getAttributeValue(null, "sz")?.toFloatOrNull()?.let { sz ->
                            runSizePt = (sz / 100f).coerceIn(8f, 64f)
                        }
                    }
                    "srgbClr", "schemeClr" -> {
                        val rawVal = parser.getAttributeValue(null, "val")
                        val hex = if (local == "srgbClr") rawVal else themeColors[rawVal]
                        if (!hex.isNullOrEmpty()) {
                            when {
                                inRPr -> runColorHex = hex
                                inDefRPr -> defColorHex = hex
                                inBg -> slideBgHex = hex
                                inLn -> boxStrokeHex = hex
                                inSpPr && !inTxBody -> boxBgHex = hex
                            }
                        }
                    }
                    "t" -> if (inRun) inText = true
                }
            }
            XmlPullParser.TEXT -> if (inText) runBuf.append(parser.text ?: "")
            XmlPullParser.END_TAG -> {
                val local = parser.name.substringAfter(':')
                when (local) {
                    "t" -> inText = false
                    "rPr" -> inRPr = false
                    "defRPr" -> inDefRPr = false
                    "r", "fld" -> {
                        if (inRun) {
                            val t = runBuf.toString()
                            if (t.isNotEmpty()) {
                                curRuns.add(SlideRun(t, runColorHex, runSizePt, runBold, runItalic))
                            }
                            inRun = false
                        }
                    }
                    "pPr" -> inPPr = false
                    "p" -> {
                        if (inParagraph) {
                            if (curRuns.isNotEmpty()) {
                                val pObj = SlideParagraph(curRuns.toList(), curAlign, curIsBullet)
                                val plain = pObj.plainText.trim()
                                if (plain.isNotEmpty()) {
                                    curParagraphs.add(pObj)
                                    outPlainParagraphs.add(plain)
                                }
                            }
                            inParagraph = false
                        }
                    }
                    "txBody" -> inTxBody = false
                    "xfrm" -> inXfrm = false
                    "ln" -> inLn = false
                    "spPr" -> inSpPr = false
                    "nvPr" -> inNvPr = false
                    "bg" -> inBg = false
                    "sp" -> {
                        if (inSp && !(skipPlaceholders && isPlaceholder) && boxW > 0.005f && boxH > 0.005f) {
                            val nx = boxX.coerceIn(0f, 0.99f)
                            val ny = boxY.coerceIn(0f, 0.99f)
                            val nw = boxW.coerceIn(0.01f, 1f)
                            val nh = boxH.coerceIn(0.01f, 1f)
                            if (boxBgHex != null || boxStrokeHex != null) {
                                outElements.add(SlideElement.ShapeBox(nx, ny, nw, nh, boxBgHex, boxStrokeHex, boxRounded))
                            }
                            if (curParagraphs.isNotEmpty()) {
                                outElements.add(SlideElement.TextBox(nx, ny, nw, nh, curParagraphs.toList(), null))
                            }
                        }
                        inSp = false
                    }
                    "pic" -> {
                        if (inPic && !(skipPlaceholders && isPlaceholder) && picEmbedId != null && boxW > 0.005f && boxH > 0.005f) {
                            val mediaPath = relMap[picEmbedId]?.second
                            if (mediaPath != null) {
                                decodePptxBitmap(zip, mediaPath, mediaCache)?.let { bmp ->
                                    outElements.add(
                                        SlideElement.ImageBox(
                                            x = boxX.coerceIn(0f, 0.99f),
                                            y = boxY.coerceIn(0f, 0.99f),
                                            w = boxW.coerceIn(0.01f, 1f),
                                            h = boxH.coerceIn(0.01f, 1f),
                                            bitmap = bmp
                                        )
                                    )
                                }
                            }
                        }
                        inPic = false
                    }
                }
            }
        }
        event = parser.next()
    }
    return slideBgHex
}

private fun parsePptxSlides(file: File): ParsedDocumentContent {
    val slides = mutableListOf<PresentationSlide>()
    ZipFile(file).use { zip ->
        var slideCx = 12192000f
        var slideCy = 6858000f
        zip.getEntry("ppt/presentation.xml")?.let { presEntry ->
            runCatching {
                val presXml = zip.getInputStream(presEntry).bufferedReader().readText()
                val p = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(presXml)) }
                var ev = p.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && p.name.substringAfter(':') == "sldSz") {
                        slideCx = p.getAttributeValue(null, "cx")?.toFloatOrNull() ?: slideCx
                        slideCy = p.getAttributeValue(null, "cy")?.toFloatOrNull() ?: slideCy
                    }
                    ev = p.next()
                }
            }
        }
        val aspectRatio = (slideCx / slideCy.coerceAtLeast(1f)).coerceIn(1.1f, 2.2f)
        val slideWidthPt = (slideCx / 12700f).coerceIn(500f, 1400f)
        val themeColors = parsePptxThemeColors(zip)

        val entries = zip.entries().asSequence()
            .filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
            .sortedBy { it.name.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 999 }
            .toList()

        val mediaCache = mutableMapOf<String, android.graphics.Bitmap?>()

        entries.forEachIndexed { idx, entry ->
            val slideFileName = entry.name.substringAfterLast('/')
            val relMap = parsePptxRels(zip, "ppt/slides/_rels/$slideFileName.rels", "ppt/slides/")

            val elements = mutableListOf<SlideElement>()
            val allPlainParagraphs = mutableListOf<String>()
            var bgHex: String? = null

            // Render non-placeholder background elements from the slide's SlideLayout (e.g. header logos)
            val layoutPath = relMap.values.firstOrNull { it.first.endsWith("/slideLayout") }?.second
            if (layoutPath != null) {
                zip.getEntry(layoutPath)?.let { layoutEntry ->
                    val layoutFileName = layoutPath.substringAfterLast('/')
                    val layoutRels = parsePptxRels(zip, "ppt/slideLayouts/_rels/$layoutFileName.rels", "ppt/slideLayouts/")
                    val layoutXml = zip.getInputStream(layoutEntry).bufferedReader().readText()
                    bgHex = parsePptxXmlElements(
                        xml = layoutXml,
                        zip = zip,
                        relMap = layoutRels,
                        themeColors = themeColors,
                        mediaCache = mediaCache,
                        slideCx = slideCx,
                        slideCy = slideCy,
                        skipPlaceholders = true,
                        outElements = elements,
                        outPlainParagraphs = mutableListOf()
                    )
                }
            }

            // Render slide's own elements on top
            val slideXml = zip.getInputStream(entry).bufferedReader().readText()
            val slideBg = parsePptxXmlElements(
                xml = slideXml,
                zip = zip,
                relMap = relMap,
                themeColors = themeColors,
                mediaCache = mediaCache,
                slideCx = slideCx,
                slideCy = slideCy,
                skipPlaceholders = false,
                outElements = elements,
                outPlainParagraphs = allPlainParagraphs
            )
            if (slideBg != null) bgHex = slideBg

            val slideTitle = allPlainParagraphs.firstOrNull() ?: "Slide ${idx + 1}"
            val bullets = if (allPlainParagraphs.size > 1) allPlainParagraphs.drop(1) else emptyList()
            slides.add(
                PresentationSlide(
                    index = idx + 1,
                    title = slideTitle,
                    bullets = bullets,
                    aspectRatio = aspectRatio,
                    slideWidthPt = slideWidthPt,
                    bgColorHex = bgHex,
                    elements = elements
                )
            )
        }
    }
    return ParsedDocumentContent.Slides(
        slides.ifEmpty { listOf(PresentationSlide(1, "Empty Presentation", emptyList())) },
        "PowerPoint (.pptx)"
    )
}

private fun parseOdpSlides(file: File): ParsedDocumentContent {
    val slides = mutableListOf<PresentationSlide>()
    ZipFile(file).use { zip ->
        val entry = zip.getEntry("content.xml") ?: return ParsedDocumentContent.Error("Invalid ODP presentation")
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        var pageTexts = mutableListOf<String>()
        val pBuf = StringBuilder()
        var inPage = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when {
                    parser.name.endsWith("page") -> { inPage = true; pageTexts = mutableListOf() }
                    inPage && (parser.name.endsWith(":p") || parser.name == "p") -> pBuf.clear()
                }
                XmlPullParser.TEXT -> if (inPage) pBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when {
                    inPage && (parser.name.endsWith(":p") || parser.name == "p") -> {
                        val t = pBuf.toString().trim()
                        if (t.isNotEmpty()) pageTexts.add(t)
                    }
                    parser.name.endsWith("page") -> {
                        inPage = false
                        val idx = slides.size + 1
                        slides.add(
                            PresentationSlide(
                                index = idx,
                                title = pageTexts.firstOrNull() ?: "Slide $idx",
                                bullets = if (pageTexts.size > 1) pageTexts.drop(1) else emptyList()
                            )
                        )
                    }
                }
            }
            event = parser.next()
        }
    }
    return ParsedDocumentContent.Slides(
        slides.ifEmpty { listOf(PresentationSlide(1, "Empty ODP Deck", emptyList())) },
        "OpenDocument (.odp)"
    )
}

private fun parseEpubRich(file: File): ParsedDocumentContent {
    val blocks = mutableListOf<DocBlock>()
    ZipFile(file).use { zip ->
        val htmlEntries = zip.entries().asSequence()
            .filter { it.name.endsWith(".xhtml", true) || it.name.endsWith(".html", true) || it.name.endsWith(".htm", true) }
            .sortedBy { it.name }
            .take(50)
            .toList()
        htmlEntries.forEachIndexed { chapterIdx, entry ->
            if (chapterIdx > 0) blocks.add(DocBlock.Divider)
            val raw = zip.getInputStream(entry).bufferedReader().readText()
            val plain = raw.replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
                .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
                .replace(Regex("<h[1-3][^>]*>", RegexOption.IGNORE_CASE), "\n## ")
                .replace(Regex("</?(p|div|h[1-6]|li|br)[^>]*>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
            plain.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                if (line.startsWith("## ")) blocks.add(DocBlock.Heading(line.removePrefix("## ").trim(), 2))
                else blocks.add(DocBlock.Paragraph(line))
            }
        }
    }
    return ParsedDocumentContent.RichDoc(blocks.ifEmpty { listOf(DocBlock.Paragraph("(Empty EPUB book)")) }, "EPUB Book")
}

private fun parseRtfRich(file: File): ParsedDocumentContent {
    val raw = file.readText()
    val cleaned = raw
        .replace(Regex("\\{\\\\\\*\\\\[^{}]+\\}"), "")
        .replace("\\par", "\n")
        .replace("\\line", "\n")
        .replace("\\tab", "\t")
        .replace(Regex("\\\\[a-zA-Z]+-?\\d*\\s?"), "")
        .replace("{", "")
        .replace("}", "")
    val blocks = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() }.map { DocBlock.Paragraph(it) }
    return ParsedDocumentContent.RichDoc(blocks.ifEmpty { listOf(DocBlock.Paragraph("(Empty RTF)")) }, "Rich Text (.rtf)")
}

private fun parseLegacyWord(file: File): ParsedDocumentContent {
    val lines = extractCleanLegacyDocText(file)
    val blocks = lines.mapIndexed { idx, s ->
        if (idx == 0 && s.length < 80) DocBlock.Heading(s, 1) else DocBlock.Paragraph(s)
    }
    return ParsedDocumentContent.RichDoc(
        blocks.ifEmpty { listOf(DocBlock.Paragraph("Legacy binary .doc preview unavailable.")) },
        "Word (.doc)"
    )
}

private fun parseLegacyExcel(file: File): ParsedDocumentContent {
    val lines = extractCleanLegacyDocText(file)
    val rows = lines.map { line -> line.split('\t', ',', ';').map { it.trim() }.filter { it.isNotEmpty() } }.filter { it.isNotEmpty() }
    return if (rows.isEmpty()) ParsedDocumentContent.Error("Legacy .xls preview unavailable.")
    else ParsedDocumentContent.Sheets(listOf(SheetTable("Sheet 1", rows)), "Excel (.xls)")
}

private fun parseLegacySlides(file: File): ParsedDocumentContent {
    val lines = extractCleanLegacyDocText(file)
    val slides = lines.chunked(5).mapIndexed { idx, chunk ->
        PresentationSlide(idx + 1, chunk.firstOrNull() ?: "Slide ${idx + 1}", chunk.drop(1))
    }
    return ParsedDocumentContent.Slides(slides.ifEmpty { listOf(PresentationSlide(1, "Legacy .ppt preview unavailable", emptyList())) }, "PowerPoint (.ppt)")
}

/**
 * Extracts human-readable document body text from legacy binary Office (.doc/.xls/.ppt) files
 * while stripping out internal font tables (Times New Roman/Arial/Liberation...), stylesheet
 * headers, and control-character noise.
 */
private fun extractCleanLegacyDocText(file: File): List<String> {
    val bytes = file.readBytes().let { if (it.size > 2_000_000) it.copyOf(2_000_000) else it }

    // Try locating the Word FIB (magic 0xA5EC) inside the OLE2 stream to jump straight to fcMin..fcMac
    var sliceStart = 0
    var sliceEnd = bytes.size
    for (offset in 512..minOf(bytes.size - 32, 4096) step 512) {
        val magic = ((bytes[offset + 1].toInt() and 0xFF) shl 8) or (bytes[offset].toInt() and 0xFF)
        if (magic == 0xA5EC && offset + 28 < bytes.size) {
            val buf = ByteBuffer.wrap(bytes, offset, 32).order(ByteOrder.LITTLE_ENDIAN)
            val fcMin = buf.getInt(24)
            val fcMac = buf.getInt(28)
            if (fcMin > 0 && fcMac > fcMin && offset + fcMac <= bytes.size) {
                sliceStart = offset + fcMin
                sliceEnd = offset + fcMac
            }
            break
        }
    }

    val targetBytes = bytes.copyOfRange(sliceStart, sliceEnd)

    fun isCleanHumanParagraph(s: String): Boolean {
        if (s.length < 4) return false
        // Filter out Word font table & internal style dump lines
        val lower = s.lowercase()
        if (lower.contains("times new roman") || lower.contains("liberation serif") ||
            lower.contains("dejavu sans") || lower.contains("arial unicode") ||
            lower.contains("normal.dot") || lower.contains("microsoft word") ||
            lower.contains("table contents") || lower.contains("root entry") ||
            lower.contains("worddocument") || lower.contains("summaryinformation")
        ) return false

        val letters = s.count { it.isLetter() }
        val symbols = s.count { !it.isLetterOrDigit() && !it.isWhitespace() && it !in setOf('.', ',', ';', ':', '!', '?', '-', '\'', '"', '(', ')') }
        // Require majority real letters and very few binary symbol artifacts
        return letters >= (s.length * 0.55f) && symbols <= 2
    }

    val ascii = String(targetBytes, Charsets.ISO_8859_1)
        .split('\r', '\n', '\u0000', '\u0007')
        .map { seg -> seg.filter { it in '\u0020'..'\u007E' }.trim() }
        .filter { isCleanHumanParagraph(it) }
        .take(1500)
        .toMutableList()

    if (ascii.size < 3) {
        val utf16 = String(targetBytes, Charset.forName("UTF-16LE"))
            .split('\r', '\n', '\u0000', '\u0007')
            .map { seg -> seg.filter { it == ' ' || it in '\u0021'..'\u007E' || it.code in 0x0900..0x097F }.trim() }
            .filter { isCleanHumanParagraph(it) }
            .take(1500)
        ascii.addAll(utf16)
    }

    return ascii
}
