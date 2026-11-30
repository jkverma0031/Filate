package com.chiezy.filemanager.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.R
import com.chiezy.filemanager.data.model.DesignerTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Crisp one-shot (~820ms) cold-start entrance reveal tailored to each Pro Designer Theme.
 * Supports tap-to-skip and invokes [onFinished] exactly once upon completion or skip
 * so the caller removes it cleanly from composition.
 */
@Composable
fun ThemeEntranceOverlay(
    theme: DesignerTheme,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme()
) {
    val latestOnFinished by rememberUpdatedState(onFinished)
    var finished by remember(theme) { mutableStateOf(false) }

    fun completeOnce() {
        if (!finished) {
            finished = true
            latestOnFinished()
        }
    }

    val progress = remember(theme) { Animatable(0f) }

    LaunchedEffect(theme) {
        val durationMs = if (theme == DesignerTheme.CLASSIC) 450 else 1500
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
        completeOnce()
    }

    val interactionSource = remember { MutableInteractionSource() }
    val p = progress.value.coerceIn(0f, 1f)
    val bloom = FastOutSlowInEasing.transform((p / 0.56f).coerceIn(0f, 1f))
    val fadeFraction = ((p - 0.62f) / 0.38f).coerceIn(0f, 1f)
    val overlayAlpha = 1f - FastOutSlowInEasing.transform(fadeFraction)
    val accentTint = themeAccentColor(theme)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = "Skip reveal",
                onClick = { completeOnce() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val sweep = FastOutSlowInEasing.transform(((p - 0.08f) / 0.64f).coerceIn(0f, 1f))

            if (overlayAlpha <= 0.005f) return@Canvas

            val minDim = min(w, h)
            val center = Offset(w * 0.5f, h * 0.5f)

            // Theme-mode-aware entrance backdrop that dissolves smoothly
            val veilColor = themeVeilColor(theme = theme, isDark = isDark)
            drawRect(color = veilColor.copy(alpha = overlayAlpha))

            when (theme) {
                DesignerTheme.SAKURA_GLASS -> drawSakuraReveal(center, minDim, bloom, sweep, overlayAlpha, isDark)
                DesignerTheme.OBSIDIAN_GOLD -> drawObsidianReveal(center, w, h, minDim, bloom, sweep, overlayAlpha)
                DesignerTheme.CYBERPUNK_NEON -> drawCyberpunkReveal(center, w, h, minDim, bloom, sweep, overlayAlpha)
                DesignerTheme.ROYAL_EMERALD -> drawEmeraldReveal(center, minDim, bloom, sweep, overlayAlpha, isDark)
                DesignerTheme.SOLARIS_SUNSET -> drawSolarisReveal(center, minDim, bloom, sweep, overlayAlpha)
                DesignerTheme.ARCTIC_FROST -> drawArcticReveal(center, minDim, bloom, sweep, overlayAlpha, isDark)
                DesignerTheme.CRIMSON_NOIR -> drawCrimsonReveal(center, minDim, bloom, sweep, overlayAlpha)
                DesignerTheme.COSMIC_NEBULA -> drawCosmicReveal(center, minDim, bloom, sweep, overlayAlpha)
                DesignerTheme.SAGE_MINIMAL -> drawBotanicalReveal(center, minDim, bloom, sweep, overlayAlpha, isDark)
                DesignerTheme.GRAPHITE_STUDIO -> drawGraphiteReveal(center, minDim, bloom, sweep, overlayAlpha)
                DesignerTheme.CLASSIC -> Unit
                else -> drawCosmicReveal(center, minDim, bloom, sweep, overlayAlpha)
            }
        }

        if (overlayAlpha > 0.005f) {
            val scaleVal = 0.86f + 0.14f * bloom
            val badgeBg = if (isDark || theme in setOf(
                    DesignerTheme.OBSIDIAN_GOLD,
                    DesignerTheme.CYBERPUNK_NEON,
                    DesignerTheme.CRIMSON_NOIR,
                    DesignerTheme.COSMIC_NEBULA,
                    DesignerTheme.GRAPHITE_STUDIO
                )
            ) {
                accentTint.copy(alpha = 0.16f)
            } else {
                accentTint.copy(alpha = 0.12f)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(128.dp)
                    .graphicsLayer {
                        scaleX = scaleVal
                        scaleY = scaleVal
                        alpha = overlayAlpha
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                badgeBg.copy(alpha = badgeBg.alpha * 1.35f),
                                badgeBg.copy(alpha = badgeBg.alpha * 0.45f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = accentTint.copy(alpha = 0.32f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.filate_logo),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(94.dp)
                        .offset(y = 6.dp)
                )
            }
        }
    }
}

