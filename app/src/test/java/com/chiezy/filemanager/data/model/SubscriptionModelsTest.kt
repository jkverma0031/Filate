package com.chiezy.filemanager.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionModelsTest {

    @Test
    fun `india pricing matches configured weekly monthly yearly rates`() {
        assertEquals("₹69", SubscriptionPlan.WEEKLY.priceDisplay)
        assertEquals("₹249", SubscriptionPlan.MONTHLY.priceDisplay)
        assertEquals("₹2499", SubscriptionPlan.YEARLY.priceDisplay)
        assertEquals(7, SubscriptionPlan.WEEKLY.durationDays)
        assertEquals(30, SubscriptionPlan.MONTHLY.durationDays)
        assertEquals(365, SubscriptionPlan.YEARLY.durationDays)
    }

    @Test
    fun `isProActive respects subscription status and expiration`() {
        val activeLifetime = SubscriptionState(isSubscribed = true, expiresAtMs = 0L)
        assertTrue(activeLifetime.isProActive)

        val activeFuture = SubscriptionState(
            isSubscribed = true,
            expiresAtMs = System.currentTimeMillis() + 60_000L
        )
        assertTrue(activeFuture.isProActive)

        val expired = SubscriptionState(
            isSubscribed = true,
            expiresAtMs = System.currentTimeMillis() - 60_000L
        )
        assertFalse(expired.isProActive)

        val unsubscribed = SubscriptionState(isSubscribed = false)
        assertFalse(unsubscribed.isProActive)
    }
}
