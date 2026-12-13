package com.chiezy.filemanager.ui.viewer

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import com.chiezy.filemanager.util.FileUtils
import java.io.File

internal enum class ViewerPaperTheme(
    val label: String,
    val canvasBg: Color,
    val surfaceBg: Color,
    val cardBg: Color,
    val text: Color,
    val subText: Color,
    val border: Color,
    val accent: Color
) {
    LIGHT(
        label = "Light",
        canvasBg = Color(0xFFF1F4F9),
        surfaceBg = Color(0xFFFFFFFF),
        cardBg = Color(0xFFF8FAFC),
        text = Color(0xFF111827),
        subText = Color(0xFF6B7280),
        border = Color(0xFFE2E8F0),
        accent = Color(0xFF2563EB)
    ),
    SEPIA(
        label = "Sepia",
        canvasBg = Color(0xFFEBE2D0),
        surfaceBg = Color(0xFFF7F1E5),
        cardBg = Color(0xFFF1E8D6),
        text = Color(0xFF2B2118),
        subText = Color(0xFF705D49),
        border = Color(0xFFDDD1BA),
        accent = Color(0xFFB45309)
    ),
    DARK(
        label = "Dark",
        canvasBg = Color(0xFF0D0F14),
        surfaceBg = Color(0xFF151821),
        cardBg = Color(0xFF1D2230),
        text = Color(0xFFF3F4F6),
        subText = Color(0xFF9CA3AF),
        border = Color(0xFF282E3E),
        accent = Color(0xFF38BDF8)
    )
}

@Stable
internal class ViewerZoomState(
    val minScale: Float = 0.45f,
    val maxScale: Float = 4.0f
) {
    var scale by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var containerSize by mutableStateOf(IntSize.Zero)

    fun zoomBy(factor: Float) {
        val next = (scale * factor).coerceIn(minScale, maxScale)
        scale = next
        if (next <= 1.0f) {
            offset = Offset.Zero
        } else {
            clampOffset()
        }
    }

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    fun toggleDoubleTap() {
        if (scale != 1f) {
            reset()
        } else {
            scale = 2f
        }
    }

    fun clampOffset() {
        if (scale <= 1f) {
            offset = Offset.Zero
            return
        }
        val maxX = (containerSize.width * (scale - 1f)) / 2f
        val maxY = (containerSize.height * (scale - 1f)) / 2f
        offset = Offset(
            x = offset.x.coerceIn(-maxX, maxX),
            y = offset.y.coerceIn(-maxY, maxY)
        )
    }
}

@Composable
internal fun rememberViewerZoomState(
    minScale: Float = 0.45f,
    maxScale: Float = 4.0f
): ViewerZoomState = remember { ViewerZoomState(minScale, maxScale) }

internal fun Modifier.freeZoomStage(state: ViewerZoomState): Modifier = this
    .clipToBounds()
    .onSizeChanged { state.containerSize = it }
    .pointerInput(state) {
        detectTapGestures(onDoubleTap = { state.toggleDoubleTap() })
    }
    .pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                val pointerCount = event.changes.count { it.pressed }
                if (pointerCount >= 2) {
                    val zoomChange = event.calculateZoom()
                    val panChange = event.calculatePan()
                    val centroid = event.calculateCentroid(useCurrent = false)
                    val oldScale = state.scale
                    val nextScale = (oldScale * zoomChange).coerceIn(state.minScale, state.maxScale)
                    state.scale = if (nextScale in 0.96f..1.04f && zoomChange == 1f) 1f else nextScale
                    if (state.scale <= 1f) {
                        state.offset = Offset.Zero
                    } else {
                        val center = Offset(state.containerSize.width / 2f, state.containerSize.height / 2f)
                        val focalOffset = (centroid - center) * (1f - state.scale / oldScale)
                        state.offset += panChange + focalOffset
                        state.clampOffset()
                    }
                    event.changes.forEach { it.consume() }
                } else if (state.scale > 1.01f) {
                    val panChange = event.calculatePan()
                    if (panChange != Offset.Zero) {
                        val prevOffset = state.offset
                        state.offset += panChange
                        state.clampOffset()
                        if (state.offset != prevOffset) {
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }

internal fun Modifier.applyViewerZoomGraphics(state: ViewerZoomState): Modifier = this.graphicsLayer {
    scaleX = state.scale
    scaleY = state.scale
    translationX = state.offset.x
    translationY = state.offset.y
}

@Composable
internal fun ViewerTopBar(
    title: String,
    subtitle: String,
    theme: ViewerPaperTheme,
    showSearch: Boolean,
    onToggleSearch: () -> Unit,
    onNavigateBack: () -> Unit,
    onShare: () -> Unit,
    extraActions: @Composable () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.surfaceBg)
            .zIndex(10f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = theme.text)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = theme.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.subText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            extraActions()
            IconButton(onClick = onToggleSearch) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = "Find",
                    tint = if (showSearch) theme.accent else theme.text
                )
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Rounded.Share, contentDescription = "Share", tint = theme.text)
            }
        }
        HorizontalDivider(color = theme.border)
    }
}

@Composable
internal fun ViewerFindBar(
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    activeMatch: Int,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClose: () -> Unit,
    theme: ViewerPaperTheme
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.zIndex(10f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surfaceBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = theme.cardBg,
                    border = BorderStroke(1.dp, theme.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = theme.subText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text("Find in document...", fontSize = 13.sp, color = theme.subText)
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(color = theme.text, fontSize = 13.sp),
                                cursorBrush = SolidColor(theme.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (query.isNotEmpty()) {
                            Text(
                                text = if (matchCount == 0) "0/0" else "${activeMatch + 1}/$matchCount",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.subText
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onPrevMatch,
                    enabled = matchCount > 0,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.KeyboardArrowUp, "Previous", tint = if (matchCount > 0) theme.text else theme.subText)
                }
                IconButton(
                    onClick = onNextMatch,
                    enabled = matchCount > 0,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Next", tint = if (matchCount > 0) theme.text else theme.subText)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, "Close", tint = theme.text)
                }
            }
            HorizontalDivider(color = theme.border)
        }
    }
}

@Composable
internal fun ViewerZoomControlsPill(
    zoomState: ViewerZoomState,
    theme: ViewerPaperTheme,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = theme.surfaceBg.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, theme.border),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { zoomState.zoomBy(0.8f) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, "Zoom out", tint = theme.text, modifier = Modifier.size(16.dp))
            }
            Text(
                text = "${(zoomState.scale * 100).toInt()}%",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = theme.text,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { zoomState.reset() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { zoomState.zoomBy(1.25f) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, "Zoom in", tint = theme.text, modifier = Modifier.size(16.dp))
            }
        }
    }
}

internal fun buildHighlightedText(
    text: String,
    query: String,
    highlightBg: Color
): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var start = text.indexOf(query, ignoreCase = true)
        while (start >= 0) {
            addStyle(
                SpanStyle(background = highlightBg, fontWeight = FontWeight.Bold),
                start,
                start + query.length
            )
            start = text.indexOf(query, startIndex = start + query.length, ignoreCase = true)
        }
    }
}

internal fun shareViewerFile(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = FileUtils.getMimeType(file)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }.onFailure {
        Toast.makeText(context, "Unable to share file", Toast.LENGTH_SHORT).show()
    }
}
