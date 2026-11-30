package com.chiezy.filemanager.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

enum class DocPageSize(val label: String, val widthPt: Int, val heightPt: Int) {
    DEFAULT("Default (Original Doc Size)", 595, 842),
    A4("A4", 595, 842),
    LETTER("Letter", 612, 792),
    LEGAL("Legal", 612, 1008),
    A5("A5", 420, 595)
}

enum class DocFontFamily(val label: String, val typeface: Typeface) {
    SANS("Sans", Typeface.SANS_SERIF),
    SERIF("Serif", Typeface.SERIF),
    MONO("Mono", Typeface.MONOSPACE)
}

data class DocPdfOptions(
    val fontSizePt: Float = 11.5f,
    val marginPt: Float = 48f,
    val includePageNumbers: Boolean = true,
    val pageSize: DocPageSize = DocPageSize.A4,
    val fontFamily: DocFontFamily = DocFontFamily.SANS,
    val lineSpacingMult: Float = 1.2f,
    val headerTitle: String = ""
)

private data class DocParagraph(
    val text: String,
    val headingLevel: Int = 0, // 0 = body, 1 = title/h1, 2 = h2, 3 = h3
    val isBullet: Boolean = false
)

object DocumentToPdfConverter {

    private const val PAGE_WIDTH = 595   // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842  // A4 height in points (72 dpi)

    suspend fun convertDocxToPdf(
        context: Context,
        sourceUri: Uri,
        outputPdfFile: File,
        options: DocPdfOptions = DocPdfOptions()
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val paragraphs = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                extractDocxParagraphs(input)
            } ?: return@withContext Result.failure(IllegalStateException("Cannot open DOCX file"))

