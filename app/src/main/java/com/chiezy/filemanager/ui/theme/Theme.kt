package com.chiezy.filemanager.ui.theme

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Velocity
import androidx.core.view.WindowCompat
import com.chiezy.filemanager.data.model.ThemeConfig
import com.chiezy.filemanager.data.model.ThemeMode
import com.chiezy.filemanager.ui.components.DragSelectGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private class BouncyOverscrollEffect(
    private val scope: CoroutineScope
) : OverscrollEffect {
    private var offsetX by mutableFloatStateOf(0f)
    private var offsetY by mutableFloatStateOf(0f)
    private var settleJob: Job? = null

    override val isInProgress: Boolean
        get() = abs(offsetX) > 0.5f || abs(offsetY) > 0.5f

    override val node: DelegatableNode = object : Modifier.Node(), DrawModifierNode {
        override fun ContentDrawScope.draw() {
            val dx = offsetX
            val dy = offsetY
            if (abs(dx) < 0.25f && abs(dy) < 0.25f) {
                drawContent()
            } else {
                val stretchY = 1f + (abs(dy) / size.height.coerceAtLeast(1f)) * 0.38f
                val stretchX = 1f + (abs(dx) / size.width.coerceAtLeast(1f)) * 0.25f
                val pivotX = if (dx >= 0f) 0f else size.width
                val pivotY = if (dy >= 0f) 0f else size.height
                translate(left = dx * 0.35f, top = dy * 0.35f) {
                    scale(
                        scaleX = stretchX.coerceAtMost(1.06f),
                        scaleY = stretchY.coerceAtMost(1.10f),
                        pivot = Offset(pivotX, pivotY)
                    ) {
                        this@draw.drawContent()
                    }
                }
            }
        }
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset
    ): Offset {
        if (DragSelectGuard.isDraggingSelection) {
            return performScroll(delta)
        }
        settleJob?.cancel()
        settleJob = null

        val sameDirX = offsetX != 0f && sign(delta.x) != sign(offsetX)
        val sameDirY = offsetY != 0f && sign(delta.y) != sign(offsetY)

        var consumedByReturn = Offset.Zero
        if (sameDirX || sameDirY) {
            val rx = if (sameDirX) {
                val next = offsetX + delta.x * 0.55f
                if (sign(next) != sign(offsetX)) {
                    val used = -offsetX / 0.55f
                    offsetX = 0f
                    used
                } else {
                    offsetX = next
                    delta.x
                }
            } else 0f

            val ry = if (sameDirY) {
                val next = offsetY + delta.y * 0.55f
                if (sign(next) != sign(offsetY)) {
                    val used = -offsetY / 0.55f
                    offsetY = 0f
                    used
                } else {
                    offsetY = next
                    delta.y
                }
            } else 0f
            consumedByReturn = Offset(rx, ry)
        }

        val remaining = delta - consumedByReturn
        val scrolled = performScroll(remaining)
        val leftover = remaining - scrolled

        if (source == NestedScrollSource.UserInput && (abs(leftover.x) > 0.1f || abs(leftover.y) > 0.1f)) {
            if (abs(leftover.x) > 0.1f) {
                val resistance = 0.42f / (1f + abs(offsetX) / 260f)
                offsetX = (offsetX + leftover.x * resistance).coerceIn(-180f, 180f)
            }
            if (abs(leftover.y) > 0.1f) {
                val resistance = 0.42f / (1f + abs(offsetY) / 320f)
                offsetY = (offsetY + leftover.y * resistance).coerceIn(-220f, 220f)
            }
        }
        return consumedByReturn + scrolled
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity
    ) {
        settleJob?.cancel()
        val consumed = performFling(velocity)
        val leftover = velocity - consumed
        val targetKickX = (leftover.x * 0.03f).coerceIn(-90f, 90f)
        val targetKickY = (leftover.y * 0.03f).coerceIn(-110f, 110f)

        if (abs(targetKickX) > 2f) {
            offsetX = (offsetX + targetKickX).coerceIn(-180f, 180f)
        }
        if (abs(targetKickY) > 2f) {
            offsetY = (offsetY + targetKickY).coerceIn(-220f, 220f)
        }

        val startX = offsetX
        val startY = offsetY
        if (startX == 0f && startY == 0f) return

        val springSpec = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
        settleJob = scope.launch {
            if (startX != 0f) {
                launch {
                    Animatable(startX).animateTo(0f, animationSpec = springSpec) {
                        offsetX = value
                    }
                }
            }
            if (startY != 0f) {
                Animatable(startY).animateTo(0f, animationSpec = springSpec) {
                    offsetY = value
                }
            }
        }
        settleJob?.join()
    }
}

