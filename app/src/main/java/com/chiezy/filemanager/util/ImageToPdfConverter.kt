package com.chiezy.filemanager.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    MAGIC_COLOR("Enhance"),
    DOCUMENT_BW("Doc B&W"),
    GRAYSCALE("Grayscale"),
    VIVID("Vivid"),
    WARM_PAPER("Warm"),
    COOL_INK("Cool"),
    SEPIA("Sepia")
}

enum class PdfPageSize(val label: String) {
    FIT_IMAGE("Fit Image"),
    A4("A4"),
    A3("A3"),
    A5("A5"),
    LETTER("Letter"),
    LEGAL("Legal"),
    SQUARE("1:1 Square")
}

enum class PdfMargin(val label: String, val px: Int) {
    NONE("None", 0),
    NARROW("Narrow", 24),
    NORMAL("Normal", 48)
}

data class ScannedPage(
    val file: File,
    val rotationDegrees: Float = 0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val brightness: Float = 0f,   // -80f..80f
    val contrast: Float = 1f,     // 0.5f..2.0f
    val filter: ScanFilter? = null
)

object ImageToPdfConverter {

    suspend fun convertImagesToPdf(
        context: Context,
        imageFiles: List<File>,
        outputPdfFile: File,
        filter: ScanFilter = ScanFilter.ORIGINAL,
        pageSize: PdfPageSize = PdfPageSize.FIT_IMAGE,
        margin: PdfMargin = PdfMargin.NONE
    ): Result<File> = withContext(Dispatchers.IO) {
        val pages = imageFiles.map { ScannedPage(it) }
        convertScannedPagesToPdf(context, pages, outputPdfFile, filter, pageSize, margin)
    }

    suspend fun convertScannedPagesToPdf(
        context: Context,
        pages: List<ScannedPage>,
        outputPdfFile: File,
        filter: ScanFilter = ScanFilter.ORIGINAL,
        pageSize: PdfPageSize = PdfPageSize.FIT_IMAGE,
        margin: PdfMargin = PdfMargin.NONE
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (pages.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("No pages to convert"))
            }

            val pdfDocument = PdfDocument()

            pages.forEachIndexed { index, scannedPage ->
                val imgFile = scannedPage.file
                if (!imgFile.exists() || imgFile.length() == 0L) return@forEachIndexed

                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(imgFile.absolutePath, options)
                val origW = options.outWidth
                val origH = options.outHeight
                if (origW <= 0 || origH <= 0) return@forEachIndexed

                var sample = 1
                while (origW / sample > 2048 || origH / sample > 2048) {
                    sample *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample }
                var bitmap = BitmapFactory.decodeFile(imgFile.absolutePath, decodeOptions) ?: return@forEachIndexed

                // 1. Apply rotation
                if (scannedPage.rotationDegrees != 0f) {
                    val matrix = Matrix().apply { postRotate(scannedPage.rotationDegrees) }
                    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                    if (rotated != bitmap) {
                        bitmap.recycle()
                        bitmap = rotated
                    }
                }

                // 2. Apply normalized crop
                val cLeft = (scannedPage.cropLeft.coerceIn(0f, 0.95f) * bitmap.width).roundToInt()
                val cTop = (scannedPage.cropTop.coerceIn(0f, 0.95f) * bitmap.height).roundToInt()
                val cRight = (scannedPage.cropRight.coerceIn(0.05f, 1f) * bitmap.width).roundToInt().coerceAtLeast(cLeft + 10)
                val cBottom = (scannedPage.cropBottom.coerceIn(0.05f, 1f) * bitmap.height).roundToInt().coerceAtLeast(cTop + 10)

                if (cLeft > 0 || cTop > 0 || cRight < bitmap.width || cBottom < bitmap.height) {
                    val cropped = Bitmap.createBitmap(
                        bitmap,
                        cLeft,
                        cTop,
                        (cRight - cLeft).coerceAtMost(bitmap.width - cLeft),
                        (cBottom - cTop).coerceAtMost(bitmap.height - cTop)
                    )
                    if (cropped != bitmap) {
                        bitmap.recycle()
                        bitmap = cropped
                    }
                }

                // 3. Build ColorMatrix from filter + brightness + contrast
                val activeFilter = scannedPage.filter ?: filter
                val cm = buildColorMatrix(activeFilter, scannedPage.brightness, scannedPage.contrast)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    if (cm != null) {
                        colorFilter = ColorMatrixColorFilter(cm)
                    }
                }

