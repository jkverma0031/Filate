package com.chiezy.filemanager.ui.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.ExifInterface
import android.media.MediaScannerConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class ImageFilterPreset(val displayName: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM_FILM("Warm Film"),
    NOIR("Noir"),
    GOLDEN_HOUR("Golden"),
    ARCTIC("Arctic"),
    MATTE("Matte"),
    CYBER("Cyber"),
    SEPIA_LUXE("Sepia"),
    CRISP("Crisp"),
    MOODY_DARK("Moody"),
    PASTEL("Pastel"),
    DRAMATIC("Dramatic"),
    RETRO_90S("Retro 90s")
}

enum class BrushStyle(val label: String) {
    PEN("Pen"),
    MARKER("Marker"),
    NEON("Neon"),
    PIXELATE("Blur"),
    ARROW("Arrow"),
    RECT("Box"),
    CIRCLE("Circle")
}

enum class EditorTextFont(val label: String) {
    MODERN("Modern"),
    EDITORIAL("Editorial"),
    TECH("Tech"),
    ELEGANT("Clean"),
    ITALIC("Italic"),
    POSTER("Poster")
}

enum class EditorTextAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

data class TextOverlay(
    val id: Long,
    val text: String,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val color: Color = Color(0xFF111111),
    val fillColor: Color? = null,
    val borderColor: Color? = null,
    val hasShadow: Boolean = true,
    val align: EditorTextAlign = EditorTextAlign.CENTER,
    val font: EditorTextFont = EditorTextFont.MODERN
)

enum class CropAspectRatio(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    STORY_9_16("9:16", 9f / 16f),
    CLASSIC_4_3("4:3", 4f / 3f),
    PHOTO_3_2("3:2", 3f / 2f)
}

data class DrawStroke(
    val points: List<Offset>, // Normalized 0f..1f in image space
    val color: Color,
    val strokeWidthFraction: Float, // Fraction of min(width, height)
    val style: BrushStyle = BrushStyle.PEN
)

data class ImageEditState(
    val brightness: Float = 0f,     // -1f..1f
    val contrast: Float = 0f,       // -1f..1f
    val highlights: Float = 0f,     // -1f..1f
    val shadows: Float = 0f,        // -1f..1f
    val saturation: Float = 0f,     // -1f..1f
    val vibrance: Float = 0f,       // -1f..1f
    val warmth: Float = 0f,         // -1f..1f
    val tint: Float = 0f,           // -1f..1f
    val sharpness: Float = 0f,      // 0f..1f
    val fade: Float = 0f,           // 0f..1f
    val vignette: Float = 0f,       // 0f..1f
    val preset: ImageFilterPreset = ImageFilterPreset.ORIGINAL,
    val presetIntensity: Float = 1f,
    val rotationQuarterTurns: Int = 0,
    val straightenDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val cropAspect: CropAspectRatio = CropAspectRatio.FREE,
    val strokes: List<DrawStroke> = emptyList(),
    val textOverlays: List<TextOverlay> = emptyList(),
    val framePaddingFraction: Float = 0f,
    val frameColor: Color = Color.White,
    val cornerRadiusFraction: Float = 0f
) {
    val hasChanges: Boolean
        get() = brightness != 0f || contrast != 0f || highlights != 0f || shadows != 0f ||
            saturation != 0f || vibrance != 0f || warmth != 0f || tint != 0f ||
            sharpness > 0.01f || fade != 0f || vignette != 0f ||
            preset != ImageFilterPreset.ORIGINAL ||
            rotationQuarterTurns % 4 != 0 || straightenDegrees != 0f ||
            flipHorizontal || flipVertical ||
            cropLeft > 0.002f || cropTop > 0.002f || cropRight < 0.998f || cropBottom < 0.998f ||
            strokes.isNotEmpty() || textOverlays.isNotEmpty() ||
            framePaddingFraction > 0.001f || cornerRadiusFraction > 0.001f
}

object ImageEditEngine {

