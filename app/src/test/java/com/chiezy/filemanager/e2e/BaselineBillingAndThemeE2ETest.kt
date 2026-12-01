package com.chiezy.filemanager.e2e

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.chiezy.filemanager.data.model.AccentColor
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.SubscriptionPlan
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.ui.theme.getAccentPalette
import com.chiezy.filemanager.ui.theme.resolveDesignerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Step 1 Non-Breaking Baseline E2E Tests (Tier 1 & Tier 2) for R2 billing models
 * and R4 designer themes.
 *
 * Designed for safe parallel execution alongside M1 & M5:
 * - Does NOT hardcode `DesignerTheme.entries.size` or `AccentColor.entries.size`.
 * - Does NOT assert absence of M1 fields such as `purchasedToolIds`.
 * - Uses [DesignerTheme.fromId] and explicit baseline enum constants.
 */
class BaselineBillingAndThemeE2ETest {

    private val baselineThemes = listOf(
        DesignerTheme.CLASSIC,
        DesignerTheme.OBSIDIAN_GOLD,
        DesignerTheme.CYBERPUNK_NEON,
        DesignerTheme.ROYAL_EMERALD,
        DesignerTheme.SAKURA_GLASS,
        DesignerTheme.SOLARIS_SUNSET,
        DesignerTheme.ARCTIC_FROST,
        DesignerTheme.CRIMSON_NOIR,
        DesignerTheme.COSMIC_NEBULA,
        DesignerTheme.SAGE_MINIMAL,
        DesignerTheme.GRAPHITE_STUDIO
    )

    // ==========================================
    // Tier 1: SubscriptionPlan & SubscriptionState
    // ==========================================

    @Test
    fun tier1_subscriptionPlan_pricingDurationAndBadgesConsistent() {
        assertEquals("weekly", SubscriptionPlan.WEEKLY.id)
        assertEquals("₹69", SubscriptionPlan.WEEKLY.priceDisplay)
        assertEquals(7, SubscriptionPlan.WEEKLY.durationDays)
        assertNull(SubscriptionPlan.WEEKLY.badge)

        assertEquals("monthly", SubscriptionPlan.MONTHLY.id)
        assertEquals("₹249", SubscriptionPlan.MONTHLY.priceDisplay)
        assertEquals(30, SubscriptionPlan.MONTHLY.durationDays)
        assertEquals("MOST POPULAR", SubscriptionPlan.MONTHLY.badge)
        assertEquals("SAVE 17%", SubscriptionPlan.MONTHLY.discountBadge)

        assertEquals("yearly", SubscriptionPlan.YEARLY.id)
        assertEquals("₹2499", SubscriptionPlan.YEARLY.priceDisplay)
        assertEquals(365, SubscriptionPlan.YEARLY.durationDays)
        assertEquals("BEST VALUE", SubscriptionPlan.YEARLY.badge)
        assertEquals("SAVE 31%", SubscriptionPlan.YEARLY.discountBadge)

        assertTrue(SubscriptionPlan.WEEKLY.durationDays < SubscriptionPlan.MONTHLY.durationDays)
        assertTrue(SubscriptionPlan.MONTHLY.durationDays < SubscriptionPlan.YEARLY.durationDays)
        assertEquals(3, SubscriptionPlan.entries.map { it.id }.toSet().size)
    }

    @Test
    fun tier1_subscriptionState_isProActive_coversActiveSubAndActiveTrial() {
        val future = System.currentTimeMillis() + 3_600_000L

        val activeMonthly = SubscriptionState(
            isSubscribed = true,
            activePlan = SubscriptionPlan.MONTHLY,
            isTrialActive = false,
            expiresAtMs = future
        )
        assertTrue(activeMonthly.isProActive)

        val activeTrial = SubscriptionState(
            isSubscribed = true,
            activePlan = SubscriptionPlan.WEEKLY,
            isTrialActive = true,
            expiresAtMs = future
        )
        assertTrue(activeTrial.isProActive)

        val perpetual = SubscriptionState(
            isSubscribed = true,
            activePlan = SubscriptionPlan.YEARLY,
            expiresAtMs = 0L
        )
        assertTrue(perpetual.isProActive)
    }

