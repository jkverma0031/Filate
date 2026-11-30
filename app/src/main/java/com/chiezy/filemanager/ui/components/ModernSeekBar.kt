package com.chiezy.filemanager.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp

/**
 * Sleek, modern capsule seekbar with smooth animated thumb and track expansion on scrub.
 */
@Composable
fun ModernSeekBar(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
    thumbColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableStateOf(1) }

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 3.5.dp,
        animationSpec = tween(150),
        label = "trackHeight"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 6.5.dp,
        animationSpec = tween(150),
        label = "thumbRadius"
    )

    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive.coerceAtLeast(minVal + 1f)
    val fraction = ((value - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)

    fun positionToValue(x: Float): Float {
        val ratio = (x / widthPx.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
        return minVal + ratio * (maxVal - minVal)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(minVal, maxVal) {
                detectTapGestures { offset ->
                    onValueChange(positionToValue(offset.x))
                    onValueChangeFinished()
                }
            }
            .pointerInput(minVal, maxVal) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        onValueChange(positionToValue(offset.x))
                    },
                    onDragEnd = {
                        isDragging = false
                        onValueChangeFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                        onValueChangeFinished()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onValueChange(positionToValue(change.position.x))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
            val cy = size.height / 2f
            val trackH = trackHeight.toPx()
            val radius = trackH / 2f
            val thumbR = thumbRadius.toPx()
            val usableWidth = (size.width - thumbR * 2f).coerceAtLeast(1f)
            val thumbX = thumbR + fraction * usableWidth

            // Inactive background track
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(thumbR, cy - trackH / 2f),
                size = Size(usableWidth, trackH),
                cornerRadius = CornerRadius(radius, radius)
            )

            // Active progress track
            val activeW = (thumbX - thumbR).coerceAtLeast(0f)
            if (activeW > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(thumbR, cy - trackH / 2f),
                    size = Size(activeW, trackH),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            // Subtle thumb halo when dragging
            if (isDragging) {
                drawCircle(
                    color = activeColor.copy(alpha = 0.28f),
                    radius = thumbR * 1.75f,
                    center = Offset(thumbX, cy)
                )
            }

            // Crisp thumb circle
            drawCircle(
                color = thumbColor,
                radius = thumbR,
                center = Offset(thumbX, cy)
            )
        }
    }
}
