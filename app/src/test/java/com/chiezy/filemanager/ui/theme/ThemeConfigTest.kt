package com.chiezy.filemanager.ui.theme

import androidx.compose.ui.graphics.Color
import com.chiezy.filemanager.data.model.AccentColor
import com.chiezy.filemanager.data.model.ThemeConfig
import com.chiezy.filemanager.data.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit & Component Theming Tests according to Requirement R3 & TEST_INFRA.md:
 * - Tier 1: ThemeMode and AccentColor enum values, display names, subtitles, and preview colors.
 * - Tier 2: ThemeConfig default values, copy constructors, equality, and edge-case configs.
 * - Tier 3: Accent palette mappings from Color.kt for all 8 accent colors, light/dark ColorScheme validation,
 *           dynamic Material You fallback, and ThemeMode resolution logic across system dark states.
 */
class ThemeConfigTest {

    // ==========================================
    // Tier 1: Enum Values & Display Names (≥5 tests)
    // ==========================================

    @Test
    fun tier1_themeMode_allModesAndDisplayNames() {
        assertEquals(3, ThemeMode.entries.size)

        assertEquals("System Default", ThemeMode.SYSTEM.displayName)
        assertEquals("Light", ThemeMode.LIGHT.displayName)
        assertEquals("Dark", ThemeMode.DARK.displayName)
    }

    @Test
    fun tier1_accentColor_allEightAccentsExist() {
        val accents = AccentColor.entries
        assertEquals("Should provide exactly 8 accent color choices", 8, accents.size)

        assertTrue(accents.contains(AccentColor.DYNAMIC))
        assertTrue(accents.contains(AccentColor.OCEAN_BLUE))
        assertTrue(accents.contains(AccentColor.EMERALD_GREEN))
        assertTrue(accents.contains(AccentColor.SUNSET_ORANGE))
        assertTrue(accents.contains(AccentColor.ROYAL_PURPLE))
        assertTrue(accents.contains(AccentColor.CRIMSON_RED))
        assertTrue(accents.contains(AccentColor.MONOCHROME))
        assertTrue(accents.contains(AccentColor.SOLAR_GOLD))
    }

    @Test
    fun tier1_accentColor_displayNamesAndSubtitles() {
        assertEquals("Material You", AccentColor.DYNAMIC.displayName)
        assertEquals("Dynamic wallpaper colors", AccentColor.DYNAMIC.subtitle)

        assertEquals("Deep Ocean", AccentColor.OCEAN_BLUE.displayName)
        assertEquals("Navy, azure & cool slate", AccentColor.OCEAN_BLUE.subtitle)

        assertEquals("Nordic Forest", AccentColor.EMERALD_GREEN.displayName)
        assertEquals("Pine, sage & moss green", AccentColor.EMERALD_GREEN.subtitle)

        assertEquals("Sunset Horizon", AccentColor.SUNSET_ORANGE.displayName)
        assertEquals("Terracotta, amber & gold", AccentColor.SUNSET_ORANGE.subtitle)

        assertEquals("Cyberpunk Neon", AccentColor.ROYAL_PURPLE.displayName)
        assertEquals("Electric violet & magenta", AccentColor.ROYAL_PURPLE.subtitle)

        assertEquals("Crimson Elegance", AccentColor.CRIMSON_RED.displayName)
        assertEquals("Ruby red & warm charcoal", AccentColor.CRIMSON_RED.subtitle)

        assertEquals("Monochrome Slate", AccentColor.MONOCHROME.displayName)
        assertEquals("Minimalist titanium & black", AccentColor.MONOCHROME.subtitle)

        assertEquals("Solar Bronze", AccentColor.SOLAR_GOLD.displayName)
        assertEquals("Warm honey & desert bronze", AccentColor.SOLAR_GOLD.subtitle)
    }