                // 4. Determine page dimensions & margin placement
                val m = margin.px
                val (pageW, pageH) = when (pageSize) {
                    PdfPageSize.A4 -> 842 to 1191
                    PdfPageSize.A3 -> 1191 to 1684
                    PdfPageSize.A5 -> 595 to 842
                    PdfPageSize.LETTER -> 850 to 1100
                    PdfPageSize.LEGAL -> 850 to 1400
                    PdfPageSize.SQUARE -> 1000 to 1000
                    PdfPageSize.FIT_IMAGE -> {
                        val w = (bitmap.width + m * 2).coerceIn(360, 1440)
                        val h = (bitmap.height + m * 2).coerceIn(400, 2560)
                        w to h
                    }
                }

                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val availW = (pageW - m * 2).coerceAtLeast(100)
                val availH = (pageH - m * 2).coerceAtLeast(100)
                val scale = min(availW.toFloat() / bitmap.width.toFloat(), availH.toFloat() / bitmap.height.toFloat())
                val drawW = (bitmap.width * scale).roundToInt()
                val drawH = (bitmap.height * scale).roundToInt()
                val left = m + (availW - drawW) / 2
                val top = m + (availH - drawH) / 2

                val srcRect = Rect(0, 0, bitmap.width, bitmap.height)
                val destRect = Rect(left, top, left + drawW, top + drawH)
                canvas.drawBitmap(bitmap, srcRect, destRect, paint)

                pdfDocument.finishPage(page)
                bitmap.recycle()
            }

            outputPdfFile.parentFile?.mkdirs()
            FileOutputStream(outputPdfFile).use { fos ->
                pdfDocument.writeTo(fos)
            }
            pdfDocument.close()

            MediaScannerConnection.scanFile(
                context,
                arrayOf(outputPdfFile.absolutePath),
                arrayOf("application/pdf"),
                null
            )

            Result.success(outputPdfFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildColorMatrix(filter: ScanFilter, brightness: Float, contrast: Float): ColorMatrix? {
        val hasFilter = filter != ScanFilter.ORIGINAL
        val hasAdjust = brightness != 0f || contrast != 1f
        if (!hasFilter && !hasAdjust) return null

        val cm = ColorMatrix()

        when (filter) {
            ScanFilter.DOCUMENT_BW -> {
                cm.setSaturation(0f)
                val scale = 1.6f
                val translate = -0.3f * 255f
                cm.postConcat(ColorMatrix(floatArrayOf(
                    scale, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            ScanFilter.GRAYSCALE -> {
                cm.setSaturation(0f)
            }
            ScanFilter.MAGIC_COLOR -> {
                cm.setSaturation(1.2f)
                val scale = 1.25f
                val translate = -0.1f * 255f
                cm.postConcat(ColorMatrix(floatArrayOf(
                    scale, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            ScanFilter.VIVID -> {
                cm.setSaturation(1.45f)
                val scale = 1.12f
                val translate = -12f
                cm.postConcat(ColorMatrix(floatArrayOf(
                    scale, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            ScanFilter.WARM_PAPER -> {
                cm.postConcat(ColorMatrix(floatArrayOf(
                    1.08f, 0f, 0f, 0f, 8f,
                    0f, 1.02f, 0f, 0f, 4f,
                    0f, 0f, 0.90f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            ScanFilter.COOL_INK -> {
                cm.postConcat(ColorMatrix(floatArrayOf(
                    0.92f, 0f, 0f, 0f, -4f,
                    0f, 1.02f, 0f, 0f, 2f,
                    0f, 0f, 1.12f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            ScanFilter.SEPIA -> {
                cm.postConcat(ColorMatrix(floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            ScanFilter.ORIGINAL -> Unit
        }

        if (hasAdjust) {
            val c = contrast
            val t = (1f - c) * 128f + brightness
            cm.postConcat(ColorMatrix(floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )))
        }

        return cm
    }
}
