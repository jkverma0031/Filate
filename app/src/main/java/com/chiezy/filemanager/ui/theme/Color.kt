package com.chiezy.filemanager.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.chiezy.filemanager.data.model.AccentColor

data class AccentPalette(
    val light: ColorScheme,
    val dark: ColorScheme
)

fun getAccentPalette(accent: AccentColor): AccentPalette = when (accent) {
    AccentColor.DYNAMIC -> oceanBluePalette // Fallback when dynamic not active
    AccentColor.OCEAN_BLUE -> oceanBluePalette
    AccentColor.EMERALD_GREEN -> emeraldGreenPalette
    AccentColor.SUNSET_ORANGE -> sunsetOrangePalette
    AccentColor.ROYAL_PURPLE -> royalPurplePalette
    AccentColor.CRIMSON_RED -> crimsonRedPalette
    AccentColor.MONOCHROME -> monochromePalette
    AccentColor.SOLAR_GOLD -> solarGoldPalette
}

// ──────────────── 1. Deep Ocean (Ocean Blue) ────────────────
private val oceanBluePalette = AccentPalette(
    light = lightColorScheme(
        primary = Color(0xFF1565C0),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD1E4FF),
        onPrimaryContainer = Color(0xFF001D36),
        secondary = Color(0xFF0288D1),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFC7E7FF),
        onSecondaryContainer = Color(0xFF001E30),
        tertiary = Color(0xFF00796B),
        onTertiary = Color.White,
        background = Color(0xFFF6F9FE),
        onBackground = Color(0xFF13171F),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF13171F),
        surfaceContainer = Color(0xFFF0F4FA),
        surfaceContainerHigh = Color(0xFFE8EEF7),
        surfaceContainerHighest = Color(0xFFDFE6F2),
        outline = Color(0xFF6E798A)
    ),
    dark = darkColorScheme(
        primary = Color(0xFF90CAF9),
        onPrimary = Color(0xFF003258),
        primaryContainer = Color(0xFF0D47A1),
        onPrimaryContainer = Color(0xFFD1E4FF),
        secondary = Color(0xFF81D4FA),
        onSecondary = Color(0xFF00344F),
        secondaryContainer = Color(0xFF0277BD),
        onSecondaryContainer = Color(0xFFC7E7FF),
        tertiary = Color(0xFF80CBC4),
        onTertiary = Color(0xFF003730),
        background = Color(0xFF0B111A),
        onBackground = Color(0xFFE2E7F0),
        surface = Color(0xFF0F1724),
        onSurface = Color(0xFFE2E7F0),
        surfaceContainer = Color(0xFF152030),
        surfaceContainerHigh = Color(0xFF1B293E),
        surfaceContainerHighest = Color(0xFF22334D),
        outline = Color(0xFF7E8B9E)
    )
)

// ──────────────── 2. Nordic Forest (Emerald Green) ────────────────
private val emeraldGreenPalette = AccentPalette(
    light = lightColorScheme(
        primary = Color(0xFF2E7D32),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFB9F6CA),
        onPrimaryContainer = Color(0xFF002204),
        secondary = Color(0xFF388E3C),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFC8E6C9),
        onSecondaryContainer = Color(0xFF0B200C),
        tertiary = Color(0xFF558B2F),
        onTertiary = Color.White,
        background = Color(0xFFF5FAF5),
        onBackground = Color(0xFF131A14),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF131A14),
        surfaceContainer = Color(0xFFEBF3EC),
        surfaceContainerHigh = Color(0xFFE2EDE4),
        surfaceContainerHighest = Color(0xFFD8E6DB),
        outline = Color(0xFF6E7D70)
    ),
    dark = darkColorScheme(
        primary = Color(0xFFA5D6A7),
        onPrimary = Color(0xFF00390B),
        primaryContainer = Color(0xFF1B5E20),
        onPrimaryContainer = Color(0xFFB9F6CA),
        secondary = Color(0xFF81C784),
        onSecondary = Color(0xFF0E3812),
        secondaryContainer = Color(0xFF2E7D32),
        onSecondaryContainer = Color(0xFFC8E6C9),
        tertiary = Color(0xFFAED581),
        onTertiary = Color(0xFF223805),
        background = Color(0xFF0B140D),
        onBackground = Color(0xFFE0EBE2),
        surface = Color(0xFF101B12),
        onSurface = Color(0xFFE0EBE2),
        surfaceContainer = Color(0xFF16251A),
        surfaceContainerHigh = Color(0xFF1C2E21),
        surfaceContainerHighest = Color(0xFF243B2B),
        outline = Color(0xFF7D8F80)
    )
)

