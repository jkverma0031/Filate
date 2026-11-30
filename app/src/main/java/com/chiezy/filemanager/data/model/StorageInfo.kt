package com.chiezy.filemanager.data.model

import com.chiezy.filemanager.util.FormatUtils

data class StorageInfo(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L
) {
    val progress: Float
        get() = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val usedFormatted: String
        get() = FormatUtils.formatBytes(usedBytes)

    val totalFormatted: String
        get() = FormatUtils.formatBytes(totalBytes)

    val freeFormatted: String
        get() = FormatUtils.formatBytes(freeBytes)
}