            if (paragraphs.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("No readable text found in DOCX"))
            }

            renderParagraphsToPdf(context, paragraphs, outputPdfFile, options)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun convertWordDocToPdf(
        context: Context,
        sourceUri: Uri,
        outputPdfFile: File,
        options: DocPdfOptions = DocPdfOptions()
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Cannot open Word file"))

            val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
            val paragraphs = if (isZip) {
                extractDocxParagraphs(bytes.inputStream())
            } else {
                extractLegacyDocParagraphs(bytes)
            }

            if (paragraphs.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("No readable text found in Word document"))
            }

            renderParagraphsToPdf(context, paragraphs, outputPdfFile, options)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractDocxParagraphs(inputStream: InputStream): List<DocParagraph> {
        val paragraphs = mutableListOf<DocParagraph>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val factory = XmlPullParserFactory.newInstance()
                    factory.isNamespaceAware = true
                    val parser = factory.newPullParser()
                    parser.setInput(zis, "UTF-8")

                    var eventType = parser.eventType
                    var currentPara = StringBuilder()
                    var headingLevel = 0
                    var isBullet = false
                    var inTextTag = false

                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        when (eventType) {
                            XmlPullParser.START_TAG -> {
                                when (parser.name) {
                                    "p" -> {
                                        currentPara = StringBuilder()
                                        headingLevel = 0
                                        isBullet = false
                                    }
                                    "pStyle" -> {
                                        val styleVal = (0 until parser.attributeCount)
                                            .firstOrNull { parser.getAttributeName(it).equals("val", true) }
                                            ?.let { parser.getAttributeValue(it).lowercase() }
                                            ?: ""
                                        headingLevel = when {
                                            styleVal.contains("title") || styleVal == "heading1" || styleVal == "h1" -> 1
                                            styleVal == "heading2" || styleVal == "h2" -> 2
                                            styleVal.startsWith("heading") || styleVal == "subtitle" -> 3
                                            else -> 0
                                        }
                                    }
                                    "numPr" -> isBullet = true
                                    "t" -> inTextTag = true
                                    "br" -> currentPara.append("\n")
                                    "tab" -> currentPara.append("    ")
                                }
                            }
                            XmlPullParser.TEXT -> {
                                if (inTextTag) {
                                    currentPara.append(parser.text ?: "")
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                when (parser.name) {
                                    "t" -> inTextTag = false
                                    "p" -> {
                                        val line = currentPara.toString().trimEnd()
                                        if (line.isNotBlank()) {
                                            paragraphs.add(
                                                DocParagraph(
                                                    text = if (isBullet && headingLevel == 0) "•  $line" else line,
                                                    headingLevel = headingLevel,
                                                    isBullet = isBullet && headingLevel == 0
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        eventType = parser.next()
                    }
                    break
                }
                entry = zis.nextEntry
            }
        }
        return paragraphs
    }

    private fun extractLegacyDocParagraphs(bytes: ByteArray): List<DocParagraph> {
        val raw = String(bytes, Charsets.UTF_8)
        val cleaned = if (raw.startsWith("{\\rtf")) {
            raw.replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
                .replace("{", "")
                .replace("}", "")
        } else {
            val sb = StringBuilder()
            var run = StringBuilder()
            for (ch in raw) {
                if (ch == '\n' || ch == '\r' || ch == '\t' || (ch.code in 32..126) || ch.code >= 160) {
                    run.append(ch)
                } else {
                    if (run.length >= 4) {
                        sb.append(run).append("\n")
                    }
                    run = StringBuilder()
                }
            }
            if (run.length >= 4) sb.append(run)
            sb.toString()
        }

        return cleaned
            .split(Regex("[\\r\\n]+"))
            .map { it.trim() }
            .filter { it.length >= 2 && it.any { c -> c.isLetterOrDigit() } }
            .map { DocParagraph(text = it) }
    }

    private fun renderParagraphsToPdf(
        context: Context,
        paragraphs: List<DocParagraph>,
        outputPdfFile: File,
        options: DocPdfOptions
    ): Result<File> {
        outputPdfFile.parentFile?.let { if (!it.exists()) it.mkdirs() }

        val pageW = options.pageSize.widthPt
        val pageH = options.pageSize.heightPt
        val marginH = options.marginPt
        val marginV = (options.marginPt * 1.1f).coerceAtLeast(36f)
        val bodySize = options.fontSizePt
        val baseTypeface = options.fontFamily.typeface

        val pdfDocument = PdfDocument()
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = bodySize
            typeface = Typeface.create(baseTypeface, Typeface.NORMAL)
        }
        val h1Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = bodySize * 1.55f
            typeface = Typeface.create(baseTypeface, Typeface.BOLD)
        }
        val h2Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = bodySize * 1.28f
            typeface = Typeface.create(baseTypeface, Typeface.BOLD)
        }
        val h3Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = bodySize * 1.12f
            typeface = Typeface.create(baseTypeface, Typeface.BOLD)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 8.5f
        }

        val maxContentY = pageH - marginV

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas
        if (options.headerTitle.isNotBlank()) {
            canvas.drawText(options.headerTitle, marginH, 24f, headerPaint)
        }
        var currentY = marginV

        for (para in paragraphs) {
            val paint = when (para.headingLevel) {
                1 -> h1Paint
                2 -> h2Paint
                3 -> h3Paint
                else -> bodyPaint
            }
            val extraIndent = if (para.isBullet) 14f else 0f
            val contentWidth = (pageW - marginH * 2 - extraIndent).toInt().coerceAtLeast(100)
            val spacingBefore = if (para.headingLevel > 0 && currentY > marginV) 8f else 0f
            val spacingAfter = if (para.headingLevel > 0) 8f else 9f

            val layout = StaticLayout.Builder
                .obtain(para.text, 0, para.text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, options.lineSpacingMult)
                .setIncludePad(false)
                .build()

            if (currentY + spacingBefore + layout.height > maxContentY && currentY > marginV) {
                if (options.includePageNumbers) {
                    canvas.drawText("Page $pageNumber", pageW / 2f, pageH - 22f, footerPaint)
                }
                pdfDocument.finishPage(page)

                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                if (options.headerTitle.isNotBlank()) {
                    canvas.drawText(options.headerTitle, marginH, 24f, headerPaint)
                }
                currentY = marginV
            } else {
                currentY += spacingBefore
            }

            canvas.save()
            canvas.translate(marginH + extraIndent, currentY)
            layout.draw(canvas)
            canvas.restore()

            currentY += layout.height + spacingAfter
        }

        if (options.includePageNumbers) {
            canvas.drawText("Page $pageNumber", pageW / 2f, pageH - 22f, footerPaint)
        }
        pdfDocument.finishPage(page)

        FileOutputStream(outputPdfFile).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        MediaScannerConnection.scanFile(
            context,
            arrayOf(outputPdfFile.absolutePath),
            arrayOf("application/pdf"),
            null
        )

        return Result.success(outputPdfFile)
    }
}