private class BouncyOverscrollFactory(
    private val scope: CoroutineScope
) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = BouncyOverscrollEffect(scope)
    override fun equals(other: Any?): Boolean = other is BouncyOverscrollFactory && other.scope === scope
    override fun hashCode(): Int = scope.hashCode()
}

/**
 * Adds a smooth elastic vertical stretch when a list/grid has fewer items than the viewport
 * ([canScroll] returns false), matching the native overscroll feel on full lists without
 * triggering recomposition on scroll-bound changes.
 */
@Composable
fun Modifier.shortListStretch(canScroll: () -> Boolean): Modifier {
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val settleAnim = remember { Animatable(0f) }
    var isSettling by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    val activeOffset = if (isSettling) settleAnim.value else dragOffset

    return this
        .pointerInput(viewConfig) {
            val touchSlop = viewConfig.touchSlop
            val maxStretch = 180f
            val tension = 280f
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (canScroll() || DragSelectGuard.isDraggingSelection) return@awaitEachGesture

                var totalDx = 0f
                var totalDy = 0f
                var rawAccumulatedY = 0f
                var isStretching = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break

                    if (canScroll() || DragSelectGuard.isDraggingSelection) {
                        if (isStretching) {
                            dragOffset = 0f
                            isSettling = false
                        }
                        isStretching = false
                        break
                    }

                    val delta = change.positionChangeIgnoreConsumed()
                    if (!isStretching) {
                        totalDx += delta.x
                        totalDy += delta.y
                        if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.15f) {
                            isStretching = true
                            settleJob?.cancel()
                            val currentVisual = if (isSettling) settleAnim.value else dragOffset
                            isSettling = false
                            rawAccumulatedY = currentVisual
                            dragOffset = currentVisual
                            change.consume()
                        } else if (abs(totalDx) > touchSlop) {
                            break
                        }
                    } else {
                        change.consume()
                        rawAccumulatedY += delta.y
                        val sign = if (rawAccumulatedY >= 0f) 1f else -1f
                        val rubberBand = maxStretch * (1f - kotlin.math.exp(-abs(rawAccumulatedY) / tension))
                        dragOffset = sign * rubberBand
                    }
                }

                if (isStretching && abs(dragOffset) > 0.5f) {
                    val startVal = dragOffset
                    settleJob?.cancel()
                    settleJob = scope.launch {
                        settleAnim.snapTo(startVal)
                        isSettling = true
                        dragOffset = 0f
                        settleAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.88f,
                                stiffness = 360f,
                                visibilityThreshold = 0.1f
                            )
                        )
                        isSettling = false
                    }
                } else if (isStretching) {
                    dragOffset = 0f
                }
            }
        }
        .graphicsLayer {
            val dy = activeOffset
            if (dy != 0f) {
                val h = size.height.coerceAtLeast(1f)
                scaleY = (1f + (abs(dy) / h) * 0.22f).coerceAtMost(1.06f)
                transformOrigin = TransformOrigin(0.5f, if (dy >= 0f) 0f else 1f)
                translationY = dy * 0.45f
            }
        }
}

fun syncSystemNightMode(context: Context, themeMode: ThemeMode) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val uiModeManager = context.getSystemService(UiModeManager::class.java) ?: return
        val target = when (themeMode) {
            ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
        }
        if (uiModeManager.nightMode != target) {
            uiModeManager.setApplicationNightMode(target)
        }
    }
}

@Composable
fun FileManagerTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()

    val isDark = when (themeConfig.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val palette = getAccentPalette(themeConfig.accentColor)
    val classicScheme = if (isDark) palette.dark else palette.light

    val resolved = resolveDesignerTheme(
        theme = themeConfig.designerTheme,
        isDarkMode = isDark,
        classicFallback = classicScheme
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(resolved.isDark, resolved.windowBackgroundColor) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !resolved.isDark
                insetsController.isAppearanceLightNavigationBars = !resolved.isDark
                window.setBackgroundDrawable(ColorDrawable(resolved.windowBackgroundColor.toArgb()))
            }
        }
    }

    val scope = rememberCoroutineScope()
    val bouncyOverscrollFactory = remember(scope) { BouncyOverscrollFactory(scope) }

    CompositionLocalProvider(
        LocalThemeStyle provides resolved.style,
        LocalOverscrollFactory provides bouncyOverscrollFactory
    ) {
        MaterialTheme(
            colorScheme = resolved.colorScheme,
            typography = Typography
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                ThemeBackdrop(
                    theme = themeConfig.designerTheme,
                    isDark = resolved.isDark
                )
                content()
            }
        }
    }
}
