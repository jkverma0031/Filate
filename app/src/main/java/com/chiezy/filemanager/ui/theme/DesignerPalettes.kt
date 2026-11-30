package com.chiezy.filemanager.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.data.model.DesignerTheme

enum class ThemeOrnament {
    NONE,
    SAKURA_PETAL,
    GOLD_FILIGREE,
    CYBER_BRACKETS,
    AURORA_SHEEN,
    SOLAR_FLARE,
    FROST_CRYSTAL,
    RUBY_SLASH,
    STARLIGHT,
    LEAF_VEIN,
    TECH_TICKS,
    AURORA_WAVE,
    DIAMOND_FACET,
    PRISM_SHARD,
    SWISS_GRID,
    BAMBOO_RING,
    CAT_PAW,
    PIXEL_ARCADE
}

data class ThemeStyle(
    val designerTheme: DesignerTheme = DesignerTheme.CLASSIC,
    val cardCornerRadius: Dp = 16.dp,
    val cardBorderWidth: Dp = 0.8.dp,
    val cardBorderColor: Color = Color(0x3364748B),
    val gradientStart: Color = Color(0xFF1565C0),
    val gradientEnd: Color = Color(0xFF0288D1),
    val tileShape: Shape = RoundedCornerShape(16.dp),
    val iconContainerShape: Shape = RoundedCornerShape(12.dp),
    val tileColors: List<Color> = emptyList(),
    val folderTint: Color = Color(0xFFF5A623),
    val ornamentType: ThemeOrnament = ThemeOrnament.NONE
) {
    /**
     * Static specular highlight border that gives cards a milled-glass / chamfered-metal rim
     * without animation or runtime layout overhead.
     */
    fun bevelBorderBrush(accentOverride: Color? = null): Brush {
        if (designerTheme == DesignerTheme.CLASSIC) {
            return Brush.linearGradient(listOf(cardBorderColor, cardBorderColor))
        }
        val lead = accentOverride ?: gradientStart
        return Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.28f),
                lead.copy(alpha = 0.52f),
                gradientEnd.copy(alpha = 0.24f)
            )
        )
    }
}

fun DesignerTheme.craftBadge(): String = when (this) {
    DesignerTheme.CLASSIC -> "ADAPTIVE"
    DesignerTheme.OBSIDIAN_GOLD -> "F1 RACING"
    DesignerTheme.CYBERPUNK_NEON -> "NEON CITY"
    DesignerTheme.ROYAL_EMERALD -> "STADIUM"
    DesignerTheme.SAKURA_GLASS -> "KYOTO SPRING"
    DesignerTheme.SOLARIS_SUNSET -> "LOFI CHILL"
    DesignerTheme.ARCTIC_FROST -> "ALPINE ICE"
    DesignerTheme.CRIMSON_NOIR -> "SAMURAI INK"
    DesignerTheme.COSMIC_NEBULA -> "SPACE"
    DesignerTheme.SAGE_MINIMAL -> "PLANT LOFT"
    DesignerTheme.GRAPHITE_STUDIO -> "ESPORTS"
    DesignerTheme.MIDNIGHT_AURORA -> "ICELAND"
    DesignerTheme.CHAMPAGNE_SILK -> "PINK KITTY"
    DesignerTheme.AMETHYST_VELVET -> "CELESTIAL"
    DesignerTheme.AZURE_DIAMOND -> "TROPICAL"
    DesignerTheme.AMBER_FORGE -> "COZY CAFÉ"
    DesignerTheme.OCEAN_ABYSS -> "CORAL REEF"
    DesignerTheme.ROSE_QUARTZ -> "BOBA MILK"
    DesignerTheme.CYBER_HOLO -> "8-BIT ARCADE"
    DesignerTheme.MONOCHROME_LUXE -> "NOTEBOOK"
    DesignerTheme.MATCHA_ZEN -> "MATCHA"
}

val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle() }

data class ResolvedDesignerTheme(
    val colorScheme: ColorScheme,
    val isDark: Boolean,
    val style: ThemeStyle,
    val windowBackgroundColor: Color = colorScheme.background
)

