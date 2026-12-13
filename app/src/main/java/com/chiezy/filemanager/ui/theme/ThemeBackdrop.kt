package com.chiezy.filemanager.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Scale
import com.chiezy.filemanager.R
import com.chiezy.filemanager.data.model.DesignerTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@DrawableRes
fun themeArtworkRes(theme: DesignerTheme): Int? = when (theme) {
    DesignerTheme.CLASSIC -> null
    DesignerTheme.OBSIDIAN_GOLD -> R.drawable.theme_bg_obsidian_gold
    DesignerTheme.CYBERPUNK_NEON -> R.drawable.theme_bg_cyberpunk_neon
    DesignerTheme.ROYAL_EMERALD -> R.drawable.theme_bg_royal_emerald
    DesignerTheme.SAKURA_GLASS -> R.drawable.theme_bg_sakura_glass
    DesignerTheme.SOLARIS_SUNSET -> R.drawable.theme_bg_solaris_sunset
    DesignerTheme.ARCTIC_FROST -> R.drawable.theme_bg_arctic_frost
    DesignerTheme.CRIMSON_NOIR -> R.drawable.theme_bg_crimson_noir
    DesignerTheme.COSMIC_NEBULA -> R.drawable.theme_bg_cosmic_nebula
    DesignerTheme.SAGE_MINIMAL -> R.drawable.theme_bg_sage_minimal
    DesignerTheme.GRAPHITE_STUDIO -> R.drawable.theme_bg_graphite_studio
    DesignerTheme.MIDNIGHT_AURORA -> R.drawable.theme_bg_midnight_aurora
    DesignerTheme.CHAMPAGNE_SILK -> R.drawable.theme_bg_champagne_silk
    DesignerTheme.AMETHYST_VELVET -> R.drawable.theme_bg_amethyst_velvet
    DesignerTheme.AZURE_DIAMOND -> R.drawable.theme_bg_azure_diamond
    DesignerTheme.AMBER_FORGE -> R.drawable.theme_bg_amber_forge
    DesignerTheme.OCEAN_ABYSS -> R.drawable.theme_bg_ocean_abyss
    DesignerTheme.ROSE_QUARTZ -> R.drawable.theme_bg_rose_quartz
    DesignerTheme.CYBER_HOLO -> R.drawable.theme_bg_cyber_holo
    DesignerTheme.MONOCHROME_LUXE -> R.drawable.theme_bg_monochrome_luxe
    DesignerTheme.MATCHA_ZEN -> R.drawable.theme_bg_matcha_zen
}

private fun themeLightVeilBase(theme: DesignerTheme): Color = when (theme) {
    DesignerTheme.OBSIDIAN_GOLD -> Color(0xFFFAF4E8)
    DesignerTheme.CHAMPAGNE_SILK -> Color(0xFFFFEFF6)
    DesignerTheme.CYBERPUNK_NEON, DesignerTheme.CYBER_HOLO -> Color(0xFFF3F8FF)
    DesignerTheme.ROYAL_EMERALD, DesignerTheme.SAGE_MINIMAL -> Color(0xFFECFDF4)
    DesignerTheme.SAKURA_GLASS, DesignerTheme.ROSE_QUARTZ -> Color(0xFFFFF3F7)
    DesignerTheme.SOLARIS_SUNSET, DesignerTheme.AMBER_FORGE -> Color(0xFFFFF5EC)
    DesignerTheme.ARCTIC_FROST, DesignerTheme.AZURE_DIAMOND, DesignerTheme.OCEAN_ABYSS -> Color(0xFFEFF8FF)
    DesignerTheme.CRIMSON_NOIR -> Color(0xFFFFF2F4)
    DesignerTheme.COSMIC_NEBULA, DesignerTheme.AMETHYST_VELVET -> Color(0xFFF7F2FF)
    DesignerTheme.GRAPHITE_STUDIO, DesignerTheme.MONOCHROME_LUXE -> Color(0xFFF3F5F8)
    DesignerTheme.MIDNIGHT_AURORA -> Color(0xFFEEFCF8)
    DesignerTheme.MATCHA_ZEN -> Color(0xFFF5FBE8)
    DesignerTheme.CLASSIC -> Color(0xFFF8FAFC)
}

