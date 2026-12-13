package com.chiezy.filemanager.data.model

import com.chiezy.filemanager.tools.model.AppTool

enum class SubscriptionPlan(
    val id: String,
    val title: String,
    val priceDisplay: String,
    val periodLabel: String,
    val badge: String?,
    val discountBadge: String?,
    val durationDays: Int
) {
    WEEKLY(
        id = "weekly",
        title = "Weekly",
        priceDisplay = "₹29",
        periodLabel = "per week",
        badge = null,
        discountBadge = null,
        durationDays = 7
    ),
    MONTHLY(
        id = "monthly",
        title = "Monthly",
        priceDisplay = "₹99",
        periodLabel = "per month",
        badge = "MOST POPULAR",
        discountBadge = "SAVE 29%",
        durationDays = 30
    ),
    YEARLY(
        id = "yearly",
        title = "Yearly",
        priceDisplay = "₹999",
        periodLabel = "per year",
        badge = "BEST VALUE",
        discountBadge = "SAVE 61%",
        durationDays = 365
    )
}

data class SubscriptionState(
    val isSubscribed: Boolean = false,
    val activePlan: SubscriptionPlan? = null,
    val isTrialActive: Boolean = false,
    val expiresAtMs: Long = 0L,
    val purchasedThemeIds: Set<String> = emptySet(),
    val purchasedToolIds: Set<String> = emptySet(),
    val isLifetimeUnlocked: Boolean = false
) {
    val isProActive: Boolean
        get() = isLifetimeUnlocked || (isSubscribed && (expiresAtMs == 0L || System.currentTimeMillis() < expiresAtMs))

    fun isThemeUnlocked(theme: DesignerTheme): Boolean {
        return theme.isFree || isProActive || purchasedThemeIds.contains(theme.id)
    }

    fun isToolUnlocked(tool: AppTool): Boolean {
        return tool.isFreeByDefault || isProActive || purchasedToolIds.contains(tool.id)
    }

    fun isToolOwnedPermanently(tool: AppTool): Boolean {
        return !tool.isFreeByDefault && purchasedToolIds.contains(tool.id)
    }
}