    /**
     * Computes the minimum zoom scale needed so straightening by [degrees] never reveals
     * empty black triangle corners inside a [width] x [height] frame.
     */
    fun computeStraightenFillScale(width: Float, height: Float, degrees: Float): Float {
        if (abs(degrees) < 0.05f || width <= 0f || height <= 0f) return 1f
        val rad = abs(degrees) * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val scaleW = (width * cosA + height * sinA) / width
        val scaleH = (width * sinA + height * cosA) / height
        return max(scaleW, scaleH).coerceIn(1f, 2.2f)
    }

    fun buildAndroidColorMatrix(state: ImageEditState): ColorMatrix {
        val result = ColorMatrix()

        // 1. Preset matrix blended by presetIntensity
        val presetRaw = presetMatrixArray(state.preset)
        if (state.preset != ImageFilterPreset.ORIGINAL && state.presetIntensity > 0f) {
            val blended = FloatArray(20)
            val identity = floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            val t = state.presetIntensity.coerceIn(0f, 1f)
            for (i in 0 until 20) {
                blended[i] = identity[i] + (presetRaw[i] - identity[i]) * t
            }
            result.postConcat(ColorMatrix(blended))
        }

        // 2. Saturation + Vibrance
        val combinedSat = (1f + state.saturation + state.vibrance * 0.55f).coerceIn(0f, 2.2f)
        if (abs(combinedSat - 1f) > 0.001f) {
            val satMatrix = ColorMatrix()
            satMatrix.setSaturation(combinedSat)
            result.postConcat(satMatrix)
        }

        // 3. Contrast + Highlights + Shadows + Brightness + Fade
        val highlightGain = state.highlights * 0.14f
        val shadowLift = state.shadows * 34f
        val contrastScale = (1f + state.contrast * 0.7f + highlightGain - state.shadows * 0.12f).coerceIn(0.3f, 2.0f)
        val contrastTranslate = (-0.5f * contrastScale + 0.5f) * 255f
        val brightOffset = state.brightness * 88f + state.highlights * 14f + shadowLift
        val fadeLift = state.fade * 38f
        val fadeScale = 1f - state.fade * 0.16f

        val finalScale = contrastScale * fadeScale
        val finalTranslate = contrastTranslate * fadeScale + brightOffset + fadeLift

        // 4. Warmth & Tint channel multipliers
        val rScale = (1f + state.warmth * 0.22f + state.tint * 0.08f).coerceIn(0.6f, 1.4f)
        val gScale = (1f - state.tint * 0.16f).coerceIn(0.6f, 1.4f)
        val bScale = (1f - state.warmth * 0.22f + state.tint * 0.08f).coerceIn(0.6f, 1.4f)

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                finalScale * rScale, 0f, 0f, 0f, finalTranslate,
                0f, finalScale * gScale, 0f, 0f, finalTranslate,
                0f, 0f, finalScale * bScale, 0f, finalTranslate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(toneMatrix)
        return result
    }