    @Test
    fun tier1_subscriptionState_isThemeUnlocked_respectsFreeProAndPermanentPurchases() {
        val future = System.currentTimeMillis() + 3_600_000L

        // Free user: CLASSIC unlocked, Pro themes locked
        val freeState = SubscriptionState()
        assertTrue(freeState.isThemeUnlocked(DesignerTheme.CLASSIC))
        assertFalse(freeState.isThemeUnlocked(DesignerTheme.OBSIDIAN_GOLD))
        assertFalse(freeState.isThemeUnlocked(DesignerTheme.SAGE_MINIMAL))

        // Active Pro user: all themes unlocked without permanent purchase
        val proState = SubscriptionState(isSubscribed = true, expiresAtMs = future)
        for (theme in baselineThemes) {
            assertTrue("Pro state must unlock ${theme.id}", proState.isThemeUnlocked(theme))
        }

        // Permanent theme purchase without subscription: only purchased theme + CLASSIC unlocked
        val singleOwner = SubscriptionState(
            isSubscribed = false,
            purchasedThemeIds = setOf(DesignerTheme.SAGE_MINIMAL.id)
        )
        assertTrue(singleOwner.isThemeUnlocked(DesignerTheme.CLASSIC))
        assertTrue(singleOwner.isThemeUnlocked(DesignerTheme.SAGE_MINIMAL))
        assertFalse(singleOwner.isThemeUnlocked(DesignerTheme.OBSIDIAN_GOLD))
        assertFalse(singleOwner.isThemeUnlocked(DesignerTheme.CYBERPUNK_NEON))
    }

    // ==========================================
    // Tier 2: SubscriptionState Boundary & Expiry Cases
    // ==========================================

    @Test
    fun tier2_subscriptionState_expiredCancelledAndTrialEdgeCases() {
        val past = System.currentTimeMillis() - 5_000L
        val future = System.currentTimeMillis() + 60_000L

        // Expired paid subscription
        val expiredSub = SubscriptionState(
            isSubscribed = true,
            activePlan = SubscriptionPlan.MONTHLY,
            expiresAtMs = past,
            purchasedThemeIds = setOf(DesignerTheme.OBSIDIAN_GOLD.id)
        )
        assertFalse("Expired subscription must deactivate Pro", expiredSub.isProActive)
        assertTrue("CLASSIC stays free after expiry", expiredSub.isThemeUnlocked(DesignerTheme.CLASSIC))
        assertTrue("Permanent theme purchase survives sub expiry", expiredSub.isThemeUnlocked(DesignerTheme.OBSIDIAN_GOLD))
        assertFalse("Unpurchased Pro theme locks after expiry", expiredSub.isThemeUnlocked(DesignerTheme.ARCTIC_FROST))

        // Expired trial
        val expiredTrial = SubscriptionState(
            isSubscribed = true,
            isTrialActive = true,
            expiresAtMs = past
        )
        assertFalse(expiredTrial.isProActive)

        // Cancelled (isSubscribed = false) even if expiresAtMs still in future
        val cancelledFuture = SubscriptionState(
            isSubscribed = false,
            activePlan = SubscriptionPlan.YEARLY,
            expiresAtMs = future
        )
        assertFalse("Unsubscribed state must never be Pro active", cancelledFuture.isProActive)
        assertFalse(cancelledFuture.isThemeUnlocked(DesignerTheme.ROYAL_EMERALD))
    }

    // ==========================================
    // Tier 1 & Tier 2: DesignerTheme.fromId & resolveDesignerTheme
    // ==========================================

    @Test
    fun tier1_designerTheme_fromIdRoundTripsAllBaselineThemes() {
        for (theme in baselineThemes) {
            assertEquals(theme, DesignerTheme.fromId(theme.id))
        }
        assertTrue(DesignerTheme.CLASSIC.isFree)
        assertEquals(0, DesignerTheme.CLASSIC.priceInr)
        for (proTheme in baselineThemes.filter { it != DesignerTheme.CLASSIC }) {
            assertFalse("${proTheme.id} must be paid", proTheme.isFree)
            assertEquals(99, proTheme.priceInr)
        }
    }