private fun themeAccentColor(theme: DesignerTheme): Color = when (theme) {
    DesignerTheme.OBSIDIAN_GOLD -> Color(0xFFE5C158)
    DesignerTheme.CYBERPUNK_NEON -> Color(0xFF00F0FF)
    DesignerTheme.ROYAL_EMERALD -> Color(0xFF10D48E)
    DesignerTheme.SAKURA_GLASS -> Color(0xFFF43F85)
    DesignerTheme.SOLARIS_SUNSET -> Color(0xFFFF6A2B)
    DesignerTheme.ARCTIC_FROST -> Color(0xFF38BDF8)
    DesignerTheme.CRIMSON_NOIR -> Color(0xFFFF2E55)
    DesignerTheme.COSMIC_NEBULA -> Color(0xFFB366FF)
    DesignerTheme.SAGE_MINIMAL -> Color(0xFF2DD47E)
    DesignerTheme.GRAPHITE_STUDIO -> Color(0xFFFF9F1C)
    DesignerTheme.CLASSIC -> Color(0xFF2563EB)
    else -> theme.previewPrimary
}

private fun themeVeilColor(theme: DesignerTheme, isDark: Boolean): Color = when (theme) {
    DesignerTheme.OBSIDIAN_GOLD -> Color(0xFF060608)
    DesignerTheme.CYBERPUNK_NEON -> Color(0xFF060414)
    DesignerTheme.ROYAL_EMERALD -> if (isDark) Color(0xFF03120D) else Color(0xFFEDFBF3)
    DesignerTheme.SAKURA_GLASS -> if (isDark) Color(0xFF170911) else Color(0xFFFFF3F7)
    DesignerTheme.SOLARIS_SUNSET -> if (isDark) Color(0xFF150805) else Color(0xFFFFF5EC)
    DesignerTheme.ARCTIC_FROST -> if (isDark) Color(0xFF040F19) else Color(0xFFEEF9FF)
    DesignerTheme.CRIMSON_NOIR -> Color(0xFF0B0306)
    DesignerTheme.COSMIC_NEBULA -> Color(0xFF070414)
    DesignerTheme.SAGE_MINIMAL -> if (isDark) Color(0xFF07120B) else Color(0xFFF3FBF5)
    DesignerTheme.GRAPHITE_STUDIO -> Color(0xFF0A0C10)
    DesignerTheme.CLASSIC -> if (isDark) Color(0xFF0E1015) else Color(0xFFFFFFFF)
    else -> if (isDark) theme.previewBackground else Color(0xFFF8FAFC)
}

// ── 1. Sakura: Soft aura + outer swirling petals framing the app logo ───────

