package com.chiezy.filemanager.data.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Curated lifestyle, aesthetic & pop-culture designer themes crafted for daily enjoyment,
 * each paired with custom static artwork, adaptive Light/Dark palettes, and bespoke card accents.
 */
enum class DesignerTheme(
    val id: String,
    val displayName: String,
    val tagline: String,
    val priceInr: Int,
    val isFree: Boolean = false,
    val cardCornerRadius: Dp = 16.dp,
    val cardBorderWidth: Dp = 0.8.dp,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewBackground: Color,
    val previewSurface: Color,
    val previewOnSurface: Color
) {
    CLASSIC(
        id = "CLASSIC",
        displayName = "Classic Material",
        tagline = "Clean, adaptive Material 3 design",
        priceInr = 0,
        isFree = true,
        cardCornerRadius = 16.dp,
        cardBorderWidth = 0.8.dp,
        previewPrimary = Color(0xFF1565C0),
        previewSecondary = Color(0xFF0288D1),
        previewBackground = Color(0xFFF6F8FC),
        previewSurface = Color(0xFFFFFFFF),
        previewOnSurface = Color(0xFF111827)
    ),

    // ── Beloved Trends & Lifestyle Collection (1–10) ──
    CHAMPAGNE_SILK(
        id = "CHAMPAGNE_SILK",
        displayName = "Cat",
        tagline = "Pink twilight kitty, rosy crescent moon & paw accents",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 22.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFFFF6B9D),
        previewSecondary = Color(0xFFFFB3CE),
        previewBackground = Color(0xFF1F0A16),
        previewSurface = Color(0xFF2E1222),
        previewOnSurface = Color(0xFFFFF0F7)
    ),
    SOLARIS_SUNSET(
        id = "SOLARIS_SUNSET",
        displayName = "Lofi Sunset",
        tagline = "Twilight rooftop haze, tangerine sun & chill study dusk",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 18.dp,
        cardBorderWidth = 1.1.dp,
        previewPrimary = Color(0xFFFF7A3D),
        previewSecondary = Color(0xFFFFC145),
        previewBackground = Color(0xFF160B1A),
        previewSurface = Color(0xFF241326),
        previewOnSurface = Color(0xFFFFF4ED)
    ),
    CYBER_HOLO(
        id = "CYBER_HOLO",
        displayName = "Retro 8-Bit Arcade",
        tagline = "Synthwave horizon grid, neon pixel heart & CRT glow",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 12.dp,
        cardBorderWidth = 1.2.dp,
        previewPrimary = Color(0xFF00F0FF),
        previewSecondary = Color(0xFFFF388A),
        previewBackground = Color(0xFF0B0824),
        previewSurface = Color(0xFF16103C),
        previewOnSurface = Color(0xFFF3F6FF)
    ),
    SAKURA_GLASS(
        id = "SAKURA_GLASS",
        displayName = "Sakura Kyoto",
        tagline = "Twilight cherry blossoms, warm lantern mist & blush pink",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 24.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFFF43F85),
        previewSecondary = Color(0xFFFF9AB8),
        previewBackground = Color(0xFF180912),
        previewSurface = Color(0xFF28101E),
        previewOnSurface = Color(0xFFFFF1F6)
    ),
    AMBER_FORGE(
        id = "AMBER_FORGE",
        displayName = "Rainy Coffeehouse",
        tagline = "Rain-beaded café window, golden streetlamps & roast amber",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 16.dp,
        cardBorderWidth = 1.1.dp,
        previewPrimary = Color(0xFFE07A38),
        previewSecondary = Color(0xFFF4B06A),
        previewBackground = Color(0xFF120B07),
        previewSurface = Color(0xFF21150E),
        previewOnSurface = Color(0xFFFFF4EC)
    ),
    CRIMSON_NOIR(
        id = "CRIMSON_NOIR",
        displayName = "Samurai Moon",
        tagline = "Scarlet harvest moon, Kyoto torii silhouette & sumi-e ink",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 14.dp,
        cardBorderWidth = 1.1.dp,
        previewPrimary = Color(0xFFFF2E55),
        previewSecondary = Color(0xFFFF758F),
        previewBackground = Color(0xFF0E0407),
        previewSurface = Color(0xFF1D0A10),
        previewOnSurface = Color(0xFFFFEFF3)
    ),
    OBSIDIAN_GOLD(
        id = "OBSIDIAN_GOLD",
        displayName = "Apex F1 Racing",
        tagline = "Woven twill carbon, pit-lane crimson & podium gold",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 14.dp,
        cardBorderWidth = 1.2.dp,
        previewPrimary = Color(0xFFE5C158),
        previewSecondary = Color(0xFFEF4444),
        previewBackground = Color(0xFF070709),
        previewSurface = Color(0xFF131317),
        previewOnSurface = Color(0xFFFAF6EB)
    ),
    ROYAL_EMERALD(
        id = "ROYAL_EMERALD",
        displayName = "Night Stadium",
        tagline = "Floodlit emerald turf nights, crisp chalk & trophy gold",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 18.dp,
        cardBorderWidth = 1.1.dp,
        previewPrimary = Color(0xFF10D48E),
        previewSecondary = Color(0xFFF5B041),
        previewBackground = Color(0xFF04140F),
        previewSurface = Color(0xFF0B241B),
        previewOnSurface = Color(0xFFECFDF5)
    ),
    ROSE_QUARTZ(
        id = "ROSE_QUARTZ",
        displayName = "Boba & Berry",
        tagline = "Whipped strawberry cream silk, boba pearls & sparkle stars",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 22.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFFE8799B),
        previewSecondary = Color(0xFFF8C6D6),
        previewBackground = Color(0xFF18080F),
        previewSurface = Color(0xFF28101A),
        previewOnSurface = Color(0xFFFFF0F5)
    ),
    CYBERPUNK_NEON(
        id = "CYBERPUNK_NEON",
        displayName = "Cyberpunk City",
        tagline = "Rain-slick midnight street bokeh, laser cyan & neon magenta",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 10.dp,
        cardBorderWidth = 1.3.dp,
        previewPrimary = Color(0xFF00F0FF),
        previewSecondary = Color(0xFFFF1E8A),
        previewBackground = Color(0xFF050411),
        previewSurface = Color(0xFF100E26),
        previewOnSurface = Color(0xFFECFBFF)
    ),

    // ── Lifestyle & Aesthetic Collection (11–20) ──
    MIDNIGHT_AURORA(
        id = "MIDNIGHT_AURORA",
        displayName = "Iceland Aurora",
        tagline = "Nordic northern lights dancing over snow-dusted fjords",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 20.dp,
        cardBorderWidth = 1.1.dp,
        previewPrimary = Color(0xFF00F5A0),
        previewSecondary = Color(0xFF8B5CF6),
        previewBackground = Color(0xFF040B14),
        previewSurface = Color(0xFF0C1826),
        previewOnSurface = Color(0xFFECFEFF)
    ),
    COSMIC_NEBULA(
        id = "COSMIC_NEBULA",
        displayName = "Space Explorer",
        tagline = "Orbital deep-space nebula clouds, moons & pinpoint stars",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 22.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFFB366FF),
        previewSecondary = Color(0xFF38D9FF),
        previewBackground = Color(0xFF080515),
        previewSurface = Color(0xFF140E29),
        previewOnSurface = Color(0xFFF5EEFF)
    ),
    SAGE_MINIMAL(
        id = "SAGE_MINIMAL",
        displayName = "Monstera Loft",
        tagline = "Botanical sunlit foliage relief & calm matte studio sage",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 22.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFF2DD47E),
        previewSecondary = Color(0xFFA3E635),
        previewBackground = Color(0xFF07130C),
        previewSurface = Color(0xFF102217),
        previewOnSurface = Color(0xFFECFDF3)
    ),
    MONOCHROME_LUXE(
        id = "MONOCHROME_LUXE",
        displayName = "Paper & Bookmark",
        tagline = "Dot-grid study notebook, clean ink contrast & crimson ribbon",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 10.dp,
        cardBorderWidth = 1.1.dp,
        previewPrimary = Color(0xFFFAFAFA),
        previewSecondary = Color(0xFFEF4444),
        previewBackground = Color(0xFF0C0D0F),
        previewSurface = Color(0xFF17181B),
        previewOnSurface = Color(0xFFFFFFFF)
    ),
    MATCHA_ZEN(
        id = "MATCHA_ZEN",
        displayName = "Matcha Latte",
        tagline = "Ceremonial Uji matcha cream swirl & toasted warm oat-gold",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 24.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFF84CC16),
        previewSecondary = Color(0xFFEAB308),
        previewBackground = Color(0xFF0B1208),
        previewSurface = Color(0xFF152110),
        previewOnSurface = Color(0xFFF4FBE8)
    ),
    GRAPHITE_STUDIO(
        id = "GRAPHITE_STUDIO",
        displayName = "Pro Gamer HUD",
        tagline = "Anodized hex armor bezel, optic reticle & stealth amber",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 12.dp,
        cardBorderWidth = 1.1.dp,
        previewPrimary = Color(0xFFFF9F1C),
        previewSecondary = Color(0xFFCBD5E1),
        previewBackground = Color(0xFF0B0D11),
        previewSurface = Color(0xFF171A21),
        previewOnSurface = Color(0xFFF8FAFC)
    ),
    AZURE_DIAMOND(
        id = "AZURE_DIAMOND",
        displayName = "Tropical Lagoon",
        tagline = "Moonlit coconut palms, turquoise cove ripples & sapphire night",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 20.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFF38BDF8),
        previewSecondary = Color(0xFF60A5FA),
        previewBackground = Color(0xFF040D22),
        previewSurface = Color(0xFF0B1C3E),
        previewOnSurface = Color(0xFFEFF6FF)
    ),
    ARCTIC_FROST(
        id = "ARCTIC_FROST",
        displayName = "Arctic Glacier",
        tagline = "Crystal ice caverns, polar mint glow & sub-zero serenity",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 20.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFF22D3EE),
        previewSecondary = Color(0xFF2DD4BF),
        previewBackground = Color(0xFF04101A),
        previewSurface = Color(0xFF0A1D2E),
        previewOnSurface = Color(0xFFEAF7FF)
    ),
    AMETHYST_VELVET(
        id = "AMETHYST_VELVET",
        displayName = "Celestial Crystal",
        tagline = "Sparkling violet amethyst geode & starry midnight twilight",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 20.dp,
        cardBorderWidth = 1.1.dp,
        previewPrimary = Color(0xFFD946EF),
        previewSecondary = Color(0xFFA78BFA),
        previewBackground = Color(0xFF12061A),
        previewSurface = Color(0xFF210E2E),
        previewOnSurface = Color(0xFFFAF0FF)
    ),
    OCEAN_ABYSS(
        id = "OCEAN_ABYSS",
        displayName = "Coral Reef Dive",
        tagline = "Deep underwater sunlight beams & bioluminescent coral glow",
        priceInr = 99,
        isFree = false,
        cardCornerRadius = 22.dp,
        cardBorderWidth = 1.dp,
        previewPrimary = Color(0xFF06B6D4),
        previewSecondary = Color(0xFFFB7185),
        previewBackground = Color(0xFF020F17),
        previewSurface = Color(0xFF071E2C),
        previewOnSurface = Color(0xFFE6FCFF)
    );

    companion object {
        fun fromId(id: String?): DesignerTheme {
            return entries.firstOrNull { it.id == id } ?: CLASSIC
        }
    }
}