    @Test
    fun tier2_designerTheme_fromIdHandlesUnknownNullAndCaseMismatchSafely() {
        assertEquals(DesignerTheme.CLASSIC, DesignerTheme.fromId(null))
        assertEquals(DesignerTheme.CLASSIC, DesignerTheme.fromId(""))
        assertEquals(DesignerTheme.CLASSIC, DesignerTheme.fromId("   "))
        assertEquals(DesignerTheme.CLASSIC, DesignerTheme.fromId("DOES_NOT_EXIST"))
        assertEquals(DesignerTheme.CLASSIC, DesignerTheme.fromId("obsidian_gold"))
    }

    @Test
    fun tier1_resolveDesignerTheme_lightAndDarkProduceDistinctReadableSchemes() {
        val basePalette = getAccentPalette(AccentColor.OCEAN_BLUE)

        for (theme in baselineThemes) {
            val light = resolveDesignerTheme(theme, isDarkMode = false, classicFallback = basePalette.light)
            val dark = resolveDesignerTheme(theme, isDarkMode = true, classicFallback = basePalette.dark)

            assertFalse(light.isDark)
            assertTrue(dark.isDark)
            assertEquals(theme, light.style.designerTheme)
            assertEquals(theme, dark.style.designerTheme)

            // Window background must be opaque in both modes
            assertEquals(1.0f, light.windowBackgroundColor.alpha, 0.001f)
            assertEquals(1.0f, dark.windowBackgroundColor.alpha, 0.001f)
            assertNotEquals(Color.Transparent, light.windowBackgroundColor)
            assertNotEquals(Color.Transparent, dark.windowBackgroundColor)

            // Light surface/window must be clearly brighter than dark surface/window
            assertTrue(
                "${theme.id} light windowBackground luminance (${light.windowBackgroundColor.luminance()}) " +
                    "must exceed dark (${dark.windowBackgroundColor.luminance()})",
                light.windowBackgroundColor.luminance() > dark.windowBackgroundColor.luminance() + 0.3f
            )

            // Primary vs onPrimary and surface vs onSurface must have real luminance contrast
            for (resolved in listOf(light, dark)) {
                val scheme = resolved.colorScheme
                assertNotEquals(scheme.primary, scheme.onPrimary)
                assertNotEquals(scheme.surface, scheme.onSurface)
                val surfaceContrast = abs(scheme.surface.luminance() - scheme.onSurface.luminance())
                assertTrue(
                    "${theme.id} (isDark=${resolved.isDark}) surface/onSurface luminance delta too low: $surfaceContrast",
                    surfaceContrast >= 0.35f
                )
                val primaryContrast = abs(scheme.primary.luminance() - scheme.onPrimary.luminance())
                assertTrue(
                    "${theme.id} (isDark=${resolved.isDark}) primary/onPrimary luminance delta too low: $primaryContrast",
                    primaryContrast >= 0.15f
                )
            }
        }
    }

    @Test
    fun tier2_proThemes_haveDistinctPrimaryAndWindowColorsAcrossCatalog() {
        val basePalette = getAccentPalette(AccentColor.OCEAN_BLUE)
        val proThemes = baselineThemes.filter { it != DesignerTheme.CLASSIC }

        val darkResolved = proThemes.map {
            resolveDesignerTheme(it, isDarkMode = true, classicFallback = basePalette.dark)
        }
        val lightResolved = proThemes.map {
            resolveDesignerTheme(it, isDarkMode = false, classicFallback = basePalette.light)
        }

        // Every Pro theme should have a distinct primary color and distinct dark window background
        assertEquals(
            "Pro themes must have unique dark primaries",
            proThemes.size,
            darkResolved.map { it.colorScheme.primary }.toSet().size
        )
        assertEquals(
            "Pro themes must have unique light primaries",
            proThemes.size,
            lightResolved.map { it.colorScheme.primary }.toSet().size
        )
        assertEquals(
            "Pro themes must have unique dark window backgrounds",
            proThemes.size,
            darkResolved.map { it.windowBackgroundColor }.toSet().size
        )
    }
}