fun resolveDesignerTheme(
    theme: DesignerTheme,
    isDarkMode: Boolean,
    classicFallback: ColorScheme
): ResolvedDesignerTheme {
    return when (theme) {
        DesignerTheme.CLASSIC -> ResolvedDesignerTheme(
            colorScheme = classicFallback,
            isDark = isDarkMode,
            style = ThemeStyle(
                designerTheme = DesignerTheme.CLASSIC,
                cardCornerRadius = theme.cardCornerRadius,
                cardBorderWidth = theme.cardBorderWidth,
                cardBorderColor = classicFallback.outlineVariant.copy(alpha = 0.45f),
                gradientStart = classicFallback.primary,
                gradientEnd = classicFallback.secondary,
                tileShape = RoundedCornerShape(theme.cardCornerRadius),
                iconContainerShape = RoundedCornerShape(12.dp),
                tileColors = emptyList(),
                folderTint = Color(0xFFF5A623),
                ornamentType = ThemeOrnament.NONE
            )
        )

        DesignerTheme.OBSIDIAN_GOLD -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFFD4AF37),
                    onPrimary = Color(0xFF1A1400),
                    primaryContainer = Color(0xFF332806),
                    onPrimaryContainer = Color(0xFFF6DF8E),
                    secondary = Color(0xFFF3D578),
                    onSecondary = Color(0xFF1F1800),
                    secondaryContainer = Color(0xFF282210),
                    onSecondaryContainer = Color(0xFFF9E8B2),
                    tertiary = Color(0xFFC0A062),
                    onTertiary = Color(0xFF181205),
                    background = Color.Transparent,
                    onBackground = Color(0xFFF7F3E8),
                    surface = Color(0xFF0D0D11),
                    onSurface = Color(0xFFF7F3E8),
                    surfaceVariant = Color(0xCC1B1B22),
                    onSurfaceVariant = Color(0xFFB8AF9C),
                    surfaceContainerLowest = Color(0xAA060608),
                    surfaceContainerLow = Color(0xB8111116),
                    surfaceContainer = Color(0xC416161C),
                    surfaceContainerHigh = Color(0xE81E1E26),
                    surfaceContainerHighest = Color(0xF0262630),
                    outline = Color(0xFF5A4C24),
                    outlineVariant = Color(0xFF3D3318),
                    error = Color(0xFFFF6B6B),
                    onError = Color(0xFF2B0000)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF9C7A1C),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFDF0C2),
                    onPrimaryContainer = Color(0xFF2E2200),
                    secondary = Color(0xFFB78B20),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFAF1D6),
                    onSecondaryContainer = Color(0xFF362800),
                    background = Color.Transparent,
                    onBackground = Color(0xFF1E1A12),
                    surface = Color(0xFFF5EFE0),
                    onSurface = Color(0xFF1E1A12),
                    surfaceContainerLow = Color(0xC8FAF6EC),
                    surfaceContainer = Color(0xD8F5EFE2),
                    surfaceContainerHigh = Color(0xEBEDE4D0),
                    outlineVariant = Color(0xFFDCC999)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF070709) else Color(0xFFFAF6EC),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x55D4AF37),
                    gradientStart = Color(0xFFD4AF37),
                    gradientEnd = Color(0xFF9C7A1C),
                    tileShape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 6.dp,
                        bottomEnd = 20.dp,
                        bottomStart = 6.dp
                    ),
                    iconContainerShape = CutCornerShape(10.dp),
                    tileColors = listOf(
                        Color(0xFFD4AF37),
                        Color(0xFFF3D578),
                        Color(0xFFE59866),
                        Color(0xFFE6C200),
                        Color(0xFFC0A062),
                        Color(0xFFD6CFC2)
                    ),
                    folderTint = Color(0xFFD4AF37),
                    ornamentType = ThemeOrnament.GOLD_FILIGREE
                )
            )
        }

        DesignerTheme.CYBERPUNK_NEON -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFF00E5FF),
                    onPrimary = Color(0xFF001F26),
                    primaryContainer = Color(0xFF003B4A),
                    onPrimaryContainer = Color(0xFFB8F6FF),
                    secondary = Color(0xFFFF2A85),
                    onSecondary = Color(0xFF2B0014),
                    secondaryContainer = Color(0xFF4A0827),
                    onSecondaryContainer = Color(0xFFFFC1DB),
                    tertiary = Color(0xFFA855F7),
                    onTertiary = Color(0xFF1D0036),
                    background = Color.Transparent,
                    onBackground = Color(0xFFEAF8FF),
                    surface = Color(0xFF0C0A1E),
                    onSurface = Color(0xFFEAF8FF),
                    surfaceVariant = Color(0xCC181536),
                    onSurfaceVariant = Color(0xFF9EA8D8),
                    surfaceContainerLowest = Color(0xAA050410),
                    surfaceContainerLow = Color(0xB8100E24),
                    surfaceContainer = Color(0xC4151330),
                    surfaceContainerHigh = Color(0xE81E1B42),
                    surfaceContainerHighest = Color(0xF0272354),
                    outline = Color(0xFF00B8D4),
                    outlineVariant = Color(0xFF312B66),
                    error = Color(0xFFFF3366),
                    onError = Color(0xFF2B000B)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0088A8),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFD6F7FF),
                    onPrimaryContainer = Color(0xFF002A36),
                    secondary = Color(0xFFD81B60),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFFDCE8),
                    onSecondaryContainer = Color(0xFF3D0019),
                    tertiary = Color(0xFF7C3AED),
                    onTertiary = Color.White,
                    background = Color.Transparent,
                    onBackground = Color(0xFF14122B),
                    surface = Color(0xFFE6EEFF),
                    onSurface = Color(0xFF14122B),
                    surfaceContainerLow = Color(0xC8EFF4FF),
                    surfaceContainer = Color(0xD8E7EEFF),
                    surfaceContainerHigh = Color(0xEBDBE5FF),
                    outlineVariant = Color(0xFFB5C7F7)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF070614) else Color(0xFFF0F4FF),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x6600E5FF),
                    gradientStart = Color(0xFF00E5FF),
                    gradientEnd = Color(0xFFFF2A85),
                    tileShape = CutCornerShape(
                        topStart = 14.dp,
                        topEnd = 4.dp,
                        bottomEnd = 14.dp,
                        bottomStart = 4.dp
                    ),
                    iconContainerShape = CutCornerShape(8.dp),
                    tileColors = listOf(
                        Color(0xFF00E5FF),
                        Color(0xFFFF2A85),
                        Color(0xFFA855F7),
                        Color(0xFF00FFA3),
                        Color(0xFF38BDF8),
                        Color(0xFFFF5E7E)
                    ),
                    folderTint = Color(0xFF00B8D4),
                    ornamentType = ThemeOrnament.CYBER_BRACKETS
                )
            )
        }

        DesignerTheme.ROYAL_EMERALD -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFF10B981),
                    onPrimary = Color(0xFF002418),
                    primaryContainer = Color(0xFF064E3B),
                    onPrimaryContainer = Color(0xFFA7F3D0),
                    secondary = Color(0xFFF59E0B),
                    onSecondary = Color(0xFF241600),
                    secondaryContainer = Color(0xFF452B04),
                    onSecondaryContainer = Color(0xFFFDE68A),
                    background = Color.Transparent,
                    onBackground = Color(0xFFEBFDF5),
                    surface = Color(0xFF082018),
                    onSurface = Color(0xFFEBFDF5),
                    surfaceContainerLowest = Color(0xAA04120D),
                    surfaceContainerLow = Color(0xB80A261D),
                    surfaceContainer = Color(0xC40E3025),
                    surfaceContainerHigh = Color(0xE8143C2F),
                    surfaceContainerHighest = Color(0xF01A4A3A),
                    outline = Color(0xFF10B981),
                    outlineVariant = Color(0xFF1D4D3D)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF059669),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFD1FAE5),
                    onPrimaryContainer = Color(0xFF022C22),
                    secondary = Color(0xFFD97706),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFEF3C7),
                    onSecondaryContainer = Color(0xFF451A03),
                    background = Color.Transparent,
                    onBackground = Color(0xFF052E1E),
                    surface = Color(0xFFD9F7E8),
                    onSurface = Color(0xFF052E1E),
                    surfaceContainerLow = Color(0xB8E8F8F0),
                    surfaceContainer = Color(0xC8DCF5E9),
                    surfaceContainerHigh = Color(0xEBCEF0E0),
                    outlineVariant = Color(0xFFA7F3D0)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF051812) else Color(0xFFF0FBF6),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x4D10B981),
                    gradientStart = Color(0xFF059669),
                    gradientEnd = Color(0xFFD97706),
                    tileShape = RoundedCornerShape(theme.cardCornerRadius),
                    iconContainerShape = CutCornerShape(9.dp),
                    tileColors = if (isDarkMode) {
                        listOf(
                            Color(0xFF10B981),
                            Color(0xFFF59E0B),
                            Color(0xFF2DD4BF),
                            Color(0xFF34D399),
                            Color(0xFFFBBF24),
                            Color(0xFF6EE7B7)
                        )
                    } else {
                        listOf(
                            Color(0xFF059669),
                            Color(0xFFD97706),
                            Color(0xFF0D9488),
                            Color(0xFF047857),
                            Color(0xFFB45309),
                            Color(0xFF10B981)
                        )
                    },
                    folderTint = if (isDarkMode) Color(0xFF10B981) else Color(0xFF059669),
                    ornamentType = ThemeOrnament.AURORA_SHEEN
                )
            )
        }

        DesignerTheme.SAKURA_GLASS -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFFF472B6),
                    onPrimary = Color(0xFF33061D),
                    primaryContainer = Color(0xFF5E1338),
                    onPrimaryContainer = Color(0xFFFBCFE8),
                    secondary = Color(0xFFFB7185),
                    onSecondary = Color(0xFF330510),
                    secondaryContainer = Color(0xFF5C1124),
                    onSecondaryContainer = Color(0xFFFFD4DC),
                    background = Color.Transparent,
                    onBackground = Color(0xFFFFF1F6),
                    surface = Color(0xFF1E0F17),
                    onSurface = Color(0xFFFFF1F6),
                    surfaceContainerLowest = Color(0xAA12080D),
                    surfaceContainerLow = Color(0xB824131C),
                    surfaceContainer = Color(0xC42D1723),
                    surfaceContainerHigh = Color(0xE8381E2C),
                    surfaceContainerHighest = Color(0xF0442536),
                    outlineVariant = Color(0xFF5C2D46)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFDB2777),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFCE7F3),
                    onPrimaryContainer = Color(0xFF500724),
                    secondary = Color(0xFFF43F5E),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFFE4E6),
                    onSecondaryContainer = Color(0xFF4C0519),
                    background = Color.Transparent,
                    onBackground = Color(0xFF3B1124),
                    surface = Color(0xFFFFE4EE),
                    onSurface = Color(0xFF3B1124),
                    surfaceContainerLow = Color(0xB8FFEDF3),
                    surfaceContainer = Color(0xC8FFE4EE),
                    surfaceContainerHigh = Color(0xEBFED7E6),
                    outlineVariant = Color(0xFFF9A8D4)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF160B11) else Color(0xFFFFF4F7),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x55EC4899),
                    gradientStart = Color(0xFFEC4899),
                    gradientEnd = Color(0xFFFB7185),
                    tileShape = RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 12.dp,
                        bottomEnd = 24.dp,
                        bottomStart = 12.dp
                    ),
                    iconContainerShape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 6.dp,
                        bottomEnd = 18.dp,
                        bottomStart = 18.dp
                    ),
                    tileColors = if (isDarkMode) {
                        listOf(
                            Color(0xFFF472B6),
                            Color(0xFFFB7185),
                            Color(0xFFF9A8D4),
                            Color(0xFFE879F9),
                            Color(0xFFFDA4AF),
                            Color(0xFFC084FC)
                        )
                    } else {
                        listOf(
                            Color(0xFFDB2777),
                            Color(0xFFE11D48),
                            Color(0xFFEC4899),
                            Color(0xFFC026D3),
                            Color(0xFFF43F5E),
                            Color(0xFF9333EA)
                        )
                    },
                    folderTint = if (isDarkMode) Color(0xFFEC4899) else Color(0xFFDB2777),
                    ornamentType = ThemeOrnament.SAKURA_PETAL
                )
            )
        }

        DesignerTheme.SOLARIS_SUNSET -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFFFF6B35),
                    onPrimary = Color(0xFF2B0A00),
                    primaryContainer = Color(0xFF571D07),
                    onPrimaryContainer = Color(0xFFFFD8C8),
                    secondary = Color(0xFFFFB627),
                    onSecondary = Color(0xFF261700),
                    secondaryContainer = Color(0xFF4A2E04),
                    onSecondaryContainer = Color(0xFFFFE4AD),
                    background = Color.Transparent,
                    onBackground = Color(0xFFFFF3EB),
                    surface = Color(0xFF1C0E09),
                    onSurface = Color(0xFFFFF3EB),
                    surfaceContainerLowest = Color(0xAA100604),
                    surfaceContainerLow = Color(0xB822110B),
                    surfaceContainer = Color(0xC42B160F),
                    surfaceContainerHigh = Color(0xE8361D14),
                    surfaceContainerHighest = Color(0xF0422419),
                    outlineVariant = Color(0xFF5E2F1E)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFE65100),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFFE0B2),
                    onPrimaryContainer = Color(0xFF3E1400),
                    secondary = Color(0xFFF59E0B),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFEF3C7),
                    onSecondaryContainer = Color(0xFF451A03),
                    background = Color.Transparent,
                    onBackground = Color(0xFF2E1206),
                    surface = Color(0xFFFFE6D4),
                    onSurface = Color(0xFF2E1206),
                    surfaceContainerLow = Color(0xB8FFEFE6),
                    surfaceContainer = Color(0xC8FFE6D6),
                    surfaceContainerHigh = Color(0xEBFFDCC5),
                    outlineVariant = Color(0xFFFFB78A)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF140906) else Color(0xFFFFF8F3),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x55FF6B35),
                    gradientStart = Color(0xFFFF6B35),
                    gradientEnd = Color(0xFFFFB627),
                    tileShape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomEnd = 10.dp,
                        bottomStart = 10.dp
                    ),
                    iconContainerShape = CircleShape,
                    tileColors = if (isDarkMode) {
                        listOf(
                            Color(0xFFFF6B35),
                            Color(0xFFFFB627),
                            Color(0xFFFF8C42),
                            Color(0xFFFB7185),
                            Color(0xFFF59E0B),
                            Color(0xFFFF5252)
                        )
                    } else {
                        listOf(
                            Color(0xFFE65100),
                            Color(0xFFD97706),
                            Color(0xFFEA580C),
                            Color(0xFFE11D48),
                            Color(0xFFB45309),
                            Color(0xFFDC2626)
                        )
                    },
                    folderTint = if (isDarkMode) Color(0xFFFF6B35) else Color(0xFFE65100),
                    ornamentType = ThemeOrnament.SOLAR_FLARE
                )
            )
        }

        DesignerTheme.ARCTIC_FROST -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFF38BDF8),
                    onPrimary = Color(0xFF021B29),
                    primaryContainer = Color(0xFF0C3650),
                    onPrimaryContainer = Color(0xFFD6F2FF),
                    secondary = Color(0xFF2DD4BF),
                    onSecondary = Color(0xFF02201C),
                    secondaryContainer = Color(0xFF0D3B35),
                    onSecondaryContainer = Color(0xFFCCFBF1),
                    background = Color.Transparent,
                    onBackground = Color(0xFFEAF6FF),
                    surface = Color(0xFF0A1B29),
                    onSurface = Color(0xFFEAF6FF),
                    surfaceContainerLowest = Color(0xAA050F18),
                    surfaceContainerLow = Color(0xB80E2335),
                    surfaceContainer = Color(0xC4132C42),
                    surfaceContainerHigh = Color(0xE8193852),
                    surfaceContainerHighest = Color(0xF0204564),
                    outlineVariant = Color(0xFF224E70)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0284C7),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE0F2FE),
                    onPrimaryContainer = Color(0xFF072B42),
                    secondary = Color(0xFF0D9488),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFCCFBF1),
                    onSecondaryContainer = Color(0xFF042F2E),
                    background = Color.Transparent,
                    onBackground = Color(0xFF0B2235),
                    surface = Color(0xFFDCF2FF),
                    onSurface = Color(0xFF0B2235),
                    surfaceContainerLow = Color(0xB8EEF8FF),
                    surfaceContainer = Color(0xC8E1F3FF),
                    surfaceContainerHigh = Color(0xEBD2ECFF),
                    outlineVariant = Color(0xFF93D5FB)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF06131E) else Color(0xFFF2FAFF),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x5538BDF8),
                    gradientStart = Color(0xFF38BDF8),
                    gradientEnd = Color(0xFF2DD4BF),
                    tileShape = CutCornerShape(
                        topStart = 16.dp,
                        topEnd = 8.dp,
                        bottomEnd = 16.dp,
                        bottomStart = 8.dp
                    ),
                    iconContainerShape = CutCornerShape(10.dp),
                    tileColors = if (isDarkMode) {
                        listOf(
                            Color(0xFF38BDF8),
                            Color(0xFF2DD4BF),
                            Color(0xFF60A5FA),
                            Color(0xFF818CF8),
                            Color(0xFF22D3EE),
                            Color(0xFF7DD3FC)
                        )
                    } else {
                        listOf(
                            Color(0xFF0284C7),
                            Color(0xFF0D9488),
                            Color(0xFF2563EB),
                            Color(0xFF4F46E5),
                            Color(0xFF0891B2),
                            Color(0xFF0369A1)
                        )
                    },
                    folderTint = if (isDarkMode) Color(0xFF38BDF8) else Color(0xFF0284C7),
                    ornamentType = ThemeOrnament.FROST_CRYSTAL
                )
            )
        }

        DesignerTheme.CRIMSON_NOIR -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFFF43F5E),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFF4C0F1C),
                    onPrimaryContainer = Color(0xFFFFD9E0),
                    secondary = Color(0xFFFB7185),
                    onSecondary = Color(0xFF2E070F),
                    secondaryContainer = Color(0xFF3B1019),
                    onSecondaryContainer = Color(0xFFFFE4E9),
                    background = Color.Transparent,
                    onBackground = Color(0xFFFFEFF2),
                    surface = Color(0xFF16080C),
                    onSurface = Color(0xFFFFEFF2),
                    surfaceContainerLowest = Color(0xAA0C0406),
                    surfaceContainerLow = Color(0xB81E0B10),
                    surfaceContainer = Color(0xC4260F16),
                    surfaceContainerHigh = Color(0xE832141D),
                    surfaceContainerHighest = Color(0xF03E1A25),
                    outlineVariant = Color(0xFF5A1E2D)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFE11D48),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFFDCE3),
                    onPrimaryContainer = Color(0xFF420614),
                    secondary = Color(0xFFFB7185),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFFFE8ED),
                    onSecondaryContainer = Color(0xFF4C0F1C),
                    background = Color.Transparent,
                    onBackground = Color(0xFF2E0A12),
                    surface = Color(0xFFFFE3E9),
                    onSurface = Color(0xFF2E0A12),
                    surfaceContainerLow = Color(0xC8FFF1F4),
                    surfaceContainer = Color(0xD8FFE6EC),
                    surfaceContainerHigh = Color(0xEBFFD9E2),
                    outlineVariant = Color(0xFFF9B4C2)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF100508) else Color(0xFFFFF4F6),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x55F43F5E),
                    gradientStart = Color(0xFFF43F5E),
                    gradientEnd = Color(0xFFFB7185),
                    tileShape = CutCornerShape(
                        topStart = 4.dp,
                        topEnd = 14.dp,
                        bottomEnd = 4.dp,
                        bottomStart = 14.dp
                    ),
                    iconContainerShape = CutCornerShape(
                        topStart = 4.dp,
                        topEnd = 12.dp,
                        bottomEnd = 4.dp,
                        bottomStart = 12.dp
                    ),
                    tileColors = listOf(
                        Color(0xFFF43F5E),
                        Color(0xFFFB7185),
                        Color(0xFFE11D48),
                        Color(0xFFFF6B6B),
                        Color(0xFFF59E0B),
                        Color(0xFFFDA4AF)
                    ),
                    folderTint = Color(0xFFE11D48),
                    ornamentType = ThemeOrnament.RUBY_SLASH
                )
            )
        }

        DesignerTheme.COSMIC_NEBULA -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFFA855F7),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFF361557),
                    onPrimaryContainer = Color(0xFFF0D9FF),
                    secondary = Color(0xFF38BDF8),
                    onSecondary = Color(0xFF041C2C),
                    secondaryContainer = Color(0xFF132D4A),
                    onSecondaryContainer = Color(0xFFD6F2FF),
                    background = Color.Transparent,
                    onBackground = Color(0xFFF5EFFF),
                    surface = Color(0xFF120C22),
                    onSurface = Color(0xFFF5EFFF),
                    surfaceContainerLowest = Color(0xAA090614),
                    surfaceContainerLow = Color(0xB818112E),
                    surfaceContainer = Color(0xC420173B),
                    surfaceContainerHigh = Color(0xE82A1E4D),
                    surfaceContainerHighest = Color(0xF035265E),
                    outlineVariant = Color(0xFF473073)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF7E22CE),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFF3E8FF),
                    onPrimaryContainer = Color(0xFF2E0B4E),
                    secondary = Color(0xFF0284C7),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFE0F2FE),
                    onSecondaryContainer = Color(0xFF072B42),
                    background = Color.Transparent,
                    onBackground = Color(0xFF1E1038),
                    surface = Color(0xFFECE2FF),
                    onSurface = Color(0xFF1E1038),
                    surfaceContainerLow = Color(0xC8F4EEFF),
                    surfaceContainer = Color(0xD8ECE2FF),
                    surfaceContainerHigh = Color(0xEBE2D4FF),
                    outlineVariant = Color(0xFFCBB2F8)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF0B0718) else Color(0xFFF5F0FF),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x55A855F7),
                    gradientStart = Color(0xFFA855F7),
                    gradientEnd = Color(0xFF38BDF8),
                    tileShape = RoundedCornerShape(theme.cardCornerRadius),
                    iconContainerShape = CircleShape,
                    tileColors = listOf(
                        Color(0xFFA855F7),
                        Color(0xFF38BDF8),
                        Color(0xFFEC4899),
                        Color(0xFF818CF8),
                        Color(0xFF2DD4BF),
                        Color(0xFFC084FC)
                    ),
                    folderTint = Color(0xFFA855F7),
                    ornamentType = ThemeOrnament.STARLIGHT
                )
            )
        }

        DesignerTheme.SAGE_MINIMAL -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFF4ADE80),
                    onPrimary = Color(0xFF052410),
                    primaryContainer = Color(0xFF143D22),
                    onPrimaryContainer = Color(0xFFD1FAE5),
                    secondary = Color(0xFFA3E635),
                    onSecondary = Color(0xFF152404),
                    secondaryContainer = Color(0xFF263B0F),
                    onSecondaryContainer = Color(0xFFECFCCB),
                    background = Color.Transparent,
                    onBackground = Color(0xFFECFDF3),
                    surface = Color(0xFF0D1E13),
                    onSurface = Color(0xFFECFDF3),
                    surfaceContainerLowest = Color(0xAA07110B),
                    surfaceContainerLow = Color(0xB8122619),
                    surfaceContainer = Color(0xC4183121),
                    surfaceContainerHigh = Color(0xE81F3E2A),
                    surfaceContainerHighest = Color(0xF0274D35),
                    outlineVariant = Color(0xFF2D593D)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF15803D),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFDCFCE7),
                    onPrimaryContainer = Color(0xFF052E16),
                    secondary = Color(0xFF65A30D),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFECFCCB),
                    onSecondaryContainer = Color(0xFF1A2E05),
                    background = Color.Transparent,
                    onBackground = Color(0xFF0C2615),
                    surface = Color(0xFFE1F7E8),
                    onSurface = Color(0xFF0C2615),
                    surfaceContainerLow = Color(0xB8F1FDF5),
                    surfaceContainer = Color(0xC8E4FAEC),
                    surfaceContainerHigh = Color(0xEBD6F5E1),
                    outlineVariant = Color(0xFF9EE6B8)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF0A160E) else Color(0xFFF4FBF6),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x5522C55E),
                    gradientStart = Color(0xFF22C55E),
                    gradientEnd = Color(0xFF84CC16),
                    tileShape = RoundedCornerShape(
                        topStart = 26.dp,
                        topEnd = 10.dp,
                        bottomEnd = 26.dp,
                        bottomStart = 10.dp
                    ),
                    iconContainerShape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 6.dp,
                        bottomEnd = 18.dp,
                        bottomStart = 6.dp
                    ),
                    tileColors = if (isDarkMode) {
                        listOf(
                            Color(0xFF4ADE80),
                            Color(0xFFA3E635),
                            Color(0xFF34D399),
                            Color(0xFF2DD4BF),
                            Color(0xFF86EFAC),
                            Color(0xFFD9B44A)
                        )
                    } else {
                        listOf(
                            Color(0xFF15803D),
                            Color(0xFF65A30D),
                            Color(0xFF059669),
                            Color(0xFF0D9488),
                            Color(0xFF16A34A),
                            Color(0xFFA16207)
                        )
                    },
                    folderTint = if (isDarkMode) Color(0xFF22C55E) else Color(0xFF15803D),
                    ornamentType = ThemeOrnament.LEAF_VEIN
                )
            )
        }

        DesignerTheme.GRAPHITE_STUDIO -> {
            val scheme = if (isDarkMode) {
                darkColorScheme(
                    primary = Color(0xFFF59E0B),
                    onPrimary = Color(0xFF1F1400),
                    primaryContainer = Color(0xFF422B05),
                    onPrimaryContainer = Color(0xFFFEF3C7),
                    secondary = Color(0xFF94A3B8),
                    onSecondary = Color(0xFF0F172A),
                    secondaryContainer = Color(0xFF262D38),
                    onSecondaryContainer = Color(0xFFE2E8F0),
                    background = Color.Transparent,
                    onBackground = Color(0xFFF1F5F9),
                    surface = Color(0xFF14171D),
                    onSurface = Color(0xFFF1F5F9),
                    surfaceContainerLowest = Color(0xAA0A0C0F),
                    surfaceContainerLow = Color(0xB81A1D24),
                    surfaceContainer = Color(0xC421252E),
                    surfaceContainerHigh = Color(0xE8292E3A),
                    surfaceContainerHighest = Color(0xF0323846),
                    outlineVariant = Color(0xFF3E4656)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFD97706),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFEF3C7),
                    onPrimaryContainer = Color(0xFF422006),
                    secondary = Color(0xFF475569),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFE2E8F0),
                    onSecondaryContainer = Color(0xFF0F172A),
                    background = Color.Transparent,
                    onBackground = Color(0xFF111827),
                    surface = Color(0xFFE2E8F0),
                    onSurface = Color(0xFF111827),
                    surfaceContainerLow = Color(0xC8F1F5F9),
                    surfaceContainer = Color(0xD8E2E8F0),
                    surfaceContainerHigh = Color(0xEBD4DCE6),
                    outlineVariant = Color(0xFFCBD5E1)
                )
            }
            ResolvedDesignerTheme(
                colorScheme = scheme,
                isDark = isDarkMode,
                windowBackgroundColor = if (isDarkMode) Color(0xFF0E1014) else Color(0xFFF1F5F9),
                style = ThemeStyle(
                    designerTheme = theme,
                    cardCornerRadius = theme.cardCornerRadius,
                    cardBorderWidth = theme.cardBorderWidth,
                    cardBorderColor = Color(0x55F59E0B),
                    gradientStart = Color(0xFFF59E0B),
                    gradientEnd = Color(0xFF94A3B8),
                    tileShape = CutCornerShape(10.dp),
                    iconContainerShape = CutCornerShape(6.dp),
                    tileColors = listOf(
                        Color(0xFFF59E0B),
                        Color(0xFF94A3B8),
                        Color(0xFF60A5FA),
                        Color(0xFFFB923C),
                        Color(0xFF38BDF8),
                        Color(0xFFCBD5E1)
                    ),
                    folderTint = Color(0xFFFF9F1C),
                    ornamentType = ThemeOrnament.TECH_TICKS
                )
            )
        }

        // ── 10 New Atelier Luxury Themes ──
        DesignerTheme.MIDNIGHT_AURORA -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFF00F5A0),
            darkSecondary = Color(0xFF8B5CF6),
            darkBg = Color(0xFF040B14),
            darkSurface = Color(0xFF0A1624),
            lightPrimary = Color(0xFF059669),
            lightSecondary = Color(0xFF6D28D9),
            lightBg = Color(0xFFECFDF7),
            lightSurface = Color(0xFFE0F7F0),
            tileShape = RoundedCornerShape(20.dp),
            iconShape = RoundedCornerShape(14.dp),
            ornament = ThemeOrnament.AURORA_WAVE
        )

        DesignerTheme.CHAMPAGNE_SILK -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFFFF6B9D),
            darkSecondary = Color(0xFFFFB3CE),
            darkBg = Color(0xFF1F0A16),
            darkSurface = Color(0xFF2E1222),
            lightPrimary = Color(0xFFD92672),
            lightSecondary = Color(0xFFF472B6),
            lightBg = Color(0xFFFFF0F7),
            lightSurface = Color(0xFFFFE2EE),
            tileShape = RoundedCornerShape(22.dp),
            iconShape = CircleShape,
            ornament = ThemeOrnament.CAT_PAW
        )

        DesignerTheme.AMETHYST_VELVET -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFFD946EF),
            darkSecondary = Color(0xFFA78BFA),
            darkBg = Color(0xFF100518),
            darkSurface = Color(0xFF1E0C2B),
            lightPrimary = Color(0xFFA21CAF),
            lightSecondary = Color(0xFF7C3AED),
            lightBg = Color(0xFFFCF4FF),
            lightSurface = Color(0xFFF6E8FF),
            tileShape = RoundedCornerShape(20.dp),
            iconShape = RoundedCornerShape(14.dp),
            ornament = ThemeOrnament.DIAMOND_FACET
        )

        DesignerTheme.AZURE_DIAMOND -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFF3B82F6),
            darkSecondary = Color(0xFF60A5FA),
            darkBg = Color(0xFF040B1D),
            darkSurface = Color(0xFF0A1734),
            lightPrimary = Color(0xFF1D4ED8),
            lightSecondary = Color(0xFF0284C7),
            lightBg = Color(0xFFEFF6FF),
            lightSurface = Color(0xFFDBEAFE),
            tileShape = RoundedCornerShape(20.dp),
            iconShape = CircleShape,
            ornament = ThemeOrnament.AURORA_WAVE
        )

        DesignerTheme.AMBER_FORGE -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFFE07A38),
            darkSecondary = Color(0xFFF4A261),
            darkBg = Color(0xFF120B07),
            darkSurface = Color(0xFF20140D),
            lightPrimary = Color(0xFFC2410C),
            lightSecondary = Color(0xFFD97706),
            lightBg = Color(0xFFFFF7ED),
            lightSurface = Color(0xFFFFEDD5),
            tileShape = RoundedCornerShape(16.dp),
            iconShape = RoundedCornerShape(12.dp),
            ornament = ThemeOrnament.AURORA_SHEEN
        )

        DesignerTheme.OCEAN_ABYSS -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFF06B6D4),
            darkSecondary = Color(0xFFFB7185),
            darkBg = Color(0xFF020F17),
            darkSurface = Color(0xFF071D2A),
            lightPrimary = Color(0xFF0891B2),
            lightSecondary = Color(0xFFE11D48),
            lightBg = Color(0xFFECFEFF),
            lightSurface = Color(0xFFCFFAFE),
            tileShape = RoundedCornerShape(22.dp),
            iconShape = CircleShape,
            ornament = ThemeOrnament.AURORA_WAVE
        )

        DesignerTheme.ROSE_QUARTZ -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFFE8799B),
            darkSecondary = Color(0xFFF3B8C8),
            darkBg = Color(0xFF16070D),
            darkSurface = Color(0xFF250D17),
            lightPrimary = Color(0xFFBE185D),
            lightSecondary = Color(0xFFE11D48),
            lightBg = Color(0xFFFFF1F5),
            lightSurface = Color(0xFFFFE4EC),
            tileShape = RoundedCornerShape(20.dp),
            iconShape = RoundedCornerShape(14.dp),
            ornament = ThemeOrnament.SAKURA_PETAL
        )

        DesignerTheme.CYBER_HOLO -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFF5EEAD4),
            darkSecondary = Color(0xFFC084FC),
            darkBg = Color(0xFF080A12),
            darkSurface = Color(0xFF121626),
            lightPrimary = Color(0xFF0D9488),
            lightSecondary = Color(0xFF9333EA),
            lightBg = Color(0xFFF3F6FF),
            lightSurface = Color(0xFFE6ECFF),
            tileShape = RoundedCornerShape(12.dp),
            iconShape = RoundedCornerShape(8.dp),
            ornament = ThemeOrnament.PIXEL_ARCADE
        )

        DesignerTheme.MONOCHROME_LUXE -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFFFAFAFA),
            darkSecondary = Color(0xFFEF4444),
            darkBg = Color(0xFF050505),
            darkSurface = Color(0xFF121212),
            lightPrimary = Color(0xFF111111),
            lightSecondary = Color(0xFFDC2626),
            lightBg = Color(0xFFF8F8F8),
            lightSurface = Color(0xFFEEEEEE),
            tileShape = RoundedCornerShape(8.dp),
            iconShape = RoundedCornerShape(6.dp),
            ornament = ThemeOrnament.SWISS_GRID
        )

        DesignerTheme.MATCHA_ZEN -> buildAtelierTheme(
            theme = theme,
            isDarkMode = isDarkMode,
            darkPrimary = Color(0xFF84CC16),
            darkSecondary = Color(0xFFEAB308),
            darkBg = Color(0xFF0B1208),
            darkSurface = Color(0xFF152110),
            lightPrimary = Color(0xFF4D7C0F),
            lightSecondary = Color(0xFFCA8A04),
            lightBg = Color(0xFFF7FEE7),
            lightSurface = Color(0xFFECFCCB),
            tileShape = RoundedCornerShape(24.dp),
            iconShape = CircleShape,
            ornament = ThemeOrnament.BAMBOO_RING
        )
    }
}

