package com.chiezy.filemanager.data.datastore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinPathNormalizationTest {

    @Test
    fun `normalizePinPath trims trailing slashes`() {
        val a = ThemePreferences.normalizePinPath("/storage/emulated/0/Download/")
        val b = ThemePreferences.normalizePinPath("/storage/emulated/0/Download")
        assertEquals(b, a)
    }

    @Test
    fun `isPathPinned matches exact and trailing-slash variants`() {
        val pinned = setOf("/storage/emulated/0/Documents")
        assertTrue(ThemePreferences.isPathPinned("/storage/emulated/0/Documents", pinned))
        assertTrue(ThemePreferences.isPathPinned("/storage/emulated/0/Documents/", pinned))
        assertFalse(ThemePreferences.isPathPinned("/storage/emulated/0/Downloads", pinned))
    }
}
