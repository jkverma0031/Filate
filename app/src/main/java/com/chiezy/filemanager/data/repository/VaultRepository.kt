package com.chiezy.filemanager.data.repository

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.UserManager
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

data class VaultItem(
    val id: String,
    val originalName: String,
    val originalPath: String,
    val mimeType: String,
    val size: Long,
    val dateHidden: Long,
    val encryptedFileName: String
) {
    val formattedSize: String
        get() = FormatUtils.formatBytes(size)

    val formattedDate: String
        get() = FormatUtils.formatDate(dateHidden)
}

class VaultRepository(private val context: Context) {

    // The dedicated, sandboxed private vault space where files and folders reside permanently
    private val vaultSpaceDir = File(context.filesDir, "vault_space").apply { if (!exists()) mkdirs() }

    // Legacy vault directory for automatic migration of previously encrypted items
    private val legacyVaultDir = File(context.filesDir, "vault")
    private val legacyCatalogFile = File(legacyVaultDir, "vault_catalog.json")

    // Tracks the original public directories from which files were secured into the vault
    private val originsFile = File(context.filesDir, "vault_origins.json")

    private fun loadOrigins(): MutableMap<String, String> {
        if (!originsFile.exists()) return mutableMapOf()
        return try {
            val json = JSONObject(originsFile.readText())
            val map = mutableMapOf<String, String>()
            json.keys().forEach { k -> map[k] = json.getString(k) }
            map
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    private fun saveOrigins(map: Map<String, String>) {
        try {
            val json = JSONObject()
            map.forEach { (k, v) -> json.put(k, v) }
            originsFile.writeText(json.toString())
        } catch (_: Exception) {}
    }

    fun saveOriginalLocation(vaultFileName: String, originalParentPath: String) {
        val map = loadOrigins()
        map[vaultFileName] = originalParentPath
        saveOrigins(map)
    }

    fun getOriginalLocation(vaultFileName: String): String? {
        return loadOrigins()[vaultFileName]
    }

    fun removeOriginalLocation(vaultFileName: String) {
        val map = loadOrigins()
        if (map.remove(vaultFileName) != null) {
            saveOrigins(map)
        }
    }

    init {
        migrateLegacyVaultIfNeeded()
    }

    fun getVaultRootDir(): File = vaultSpaceDir

    /**
     * Seamlessly migrates any legacy .enc items into the real vault file space
     */
    private fun migrateLegacyVaultIfNeeded() {
        if (!legacyCatalogFile.exists()) return
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val keyAlias = "FileManagerVaultKey"
            val secretKey = if (keyStore.containsAlias(keyAlias)) {
                keyStore.getKey(keyAlias, null) as? javax.crypto.SecretKey
            } else {
                val fallbackFile = File(context.filesDir, ".vault_key")
                if (fallbackFile.exists()) {
                    javax.crypto.spec.SecretKeySpec(fallbackFile.readBytes(), "AES")
                } else null
            }

            val jsonStr = legacyCatalogFile.readText()
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val encFileName = obj.optString("encryptedFileName")
                val origName = obj.optString("originalName", "migrated_file_$i")
                val encFile = File(legacyVaultDir, encFileName)
                if (encFile.exists() && secretKey != null) {
                    val destFile = FileUtils.getNonConflictingFile(vaultSpaceDir, origName)
                    try {
                        FileInputStream(encFile).use { fis ->
                            val iv = ByteArray(12)
                            fis.read(iv)
                            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                            FileOutputStream(destFile).use { fos ->
                                val buffer = ByteArray(8192)
                                var read: Int
                                while (fis.read(buffer).also { read = it } != -1) {
                                    val out = cipher.update(buffer, 0, read)
                                    if (out != null) fos.write(out)
                                }
                                val finalBytes = cipher.doFinal()
                                if (finalBytes != null) fos.write(finalBytes)
                            }
                        }
                        encFile.delete()
                    } catch (_: Exception) {}
                }
            }
            legacyCatalogFile.delete()
        } catch (_: Exception) {}
    }

