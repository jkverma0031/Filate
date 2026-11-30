package com.chiezy.filemanager.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val FIVE_MAIN_COLORS = listOf(
    Color(0xFFFFFFFF), // White
    Color(0xFF111827), // Jet Black
    Color(0xFFEF4444), // Crimson Red
    Color(0xFF2563EB), // Royal Blue
    Color(0xFF10B981)  // Emerald
)

/**
 * Shared 5 main colors + 1 custom HSV color picker button with strictly uniform border width on all 4 sides.
 */
@Composable
fun CompactColorPickerRow(
    selectedColor: Color?,
    onSelectColor: (Color?) -> Unit,
    allowNone: Boolean = false,
    mainColors: List<Color> = FIVE_MAIN_COLORS,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    isDarkSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showCustomDialog by remember { mutableStateOf(false) }
    val ringInactive = if (isDarkSurface) Color.White.copy(alpha = 0.25f) else Color.Gray.copy(alpha = 0.35f)
    val isCustomSelected = selectedColor != null && selectedColor !in mainColors.take(5)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (allowNone) {
            val isNone = selectedColor == null
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (isNone) 2.5.dp else 1.2.dp,
                        color = if (isNone) accentColor else ringInactive,
                        shape = CircleShape
                    )
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(if (isDarkSurface) Color(0xFF1D202B) else MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { onSelectColor(null) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "None",
                    tint = if (isDarkSurface) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        mainColors.take(5).forEach { swatch ->
            val isSel = selectedColor == swatch
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (isSel) 2.5.dp else 1.2.dp,
                        color = if (isSel) accentColor else ringInactive,
                        shape = CircleShape
                    )
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .clickable { onSelectColor(swatch) }
            )
        }

        // 1 Custom HSV Color Selector Circle
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .border(
                    width = if (isCustomSelected) 2.5.dp else 1.2.dp,
                    color = if (isCustomSelected) accentColor else ringInactive,
                    shape = CircleShape
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(
                    brush = if (isCustomSelected) {
                        Brush.linearGradient(listOf(selectedColor!!, selectedColor))
                    } else {
                        Brush.sweepGradient(
                            listOf(
                                Color(0xFFFF3B30),
                                Color(0xFFFFCC00),
                                Color(0xFF34C759),
                                Color(0xFF00C7BE),
                                Color(0xFF007AFF),
                                Color(0xFFAF52DE),
                                Color(0xFFFF2D55),
                                Color(0xFFFF3B30)
                            )
                        )
                    }
                )
                .clickable { showCustomDialog = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Colorize,
                contentDescription = "Custom Color",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }

    if (showCustomDialog) {
        HsvColorPickerDialog(
            initialColor = selectedColor ?: mainColors.first(),
            onDismiss = { showCustomDialog = false },
            onConfirm = { picked ->
                onSelectColor(picked)
                showCustomDialog = false
            }
        )
    }
}

@Composable
fun HsvColorPickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit
) {
    val initHsv = remember(initialColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var sat by remember { mutableFloatStateOf(initHsv[1]) }
    var value by remember { mutableFloatStateOf(initHsv[2]) }

    val previewColor = remember(hue, sat, value) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)))
    }
    val pureHueColor = remember(hue) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    }
    var hexInput by remember(initialColor) {
        mutableStateOf(String.format("#%06X", 0xFFFFFF and initialColor.toArgb()))
    }

    fun syncHexFromHsv(h: Float, s: Float, v: Float) {
        val col = AndroidColor.HSVToColor(floatArrayOf(h, s, v))
        hexInput = String.format("#%06X", 0xFFFFFF and col)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick Custom Color", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Saturation x Value 2D square
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                sat = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                value = 1f - (pos.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                syncHexFromHsv(hue, sat, value)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                sat = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                syncHexFromHsv(hue, sat, value)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)))
                        drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.5.dp.toPx()))
                        drawCircle(Color.Black, radius = 7.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
                    }
                }

                // Hue Rainbow Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                hue = ((pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)) * 360f
                                syncHexFromHsv(hue, sat, value)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = ((change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)) * 360f
                                syncHexFromHsv(hue, sat, value)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Red, Color.Yellow, Color.Green,
                                    Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                )
                            )
                        )
                        val hx = (hue / 360f).coerceIn(0f, 1f) * size.width
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset((hx - 4.dp.toPx()).coerceIn(0f, size.width - 8.dp.toPx()), 1.dp.toPx()),
                            size = Size(8.dp.toPx(), size.height - 2.dp.toPx()),
                            cornerRadius = CornerRadius(4.dp.toPx()),
                            style = Stroke(2.dp.toPx())
                        )
                    }
                }

                // Live Preview & Manual Hex Code Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val cleaned = raw.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(9)
                            hexInput = cleaned
                            val norm = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
                            if (norm.length == 7 || norm.length == 9) {
                                runCatching {
                                    val parsed = AndroidColor.parseColor(norm)
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(parsed, hsv)
                                    hue = hsv[0]
                                    sat = hsv[1]
                                    value = hsv[2]
                                }
                            }
                        },
                        label = { Text("Hex Code") },
                        placeholder = { Text("#FF5500") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(previewColor) }, shape = RoundedCornerShape(12.dp)) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Sleek modern minimalist slider (replaces thick M3 Expressive vertical-bar slider across all tools).
 */
