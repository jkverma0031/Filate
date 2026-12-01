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

    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "gridSelectionScale"
    )

    val guardedClick = {
        if (!DragSelectGuard.shouldIgnoreClick()) {
            onClick()
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            }
            .clip(cardShape)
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
            BorderStroke(themeStyle.cardBorderWidth, themeStyle.bevelBorderBrush())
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
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isMedia) {
                // ── Media Previews: Full-bleed square tile with NO file name overlay ──
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(118.dp)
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
                        val videoDurationText by produceState(initialValue = "...", key1 = item.path) {
                            value = withContext(Dispatchers.IO) {
                                runCatching {
                                    val retriever = android.media.MediaMetadataRetriever()
                                    retriever.setDataSource(item.path)
                                    val time = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                                    retriever.release()
                                    if (time > 0) FormatUtils.formatDuration(time) else "00:00"
                                }.getOrDefault("00:00")
                            }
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
                // ── Standard Folder / Document Grid Card ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FileThumbnail(
                        item = item,
                        size = 44.dp,
                        showBackground = false,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    if (item.isDirectory && item.childCount != null) {
                        Text(
                            text = if (item.childCount == 1) "1 item" else "${item.childCount} items",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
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
