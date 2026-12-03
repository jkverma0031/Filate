package com.chiezy.filemanager.ui.viewer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToInt

internal data class RenderedPptxSlide(
    val index: Int,
    val bitmap: Bitmap,
    val aspectRatio: Float,
    val searchableText: String
)

internal object PptxSlideRenderer {

    private data class TransformRect(
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val chX: Float = 0f,
        val chY: Float = 0f,
        val chW: Float = 0f,
        val chH: Float = 0f
    )

    private data class PlaceholderDefaults(
        val rect: TransformRect?,
        val defaultSizePt: Float,
        val defaultAlign: String,
        val defaultBold: Boolean
    )

    fun renderAllSlides(file: File): List<RenderedPptxSlide> {
        val result = mutableListOf<RenderedPptxSlide>()
        ZipFile(file).use { zip ->
            val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }

            // 1. Slide size
            var slideCx = 12192000f
            var slideCy = 6858000f
            zip.getEntry("ppt/presentation.xml")?.let { entry ->
                runCatching {
                    val doc = dbf.newDocumentBuilder().parse(zip.getInputStream(entry))
                    val sldSz = doc.getElementsByTagNameNS("*", "sldSz").item(0) as? Element
                    if (sldSz != null) {
                        slideCx = sldSz.getAttribute("cx").toFloatOrNull() ?: slideCx
                        slideCy = sldSz.getAttribute("cy").toFloatOrNull() ?: slideCy
                    }
                }
            }
            val aspectRatio = (slideCx / slideCy.coerceAtLeast(1f)).coerceIn(1.1f, 2.2f)
            val targetW = 1440
            val targetH = (targetW / aspectRatio).roundToInt().coerceAtLeast(360)
            val slideWidthPt = (slideCx / 12700f).coerceIn(500f, 1400f)
            val ptToPx = targetW.toFloat() / slideWidthPt

            // 2. Theme colors
            val themeColors = parseThemeColors(zip, dbf)
            val mediaCache = mutableMapOf<String, Bitmap?>()

            val slideEntries = zip.entries().asSequence()
                .filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
                .sortedBy { it.name.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 999 }
                .toList()

            slideEntries.forEachIndexed { idx, slideEntry ->
                val slideName = slideEntry.name.substringAfterLast('/')
                val slideRels = parseRels(zip, dbf, "ppt/slides/_rels/$slideName.rels", "ppt/slides/")

                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(Color.WHITE)

                val searchBuf = StringBuilder()
                val parentTransform = TransformRect(0f, 0f, slideCx, slideCy, 0f, 0f, slideCx, slideCy)
                val layoutPlaceholders = mutableMapOf<String, PlaceholderDefaults>()

                // 3. Render SlideLayout non-placeholder background + collect placeholder boxes
                val layoutPath = slideRels.values.firstOrNull { it.first.endsWith("/slideLayout") }?.second
                if (layoutPath != null) {
                    zip.getEntry(layoutPath)?.let { layoutEntry ->
                        runCatching {
                            val layoutFileName = layoutPath.substringAfterLast('/')
                            val layoutRels = parseRels(zip, dbf, "ppt/slideLayouts/_rels/$layoutFileName.rels", "ppt/slideLayouts/")
                            val layoutDoc = dbf.newDocumentBuilder().parse(zip.getInputStream(layoutEntry))
                            applySlideBackground(layoutDoc.documentElement, canvas, targetW, targetH, themeColors)
                            collectPlaceholders(layoutDoc.documentElement, layoutPlaceholders)
                            val spTree = firstElementByTag(layoutDoc.documentElement, "spTree")
                            if (spTree != null) {
                                renderSpTree(
                                    spTree = spTree,
                                    canvas = canvas,
                                    zip = zip,
                                    relMap = layoutRels,
                                    themeColors = themeColors,
                                    mediaCache = mediaCache,
                                    parent = parentTransform,
                                    targetW = targetW.toFloat(),
                                    targetH = targetH.toFloat(),
                                    slideCx = slideCx,
                                    slideCy = slideCy,
                                    ptToPx = ptToPx,
                                    skipPlaceholders = true,
                                    placeholders = layoutPlaceholders,
                                    searchOut = null
                                )
                            }
                        }
                    }
                }

                // 4. Render Slide content
                runCatching {
                    val slideDoc = dbf.newDocumentBuilder().parse(zip.getInputStream(slideEntry))
                    applySlideBackground(slideDoc.documentElement, canvas, targetW, targetH, themeColors)
                    val spTree = firstElementByTag(slideDoc.documentElement, "spTree")
                    if (spTree != null) {
                        renderSpTree(
                            spTree = spTree,
                            canvas = canvas,
                            zip = zip,
                            relMap = slideRels,
                            themeColors = themeColors,
                            mediaCache = mediaCache,
                            parent = parentTransform,
                            targetW = targetW.toFloat(),
                            targetH = targetH.toFloat(),
                            slideCx = slideCx,
                            slideCy = slideCy,
                            ptToPx = ptToPx,
                            skipPlaceholders = false,
                            placeholders = layoutPlaceholders,
                            searchOut = searchBuf
                        )
                    }
                }

                result.add(
                    RenderedPptxSlide(
                        index = idx + 1,
                        bitmap = bmp,
                        aspectRatio = aspectRatio,
                        searchableText = searchBuf.toString()
                    )
                )
            }
        }
        return result
    }

    private fun renderSpTree(
        spTree: Element,
        canvas: Canvas,
        zip: ZipFile,
        relMap: Map<String, Pair<String, String>>,
        themeColors: Map<String, Int>,
        mediaCache: MutableMap<String, Bitmap?>,
        parent: TransformRect,
        targetW: Float,
        targetH: Float,
        slideCx: Float,
        slideCy: Float,
        ptToPx: Float,
        skipPlaceholders: Boolean,
        placeholders: Map<String, PlaceholderDefaults>,
        searchOut: StringBuilder?
    ) {
        val children = spTree.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            when (node.localName) {
                "grpSp" -> {
                    val grpSpPr = firstDirectChild(node, "grpSpPr")
                    val grpXfrm = grpSpPr?.let { firstDirectChild(it, "xfrm") }
                    val localXfrm = parseXfrm(grpXfrm)
                    if (localXfrm != null) {
                        val mapped = mapRect(localXfrm, parent)
                        val nextParent = TransformRect(
                            x = mapped.x,
                            y = mapped.y,
                            w = mapped.w,
                            h = mapped.h,
                            chX = localXfrm.chX,
                            chY = localXfrm.chY,
                            chW = if (localXfrm.chW > 0f) localXfrm.chW else localXfrm.w,
                            chH = if (localXfrm.chH > 0f) localXfrm.chH else localXfrm.h
                        )
                        renderSpTree(
                            spTree = node,
                            canvas = canvas,
                            zip = zip,
                            relMap = relMap,
                            themeColors = themeColors,
                            mediaCache = mediaCache,
                            parent = nextParent,
                            targetW = targetW,
                            targetH = targetH,
                            slideCx = slideCx,
                            slideCy = slideCy,
                            ptToPx = ptToPx,
                            skipPlaceholders = skipPlaceholders,
                            placeholders = placeholders,
                            searchOut = searchOut
                        )
                    }
                }
                "pic" -> {
                    val nvPicPr = firstDirectChild(node, "nvPicPr")
                    val isPh = nvPicPr?.let { firstElementByTag(it, "ph") != null } == true
                    if (skipPlaceholders && isPh) continue
                    val spPr = firstDirectChild(node, "spPr")
                    val xfrm = spPr?.let { firstDirectChild(it, "xfrm") }
                    val local = parseXfrm(xfrm) ?: continue
                    val mapped = mapRect(local, parent)
                    val dst = toCanvasRect(mapped, slideCx, slideCy, targetW, targetH)
                    if (dst.width() < 2f || dst.height() < 2f) continue

                    val blip = firstElementByTag(node, "blip")
                    val embedId = blip?.let { findEmbedAttr(it) }
                    val mediaPath = embedId?.let { relMap[it]?.second }
                    val bmp = mediaPath?.let { decodeBitmap(zip, it, mediaCache) }
                    if (bmp != null) {
                        val srcRect = computeSrcRect(firstElementByTag(node, "srcRect"), bmp.width, bmp.height)
                        canvas.drawBitmap(bmp, srcRect, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    }
                }
                "sp" -> {
                    val nvSpPr = firstDirectChild(node, "nvSpPr")
                    val phEl = nvSpPr?.let { firstElementByTag(it, "ph") }
                    if (skipPlaceholders && phEl != null) continue

                    val phKey = phEl?.let { phKey(it) }
                    val phDefault = phKey?.let { placeholders[it] }
                    val phType = phEl?.getAttribute("type").orEmpty()

                    val spPr = firstDirectChild(node, "spPr")
                    val xfrm = spPr?.let { firstDirectChild(it, "xfrm") }
                    val local = parseXfrm(xfrm) ?: phDefault?.rect ?: continue
                    val mapped = mapRect(local, parent)
                    val dst = toCanvasRect(mapped, slideCx, slideCy, targetW, targetH)
                    if (dst.width() < 2f || dst.height() < 2f) continue

                    // Shape fill & stroke
                    val prst = spPr?.let { firstDirectChild(it, "prstGeom")?.getAttribute("prst") }
                    val fillColor = spPr?.let { extractFillColor(it, themeColors) }
                    val strokeColor = spPr?.let { firstDirectChild(it, "ln")?.let { ln -> extractFillColor(ln, themeColors) } }
                    val radius = if (prst == "roundRect") (minOf(dst.width(), dst.height()) * 0.12f) else 0f

                    if (fillColor != null) {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = fillColor
                        }
                        if (prst == "ellipse") canvas.drawOval(dst, p)
                        else canvas.drawRoundRect(dst, radius, radius, p)
                    }
                    if (strokeColor != null) {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = (1.2f * ptToPx).coerceIn(1f, 6f)
                            color = strokeColor
                        }
                        if (prst == "ellipse") canvas.drawOval(dst, p)
                        else canvas.drawRoundRect(dst, radius, radius, p)
                    }

                    // Text body
                    val txBody = firstDirectChild(node, "txBody")
                    if (txBody != null) {
                        val defaultPt = when {
                            phType == "title" || phType == "ctrTitle" -> 36f
                            phType == "subTitle" -> 22f
                            phDefault != null -> phDefault.defaultSizePt
                            else -> 16f
                        }
                        val defaultAlign = when {
                            phType == "title" || phType == "ctrTitle" || phType == "subTitle" -> "ctr"
                            phDefault != null -> phDefault.defaultAlign
                            else -> "l"
                        }
                        val defaultBold = phType == "title" || phType == "ctrTitle" || (phDefault?.defaultBold == true)
                        renderTextBody(
                            txBody = txBody,
                            canvas = canvas,
                            dst = dst,
                            themeColors = themeColors,
                            ptToPx = ptToPx,
                            defaultSizePt = defaultPt,
                            defaultAlign = defaultAlign,
                            defaultBold = defaultBold,
                            searchOut = searchOut
                        )
                    }
                }
                "cxnSp" -> {
                    val spPr = firstDirectChild(node, "spPr")
                    val xfrm = spPr?.let { firstDirectChild(it, "xfrm") }
                    val local = parseXfrm(xfrm) ?: continue
                    val mapped = mapRect(local, parent)
                    val dst = toCanvasRect(mapped, slideCx, slideCy, targetW, targetH)
                    val strokeColor = spPr?.let { firstDirectChild(it, "ln")?.let { ln -> extractFillColor(ln, themeColors) } }
                        ?: Color.DKGRAY
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = strokeColor
                        strokeWidth = (1.5f * ptToPx).coerceIn(1.5f, 6f)
                    }
                    canvas.drawLine(dst.left, dst.top, dst.right, dst.bottom, p)
                }
                "graphicFrame" -> {
                    val xfrm = firstDirectChild(node, "xfrm")
                    val local = parseXfrm(xfrm) ?: continue
                    val mapped = mapRect(local, parent)
                    val dst = toCanvasRect(mapped, slideCx, slideCy, targetW, targetH)
                    val tbl = firstElementByTag(node, "tbl")
                    if (tbl != null) {
                        renderTable(tbl, canvas, dst, themeColors, ptToPx, searchOut)
                    }
                }
            }
        }
    }

    private fun renderTextBody(
        txBody: Element,
        canvas: Canvas,
        dst: RectF,
        themeColors: Map<String, Int>,
        ptToPx: Float,
        defaultSizePt: Float,
        defaultAlign: String,
        defaultBold: Boolean,
        searchOut: StringBuilder?
    ) {
        val pad = (4f * ptToPx).coerceIn(2f, 16f)
        val availW = (dst.width() - pad * 2).roundToInt().coerceAtLeast(16)
        val availH = (dst.height() - pad * 2).coerceAtLeast(16f)

        val paragraphs = directChildren(txBody, "p")
        if (paragraphs.isEmpty()) return

        // Build layouts at scale = 1f, then shrink uniformly if content exceeds box height (PowerPoint normAutofit)
        var fitScale = 1.0f
        var builtLayouts: List<Pair<StaticLayout, Float>> = emptyList()
        for (attempt in 0 until 8) {
            val current = mutableListOf<Pair<StaticLayout, Float>>()
            var totalH = 0f
            for (pEl in paragraphs) {
                val pPr = firstDirectChild(pEl, "pPr")
                val algn = pPr?.getAttribute("algn")?.takeIf { it.isNotEmpty() } ?: defaultAlign
                val defRPr = pPr?.let { firstDirectChild(it, "defRPr") }
                val pDefPt = defRPr?.getAttribute("sz")?.toFloatOrNull()?.div(100f) ?: defaultSizePt
                val pDefColor = defRPr?.let { extractFillColor(it, themeColors) } ?: Color.parseColor("#111827")
                val pDefBold = defRPr?.getAttribute("b")?.let { it == "1" } ?: defaultBold
                val hasBullet = pPr?.let {
                    firstDirectChild(it, "buChar") != null || firstDirectChild(it, "buAutoNum") != null
                } == true && pPr?.let { firstDirectChild(it, "buNone") == null } == true

                val ssb = SpannableStringBuilder()
                val pChildren = pEl.childNodes
                var firstRunColor: Int? = null
                var maxPtInPara = pDefPt

                for (j in 0 until pChildren.length) {
                    val c = pChildren.item(j) as? Element ?: continue
                    when (c.localName) {
                        "br" -> ssb.append("\n")
                        "r", "fld" -> {
                            val rPr = firstDirectChild(c, "rPr")
                            val tEl = firstDirectChild(c, "t")
                            val txt = tEl?.textContent ?: ""
                            if (txt.isEmpty()) continue
                            val rPt = rPr?.getAttribute("sz")?.toFloatOrNull()?.div(100f) ?: pDefPt
                            if (rPt > maxPtInPara) maxPtInPara = rPt
                            val rColor = rPr?.let { extractFillColor(it, themeColors) } ?: pDefColor
                            if (firstRunColor == null) firstRunColor = rColor
                            val rBold = rPr?.getAttribute("b")?.let { it == "1" } ?: pDefBold
                            val rItalic = rPr?.getAttribute("i") == "1"

                            val start = ssb.length
                            ssb.append(txt)
                            val end = ssb.length
                            ssb.setSpan(ForegroundColorSpan(rColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            val style = when {
                                rBold && rItalic -> Typeface.BOLD_ITALIC
                                rBold -> Typeface.BOLD
                                rItalic -> Typeface.ITALIC
                                else -> Typeface.NORMAL
                            }
                            if (style != Typeface.NORMAL) {
                                ssb.setSpan(StyleSpan(style), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                        }
                    }
                }

                val plain = ssb.toString().trim()
                if (plain.isEmpty()) continue
                if (attempt == 0) searchOut?.append(plain)?.append('\n')

                if (hasBullet) {
                    ssb.insert(0, "• ")
                    val bColor = firstRunColor ?: pDefColor
                    ssb.setSpan(ForegroundColorSpan(bColor), 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }

                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = (maxPtInPara * ptToPx * fitScale).coerceIn(8f, 96f)
                    color = pDefColor
                }
                val align = when (algn) {
                    "ctr" -> Layout.Alignment.ALIGN_CENTER
                    "r" -> Layout.Alignment.ALIGN_OPPOSITE
                    else -> Layout.Alignment.ALIGN_NORMAL
                }
                val layout = StaticLayout.Builder.obtain(ssb, 0, ssb.length, tp, availW)
                    .setAlignment(align)
                    .setLineSpacing(0f, 1.15f)
                    .setIncludePad(false)
                    .build()
                totalH += layout.height + (3f * ptToPx * fitScale)
                current.add(layout to (3f * ptToPx * fitScale))
            }
            builtLayouts = current
            if (totalH <= availH || fitScale <= 0.52f) break
            fitScale *= (availH / totalH).coerceIn(0.65f, 0.92f)
        }

        if (builtLayouts.isEmpty()) return
        canvas.save()
        canvas.clipRect(dst)
        var y = dst.top + pad
        for ((layout, gap) in builtLayouts) {
            canvas.save()
            canvas.translate(dst.left + pad, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + gap
        }
        canvas.restore()
    }

    private fun renderTable(
        tbl: Element,
        canvas: Canvas,
        dst: RectF,
        themeColors: Map<String, Int>,
        ptToPx: Float,
        searchOut: StringBuilder?
    ) {
        val rows = directChildren(tbl, "tr")
        if (rows.isEmpty()) return
        val rowH = dst.height() / rows.size.toFloat()
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1.5f
        }
        rows.forEachIndexed { rIdx, tr ->
            val cells = directChildren(tr, "tc")
            if (cells.isEmpty()) return@forEachIndexed
            val cellW = dst.width() / cells.size.toFloat()
            cells.forEachIndexed { cIdx, tc ->
                val cellRect = RectF(
                    dst.left + cIdx * cellW,
                    dst.top + rIdx * rowH,
                    dst.left + (cIdx + 1) * cellW,
                    dst.top + (rIdx + 1) * rowH
                )
                val bg = firstDirectChild(tc, "tcPr")?.let { extractFillColor(it, themeColors) }
                    ?: if (rIdx == 0) Color.parseColor("#E2E8F0") else Color.WHITE
                canvas.drawRect(cellRect, Paint().apply { color = bg })
                canvas.drawRect(cellRect, borderPaint)
                firstDirectChild(tc, "txBody")?.let { txBody ->
                    renderTextBody(txBody, canvas, cellRect, themeColors, ptToPx, 12f, "l", rIdx == 0, searchOut)
                }
            }
        }
    }

    private fun applySlideBackground(
        root: Element,
        canvas: Canvas,
        w: Int,
        h: Int,
        themeColors: Map<String, Int>
    ) {
        val bg = firstElementByTag(root, "bg") ?: return
        val bgPr = firstDirectChild(bg, "bgPr") ?: return
        val color = extractFillColor(bgPr, themeColors) ?: return
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { this.color = color })
    }

    private fun collectPlaceholders(root: Element, out: MutableMap<String, PlaceholderDefaults>) {
        val sps = root.getElementsByTagNameNS("*", "sp")
        for (i in 0 until sps.length) {
            val sp = sps.item(i) as? Element ?: continue
            val ph = firstElementByTag(sp, "ph") ?: continue
            val key = phKey(ph)
            val xfrm = firstDirectChild(sp, "spPr")?.let { firstDirectChild(it, "xfrm") }
            val rect = parseXfrm(xfrm)
            val phType = ph.getAttribute("type")
            val defSize = if (phType == "title" || phType == "ctrTitle") 36f else 16f
            val defAlign = if (phType == "title" || phType == "ctrTitle" || phType == "subTitle") "ctr" else "l"
            out[key] = PlaceholderDefaults(rect, defSize, defAlign, phType == "title" || phType == "ctrTitle")
        }
    }

    private fun phKey(ph: Element): String {
        val type = ph.getAttribute("type")
        val idx = ph.getAttribute("idx")
        return if (type.isNotEmpty()) "t:$type" else "i:$idx"
    }

    private fun parseXfrm(xfrm: Element?): TransformRect? {
        if (xfrm == null) return null
        val off = firstDirectChild(xfrm, "off") ?: return null
        val ext = firstDirectChild(xfrm, "ext") ?: return null
        val x = off.getAttribute("x").toFloatOrNull() ?: 0f
        val y = off.getAttribute("y").toFloatOrNull() ?: 0f
        val w = ext.getAttribute("cx").toFloatOrNull() ?: 0f
        val h = ext.getAttribute("cy").toFloatOrNull() ?: 0f
        val chOff = firstDirectChild(xfrm, "chOff")
        val chExt = firstDirectChild(xfrm, "chExt")
        return TransformRect(
            x = x, y = y, w = w, h = h,
            chX = chOff?.getAttribute("x")?.toFloatOrNull() ?: 0f,
            chY = chOff?.getAttribute("y")?.toFloatOrNull() ?: 0f,
            chW = chExt?.getAttribute("cx")?.toFloatOrNull() ?: 0f,
            chH = chExt?.getAttribute("cy")?.toFloatOrNull() ?: 0f
        )
    }

    private fun mapRect(local: TransformRect, parent: TransformRect): TransformRect {
        val cw = if (parent.chW > 0f) parent.chW else parent.w.coerceAtLeast(1f)
        val ch = if (parent.chH > 0f) parent.chH else parent.h.coerceAtLeast(1f)
        val sx = parent.w / cw
        val sy = parent.h / ch
        return TransformRect(
            x = parent.x + (local.x - parent.chX) * sx,
            y = parent.y + (local.y - parent.chY) * sy,
            w = local.w * sx,
            h = local.h * sy
        )
    }

    private fun toCanvasRect(r: TransformRect, slideCx: Float, slideCy: Float, w: Float, h: Float): RectF {
        return RectF(
            (r.x / slideCx) * w,
            (r.y / slideCy) * h,
            ((r.x + r.w) / slideCx) * w,
            ((r.y + r.h) / slideCy) * h
        )
    }

    private fun extractFillColor(el: Element, themeColors: Map<String, Int>): Int? {
        val solidFill = firstDirectChild(el, "solidFill") ?: return null
        val srgb = firstDirectChild(solidFill, "srgbClr")
        if (srgb != null) {
            val hex = srgb.getAttribute("val")
            return runCatching { Color.parseColor("#$hex") }.getOrNull()
        }
        val scheme = firstDirectChild(solidFill, "schemeClr")
        if (scheme != null) {
            return themeColors[scheme.getAttribute("val")]
        }
        return null
    }

    private fun parseThemeColors(zip: ZipFile, dbf: DocumentBuilderFactory): Map<String, Int> {
        val map = mutableMapOf(
            "dk1" to Color.BLACK, "tx1" to Color.BLACK,
            "lt1" to Color.WHITE, "bg1" to Color.WHITE,
            "dk2" to Color.parseColor("#1F2937"), "tx2" to Color.parseColor("#1F2937"),
            "lt2" to Color.parseColor("#F3F4F6"), "bg2" to Color.parseColor("#F3F4F6")
        )
        val entry = zip.getEntry("ppt/theme/theme1.xml") ?: return map
        runCatching {
            val doc = dbf.newDocumentBuilder().parse(zip.getInputStream(entry))
            val clrScheme = firstElementByTag(doc.documentElement, "clrScheme") ?: return map
            val slots = clrScheme.childNodes
            for (i in 0 until slots.length) {
                val slot = slots.item(i) as? Element ?: continue
                val srgb = firstDirectChild(slot, "srgbClr")?.getAttribute("val")
                val sys = firstDirectChild(slot, "sysClr")?.getAttribute("lastClr")
                val hex = srgb ?: sys
                if (!hex.isNullOrEmpty()) {
                    runCatching { Color.parseColor("#$hex") }.getOrNull()?.let { map[slot.localName] = it }
                }
            }
            map["dk1"]?.let { map["tx1"] = it }
            map["lt1"]?.let { map["bg1"] = it }
            map["dk2"]?.let { map["tx2"] = it }
            map["lt2"]?.let { map["bg2"] = it }
        }
        return map
    }

    private fun parseRels(
        zip: ZipFile,
        dbf: DocumentBuilderFactory,
        relsPath: String,
        baseDir: String
    ): Map<String, Pair<String, String>> {
        val map = mutableMapOf<String, Pair<String, String>>()
        val entry = zip.getEntry(relsPath) ?: return map
        runCatching {
            val doc = dbf.newDocumentBuilder().parse(zip.getInputStream(entry))
            val nodes = doc.getElementsByTagName("Relationship")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val id = el.getAttribute("Id")
                val type = el.getAttribute("Type")
                val target = el.getAttribute("Target")
                if (id.isNotEmpty() && target.isNotEmpty()) {
                    val clean = target.trimStart('/')
                    val resolved = when {
                        clean.startsWith("ppt/") -> clean
                        clean.startsWith("../") -> "ppt/" + clean.removePrefix("../")
                        else -> "$baseDir$clean"
                    }
                    map[id] = type to resolved
                }
            }
        }
        return map
    }

    private fun decodeBitmap(zip: ZipFile, path: String, cache: MutableMap<String, Bitmap?>): Bitmap? {
        return cache.getOrPut(path) {
            val entry = zip.getEntry(path) ?: return@getOrPut null
            runCatching {
                val bytes = zip.getInputStream(entry).readBytes()
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                var sample = 1
                while (opts.outWidth / sample > 1440 || opts.outHeight / sample > 1440) sample *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()
        }
    }

    private fun computeSrcRect(srcRectEl: Element?, w: Int, h: Int): Rect? {
        if (srcRectEl == null) return null
        val l = (srcRectEl.getAttribute("l").toFloatOrNull() ?: 0f) / 100000f
        val t = (srcRectEl.getAttribute("t").toFloatOrNull() ?: 0f) / 100000f
        val r = (srcRectEl.getAttribute("r").toFloatOrNull() ?: 0f) / 100000f
        val b = (srcRectEl.getAttribute("b").toFloatOrNull() ?: 0f) / 100000f
        if (l == 0f && t == 0f && r == 0f && b == 0f) return null
        return Rect(
            (w * l).roundToInt().coerceIn(0, w - 1),
            (h * t).roundToInt().coerceIn(0, h - 1),
            (w * (1f - r)).roundToInt().coerceIn(1, w),
            (h * (1f - b)).roundToInt().coerceIn(1, h)
        )
    }

    private fun findEmbedAttr(el: Element): String? {
        val attrs = el.attributes
        for (i in 0 until attrs.length) {
            val a = attrs.item(i)
            if (a.localName == "embed" || a.nodeName.endsWith(":embed")) return a.nodeValue
        }
        return null
    }

    private fun firstDirectChild(parent: Element, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            if (node.localName == localName) return node
        }
        return null
    }

    private fun directChildren(parent: Element, localName: String): List<Element> {
        val out = mutableListOf<Element>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            if (node.localName == localName) out.add(node)
        }
        return out
    }

    private fun firstElementByTag(root: Element, localName: String): Element? {
        return root.getElementsByTagNameNS("*", localName).item(0) as? Element
    }
}
