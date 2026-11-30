package com.chiezy.filemanager.data.model

import com.chiezy.filemanager.util.FormatUtils
import java.io.File

enum class CleanerCategoryType(val displayName: String) {
    JUNK("Junk & Temporary Files"),
    DUPLICATES("Duplicate Files"),
    LARGE_FILES("Large Files (> 100 MB)"),
    EMPTY_FOLDERS("Empty Folders")
}

data class CleanerItem(
    val file: File,
    val size: Long,
    val categoryType: CleanerCategoryType,
    val isSelected: Boolean = false
) {
    val formattedSize: String
        get() = FormatUtils.formatBytes(size)
}

data class DuplicateGroup(
    val original: File,
    val duplicates: List<File>,
    val sizePerFile: Long
) {
    val totalDuplicateBytes: Long
        get() = duplicates.size * sizePerFile
}

data class CleanerScanResult(
    val junkFiles: List<CleanerItem> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val largeFiles: List<CleanerItem> = emptyList(),
    val emptyFolders: List<CleanerItem> = emptyList(),
    val isScanning: Boolean = false
) {
    val totalRecoverableBytes: Long
        get() {
            val junkBytes = junkFiles.sumOf { it.size }
            val dupBytes = duplicateGroups.sumOf { it.totalDuplicateBytes }
            val largeBytes = largeFiles.filter { it.isSelected }.sumOf { it.size }
            return junkBytes + dupBytes + largeBytes
        }

    val formattedTotalRecoverable: String
        get() = FormatUtils.formatBytes(totalRecoverableBytes)
}