// ──────────────── 3. Sunset Horizon (Sunset Orange) ────────────────
private val sunsetOrangePalette = AccentPalette(
    light = lightColorScheme(
        primary = Color(0xFFD84315),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFCCBC),
        onPrimaryContainer = Color(0xFF330900),
        secondary = Color(0xFFF57C00),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFE0B2),
        onSecondaryContainer = Color(0xFF2B1300),
        tertiary = Color(0xFFE65100),
        onTertiary = Color.White,
        background = Color(0xFFFFF8F6),
        onBackground = Color(0xFF1F1511),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1F1511),
        surfaceContainer = Color(0xFFF8EDE8),
        surfaceContainerHigh = Color(0xFFF2E3DC),
        surfaceContainerHighest = Color(0xFFEAD8D0),
        outline = Color(0xFF8B736B)
    ),
    dark = darkColorScheme(
        primary = Color(0xFFFFAB91),
        onPrimary = Color(0xFF4E1600),
        primaryContainer = Color(0xFFBF360C),
        onPrimaryContainer = Color(0xFFFFCCBC),
        secondary = Color(0xFFFFB74D),
        onSecondary = Color(0xFF452000),
        secondaryContainer = Color(0xFFE65100),
        onSecondaryContainer = Color(0xFFFFE0B2),
        tertiary = Color(0xFFFFCC80),
        onTertiary = Color(0xFF4A2800),
        background = Color(0xFF170F0B),
        onBackground = Color(0xFFF0E3DE),
        surface = Color(0xFF1F1510),
        onSurface = Color(0xFFF0E3DE),
        surfaceContainer = Color(0xFF2B1D16),
        surfaceContainerHigh = Color(0xFF36251D),
        surfaceContainerHighest = Color(0xFF422E25),
        outline = Color(0xFF9E847B)
    )
)

// ──────────────── 4. Cyberpunk Neon (Royal Purple) ────────────────
private val royalPurplePalette = AccentPalette(
    light = lightColorScheme(
        primary = Color(0xFF7B1FA2),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE1BEE7),
        onPrimaryContainer = Color(0xFF2E0042),
        secondary = Color(0xFFAB47BC),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFF3E5F5),
        onSecondaryContainer = Color(0xFF280630),
        tertiary = Color(0xFFC2185B),
        onTertiary = Color.White,
        background = Color(0xFFFAF6FC),
        onBackground = Color(0xFF1A131E),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1A131E),
        surfaceContainer = Color(0xFFF2EAF7),
        surfaceContainerHigh = Color(0xFFEADFEF),
        surfaceContainerHighest = Color(0xFFE1D3E7),
        outline = Color(0xFF7E6F84)
    ),
    dark = darkColorScheme(
        primary = Color(0xFFCE93D8),
        onPrimary = Color(0xFF42005E),
        primaryContainer = Color(0xFF6A1B9A),
        onPrimaryContainer = Color(0xFFE1BEE7),
        secondary = Color(0xFFE1BEE7),
        onSecondary = Color(0xFF3B0B47),
        secondaryContainer = Color(0xFF8E24AA),
        onSecondaryContainer = Color(0xFFF3E5F5),
        tertiary = Color(0xFFF48FB1),
        onTertiary = Color(0xFF4A001F),
        background = Color(0xFF120B16),
        onBackground = Color(0xFFEAE2ED),
        surface = Color(0xFF18101D),
        onSurface = Color(0xFFEAE2ED),
        surfaceContainer = Color(0xFF23172B),
        surfaceContainerHigh = Color(0xFF2D1F36),
        surfaceContainerHighest = Color(0xFF382743),
        outline = Color(0xFF907F96)
    )
)

