package com.chiezy.filemanager.data.repository

import com.chiezy.filemanager.data.model.ZipArchiveInfo
import com.chiezy.filemanager.data.model.ZipEntryItem
import com.chiezy.filemanager.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.FileHeader
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.io.InputStream
import java.io.IOException

class ZipRepository {

    suspend fun getArchiveInfo(zipFile: File, password: String? = null): Result<ZipArchiveInfo> = withContext(Dispatchers.IO) {
        try {
            if (!zipFile.exists() || !zipFile.isFile) {
                return@withContext Result.failure(IOException("Zip file does not exist: ${zipFile.path}"))
            }
            val zf = ZipFile(zipFile)
            if (!zf.isValidZipFile) {
                return@withContext Result.failure(IOException("Invalid or corrupt zip file: ${zipFile.path}"))
            }
            if (!password.isNullOrEmpty()) {
                zf.setPassword(password.toCharArray())
            }
            val headers = zf.fileHeaders ?: emptyList<FileHeader>()
            var uncompressed = 0L
            var compressed = 0L
            var isEncrypted = zf.isEncrypted

            for (header in headers) {
                uncompressed += header.uncompressedSize
                compressed += header.compressedSize
                if (header.isEncrypted) isEncrypted = true
            }

            Result.success(
                ZipArchiveInfo(
                    file = zipFile,
                    totalEntries = headers.size,
                    totalUncompressedSize = uncompressed,
                    totalCompressedSize = compressed,
                    isEncrypted = isEncrypted
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isZipEncrypted(zipFile: File): Boolean = withContext(Dispatchers.IO) {
        try {
            val zf = ZipFile(zipFile)
            if (zf.isEncrypted) return@withContext true
            val headers = zf.fileHeaders ?: emptyList()
            headers.any { it.isEncrypted }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Zero-Extraction Reading: Reads the central directory in memory and builds
     * a virtual directory tree at the specified virtual path.
     */
    suspend fun listVirtualDirectory(
        zipFile: File,
        virtualPath: String = "",
        password: String? = null
    ): Result<List<ZipEntryItem>> = withContext(Dispatchers.IO) {
        try {
            val zf = ZipFile(zipFile)
            if (!password.isNullOrEmpty()) {
                zf.setPassword(password.toCharArray())
            }

            val headers = zf.fileHeaders ?: emptyList<FileHeader>()
            val normalizedPrefix = if (virtualPath.isEmpty()) "" else virtualPath.trimEnd('/') + "/"

            val foldersMap = mutableMapOf<String, MutableList<FileHeader>>()
            val directFiles = mutableListOf<ZipEntryItem>()

            for (header in headers) {
                val fullEntryName = header.fileName.replace('\\', '/')

                // Zip-Slip Protection: reject path traversal
                if (fullEntryName.contains("../") || fullEntryName.startsWith("/")) {
                    continue
                }

                if (normalizedPrefix.isNotEmpty() && !fullEntryName.startsWith(normalizedPrefix)) {
                    continue
                }

                val relativeName = fullEntryName.removePrefix(normalizedPrefix)
                if (relativeName.isEmpty()) continue

                val slashIndex = relativeName.indexOf('/')
                if (slashIndex != -1) {
                    // This entry is inside a subfolder
                    val folderName = relativeName.substring(0, slashIndex)
                    foldersMap.getOrPut(folderName) { mutableListOf() }.add(header)
                } else {
                    // Direct child file or empty directory entry
                    if (header.isDirectory) {
                        val folderName = relativeName.trimEnd('/')
                        foldersMap.getOrPut(folderName) { mutableListOf() }
                    } else {
                        val tempFile = File(header.fileName)
                        directFiles.add(
                            ZipEntryItem(
                                entryPath = fullEntryName,
                                name = relativeName,
                                isDirectory = false,
                                uncompressedSize = header.uncompressedSize,
                                compressedSize = header.compressedSize,
                                category = FileUtils.getCategory(tempFile),
                                isEncrypted = header.isEncrypted
                            )
                        )
                    }
                }
            }

            // Create folder items
            val folderItems = foldersMap.map { (folderName, childHeaders) ->
                ZipEntryItem(
                    entryPath = "$normalizedPrefix$folderName/",
                    name = folderName,
                    isDirectory = true,
                    uncompressedSize = childHeaders.sumOf { it.uncompressedSize },
                    compressedSize = childHeaders.sumOf { it.compressedSize },
                    category = com.chiezy.filemanager.util.FileCategory.OTHER,
                    childCount = childHeaders.size
                )
            }.sortedBy { it.name.lowercase() }

            val sortedFiles = directFiles.sortedBy { it.name.lowercase() }

            Result.success(folderItems + sortedFiles)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Streams a single entry without unpacking the whole archive
     */
    suspend fun getEntryInputStream(
        zipFile: File,
        entryPath: String,
        password: String? = null
    ): InputStream? = withContext(Dispatchers.IO) {
        try {
            val zf = ZipFile(zipFile)
            if (!password.isNullOrEmpty()) {
                zf.setPassword(password.toCharArray())
            }
            val header = zf.getFileHeader(entryPath) ?: return@withContext null
            zf.getInputStream(header)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun extractAll(
        zipFile: File,
        destinationDir: File,
        password: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val zf = ZipFile(zipFile)
            if (!password.isNullOrEmpty()) {
                zf.setPassword(password.toCharArray())
            }
            if (!destinationDir.exists()) destinationDir.mkdirs()

            // Safe extraction with Zip-Slip protection
            val headers = zf.fileHeaders ?: emptyList<FileHeader>()
            for (header in headers) {
                if (!FileUtils.isZipSlipSafe(destinationDir, header.fileName)) {
                    throw SecurityException("Malicious entry detected in zip: ${header.fileName}")
                }
            }

            zf.extractAll(destinationDir.absolutePath)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun extractEntries(
        zipFile: File,
        entryPaths: List<String>,
        destinationDir: File,
        password: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val zf = ZipFile(zipFile)
            if (!password.isNullOrEmpty()) {
                zf.setPassword(password.toCharArray())
            }
            if (!destinationDir.exists()) destinationDir.mkdirs()

            for (path in entryPaths) {
                if (!FileUtils.isZipSlipSafe(destinationDir, path)) {
                    throw SecurityException("Malicious entry detected in zip: $path")
                }
                val header = zf.getFileHeader(path)
                if (header != null) {
                    zf.extractFile(header, destinationDir.absolutePath)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun compressFiles(
        sourceFiles: List<File>,
        destinationZip: File,
        password: String? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val safeZip = FileUtils.getNonConflictingFile(destinationZip.parentFile ?: destinationZip, destinationZip.name)
            val zf = ZipFile(safeZip)

            val params = ZipParameters().apply {
                compressionMethod = CompressionMethod.DEFLATE
                compressionLevel = CompressionLevel.NORMAL
                if (!password.isNullOrEmpty()) {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                    zf.setPassword(password.toCharArray())
                }
            }

            for (file in sourceFiles) {
                if (file.isDirectory) {
                    zf.addFolder(file, params)
                } else if (file.isFile) {
                    zf.addFile(file, params)
                }
            }

            Result.success(safeZip)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
