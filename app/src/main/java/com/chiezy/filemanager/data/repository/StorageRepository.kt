package com.chiezy.filemanager.data.repository

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import androidx.core.content.ContextCompat
import com.chiezy.filemanager.data.model.StorageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class StorageVolumeKind {
    INTERNAL,
    SD_CARD,
    USB_DRIVE,
    EXTERNAL
}

data class StorageDevice(
    val id: String,
    val name: String,
    val path: String,
    val isRemovable: Boolean,
    val storageInfo: StorageInfo,
    val kind: StorageVolumeKind = if (isRemovable) StorageVolumeKind.SD_CARD else StorageVolumeKind.INTERNAL
)

class StorageRepository(private val context: Context) {

    suspend fun getInternalStorageInfo(): StorageInfo = withContext(Dispatchers.IO) {
        statDirectory(Environment.getExternalStorageDirectory())
    }

    private fun statDirectory(dir: File): StorageInfo {
        return try {
            val stat = StatFs(dir.path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            StorageInfo(totalBytes = total, usedBytes = (total - free).coerceAtLeast(0L), freeBytes = free)
        } catch (_: Exception) {
            StorageInfo()
        }
    }

    private fun classifyVolume(description: String, path: String): StorageVolumeKind {
        val text = "$description $path".lowercase()
        return when {
            text.contains("usb") || text.contains("otg") || text.contains("flash") ||
                text.contains("sandisk") || text.contains("kingston") || text.contains("ssd") ||
                text.contains("drive") || text.contains("sda") || text.contains("sdb") -> StorageVolumeKind.USB_DRIVE
            text.contains("sd") || text.contains("card") || text.contains("tf") -> StorageVolumeKind.SD_CARD
            else -> StorageVolumeKind.EXTERNAL
        }
    }

    suspend fun getStorageDevices(): List<StorageDevice> = withContext(Dispatchers.IO) {
        val devices = mutableListOf<StorageDevice>()
        val seenPaths = mutableSetOf<String>()

        fun addDeviceIfValid(dir: File?, label: String, isRemovable: Boolean) {
            if (dir == null || !dir.exists() || !dir.canRead()) return
            val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!seenPaths.add(canonical)) return
            val info = statDirectory(dir)
            if (info.totalBytes <= 0L) return
            val kind = if (!isRemovable) StorageVolumeKind.INTERNAL else classifyVolume(label, canonical)
            val finalLabel = label.ifBlank {
                when (kind) {
                    StorageVolumeKind.INTERNAL -> "Internal Storage"
                    StorageVolumeKind.USB_DRIVE -> "USB Drive"
                    StorageVolumeKind.SD_CARD -> "SD Card"
                    StorageVolumeKind.EXTERNAL -> dir.name.ifBlank { "External Storage" }
                }
            }
            devices.add(
                StorageDevice(
                    id = "${kind.name.lowercase()}_${devices.size}",
                    name = finalLabel,
                    path = dir.absolutePath,
                    isRemovable = isRemovable,
                    storageInfo = info,
                    kind = kind
                )
            )
        }

        // 1. Primary Internal Storage
        addDeviceIfValid(
            dir = Environment.getExternalStorageDirectory(),
            label = "Internal Storage",
            isRemovable = false
        )

        // 2. Discover ALL mounted volumes via StorageManager (SD Cards, USB OTG, External SSDs, Multi-card readers)
        try {
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            if (storageManager != null) {
                for (volume in storageManager.storageVolumes) {
                    if (volume.isPrimary) continue
                    val mounted = volume.state == Environment.MEDIA_MOUNTED ||
                        volume.state == Environment.MEDIA_MOUNTED_READ_ONLY
                    if (!mounted) continue

                    val fileDir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        volume.directory
                    } else {
                        try {
                            val getPathMethod = volume.javaClass.getMethod("getPath")
                            val pathStr = getPathMethod.invoke(volume) as? String
                            if (pathStr != null) File(pathStr) else null
                        } catch (_: Exception) {
                            null
                        }
                    }

                    val desc = volume.getDescription(context)
                    addDeviceIfValid(fileDir, desc, isRemovable = true)
                }
            }

            // 3. Always inspect getExternalFilesDirs for secondary volumes missed by StorageManager
            val externalDirs = ContextCompat.getExternalFilesDirs(context, null)
            for (dir in externalDirs) {
                if (dir != null) {
                    val rootPath = dir.absolutePath.substringBefore("/Android/data")
                    val rootDir = File(rootPath)
                    if (rootDir.exists() && rootDir.canRead()) {
                        val autoLabel = if (rootDir.name.contains("sd", ignoreCase = true)) "SD Card" else "External Drive"
                        addDeviceIfValid(rootDir, autoLabel, isRemovable = true)
                    }
                }
            }

            // 4. Inspect /storage/* and /mnt/media_rw/* direct mount points (e.g. OTG / multi-slot USB readers)
            val storageRoot = File("/storage")
            storageRoot.listFiles()?.forEach { child ->
                if (child.isDirectory && child.name != "emulated" && child.name != "self" && child.canRead()) {
                    addDeviceIfValid(child, "USB Drive (${child.name})", isRemovable = true)
                }
            }

            val mntMediaRoot = File("/mnt/media_rw")
            mntMediaRoot.listFiles()?.forEach { child ->
                if (child.isDirectory && child.canRead()) {
                    addDeviceIfValid(child, "External Storage (${child.name})", isRemovable = true)
                }
            }
        } catch (_: Exception) {
            // Graceful fallback
        }

        // Disambiguate duplicate names when multiple external drives/USB devices are attached
        val nameCounts = devices.groupingBy { it.name }.eachCount()
        val nameIndex = mutableMapOf<String, Int>()
        val finalDevices = devices.map { dev ->
            if ((nameCounts[dev.name] ?: 0) > 1) {
                val idx = (nameIndex[dev.name] ?: 0) + 1
                nameIndex[dev.name] = idx
                dev.copy(name = "${dev.name} $idx")
            } else {
                dev
            }
        }

        finalDevices
    }
}
