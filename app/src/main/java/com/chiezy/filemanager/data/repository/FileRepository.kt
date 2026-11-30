package com.chiezy.filemanager.data.repository

import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.data.model.SortOrder
import com.chiezy.filemanager.data.model.SortType
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

class FileRepository {

    suspend fun listFiles(
        directory: File,
        showHidden: Boolean = false,
        sortOrder: SortOrder = SortOrder()
    ): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        try {
            if (FileUtils.isRestrictedPath(directory.absolutePath)) {
                return@withContext Result.failure(
                    SecurityException("Restricted by Android OS: Access to Android/data and Android/obb is restricted.")
                )
            }

            if (!directory.exists()) {
                return@withContext Result.failure(IOException("Directory does not exist: ${directory.path}"))
            }

            if (!directory.isDirectory) {
                return@withContext Result.failure(IOException("Path is not a directory: ${directory.path}"))
            }

            val rawFiles = directory.listFiles() ?: emptyArray()

            val filtered = rawFiles.filter { file ->
                !FileUtils.isHiddenFile(file) && file.exists()
            }

            val items = filtered.map { FileItem.fromFile(it, showHidden = false) }

            // Split into folders and files (Folders first rule)
            val folders = items.filter { it.isDirectory }
            val files = items.filter { !it.isDirectory }

            val sortedFolders = sortItemList(folders, sortOrder)
            val sortedFiles = sortItemList(files, sortOrder)

            Result.success(sortedFolders + sortedFiles)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sortItemList(items: List<FileItem>, sortOrder: SortOrder): List<FileItem> {
        val comparator = when (sortOrder.type) {
            SortType.NAME -> compareBy<FileItem> { it.name.lowercase() }
            SortType.DATE -> compareBy<FileItem> { it.lastModified }
            SortType.SIZE -> compareBy<FileItem> { it.size }
            SortType.TYPE -> compareBy<FileItem> { it.extension.lowercase() }
        }
        return if (sortOrder.ascending) {
            items.sortedWith(comparator)
        } else {
            items.sortedWith(comparator.reversed())
        }
    }

    suspend fun createNewFolder(parent: File, name: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val target = File(parent, name)
            if (target.exists()) {
                return@withContext Result.failure(IOException("Folder already exists with name: $name"))
            }
            if (target.mkdirs()) {
                Result.success(target)
            } else {
                Result.failure(IOException("Failed to create directory: $name"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createNewFile(parent: File, name: String, initialContent: String = ""): Result<File> = withContext(Dispatchers.IO) {
        try {
            val target = FileUtils.getNonConflictingFile(parent, name)
            if (target.createNewFile()) {
                if (initialContent.isNotEmpty()) {
                    target.writeText(initialContent)
                }
                Result.success(target)
            } else {
                Result.failure(IOException("Failed to create file: $name"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Copy files/folders with automatic duplicate conflict resolution (Global Rule #2)
     */
    suspend fun copyFiles(sources: List<File>, destinationDir: File): Result<Int> = withContext(Dispatchers.IO) {
        try {
            if (!destinationDir.exists()) destinationDir.mkdirs()
            var count = 0
            for (source in sources) {
                if (!source.exists()) continue
                if (source.isDirectory) {
                    val srcCanonical = source.canonicalPath
                    val destCanonical = destinationDir.canonicalPath
                    if (destCanonical == srcCanonical || destCanonical.startsWith(srcCanonical + File.separator)) {
                        return@withContext Result.failure(IllegalArgumentException("Cannot copy a folder into itself"))
                    }
                }
                val target = FileUtils.getNonConflictingFile(destinationDir, source.name)
                if (source.isDirectory) {
                    copyDirectoryRecursively(source, target)
                } else {
                    copySingleFile(source, target)
                }
                count++
            }
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Move files/folders with automatic duplicate conflict resolution (Global Rule #2)
     */
    suspend fun moveFiles(sources: List<File>, destinationDir: File): Result<Int> = withContext(Dispatchers.IO) {
        try {
            if (!destinationDir.exists()) destinationDir.mkdirs()
            var count = 0
            for (source in sources) {
                if (!source.exists()) continue
                if (source.parentFile?.canonicalPath == destinationDir.canonicalPath) {
                    continue
                }
                if (source.isDirectory) {
                    val srcCanonical = source.canonicalPath
                    val destCanonical = destinationDir.canonicalPath
                    if (destCanonical == srcCanonical || destCanonical.startsWith(srcCanonical + File.separator)) {
                        return@withContext Result.failure(IllegalArgumentException("Cannot move a folder into itself"))
                    }
                }
                val target = FileUtils.getNonConflictingFile(destinationDir, source.name)
                val moved = source.renameTo(target)
                if (!moved) {
                    // Fallback to copy and delete if rename across partitions fails
                    if (source.isDirectory) {
                        copyDirectoryRecursively(source, target)
                        source.deleteRecursively()
                    } else {
                        copySingleFile(source, target)
                        source.delete()
                    }
                }
                count++
            }
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Delete files or folders recursively on Dispatchers.IO
     */
    suspend fun deleteFiles(files: List<File>): Result<Int> = withContext(Dispatchers.IO) {
        try {
            var count = 0
            for (file in files) {
                if (file.exists()) {
                    val deleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
                    if (deleted) count++
                }
            }
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Rename file with duplicate resolution
     */
    suspend fun renameFile(file: File, newName: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val parent = file.parentFile ?: return@withContext Result.failure(IOException("Cannot rename root"))
            val target = File(parent, newName)
            if (target.exists() && target.canonicalPath != file.canonicalPath) {
                return@withContext Result.failure(IOException("A file or folder with this name already exists"))
            }
            if (file.renameTo(target)) {
                Result.success(target)
            } else {
                Result.failure(IOException("Failed to rename file"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getProperties(file: File): Map<String, String> = withContext(Dispatchers.IO) {
        val map = linkedMapOf<String, String>()
        map["Name"] = file.name
        map["Path"] = file.absolutePath
        map["Type"] = if (file.isDirectory) "Directory" else FileUtils.getMimeType(file)
        if (file.isDirectory) {
            val children = file.listFiles()
            val totalFiles = children?.count { it.isFile } ?: 0
            val totalDirs = children?.count { it.isDirectory } ?: 0
            map["Contains"] = "$totalFiles files, $totalDirs folders"
        } else {
            map["Size"] = "${FormatUtils.formatBytes(file.length())} (${file.length()} bytes)"
        }
        map["Last Modified"] = FormatUtils.formatDate(file.lastModified())
        map["Readable"] = if (file.canRead()) "Yes" else "No"
        map["Writable"] = if (file.canWrite()) "Yes" else "No"
        map["Hidden"] = if (file.isHidden) "Yes" else "No"
        map
    }

    private fun copySingleFile(source: File, destination: File) {
        FileInputStream(source).use { inStream ->
            FileOutputStream(destination).use { outStream ->
                inStream.copyTo(outStream)
            }
        }
    }

    private fun copyDirectoryRecursively(source: File, destination: File) {
        if (!destination.exists()) destination.mkdirs()
        source.listFiles()?.forEach { child ->
            val targetChild = File(destination, child.name)
            if (child.isDirectory) {
                copyDirectoryRecursively(child, targetChild)
            } else {
                copySingleFile(child, targetChild)
            }
        }
    }
}
