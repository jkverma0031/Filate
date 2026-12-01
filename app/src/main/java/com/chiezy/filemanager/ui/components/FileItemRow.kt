package com.chiezy.filemanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.FileItem
import com.chiezy.filemanager.ui.theme.LocalThemeStyle

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileItemRow(
    item: FileItem,
    isSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val themeStyle = LocalThemeStyle.current
    val isCustomTheme = themeStyle.designerTheme != DesignerTheme.CLASSIC
    val rowShape = if (isCustomTheme) themeStyle.tileShape else RoundedCornerShape(8.dp)

    val rowBackground = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isCustomTheme) 0.42f else 0.35f)
        isCustomTheme -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surface
    }

    val selectedBrush = remember(themeStyle.gradientStart, themeStyle.gradientEnd) {
        Brush.linearGradient(listOf(themeStyle.gradientStart, themeStyle.gradientEnd))
    }

    val borderModifier = Modifier.border(
        width = 1.dp,
        brush = when {
            isSelected && isCustomTheme -> selectedBrush
            isSelected -> Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary))
            isCustomTheme -> Brush.linearGradient(listOf(themeStyle.cardBorderColor.copy(alpha = 0.45f), themeStyle.cardBorderColor.copy(alpha = 0.45f)))
            else -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
        },
        shape = rowShape
    )

    val guardedClick = {
        if (!DragSelectGuard.shouldIgnoreClick()) {
            onClick()
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(rowShape)
            .background(rowBackground)
            .then(borderModifier)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = guardedClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = guardedClick)
                }
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = isSelectMode,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut()
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(28.dp)
                    .padding(end = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        FileThumbnail(item = item, size = 42.dp)

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${item.formattedSize}  ·  ${item.formattedDate}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
