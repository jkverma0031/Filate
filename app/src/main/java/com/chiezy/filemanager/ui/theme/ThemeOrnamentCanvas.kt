package com.chiezy.filemanager.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.data.model.DesignerTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders a bespoke, theme-tailored vector background frame and halo around category/file icons,
 * giving each theme a distinct, recognizable identity.
 */
@Composable
fun ThemedIconBadgeFrame(
    theme: DesignerTheme,
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (theme == DesignerTheme.CLASSIC) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(11.dp))
                .background(accentColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
        return
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val radius = minOf(w, h) / 2f

            // Ambient theme aura glow
            drawCircle(
                brush = Brush.radialGradient(
                    0f to accentColor.copy(alpha = 0.38f),
                    0.65f to accentColor.copy(alpha = 0.12f),
                    1f to Color.Transparent,
                    center = Offset(cx, cy),
                    radius = radius * 1.35f
                ),
                radius = radius * 1.35f,
                center = Offset(cx, cy)
            )

            when (theme) {
                DesignerTheme.CHAMPAGNE_SILK -> {
                    // Cat Paw & Whiskers Badge Frame
                    drawCircle(accentColor.copy(alpha = 0.22f), radius = radius * 0.95f, center = Offset(cx, cy))
                    drawCircle(accentColor.copy(alpha = 0.65f), radius = radius * 0.95f, center = Offset(cx, cy), style = Stroke(1.4.dp.toPx()))
                    drawCircle(accentColor.copy(alpha = 0.45f), radius = radius * 0.22f, center = Offset(cx, cy + radius * 0.52f))
                    val toes = listOf(
                        Offset(cx - radius * 0.24f, cy + radius * 0.26f),
                        Offset(cx - radius * 0.08f, cy + radius * 0.18f),
                        Offset(cx + radius * 0.08f, cy + radius * 0.18f),
                        Offset(cx + radius * 0.24f, cy + radius * 0.26f)
                    )
                    toes.forEach { t ->
                        drawCircle(accentColor.copy(alpha = 0.45f), radius = radius * 0.075f, center = t)
                    }
                }
                DesignerTheme.CYBER_HOLO, DesignerTheme.CYBERPUNK_NEON -> {
                    // 8-Bit Pixelated / Neon HUD Frame
                    val px = 2.5.dp.toPx()
                    drawRect(accentColor.copy(alpha = 0.20f))
                    drawRect(accentColor.copy(alpha = 0.75f), style = Stroke(1.5.dp.toPx()))
                    val cyan = Color(0xFF00F0FF)
                    val magenta = Color(0xFFFF007F)
                    drawRect(magenta, topLeft = Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(px * 2f, px * 2f))
                    drawRect(cyan, topLeft = Offset(w - px * 2f, 0f), size = androidx.compose.ui.geometry.Size(px * 2f, px * 2f))
                    drawRect(cyan, topLeft = Offset(0f, h - px * 2f), size = androidx.compose.ui.geometry.Size(px * 2f, px * 2f))
                    drawRect(magenta, topLeft = Offset(w - px * 2f, h - px * 2f), size = androidx.compose.ui.geometry.Size(px * 2f, px * 2f))
                }
                DesignerTheme.OBSIDIAN_GOLD -> {
                    // Luxury Horology Gold Bezel with 4 Corner Rivets
                    drawCircle(accentColor.copy(alpha = 0.25f), radius = radius * 0.96f, center = Offset(cx, cy))
                    drawCircle(accentColor.copy(alpha = 0.85f), radius = radius * 0.96f, center = Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                    drawCircle(accentColor.copy(alpha = 0.45f), radius = radius * 0.82f, center = Offset(cx, cy), style = Stroke(0.9.dp.toPx()))
                    for (deg in listOf(0, 90, 180, 270)) {
                        val rad = deg * PI / 180.0
                        val rx = cx + (radius * 0.89f * cos(rad)).toFloat()
                        val ry = cy + (radius * 0.89f * sin(rad)).toFloat()
                        drawCircle(Color.White.copy(alpha = 0.92f), radius = 1.4.dp.toPx(), center = Offset(rx, ry))
                    }
                }
                DesignerTheme.SAKURA_GLASS, DesignerTheme.ROSE_QUARTZ -> {
                    // Cherry Blossom / Boba Halo Frame
                    drawCircle(accentColor.copy(alpha = 0.22f), radius = radius * 0.95f, center = Offset(cx, cy))
                    drawCircle(accentColor.copy(alpha = 0.70f), radius = radius * 0.95f, center = Offset(cx, cy), style = Stroke(1.3.dp.toPx()))
                    for (i in 0..4) {
                        val angle = (i * 72) * PI / 180.0
                        val px = cx + (radius * 0.86f * cos(angle)).toFloat()
                        val py = cy + (radius * 0.86f * sin(angle)).toFloat()
                        drawCircle(accentColor.copy(alpha = 0.50f), radius = 2.5.dp.toPx(), center = Offset(px, py))
                    }
                }
                DesignerTheme.SOLARIS_SUNSET, DesignerTheme.AMBER_FORGE -> {
                    // Lofi Tangerine Sun Disc & Steam Halo
                    drawCircle(
                        brush = Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.38f), Color(0xFFFF388A).copy(alpha = 0.22f))),
                        radius = radius * 0.95f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(accentColor.copy(alpha = 0.75f), radius = radius * 0.95f, center = Offset(cx, cy), style = Stroke(1.4.dp.toPx()))
                }
                DesignerTheme.COSMIC_NEBULA, DesignerTheme.AMETHYST_VELVET -> {
                    // Starlight Orbit Ring
                    drawCircle(accentColor.copy(alpha = 0.25f), radius = radius * 0.95f, center = Offset(cx, cy))
                    drawCircle(accentColor.copy(alpha = 0.70f), radius = radius * 0.95f, center = Offset(cx, cy), style = Stroke(1.3.dp.toPx()))
                    val path = Path().apply {
                        addOval(androidx.compose.ui.geometry.Rect(cx - radius * 1.15f, cy - radius * 0.45f, cx + radius * 1.15f, cy + radius * 0.45f))
                    }
                    drawPath(path, accentColor.copy(alpha = 0.45f), style = Stroke(1.dp.toPx()))
                }
                DesignerTheme.ROYAL_EMERALD -> {
                    // Octagonal Emerald Jewel Frame
                    val path = Path().apply {
                        val cut = radius * 0.38f
                        moveTo(cx - radius + cut, cy - radius)
                        lineTo(cx + radius - cut, cy - radius)
                        lineTo(cx + radius, cy - radius + cut)
                        lineTo(cx + radius, cy + radius - cut)
                        lineTo(cx + radius - cut, cy + radius)
                        lineTo(cx - radius + cut, cy + radius)
                        lineTo(cx - radius, cy + radius - cut)
                        lineTo(cx - radius, cy - radius + cut)
                        close()
                    }
                    drawPath(path, accentColor.copy(alpha = 0.25f))
                    drawPath(path, accentColor.copy(alpha = 0.80f), style = Stroke(1.4.dp.toPx()))
                }
                DesignerTheme.ARCTIC_FROST, DesignerTheme.AZURE_DIAMOND -> {
                    // Ice Crystal Hexagon Frame
                    val path = Path().apply {
                        for (i in 0..5) {
                            val angle = (i * 60 - 30) * PI / 180.0
                            val x = cx + (radius * 0.95f * cos(angle)).toFloat()
                            val y = cy + (radius * 0.95f * sin(angle)).toFloat()
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    drawPath(path, accentColor.copy(alpha = 0.25f))
                    drawPath(path, accentColor.copy(alpha = 0.75f), style = Stroke(1.3.dp.toPx()))
                }
                else -> {
                    // Universal Glowing Circular Badge
                    drawCircle(accentColor.copy(alpha = 0.25f), radius = radius * 0.95f, center = Offset(cx, cy))
                    drawCircle(accentColor.copy(alpha = 0.70f), radius = radius * 0.95f, center = Offset(cx, cy), style = Stroke(1.3.dp.toPx()))
                }
            }
        }
        content()
    }
}

