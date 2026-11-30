package com.chiezy.filemanager.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs

object DragSelectGuard {
    @Volatile
    var blockClickUntilMs: Long = 0L

    @Volatile
    var isDraggingSelection: Boolean = false

    fun blockBriefly(durationMs: Long = 220L) {
        blockClickUntilMs = android.os.SystemClock.elapsedRealtime() + durationMs
    }

    fun shouldIgnoreClick(): Boolean =
        android.os.SystemClock.elapsedRealtime() <= blockClickUntilMs
}

/**
 * Enables flagship-grade drag/swipe multi-selection on a [LazyVerticalGrid]:
 * 1. Long-press any item and drag in any direction (with edge auto-scroll) to select/deselect a range.
 * 2. When already in [isSelectMode], swipe horizontally across icons to select/deselect without
 *    needing to long-press again (vertical drags still scroll the grid normally).
 */
@Composable
fun Modifier.dragSelectGrid(
    gridState: LazyGridState,
    itemKeys: List<String>,
    selectedKeys: Set<String>,
    isSelectMode: Boolean,
    onSelectionChange: (Set<String>) -> Unit
): Modifier {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val currentKeys by rememberUpdatedState(itemKeys)
    val currentSelected by rememberUpdatedState(selectedKeys)
    val currentSelectMode by rememberUpdatedState(isSelectMode)
    val currentOnChange by rememberUpdatedState(onSelectionChange)

    var autoScrollSpeed by remember { mutableFloatStateOf(0f) }
    var activeAnchorIndex by remember { mutableStateOf<Int?>(null) }
    var activeBaseSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeIsAdding by remember { mutableStateOf(true) }
    var lastHitIndex by remember { mutableStateOf<Int?>(null) }
    var lastPointerPos by remember { mutableStateOf(Offset.Zero) }

    val edgeThresholdPx = with(density) { 56.dp.toPx() }
    val maxScrollStepPx = with(density) { 18.dp.toPx() }

    fun findGridIndexAt(position: Offset): Int? {
        val visible = gridState.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) return null
        // Exact hit first
        visible.firstOrNull { info ->
            position.x >= info.offset.x &&
                position.x <= info.offset.x + info.size.width &&
                position.y >= info.offset.y &&
                position.y <= info.offset.y + info.size.height
        }?.let { return it.index }

        // Nearest visible item when finger is in spacing/padding
        return visible.minByOrNull { info ->
            val cx = info.offset.x + info.size.width / 2f
            val cy = info.offset.y + info.size.height / 2f
            val dx = position.x - cx
            val dy = position.y - cy
            dx * dx + dy * dy
        }?.index
    }

    fun applyRange(anchor: Int, target: Int) {
        val keys = currentKeys
        if (keys.isEmpty()) return
        val start = minOf(anchor, target).coerceIn(0, keys.lastIndex)
        val end = maxOf(anchor, target).coerceIn(0, keys.lastIndex)
        val rangeSet = HashSet<String>(end - start + 1)
        for (i in start..end) {
            rangeSet.add(keys[i])
        }
        val next = if (activeIsAdding) {
            activeBaseSelection + rangeSet
        } else {
            activeBaseSelection - rangeSet
        }
        currentOnChange(next)
    }

    LaunchedEffect(autoScrollSpeed) {
        if (autoScrollSpeed == 0f) return@LaunchedEffect
        while (isActive && autoScrollSpeed != 0f && activeAnchorIndex != null) {
            gridState.scrollBy(autoScrollSpeed)
            val hit = findGridIndexAt(lastPointerPos)
            val anchor = activeAnchorIndex
            if (hit != null && anchor != null && hit != lastHitIndex) {
                lastHitIndex = hit
                applyRange(anchor, hit)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            delay(16L)
        }
    }

    fun updateEdgeAutoScroll(y: Float) {
        val viewportH = gridState.layoutInfo.viewportSize.height.toFloat()
        if (viewportH <= 0f) {
            autoScrollSpeed = 0f
            return
        }
        autoScrollSpeed = when {
            y < edgeThresholdPx -> {
                val factor = ((edgeThresholdPx - y) / edgeThresholdPx).coerceIn(0f, 1f)
                -maxScrollStepPx * factor
            }
            y > viewportH - edgeThresholdPx -> {
                val factor = ((y - (viewportH - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0f, 1f)
                maxScrollStepPx * factor
            }
            else -> 0f
        }
    }

    return this
        .then(if (currentSelectMode) Modifier.systemGestureExclusion() else Modifier)
        .pointerInput(gridState) {
            detectDragGesturesAfterLongPress(
                onDragStart = { offset ->
                    val hit = findGridIndexAt(offset) ?: return@detectDragGesturesAfterLongPress
                    val keys = currentKeys
                    if (hit !in keys.indices) return@detectDragGesturesAfterLongPress
                    val key = keys[hit]
                    DragSelectGuard.isDraggingSelection = true
                    DragSelectGuard.blockBriefly(1200L)
                    activeBaseSelection = currentSelected
                    activeIsAdding = !currentSelected.contains(key)
                    activeAnchorIndex = hit
                    lastHitIndex = hit
                    lastPointerPos = offset
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    applyRange(hit, hit)
                },
                onDrag = { change, _ ->
                    val anchor = activeAnchorIndex ?: return@detectDragGesturesAfterLongPress
                    change.consume()
                    DragSelectGuard.blockBriefly(1200L)
                    lastPointerPos = change.position
                    updateEdgeAutoScroll(change.position.y)
                    val hit = findGridIndexAt(change.position)
                    if (hit != null && hit != lastHitIndex) {
                        lastHitIndex = hit
                        applyRange(anchor, hit)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                onDragEnd = {
                    DragSelectGuard.isDraggingSelection = false
                    DragSelectGuard.blockBriefly(220L)
                    autoScrollSpeed = 0f
                    activeAnchorIndex = null
                    lastHitIndex = null
                },
                onDragCancel = {
                    DragSelectGuard.isDraggingSelection = false
                    DragSelectGuard.blockBriefly(220L)
                    autoScrollSpeed = 0f
                    activeAnchorIndex = null
                    lastHitIndex = null
                }
            )
        }
        .pointerInput(gridState, viewConfig) {
            val touchSlop = viewConfig.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentSelectMode) return@awaitEachGesture

                var totalDx = 0f
                var totalDy = 0f
                var isHorizontalSwiping = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break

                    if (!isHorizontalSwiping) {
                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y
                        if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy) * 1.35f) {
                            val hit = findGridIndexAt(down.position) ?: break
                            val keys = currentKeys
                            if (hit !in keys.indices) break
                            isHorizontalSwiping = true
                            DragSelectGuard.isDraggingSelection = true
                            DragSelectGuard.blockBriefly(1200L)
                            activeBaseSelection = currentSelected
                            activeIsAdding = !currentSelected.contains(keys[hit])
                            activeAnchorIndex = hit
                            lastHitIndex = hit
                            lastPointerPos = change.position
                            change.consume()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            applyRange(hit, hit)
                        } else if (abs(totalDy) > touchSlop) {
                            break
                        }
                    } else {
                        val anchor = activeAnchorIndex ?: break
                        change.consume()
                        lastPointerPos = change.position
                        updateEdgeAutoScroll(change.position.y)
                        val hit = findGridIndexAt(change.position)
                        if (hit != null && hit != lastHitIndex) {
                            lastHitIndex = hit
                            applyRange(anchor, hit)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }

                if (isHorizontalSwiping) {
                    DragSelectGuard.isDraggingSelection = false
                    DragSelectGuard.blockBriefly(220L)
                    autoScrollSpeed = 0f
                    activeAnchorIndex = null
                    lastHitIndex = null
                }
            }
        }
}

/**
 * Enables long-press + drag multi-selection (with edge auto-scroll) on a [LazyColumn].
 */
@Composable
fun Modifier.dragSelectList(
    listState: LazyListState,
    itemKeys: List<String>,
    selectedKeys: Set<String>,
    onSelectionChange: (Set<String>) -> Unit
): Modifier {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentKeys by rememberUpdatedState(itemKeys)
    val currentSelected by rememberUpdatedState(selectedKeys)
    val currentOnChange by rememberUpdatedState(onSelectionChange)

    var autoScrollSpeed by remember { mutableFloatStateOf(0f) }
    var activeAnchorIndex by remember { mutableStateOf<Int?>(null) }
    var activeBaseSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeIsAdding by remember { mutableStateOf(true) }
    var lastHitIndex by remember { mutableStateOf<Int?>(null) }
    var lastPointerY by remember { mutableFloatStateOf(0f) }

    val edgeThresholdPx = with(density) { 56.dp.toPx() }
    val maxScrollStepPx = with(density) { 18.dp.toPx() }

    fun findListIndexAt(y: Float): Int? {
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) return null
        visible.firstOrNull { info ->
            y >= info.offset && y <= info.offset + info.size
        }?.let { return it.index }
        return visible.minByOrNull { info ->
            val cy = info.offset + info.size / 2f
            abs(y - cy)
        }?.index
    }

    fun applyRange(anchor: Int, target: Int) {
        val keys = currentKeys
        if (keys.isEmpty()) return
        val start = minOf(anchor, target).coerceIn(0, keys.lastIndex)
        val end = maxOf(anchor, target).coerceIn(0, keys.lastIndex)
        val rangeSet = HashSet<String>(end - start + 1)
        for (i in start..end) {
            rangeSet.add(keys[i])
        }
        val next = if (activeIsAdding) {
            activeBaseSelection + rangeSet
        } else {
            activeBaseSelection - rangeSet
        }
        currentOnChange(next)
    }

    LaunchedEffect(autoScrollSpeed) {
        if (autoScrollSpeed == 0f) return@LaunchedEffect
        while (isActive && autoScrollSpeed != 0f && activeAnchorIndex != null) {
            listState.scrollBy(autoScrollSpeed)
            val hit = findListIndexAt(lastPointerY)
            val anchor = activeAnchorIndex
            if (hit != null && anchor != null && hit != lastHitIndex) {
                lastHitIndex = hit
                applyRange(anchor, hit)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            delay(16L)
        }
    }

    return this.pointerInput(listState) {
        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                val hit = findListIndexAt(offset.y) ?: return@detectDragGesturesAfterLongPress
                val keys = currentKeys
                if (hit !in keys.indices) return@detectDragGesturesAfterLongPress
                val key = keys[hit]
                DragSelectGuard.isDraggingSelection = true
                DragSelectGuard.blockBriefly(1200L)
                activeBaseSelection = currentSelected
                activeIsAdding = !currentSelected.contains(key)
                activeAnchorIndex = hit
                lastHitIndex = hit
                lastPointerY = offset.y
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                applyRange(hit, hit)
            },
            onDrag = { change, _ ->
                val anchor = activeAnchorIndex ?: return@detectDragGesturesAfterLongPress
                change.consume()
                DragSelectGuard.blockBriefly(1200L)
                lastPointerY = change.position.y
                val viewportH = listState.layoutInfo.viewportSize.height.toFloat()
                autoScrollSpeed = if (viewportH > 0f) {
                    when {
                        change.position.y < edgeThresholdPx -> {
                            val factor = ((edgeThresholdPx - change.position.y) / edgeThresholdPx).coerceIn(0f, 1f)
                            -maxScrollStepPx * factor
                        }
                        change.position.y > viewportH - edgeThresholdPx -> {
                            val factor = ((change.position.y - (viewportH - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0f, 1f)
                            maxScrollStepPx * factor
                        }
                        else -> 0f
                    }
                } else 0f

                val hit = findListIndexAt(change.position.y)
                if (hit != null && hit != lastHitIndex) {
                    lastHitIndex = hit
                    applyRange(anchor, hit)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            onDragEnd = {
                DragSelectGuard.isDraggingSelection = false
                DragSelectGuard.blockBriefly(220L)
                autoScrollSpeed = 0f
                activeAnchorIndex = null
                lastHitIndex = null
            },
            onDragCancel = {
                DragSelectGuard.isDraggingSelection = false
                DragSelectGuard.blockBriefly(220L)
                autoScrollSpeed = 0f
                activeAnchorIndex = null
                lastHitIndex = null
            }
        )
    }
}
