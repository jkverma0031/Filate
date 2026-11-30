package com.chiezy.filemanager.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chiezy.filemanager.ui.components.CompactColorPickerRow
import kotlin.math.abs
import kotlin.math.roundToInt

internal val StudioBg = Color(0xFF090A0E)
internal val StudioPanel = Color(0xFF13151D)
internal val StudioSurface = Color(0xFF1D202B)
internal val StudioAccent = Color(0xFF38BDF8)

internal val DrawPalette = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF111827),
    Color(0xFFEF4444),
    Color(0xFFFACC15),
    Color(0xFF2563EB),
    Color(0xFF10B981)
)

internal val TextBgPalette = listOf(
    Color(0xFF111827),
    Color(0xFFFFFFFF),
    Color(0xFFBE123C),
    Color(0xFF0369A1),
    Color(0xFFFDE68A)
)

internal val FramePalette = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF111827),
    Color(0xFFF7F2E7),
    Color(0xFFBE123C),
    Color(0xFF1D4ED8)
)

internal enum class AdjustParam(
    val label: String,
    val min: Float,
    val max: Float,
    val trackColors: List<Color>? = null
) {
    BRIGHTNESS("Exposure", -1f, 1f),
    CONTRAST("Contrast", -1f, 1f),
    HIGHLIGHTS("Highlights", -1f, 1f),
    SHADOWS("Shadows", -1f, 1f),
    SATURATION("Saturation", -1f, 1f),
    VIBRANCE("Vibrance", -1f, 1f),
    WARMTH("Warmth", -1f, 1f, listOf(Color(0xFF38BDF8), Color(0xFFE2E8F0), Color(0xFFF59E0B))),
    TINT("Tint", -1f, 1f, listOf(Color(0xFF22C55E), Color(0xFFE2E8F0), Color(0xFFEC4899))),
    SHARPNESS("Sharpness", 0f, 1f),
    FADE("Fade", 0f, 1f),
    VIGNETTE("Vignette", 0f, 1f)
}