private fun buildAtelierTheme(
    theme: DesignerTheme,
    isDarkMode: Boolean,
    darkPrimary: Color,
    darkSecondary: Color,
    darkBg: Color,
    darkSurface: Color,
    lightPrimary: Color,
    lightSecondary: Color,
    lightBg: Color,
    lightSurface: Color,
    tileShape: Shape,
    iconShape: Shape,
    ornament: ThemeOrnament
): ResolvedDesignerTheme {
    val scheme = if (isDarkMode) {
        darkColorScheme(
            primary = darkPrimary,
            onPrimary = darkBg,
            primaryContainer = darkPrimary.copy(alpha = 0.22f),
            onPrimaryContainer = darkPrimary,
            secondary = darkSecondary,
            onSecondary = darkBg,
            secondaryContainer = darkSecondary.copy(alpha = 0.20f),
            onSecondaryContainer = darkSecondary,
            background = Color.Transparent,
            onBackground = Color(0xFFF8FAFC),
            surface = darkSurface,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = darkSurface.copy(alpha = 0.85f),
            onSurfaceVariant = Color(0xFFCBD5E1),
            surfaceContainerLowest = darkBg.copy(alpha = 0.66f),
            surfaceContainerLow = darkSurface.copy(alpha = 0.72f),
            surfaceContainer = darkSurface.copy(alpha = 0.78f),
            surfaceContainerHigh = darkSurface.copy(alpha = 0.85f),
            surfaceContainerHighest = darkSurface.copy(alpha = 0.92f),
            outlineVariant = darkPrimary.copy(alpha = 0.28f)
        )
    } else {
        lightColorScheme(
            primary = lightPrimary,
            onPrimary = Color.White,
            primaryContainer = lightPrimary.copy(alpha = 0.14f),
            onPrimaryContainer = lightPrimary,
            secondary = lightSecondary,
            onSecondary = Color.White,
            secondaryContainer = lightSecondary.copy(alpha = 0.14f),
            onSecondaryContainer = lightSecondary,
            background = Color.Transparent,
            onBackground = Color(0xFF111827),
            surface = lightSurface,
            onSurface = Color(0xFF111827),
            surfaceVariant = lightSurface.copy(alpha = 0.85f),
            onSurfaceVariant = Color(0xFF475569),
            surfaceContainerLow = Color.White.copy(alpha = 0.82f),
            surfaceContainer = lightSurface.copy(alpha = 0.86f),
            surfaceContainerHigh = lightSurface.copy(alpha = 0.94f),
            outlineVariant = lightPrimary.copy(alpha = 0.24f)
        )
    }
    val activePrimary = if (isDarkMode) darkPrimary else lightPrimary
    val activeSecondary = if (isDarkMode) darkSecondary else lightSecondary
    return ResolvedDesignerTheme(
        colorScheme = scheme,
        isDark = isDarkMode,
        windowBackgroundColor = if (isDarkMode) darkBg else lightBg,
        style = ThemeStyle(
            designerTheme = theme,
            cardCornerRadius = theme.cardCornerRadius,
            cardBorderWidth = theme.cardBorderWidth,
            cardBorderColor = activePrimary.copy(alpha = 0.36f),
            gradientStart = activePrimary,
            gradientEnd = activeSecondary,
            tileShape = tileShape,
            iconContainerShape = iconShape,
            tileColors = listOf(
                activePrimary,
                activeSecondary,
                activePrimary.copy(alpha = 0.85f),
                activeSecondary.copy(alpha = 0.85f),
                activePrimary,
                activeSecondary
            ),
            folderTint = activePrimary,
            ornamentType = ornament
        )
    )
}