    private fun presetMatrixArray(preset: ImageFilterPreset): FloatArray = when (preset) {
        ImageFilterPreset.ORIGINAL -> floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.VIVID -> floatArrayOf(1.22f, -0.06f, -0.06f, 0f, 6f, -0.06f, 1.22f, -0.06f, 0f, 6f, -0.06f, -0.06f, 1.24f, 0f, 6f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.WARM_FILM -> floatArrayOf(1.14f, 0.04f, -0.02f, 0f, 12f, 0.02f, 1.05f, -0.02f, 0f, 6f, -0.04f, -0.02f, 0.88f, 0f, -4f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.NOIR -> floatArrayOf(0.34f, 0.58f, 0.18f, 0f, -14f, 0.34f, 0.58f, 0.18f, 0f, -14f, 0.34f, 0.58f, 0.18f, 0f, -14f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.GOLDEN_HOUR -> floatArrayOf(1.22f, 0.08f, -0.05f, 0f, 14f, 0.04f, 1.06f, -0.04f, 0f, 4f, -0.06f, -0.04f, 0.80f, 0f, -8f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.ARCTIC -> floatArrayOf(0.88f, 0.02f, 0.08f, 0f, -4f, 0.02f, 1.02f, 0.08f, 0f, 4f, 0.04f, 0.08f, 1.20f, 0f, 12f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.MATTE -> floatArrayOf(0.90f, 0.02f, 0.02f, 0f, 22f, 0.02f, 0.90f, 0.02f, 0f, 22f, 0.02f, 0.02f, 0.88f, 0f, 24f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.CYBER -> floatArrayOf(1.10f, -0.08f, 0.18f, 0f, -4f, -0.05f, 1.05f, 0.12f, 0f, 2f, 0.12f, 0.14f, 1.28f, 0f, 8f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.SEPIA_LUXE -> floatArrayOf(0.44f, 0.72f, 0.18f, 0f, 10f, 0.34f, 0.62f, 0.14f, 0f, 4f, 0.22f, 0.44f, 0.12f, 0f, -6f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.CRISP -> floatArrayOf(1.18f, -0.05f, -0.05f, 0f, -6f, -0.05f, 1.18f, -0.05f, 0f, -6f, -0.05f, -0.05f, 1.18f, 0f, -6f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.MOODY_DARK -> floatArrayOf(0.85f, 0.04f, 0.04f, 0f, -18f, 0.02f, 0.86f, 0.04f, 0f, -16f, 0.04f, 0.06f, 0.94f, 0f, -10f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.PASTEL -> floatArrayOf(0.94f, 0.06f, 0.06f, 0f, 24f, 0.06f, 0.94f, 0.06f, 0f, 22f, 0.06f, 0.06f, 0.98f, 0f, 26f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.DRAMATIC -> floatArrayOf(1.35f, -0.10f, -0.10f, 0f, -18f, -0.10f, 1.32f, -0.10f, 0f, -18f, -0.10f, -0.10f, 1.35f, 0f, -16f, 0f, 0f, 0f, 1f, 0f)
        ImageFilterPreset.RETRO_90S -> floatArrayOf(1.08f, 0.06f, -0.04f, 0f, 12f, 0.02f, 1.02f, 0.02f, 0f, 8f, -0.02f, 0.08f, 0.86f, 0f, 10f, 0f, 0f, 0f, 1f, 0f)
    }

    suspend fun loadOrientedBitmap(filePath: String, maxDimension: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (filePath.isBlank() || filePath.startsWith("blank:")) {
            val parts = filePath.removePrefix("blank:").split(":")
            val rawW = parts.getOrNull(0)?.toIntOrNull() ?: 1080
            val rawH = parts.getOrNull(1)?.toIntOrNull() ?: 1080
            val hex = parts.getOrNull(2) ?: "#FFFFFF"
            val scale = min(1f, maxDimension.toFloat() / max(rawW, rawH).coerceAtLeast(1))
            val w = (rawW * scale).toInt().coerceAtLeast(1)
            val h = (rawH * scale).toInt().coerceAtLeast(1)
            val bgColor = runCatching { android.graphics.Color.parseColor(hex) }.getOrDefault(android.graphics.Color.WHITE)
            return@withContext Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(bgColor) }
        }
        val file = File(filePath)
        if (!file.exists()) return@withContext null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

        var sampleSize = 1
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        while (maxSide / sampleSize > maxDimension) sampleSize *= 2

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(filePath, decodeOpts) ?: return@withContext null

        val orientation = try {
            ExifInterface(filePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val exifMatrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> exifMatrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> exifMatrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> exifMatrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> exifMatrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> exifMatrix.postScale(1f, -1f)
        }

        if (exifMatrix.isIdentity) decoded else {
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, exifMatrix, true)
            if (rotated != decoded) decoded.recycle()
            rotated
        }
    }

    suspend fun saveEditedImage(
        context: Context,
        sourcePath: String,
        state: ImageEditState,
        overwriteOriginal: Boolean,
        customOutputDir: File? = null,
        customFileName: String? = null,
        forcePng: Boolean? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceBitmap = loadOrientedBitmap(sourcePath, maxDimension = 4096)
                ?: error("Unable to decode image")

            // 1. Apply 90° quarter turns & flips first
            val quarterTurns = ((state.rotationQuarterTurns % 4) + 4) % 4
            val baseMatrix = Matrix().apply {
                if (state.flipHorizontal || state.flipVertical) {
                    postScale(if (state.flipHorizontal) -1f else 1f, if (state.flipVertical) -1f else 1f)
                }
                if (quarterTurns != 0) postRotate(quarterTurns * 90f)
            }
            val oriented = if (baseMatrix.isIdentity) sourceBitmap else {
                Bitmap.createBitmap(sourceBitmap, 0, 0, sourceBitmap.width, sourceBitmap.height, baseMatrix, true)
                    .also { if (it != sourceBitmap) sourceBitmap.recycle() }
            }

            // 2. Apply Straighten with corner-safe auto-zoom so no black triangles ever appear
            val transformed = if (abs(state.straightenDegrees) > 0.05f) {
                val w = oriented.width.toFloat()
                val h = oriented.height.toFloat()
                val fillScale = computeStraightenFillScale(w, h, state.straightenDegrees)
                val outBmp = Bitmap.createBitmap(oriented.width, oriented.height, Bitmap.Config.ARGB_8888)
                val c = Canvas(outBmp)
                val m = Matrix().apply {
                    postTranslate(-w / 2f, -h / 2f)
                    postRotate(state.straightenDegrees)
                    postScale(fillScale, fillScale)
                    postTranslate(w / 2f, h / 2f)
                }
                c.drawBitmap(oriented, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                oriented.recycle()
                outBmp
            } else {
                oriented
            }

            // 3. Apply normalized crop
            val cropX = (state.cropLeft.coerceIn(0f, 0.98f) * transformed.width).toInt()
            val cropY = (state.cropTop.coerceIn(0f, 0.98f) * transformed.height).toInt()
            val cropW = ((state.cropRight - state.cropLeft).coerceIn(0.02f, 1f) * transformed.width).toInt()
                .coerceAtMost(transformed.width - cropX)
            val cropH = ((state.cropBottom - state.cropTop).coerceIn(0.02f, 1f) * transformed.height).toInt()
                .coerceAtMost(transformed.height - cropY)

            val outputBitmap = Bitmap.createBitmap(cropW.coerceAtLeast(1), cropH.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outputBitmap)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(buildAndroidColorMatrix(state))
            }
            val srcRect = Rect(cropX, cropY, cropX + cropW, cropY + cropH)
            val dstRect = RectF(0f, 0f, outputBitmap.width.toFloat(), outputBitmap.height.toFloat())
            canvas.drawBitmap(transformed, srcRect, dstRect, paint)

            // 4. Optional Unsharp-Mask Sharpness pass
            if (state.sharpness > 0.02f) {
                applyUnsharpMask(outputBitmap, state.sharpness)
            }

            // 5. Vignette
            if (state.vignette > 0.01f) {
                val cx = outputBitmap.width / 2f
                val cy = outputBitmap.height / 2f
                val radius = max(cx, cy) * 1.15f
                val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, radius,
                        intArrayOf(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.argb((state.vignette * 195).toInt().coerceIn(0, 220), 0, 0, 0)
                        ),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(dstRect, vignettePaint)
            }

            // 6. Markup Strokes, Shapes & Privacy Mosaic Pixelation
            if (state.strokes.isNotEmpty()) {
                val minDim = min(transformed.width, transformed.height).toFloat()
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                state.strokes.forEach { stroke ->
                    if (stroke.points.size >= 2) {
                        val baseWidth = (stroke.strokeWidthFraction * minDim).coerceAtLeast(3f)
                        val first = stroke.points.first()
                        val last = stroke.points.last()
                        val sx = first.x * transformed.width - cropX
                        val sy = first.y * transformed.height - cropY
                        val ex = last.x * transformed.width - cropX
                        val ey = last.y * transformed.height - cropY

                        when (stroke.style) {
                            BrushStyle.PIXELATE -> {
                                // Mosaic censor blocks along stroke path
                                val blockSize = (baseWidth * 1.35f).toInt().coerceAtLeast(12)
                                val blockPaint = Paint()
                                stroke.points.forEach { pt ->
                                    val px = (pt.x * transformed.width - cropX).toInt()
                                    val py = (pt.y * transformed.height - cropY).toInt()
                                    val half = (baseWidth * 1.6f).toInt()
                                    var bx = ((px - half) / blockSize) * blockSize
                                    while (bx <= px + half) {
                                        var by = ((py - half) / blockSize) * blockSize
                                        while (by <= py + half) {
                                            val sampleX = (bx + blockSize / 2).coerceIn(0, outputBitmap.width - 1)
                                            val sampleY = (by + blockSize / 2).coerceIn(0, outputBitmap.height - 1)
                                            blockPaint.color = outputBitmap.getPixel(sampleX, sampleY)
                                            canvas.drawRect(
                                                bx.toFloat(),
                                                by.toFloat(),
                                                (bx + blockSize).toFloat(),
                                                (by + blockSize).toFloat(),
                                                blockPaint
                                            )
                                            by += blockSize
                                        }
                                        bx += blockSize
                                    }
                                }
                            }

                            BrushStyle.ARROW -> {
                                strokePaint.color = stroke.color.toArgb()
                                strokePaint.strokeWidth = baseWidth
                                canvas.drawLine(sx, sy, ex, ey, strokePaint)
                                val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                                val headLen = baseWidth * 3.4f
                                val a1 = angle - Math.PI / 6.0
                                val a2 = angle + Math.PI / 6.0
                                canvas.drawLine(ex, ey, (ex - headLen * cos(a1)).toFloat(), (ey - headLen * sin(a1)).toFloat(), strokePaint)
                                canvas.drawLine(ex, ey, (ex - headLen * cos(a2)).toFloat(), (ey - headLen * sin(a2)).toFloat(), strokePaint)
                            }

                            BrushStyle.RECT -> {
                                strokePaint.color = stroke.color.toArgb()
                                strokePaint.strokeWidth = baseWidth
                                val r = RectF(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey))
                                canvas.drawRoundRect(r, baseWidth * 1.2f, baseWidth * 1.2f, strokePaint)
                            }

                            BrushStyle.CIRCLE -> {
                                strokePaint.color = stroke.color.toArgb()
                                strokePaint.strokeWidth = baseWidth
                                val r = RectF(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey))
                                canvas.drawOval(r, strokePaint)
                            }

                            BrushStyle.PEN, BrushStyle.MARKER, BrushStyle.NEON -> {
                                val path = buildSmoothPath(stroke.points, transformed.width.toFloat(), transformed.height.toFloat(), cropX.toFloat(), cropY.toFloat())
                                when (stroke.style) {
                                    BrushStyle.PEN -> {
                                        strokePaint.color = stroke.color.toArgb()
                                        strokePaint.strokeWidth = baseWidth
                                        canvas.drawPath(path, strokePaint)
                                    }
                                    BrushStyle.MARKER -> {
                                        strokePaint.color = stroke.color.copy(alpha = 0.42f).toArgb()
                                        strokePaint.strokeWidth = baseWidth * 2.2f
                                        canvas.drawPath(path, strokePaint)
                                    }
                                    BrushStyle.NEON -> {
                                        strokePaint.color = stroke.color.copy(alpha = 0.38f).toArgb()
                                        strokePaint.strokeWidth = baseWidth * 2.6f
                                        canvas.drawPath(path, strokePaint)
                                        strokePaint.color = android.graphics.Color.WHITE
                                        strokePaint.strokeWidth = (baseWidth * 0.75f).coerceAtLeast(2f)
                                        canvas.drawPath(path, strokePaint)
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }

            // 7. Text Overlays (with Rotation, Shadow & Alignment)
            if (state.textOverlays.isNotEmpty()) {
                val minOutDim = min(outputBitmap.width, outputBitmap.height).toFloat()
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

                state.textOverlays.forEach { overlay ->
                    if (overlay.text.isNotBlank()) {
                        textPaint.typeface = when (overlay.font) {
                            EditorTextFont.MODERN -> android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                            EditorTextFont.EDITORIAL -> android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
                            EditorTextFont.TECH -> android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
                            EditorTextFont.ELEGANT -> android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.NORMAL)
                            EditorTextFont.ITALIC -> android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD_ITALIC)
                            EditorTextFont.POSTER -> android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                        }
                        textPaint.letterSpacing = if (overlay.font == EditorTextFont.POSTER) 0.14f else 0f
                        textPaint.textSize = (minOutDim * 0.065f * overlay.scale).coerceAtLeast(18f)
                        textPaint.color = overlay.color.toArgb()
                        textPaint.textAlign = when (overlay.align) {
                            EditorTextAlign.LEFT -> Paint.Align.LEFT
                            EditorTextAlign.CENTER -> Paint.Align.CENTER
                            EditorTextAlign.RIGHT -> Paint.Align.RIGHT
                        }
                        if (overlay.hasShadow && overlay.fillColor == null) {
                            textPaint.setShadowLayer(textPaint.textSize * 0.14f, 0f, textPaint.textSize * 0.06f, android.graphics.Color.argb(170, 0, 0, 0))
                        } else {
                            textPaint.clearShadowLayer()
                        }

                        val renderedText = if (overlay.font == EditorTextFont.POSTER) overlay.text.uppercase() else overlay.text
                        val lines = renderedText.split("\n")
                        val tx = overlay.xFraction * transformed.width - cropX
                        val ty = overlay.yFraction * transformed.height - cropY
                        val fm = textPaint.fontMetrics
                        val lineH = fm.descent - fm.ascent
                        val totalH = lineH * lines.size
                        val maxLineW = lines.maxOf { textPaint.measureText(it) }

                        canvas.save()
                        if (abs(overlay.rotationDegrees) > 0.1f) {
                            canvas.rotate(overlay.rotationDegrees, tx, ty)
                        }

                        val padX = textPaint.textSize * 0.45f
                        val padY = textPaint.textSize * 0.28f
                        val boxRect = RectF(
                            tx - maxLineW / 2f - padX,
                            ty - totalH / 2f - padY,
                            tx + maxLineW / 2f + padX,
                            ty + totalH / 2f + padY
                        )
                        val radius = textPaint.textSize * 0.36f
                        overlay.fillColor?.let { fill ->
                            bgPaint.color = fill.toArgb()
                            canvas.drawRoundRect(boxRect, radius, radius, bgPaint)
                        }
                        overlay.borderColor?.let { border ->
                            borderPaint.color = border.toArgb()
                            borderPaint.strokeWidth = (textPaint.textSize * 0.09f).coerceAtLeast(2f)
                            canvas.drawRoundRect(boxRect, radius, radius, borderPaint)
                        }

                        val drawX = when (overlay.align) {
                            EditorTextAlign.LEFT -> tx - maxLineW / 2f
                            EditorTextAlign.CENTER -> tx
                            EditorTextAlign.RIGHT -> tx + maxLineW / 2f
                        }
                        lines.forEachIndexed { idx, line ->
                            val lineCenterY = ty - totalH / 2f + lineH * (idx + 0.5f)
                            val baselineY = lineCenterY - (fm.ascent + fm.descent) / 2f
                            canvas.drawText(line, drawX, baselineY, textPaint)
                        }
                        canvas.restore()
                    }
                }
            }

            if (transformed != outputBitmap) transformed.recycle()

            // 8. Frame / Border & Rounded Corners
            val finalBitmap = if (state.framePaddingFraction > 0.001f || state.cornerRadiusFraction > 0.001f) {
                val minOutDim = min(outputBitmap.width, outputBitmap.height).toFloat()
                val padPx = (state.framePaddingFraction * minOutDim).toInt()
                val framedW = outputBitmap.width + padPx * 2
                val framedH = outputBitmap.height + padPx * 2
                val framed = Bitmap.createBitmap(framedW, framedH, Bitmap.Config.ARGB_8888)
                val fCanvas = Canvas(framed)
                fCanvas.drawColor(state.frameColor.toArgb())

                val innerRect = RectF(
                    padPx.toFloat(),
                    padPx.toFloat(),
                    (padPx + outputBitmap.width).toFloat(),
                    (padPx + outputBitmap.height).toFloat()
                )
                val cornerPx = state.cornerRadiusFraction * minOutDim * 0.25f
                if (cornerPx > 1f) {
                    val clipPath = Path().apply { addRoundRect(innerRect, cornerPx, cornerPx, Path.Direction.CW) }
                    fCanvas.save()
                    fCanvas.clipPath(clipPath)
                    fCanvas.drawBitmap(outputBitmap, padPx.toFloat(), padPx.toFloat(), null)
                    fCanvas.restore()
                } else {
                    fCanvas.drawBitmap(outputBitmap, padPx.toFloat(), padPx.toFloat(), null)
                }
                outputBitmap.recycle()
                framed
            } else {
                outputBitmap
            }

            // 9. Write Output File
            val isBlankInput = sourcePath.isBlank() || sourcePath.startsWith("blank:")
            val sourceFile = if (isBlankInput) File("canvas.png") else File(sourcePath)
            val ext = sourceFile.extension.lowercase()
            val isPng = forcePng ?: (ext == "png" || isBlankInput)
            val outFile = if (overwriteOriginal && !isBlankInput) {
                sourceFile
            } else {
                val parentDir = customOutputDir?.apply { if (!exists()) mkdirs() }
                    ?: (if (!isBlankInput) {
                        sourceFile.parentFile?.takeIf { !it.absolutePath.startsWith(context.cacheDir.absolutePath) }
                    } else null)
                    ?: android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_PICTURES
                    ).apply { if (!exists()) mkdirs() }
                val rawBase = customFileName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: if (isBlankInput) "Filate_Canvas_${System.currentTimeMillis() % 100000}"
                    else "${sourceFile.nameWithoutExtension.removeSuffix("_edited")}_edited_${System.currentTimeMillis() % 100000}"
                val cleanBase = rawBase.removeSuffix(".jpg").removeSuffix(".jpeg").removeSuffix(".png")
                val outExt = if (isPng) "png" else "jpg"
                File(parentDir, "$cleanBase.$outExt")
            }

            FileOutputStream(outFile).use { fos ->
                val format = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                val quality = if (isPng) 100 else 95
                finalBitmap.compress(format, quality, fos)
            }
            finalBitmap.recycle()

            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), null, null)
            outFile
        }
    }

    private fun buildSmoothPath(
        points: List<Offset>,
        w: Float,
        h: Float,
        cropX: Float,
        cropY: Float
    ): Path {
        val path = Path()
        val first = points.first()
        path.moveTo(first.x * w - cropX, first.y * h - cropY)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val px = prev.x * w - cropX
            val py = prev.y * h - cropY
            val cxPt = curr.x * w - cropX
            val cyPt = curr.y * h - cropY
            path.quadTo(px, py, (px + cxPt) / 2f, (py + cyPt) / 2f)
        }
        val last = points.last()
        path.lineTo(last.x * w - cropX, last.y * h - cropY)
        return path
    }

    private fun applyUnsharpMask(bitmap: Bitmap, amount: Float) {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 3 || h < 3) return
        val blurred = Bitmap.createScaledBitmap(
            Bitmap.createScaledBitmap(bitmap, (w / 2).coerceAtLeast(1), (h / 2).coerceAtLeast(1), true),
            w, h, true
        )
        val origPixels = IntArray(w * h)
        val blurPixels = IntArray(w * h)
        bitmap.getPixels(origPixels, 0, w, 0, 0, w, h)
        blurred.getPixels(blurPixels, 0, w, 0, 0, w, h)
        blurred.recycle()

        val gain = amount * 1.1f
        for (i in origPixels.indices) {
            val o = origPixels[i]
            val b = blurPixels[i]
            val a = (o ushr 24) and 0xFF
            val r = (((o ushr 16) and 0xFF) + (((o ushr 16) and 0xFF) - ((b ushr 16) and 0xFF)) * gain).toInt().coerceIn(0, 255)
            val g = (((o ushr 8) and 0xFF) + (((o ushr 8) and 0xFF) - ((b ushr 8) and 0xFF)) * gain).toInt().coerceIn(0, 255)
            val bl = ((o and 0xFF) + ((o and 0xFF) - (b and 0xFF)) * gain).toInt().coerceIn(0, 255)
            origPixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or bl
        }
        bitmap.setPixels(origPixels, 0, w, 0, 0, w, h)
    }
}