// ──────────────── 5. Crimson Elegance (Crimson Red) ────────────────
private val crimsonRedPalette = AccentPalette(
    light = lightColorScheme(
        primary = Color(0xFFC62828),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFCDD2),
        onPrimaryContainer = Color(0xFF410002),
        secondary = Color(0xFFD32F2F),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFEBEE),
        onSecondaryContainer = Color(0xFF360002),
        tertiary = Color(0xFF880E4F),
        onTertiary = Color.White,
        background = Color(0xFFFFF7F7),
        onBackground = Color(0xFF1F1212),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1F1212),
        surfaceContainer = Color(0xFFF7EBEB),
        surfaceContainerHigh = Color(0xFFEFDFDF),
        surfaceContainerHighest = Color(0xFFE6D2D2),
        outline = Color(0xFF8C7171)
    ),
    dark = darkColorScheme(
        primary = Color(0xFFEF9A9A),
        onPrimary = Color(0xFF5B0005),
        primaryContainer = Color(0xFFB71C1C),
        onPrimaryContainer = Color(0xFFFFCDD2),
        secondary = Color(0xFFFFCDD2),
        onSecondary = Color(0xFF4F0004),
        secondaryContainer = Color(0xFFC62828),
        onSecondaryContainer = Color(0xFFFFEBEE),
        tertiary = Color(0xFFF48FB1),
        onTertiary = Color(0xFF4A001F),
        background = Color(0xFF150B0B),
        onBackground = Color(0xFFEFE2E2),
        surface = Color(0xFF1D1010),
        onSurface = Color(0xFFEFE2E2),
        surfaceContainer = Color(0xFF281717),
        surfaceContainerHigh = Color(0xFF341F1F),
        surfaceContainerHighest = Color(0xFF402727),
        outline = Color(0xFF9F8383)
    )
)

// ──────────────── 6. Monochrome Slate (Minimalist) ────────────────
private val monochromePalette = AccentPalette(
    light = lightColorScheme(
        primary = Color(0xFF37474F),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFCFD8DC),
        onPrimaryContainer = Color(0xFF10171B),
        secondary = Color(0xFF546E7A),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFECEFF1),
        onSecondaryContainer = Color(0xFF182226),
        tertiary = Color(0xFF263238),
        onTertiary = Color.White,
        background = Color(0xFFF8F9FA),
        onBackground = Color(0xFF181C1E),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF181C1E),
        surfaceContainer = Color(0xFFEFF1F3),
        surfaceContainerHigh = Color(0xFFE6E8EB),
        surfaceContainerHighest = Color(0xFFDDE0E3),
        outline = Color(0xFF70787D)
    ),
    dark = darkColorScheme(
        primary = Color(0xFFB0BEC5),
        onPrimary = Color(0xFF1C272C),
        primaryContainer = Color(0xFF263238),
        onPrimaryContainer = Color(0xFFCFD8DC),
        secondary = Color(0xFF90A4AE),
        onSecondary = Color(0xFF192429),
        secondaryContainer = Color(0xFF37474F),
        onSecondaryContainer = Color(0xFFECEFF1),
        tertiary = Color(0xFFECEFF1),
        onTertiary = Color(0xFF263238),
        background = Color(0xFF0F1113),
        onBackground = Color(0xFFE3E6E8),
        surface = Color(0xFF14171A),
        onSurface = Color(0xFFE3E6E8),
        surfaceContainer = Color(0xFF1C2024),
        surfaceContainerHigh = Color(0xFF242A2F),
        surfaceContainerHighest = Color(0xFF2D343B),
        outline = Color(0xFF828C91)
    )
)

// ──────────────── 7. Solar Bronze (Solar Gold) ────────────────
private val solarGoldPalette = AccentPalette(
    light = lightColorScheme(
        primary = Color(0xFFB78103),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE082),
        onPrimaryContainer = Color(0xFF332300),
        secondary = Color(0xFF8D6E63),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD7CCC8),
        onSecondaryContainer = Color(0xFF291B16),
        tertiary = Color(0xFFD4A373),
        onTertiary = Color.Black,
        background = Color(0xFFFFFDF8),
        onBackground = Color(0xFF1C1914),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1C1914),
        surfaceContainer = Color(0xFFF7F2E7),
        surfaceContainerHigh = Color(0xFFF0EADC),
        surfaceContainerHighest = Color(0xFFE8E0CF),
        outline = Color(0xFF857969)
    ),
    dark = darkColorScheme(
        primary = Color(0xFFFFD54F),
        onPrimary = Color(0xFF452F00),
        primaryContainer = Color(0xFF7A5700),
        onPrimaryContainer = Color(0xFFFFE082),
        secondary = Color(0xFFBCAAA4),
        onSecondary = Color(0xFF32231E),
        secondaryContainer = Color(0xFF6D4C41),
        onSecondaryContainer = Color(0xFFD7CCC8),
        tertiary = Color(0xFFFFE0B2),
        onTertiary = Color(0xFF472A00),
        background = Color(0xFF13100B),
        onBackground = Color(0xFFECE5DB),
        surface = Color(0xFF1A1610),
        onSurface = Color(0xFFECE5DB),
        surfaceContainer = Color(0xFF252018),
        surfaceContainerHigh = Color(0xFF302A20),
        surfaceContainerHighest = Color(0xFF3B3428),
        outline = Color(0xFF988C7C)
    )
)
