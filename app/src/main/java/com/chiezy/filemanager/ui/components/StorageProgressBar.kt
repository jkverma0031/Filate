package com.chiezy.filemanager.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.StorageInfo
import com.chiezy.filemanager.ui.theme.LocalThemeStyle
import com.chiezy.filemanager.ui.theme.ThemeTileOrnament

@Composable
fun StorageAndCleanerCard(
    storageInfo: StorageInfo,
    onCardClick: () -> Unit,
    onCleanClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeStyle = LocalThemeStyle.current
    val isProTheme = themeStyle.designerTheme != DesignerTheme.CLASSIC

    val animatedProgress by animateFloatAsState(
        targetValue = storageInfo.progress,
        animationSpec = tween(durationMillis = 800),
        label = "storage_progress"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(themeStyle.tileShape)
            .clickable(onClick = onCardClick),
        shape = themeStyle.tileShape,
        border = if (isProTheme) {
            BorderStroke(themeStyle.cardBorderWidth, themeStyle.bevelBorderBrush())
        } else {
            null
        },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = if (isProTheme) {
            CardDefaults.cardElevation(defaultElevation = 0.dp)
        } else {
            CardDefaults.cardElevation()
        }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isProTheme) {
                ThemeTileOrnament(
                    ornament = themeStyle.ornamentType,
                    tint = themeStyle.gradientStart,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(themeStyle.gradientStart, themeStyle.gradientEnd)
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isProTheme) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(themeStyle.iconContainerShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                themeStyle.gradientStart.copy(alpha = 0.28f),
                                                themeStyle.gradientEnd.copy(alpha = 0.14f)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 0.9.dp,
                                        color = themeStyle.gradientStart.copy(alpha = 0.48f),
                                        shape = themeStyle.iconContainerShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storage,
                                    contentDescription = "Internal Storage",
                                    tint = themeStyle.gradientStart,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = "Internal Storage",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Internal Storage",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${storageInfo.usedFormatted} / ${storageInfo.totalFormatted}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val buttonContentColor = if (isProTheme) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        Color.White
                    }

                    ElevatedButton(
                        onClick = onCleanClick,
                        shape = if (isProTheme) themeStyle.iconContainerShape else RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.elevatedButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = buttonContentColor
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.CleaningServices,
                            contentDescription = null,
                            tint = buttonContentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Clean",
                            style = MaterialTheme.typography.labelLarge,
                            color = buttonContentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isProTheme) {
                    val clampedProgress = animatedProgress.coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        if (clampedProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(clampedProgress)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(themeStyle.gradientStart, themeStyle.gradientEnd)
                                        )
                                    )
                            )
                        }
                    }
                } else {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${(storageInfo.progress * 100).toInt()}% Used",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${storageInfo.freeFormatted} Free",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
