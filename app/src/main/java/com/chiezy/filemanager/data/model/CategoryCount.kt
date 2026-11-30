package com.chiezy.filemanager.data.model

import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FormatUtils

data class CategoryCount(
    val category: FileCategory,
    val count: Int = 0,
    val totalBytes: Long = 0L
) {
    val formattedBytes: String
        get() = FormatUtils.formatBytes(totalBytes)
}
