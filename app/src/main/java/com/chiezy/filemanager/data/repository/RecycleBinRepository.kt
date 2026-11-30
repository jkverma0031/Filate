package com.chiezy.filemanager.data.repository

import android.content.Context
import android.media.MediaScannerConnection
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class TrashItem(
    val id: String,
    val originalName: String,
    val originalPath: String,
    val size: Long,
    val dateDeleted: Long,
    val trashFileName: String
) {
    val formattedSize: String
        get() = FormatUtils.formatBytes(size)

    val formattedDate: String
        get() = FormatUtils.formatDate(dateDeleted)
}

class RecycleBinRepository(private val context: Context) {

    private val trashDir = File(context.filesDir, "trash").apply { if (!exists()) mkdirs() }
    private val catalogFile = File(trashDir, "trash_catalog.json")

    suspend fun getTrashItems(): List<TrashItem> = withContext(Dispatchers.IO) {
        val list = mutableListOf<TrashItem>()
        if (!catalogFile.exists()) return@withContext emptyList()
        try {
            val jsonStr = catalogFile.readText()
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    TrashItem(
                        id = obj.getString("id"),
                        originalName = obj.getString("originalName"),
                        originalPath = obj.getString("originalPath"),
                        size = obj.getLong("size"),
                        dateDeleted = obj.getLong("dateDeleted"),
                        trashFileName = obj.getString("trashFileName")
                    )
                )
            }
        } catch (e: Exception) {
            com.chiezy.filemanager.util.AppLogger.rethrowIfCancellation(e)
            com.chiezy.filemanager.util.AppLogger.w("RecycleBinRepository", "Failed reading trash catalog", e)
        }
        list.sortedByDescending { it.dateDeleted }
    }

    private fun saveCatalog(items: List<TrashItem>) {
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("originalName", item.originalName)
                put("originalPath", item.originalPath)
                put("size", item.size)
                put("dateDeleted", item.dateDeleted)
                put("trashFileName", item.trashFileName)
            }
            array.put(obj)
        }
        catalogFile.writeText(array.toString())
    }

    suspend fun moveToTrash(sourceFile: File): Result<TrashItem> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists()) {
                return@withContext Result.failure(IllegalArgumentException("File does not exist: ${sourceFile.path}"))
            }

            val id = UUID.randomUUID().toString()
            val ext = sourceFile.extension
            val trashName = if (!sourceFile.isDirectory && ext.isNotEmpty()) "$id.$ext" else "$id.trash"
            val targetFile = File(trashDir, trashName)

            val isDir = sourceFile.isDirectory
            val size = if (isDir) 0L else sourceFile.length()

            // Move the file into trash directory
            val success = sourceFile.renameTo(targetFile)
            if (!success) {
                // If direct rename fails across filesystems, copy then delete
                if (isDir) {
                    sourceFile.copyRecursively(targetFile, overwrite = true)
                    sourceFile.deleteRecursively()
                } else {
                    sourceFile.copyTo(targetFile, overwrite = true)
                    sourceFile.delete()
                }
            }

            val origPath = sourceFile.absolutePath
            MediaScannerConnection.scanFile(context, arrayOf(origPath), null, null)

            val trashItem = TrashItem(
                id = id,
                originalName = sourceFile.name,
                originalPath = origPath,
                size = size,
                dateDeleted = System.currentTimeMillis(),
                trashFileName = trashName
            )

            val current = getTrashItems().toMutableList()
            current.add(trashItem)
            saveCatalog(current)

            Result.success(trashItem)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreItem(item: TrashItem): Result<File> = withContext(Dispatchers.IO) {
        try {
            val trashedFile = File(trashDir, item.trashFileName)
            if (!trashedFile.exists()) {
                return@withContext Result.failure(IllegalStateException("Trashed file not found"))
            }

            val originalParent = File(item.originalPath).parentFile ?: context.filesDir
            if (!originalParent.exists()) originalParent.mkdirs()

            val dest = FileUtils.getNonConflictingFile(originalParent, item.originalName)
            val success = trashedFile.renameTo(dest)
            if (!success) {
                if (trashedFile.isDirectory) {
                    trashedFile.copyRecursively(dest, overwrite = true)
                    trashedFile.deleteRecursively()
                } else {
                    trashedFile.copyTo(dest, overwrite = true)
                    trashedFile.delete()
                }
            }

            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)

            val updated = getTrashItems().filter { it.id != item.id }
            saveCatalog(updated)

            Result.success(dest)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePermanently(item: TrashItem): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val trashedFile = File(trashDir, item.trashFileName)
            if (trashedFile.exists()) {
                if (trashedFile.isDirectory) trashedFile.deleteRecursively() else trashedFile.delete()
            }
            val updated = getTrashItems().filter { it.id != item.id }
            saveCatalog(updated)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun emptyTrash(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val items = getTrashItems()
            for (item in items) {
                val f = File(trashDir, item.trashFileName)
                if (f.exists()) {
                    if (f.isDirectory) f.deleteRecursively() else f.delete()
                }
            }
            saveCatalog(emptyList())
            Result.success(items.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
