package com.chiezy.filemanager.ui.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.input.pointer.pointerInput

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val SheetSurface = Color(0xF212151C)
private val SheetCard = Color(0xFF1B202B)
private val SheetOutline = Color.White.copy(alpha = 0.12f)

/**
 * Throttled async video frame preview card displayed above the seekbar while scrubbing.
 */
@Composable
fun VideoFramePreviewCard(
    videoPath: String,
    positionMs: Long,
    deltaLabel: String? = null,
    modifier: Modifier = Modifier
) {
    var previewBitmap by remember(videoPath) { mutableStateOf<Bitmap?>(null) }

    val retriever = remember(videoPath) {
        try {
            MediaMetadataRetriever().apply { setDataSource(videoPath) }
        } catch (_: Exception) {
            null
        }
    }

    DisposableEffect(retriever) {
        onDispose {
            try {
                retriever?.release()
            } catch (_: Exception) {
            }
        }
    }

    // Quantize to 1-second buckets & debounce slightly so scrubbing stays 60fps
    val bucketSec = positionMs / 1000L
    LaunchedEffect(retriever, bucketSec) {
        if (retriever == null) return@LaunchedEffect
        delay(80)
        val bmp = withContext(Dispatchers.IO) {
            try {
                retriever.getFrameAtTime(
                    bucketSec * 1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
            } catch (_: Exception) {
                null
            }
        }
        if (bmp != null) {
            previewBitmap = bmp
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE60B0D12),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        shadowElevation = 12.dp,
        modifier = modifier.width(164.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF141820)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = FormatUtils.formatDuration(positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (!deltaLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = deltaLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Unified modern Cinema Settings Bottom Sheet (Speed, Sleep Timer, Loop, Decoder, PiP, Info).
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoSettingsSheet(
    playbackSpeed: Float,
    onSpeedSelected: (Float) -> Unit,
    isLooping: Boolean,
    onToggleLoop: () -> Unit,
    useSoftwareDecoder: Boolean,
    onToggleDecoder: () -> Unit,
    sleepTimerMinutes: Int?,
    onSelectSleepTimer: (Int?) -> Unit,
    canEnterPip: Boolean,
    onEnterPip: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetSurface,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Playback Settings",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            // Playback Speed Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Playback Speed", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SheetCard,
                        border = BorderStroke(1.dp, SheetOutline),
                        modifier = Modifier.clickable { onSpeedSelected(1.0f) }
                    ) {
                        Text(
                            text = String.format(java.util.Locale.US, "%.2fx", playbackSpeed),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                ModernVideoSlider(
                    value = playbackSpeed,
                    valueRange = 0.25f..3.0f,
                    onValueChange = { raw ->
                        val snapped = (kotlin.math.round(raw * 20f) / 20f).coerceIn(0.25f, 3.0f)
                        onSpeedSelected(snapped)
                    }
                )
            }

            // Sleep Timer Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val currentMins = sleepTimerMinutes ?: 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Bedtime, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Sleep Timer", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SheetCard,
                        border = BorderStroke(1.dp, SheetOutline),
                        modifier = Modifier.clickable { onSelectSleepTimer(null) }
                    ) {
                        Text(
                            text = if (currentMins <= 0) "Off" else "${currentMins}m",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (currentMins > 0) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                ModernVideoSlider(
                    value = currentMins.toFloat(),
                    valueRange = 0f..120f,
                    onValueChange = { raw ->
                        val mins = (kotlin.math.round(raw / 5f) * 5f).toInt().coerceIn(0, 120)
                        onSelectSleepTimer(if (mins <= 0) null else mins)
                    }
                )
            }

            HorizontalDivider(color = SheetOutline)

            // Quick Toggle & Action Rows
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SheetCard,
                border = BorderStroke(1.dp, SheetOutline)
            ) {
                Column {
                    SheetActionRow(
                        icon = Icons.Rounded.ClosedCaption,
                        title = "Audio & Subtitles",
                        subtitle = "Switch embedded language & caption tracks",
                        onClick = {
                            onDismiss()
                            onOpenTracks()
                        }
                    )
                    HorizontalDivider(color = SheetOutline, modifier = Modifier.padding(horizontal = 14.dp))
                    SheetSwitchRow(
                        icon = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        title = "Loop Current Video",
                        subtitle = "Replay automatically when finished",
                        checked = isLooping,
                        onCheckedChange = { onToggleLoop() }
                    )
                    HorizontalDivider(color = SheetOutline, modifier = Modifier.padding(horizontal = 14.dp))
                    SheetSwitchRow(
                        icon = Icons.Rounded.Memory,
                        title = "Software Decoder (SW)",
                        subtitle = if (useSoftwareDecoder) "Active • Best for screen-sharing & compatibility" else "Hardware (HW) active • Best battery & 4K",
                        checked = useSoftwareDecoder,
                        onCheckedChange = { onToggleDecoder() }
                    )
                    if (canEnterPip) {
                        HorizontalDivider(color = SheetOutline, modifier = Modifier.padding(horizontal = 14.dp))
                        SheetActionRow(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            title = "Picture-in-Picture",
                            subtitle = "Watch in a floating window",
                            onClick = {
                                onDismiss()
                                onEnterPip()
                            }
                        )
                    }
                    HorizontalDivider(color = SheetOutline, modifier = Modifier.padding(horizontal = 14.dp))
                    SheetActionRow(
                        icon = Icons.Rounded.Info,
                        title = "Video Details & Codecs",
                        subtitle = "Resolution, FPS, audio channels & path",
                        onClick = {
                            onDismiss()
                            onOpenInfo()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Embedded Audio & Subtitle Track Selector powered directly by Media3 TrackSelectionParameters.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoTracksSheet(
    exoPlayer: ExoPlayer,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tracks: Tracks = exoPlayer.currentTracks

    val audioGroups = remember(tracks) {
        tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    }
    val textGroups = remember(tracks) {
        tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    }
    val isTextDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetSurface,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Audio & Subtitles",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            // Audio Tracks
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Audiotrack, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("Audio Tracks", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
            }

            if (audioGroups.isEmpty()) {
                Text("Default audio track", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
            } else {
                Surface(shape = RoundedCornerShape(14.dp), color = SheetCard, border = BorderStroke(1.dp, SheetOutline)) {
                    Column {
                        audioGroups.forEachIndexed { gIdx, group ->
                            for (i in 0 until group.length) {
                                val fmt = group.getTrackFormat(i)
                                val selected = group.isTrackSelected(i)
                                val lang = fmt.language?.let { Locale.forLanguageTag(it).displayLanguage }?.takeIf { it.isNotBlank() } ?: "Track ${gIdx + 1}"
                                val channels = if (fmt.channelCount > 0) " • ${fmt.channelCount}ch" else ""
                                TrackChoiceRow(
                                    label = fmt.label ?: "$lang$channels",
                                    selected = selected,
                                    onClick = {
                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                            .buildUpon()
                                            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                            .build()
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Subtitle Tracks
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.ClosedCaption, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("Subtitles", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
            }

            Surface(shape = RoundedCornerShape(14.dp), color = SheetCard, border = BorderStroke(1.dp, SheetOutline)) {
                Column {
                    TrackChoiceRow(
                        label = "Off (No Subtitles)",
                        selected = isTextDisabled || textGroups.none { g -> (0 until g.length).any { g.isTrackSelected(it) } },
                        leadingIcon = Icons.Rounded.SubtitlesOff,
                        onClick = {
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .build()
                            onDismiss()
                        }
                    )
                    textGroups.forEachIndexed { gIdx, group ->
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val selected = !isTextDisabled && group.isTrackSelected(i)
                            val lang = fmt.language?.let { Locale.forLanguageTag(it).displayLanguage }?.takeIf { it.isNotBlank() } ?: "Subtitle ${gIdx + 1}"
                            HorizontalDivider(color = SheetOutline, modifier = Modifier.padding(horizontal = 14.dp))
                            TrackChoiceRow(
                                label = fmt.label ?: lang,
                                selected = selected,
                                onClick = {
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                                        .build()
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Folder Queue / Up Next Bottom Sheet for instant switching between sibling videos.
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlaylistSheet(
    videos: List<File>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetSurface,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(Icons.Rounded.PlaylistPlay, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Text(
                    text = "Up Next (${videos.size} videos)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(videos) { idx, file ->
                    val isCurrent = idx == currentIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else SheetCard,
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else SheetOutline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectIndex(idx)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCurrent) {
                                    Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                } else {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.75f)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = FormatUtils.formatBytes(file.length()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Technical Media Information Bottom Sheet.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoInfoSheet(
    file: File,
    durationMs: Long,
    exoPlayer: ExoPlayer,
    useSoftwareDecoder: Boolean,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val format = exoPlayer.videoFormat
    val audioFmt = exoPlayer.audioFormat

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetSurface,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("Video Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Surface(shape = RoundedCornerShape(16.dp), color = SheetCard, border = BorderStroke(1.dp, SheetOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoSheetRow("File Name", file.name)
                    InfoSheetRow("Size", FormatUtils.formatBytes(file.length()))
                    InfoSheetRow("Duration", FormatUtils.formatDuration(durationMs))
                    if (format != null && format.width > 0 && format.height > 0) {
                        val tag = when {
                            format.height >= 2160 -> "4K UHD"
                            format.height >= 1080 -> "1080p Full HD"
                            format.height >= 720 -> "720p HD"
                            else -> "SD"
                        }
                        InfoSheetRow("Resolution", "$tag (${format.width} ×${format.height})")
                    }
                    if (format?.frameRate != null && format.frameRate > 0) {
                        InfoSheetRow("Frame Rate", "${format.frameRate.toInt()} fps")
                    }
                    if (format?.sampleMimeType != null) {
                        InfoSheetRow("Video Codec", format.sampleMimeType ?: "Unknown")
                    }
                    if (audioFmt?.sampleMimeType != null) {
                        val ch = when (audioFmt.channelCount) {
                            1 -> "Mono"
                            2 -> "Stereo"
                            6 -> "5.1"
                            else -> "${audioFmt.channelCount}ch"
                        }
                        InfoSheetRow("Audio", "${audioFmt.sampleMimeType} ($ch)")
                    }
                    InfoSheetRow("Decoder", if (useSoftwareDecoder) "Software (SW)" else "Hardware (HW)")
                    InfoSheetRow("Folder", file.parent ?: "")
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.58f))
        }
    }
}

@Composable
private fun SheetSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, tint = if (checked) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.58f))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White)
        )
    }
}

@Composable
private fun TrackChoiceRow(
    label: String,
    selected: Boolean,
    leadingIcon: ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (leadingIcon != null) {
                Icon(leadingIcon, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.White
            )
        }
        if (selected) {
            Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun InfoSheetRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.weight(0.36f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.64f)
        )
    }
}


@Composable
private fun ModernVideoSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    val accent = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(valueRange) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val f0 = (down.position.x / w).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + f0 * (valueRange.endInclusive - valueRange.start))
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val f = (change.position.x / w).coerceIn(0f, 1f)
                        onValueChange(valueRange.start + f * (valueRange.endInclusive - valueRange.start))
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Track background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            // Active fill
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent)
            )
        }
        // Tactile pill thumb
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0.04f, 0.96f))
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 4.dp,
                border = BorderStroke(2.dp, accent),
                modifier = Modifier
                    .size(20.dp)
                    .align(Alignment.CenterEnd)
            ) {}
        }
    }
}
