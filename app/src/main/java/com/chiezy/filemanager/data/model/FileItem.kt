package com.chiezy.filemanager.data.model

import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import java.io.File

data class FileItem(
    val name: String,
    val path: String,
    val size: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
    val mimeType: String,
    val category: FileCategory,
    val childCount: Int? = null,
    val extension: String = "",
    val previewThumbnailPath: String? = null
) {
    val formattedSize: String
        get() = if (isDirectory) {
            childCount?.let { count ->
                if (count == 1) "1 item" else "$count items"
            } ?: ""
        } else {
            FormatUtils.formatBytes(size)
        }

    val formattedDate: String
        get() = FormatUtils.formatDate(lastModified)

    companion object {
        fun fromFile(
            file: File,
            showHidden: Boolean = false,
            previewThumbnailPath: String? = null
        ): FileItem {
            val isDir = file.isDirectory
            val children = if (isDir) {
                file.listFiles()?.count { !FileUtils.isHiddenFile(it) }
            } else null
            return FileItem(
                name = file.name,
                path = file.absolutePath,
                size = if (isDir) 0L else file.length(),
                lastModified = file.lastModified(),
                isDirectory = isDir,
                mimeType = FileUtils.getMimeType(file),
                category = FileUtils.getCategory(file),
                childCount = children,
                extension = FileUtils.getExtension(file),
                previewThumbnailPath = previewThumbnailPath
            )
        }
    }
}