/**
 * Static, zero-animation high-craft designer wallpaper backdrop backed by bespoke
 * compressed WebP artwork + atmospheric vector graphics for rich thematic contrast.
 *
 * Zero continuous animations ensure locked 120Hz UI responsiveness across scrolling lists.
 */
@Composable
fun ThemeBackdrop(
    theme: DesignerTheme,
    isDark: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier,
    isThumbnail: Boolean = false
) {
    val artRes = themeArtworkRes(theme) ?: return
    val context = LocalContext.current

    val scrimBrush = remember(theme, isDark, isThumbnail) {
        if (isDark) {
            if (isThumbnail) {
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.75f to Color.Transparent,
                    1f to theme.previewBackground.copy(alpha = 0.24f)
                )
            } else {
                Brush.verticalGradient(
                    0f to theme.previewBackground.copy(alpha = 0.15f),
                    0.45f to theme.previewBackground.copy(alpha = 0.30f),
                    1f to theme.previewBackground.copy(alpha = 0.22f)
                )
            }
        } else {
            val lightPaper = themeLightVeilBase(theme)
            Brush.verticalGradient(
                0f to lightPaper.copy(alpha = 0.32f),
                0.5f to lightPaper.copy(alpha = 0.48f),
                1f to lightPaper.copy(alpha = 0.36f)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .then(
                if (!isThumbnail) {
                    Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                } else {
                    Modifier
                }
            )
            .background(if (isDark) theme.previewBackground else themeLightVeilBase(theme))
    ) {
        if (isThumbnail) {
            val req = remember(artRes, theme.id) {
                ImageRequest.Builder(context)
                    .data(artRes)
                    .size(270, 480)
                    .scale(Scale.FILL)
                    .memoryCacheKey("theme_thumb_v2_${theme.id}")
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = artRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Static atmospheric vector graphics layer tailored to the theme
        if (!isThumbnail) {
            ThemeAtmosphericOverlay(theme = theme, isDark = isDark)
        }

        // Static atmospheric depth veil + subtle corner accent sheen (pure GPU gradient fill)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = scrimBrush)
            if (!isThumbnail) {
                val glowRadius = size.minDimension * 0.78f
                val cornerCenter = Offset(size.width * 0.92f, size.height * 0.08f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to theme.previewPrimary.copy(alpha = if (isDark) 0.22f else 0.15f),
                        0.6f to theme.previewSecondary.copy(alpha = if (isDark) 0.10f else 0.06f),
                        1f to Color.Transparent,
                        center = cornerCenter,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = cornerCenter
                )
            }
        }
    }
}

@Composable
private fun ThemeAtmosphericOverlay(
    theme: DesignerTheme,
    isDark: Boolean
) {
    val primary = theme.previewPrimary
    val secondary = theme.previewSecondary

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (theme) {
            DesignerTheme.CYBER_HOLO, DesignerTheme.CYBERPUNK_NEON -> {
                // Synthwave Horizon Grid Lines across lower background
                val gridYStart = h * 0.62f
                val lines = 12
                val cyan = Color(0xFF00F0FF).copy(alpha = if (isDark) 0.18f else 0.10f)
                val magenta = Color(0xFFFF007F).copy(alpha = if (isDark) 0.15f else 0.08f)

                // Horizon line
                drawLine(magenta, Offset(0f, gridYStart), Offset(w, gridYStart), 1.5.dp.toPx())

                // Horizontal grid lines with perspective spacing
                for (i in 0..lines) {
                    val progress = i.toFloat() / lines
                    val y = gridYStart + (h - gridYStart) * (progress * progress)
                    drawLine(cyan, Offset(0f, y), Offset(w, y), (0.8 + progress * 0.8).dp.toPx())
                }

                // Perspective vanishing lines
                val vanishX = w / 2f
                for (x in step(0f, w, w / 8f)) {
                    drawLine(cyan, Offset(vanishX, gridYStart), Offset(x, h), 0.9.dp.toPx())
                }
            }

            DesignerTheme.CHAMPAGNE_SILK -> {
                // Rosy Twilight Crescent Moon & Floating Paw Prints
                val moonCenter = Offset(w * 0.82f, h * 0.14f)
                val moonR = 36.dp.toPx()
                val alpha = if (isDark) 0.35f else 0.22f
                // Crescent moon
                drawCircle(primary.copy(alpha = alpha), radius = moonR, center = moonCenter)
                drawCircle(theme.previewBackground.copy(alpha = 0.9f), radius = moonR * 0.82f, center = Offset(moonCenter.x - moonR * 0.35f, moonCenter.y - moonR * 0.25f))

                // Floating paw watermarks
                val paws = listOf(
                    Offset(w * 0.15f, h * 0.28f),
                    Offset(w * 0.88f, h * 0.48f),
                    Offset(w * 0.12f, h * 0.72f)
                )
                paws.forEach { p ->
                    drawCircle(secondary.copy(alpha = alpha * 0.6f), radius = 8.dp.toPx(), center = Offset(p.x, p.y + 4.dp.toPx()))
                    for (i in 0..3) {
                        val angle = (i * 45 - 67.5) * PI / 180.0
                        val tx = p.x + (12.dp.toPx() * cos(angle)).toFloat()
                        val ty = p.y + (12.dp.toPx() * sin(angle)).toFloat()
                        drawCircle(secondary.copy(alpha = alpha * 0.6f), radius = 3.dp.toPx(), center = Offset(tx, ty))
                    }
                }
            }

            DesignerTheme.SOLARIS_SUNSET -> {
                // Lofi Sun Disc & Horizon Haze
                val sunR = 85.dp.toPx()
                val sunC = Offset(w * 0.5f, h * 0.22f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color(0xFFFFC145).copy(alpha = if (isDark) 0.35f else 0.22f),
                        0.6f to primary.copy(alpha = if (isDark) 0.20f else 0.12f),
                        1f to Color.Transparent,
                        center = sunC,
                        radius = sunR * 1.5f
                    ),
                    radius = sunR * 1.5f,
                    center = sunC
                )
                drawCircle(Color(0xFFFFC145).copy(alpha = if (isDark) 0.28f else 0.18f), radius = sunR, center = sunC)
            }

            DesignerTheme.SAKURA_GLASS -> {
                // Seigaiha Wave Arcs & Cherry Blossom Petals
                val center = Offset(w * 0.88f, h * 0.16f)
                val alpha = if (isDark) 0.28f else 0.18f
                for (i in 1..6) {
                    drawCircle(
                        color = primary.copy(alpha = alpha * (1f - i * 0.14f)),
                        radius = 24.dp.toPx() * i,
                        center = center,
                        style = Stroke(1.2.dp.toPx())
                    )
                }
            }

            DesignerTheme.COSMIC_NEBULA, DesignerTheme.AMETHYST_VELVET -> {
                // Pinpoint Star Clusters & Nebula Gas Rings
                val alpha = if (isDark) 0.40f else 0.22f
                val stars = listOf(
                    Offset(w * 0.18f, h * 0.12f),
                    Offset(w * 0.82f, h * 0.22f),
                    Offset(w * 0.28f, h * 0.45f),
                    Offset(w * 0.75f, h * 0.65f),
                    Offset(w * 0.12f, h * 0.82f),
                    Offset(w * 0.88f, h * 0.88f)
                )
                stars.forEach { s ->
                    drawCircle(Color.White.copy(alpha = alpha), radius = 2.dp.toPx(), center = s)
                    drawLine(primary.copy(alpha = alpha * 0.6f), Offset(s.x - 6.dp.toPx(), s.y), Offset(s.x + 6.dp.toPx(), s.y), 0.9.dp.toPx())
                    drawLine(primary.copy(alpha = alpha * 0.6f), Offset(s.x, s.y - 6.dp.toPx()), Offset(s.x, s.y + 6.dp.toPx()), 0.9.dp.toPx())
                }
            }

            DesignerTheme.OBSIDIAN_GOLD -> {
                // Luxury F1 Racing Stripes & Horology Dial Arcs
                val alpha = if (isDark) 0.28f else 0.18f
                // Racing speed lines across upper-right
                for (i in 0..4) {
                    val y = h * 0.08f + i * 16.dp.toPx()
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(Color.Transparent, primary.copy(alpha = alpha), Color.Transparent)),
                        start = Offset(w * 0.25f, y),
                        end = Offset(w * 0.95f, y),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }
            }

            else -> Unit
        }
    }
}

private fun step(start: Float, stop: Float, step: Float): Sequence<Float> = sequence {
    var current = start
    while (current <= stop) {
        yield(current)
        current += step
    }
}