private fun DrawScope.drawSakuraReveal(
    center: Offset,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float,
    isDark: Boolean
) {
    val outerPink = Color(0xFFEC4899)
    val rosePink = Color(0xFFFB7185)

    val frameRadius = (minDim * (0.24f + 0.10f * bloom)).coerceAtLeast(92.dp.toPx())
    drawRadialHalo(center, frameRadius * 1.9f, outerPink.copy(alpha = 0.22f * alpha))

    // Delicate outer ring framing the Filate logo without covering the center
    drawCircle(
        color = outerPink.copy(alpha = 0.28f * alpha),
        radius = frameRadius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Swirling petals drifting along the outer perimeter (clear of the central icon)
    val petalCount = 10
    for (k in 0 until petalCount) {
        val baseAngle = k * (2.0 * PI / petalCount) + sweep * 1.9
        val dist = frameRadius + minDim * (0.04f + 0.22f * sweep)
        val pos = Offset(center.x + (dist * cos(baseAngle)).toFloat(), center.y + (dist * sin(baseAngle)).toFloat())
        val petalLen = minDim * 0.036f * (0.65f + 0.35f * bloom)
        val pAlpha = alpha * (1f - sweep * 0.40f)
        rotate(degrees = (baseAngle * 180.0 / PI).toFloat() + 45f, pivot = pos) {
            val swirlPetal = Path().apply {
                moveTo(pos.x, pos.y + petalLen * 0.5f)
                cubicTo(pos.x - petalLen * 0.46f, pos.y, pos.x - petalLen * 0.4f, pos.y - petalLen * 0.4f, pos.x, pos.y - petalLen * 0.5f)
                cubicTo(pos.x + petalLen * 0.4f, pos.y - petalLen * 0.4f, pos.x + petalLen * 0.46f, pos.y, pos.x, pos.y + petalLen * 0.5f)
                close()
            }
            drawPath(
                path = swirlPetal,
                color = (if (k % 2 == 0) outerPink else rosePink).copy(alpha = 0.85f * pAlpha)
            )
        }
    }
}

// ── 2. Obsidian: Golden Art-Deco shimmer unlock ──────────────────────────────

private fun DrawScope.drawObsidianReveal(
    center: Offset,
    w: Float,
    h: Float,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float
) {
    val gold = Color(0xFFD4AF37)
    val champagne = Color(0xFFF7E29C)

    val outerR = (minDim * (0.28f + 0.08f * bloom)).coerceAtLeast(118.dp.toPx())
    val innerR = outerR * 0.84f
    drawRadialHalo(center, outerR * 2.2f, gold.copy(alpha = 0.24f * alpha))

    // Counter-rotating Art-Deco diamond frames locking into alignment
    rotate(degrees = 45f * (1f - bloom), pivot = center) {
        drawDiamondStroke(center, outerR, champagne.copy(alpha = 0.88f * alpha), 2.dp.toPx())
    }
    rotate(degrees = -45f * (1f - bloom), pivot = center) {
        drawDiamondStroke(center, innerR, gold.copy(alpha = 0.80f * alpha), 1.4.dp.toPx())
    }

    // Diagonal 24K shimmer glint sweeping across centerpiece
    val shimmerOffset = (-0.55f + 1.1f * sweep) * outerR * 2.2f
    val glintStart = Offset(center.x + shimmerOffset - outerR * 0.7f, center.y - outerR * 0.9f)
    val glintEnd = Offset(center.x + shimmerOffset + outerR * 0.7f, center.y + outerR * 0.9f)
    drawLine(
        brush = Brush.linearGradient(
            listOf(Color.Transparent, champagne.copy(alpha = 0.75f * alpha), Color.Transparent),
            start = glintStart,
            end = glintEnd
        ),
        start = glintStart,
        end = glintEnd,
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Expanding Art-Deco corner L-brackets
    val spreadX = w * (0.18f + 0.22f * sweep)
    val spreadY = h * (0.14f + 0.22f * sweep)
    val bracketLen = minDim * 0.065f
    val bracketColor = gold.copy(alpha = 0.72f * alpha)
    val strokeW = 1.6.dp.toPx()

    listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f).forEach { (sx, sy) ->
        val corner = Offset(center.x + sx * spreadX, center.y + sy * spreadY)
        drawLine(bracketColor, corner, Offset(corner.x - sx * bracketLen, corner.y), strokeW, StrokeCap.Square)
        drawLine(bracketColor, corner, Offset(corner.x, corner.y - sy * bracketLen), strokeW, StrokeCap.Square)
    }

    drawSparkStar(center, minDim * 0.045f * bloom, champagne.copy(alpha = alpha))
}

// ── 3. Cyberpunk: Cyan/magenta aperture & HUD brackets framing the logo ───────

private fun DrawScope.drawCyberpunkReveal(
    center: Offset,
    w: Float,
    h: Float,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float
) {
    val cyan = Color(0xFF00E5FF)
    val magenta = Color(0xFFFF2A85)

    val apertureR = (minDim * (0.24f + 0.08f * sweep)).coerceAtLeast(100.dp.toPx())
    drawRadialHalo(center, apertureR * 1.9f, cyan.copy(alpha = 0.20f * alpha))

    // Subtle horizontal cyber scanline sweep across the screen
    val scanY = center.y + (-0.42f + 0.84f * sweep) * h * 0.5f
    drawLine(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, cyan.copy(alpha = 0.55f * alpha), magenta.copy(alpha = 0.55f * alpha), Color.Transparent)
        ),
        start = Offset(0f, scanY),
        end = Offset(w, scanY),
        strokeWidth = 1.6.dp.toPx()
    )

    // Opposing cyan & magenta aperture arcs framing the app logo
    drawArc(
        color = cyan.copy(alpha = 0.90f * alpha),
        startAngle = 125f - sweep * 35f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(center.x - apertureR, center.y - apertureR),
        size = Size(apertureR * 2f, apertureR * 2f),
        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
    )
    drawArc(
        color = magenta.copy(alpha = 0.90f * alpha),
        startAngle = -55f - sweep * 35f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(center.x - apertureR, center.y - apertureR),
        size = Size(apertureR * 2f, apertureR * 2f),
        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
    )

    // Outer neon iris brackets clear of the icon
    val jawOffset = apertureR * 1.18f
    val jawHeight = minDim * 0.07f * bloom
    drawLine(cyan.copy(alpha = alpha), Offset(center.x - jawOffset, center.y - jawHeight), Offset(center.x - jawOffset, center.y + jawHeight), 2.2.dp.toPx(), StrokeCap.Square)
    drawLine(magenta.copy(alpha = alpha), Offset(center.x + jawOffset, center.y - jawHeight), Offset(center.x + jawOffset, center.y + jawHeight), 2.2.dp.toPx(), StrokeCap.Square)
}