@Composable
fun ModernSleekSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    thumbInnerColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val curOnChange by rememberUpdatedState(onValueChange)
    val minV = valueRange.start
    val maxV = valueRange.endInclusive
    val span = (maxV - minV).coerceAtLeast(0.0001f)
    val norm = ((value - minV) / span).coerceIn(0f, 1f)
    val hasCenterZero = minV < 0f && maxV > 0f
    val zeroNorm = if (hasCenterZero) ((-minV) / span).coerceIn(0f, 1f) else 0f
    var isPressed by remember { mutableStateOf(false) }

    Canvas(
        modifier = modifier
            .height(30.dp)
            .pointerInput(minV, maxV) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    curOnChange(minV + frac * span)
                }
            }
            .pointerInput(minV, maxV) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isPressed = true
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        curOnChange(minV + frac * span)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        curOnChange(minV + frac * span)
                    },
                    onDragEnd = { isPressed = false },
                    onDragCancel = { isPressed = false }
                )
            }
    ) {
        val padX = 11.dp.toPx()
        val trackW = (size.width - padX * 2).coerceAtLeast(1f)
        val cy = size.height / 2f
        val trackH = 3.5.dp.toPx()

        drawLine(
            color = trackColor,
            start = Offset(padX, cy),
            end = Offset(padX + trackW, cy),
            strokeWidth = trackH
        )

        val startX = padX + minOf(zeroNorm, norm) * trackW
        val endX = padX + maxOf(zeroNorm, norm) * trackW
        drawLine(
            color = activeColor,
            start = Offset(startX, cy),
            end = Offset(endX, cy),
            strokeWidth = trackH
        )

        if (hasCenterZero) {
            drawCircle(
                color = Color.White.copy(alpha = 0.6f),
                radius = 3.dp.toPx(),
                center = Offset(padX + zeroNorm * trackW, cy)
            )
        }

        val thumbX = padX + norm * trackW
        val thumbR = if (isPressed) 9.dp.toPx() else 7.5.dp.toPx()
        drawCircle(
            color = activeColor.copy(alpha = 0.22f),
            radius = thumbR + 4.dp.toPx(),
            center = Offset(thumbX, cy)
        )
        drawCircle(
            color = thumbInnerColor,
            radius = thumbR,
            center = Offset(thumbX, cy)
        )
        drawCircle(
            color = activeColor,
            radius = thumbR,
            center = Offset(thumbX, cy),
            style = Stroke(2.2.dp.toPx())
        )
    }
}

/**
 * Tall interactive selection card used across all Filate Tools (Compressor, Converter, Merger, Doc2PDF, Watermark).
 */
@Composable
fun TallFilePickerCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
