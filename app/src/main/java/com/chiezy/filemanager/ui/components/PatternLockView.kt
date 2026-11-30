package com.chiezy.filemanager.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.min

/**
 * Sleek, modern biometric-style Pattern Lock pad with animated node pulses,
 * glowing gradient path, haptic feedback, and intermediate-dot auto-connection.
 */
@Composable
fun PatternLockView(
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    enabled: Boolean = true,
    clearTrigger: Any? = null,
    onPatternComplete: (String) -> Unit
) {
    val selectedDots = remember { mutableStateListOf<Int>() }
    var currentTouch by remember { mutableStateOf<Offset?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val dotInactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow

    val activeColor by animateColorAsState(
        targetValue = if (isError) errorColor else primaryColor,
        animationSpec = tween(180),
        label = "patternActiveColor"
    )
    val activeAccent by animateColorAsState(
        targetValue = if (isError) errorColor.copy(alpha = 0.7f) else secondaryColor,
        animationSpec = tween(180),
        label = "patternAccentColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isError) errorColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        animationSpec = tween(180),
        label = "patternBorderColor"
    )

    // Animated node scales for smooth tactile pop
    val nodeScales = (0..8).map { idx ->
        animateFloatAsState(
            targetValue = if (selectedDots.contains(idx)) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "nodeScale_$idx"
        ).value
    }

    LaunchedEffect(clearTrigger) {
        selectedDots.clear()
        currentTouch = null
    }

    LaunchedEffect(isError) {
        if (isError) {
            delay(550)
            selectedDots.clear()
            currentTouch = null
        }
    }

    fun getIntermediateDot(a: Int, b: Int): Int? {
        val r1 = a / 3
        val c1 = a % 3
        val r2 = b / 3
        val c2 = b % 3
        val dr = r2 - r1
        val dc = c2 - c1
        if (dr % 2 == 0 && dc % 2 == 0) {
            val midR = (r1 + r2) / 2
            val midC = (c1 + c2) / 2
            val mid = midR * 3 + midC
            if (mid != a && mid != b) return mid
        }
        return null
    }

    fun addDotWithIntermediate(dot: Int) {
        if (selectedDots.contains(dot)) return
        if (selectedDots.isNotEmpty()) {
            val mid = getIntermediateDot(selectedDots.last(), dot)
            if (mid != null && !selectedDots.contains(mid)) {
                selectedDots.add(mid)
            }
        }
        selectedDots.add(dot)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .aspectRatio(1f),
        shape = RoundedCornerShape(36.dp),
        color = surfaceColor,
        border = BorderStroke(1.2.dp, borderColor),
        tonalElevation = 1.dp,
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(enabled, clearTrigger) {
                        if (!enabled) return@pointerInput

                        detectDragGestures(
                            onDragStart = { offset ->
                                selectedDots.clear()
                                val dim = min(size.width, size.height)
                                val padding = dim * 0.17f
                                val step = (dim - 2 * padding) / 2f
                                val hitRadius = step * 0.43f

                                for (i in 0..8) {
                                    val col = i % 3
                                    val row = i / 3
                                    val dotCenter = Offset(padding + col * step, padding + row * step)
                                    if (hypot(offset.x - dotCenter.x, offset.y - dotCenter.y) <= hitRadius) {
                                        addDotWithIntermediate(i)
                                        break
                                    }
                                }
                                currentTouch = offset
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val offset = change.position
                                currentTouch = offset
                                val dim = min(size.width, size.height)
                                val padding = dim * 0.17f
                                val step = (dim - 2 * padding) / 2f
                                val hitRadius = step * 0.43f

                                for (i in 0..8) {
                                    if (!selectedDots.contains(i)) {
                                        val col = i % 3
                                        val row = i / 3
                                        val dotCenter = Offset(padding + col * step, padding + row * step)
                                        if (hypot(offset.x - dotCenter.x, offset.y - dotCenter.y) <= hitRadius) {
                                            addDotWithIntermediate(i)
                                            break
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                currentTouch = null
                                if (selectedDots.isNotEmpty()) {
                                    val patternString = selectedDots.joinToString("")
                                    onPatternComplete(patternString)
                                    scope.launch {
                                        delay(240)
                                        selectedDots.clear()
                                    }
                                }
                            },
                            onDragCancel = {
                                currentTouch = null
                                selectedDots.clear()
                            }
                        )
                    }
            ) {
                val dim = min(size.width, size.height)
                val padding = dim * 0.17f
                val step = (dim - 2 * padding) / 2f

                val dotRadius = dim * 0.024f
                val ringRadius = dim * 0.088f
                val lineWidth = dim * 0.015f
                val glowWidth = dim * 0.050f

                // Subtle ambient backdrop glow inside pad
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(activeColor.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = dim * 0.55f
                    ),
                    radius = dim * 0.55f,
                    center = Offset(size.width / 2f, size.height / 2f)
                )

                val dotCenters = (0..8).map { i ->
                    val col = i % 3
                    val row = i / 3
                    Offset(padding + col * step, padding + row * step)
                }

                // Continuous smooth path with gradient & ambient bloom
                if (selectedDots.isNotEmpty()) {
                    val path = Path().apply {
                        val first = dotCenters[selectedDots.first()]
                        moveTo(first.x, first.y)
                        for (k in 1 until selectedDots.size) {
                            val pt = dotCenters[selectedDots[k]]
                            lineTo(pt.x, pt.y)
                        }
                        if (currentTouch != null) {
                            lineTo(currentTouch!!.x, currentTouch!!.y)
                        }
                    }

                    val strokeBrush = Brush.linearGradient(
                        colors = listOf(activeColor, activeAccent),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )

                    drawPath(
                        path = path,
                        color = activeColor.copy(alpha = 0.16f),
                        style = Stroke(width = glowWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = path,
                        brush = strokeBrush,
                        style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // 9 Modern Biometric Nodes
                dotCenters.forEachIndexed { i, center ->
                    val t = nodeScales[i].coerceIn(0f, 1.3f)

                    // Soft resting halo
                    drawCircle(
                        color = dotInactiveColor.copy(alpha = 0.10f),
                        radius = dotRadius * 2.1f,
                        center = center
                    )

                    if (t > 0.02f) {
                        // Expanding aura
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(activeColor.copy(alpha = 0.28f * t.coerceAtMost(1f)), Color.Transparent),
                                center = center,
                                radius = ringRadius * 1.45f * t
                            ),
                            radius = ringRadius * 1.45f * t,
                            center = center
                        )
                        // Precision outer ring
                        drawCircle(
                            color = activeColor.copy(alpha = 0.85f),
                            radius = ringRadius * t,
                            center = center,
                            style = Stroke(width = 1.75.dp.toPx())
                        )
                        // Glowing core
                        drawCircle(
                            color = activeColor,
                            radius = dotRadius * (1f + 0.55f * t),
                            center = center
                        )
                        // Specular center pinpoint
                        drawCircle(
                            color = Color.White,
                            radius = dotRadius * 0.5f * t.coerceAtMost(1f),
                            center = center
                        )
                    } else {
                        // Minimalist precision dot
                        drawCircle(
                            color = dotInactiveColor,
                            radius = dotRadius,
                            center = center
                        )
                    }
                }
            }
        }
    }
}
