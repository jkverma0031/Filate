package com.chiezy.filemanager.data.model

enum class ThemeMode(val displayName: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AccentColor(
    val displayName: String,
    val subtitle: String,
    val primaryColor: Long,
    val secondaryColor: Long,
    val surfaceColor: Long
) {
    DYNAMIC(
        displayName = "Material You",
        subtitle = "Dynamic wallpaper colors",
        primaryColor = 0xFF6750A4,
        secondaryColor = 0xFF625B71,
        surfaceColor = 0xFF1C1B1F
    ),
    OCEAN_BLUE(
        displayName = "Deep Ocean",
        subtitle = "Navy, azure & cool slate",
        primaryColor = 0xFF1565C0,
        secondaryColor = 0xFF0288D1,
        surfaceColor = 0xFF0F172A
    ),
    EMERALD_GREEN(
        displayName = "Nordic Forest",
        subtitle = "Pine, sage & moss green",
        primaryColor = 0xFF2E7D32,
        secondaryColor = 0xFF43A047,
        surfaceColor = 0xFF0F1A12
    ),
    SUNSET_ORANGE(
        displayName = "Sunset Horizon",
        subtitle = "Terracotta, amber & gold",
        primaryColor = 0xFFD84315,
        secondaryColor = 0xFFF57C00,
        surfaceColor = 0xFF1C140E
    ),
    ROYAL_PURPLE(
        displayName = "Cyberpunk Neon",
        subtitle = "Electric violet & magenta",
        primaryColor = 0xFF7B1FA2,
        secondaryColor = 0xFFAB47BC,
        surfaceColor = 0xFF170F1E
    ),
    CRIMSON_RED(
        displayName = "Crimson Elegance",
        subtitle = "Ruby red & warm charcoal",
        primaryColor = 0xFFC62828,
        secondaryColor = 0xFFD32F2F,
        surfaceColor = 0xFF1C1010
    ),
    MONOCHROME(
        displayName = "Monochrome Slate",
        subtitle = "Minimalist titanium & black",
        primaryColor = 0xFF455A64,
        secondaryColor = 0xFF607D8B,
        surfaceColor = 0xFF121417
    ),
    SOLAR_GOLD(
        displayName = "Solar Bronze",
        subtitle = "Warm honey & desert bronze",
        primaryColor = 0xFFB78103,
        secondaryColor = 0xFFD4A373,
        surfaceColor = 0xFF19150E
    )
}

data class ThemeConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.OCEAN_BLUE,
    val designerTheme: DesignerTheme = DesignerTheme.CLASSIC
)