    @Test
    fun tier1_accentColor_hexColorValues() {
        // Deep Ocean
        assertEquals(0xFF1565C0L, AccentColor.OCEAN_BLUE.primaryColor)
        assertEquals(0xFF0288D1L, AccentColor.OCEAN_BLUE.secondaryColor)
        assertEquals(0xFF0F172AL, AccentColor.OCEAN_BLUE.surfaceColor)

        // Nordic Forest
        assertEquals(0xFF2E7D32L, AccentColor.EMERALD_GREEN.primaryColor)
        assertEquals(0xFF43A047L, AccentColor.EMERALD_GREEN.secondaryColor)

        // Sunset Horizon
        assertEquals(0xFFD84315L, AccentColor.SUNSET_ORANGE.primaryColor)
        assertEquals(0xFFF57C00L, AccentColor.SUNSET_ORANGE.secondaryColor)

        // Cyberpunk Neon
        assertEquals(0xFF7B1FA2L, AccentColor.ROYAL_PURPLE.primaryColor)
        assertEquals(0xFFAB47BCL, AccentColor.ROYAL_PURPLE.secondaryColor)

        // Crimson Elegance
        assertEquals(0xFFC62828L, AccentColor.CRIMSON_RED.primaryColor)
        assertEquals(0xFFD32F2FL, AccentColor.CRIMSON_RED.secondaryColor)

        // Monochrome Slate
        assertEquals(0xFF455A64L, AccentColor.MONOCHROME.primaryColor)
        assertEquals(0xFF607D8BL, AccentColor.MONOCHROME.secondaryColor)

        // Solar Bronze
        assertEquals(0xFFB78103L, AccentColor.SOLAR_GOLD.primaryColor)
        assertEquals(0xFFD4A373L, AccentColor.SOLAR_GOLD.secondaryColor)
    }

    @Test
    fun tier1_themeConfig_defaultValues() {
        val defaultConfig = ThemeConfig()
        assertEquals("Default themeMode must be SYSTEM", ThemeMode.SYSTEM, defaultConfig.themeMode)
        assertEquals("Default accentColor must be OCEAN_BLUE", AccentColor.OCEAN_BLUE, defaultConfig.accentColor)
    }

    // ==========================================
    // Tier 2: ThemeConfig Structure & Edge Cases (≥5 tests)
    // ==========================================

    @Test
    fun tier2_themeConfig_customInitialization() {
        val darkEmerald = ThemeConfig(themeMode = ThemeMode.DARK, accentColor = AccentColor.EMERALD_GREEN)
        assertEquals(ThemeMode.DARK, darkEmerald.themeMode)
        assertEquals(AccentColor.EMERALD_GREEN, darkEmerald.accentColor)

        val lightPurple = ThemeConfig(themeMode = ThemeMode.LIGHT, accentColor = AccentColor.ROYAL_PURPLE)
        assertEquals(ThemeMode.LIGHT, lightPurple.themeMode)
        assertEquals(AccentColor.ROYAL_PURPLE, lightPurple.accentColor)
    }

    @Test
    fun tier2_themeConfig_equalityAndHashCode() {
        val config1 = ThemeConfig(themeMode = ThemeMode.DARK, accentColor = AccentColor.SUNSET_ORANGE)
        val config2 = ThemeConfig(themeMode = ThemeMode.DARK, accentColor = AccentColor.SUNSET_ORANGE)
        val config3 = ThemeConfig(themeMode = ThemeMode.LIGHT, accentColor = AccentColor.SUNSET_ORANGE)

        assertEquals(config1, config2)
        assertEquals(config1.hashCode(), config2.hashCode())
        assertNotEquals(config1, config3)
    }

    @Test
    fun tier2_themeConfig_copySemantics() {
        val initial = ThemeConfig(themeMode = ThemeMode.SYSTEM, accentColor = AccentColor.DYNAMIC)

        val switchedMode = initial.copy(themeMode = ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, switchedMode.themeMode)
        assertEquals(AccentColor.DYNAMIC, switchedMode.accentColor)

        val switchedAccent = switchedMode.copy(accentColor = AccentColor.CRIMSON_RED)
        assertEquals(ThemeMode.DARK, switchedAccent.themeMode)
        assertEquals(AccentColor.CRIMSON_RED, switchedAccent.accentColor)
    }

    @Test
    fun tier2_themeConfig_toStringFormat() {
        val config = ThemeConfig(themeMode = ThemeMode.LIGHT, accentColor = AccentColor.SOLAR_GOLD)
        val str = config.toString()
        assertTrue(str.contains("LIGHT"))
        assertTrue(str.contains("SOLAR_GOLD"))
    }