@Composable
internal fun StudioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    gradientColors: List<Color>? = null,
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
            .height(28.dp)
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
        val padX = 10.dp.toPx()
        val trackW = (size.width - padX * 2).coerceAtLeast(1f)
        val cy = size.height / 2f
        val trackH = 4.dp.toPx()

        if (gradientColors != null && gradientColors.size >= 2) {
            drawLine(
                brush = Brush.horizontalGradient(gradientColors, startX = padX, endX = padX + trackW),
                start = Offset(padX, cy),
                end = Offset(padX + trackW, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
        } else {
            drawLine(
                color = StudioSurface,
                start = Offset(padX, cy),
                end = Offset(padX + trackW, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
            val startFrac = if (hasCenterZero) minOf(zeroNorm, norm) else 0f
            val endFrac = if (hasCenterZero) maxOf(zeroNorm, norm) else norm
            drawLine(
                brush = Brush.horizontalGradient(listOf(StudioAccent, Color(0xFF7DD3FC))),
                start = Offset(padX + trackW * startFrac, cy),
                end = Offset(padX + trackW * endFrac, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
        }

        if (hasCenterZero) {
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = 2.5.dp.toPx(),
                center = Offset(padX + trackW * zeroNorm, cy)
            )
        }

        val thumbX = padX + trackW * norm
        drawCircle(
            color = StudioAccent.copy(alpha = if (isPressed) 0.36f else 0.22f),
            radius = if (isPressed) 11.dp.toPx() else 9.dp.toPx(),
            center = Offset(thumbX, cy)
        )
        drawCircle(
            color = Color.White,
            radius = if (isPressed) 7.dp.toPx() else 6.dp.toPx(),
            center = Offset(thumbX, cy)
        )
    }
}

/**
 * Tactile horizontal degree ruler (-45° to +45°) with tick marks and center indicator needle.
 */
@Composable
internal fun StraightenRuler(
    degrees: Float,
    onDegreesChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val curDegrees by rememberUpdatedState(degrees)
    val curOnChange by rememberUpdatedState(onDegreesChange)

    Canvas(
        modifier = modifier
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val centerX = size.width / 2f
                    val dx = offset.x - centerX
                    val target = ((dx / (size.width * 0.45f)) * 45f).coerceIn(-45f, 45f)
                    curOnChange(if (abs(target) < 1.5f) 0f else target)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val deltaDeg = (dragAmount.x / (size.width * 0.45f)) * 45f
                    val raw = (curDegrees + deltaDeg).coerceIn(-45f, 45f)
                    curOnChange(if (abs(raw) < 0.75f) 0f else raw)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val pxPerDeg = (w * 0.45f) / 45f

        for (deg in -45..45 step 3) {
            val x = cx + (deg - curDegrees) * pxPerDeg
            if (x in 6.dp.toPx()..(w - 6.dp.toPx())) {
                val isMajor = deg % 15 == 0
                val isZero = deg == 0
                val tickH = when {
                    isZero -> h * 0.62f
                    isMajor -> h * 0.44f
                    else -> h * 0.25f
                }
                val color = when {
                    isZero -> StudioAccent
                    isMajor -> Color.White.copy(alpha = 0.72f)
                    else -> Color.White.copy(alpha = 0.28f)
                }
                drawLine(
                    color = color,
                    start = Offset(x, h * 0.78f - tickH),
                    end = Offset(x, h * 0.78f),
                    strokeWidth = if (isZero) 2.dp.toPx() else 1.1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Fixed center needle
        drawLine(
            color = StudioAccent,
            start = Offset(cx, h * 0.12f),
            end = Offset(cx, h * 0.88f),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
internal fun CropDeck(
    state: ImageEditState,
    onSelectAspect: (CropAspectRatio) -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onStraightenChange: (Float) -> Unit,
    onResetCrop: () -> Unit,
    onDoneCrop: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${state.straightenDegrees.roundToInt()}°",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (abs(state.straightenDegrees) > 0.5f) StudioAccent else Color.White.copy(alpha = 0.78f),
                modifier = Modifier.width(38.dp)
            )
            StraightenRuler(
                degrees = state.straightenDegrees,
                onDegreesChange = onStraightenChange,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            TextButton(
                onClick = onResetCrop,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Text("Reset", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
            }
            Button(
                onClick = onDoneCrop,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TransformActionChip(Icons.AutoMirrored.Rounded.RotateLeft, "Left 90°", onRotateLeft)
            TransformActionChip(Icons.AutoMirrored.Rounded.RotateRight, "Right 90°", onRotateRight)
            TransformActionChip(Icons.Rounded.Flip, "Flip H", onFlipH)
            TransformActionChip(Icons.Rounded.Flip, "Flip V", onFlipV, rotateIcon90 = true)
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CropAspectRatio.entries) { ratio ->
                val selected = ratio == state.cropAspect
                Surface(
                    onClick = { onSelectAspect(ratio) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) StudioAccent else StudioSurface
                ) {
                    Text(
                        text = ratio.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransformActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    rotateIcon90: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = StudioSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { if (rotateIcon90) rotationZ = 90f }
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}

@Composable
internal fun AdjustDeck(
    state: ImageEditState,
    activeParam: AdjustParam,
    onSelectParam: (AdjustParam) -> Unit,
    onAutoEnhance: () -> Unit,
    onValueChange: (AdjustParam, Float) -> Unit,
    onResetParam: (AdjustParam) -> Unit
) {
    val currentValue = getAdjustValue(state, activeParam)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = activeParam.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Surface(
                    onClick = onAutoEnhance,
                    shape = CircleShape,
                    color = StudioAccent.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = StudioAccent, modifier = Modifier.size(13.dp))
                        Text("Auto", style = MaterialTheme.typography.labelSmall, color = StudioAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val displayInt = (currentValue * 100f).roundToInt()
                Text(
                    text = if (displayInt > 0) "+$displayInt" else "$displayInt",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (displayInt != 0) StudioAccent else Color.White.copy(alpha = 0.6f)
                )
                if (abs(currentValue) > 0.01f) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onResetParam(activeParam) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        StudioSlider(
            value = currentValue,
            onValueChange = { onValueChange(activeParam, it) },
            valueRange = activeParam.min..activeParam.max,
            gradientColors = activeParam.trackColors,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdjustParam.entries) { param ->
                val v = getAdjustValue(state, param)
                val isSelected = param == activeParam
                val isModified = abs(v) > 0.01f
                Surface(
                    onClick = { onSelectParam(param) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) StudioAccent.copy(alpha = 0.18f) else StudioSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = when {
                            isSelected -> StudioAccent
                            isModified -> StudioAccent.copy(alpha = 0.4f)
                            else -> Color.Transparent
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = param.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) StudioAccent else Color.White.copy(alpha = 0.85f)
                        )
                        if (isModified) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(StudioAccent)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun getAdjustValue(state: ImageEditState, param: AdjustParam): Float = when (param) {
    AdjustParam.BRIGHTNESS -> state.brightness
    AdjustParam.CONTRAST -> state.contrast
    AdjustParam.HIGHLIGHTS -> state.highlights
    AdjustParam.SHADOWS -> state.shadows
    AdjustParam.SATURATION -> state.saturation
    AdjustParam.VIBRANCE -> state.vibrance
    AdjustParam.WARMTH -> state.warmth
    AdjustParam.TINT -> state.tint
    AdjustParam.SHARPNESS -> state.sharpness
    AdjustParam.FADE -> state.fade
    AdjustParam.VIGNETTE -> state.vignette
}

@Composable
internal fun FiltersDeck(
    thumbBitmap: Bitmap?,
    activePreset: ImageFilterPreset,
    intensity: Float,
    onSelectPreset: (ImageFilterPreset) -> Unit,
    onIntensityChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (activePreset != ImageFilterPreset.ORIGINAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Intensity", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(modifier = Modifier.width(12.dp))
                StudioSlider(
                    value = intensity,
                    onValueChange = onIntensityChange,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${(intensity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = StudioAccent
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(ImageFilterPreset.entries) { preset ->
                val selected = preset == activePreset
                val filterMatrix = remember(preset) {
                    ColorMatrix(
                        ImageEditEngine.buildAndroidColorMatrix(
                            ImageEditState(preset = preset, presetIntensity = 1f)
                        ).array
                    )
                }
                Column(
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectPreset(preset) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (selected) 2.dp else 0.8.dp,
                                color = if (selected) StudioAccent else Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .background(StudioSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumbBitmap != null) {
                            Image(
                                bitmap = remember(thumbBitmap) { thumbBitmap.asImageBitmap() },
                                contentDescription = preset.displayName,
                                contentScale = ContentScale.Crop,
                                colorFilter = ColorFilter.colorMatrix(filterMatrix),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = preset.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) StudioAccent else Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private enum class TextSubMode(val label: String) {
    COLOR("Color"),
    FILL("Backdrop"),
    BORDER("Outline"),
    FONT("Font"),
    STYLE("Align & Shadow")
}

@Composable
internal fun TextDeck(
    selectedOverlay: TextOverlay?,
    onAddText: () -> Unit,
    onEditSelected: (TextOverlay) -> Unit,
    onDeleteSelected: (Long) -> Unit,
    onUpdateSelected: (TextOverlay) -> Unit,
    onDoneText: () -> Unit
) {
    var subMode by remember { mutableStateOf(TextSubMode.COLOR) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAddText,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Text", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }

            if (selectedOverlay != null) {
                Surface(
                    onClick = { onEditSelected(selectedOverlay) },
                    shape = RoundedCornerShape(10.dp),
                    color = StudioSurface
                ) {
                    Text("Edit", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { onDeleteSelected(selectedOverlay.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete Text", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Button(
                onClick = onDoneText,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Done", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (selectedOverlay != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Size", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(modifier = Modifier.width(10.dp))
                StudioSlider(
                    value = selectedOverlay.scale,
                    onValueChange = { onUpdateSelected(selectedOverlay.copy(scale = it)) },
                    valueRange = 0.5f..2.5f,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TextSubMode.entries) { mode ->
                    val sel = mode == subMode
                    Surface(
                        onClick = { subMode = mode },
                        shape = CircleShape,
                        color = if (sel) StudioAccent else StudioSurface
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) Color.Black else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            when (subMode) {
                TextSubMode.COLOR -> CompactColorPickerRow(
                    selectedColor = selectedOverlay.color,
                    onSelectColor = { picked -> if (picked != null) onUpdateSelected(selectedOverlay.copy(color = picked)) },
                    allowNone = false,
                    mainColors = DrawPalette,
                    accentColor = StudioAccent,
                    isDarkSurface = true,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                TextSubMode.FILL -> CompactColorPickerRow(
                    selectedColor = selectedOverlay.fillColor,
                    onSelectColor = { picked -> onUpdateSelected(selectedOverlay.copy(fillColor = picked)) },
                    allowNone = true,
                    mainColors = TextBgPalette,
                    accentColor = StudioAccent,
                    isDarkSurface = true,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                TextSubMode.BORDER -> CompactColorPickerRow(
                    selectedColor = selectedOverlay.borderColor,
                    onSelectColor = { picked -> onUpdateSelected(selectedOverlay.copy(borderColor = picked)) },
                    allowNone = true,
                    mainColors = TextBgPalette,
                    accentColor = StudioAccent,
                    isDarkSurface = true,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                TextSubMode.FONT -> LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(EditorTextFont.entries) { font ->
                        val sel = font == selectedOverlay.font
                        Surface(
                            onClick = { onUpdateSelected(selectedOverlay.copy(font = font)) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) StudioAccent.copy(alpha = 0.22f) else StudioSurface,
                            border = BorderStroke(1.dp, if (sel) StudioAccent else Color.Transparent)
                        ) {
                            Text(
                                text = font.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sel) StudioAccent else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                TextSubMode.STYLE -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorTextAlign.entries.forEach { alignOpt ->
                        val sel = selectedOverlay.align == alignOpt
                        val icon = when (alignOpt) {
                            EditorTextAlign.LEFT -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                            EditorTextAlign.CENTER -> Icons.Rounded.FormatAlignCenter
                            EditorTextAlign.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
                        }
                        Surface(
                            onClick = { onUpdateSelected(selectedOverlay.copy(align = alignOpt)) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) StudioAccent else StudioSurface
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = alignOpt.label,
                                tint = if (sel) Color.Black else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp).size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Surface(
                        onClick = { onUpdateSelected(selectedOverlay.copy(hasShadow = !selectedOverlay.hasShadow)) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedOverlay.hasShadow) StudioAccent.copy(alpha = 0.22f) else StudioSurface,
                        border = BorderStroke(1.dp, if (selectedOverlay.hasShadow) StudioAccent else Color.Transparent)
                    ) {
                        Text(
                            text = "Drop Shadow",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedOverlay.hasShadow) StudioAccent else Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        } else {
            Text(
                text = "Tap 'Add Text', then drag, pinch-to-resize, or two-finger rotate on canvas.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
internal fun DrawDeck(
    selectedColor: Color,
    brushStyle: BrushStyle,
    strokeWidthFraction: Float,
    hasStrokes: Boolean,
    onSelectColor: (Color) -> Unit,
    onSelectStyle: (BrushStyle) -> Unit,
    onStrokeWidthChange: (Float) -> Unit,
    onUndoStroke: () -> Unit,
    onClearStrokes: () -> Unit,
    onDoneDraw: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(BrushStyle.entries) { style ->
                    val sel = style == brushStyle
                    Surface(
                        onClick = { onSelectStyle(style) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) StudioAccent else StudioSurface
                    ) {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) Color.Black else Color.White,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            if (hasStrokes) {
                IconButton(onClick = onUndoStroke, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo Stroke", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                TextButton(onClick = onClearStrokes, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.height(30.dp)) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = Color(0xFFEF4444))
                }
            }
            Button(
                onClick = onDoneDraw,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Size", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
            Spacer(modifier = Modifier.width(12.dp))
            StudioSlider(
                value = strokeWidthFraction,
                onValueChange = onStrokeWidthChange,
                valueRange = 0.004f..0.042f,
                modifier = Modifier.weight(1f)
            )
        }

        if (brushStyle == BrushStyle.PIXELATE) {
            Text(
                text = "Drag over sensitive text or faces to apply privacy mosaic blur.",
                style = MaterialTheme.typography.labelSmall,
                color = StudioAccent,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        } else {
            CompactColorPickerRow(
                selectedColor = selectedColor,
                onSelectColor = { picked -> if (picked != null) onSelectColor(picked) },
                allowNone = false,
                mainColors = DrawPalette,
                accentColor = StudioAccent,
                isDarkSurface = true,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
internal fun FrameDeck(
    paddingFraction: Float,
    cornerRadiusFraction: Float,
    frameColor: Color,
    onPaddingChange: (Float) -> Unit,
    onCornerChange: (Float) -> Unit,
    onColorSelect: (Color) -> Unit,
    onDoneFrame: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Frame Border & Corners", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Button(
                onClick = onDoneFrame,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Done", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Border", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(56.dp))
            StudioSlider(
                value = paddingFraction,
                onValueChange = onPaddingChange,
                valueRange = 0f..0.12f,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Radius", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(56.dp))
            StudioSlider(
                value = cornerRadiusFraction,
                onValueChange = onCornerChange,
                valueRange = 0f..0.35f,
                modifier = Modifier.weight(1f)
            )
        }

        CompactColorPickerRow(
            selectedColor = frameColor,
            onSelectColor = { picked -> if (picked != null) onColorSelect(picked) },
            allowNone = false,
            mainColors = FramePalette,
            accentColor = StudioAccent,
            isDarkSurface = true,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}
