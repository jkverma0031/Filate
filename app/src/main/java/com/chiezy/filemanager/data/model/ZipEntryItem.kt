package com.chiezy.filemanager.data.model

import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FormatUtils
import java.io.File

data class ZipEntryItem(
    val entryPath: String,
    val name: String,
    val isDirectory: Boolean,
    val uncompressedSize: Long,
    val compressedSize: Long,
    val category: FileCategory,
    val isEncrypted: Boolean = false,
    val childCount: Int? = null
) {
    val formattedSize: String
        get() = if (isDirectory) {
            childCount?.let { "$it items" } ?: ""
        } else {
            FormatUtils.formatBytes(uncompressedSize)
        }

    val extension: String
        get() = name.substringAfterLast('.', "")
}

data class ZipArchiveInfo(
    val file: File,
    val totalEntries: Int,
    val totalUncompressedSize: Long,
    val totalCompressedSize: Long,
    val isEncrypted: Boolean
) {
    val compressionRatio: Int
        get() = if (totalUncompressedSize > 0) {
            ((1.0 - (totalCompressedSize.toDouble() / totalUncompressedSize.toDouble())) * 100).toInt().coerceAtLeast(0)
        } else 0
}