/**
 * Draws a distinctive, static sculpted architectural accent on themed cards tailored to
 * the active [ThemeOrnament] style — crisp, hardware-friendly, and free of animation ticks.
 */
@Composable
fun ThemeTileOrnament(
    ornament: ThemeOrnament,
    tint: Color,
    modifier: Modifier = Modifier
) {
    if (ornament == ThemeOrnament.NONE) return

    Canvas(
        modifier = modifier.defaultMinSize(minWidth = 32.dp, minHeight = 32.dp)
    ) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        if (w <= 1f || h <= 1f) return@Canvas

        // Ambient sculpted radial sheen in top-right corner
        val glowCenter = Offset(w * 0.92f, h * 0.12f)
        val glowR = (s * 0.72f).coerceAtLeast(24.dp.toPx())
        drawCircle(
            brush = Brush.radialGradient(
                0f to tint.copy(alpha = 0.11f),
                0.55f to tint.copy(alpha = 0.04f),
                1f to Color.Transparent,
                center = glowCenter,
                radius = glowR
            ),
            radius = glowR,
            center = glowCenter
        )

        // Top-edge milled specular highlight bar
        drawLine(
            brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                0.28f to Color.White.copy(alpha = 0.24f),
                0.65f to tint.copy(alpha = 0.36f),
                1f to Color.Transparent
            ),
            start = Offset(w * 0.06f, 0.9.dp.toPx()),
            end = Offset(w * 0.94f, 0.9.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )

        when (ornament) {
            ThemeOrnament.NONE -> Unit
            ThemeOrnament.GOLD_FILIGREE -> {
                // Horology dial triple concentric guilloché arcs + cardinal watch ticks
                val center = Offset(w * 0.92f, h * 0.10f)
                drawCircle(tint.copy(alpha = 0.26f), radius = s * 0.36f, center = center, style = Stroke(1.dp.toPx()))
                drawCircle(tint.copy(alpha = 0.16f), radius = s * 0.56f, center = center, style = Stroke(0.7.dp.toPx()))
                drawCircle(tint.copy(alpha = 0.09f), radius = s * 0.76f, center = center, style = Stroke(0.6.dp.toPx()))
                for (deg in 105..195 step 22) {
                    val rad = deg * PI / 180.0
                    val rIn = s * 0.40f
                    val rOut = s * 0.49f
                    drawLine(
                        tint.copy(alpha = 0.42f),
                        Offset(center.x + (rIn * cos(rad)).toFloat(), center.y + (rIn * sin(rad)).toFloat()),
                        Offset(center.x + (rOut * cos(rad)).toFloat(), center.y + (rOut * sin(rad)).toFloat()),
                        1.1.dp.toPx(),
                        StrokeCap.Round
                    )
                }
            }
            ThemeOrnament.CYBER_BRACKETS, ThemeOrnament.TECH_TICKS -> {
                // Chamfered corner HUD bracket + precision caliper ruler ticks
                val pad = 5.dp.toPx()
                val arm = 11.dp.toPx()
                val p = Path().apply {
                    moveTo(w - pad - arm, pad)
                    lineTo(w - pad, pad)
                    lineTo(w - pad, pad + arm)
                }
                drawPath(p, tint.copy(alpha = 0.48f), style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Square))
                val x = w - 6.dp.toPx()
                for (i in 0..3) {
                    val y = 14.dp.toPx() + i * 4.5.dp.toPx()
                    val len = if (i % 2 == 0) 8.dp.toPx() else 4.5.dp.toPx()
                    drawLine(tint.copy(alpha = 0.34f), Offset(x - len, y), Offset(x, y), 1.dp.toPx(), StrokeCap.Round)
                }
            }
            ThemeOrnament.AURORA_SHEEN, ThemeOrnament.AURORA_WAVE -> {
                // Sculpted draped silk / aurora dual ribbon
                val p1 = Path().apply {
                    moveTo(w * 0.42f, 0f)
                    cubicTo(w * 0.64f, h * 0.34f, w * 0.78f, h * 0.14f, w, h * 0.46f)
                }
                val p2 = Path().apply {
                    moveTo(w * 0.56f, 0f)
                    cubicTo(w * 0.72f, h * 0.24f, w * 0.86f, h * 0.08f, w, h * 0.28f)
                }
                drawPath(p1, tint.copy(alpha = 0.26f), style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
                drawPath(p2, tint.copy(alpha = 0.14f), style = Stroke(0.9.dp.toPx(), cap = StrokeCap.Round))
            }
            ThemeOrnament.SAKURA_PETAL, ThemeOrnament.BAMBOO_RING -> {
                // Layered Seigaiha crest fan rings
                val center = Offset(w * 0.90f, h * 0.14f)
                for (i in 1..4) {
                    drawCircle(
                        color = tint.copy(alpha = (0.30f - i * 0.055f).coerceAtLeast(0.06f)),
                        radius = s * (0.14f * i),
                        center = center,
                        style = Stroke(1.dp.toPx())
                    )
                }
            }
            ThemeOrnament.SOLAR_FLARE, ThemeOrnament.STARLIGHT -> {
                // Luminous corona arc + crisp pinpoint starlight spark
                val c = Offset(w * 0.86f, h * 0.16f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(tint.copy(alpha = 0.24f), Color.Transparent), c, s * 0.48f),
                    radius = s * 0.48f,
                    center = c
                )
                drawCircle(tint.copy(alpha = 0.34f), radius = s * 0.22f, center = c, style = Stroke(1.1.dp.toPx()))
                drawCircle(Color.White.copy(alpha = 0.72f), radius = 1.6.dp.toPx(), center = c)
            }
            ThemeOrnament.FROST_CRYSTAL, ThemeOrnament.DIAMOND_FACET, ThemeOrnament.PRISM_SHARD -> {
                // Double crystalline faceted refraction sheen bands
                val facet = Path().apply {
                    moveTo(w * 0.54f, 0f)
                    lineTo(w * 0.84f, 0f)
                    lineTo(w, h * 0.52f)
                    lineTo(w * 0.72f, h * 0.52f)
                    close()
                }
                drawPath(facet, Brush.linearGradient(listOf(tint.copy(alpha = 0.14f), Color.Transparent)))
                drawLine(tint.copy(alpha = 0.28f), Offset(w * 0.54f, 0f), Offset(w * 0.72f, h * 0.52f), 0.9.dp.toPx())
            }
            ThemeOrnament.RUBY_SLASH, ThemeOrnament.SWISS_GRID -> {
                // Bold Swiss gallery vertical focal bar + precision accent square
                val rx = w - 9.dp.toPx()
                drawLine(tint.copy(alpha = 0.38f), Offset(rx, 7.dp.toPx()), Offset(rx, h * 0.48f), 1.4.dp.toPx(), StrokeCap.Round)
                drawCircle(tint.copy(alpha = 0.78f), radius = 2.2.dp.toPx(), center = Offset(rx, 7.dp.toPx()))
            }
            ThemeOrnament.LEAF_VEIN -> {
                // Organic dual botanical leaf veins curving delicately from top-right
                val p1 = Path().apply {
                    moveTo(w * 0.48f, 0f)
                    cubicTo(w * 0.56f, h * 0.36f, w * 0.80f, h * 0.30f, w, h * 0.56f)
                }
                val p2 = Path().apply {
                    moveTo(w * 0.66f, 0f)
                    cubicTo(w * 0.72f, h * 0.24f, w * 0.86f, h * 0.20f, w, h * 0.36f)
                }
                drawPath(p1, tint.copy(alpha = 0.24f), style = Stroke(1.1.dp.toPx(), cap = StrokeCap.Round))
                drawPath(p2, tint.copy(alpha = 0.15f), style = Stroke(0.9.dp.toPx(), cap = StrokeCap.Round))
            }
            ThemeOrnament.CAT_PAW -> {
                // Delicate subtle kitty paw print watermark tucked into top-right card corner
                val cx = w - 15.dp.toPx()
                val cy = 17.dp.toPx()
                val padAlpha = 0.26f
                drawCircle(tint.copy(alpha = padAlpha), radius = 3.8.dp.toPx(), center = Offset(cx, cy + 2.dp.toPx()))
                val toes = listOf(
                    Offset(cx - 4.8.dp.toPx(), cy - 2.6.dp.toPx()),
                    Offset(cx - 1.8.dp.toPx(), cy - 4.6.dp.toPx()),
                    Offset(cx + 1.8.dp.toPx(), cy - 4.6.dp.toPx()),
                    Offset(cx + 4.8.dp.toPx(), cy - 2.6.dp.toPx())
                )
                toes.forEach { tPos ->
                    drawCircle(tint.copy(alpha = padAlpha), radius = 1.6.dp.toPx(), center = tPos)
                }
            }
            ThemeOrnament.PIXEL_ARCADE -> {
                // Crisp 8-bit stepped corner pixels in top-right
                val px = 3.dp.toPx()
                val baseX = w - 8.dp.toPx()
                val baseY = 7.dp.toPx()
                val pAlpha = 0.38f
                drawRect(tint.copy(alpha = pAlpha), topLeft = Offset(baseX - px * 2, baseY), size = androidx.compose.ui.geometry.Size(px, px))
                drawRect(tint.copy(alpha = pAlpha), topLeft = Offset(baseX - px, baseY), size = androidx.compose.ui.geometry.Size(px, px))
                drawRect(tint.copy(alpha = pAlpha), topLeft = Offset(baseX - px, baseY + px), size = androidx.compose.ui.geometry.Size(px, px))
                drawRect(tint.copy(alpha = pAlpha * 0.65f), topLeft = Offset(baseX, baseY + px * 2), size = androidx.compose.ui.geometry.Size(px, px))
            }
        }
    }
}