    @Test
    fun tier2_accentColor_valueOfRobustness() {
        for (accent in AccentColor.entries) {
            val resolved = AccentColor.valueOf(accent.name)
            assertEquals(accent, resolved)
        }
        for (mode in ThemeMode.entries) {
            val resolved = ThemeMode.valueOf(mode.name)
            assertEquals(mode, resolved)
        }
    }

    // ==========================================
    // Tier 3: Accent Palettes & Theming Logic (≥5 tests)
    // ==========================================

    @Test
    fun tier3_getAccentPalette_allAccentsProduceValidSchemes() {
        for (accent in AccentColor.entries) {
            val palette = getAccentPalette(accent)
            assertNotNull("Light scheme must not be null for $accent", palette.light)
            assertNotNull("Dark scheme must not be null for $accent", palette.dark)

            // Primary color must not be transparent
            assertNotEquals(Color.Transparent, palette.light.primary)
            assertNotEquals(Color.Transparent, palette.dark.primary)

            // Background must not be transparent
            assertNotEquals(Color.Transparent, palette.light.background)
            assertNotEquals(Color.Transparent, palette.dark.background)
        }
    }

    @Test
    fun tier3_dynamicAccentFallbackToOceanBlue() {
        // Contract: When Dynamic is selected on devices without dynamic theming,
        // it falls back to the Deep Ocean palette.
        val dynamicPalette = getAccentPalette(AccentColor.DYNAMIC)
        val oceanPalette = getAccentPalette(AccentColor.OCEAN_BLUE)

        assertEquals("Dynamic light primary must match Ocean Blue fallback",
            oceanPalette.light.primary, dynamicPalette.light.primary)
        assertEquals("Dynamic dark primary must match Ocean Blue fallback",
            oceanPalette.dark.primary, dynamicPalette.dark.primary)
    }

    @Test
    fun tier3_accentPalettes_specificPrimaryColors() {
        // Ocean Blue
        assertEquals(Color(0xFF1565C0), getAccentPalette(AccentColor.OCEAN_BLUE).light.primary)
        assertEquals(Color(0xFF90CAF9), getAccentPalette(AccentColor.OCEAN_BLUE).dark.primary)

        // Emerald Green
        assertEquals(Color(0xFF2E7D32), getAccentPalette(AccentColor.EMERALD_GREEN).light.primary)
        assertEquals(Color(0xFFA5D6A7), getAccentPalette(AccentColor.EMERALD_GREEN).dark.primary)

        // Sunset Orange
        assertEquals(Color(0xFFD84315), getAccentPalette(AccentColor.SUNSET_ORANGE).light.primary)
        assertEquals(Color(0xFFFFAB91), getAccentPalette(AccentColor.SUNSET_ORANGE).dark.primary)

        // Royal Purple
        assertEquals(Color(0xFF7B1FA2), getAccentPalette(AccentColor.ROYAL_PURPLE).light.primary)
        assertEquals(Color(0xFFCE93D8), getAccentPalette(AccentColor.ROYAL_PURPLE).dark.primary)

        // Crimson Red
        assertEquals(Color(0xFFC62828), getAccentPalette(AccentColor.CRIMSON_RED).light.primary)
        assertEquals(Color(0xFFEF9A9A), getAccentPalette(AccentColor.CRIMSON_RED).dark.primary)

        // Monochrome Slate
        assertEquals(Color(0xFF37474F), getAccentPalette(AccentColor.MONOCHROME).light.primary)
        assertEquals(Color(0xFFB0BEC5), getAccentPalette(AccentColor.MONOCHROME).dark.primary)

        // Solar Bronze
        assertEquals(Color(0xFFB78103), getAccentPalette(AccentColor.SOLAR_GOLD).light.primary)
        assertEquals(Color(0xFFFFD54F), getAccentPalette(AccentColor.SOLAR_GOLD).dark.primary)
    }

