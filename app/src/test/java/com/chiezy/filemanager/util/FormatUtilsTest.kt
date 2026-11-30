package com.chiezy.filemanager.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

/**
 * Comprehensive Unit Tests for [FormatUtils] covering:
 * - Tier 1: Happy path format tests for bytes, durations, and dates.
 * - Tier 2: Boundary value analysis & adversarial edge cases (0, 1KB boundaries, negatives, Long.MAX_VALUE).
 */
class FormatUtilsTest {

    private lateinit var originalLocale: Locale
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        originalTimeZone = TimeZone.getDefault()
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
        TimeZone.setDefault(originalTimeZone)
    }

    // ==========================================
    // Tier 1: Happy-Path Formatting Tests (≥5 tests)
    // ==========================================

    @Test
    fun tier1_formatBytes_standardSizes() {
        // Bytes (< 1 KB)
        assertEquals("500 B", FormatUtils.formatBytes(500L))

        // Kilobytes (KB)
        assertEquals("1.5 KB", FormatUtils.formatBytes(1536L))

        // Megabytes (MB)
        assertEquals("2.0 MB", FormatUtils.formatBytes(2 * 1024 * 1024L))
        assertEquals("10.5 MB", FormatUtils.formatBytes((10.5 * 1024 * 1024).toLong()))

        // Gigabytes (GB)
        assertEquals("4.0 GB", FormatUtils.formatBytes(4L * 1024 * 1024 * 1024))

        // Terabytes (TB)
        assertEquals("1.5 TB", FormatUtils.formatBytes((1.5 * 1024 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun tier1_formatDuration_secondsAndMinutes() {
        // Exact 0s
        assertEquals("00:00", FormatUtils.formatDuration(0L))

        // Sub-minute duration (45 seconds)
        assertEquals("00:45", FormatUtils.formatDuration(45_000L))

        // Exact 1 minute
        assertEquals("01:00", FormatUtils.formatDuration(60_000L))

        // Minutes and seconds (3 minutes 25 seconds)
        assertEquals("03:25", FormatUtils.formatDuration(205_000L))

        // Long duration (65 minutes 5 seconds)
        assertEquals("65:05", FormatUtils.formatDuration(3_905_000L))
    }

    @Test
    fun tier1_formatDate_validTimestamps() {
        // 2024-01-15 10:30:00 UTC = 1705314600000L
        val timestamp = 1705314600000L
        val formatted = FormatUtils.formatDate(timestamp)
        assertEquals("Jan 15, 2024 · 10:30", formatted)
    }

    @Test
    fun tier1_formatDateShort_validTimestamps() {
        // 2024-01-15 UTC = 1705314600000L
        val timestamp = 1705314600000L
        val formatted = FormatUtils.formatDateShort(timestamp)
        assertEquals("15/01/2024", formatted)
    }

    @Test
    fun tier1_formatDuration_millisecondTruncation() {
        // Sub-second precision should truncate to full seconds, not round up
        assertEquals("00:00", FormatUtils.formatDuration(999L))
        assertEquals("00:01", FormatUtils.formatDuration(1001L))
        assertEquals("00:01", FormatUtils.formatDuration(1999L))
        assertEquals("00:02", FormatUtils.formatDuration(2000L))
    }

    // ==========================================
    // Tier 2: Boundary & Edge Case Tests (≥5 tests)
    // ==========================================

    @Test
    fun tier2_formatBytes_zeroAndNegativeValues() {
        // 0 bytes must return "0 B"
        assertEquals("0 B", FormatUtils.formatBytes(0L))

        // Negative values must safely return "0 B" without crashing or NaN
        assertEquals("0 B", FormatUtils.formatBytes(-1L))
        assertEquals("0 B", FormatUtils.formatBytes(-1024L))
        assertEquals("0 B", FormatUtils.formatBytes(Long.MIN_VALUE))
    }

    @Test
    fun tier2_formatBytes_1KbBoundaries() {
        // 1 byte
        assertEquals("1 B", FormatUtils.formatBytes(1L))

        // Just below 1 KB: 1023 B
        assertEquals("1023 B", FormatUtils.formatBytes(1023L))

        // Exactly 1 KB: 1024 B -> "1.0 KB"
        assertEquals("1.0 KB", FormatUtils.formatBytes(1024L))

        // Just above 1 KB: 1025 B -> "1.0 KB"
        assertEquals("1.0 KB", FormatUtils.formatBytes(1025L))

        // 1 MB boundary: 1048575 B (~1023.9 KB -> rounds to 1024.0 KB or 1.0 MB depending on log)
        val near1Mb = 1024L * 1024L - 1L
        val formattedNear1Mb = FormatUtils.formatBytes(near1Mb)
        assertTrue(formattedNear1Mb.endsWith("KB") || formattedNear1Mb.endsWith("MB"))
    }

    @Test
    fun tier2_formatBytes_extremeLargeValues() {
        // Max unit is TB; verify Long.MAX_VALUE does not overflow or throw ArithmeticException
        val maxFormatted = FormatUtils.formatBytes(Long.MAX_VALUE)
        assertTrue("Formatted max bytes should contain TB unit: $maxFormatted", maxFormatted.endsWith("TB"))

        // Multiple Petabytes worth of bytes still formatted in TB gracefully
        val tenPetabytes = 10L * 1024 * 1024 * 1024 * 1024 * 1024
        val formattedPb = FormatUtils.formatBytes(tenPetabytes)
        assertTrue("Formatted PB should end in TB: $formattedPb", formattedPb.endsWith("TB"))
    }

    @Test
    fun tier2_formatDuration_negativeAndZero() {
        // 0 ms
        assertEquals("00:00", FormatUtils.formatDuration(0L))

        // Negative duration must coerce to 00:00 rather than showing negative seconds
        assertEquals("00:00", FormatUtils.formatDuration(-1L))
        assertEquals("00:00", FormatUtils.formatDuration(-60000L))
        assertEquals("00:00", FormatUtils.formatDuration(Long.MIN_VALUE))
    }

    @Test
    fun tier2_formatDate_invalidAndBoundaryTimestamps() {
        // Non-positive timestamps must return "Unknown"
        assertEquals("Unknown", FormatUtils.formatDate(0L))
        assertEquals("Unknown", FormatUtils.formatDate(-1L))
        assertEquals("Unknown", FormatUtils.formatDate(-9999999L))

        // Short date non-positive timestamps must return empty string
        assertEquals("", FormatUtils.formatDateShort(0L))
        assertEquals("", FormatUtils.formatDateShort(-1L))
        assertEquals("", FormatUtils.formatDateShort(Long.MIN_VALUE))

        // Unix Epoch + 1 ms: Jan 01, 1970
        val epochPlus1 = 1000L * 3600 * 2 // 02:00:00 UTC
        assertEquals("Jan 01, 1970 · 02:00", FormatUtils.formatDate(epochPlus1))
        assertEquals("01/01/1970", FormatUtils.formatDateShort(epochPlus1))
    }
}
