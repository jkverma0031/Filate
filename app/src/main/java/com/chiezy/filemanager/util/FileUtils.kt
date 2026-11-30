package com.chiezy.filemanager.util

import android.os.Build
import android.webkit.MimeTypeMap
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

    private val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg")
    private val videoExtensions = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "flv", "3gp", "3g2", "ts",
        "m4v", "wmv", "mpeg", "mpg", "vob", "mts", "m2ts", "ogv", "divx", "f4v", "asf", "rm", "rmvb"
    )
    private val audioExtensions = setOf("mp3", "wav", "aac", "m4a", "flac", "ogg", "opus", "wma")
    private val docExtensions = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub", "csv", "tsv", "rtf", "odt", "md", "markdown",
        "json", "xml", "html", "htm", "xhtml", "css", "js", "ts", "kt", "kts", "java", "py", "c", "cpp", "h", "hpp",
        "log", "yaml", "yml", "ini", "conf", "properties", "gradle", "sh", "sql"
    )
    private val archiveExtensions = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
    private val textExtensions = setOf(
        "txt", "log", "md", "markdown", "json", "xml", "html", "htm", "xhtml", "css",
        "js", "ts", "kt", "kts", "java", "py", "c", "cpp", "h", "hpp", "csv", "tsv",
        "yaml", "yml", "ini", "conf", "properties", "gradle", "sh", "sql"
    )
    private val officeViewerExtensions = setOf(
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "tsv", "rtf", "odt", "epub"
    )

    fun getExtension(file: File): String {
        return file.extension.lowercase(Locale.getDefault())
    }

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
        return officeViewerExtensions.contains(ext) || textExtensions.contains(ext)
    }

    fun openFile(context: android.content.Context, file: File) {
        if (isApk(file)) {
            installApk(context, file)
            return
        }
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(uri, getMimeType(file))
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(android.content.Intent.createChooser(intent, "Open with"))
        } catch (_: Exception) {
            android.widget.Toast.makeText(context, "No app found to open this file", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun installApk(context: android.content.Context, file: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    android.widget.Toast.makeText(
                        context,
                        "Allow 'Install unknown apps' to install APKs directly",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    val permIntent = android.content.Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        android.net.Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(permIntent)
                    return
                }
            }
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val installIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(
                context,
                "Cannot install APK: ${e.localizedMessage ?: "Unknown error"}",
                android.widget.Toast.LENGTH_SHORT
            ).show()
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
            else -> "application/octet-stream"
        }
    }

    /**
     * Global Rule #2: Duplicate Filename Conflict Rule
     * When copying, moving, or extracting files into a folder where the filename already exists,
     * automatically rename to `filename (1).ext`, `filename (2).ext` rather than overwriting.
     */
    fun getNonConflictingFile(destinationDir: File, originalName: String): File {
        var targetFile = File(destinationDir, originalName)
        if (!targetFile.exists()) return targetFile

        val dotIndex = originalName.lastIndexOf('.')
        val baseName = if (dotIndex > 0) originalName.substring(0, dotIndex) else originalName
        val extension = if (dotIndex > 0) originalName.substring(dotIndex) else ""

        var counter = 1
        while (targetFile.exists()) {
            val newName = "$baseName ($counter)$extension"
            targetFile = File(destinationDir, newName)
            counter++
        }
        return targetFile
    }

    /**
     * Global Rule #4: Restricted System Folders
     * Accessing /Android/data or /Android/obb on Android 11+ (API 30+) is restricted by the OS.
     */
    fun isRestrictedPath(path: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val normalized = path.replace("\\", "/").lowercase(Locale.ROOT)
        return normalized.contains("/android/data") || normalized.contains("/android/obb")
    }

    /**
     * Returns true if the given path contains any dot-prefixed segment (hidden file or hidden ancestor folder).
     */
    fun isHiddenPath(path: String): Boolean {
        if (path.isBlank()) return false
        return path.replace("\\", "/").split('/').any { segment ->
            segment.startsWith(".") && segment != "." && segment != ".."
        }
    }

    /**
     * Returns true if the file/folder itself or any ancestor directory is hidden.
     */
    fun isHiddenFile(file: File): Boolean {
        return file.name.startsWith(".") || file.isHidden || isHiddenPath(file.absolutePath)
    }

    /**
     * Zip-Slip Protection: reject entries containing "../" path traversal sequences or leading slashes
     */
    fun isZipSlipSafe(targetDirectory: File, entryName: String): Boolean {
        val cleanEntry = entryName.trim()
        if (cleanEntry.startsWith("/") || cleanEntry.startsWith("\\")) return false
        val targetCanonical = targetDirectory.canonicalPath
        val resolved = File(targetDirectory, cleanEntry).canonicalPath
        val prefix = if (targetCanonical.endsWith(File.separator)) targetCanonical else targetCanonical + File.separator
        return resolved.startsWith(prefix) || resolved == targetCanonical
    }
}