    /**
     * Lists all folders and files inside the current vault directory
     */
    suspend fun listVaultItems(directory: File = vaultSpaceDir): List<FileItem> = withContext(Dispatchers.IO) {
        if (!directory.exists()) directory.mkdirs()
        val files = directory.listFiles() ?: return@withContext emptyList()
        files.map { f -> FileItem.fromFile(f) }
    }

    /**
     * Compatibility helper
     */
    suspend fun getVaultItems(): List<VaultItem> = withContext(Dispatchers.IO) {
        val items = listVaultItems(vaultSpaceDir)
        items.map {
            VaultItem(
                id = it.path.hashCode().toString(),
                originalName = it.name,
                originalPath = it.path,
                mimeType = it.mimeType,
                size = it.size,
                dateHidden = it.lastModified,
                encryptedFileName = it.name
            )
        }
    }

    /**
     * Create a directory inside the vault
     */
    suspend fun createFolder(parentDir: File, name: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Folder name cannot be empty"))
            val target = File(parentDir, trimmed)
            if (target.exists()) return@withContext Result.failure(IllegalArgumentException("Folder already exists"))
            if (target.mkdirs()) {
                Result.success(target)
            } else {
                Result.failure(IllegalStateException("Could not create folder"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Create a file directly inside the vault (e.g. notes.txt)
     */
    suspend fun createFile(parentDir: File, name: String, content: String = ""): Result<File> = withContext(Dispatchers.IO) {
        try {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@withContext Result.failure(IllegalArgumentException("File name cannot be empty"))
            val target = File(parentDir, trimmed)
            if (target.exists()) return@withContext Result.failure(IllegalArgumentException("File already exists"))
            target.writeText(content)
            Result.success(target)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Moves a file or folder from public storage into the vault directory
     */
    suspend fun hideFile(sourceFile: File, targetDir: File = vaultSpaceDir): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists()) {
                return@withContext Result.failure(IllegalArgumentException("Source does not exist: ${sourceFile.path}"))
            }
            if (!targetDir.exists()) targetDir.mkdirs()

            val destination = FileUtils.getNonConflictingFile(targetDir, sourceFile.name)
            val origPath = sourceFile.absolutePath

            if (sourceFile.isDirectory) {
                sourceFile.copyRecursively(destination, overwrite = true)
                sourceFile.deleteRecursively()
            } else {
                sourceFile.copyTo(destination, overwrite = true)
                sourceFile.delete()
            }

            // Clean up from public MediaStore database
            try {
                val uri = android.provider.MediaStore.Files.getContentUri("external")
                context.contentResolver.delete(
                    uri,
                    "${android.provider.MediaStore.Files.FileColumns.DATA} = ?",
                    arrayOf(origPath)
                )
            } catch (_: Exception) {}
            MediaScannerConnection.scanFile(context, arrayOf(origPath), null, null)

            // Record original directory for accurate restore
            val parentPath = sourceFile.parent ?: ""
            if (parentPath.isNotEmpty()) {
                saveOriginalLocation(destination.name, parentPath)
            }

            Result.success(destination)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Recursively returns all folders inside the vault space
     */
    suspend fun getAllVaultFolders(): List<File> = withContext(Dispatchers.IO) {
        val list = mutableListOf<File>()
        list.add(vaultSpaceDir)
        fun collectDirs(dir: File) {
            dir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name.lowercase() }?.forEach { sub ->
                list.add(sub)
                collectDirs(sub)
            }
        }
        collectDirs(vaultSpaceDir)
        list
    }

    /**
     * Moves a file or folder inside the vault into another directory within the vault
     */
    suspend fun moveVaultItem(sourceItem: File, targetFolder: File): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!sourceItem.exists()) {
                return@withContext Result.failure(IllegalArgumentException("Source does not exist: ${sourceItem.path}"))
            }
            if (!targetFolder.exists() || !targetFolder.isDirectory) {
                return@withContext Result.failure(IllegalArgumentException("Target folder does not exist: ${targetFolder.path}"))
            }
            if (sourceItem.canonicalPath == targetFolder.canonicalPath) {
                return@withContext Result.failure(IllegalArgumentException("Cannot move folder into itself"))
            }
            if (targetFolder.canonicalPath.startsWith(sourceItem.canonicalPath + File.separator)) {
                return@withContext Result.failure(IllegalArgumentException("Cannot move a folder into its own subfolder"))
            }

            val destination = FileUtils.getNonConflictingFile(targetFolder, sourceItem.name)
            if (sourceItem.isDirectory) {
                sourceItem.copyRecursively(destination, overwrite = true)
                sourceItem.deleteRecursively()
            } else {
                sourceItem.copyTo(destination, overwrite = true)
                sourceItem.delete()
            }

            // If name changed due to conflict resolution, update origin mapping
            if (destination.name != sourceItem.name) {
                val orig = getOriginalLocation(sourceItem.name)
                if (orig != null) {
                    saveOriginalLocation(destination.name, orig)
                    removeOriginalLocation(sourceItem.name)
                }
            }

            Result.success(destination)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Restores/exports a file or directory out of the vault into public storage (original location or targetDir)
     */
    suspend fun restoreFile(vaultFile: File, targetDir: File? = null): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!vaultFile.exists()) {
                return@withContext Result.failure(IllegalStateException("Vault file missing: ${vaultFile.path}"))
            }

            // Prefer explicitly chosen target directory, then recorded original directory, then standard Downloads
            val destinationDir = targetDir
                ?: getOriginalLocation(vaultFile.name)?.let { origPath ->
                    val dir = File(origPath)
                    if (dir.exists() || dir.mkdirs()) dir else null
                }
                ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply {
                    if (!exists()) mkdirs()
                }

            val restoredFile = FileUtils.getNonConflictingFile(destinationDir, vaultFile.name)

            if (vaultFile.isDirectory) {
                vaultFile.copyRecursively(restoredFile, overwrite = true)
                vaultFile.deleteRecursively()
            } else {
                vaultFile.copyTo(restoredFile, overwrite = true)
                vaultFile.delete()
            }

            // Clean up recorded original path
            removeOriginalLocation(vaultFile.name)

            // Scan restored file so it immediately shows up in gallery and file pickers
            MediaScannerConnection.scanFile(context, arrayOf(restoredFile.absolutePath), null, null)

            Result.success(restoredFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFile(item: VaultItem, targetDir: File? = null): Result<File> = withContext(Dispatchers.IO) {
        val file = File(item.originalPath).let { if (it.exists()) it else File(vaultSpaceDir, item.originalName) }
        restoreFile(file, targetDir)
    }

    /**
     * Delete a file or directory permanently from the vault
     */
    suspend fun deletePermanently(file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            if (file.isDirectory) file.deleteRecursively() else file.delete()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Rename a file or directory within the vault
     */
    suspend fun renameVaultItem(file: File, newName: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val parent = file.parentFile ?: vaultSpaceDir
            val newFile = File(parent, newName.trim())
            if (newFile.exists()) return@withContext Result.failure(IllegalArgumentException("Name already exists"))
            if (file.renameTo(newFile)) {
                Result.success(newFile)
            } else {
                Result.failure(IllegalStateException("Failed to rename"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Import a content URI from system picker into current vault directory
     */
    suspend fun importUriToVault(uri: android.net.Uri, targetDir: File = vaultSpaceDir): Result<File> = withContext(Dispatchers.IO) {
        try {
            var fileName = "imported_${System.currentTimeMillis()}"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex != -1) {
                    cursor.getString(nameIndex)?.let { fileName = it }
                }
            }

            if (!targetDir.exists()) targetDir.mkdirs()
            val destFile = FileUtils.getNonConflictingFile(targetDir, fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Could not read input stream"))

            Result.success(destFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Direct file access helper: in-app viewers can read the private file directly
     */
    suspend fun decryptFileToCache(item: VaultItem): Result<File> = withContext(Dispatchers.IO) {
        val file = File(item.originalPath).let { if (it.exists()) it else File(vaultSpaceDir, item.originalName) }
        if (file.exists()) Result.success(file) else Result.failure(IllegalStateException("File not found"))
    }

    fun isRunningInPrivateSpace(): Boolean {
        return if (Build.VERSION.SDK_INT >= 35) {
            try {
                val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
                um?.isProfile ?: false
            } catch (e: Exception) {
                false
            }
        } else {
            false
        }
    }
}
