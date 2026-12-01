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
    data object Divider : DocBlock
}

internal data class PresentationSlide(
    val index: Int,
    val title: String,
    val bullets: List<String>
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
        val entry = zip.getEntry("word/document.xml") ?: return ParsedDocumentContent.Error("Invalid DOCX file")
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
        val pBuf = StringBuilder()
        var headingLevel = 0
        var isBullet = false
        var inTable = false
        var tableRows = mutableListOf<List<String>>()
        var tableRow = mutableListOf<String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "w:tbl", "tbl" -> { inTable = true; tableRows = mutableListOf() }
                    "w:tr", "tr" -> if (inTable) tableRow = mutableListOf()
                    "w:p", "p" -> { pBuf.clear(); headingLevel = 0; isBullet = false }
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
                }
                XmlPullParser.TEXT -> pBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when (parser.name) {
                    "w:p", "p" -> {
                        val t = pBuf.toString().trim()
                        if (inTable) {
                            if (t.isNotEmpty()) tableRow.add(t)
                        } else if (t.isNotEmpty()) {
                            if (headingLevel > 0) blocks.add(DocBlock.Heading(t, headingLevel))
                            else blocks.add(DocBlock.Paragraph(t, isBullet = isBullet))
                        }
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

private fun parsePptxSlides(file: File): ParsedDocumentContent {
    val slides = mutableListOf<PresentationSlide>()
    ZipFile(file).use { zip ->
        val entries = zip.entries().asSequence()
            .filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
            .sortedBy { it.name.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 999 }
            .toList()
        entries.forEachIndexed { idx, entry ->
            val xml = zip.getInputStream(entry).bufferedReader().readText()
            val parser = XmlPullParserFactory.newInstance().newPullParser().apply { setInput(StringReader(xml)) }
            val paragraphs = mutableListOf<String>()
            val pBuf = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> if (parser.name == "a:p" || parser.name == "p") pBuf.clear()
                    XmlPullParser.TEXT -> pBuf.append(parser.text ?: "")
                    XmlPullParser.END_TAG -> if (parser.name == "a:p" || parser.name == "p") {
                        val t = pBuf.toString().trim()
                        if (t.isNotEmpty()) paragraphs.add(t)
                    }
                }
                event = parser.next()
            }
            val slideTitle = paragraphs.firstOrNull() ?: "Slide ${idx + 1}"
            val bullets = if (paragraphs.size > 1) paragraphs.drop(1) else emptyList()
            slides.add(PresentationSlide(index = idx + 1, title = slideTitle, bullets = bullets))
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
