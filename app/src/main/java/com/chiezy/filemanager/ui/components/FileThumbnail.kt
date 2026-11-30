package com.chiezy.filemanager.ui.components

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.chiezy.filemanager.ui.theme.ThemedIconBadgeFrame
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.video.VideoFrameDecoder
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.ui.theme.LocalThemeStyle
import com.chiezy.filemanager.util.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// Warm, standard Android folder color
private val FolderColor = Color(0xFFF5A623)

@Composable
fun FileThumbnail(
    item: FileItem,
    size: Dp = 44.dp,
    showBackground: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val themeStyle = LocalThemeStyle.current
    val isCustomTheme = themeStyle.designerTheme != DesignerTheme.CLASSIC
    val isMediaThumb = (!item.isDirectory && (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS)) ||
        (item.isDirectory && !item.previewThumbnailPath.isNullOrEmpty())
    val shape = if (isCustomTheme && !isMediaThumb) themeStyle.iconContainerShape else RoundedCornerShape(10.dp)
    val folderTintColor = if (isCustomTheme) themeStyle.folderTint else FolderColor

    val shouldShowBg = showBackground && (
        !item.isDirectory && item.previewThumbnailPath.isNullOrEmpty()
    )
    val bgColor = if (!shouldShowBg || item.isDirectory) {
        Color.Transparent
    } else {
        when {
            item.category == FileCategory.IMAGES -> MaterialTheme.colorScheme.surfaceContainerHighest
            item.category == FileCategory.VIDEOS -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(
                width = if (isCustomTheme && !isMediaThumb) themeStyle.cardBorderWidth else 0.8.dp,
                color = if (isCustomTheme) {
                    themeStyle.cardBorderColor.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                },
                shape = shape
            )
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        when {
            // Folder with first-image preview (e.g. in Images Category / album view)
            item.isDirectory && !item.previewThumbnailPath.isNullOrEmpty() -> {
                val previewPath = item.previewThumbnailPath!!
                val previewRequest = remember(previewPath) {
                    val data: Any = if (previewPath.startsWith("content://") || previewPath.startsWith("file://")) {
                        android.net.Uri.parse(previewPath)
                    } else {
                        File(previewPath)
                    }
                    ImageRequest.Builder(context)
                        .data(data)
                        .size(240, 240)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = previewRequest,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shape)
                    )
                    // Small folder badge at bottom right to signify it is an album folder with slight border
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.7f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(size * 0.28f)
                        )
                    }
                }
            }

            // Standard generic folder with small centered specific icon ONLY for key standard directories
            item.isDirectory -> {
                val centerBadge = getFolderCenterBadge(item.name)
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = item.name,
                        tint = folderTintColor,
                        modifier = Modifier.size(size * 0.68f)
                    )
                    if (centerBadge != null) {
                        Icon(
                            imageVector = centerBadge,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .size(size * 0.30f)
                                .padding(top = (size * 0.04f))
                        )
                    }
                }
            }

            // Downsampled image/video thumbnail for ultra-fast, smooth 60/120fps scrolling
            item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS -> {
                val thumbRequest = remember(item.path, item.category) {
                    ImageRequest.Builder(context)
                        .data(File(item.path))
                        .size(180, 180)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .apply {
                            if (item.category == FileCategory.VIDEOS) {
                                decoderFactory(VideoFrameDecoder.Factory())
                            }
                        }
                        .build()
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (item.category == FileCategory.VIDEOS) Icons.Rounded.Movie else Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(size * 0.45f)
                    )
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // APK: Show extracted application icon or fall back to Android green icon
            item.category == FileCategory.APKS -> {
                val apkDrawable by produceState<Drawable?>(initialValue = apkIconCache.get(item.path), item.path) {
                    if (value == null) {
                        value = withContext(Dispatchers.IO) {
                            getApkIcon(context, item.path)
                        }
                    }
                }
                if (apkDrawable != null) {
                    AsyncImage(
                        model = apkDrawable,
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = "APK",
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier.size(size * 0.58f)
                    )
                }
            }

            // Audio
            item.category == FileCategory.AUDIO -> {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = "Audio",
                    tint = Color(0xFFE91E63),
                    modifier = Modifier.size(size * 0.58f)
                )
            }

            // Documents with extension-specific badges
            item.category == FileCategory.DOCUMENTS -> {
                val (docIcon, docTint) = when (item.extension.lowercase()) {
                    "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFE53935)
                    "doc", "docx" -> Icons.Rounded.Description to Color(0xFF1E88E5)
                    "xls", "xlsx", "csv" -> Icons.Rounded.Description to Color(0xFF43A047)
                    "ppt", "pptx" -> Icons.Rounded.Description to Color(0xFFFB8C00)
                    "kt", "java", "py", "json", "xml", "html", "js", "ts", "css", "cpp", "c" -> Icons.Rounded.Code to Color(0xFF00ACC1)
                    else -> Icons.Rounded.Description to Color(0xFF3949AB)
                }
                Icon(
                    imageVector = docIcon,
                    contentDescription = "Document",
                    tint = docTint,
                    modifier = Modifier.size(size * 0.58f)
                )
            }

            // Archives
            item.category == FileCategory.ARCHIVES -> {
                Icon(
                    imageVector = Icons.Rounded.FolderZip,
                    contentDescription = "Archive",
                    tint = Color(0xFFFF9800),
                    modifier = Modifier.size(size * 0.58f)
                )
            }

            // Generic File
            else -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
                    contentDescription = "File",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(size * 0.58f)
                )
            }
        }
    }
}

/**
 * Returns a small centered badge icon ONLY for standard well-known folder names.
 * All other folders (Alarms, Android, Audiobooks, Notifications, Podcasts, Recordings, Ringtones, etc.)
 * return null so they render as clean, generic folders.
 */
private fun getFolderCenterBadge(folderName: String): ImageVector? {
    val name = folderName.lowercase().trim()
    return when {
        name == "dcim" || name == "camera" -> Icons.Rounded.PhotoCamera
        name == "pictures" || name == "photos" || name == "screenshots" -> Icons.Rounded.Image
        name == "download" || name == "downloads" -> Icons.Rounded.Download
        name == "music" || name == "audio" -> Icons.Rounded.MusicNote
        name == "movies" || name == "video" || name == "videos" -> Icons.Rounded.Movie
        name == "documents" || name == "docs" -> Icons.Rounded.Description
        else -> null
    }
}

private val apkIconCache = LruCache<String, Drawable>(64)

private fun getApkIcon(context: Context, apkPath: String): Drawable? {
    apkIconCache.get(apkPath)?.let { return it }
    return try {
        val pm = context.packageManager
        val pi = pm.getPackageArchiveInfo(apkPath, 0) ?: return null
        val appInfo = pi.applicationInfo ?: return null
        appInfo.sourceDir = apkPath
        appInfo.publicSourceDir = apkPath
        appInfo.loadIcon(pm)?.also { apkIconCache.put(apkPath, it) }
    } catch (e: Exception) {
        null
    }
}
