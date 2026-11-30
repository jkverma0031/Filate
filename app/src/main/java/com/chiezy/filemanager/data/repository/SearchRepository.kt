package com.chiezy.filemanager.data.repository

import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.util.FileCategory
import com.chiezy.filemanager.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class SearchRepository(private val context: Context) {

    suspend fun searchFiles(
        query: String,
        categoryFilter: FileCategory? = null,
        limit: Int = 100
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        val results = mutableListOf<FileItem>()
        val seenPaths = mutableSetOf<String>()

        // 1. First, search MediaStore (covers indexed media and files)
        try {
            val collection = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_MODIFIED
            )

            val selection = "(${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR ${MediaStore.Files.FileColumns.DATA} LIKE ?)"
            val selectionArgs = arrayOf("%$cleanQuery%", "%$cleanQuery%")
            val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                while (cursor.moveToNext() && results.size < limit) {
                    val path = cursor.getString(dataCol) ?: continue
                    if (path.contains("/files/vault/") || path.contains("/files/vault_space/")) continue
                    if (FileUtils.isHiddenPath(path)) continue
                    if (seenPaths.contains(path)) continue

                    val file = File(path)
                    if (isValidSearchFile(file)) {
                        val item = FileItem.fromFile(file)
                        if (categoryFilter == null || item.category == categoryFilter) {
                            seenPaths.add(path)
                            results.add(item)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            com.chiezy.filemanager.util.AppLogger.rethrowIfCancellation(e)
            com.chiezy.filemanager.util.AppLogger.w("SearchRepository", "MediaStore search failed", e)
        }

        // 2. Direct filesystem scan for unindexed files, new downloads, and folders
        if (results.size < limit) {
            val searchRoots = listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                Environment.getExternalStorageDirectory()
            )

            for (root in searchRoots) {
                if (!root.exists() || results.size >= limit) continue
                try {
                    root.walkTopDown()
                        .onEnter { dir ->
                            val p = dir.absolutePath
                            !FileUtils.isHiddenFile(dir) &&
                                !FileUtils.isRestrictedPath(p) &&
                                !p.contains("/files/vault/") &&
                                !p.contains("/files/vault_space/")
                        }
                        .maxDepth(4)
                        .forEach { file ->
                        if (results.size >= limit) return@forEach
                        val path = file.absolutePath
                        if (path.contains("/Android/data") || path.contains("/Android/obb") || path.contains("/files/vault/") || path.contains("/files/vault_space/")) return@forEach
                        if (seenPaths.contains(path)) return@forEach

                        if (!isValidSearchFile(file)) return@forEach

                        if (file.name.contains(cleanQuery, ignoreCase = true)) {
                            val item = FileItem.fromFile(file)
                            if (categoryFilter == null || item.category == categoryFilter) {
                                seenPaths.add(path)
                                results.add(item)
                            }
                        }
                    }
                } catch (e: Exception) {
            com.chiezy.filemanager.util.AppLogger.rethrowIfCancellation(e)
            com.chiezy.filemanager.util.AppLogger.w("SearchRepository", "MediaStore search failed", e)
        }
            }
        }

        results
    }

    private fun isValidSearchFile(file: File): Boolean {
        if (!file.exists() || !file.canRead()) return false
        if (FileUtils.isHiddenFile(file)) return false
        if (!file.isDirectory && file.length() <= 0L) return false
        return true
    }
}
