package com.chiezy.filemanager.data.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.chiezy.filemanager.data.model.CategoryCount
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaStoreRepository(private val context: Context) {

    suspend fun getCategoryCounts(): Map<FileCategory, CategoryCount> = withContext(Dispatchers.IO) {
        val result = mutableMapOf<FileCategory, CategoryCount>()

        // Initialize defaults
        FileCategory.entries.forEach { cat ->
            result[cat] = CategoryCount(cat, 0, 0L)
        }

        // 1. Images
        queryCountAndSize(
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.SIZE)
        )?.let { (count, size) ->
            result[FileCategory.IMAGES] = CategoryCount(FileCategory.IMAGES, count, size)
        }

        // 2. Videos
        queryCountAndSize(
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.SIZE)
        )?.let { (count, size) ->
            result[FileCategory.VIDEOS] = CategoryCount(FileCategory.VIDEOS, count, size)
        }

        // 3. Audio
        queryCountAndSize(
            collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.SIZE)
        )?.let { (count, size) ->
            result[FileCategory.AUDIO] = CategoryCount(FileCategory.AUDIO, count, size)
        }

        // 4. Documents & Archives via MediaStore.Files
        val filesUri = MediaStore.Files.getContentUri("external")
        val docExtensions = listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub")
        val docSelection = docExtensions.joinToString(" OR ") {
            "${MediaStore.Files.FileColumns.DATA} LIKE '%.${it}'"
        }
        queryCountAndSize(filesUri, arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.SIZE), docSelection)?.let { (count, size) ->
            result[FileCategory.DOCUMENTS] = CategoryCount(FileCategory.DOCUMENTS, count, size)
        }

        // Archives (ZIP, RAR, 7Z)
        val archiveExtensions = listOf("zip", "rar", "7z", "tar", "gz")
        val archiveSelection = archiveExtensions.joinToString(" OR ") {
            "${MediaStore.Files.FileColumns.DATA} LIKE '%.${it}'"
        }
        queryCountAndSize(filesUri, arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.SIZE), archiveSelection)?.let { (count, size) ->
            result[FileCategory.ARCHIVES] = CategoryCount(FileCategory.ARCHIVES, count, size)
        }

        // Downloads folder files
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (downloadsDir.exists() && downloadsDir.isDirectory) {
            val downloadFiles = downloadsDir.listFiles()?.filter { it.isFile && !FileUtils.isHiddenFile(it) } ?: emptyList()
            val totalSize = downloadFiles.sumOf { it.length() }
            result[FileCategory.DOWNLOADS] = CategoryCount(FileCategory.DOWNLOADS, downloadFiles.size, totalSize)
        }

        result
    }

    private fun queryCountAndSize(
        collection: Uri,
        projection: Array<String>,
        selection: String? = null,
        selectionArgs: Array<String>? = null
    ): Pair<Int, Long>? {
        var count = 0
        var totalSize = 0L
        return try {
            val fullProjection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.SIZE
            )
            context.contentResolver.query(collection, fullProjection, selection, selectionArgs, null)?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeIndex = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                while (cursor.moveToNext()) {
                    if (dataCol != -1) {
                        val path = cursor.getString(dataCol)
                        if (path != null) {
                            if (FileUtils.isHiddenPath(path)) continue
                            val file = File(path)
                            if (!file.exists() || FileUtils.isHiddenFile(file) || file.length() == 0L) continue
                        }
                    }
                    count++
                    if (sizeIndex != -1) {
                        totalSize += cursor.getLong(sizeIndex).coerceAtLeast(0L)
                    }
                }
                Pair(count, totalSize)
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getRecentFiles(limit: Int = 6): List<FileItem> = withContext(Dispatchers.IO) {
        val files = mutableListOf<FileItem>()
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED
        )
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                while (cursor.moveToNext() && files.size < limit) {
                    val path = cursor.getString(dataCol) ?: continue
                    if (FileUtils.isHiddenPath(path)) continue
                    val file = File(path)
                    if (file.exists() && file.isFile && !FileUtils.isHiddenFile(file) && file.length() > 0) {
                        files.add(FileItem.fromFile(file))
                    }
                }
            }
        } catch (e: Exception) {
            // Fallback: check Downloads or Pictures directly if MediaStore fails
            try {
                val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                downloads.listFiles()
                    ?.filter { it.isFile && !FileUtils.isHiddenFile(it) }
                    ?.sortedByDescending { it.lastModified() }
                    ?.take(limit)
                    ?.map { FileItem.fromFile(it) }
                    ?.let { files.addAll(it) }
            } catch (e: Exception) {
                com.chiezy.filemanager.util.AppLogger.rethrowIfCancellation(e)
                com.chiezy.filemanager.util.AppLogger.w("MediaStoreRepository", "Recent files fallback failed", e)
            }
        }

        files
    }

    suspend fun getFilesForCategory(category: FileCategory): List<FileItem> = withContext(Dispatchers.IO) {
        val files = mutableListOf<FileItem>()

        when (category) {
            FileCategory.DOWNLOADS -> {
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists()) dir.mkdirs()
                dir.listFiles()?.filter { it.isFile && !FileUtils.isHiddenFile(it) }?.forEach { f ->
                    files.add(FileItem.fromFile(f))
                }
            }
            FileCategory.IMAGES -> {
                queryMediaStoreFiles(
                    collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection = arrayOf(MediaStore.Images.Media.DATA),
                    sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
                    results = files
                )
            }
            FileCategory.VIDEOS -> {
                queryMediaStoreFiles(
                    collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    projection = arrayOf(MediaStore.Video.Media.DATA),
                    sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC",
                    results = files
                )
            }
            FileCategory.AUDIO -> {
                queryMediaStoreFiles(
                    collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection = arrayOf(MediaStore.Audio.Media.DATA),
                    sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} DESC",
                    results = files
                )
            }
            FileCategory.DOCUMENTS -> {
                val filesUri = MediaStore.Files.getContentUri("external")
                val docExtensions = listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub", "csv", "rtf")
                val docSelection = docExtensions.joinToString(" OR ") {
                    "${MediaStore.Files.FileColumns.DATA} LIKE '%.${it}'"
                }
                queryMediaStoreFiles(
                    collection = filesUri,
                    projection = arrayOf(MediaStore.Files.FileColumns.DATA),
                    selection = docSelection,
                    sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
                    results = files
                )
            }
            FileCategory.ARCHIVES -> {
                val filesUri = MediaStore.Files.getContentUri("external")
                val archiveExtensions = listOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
                val archiveSelection = archiveExtensions.joinToString(" OR ") {
                    "${MediaStore.Files.FileColumns.DATA} LIKE '%.${it}'"
                }
                queryMediaStoreFiles(
                    collection = filesUri,
                    projection = arrayOf(MediaStore.Files.FileColumns.DATA),
                    selection = archiveSelection,
                    sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
                    results = files
                )
            }
            else -> {}
        }

        // Fallback: direct scan if MediaStore is empty
        if (files.isEmpty() && category != FileCategory.DOWNLOADS) {
            val root = Environment.getExternalStorageDirectory()
            try {
                root.walkTopDown().maxDepth(5).forEach { f ->
                    if (f.isFile && FileUtils.getCategory(f) == category) {
                        files.add(FileItem.fromFile(f))
                    }
                }
            } catch (e: Exception) {
                com.chiezy.filemanager.util.AppLogger.rethrowIfCancellation(e)
                com.chiezy.filemanager.util.AppLogger.w("MediaStoreRepository", "Recent files fallback failed", e)
            }
        }

        files
    }

    private fun queryMediaStoreFiles(
        collection: Uri,
        projection: Array<String>,
        selection: String? = null,
        selectionArgs: Array<String>? = null,
        sortOrder: String? = null,
        results: MutableList<FileItem>
    ) {
        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                while (cursor.moveToNext()) {
                    val path = cursor.getString(dataCol) ?: continue
                    if (FileUtils.isHiddenPath(path)) continue
                    val file = File(path)
                    if (file.exists() && file.isFile && !FileUtils.isHiddenFile(file) && file.length() > 0) {
                        results.add(FileItem.fromFile(file))
                    }
                }
            }
        } catch (e: Exception) {
            com.chiezy.filemanager.util.AppLogger.rethrowIfCancellation(e)
            com.chiezy.filemanager.util.AppLogger.w("MediaStoreRepository", "MediaStore query failed", e)
        }
    }
}
