package com.chiezy.filemanager.data.repository

import android.os.Environment
import com.chiezy.filemanager.data.model.CleanerCategoryType
import com.chiezy.filemanager.data.model.CleanerItem
import com.chiezy.filemanager.data.model.CleanerScanResult
import com.chiezy.filemanager.data.model.DuplicateGroup
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.HashUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class CleanerRepository {

    suspend fun performScan(): CleanerScanResult = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        val allFiles = mutableListOf<File>()
        val allDirs = mutableListOf<File>()

        try {
            root.walkTopDown()
                .maxDepth(6)
                .onEnter { dir ->
                    !FileUtils.isRestrictedPath(dir.absolutePath) && !dir.name.startsWith(".")
                }
                .forEach { file ->
                    if (file.isDirectory) {
                        allDirs.add(file)
                    } else if (file.isFile) {
                        allFiles.add(file)
                    }
                }
        } catch (e: Exception) {
            // Ignore inaccessible paths
        }

        // 1. Junk files (.tmp, .log, .bak, cache) - checked by default
        val junkExtensions = setOf("tmp", "log", "bak", "cache", "dmp")
        val junkList = allFiles.filter { file ->
            junkExtensions.contains(file.extension.lowercase()) || file.name.endsWith("~") || file.name.startsWith(".tmp")
        }.map { CleanerItem(it, it.length(), CleanerCategoryType.JUNK, isSelected = true) }

        // 2. Large files (> 100 MB = 104,857,600 bytes) - unchecked by default
        val largeThreshold = 100L * 1024L * 1024L
        val largeList = allFiles.filter { it.length() >= largeThreshold }
            .sortedByDescending { it.length() }
            .map { CleanerItem(it, it.length(), CleanerCategoryType.LARGE_FILES, isSelected = false) }

        // 3. Empty folders (0 children) - checked by default
        val emptyDirs = allDirs.filter { dir ->
            dir != root && (dir.list()?.isEmpty() == true)
        }.map { CleanerItem(it, 0L, CleanerCategoryType.EMPTY_FOLDERS, isSelected = true) }

        // 4. Duplicate files (exact byte size match + SHA-256 match)
        val filesBySize = allFiles.filter { it.length() > 1024L } // filter > 1KB
            .groupBy { it.length() }
            .filter { it.value.size > 1 }

        val duplicateGroups = mutableListOf<DuplicateGroup>()
        for ((size, potentialDups) in filesBySize) {
            val hashMap = mutableMapOf<String, MutableList<File>>()
            for (file in potentialDups) {
                try {
                    val hash = HashUtils.calculateSha256(file)
                    hashMap.getOrPut(hash) { mutableListOf() }.add(file)
                } catch (e: Exception) {
                    com.chiezy.filemanager.util.AppLogger.rethrowIfCancellation(e)
                    com.chiezy.filemanager.util.AppLogger.w("CleanerRepository", "Failed hashing ${file.name}", e)
                }
            }

            for ((_, matchingFiles) in hashMap) {
                if (matchingFiles.size > 1) {
                    val sortedByAge = matchingFiles.sortedBy { it.lastModified() }
                    val original = sortedByAge.first() // oldest copy
                    val extraCopies = sortedByAge.drop(1) // extra copies to clean
                    duplicateGroups.add(DuplicateGroup(original, extraCopies, size))
                }
            }
        }

        CleanerScanResult(
            junkFiles = junkList,
            duplicateGroups = duplicateGroups,
            largeFiles = largeList,
            emptyFolders = emptyDirs,
            isScanning = false
        )
    }

    suspend fun cleanItems(filesToDelete: List<File>): Long = withContext(Dispatchers.IO) {
        var bytesCleaned = 0L
        for (file in filesToDelete) {
            if (file.exists()) {
                val len = file.length()
                val deleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
                if (deleted) bytesCleaned += len
            }
        }
        bytesCleaned
    }
}
