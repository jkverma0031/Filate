package com.chiezy.filemanager.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

enum class FileCategory(val displayName: String) {
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    DOWNLOADS("Downloads"),
    ARCHIVES("Archives"),
    APKS("APKs"),
    OTHER("Other")
}

object FileUtils {

    private val imageExtensions = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "ico",
        "tiff", "tif", "avif", "psd", "dng", "raw", "arw", "cr2", "nef"
    )
    val videoExtensions = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "flv", "3gp", "3g2", "ts",
        "m4v", "wmv", "mpeg", "mpg", "vob", "mts", "m2ts", "ogv", "divx", "f4v", "asf", "rm", "rmvb"
    )
    val audioExtensions = setOf(
        "mp3", "wav", "aac", "m4a", "flac", "ogg", "opus", "wma", "mid", "midi",
        "amr", "aiff", "aif", "xmf", "alac", "ape", "wv", "mpc", "dsf", "dff",
        "ac3", "eac3", "dts", "mka", "oga", "spx", "caf", "3ga"
    )
    private val archiveExtensions = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")

    private val officeViewerExtensions = setOf(
        "doc", "docx", "odt", "rtf", "epub",
        "xls", "xlsx", "ods", "csv", "tsv",
        "ppt", "pptx", "odp",
        "mht", "mhtml", "eml", "vcf", "ics"
    )

    private val textExtensions = setOf(
        "txt", "log", "md", "markdown", "rst",
        "json", "jsonl", "xml", "svg", "html", "htm", "xhtml",
        "yaml", "yml", "toml", "ini", "cfg", "conf", "env", "properties", "gradle",
        "kt", "kts", "java", "py", "js", "mjs", "cjs", "ts", "tsx", "jsx",
        "c", "cpp", "cc", "h", "hpp", "cs", "go", "rs", "swift", "dart", "php", "rb", "lua", "r",
        "sh", "bash", "zsh", "bat", "cmd", "ps1", "sql", "css", "scss", "less"
    )

    private val docExtensions = setOf("pdf") + officeViewerExtensions + textExtensions

    fun getExtension(file: File): String = file.extension.lowercase(Locale.getDefault())

    fun getCategory(file: File): FileCategory {
        if (file.isDirectory) return FileCategory.OTHER
        val ext = getExtension(file)
        return when {
            imageExtensions.contains(ext) -> FileCategory.IMAGES
            videoExtensions.contains(ext) -> FileCategory.VIDEOS
            audioExtensions.contains(ext) -> FileCategory.AUDIO
            archiveExtensions.contains(ext) -> FileCategory.ARCHIVES
            ext == "apk" -> FileCategory.APKS
            docExtensions.contains(ext) -> FileCategory.DOCUMENTS
            else -> FileCategory.OTHER
        }
    }

    fun isImage(file: File): Boolean = !file.isDirectory && imageExtensions.contains(getExtension(file))
    fun isVideo(file: File): Boolean = !file.isDirectory && videoExtensions.contains(getExtension(file))
    fun isAudio(file: File): Boolean = !file.isDirectory && audioExtensions.contains(getExtension(file))
    fun isPdf(file: File): Boolean = !file.isDirectory && getExtension(file) == "pdf"
    fun isZip(file: File): Boolean = !file.isDirectory && getExtension(file) == "zip"
    fun isZipFile(file: File): Boolean = !file.isDirectory && getExtension(file) == "zip"
    fun isApk(file: File): Boolean = !file.isDirectory && getExtension(file) == "apk"
    fun isText(file: File): Boolean = !file.isDirectory && textExtensions.contains(getExtension(file))

    fun isInAppDocument(file: File): Boolean {
        if (file.isDirectory) return false
        val ext = getExtension(file)
        if (officeViewerExtensions.contains(ext) || textExtensions.contains(ext)) return true
        // Fallback: allow opening small unknown/extensionless files as plain text if they have no binary null bytes
        if (ext.isEmpty() && file.length() in 1L..512_000L) {
            return isLikelyPlainText(file)
        }
        return false
    }

    private fun isLikelyPlainText(file: File): Boolean {
        return try {
            file.inputStream().use { ins ->
                val buf = ByteArray(512)
                val read = ins.read(buf)
                if (read <= 0) return false
                for (i in 0 until read) {
                    if (buf[i] == 0.toByte()) return false
                }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun openFile(context: Context, file: File) {
        if (isApk(file)) {
            installApk(context, file)
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, getMimeType(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with"))
        } catch (_: Exception) {
            Toast.makeText(context, "No app found to open this file", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFile(context: Context, file: File) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = getMimeType(file)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share file via"))
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to share file", Toast.LENGTH_SHORT).show()
        }
    }

    fun installApk(context: Context, file: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(context, "Allow 'Install unknown apps' to install APKs directly", Toast.LENGTH_LONG).show()
                    val permIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(permIntent)
                    return
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            @Suppress("DEPRECATION")
            val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        } catch (e: Exception) {
            Toast.makeText(context, "Cannot install APK: ${e.localizedMessage ?: "Unknown error"}", Toast.LENGTH_SHORT).show()
        }
    }

    fun getMimeType(file: File): String {
        val ext = getExtension(file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        return mime ?: when {
            isImage(file) -> "image/*"
            isVideo(file) -> "video/*"
            isAudio(file) -> "audio/*"
            isText(file) -> "text/plain"
            ext == "pdf" -> "application/pdf"
            ext == "zip" -> "application/zip"
            ext == "apk" -> "application/vnd.android.package-archive"
            ext == "odp" -> "application/vnd.oasis.opendocument.presentation"
            ext == "ods" -> "application/vnd.oasis.opendocument.spreadsheet"
            ext == "odt" -> "application/vnd.oasis.opendocument.text"
            else -> "application/octet-stream"
        }
    }

    fun getNonConflictingFile(destinationDir: File, originalName: String): File {
        var targetFile = File(destinationDir, originalName)
        if (!targetFile.exists()) return targetFile
        val dotIndex = originalName.lastIndexOf('.')
        val baseName = if (dotIndex > 0) originalName.substring(0, dotIndex) else originalName
        val extension = if (dotIndex > 0) originalName.substring(dotIndex) else ""
        var counter = 1
        while (targetFile.exists()) {
            targetFile = File(destinationDir, "$baseName ($counter)$extension")
            counter++
        }
        return targetFile
    }

    fun isRestrictedPath(path: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val normalized = path.replace("\\", "/").lowercase(Locale.ROOT)
        return normalized.contains("/android/data") || normalized.contains("/android/obb")
    }

    fun isHiddenPath(path: String): Boolean {
        if (path.isBlank()) return false
        return path.replace("\\", "/").split('/').any { segment ->
            segment.startsWith(".") && segment != "." && segment != ".."
        }
    }

    fun isHiddenFile(file: File): Boolean = file.name.startsWith(".") || file.isHidden || isHiddenPath(file.absolutePath)

    fun isZipSlipSafe(targetDirectory: File, entryName: String): Boolean {
        val cleanEntry = entryName.trim()
        if (cleanEntry.startsWith("/") || cleanEntry.startsWith("\\")) return false
        val targetCanonical = targetDirectory.canonicalPath
        val resolved = File(targetDirectory, cleanEntry).canonicalPath
        val prefix = if (targetCanonical.endsWith(File.separator)) targetCanonical else targetCanonical + File.separator
        return resolved.startsWith(prefix) || resolved == targetCanonical
    }
}