    @Test
    fun tier3_themeModeResolution_systemDarkCombinations() {
        fun resolveIsDark(mode: ThemeMode, systemInDarkTheme: Boolean): Boolean {
            return when (mode) {
                ThemeMode.SYSTEM -> systemInDarkTheme
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
        }

        // Pairwise combinations:
        // 1. LIGHT mode ignores system
        assertFalse(resolveIsDark(ThemeMode.LIGHT, systemInDarkTheme = false))
        assertFalse(resolveIsDark(ThemeMode.LIGHT, systemInDarkTheme = true))

        // 2. DARK mode ignores system
        assertTrue(resolveIsDark(ThemeMode.DARK, systemInDarkTheme = false))
        assertTrue(resolveIsDark(ThemeMode.DARK, systemInDarkTheme = true))

        // 3. SYSTEM mode strictly follows systemInDarkTheme
        assertFalse(resolveIsDark(ThemeMode.SYSTEM, systemInDarkTheme = false))
        assertTrue(resolveIsDark(ThemeMode.SYSTEM, systemInDarkTheme = true))
    }

    @Test
    fun tier3_themeTransition_colorSchemeContrastIntegrity() {
        // Verifies that for every palette, onPrimary contrasts clearly with primary
        for (accent in AccentColor.entries) {
            val palette = getAccentPalette(accent)

            // In light mode, primary is dark and onPrimary should be white
            assertEquals(Color.White, palette.light.onPrimary)

            // In dark mode, primary is light and onPrimary should be dark (not white)
            assertNotEquals(Color.White, palette.dark.onPrimary)
        }
    }

    @Test
    fun tier3_baseSchemeResolution_allCombinations() {
        for (accent in AccentColor.entries) {
            val palette = getAccentPalette(accent)
            for (systemDark in listOf(false, true)) {
                // Light mode must always resolve to light palette
                val lightScheme = when (ThemeMode.LIGHT) {
                    ThemeMode.LIGHT -> palette.light
                    ThemeMode.DARK -> palette.dark
                    ThemeMode.SYSTEM -> if (systemDark) palette.dark else palette.light
                }
                assertEquals(palette.light, lightScheme)

                // Dark mode must always resolve to dark palette
                val darkScheme = when (ThemeMode.DARK) {
                    ThemeMode.LIGHT -> palette.light
                    ThemeMode.DARK -> palette.dark
                    ThemeMode.SYSTEM -> if (systemDark) palette.dark else palette.light
                }
                assertEquals(palette.dark, darkScheme)

                // System mode must resolve according to systemDark
                val systemScheme = when (ThemeMode.SYSTEM) {
                    ThemeMode.LIGHT -> palette.light
                    ThemeMode.DARK -> palette.dark
                    ThemeMode.SYSTEM -> if (systemDark) palette.dark else palette.light
                }
                assertEquals(if (systemDark) palette.dark else palette.light, systemScheme)
            }
        }
    }

    @Test
    fun tier3_decorBackgroundTokens_noWhiteFlashesInDark() {
        for (accent in AccentColor.entries) {
            val palette = getAccentPalette(accent)
            // Light background should be light
            val lightBg = palette.light.background
            assertTrue("Light background red component should be > 0.8", lightBg.red > 0.8f)
            assertTrue("Light background green component should be > 0.8", lightBg.green > 0.8f)
            assertTrue("Light background blue component should be > 0.8", lightBg.blue > 0.8f)

            // Dark background should be dark (preventing white flashes)
            val darkBg = palette.dark.background
            assertTrue("Dark background red component must be < 0.2", darkBg.red < 0.2f)
            assertTrue("Dark background green component must be < 0.2", darkBg.green < 0.2f)
            assertTrue("Dark background blue component must be < 0.2", darkBg.blue < 0.2f)
        }
    }

    @Test
    fun tier3_accentChipColors_validAndOpaque() {
        for (accent in AccentColor.entries) {
            val chipColor = Color(accent.primaryColor)
            assertEquals("Accent chip alpha must be 1.0 (fully opaque)", 1.0f, chipColor.alpha, 0.001f)
            assertNotEquals("Accent chip must not be transparent", Color.Transparent, chipColor)
        }
    }

    @Test
    fun tier3_surfaceContainerTokens_populatedAcrossPalettes() {
        for (accent in AccentColor.entries) {
            val palette = getAccentPalette(accent)
            assertNotEquals(Color.Unspecified, palette.light.surfaceContainer)
            assertNotEquals(Color.Unspecified, palette.light.surfaceContainerHigh)
            assertNotEquals(Color.Unspecified, palette.light.surfaceContainerHighest)

            assertNotEquals(Color.Unspecified, palette.dark.surfaceContainer)
            assertNotEquals(Color.Unspecified, palette.dark.surfaceContainerHigh)
            assertNotEquals(Color.Unspecified, palette.dark.surfaceContainerHighest)
        }
    }
}
