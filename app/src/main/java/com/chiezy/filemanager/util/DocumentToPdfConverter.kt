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

    suspend fun convertPptToPdf(
        context: Context,
        sourceUri: Uri,
        outputPdfFile: File,
        options: DocPdfOptions = DocPdfOptions()
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Cannot open PowerPoint presentation"))

            val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
            val slides = if (isZip) {
                extractPptxSlides(bytes.inputStream())
            } else {
                extractLegacyPptSlides(bytes)
            }

            if (slides.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("No readable slide text found in presentation"))
            }

            renderSlidesToPdf(context, slides, outputPdfFile, options)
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
                    val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
                    val parser = factory.newPullParser()
                    parser.setInput(zis, "UTF-8")

                    var eventType = parser.eventType
                    val sb = StringBuilder()
                    var headingLevel = 0

                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        when (eventType) {
                            XmlPullParser.START_TAG -> {
                                when (parser.name) {
                                    "p" -> {
                                        sb.setLength(0)
                                        headingLevel = 0
                                    }
                                    "pStyle" -> {
                                        val styleVal = parser.getAttributeValue(null, "val") ?: ""
                                        if (styleVal.startsWith("Heading1", ignoreCase = true) || styleVal == "1") headingLevel = 1
                                        else if (styleVal.startsWith("Heading2", ignoreCase = true) || styleVal == "2") headingLevel = 2
                                        else if (styleVal.startsWith("Heading3", ignoreCase = true) || styleVal == "3") headingLevel = 3
                                    }
                                    "t" -> {
                                        sb.append(parser.nextText())
                                    }
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                if (parser.name == "p") {
                                    val text = sb.toString().trim()
                                    if (text.isNotBlank()) {
                                        paragraphs.add(DocParagraph(text = text, headingLevel = headingLevel))
                                    }
                                }
                            }
                        }
                        eventType = parser.next()
                    }
                    break
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return paragraphs
    }

    private fun extractLegacyDocParagraphs(bytes: ByteArray): List<DocParagraph> {
        val cleaned = StringBuilder()
        var i = 0
        while (i < bytes.size) {
            val run = StringBuilder()
            while (i < bytes.size) {
                val b = bytes[i].toInt() and 0xFF
                if (b in 32..126 || b == 10 || b == 13) {
                    run.append(b.toChar())
                    i++
                } else {
                    i++
                    break
                }
            }
            if (run.length >= 4) cleaned.append(run)
        }

        return cleaned.toString()
            .split(Regex("[\\r\\n]+"))
            .map { it.trim() }
            .filter { it.length >= 2 && it.any { c -> c.isLetterOrDigit() } }
            .map { DocParagraph(text = it) }
    }

    private fun extractPptxSlides(inputStream: InputStream): List<List<DocParagraph>> {
        val slideEntries = mutableMapOf<String, List<DocParagraph>>()
        try {
            val zip = ZipInputStream(inputStream)
            var entry = zip.nextEntry
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }

            while (entry != null) {
                val entryName = entry.name
                if (entryName.startsWith("ppt/slides/slide") && entryName.endsWith(".xml")) {
                    val slideParas = mutableListOf<DocParagraph>()
                    val parser = factory.newPullParser()
                    parser.setInput(zip, "UTF-8")
                    var event = parser.eventType
                    var currentText = StringBuilder()
                    var isTitle = false

                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                if (parser.name == "t") {
                                    currentText.setLength(0)
                                } else if (parser.name == "ph") {
                                    val type = parser.getAttributeValue(null, "type")
                                    if (type == "title" || type == "ctrTitle") {
                                        isTitle = true
                                    }
                                }
                            }
                            XmlPullParser.TEXT -> {
                                currentText.append(parser.text)
                            }
                            XmlPullParser.END_TAG -> {
                                if (parser.name == "t") {
                                    val text = currentText.toString().trim()
                                    if (text.isNotEmpty()) {
                                        slideParas.add(DocParagraph(text = text, headingLevel = if (isTitle) 1 else 0))
                                        isTitle = false
                                    }
                                }
                            }
                        }
                        event = parser.next()
                    }
                    if (slideParas.isNotEmpty()) {
                        slideEntries[entryName] = slideParas
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        } catch (_: Exception) {}

        return slideEntries.entries.sortedBy { e ->
            e.key.substringAfter("slide").substringBefore(".xml").toIntOrNull() ?: 0
        }.map { it.value }
    }

    private fun extractLegacyPptSlides(bytes: ByteArray): List<List<DocParagraph>> {
        val text = extractLegacyDocParagraphs(bytes).map { it.text }
        if (text.isEmpty()) return emptyList()
        return text.chunked(5).map { chunk ->
            chunk.mapIndexed { idx, line ->
                DocParagraph(text = line, headingLevel = if (idx == 0) 1 else 0)
            }
        }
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

    private fun renderSlidesToPdf(
        context: Context,
        slides: List<List<DocParagraph>>,
        outputPdfFile: File,
        options: DocPdfOptions
    ): Result<File> {
        outputPdfFile.parentFile?.let { if (!it.exists()) it.mkdirs() }

        val pageW = 842
        val pageH = 595
        val marginH = 48f
        val marginV = 42f

        val pdfDocument = PdfDocument()
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 22f
            typeface = Typeface.create(options.fontFamily.typeface, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 14f
            typeface = Typeface.create(options.fontFamily.typeface, Typeface.NORMAL)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }

        slides.forEachIndexed { slideIdx, slideParas ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, slideIdx + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            val cardRect = android.graphics.RectF(24f, 20f, pageW - 24f, pageH - 32f)
            canvas.drawRoundRect(cardRect, 12f, 12f, cardBorderPaint)

            var currentY = marginV + 12f
            val maxContentW = (pageW - marginH * 2).toInt().coerceAtLeast(100)

            slideParas.forEachIndexed { pIdx, para ->
                val paint = if (para.headingLevel == 1 || pIdx == 0) titlePaint else bodyPaint
                val layout = StaticLayout.Builder
                    .obtain(para.text, 0, para.text.length, paint, maxContentW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.25f)
                    .setIncludePad(false)
                    .build()

                if (currentY + layout.height <= pageH - marginV - 30f) {
                    canvas.save()
                    canvas.translate(marginH, currentY)
                    layout.draw(canvas)
                    canvas.restore()
                    currentY += layout.height + 12f
                }
            }

            canvas.drawText("Slide ${slideIdx + 1} of ${slides.size}", pageW / 2f, pageH - 12f, footerPaint)
            pdfDocument.finishPage(page)
        }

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