// ── 4. Emerald: Brass ring & jade ripple framing the logo ────────────────────

private fun DrawScope.drawEmeraldReveal(
    center: Offset,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float,
    isDark: Boolean
) {
    val emerald = Color(0xFF10B981)
    val jade = Color(0xFF34D399)
    val gold = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)

    val frameR = (minDim * (0.24f + 0.08f * bloom)).coerceAtLeast(100.dp.toPx())
    drawRadialHalo(center, frameR * 1.9f, emerald.copy(alpha = 0.24f * alpha))

    // Expanding silk ripple ring outside the icon
    val rippleR = frameR + minDim * (0.04f + 0.18f * sweep)
    drawCircle(
        color = jade.copy(alpha = 0.45f * alpha * (1f - sweep * 0.5f)),
        radius = rippleR,
        center = center,
        style = Stroke(width = 1.4.dp.toPx())
    )

    // Rotating antique-brass ring framing the icon
    rotate(degrees = sweep * 85f, pivot = center) {
        drawArc(
            color = gold.copy(alpha = 0.85f * alpha),
            startAngle = 0f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(center.x - frameR, center.y - frameR),
            size = Size(frameR * 2f, frameR * 2f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

// ── 5. Solaris: Eclipse ring & outer corona rays framing the logo ────────────

private fun DrawScope.drawSolarisReveal(
    center: Offset,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float
) {
    val coral = Color(0xFFFF6B35)
    val amber = Color(0xFFFFB627)

    val frameR = (minDim * (0.24f + 0.07f * bloom)).coerceAtLeast(100.dp.toPx())
    drawRadialHalo(center, frameR * 2.0f, amber.copy(alpha = 0.28f * alpha))

    // Outer corona flare rays radiating outward from frameR
    val rayCount = 12
    val innerRay = frameR * 1.06f
    val outerRay = frameR * (1.20f + 0.42f * sweep)
    for (i in 0 until rayCount) {
        val ang = i * (2.0 * PI / rayCount) + sweep * 0.25
        val cosA = cos(ang).toFloat()
        val sinA = sin(ang).toFloat()
        val rayEnd = if (i % 2 == 0) outerRay else outerRay * 0.86f
        drawLine(
            brush = Brush.linearGradient(
                listOf(amber.copy(alpha = 0.85f * alpha), coral.copy(alpha = 0.12f * alpha)),
                start = Offset(center.x + innerRay * cosA, center.y + innerRay * sinA),
                end = Offset(center.x + rayEnd * cosA, center.y + rayEnd * sinA)
            ),
            start = Offset(center.x + innerRay * cosA, center.y + innerRay * sinA),
            end = Offset(center.x + rayEnd * cosA, center.y + rayEnd * sinA),
            strokeWidth = if (i % 2 == 0) 2.dp.toPx() else 1.3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Eclipse rim ring framing the icon
    drawCircle(
        brush = Brush.linearGradient(
            listOf(amber.copy(alpha = alpha), coral.copy(alpha = alpha)),
            start = Offset(center.x - frameR, center.y - frameR),
            end = Offset(center.x + frameR, center.y + frameR)
        ),
        radius = frameR,
        center = center,
        style = Stroke(width = 2.4.dp.toPx())
    )
}

// ── 6. Arctic: Frost halo & orbiting diamond ice shards framing the logo ─────

private fun DrawScope.drawArcticReveal(
    center: Offset,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float,
    isDark: Boolean
) {
    val iceCyan = Color(0xFF38BDF8)
    val polarMint = Color(0xFF2DD4BF)
    val frost = if (isDark) Color(0xFFE0F2FE) else Color(0xFF0284C7)

    val frameR = (minDim * (0.24f + 0.08f * bloom)).coerceAtLeast(100.dp.toPx())
    drawRadialHalo(center, frameR * 1.9f, iceCyan.copy(alpha = 0.22f * alpha))

    drawCircle(
        color = frost.copy(alpha = 0.45f * alpha),
        radius = frameR,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    rotate(degrees = 15f * sweep, pivot = center) {
        for (i in 0 until 6) {
            val ang = i * PI / 3.0
            val c = cos(ang).toFloat()
            val s = sin(ang).toFloat()
            val shardDist = frameR + minDim * (0.04f + 0.16f * sweep)
            val shardCenter = Offset(center.x + shardDist * c, center.y + shardDist * s)
            drawDiamondStroke(
                shardCenter,
                minDim * 0.022f,
                (if (i % 2 == 0) iceCyan else polarMint).copy(alpha = 0.80f * alpha * (1f - sweep * 0.45f)),
                1.4.dp.toPx()
            )
        }
    }
}

// ── 7. Crimson: Sculpted ruby diamond frame around the logo ──────────────────

private fun DrawScope.drawCrimsonReveal(
    center: Offset,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float
) {
    val ruby = Color(0xFFF43F5E)
    val rose = Color(0xFFFB7185)

    val frameR = (minDim * (0.25f + 0.08f * bloom)).coerceAtLeast(108.dp.toPx())
    drawRadialHalo(center, frameR * 1.9f, ruby.copy(alpha = 0.24f * alpha))

    drawDiamondStroke(center, frameR, rose.copy(alpha = 0.88f * alpha), 2.dp.toPx())
    drawDiamondStroke(center, frameR * (1.08f + 0.12f * sweep), ruby.copy(alpha = 0.42f * alpha), 1.3.dp.toPx())
}

// ── 8. Cosmic: Orbital ring & bursting starlight framing the logo ────────────

private fun DrawScope.drawCosmicReveal(
    center: Offset,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float
) {
    val violet = Color(0xFFA855F7)
    val cyan = Color(0xFF38BDF8)
    val lavender = Color(0xFFE9D5FF)

    val frameR = (minDim * (0.24f + 0.08f * bloom)).coerceAtLeast(100.dp.toPx())
    drawRadialHalo(center, frameR * 1.9f, violet.copy(alpha = 0.26f * alpha))

    rotate(degrees = -22f + sweep * 18f, pivot = center) {
        drawArc(
            brush = Brush.horizontalGradient(
                listOf(cyan.copy(alpha = alpha), lavender.copy(alpha = 0.9f * alpha), violet.copy(alpha = 0.7f * alpha)),
                startX = center.x - frameR,
                endX = center.x + frameR
            ),
            startAngle = -160f,
            sweepAngle = 320f * bloom,
            useCenter = false,
            topLeft = Offset(center.x - frameR, center.y - frameR),
            size = Size(frameR * 2f, frameR * 2f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Outward bursting 4-point sparkle stars around the outer perimeter
    for (i in 0 until 8) {
        val ang = i * (2.0 * PI / 8) + sweep * 0.9
        val dist = frameR + minDim * (0.04f + 0.18f * sweep)
        val starPos = Offset(center.x + (dist * cos(ang)).toFloat(), center.y + (dist * sin(ang)).toFloat())
        val starR = minDim * (if (i % 2 == 0) 0.026f else 0.018f) * bloom
        drawSparkStar(starPos, starR, (if (i % 2 == 0) cyan else lavender).copy(alpha = alpha * (1f - sweep * 0.35f)))
    }
}

// ── 9. Botanical: Soft sage aura & drifting perimeter leaves framing logo ────

private fun DrawScope.drawBotanicalReveal(
    center: Offset,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float,
    isDark: Boolean
) {
    val sage = Color(0xFF22C55E)
    val lime = Color(0xFF84CC16)
    val vein = if (isDark) Color(0xFFBBF7D0) else Color(0xFF15803D)

    val frameR = (minDim * (0.24f + 0.08f * bloom)).coerceAtLeast(100.dp.toPx())
    drawRadialHalo(center, frameR * 1.9f, sage.copy(alpha = 0.20f * alpha))

    drawCircle(
        color = vein.copy(alpha = 0.35f * alpha),
        radius = frameR,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    val leafLen = minDim * 0.042f * (0.7f + 0.3f * bloom)
    val leafWidth = leafLen * 0.48f
    for (i in 0 until 6) {
        val ang = i * (2.0 * PI / 6) + sweep * 0.7
        val dist = frameR + minDim * (0.05f + 0.16f * sweep)
        val pos = Offset(center.x + (dist * cos(ang)).toFloat(), center.y + (dist * sin(ang)).toFloat())
        rotate(degrees = (ang * 180.0 / PI).toFloat(), pivot = pos) {
            val leaf = Path().apply {
                moveTo(pos.x, pos.y)
                cubicTo(pos.x + leafLen * 0.3f, pos.y - leafWidth, pos.x + leafLen * 0.75f, pos.y - leafWidth * 0.7f, pos.x + leafLen, pos.y)
                cubicTo(pos.x + leafLen * 0.75f, pos.y + leafWidth * 0.7f, pos.x + leafLen * 0.3f, pos.y + leafWidth, pos.x, pos.y)
                close()
            }
            drawPath(leaf, color = (if (i % 2 == 0) sage else lime).copy(alpha = 0.75f * alpha * (1f - sweep * 0.35f)))
        }
    }
}

// ── 10. Graphite: Precision dial reticle framing the logo ────────────────────

private fun DrawScope.drawGraphiteReveal(
    center: Offset,
    minDim: Float,
    bloom: Float,
    sweep: Float,
    alpha: Float
) {
    val amber = Color(0xFFF59E0B)
    val slate = Color(0xFF94A3B8)

    val dialR = (minDim * (0.24f + 0.06f * bloom)).coerceAtLeast(100.dp.toPx())
    drawRadialHalo(center, dialR * 1.9f, amber.copy(alpha = 0.18f * alpha))

    drawCircle(
        color = slate.copy(alpha = 0.40f * alpha),
        radius = dialR,
        center = center,
        style = Stroke(width = 1.3.dp.toPx())
    )

    val tickInner = dialR * 0.90f
    val tickOuter = dialR * 0.98f
    for (deg in 0 until 360 step 15) {
        val rad = deg * PI / 180.0
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        drawLine(
            color = (if (deg % 90 == 0) amber else slate).copy(alpha = 0.65f * alpha),
            start = Offset(center.x + tickInner * c, center.y + tickInner * s),
            end = Offset(center.x + tickOuter * c, center.y + tickOuter * s),
            strokeWidth = if (deg % 90 == 0) 1.6.dp.toPx() else 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    drawArc(
        color = amber.copy(alpha = 0.95f * alpha),
        startAngle = -135f,
        sweepAngle = 270f * sweep,
        useCenter = false,
        topLeft = Offset(center.x - dialR, center.y - dialR),
        size = Size(dialR * 2f, dialR * 2f),
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
    )
}

// ── Helpers ──────────────────────────────────────────────────────────────────

private fun DrawScope.drawRadialHalo(center: Offset, radius: Float, color: Color) {
    val safeRadius = radius.coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, Color.Transparent),
            center = center,
            radius = safeRadius
        ),
        radius = safeRadius,
        center = center
    )
}

private fun DrawScope.drawDiamondStroke(center: Offset, radius: Float, color: Color, strokeWidth: Float) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    drawPath(path = path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Miter))
}

private fun DrawScope.drawSparkStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.24f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}
