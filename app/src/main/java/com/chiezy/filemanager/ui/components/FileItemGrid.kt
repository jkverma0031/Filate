package com.chiezy.filemanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.ui.theme.LocalThemeStyle
import com.chiezy.filemanager.util.FileCategory

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileItemGrid(
    item: FileItem,
    isSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isMedia = ((item.category == FileCategory.IMAGES ||
            item.category == FileCategory.VIDEOS) && !item.isDirectory) ||
            !item.previewThumbnailPath.isNullOrEmpty()

    val themeStyle = LocalThemeStyle.current
    val isCustomTheme = themeStyle.designerTheme != DesignerTheme.CLASSIC
    val cardShape = themeStyle.tileShape

    val selectedBrush = remember(themeStyle.gradientStart, themeStyle.gradientEnd) {
        Brush.linearGradient(listOf(themeStyle.gradientStart, themeStyle.gradientEnd))
    }

    val selectionScale = if (isSelected) 0.95f else 1f

    val guardedClick = {
        if (!DragSelectGuard.shouldIgnoreClick()) {
            onClick()
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier.graphicsLayer {
                        scaleX = selectionScale
                        scaleY = selectionScale
                    }
                } else {
                    Modifier
                }
            )
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = guardedClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = guardedClick)
                }
            ),
        shape = cardShape,
        border = if (isSelected) {
            if (isCustomTheme) {
                BorderStroke(2.dp, selectedBrush)
            } else {
                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            }
        } else {
            BorderStroke(
                themeStyle.cardBorderWidth,
                if (isCustomTheme) {
                    themeStyle.gradientStart.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                }
            )
        },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isCustomTheme) 0.42f else 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
        ) {
            if (isMedia) {
                // ── Media Previews: Full-bleed uniform tile ──
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                ) {
                    FileThumbnail(
                        item = item,
                        size = 118.dp,
                        showBackground = false,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Video Duration Badge on Bottom Right Corner
                    if (item.category == FileCategory.VIDEOS) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val videoDurationText by produceState(
                            initialValue = videoDurationCache[item.path] ?: "...",
                            key1 = item.path
                        ) {
                            videoDurationCache[item.path]?.let {
                                value = it
                                return@produceState
                            }
                            val resolved = withContext(videoDurationDispatcher) {
                                resolveVideoDuration(context, item.path)
                            }
                            if (resolved != "00:00") {
                                videoDurationCache[item.path] = resolved
                            }
                            value = resolved
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = videoDurationText,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            } else {
                // ── Standard Folder / Document Grid Card (matching uniform 118.dp tile size) ──
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    FileThumbnail(
                        item = item,
                        size = 40.dp,
                        showBackground = false,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    if (item.isDirectory && item.childCount != null) {
                        Text(
                            text = if (item.childCount == 1) "1 item" else "${item.childCount} items",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Selection indicator badge
            androidx.compose.animation.AnimatedVisibility(
                visible = isSelectMode,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.3f),
                            shape = CircleShape
                        )
                        .then(
                            if (!isSelected) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape) else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}


private val videoDurationCache = java.util.concurrent.ConcurrentHashMap<String, String>()
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val videoDurationDispatcher = Dispatchers.IO.limitedParallelism(2)

private fun parseMp4DurationMs(file: java.io.File): Long {
    if (!file.exists() || !file.canRead() || file.length() < 32L) return 0L
    return runCatching {
        java.io.RandomAccessFile(file, "r").use { raf ->
            val fileLen = raf.length()
            var pos = 0L
            while (pos + 8L <= fileLen) {
                raf.seek(pos)
                val size32 = raf.readInt().toLong() and 0xFFFFFFFFL
                val typeBytes = ByteArray(4)
                raf.readFully(typeBytes)
                val type = String(typeBytes, Charsets.US_ASCII)
                val headerSize: Long
                val boxSize: Long
                if (size32 == 1L && pos + 16L <= fileLen) {
                    boxSize = raf.readLong()
                    headerSize = 16L
                } else if (size32 == 0L) {
                    boxSize = fileLen - pos
                    headerSize = 8L
                } else {
                    boxSize = size32
                    headerSize = 8L
                }
                if (boxSize < headerSize) break
                if (type == "moov") {
                    var innerPos = pos + headerSize
                    val moovEnd = (pos + boxSize).coerceAtMost(fileLen)
                    while (innerPos + 8L <= moovEnd) {
                        raf.seek(innerPos)
                        val iSize32 = raf.readInt().toLong() and 0xFFFFFFFFL
                        val iTypeBytes = ByteArray(4)
                        raf.readFully(iTypeBytes)
                        val iType = String(iTypeBytes, Charsets.US_ASCII)
                        val iHeader: Long
                        val iBoxSize: Long
                        if (iSize32 == 1L && innerPos + 16L <= moovEnd) {
                            iBoxSize = raf.readLong()
                            iHeader = 16L
                        } else {
                            iBoxSize = iSize32
                            iHeader = 8L
                        }
                        if (iBoxSize < iHeader) break
                        if (iType == "mvhd") {
                            raf.seek(innerPos + iHeader)
                            val version = raf.readUnsignedByte()
                            raf.skipBytes(3) // flags
                            if (version == 0) {
                                raf.skipBytes(8) // creation + modification
                                val timescale = raf.readInt().toLong() and 0xFFFFFFFFL
                                val duration = raf.readInt().toLong() and 0xFFFFFFFFL
                                if (timescale > 0L && duration > 0L) {
                                    return (duration * 1000L) / timescale
                                }
                            } else if (version == 1) {
                                raf.skipBytes(16) // creation + modification
                                val timescale = raf.readInt().toLong() and 0xFFFFFFFFL
                                val duration = raf.readLong()
                                if (timescale > 0L && duration > 0L) {
                                    return (duration * 1000L) / timescale
                                }
                            }
                            return 0L
                        }
                        innerPos += iBoxSize
                    }
                    return 0L
                }
                pos += boxSize
            }
            0L
        }
    }.getOrDefault(0L)
}

private fun resolveVideoDuration(context: android.content.Context, path: String): String {
    val file = java.io.File(path)
    val canonical = runCatching { file.canonicalPath }.getOrDefault(path)

    // 1. MediaStore lookup (DATA / canonicalPath / DISPLAY_NAME + SIZE)
    val mediaStoreMs = runCatching {
        context.contentResolver.query(
            android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(android.provider.MediaStore.Video.Media.DURATION),
            "${android.provider.MediaStore.Video.Media.DATA} = ? OR ${android.provider.MediaStore.Video.Media.DATA} = ?",
            arrayOf(path, canonical),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }?.takeIf { it > 0L } ?: if (file.exists()) {
            context.contentResolver.query(
                android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                arrayOf(android.provider.MediaStore.Video.Media.DURATION),
                "${android.provider.MediaStore.Video.Media.DISPLAY_NAME} = ? AND ${android.provider.MediaStore.Video.Media.SIZE} = ?",
                arrayOf(file.name, file.length().toString()),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            } ?: 0L
        } else 0L
    }.getOrDefault(0L)

    if (mediaStoreMs > 0L) {
        return FormatUtils.formatDuration(mediaStoreMs)
    }

    // 1b. Direct MP4/MOV/M4V mvhd box parser (zero native mediaserver overhead for 4K files)
    val mp4Ms = parseMp4DurationMs(file)
    if (mp4Ms > 0L) {
        return FormatUtils.formatDuration(mp4Ms)
    }

    // 2. MediaMetadataRetriever via ParcelFileDescriptor (reliable for large 4K files)
    val retriever = android.media.MediaMetadataRetriever()
    val retrieverMs = try {
        if (path.startsWith("content://")) {
            retriever.setDataSource(context, android.net.Uri.parse(path))
        } else if (file.exists() && file.canRead()) {
            android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                retriever.setDataSource(pfd.fileDescriptor)
            }
        } else {
            retriever.setDataSource(path)
        }
        retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
        0L
    } finally {
        runCatching { retriever.release() }
    }

    if (retrieverMs > 0L) {
        return FormatUtils.formatDuration(retrieverMs)
    }

    // 3. MediaExtractor fallback via ParcelFileDescriptor
    val extractor = android.media.MediaExtractor()
    val extractorMs = try {
        if (path.startsWith("content://")) {
            extractor.setDataSource(context, android.net.Uri.parse(path), null)
        } else if (file.exists() && file.canRead()) {
            android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                extractor.setDataSource(pfd.fileDescriptor)
            }
        } else {
            extractor.setDataSource(path)
        }
        var maxUs = 0L
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            if (format.containsKey(android.media.MediaFormat.KEY_DURATION)) {
                val us = format.getLong(android.media.MediaFormat.KEY_DURATION)
                if (us > maxUs) maxUs = us
            }
        }
        maxUs / 1000L
    } catch (_: Exception) {
        0L
    } finally {
        runCatching { extractor.release() }
    }

    return if (extractorMs > 0L) FormatUtils.formatDuration(extractorMs) else "00:00"
}
