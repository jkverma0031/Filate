package com.chiezy.filemanager.ui.player

import androidx.compose.ui.graphics.graphicsLayer

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Rational
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.chiezy.filemanager.R
import com.chiezy.filemanager.ui.components.ModernSeekBar
import com.chiezy.filemanager.util.FileUtils
import com.chiezy.filemanager.util.FormatUtils
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private enum class DoubleTapSide { LEFT, RIGHT }
private enum class GestureDragMode { NONE, BRIGHTNESS, VOLUME, SEEK }

private val GlassPillBg = Color(0x9910131A)
private val GlassPillBorder = Color.White.copy(alpha = 0.16f)

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptics = LocalHapticFeedback.current

    val insetsController = remember(activity) {
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView)
        }
    }

    DisposableEffect(activity) {
        activity?.window?.apply {
            clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.let { window ->
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val initialFile = remember(filePath) { File(filePath) }
    val siblingVideos = remember(initialFile) {
        val parent = initialFile.parentFile
        if (parent != null && parent.exists() && parent.isDirectory) {
            val list = parent.listFiles()
                ?.filter { !it.isDirectory && !FileUtils.isHiddenFile(it) && FileUtils.isVideo(it) }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
            if (list.any { it.absolutePath == initialFile.absolutePath }) list
            else if (initialFile.exists()) (list + initialFile).sortedBy { it.name.lowercase() }
            else listOf(initialFile)
        } else {
            listOf(initialFile)
        }
    }

    var currentIndex by remember(siblingVideos, initialFile) {
        val idx = siblingVideos.indexOfFirst { it.absolutePath == initialFile.absolutePath }
        mutableIntStateOf(if (idx >= 0) idx else 0)
    }
    val activeVideoFile = siblingVideos.getOrElse(currentIndex) { initialFile }

    var useSoftwareDecoder by remember(activeVideoFile) { mutableStateOf(false) }
    var resumePositionMs by remember(activeVideoFile) { mutableLongStateOf(0L) }

    val exoPlayer = remember(context, useSoftwareDecoder) {
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            .setEnableDecoderFallback(true)

        if (useSoftwareDecoder) {
            val softwareFirstSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
                val software = all.filter {
                    it.name.startsWith("c2.android.", ignoreCase = true) ||
                        it.name.startsWith("OMX.google.", ignoreCase = true)
                }
                software.ifEmpty { all }
            }
            renderersFactory.setMediaCodecSelector(softwareFirstSelector)
        }

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)

        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context, extractorsFactory))
            .build()
            .apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
                setAudioAttributes(audioAttributes, true)
            }
    }

    // Core Player State
    var isPlaying by remember { mutableStateOf(false) }
    var playbackState by remember { mutableIntStateOf(Player.STATE_IDLE) }
    var isBuffering by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isControlsLocked by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var showUnlockPill by remember { mutableStateOf(false) }

    // Scrubbing & Time Display
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var scrubDeltaLabel by remember { mutableStateOf<String?>(null) }
    var showRemainingTime by remember { mutableStateOf(false) }

    // Modern Features State
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var videoZoomScale by remember { mutableFloatStateOf(1.0f) }
    var videoPanX by remember { mutableFloatStateOf(0f) }
    var videoPanY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(currentIndex) {
        videoZoomScale = 1.0f
        videoPanX = 0f
        videoPanY = 0f
    }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isHolding2x by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var sleepTimerMinutes by remember { mutableStateOf<Int?>(null) }

    // Bottom Sheets
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }

    // Gesture Feedback HUD
    var gestureDragMode by remember { mutableStateOf(GestureDragMode.NONE) }
    var statusBannerText by remember { mutableStateOf<String?>(null) }
    var edgeMeterIcon by remember { mutableStateOf<ImageVector?>(null) }
    var edgeMeterProgress by remember { mutableFloatStateOf(0f) }
    var edgeMeterPercent by remember { mutableIntStateOf(0) }
    var edgeMeterOnRight by remember { mutableStateOf(false) }
    var showEdgeMeter by remember { mutableStateOf(false) }

    // Stackable Double-Tap Seek
    var doubleTapSide by remember { mutableStateOf<DoubleTapSide?>(null) }
    var doubleTapAccumulatedSec by remember { mutableIntStateOf(0) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var accumulatedVolume by remember { mutableFloatStateOf(0f) }
    var accumulatedBrightness by remember { mutableFloatStateOf(0.5f) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                isBuffering = (state == Player.STATE_BUFFERING)
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!useSoftwareDecoder) {
                    resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    useSoftwareDecoder = true
                } else {
                    playbackError = error.localizedMessage ?: "Playback error encountered"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    LaunchedEffect(showControls, isControlsLocked) {
        if (showControls && !isControlsLocked) {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
            insetsController?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    LaunchedEffect(activeVideoFile, exoPlayer) {
        playbackError = null
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(activeVideoFile)))
        if (resumePositionMs > 0L) {
            exoPlayer.seekTo(resumePositionMs)
        }
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.prepare()
        exoPlayer.play()
    }

    // Periodic position sync
    LaunchedEffect(exoPlayer) {
        while (isActive) {
            if (!isScrubbing) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (exoPlayer.duration > 0L) {
                    durationMs = exoPlayer.duration
                }
            }
            delay(200)
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerMinutes) {
        val mins = sleepTimerMinutes ?: return@LaunchedEffect
        delay(mins * 60_000L)
        exoPlayer.pause()
        sleepTimerMinutes = null
        statusBannerText = "Sleep timer paused playback"
    }

    // Auto-hide controls after 4s
    LaunchedEffect(showControls, isControlsLocked, isPlaying, isScrubbing, showSettingsSheet, showTracksSheet, showPlaylistSheet) {
        if (showControls && !isControlsLocked && isPlaying && !isScrubbing && !showSettingsSheet && !showTracksSheet && !showPlaylistSheet) {
            delay(4000)
            showControls = false
        }
    }

    LaunchedEffect(showUnlockPill) {
        if (showUnlockPill) {
            delay(3200)
            showUnlockPill = false
        }
    }

    LaunchedEffect(doubleTapSide, doubleTapAccumulatedSec) {
        if (doubleTapSide != null) {
            delay(720)
            doubleTapSide = null
            doubleTapAccumulatedSec = 0
        }
    }

    LaunchedEffect(statusBannerText) {
        if (statusBannerText != null) {
            delay(1500)
            statusBannerText = null
        }
    }

    LaunchedEffect(showEdgeMeter, edgeMeterProgress) {
        if (showEdgeMeter && gestureDragMode == GestureDragMode.NONE) {
            delay(900)
            showEdgeMeter = false
        }
    }

    fun cycleAspectRatio() {
        resizeMode = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        statusBannerText = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> "Aspect: Original Fit"
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Aspect: Fill Screen"
            else -> "Aspect: Stretch"
        }
    }

    fun buildPipParams(playing: Boolean): PictureInPictureParams {
        val format = exoPlayer.videoFormat
        val w = format?.width ?: 16
        val h = format?.height ?: 9
        val rational = if (w > 0 && h > 0) {
            val ratio = w.toFloat() / h.toFloat()
            when {
                ratio > 2.38f -> Rational(238, 100)
                ratio < 0.42f -> Rational(42, 100)
                else -> Rational(w, h)
            }
        } else Rational(16, 9)

        val toggleIntent = android.content.Intent("com.chiezy.filemanager.PIP_TOGGLE_PLAY").apply {
            setPackage(context.packageName)
        }
        val pendingIntent = android.app.PendingIntent.getBroadcast(
            context,
            101,
            toggleIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val iconRes = if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val title = if (playing) "Pause" else "Play"
        val action = android.app.RemoteAction(
            android.graphics.drawable.Icon.createWithResource(context, iconRes),
            title,
            title,
            pendingIntent
        )
        return PictureInPictureParams.Builder()
            .setAspectRatio(rational)
            .setActions(listOf(action))
            .build()
    }

    var isInPipMode by remember { mutableStateOf(activity?.isInPictureInPictureMode == true) }

    DisposableEffect(activity) {
        val compActivity = activity as? androidx.activity.ComponentActivity
        val pipListener = androidx.core.util.Consumer<androidx.core.app.PictureInPictureModeChangedInfo> { info ->
            isInPipMode = info.isInPictureInPictureMode
        }
        compActivity?.addOnPictureInPictureModeChangedListener(pipListener)

        val pipReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: android.content.Intent?) {
                if (intent?.action == "com.chiezy.filemanager.PIP_TOGGLE_PLAY") {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                }
            }
        }
        val filter = android.content.IntentFilter("com.chiezy.filemanager.PIP_TOGGLE_PLAY")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(pipReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(pipReceiver, filter)
        }

        onDispose {
            compActivity?.removeOnPictureInPictureModeChangedListener(pipListener)
            runCatching { context.unregisterReceiver(pipReceiver) }
        }
    }

    LaunchedEffect(isInPipMode, isPlaying) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPipMode && activity != null) {
            runCatching { activity.setPictureInPictureParams(buildPipParams(isPlaying)) }
        }
    }

    LaunchedEffect(showEdgeMeter, edgeMeterPercent) {
        if (showEdgeMeter) {
            delay(900L)
            showEdgeMeter = false
        }
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            showControls = false
            showEdgeMeter = false
            activity.enterPictureInPictureMode(buildPipParams(exoPlayer.isPlaying))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            // Tap, Stackable Double-Tap & Press-and-Hold 2x Speed
            .pointerInput(isControlsLocked, playbackSpeed) {
                detectTapGestures(
                    onTap = {
                        if (isControlsLocked) {
                            showUnlockPill = !showUnlockPill
                        } else {
                            showControls = !showControls
                        }
                    },
                    onDoubleTap = { offset ->
                        if (!isControlsLocked) {
                            val isLeft = offset.x < size.width / 2
                            val side = if (isLeft) DoubleTapSide.LEFT else DoubleTapSide.RIGHT
                            val stacked = if (doubleTapSide == side) doubleTapAccumulatedSec + 10 else 10
                            doubleTapSide = side
                            doubleTapAccumulatedSec = stacked
                            val delta = if (isLeft) -10_000L else 10_000L
                            val target = (exoPlayer.currentPosition + delta).coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
                            exoPlayer.seekTo(target)
                        }
                    },
                    onPress = {
                        if (!isControlsLocked && exoPlayer.isPlaying) {
                            coroutineScope {
                                // Wait 320ms to distinguish hold-for-2x from a normal tap
                                var held = false
                                val timer = launch {
                                    delay(320)
                                    if (gestureDragMode == GestureDragMode.NONE) {
                                        held = true
                                        isHolding2x = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        exoPlayer.playbackParameters = PlaybackParameters(2.0f)
                                    }
                                }
                                tryAwaitRelease()
                                timer.cancel()
                                if (held) {
                                    isHolding2x = false
                                    exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
                                }
                            }
                        } else {
                            tryAwaitRelease()
                        }
                    }
                )
            }
            // Pinch-to-Zoom + Edge Vertical Brightness/Volume + Horizontal Scrub
            .pointerInput(isControlsLocked) {
                if (isControlsLocked) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val dragOriginX = down.position.x
                    val dragOriginY = down.position.y
                    val dragStartPos = exoPlayer.currentPosition
                    var isPinching = false
                    var totalZoom = 1.0f
                    gestureDragMode = GestureDragMode.NONE

                    do {
                        val event = awaitPointerEvent()
                        val activePointers = event.changes.filter { it.pressed }

                        if (activePointers.size >= 2) {
                            if (gestureDragMode == GestureDragMode.SEEK) {
                                isScrubbing = false
                                scrubDeltaLabel = null
                            }
                            gestureDragMode = GestureDragMode.NONE
                            isPinching = true
                            totalZoom *= event.calculateZoom()

                            if (totalZoom != 1f) {
                                videoZoomScale = (videoZoomScale * totalZoom).coerceIn(1.0f, 3.0f)
                                if (videoZoomScale <= 1.02f) {
                                    videoPanX = 0f
                                    videoPanY = 0f
                                }
                                statusBannerText = "Zoom: ${(videoZoomScale * 100).toInt()}%"
                            } else if (videoZoomScale > 1.02f) {
                                val pan = event.calculatePan()
                                val maxPanX = (size.width * (videoZoomScale - 1f)) / 2f
                                val maxPanY = (size.height * (videoZoomScale - 1f)) / 2f
                                videoPanX = (videoPanX + pan.x).coerceIn(-maxPanX, maxPanX)
                                videoPanY = (videoPanY + pan.y).coerceIn(-maxPanY, maxPanY)
                            }
                            event.changes.forEach { it.consume() }
                        } else if (activePointers.size == 1 && !isPinching && !isHolding2x) {
                            val pointer = activePointers.first()
                            val dx = pointer.position.x - dragOriginX
                            val dy = pointer.position.y - dragOriginY

                            if (gestureDragMode == GestureDragMode.NONE) {
                                if (abs(dx) > abs(dy) * 1.4f && abs(dx) > 28f) {
                                    gestureDragMode = GestureDragMode.SEEK
                                    pointer.consume()
                                } else if (abs(dy) > 28f) {
                                    if (dragOriginX < size.width / 2f) {
                                        gestureDragMode = GestureDragMode.BRIGHTNESS
                                        activity?.let { act ->
                                            val lp = act.window.attributes
                                            accumulatedBrightness = if (lp.screenBrightness >= 0f) {
                                                lp.screenBrightness
                                            } else {
                                                try {
                                                    Settings.System.getInt(act.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
                                                } catch (_: Exception) { 0.5f }
                                            }
                                        }
                                        edgeMeterOnRight = false
                                    } else {
                                        gestureDragMode = GestureDragMode.VOLUME
                                        accumulatedVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                        edgeMeterOnRight = true
                                    }
                                    pointer.consume()
                                }
                            } else {
                                val screenHeight = size.height.toFloat().coerceAtLeast(1f)
                                val dragAmountY = pointer.position.y - pointer.previousPosition.y

                                when (gestureDragMode) {
                                    GestureDragMode.BRIGHTNESS -> {
                                        activity?.let { act ->
                                            val delta = -dragAmountY / (screenHeight * 0.72f)
                                            accumulatedBrightness = (accumulatedBrightness + delta).coerceIn(0.01f, 1.0f)
                                            val lp = act.window.attributes
                                            lp.screenBrightness = accumulatedBrightness
                                            act.window.attributes = lp
                                            edgeMeterIcon = Icons.Rounded.BrightnessMedium
                                            edgeMeterProgress = accumulatedBrightness
                                            edgeMeterPercent = (accumulatedBrightness * 100).roundToInt()
                                            showEdgeMeter = true
                                        }
                                        pointer.consume()
                                    }
                                    GestureDragMode.VOLUME -> {
                                        val volumeDelta = (-dragAmountY / (screenHeight * 0.72f)) * maxVolume
                                        accumulatedVolume = (accumulatedVolume + volumeDelta).coerceIn(0f, maxVolume.toFloat())
                                        val targetInt = accumulatedVolume.roundToInt().coerceIn(0, maxVolume)
                                        if (targetInt != audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetInt, 0)
                                        }
                                        edgeMeterIcon = if (targetInt == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp
                                        edgeMeterProgress = targetInt.toFloat() / maxVolume.toFloat()
                                        edgeMeterPercent = (edgeMeterProgress * 100).roundToInt()
                                        showEdgeMeter = true
                                        pointer.consume()
                                    }
                                    GestureDragMode.SEEK -> {
                                        isScrubbing = true
                                        val dur = exoPlayer.duration.coerceAtLeast(1L)
                                        val screenW = size.width.toFloat().coerceAtLeast(1f)
                                        val maxSwipeRangeMs = dur.coerceAtMost(90_000L).toFloat()
                                        val deltaMs = ((dx / screenW) * maxSwipeRangeMs).toLong()
                                        val target = (dragStartPos + deltaMs).coerceIn(0L, dur)
                                        scrubPositionMs = target
                                        val diff = target - dragStartPos
                                        scrubDeltaLabel = if (diff >= 0) "+${FormatUtils.formatDuration(diff)}" else "-${FormatUtils.formatDuration(abs(diff))}"
                                        pointer.consume()
                                    }
                                    GestureDragMode.NONE -> Unit
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (gestureDragMode == GestureDragMode.SEEK) {
                        exoPlayer.seekTo(scrubPositionMs)
                        isScrubbing = false
                        scrubDeltaLabel = null
                    }
                    if (gestureDragMode == GestureDragMode.BRIGHTNESS || gestureDragMode == GestureDragMode.VOLUME) {
                        showEdgeMeter = false
                    }
                    gestureDragMode = GestureDragMode.NONE
                }
            }
    ) {
        // ── Video Surface ──
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.exo_texture_player_view, null) as PlayerView).apply {
                    player = exoPlayer
                    useController = false
                    this.resizeMode = resizeMode
                }
            },
            update = { view ->
                if (view.player != exoPlayer) view.player = exoPlayer
                view.resizeMode = resizeMode
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = videoZoomScale
                    scaleY = videoZoomScale
                    translationX = videoPanX
                    translationY = videoPanY
                }
        )

        // ── Hold-for-2x Speed Floating Pill ──
        AnimatedVisibility(
            visible = isHolding2x,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut() + scaleOut(targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = GlassPillBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("2x", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Icon(Icons.Rounded.FastForward, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // ── Subtle Status Banner (Aspect Ratio / Sleep Timer) ──
        AnimatedVisibility(
            visible = statusBannerText != null && !isHolding2x,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = GlassPillBg,
                border = BorderStroke(1.dp, GlassPillBorder)
            ) {
                Text(
                    text = statusBannerText.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // ── Modern Vertical Edge Meter (Brightness / Volume) ──
        AnimatedVisibility(
            visible = showEdgeMeter && !isInPipMode,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(if (edgeMeterOnRight) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = GlassPillBg,
                border = BorderStroke(1.dp, GlassPillBorder),
                shadowElevation = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .width(46.dp)
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "$edgeMeterPercent%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height(110.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(edgeMeterProgress.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    edgeMeterIcon?.let { icon ->
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // ── Center Buffering Spinner ──
        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.5.dp
            )
        }

        // ── Stackable Double-Tap Curved Edge Ripple ──
        AnimatedVisibility(
            visible = doubleTapSide != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.42f)
                .align(if (doubleTapSide == DoubleTapSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
        ) {
            val isLeft = doubleTapSide == DoubleTapSide.LEFT
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(
                        RoundedCornerShape(
                            topStart = if (isLeft) 0.dp else 220.dp,
                            bottomStart = if (isLeft) 0.dp else 220.dp,
                            topEnd = if (isLeft) 220.dp else 0.dp,
                            bottomEnd = if (isLeft) 220.dp else 0.dp
                        )
                    )
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isLeft) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isLeft) "-${doubleTapAccumulatedSec}s" else "+${doubleTapAccumulatedSec}s",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // ── Playback Error Card ──
        if (playbackError != null) {
            Surface(
                color = Color(0xF012151C),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(42.dp))
                    Text("Unable to Play Video", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        text = playbackError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onNavigateBack, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                            Text("Exit")
                        }
                        OutlinedButton(onClick = { FileUtils.openFile(context, activeVideoFile) }) {
                            Text("External")
                        }
                        Button(onClick = {
                            playbackError = null
                            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(activeVideoFile)))
                            exoPlayer.prepare()
                            exoPlayer.play()
                        }) {
                            Text("Retry")
                        }
                    }
                }
            }
        }

        // ── Locked Mode Frosted Unlock Pill ──
        AnimatedVisibility(
            visible = isControlsLocked && showUnlockPill,
            enter = fadeIn() + scaleIn(spring()),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = GlassPillBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable {
                        isControlsLocked = false
                        showUnlockPill = false
                        showControls = true
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, "Unlock", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("Tap to Unlock", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        // ── Live Frame Preview Card (Centered Above Seekbar While Scrubbing) ──
        AnimatedVisibility(
            visible = isScrubbing,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 134.dp)
        ) {
            VideoFramePreviewCard(
                videoPath = activeVideoFile.absolutePath,
                positionMs = scrubPositionMs,
                deltaLabel = scrubDeltaLabel
            )
        }

        // ── Top Cinematic Bar ──
        AnimatedVisibility(
            visible = showControls && !isInPipMode && !isControlsLocked && !isHolding2x,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.35f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onNavigateBack
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeVideoFile.nameWithoutExtension,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        val fmt = exoPlayer.videoFormat
                        if (fmt != null && fmt.height > 0) {
                            val res = when {
                                fmt.height >= 2160 -> "4K"
                                fmt.height >= 1080 -> "1080p"
                                fmt.height >= 720 -> "720p"
                                else -> "${fmt.height}p"
                            }
                            MetaBadge(res)
                        }
                        MetaBadge(if (useSoftwareDecoder) "SW" else "HW")
                        if (sleepTimerMinutes != null) {
                            MetaBadge("${sleepTimerMinutes}m", icon = Icons.Rounded.Bedtime)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (siblingVideos.size > 1) {
                        GlassCircleIconButton(
                            icon = Icons.Rounded.PlaylistPlay,
                            contentDescription = "Up Next",
                            onClick = { showPlaylistSheet = true }
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        GlassCircleIconButton(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Picture in Picture",
                            onClick = { enterPip() }
                        )
                    }
                    GlassCircleIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        onClick = { showSettingsSheet = true }
                    )
                }
            }
        }

        // ── Minimalist Center Transport Cluster ──
        AnimatedVisibility(
            visible = showControls && !isInPipMode && !isControlsLocked && !isScrubbing && !isHolding2x,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (siblingVideos.size > 1) {
                    GlassCircleIconButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        sizeDp = 48,
                        onClick = { currentIndex = if (currentIndex > 0) currentIndex - 1 else siblingVideos.lastIndex }
                    )
                }

                val playScale by animateFloatAsState(targetValue = if (isPlaying) 1f else 1.06f, label = "playScale")
                val isEnded = playbackState == Player.STATE_ENDED
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.95f),
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .size(66.dp)
                        .scale(playScale)
                ) {
                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                            } else {
                                if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
                                exoPlayer.play()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = when {
                                isEnded -> Icons.Rounded.Replay
                                isPlaying -> Icons.Rounded.Pause
                                else -> Icons.Rounded.PlayArrow
                            },
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                if (siblingVideos.size > 1) {
                    GlassCircleIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        sizeDp = 48,
                        onClick = { currentIndex = if (currentIndex < siblingVideos.lastIndex) currentIndex + 1 else 0 }
                    )
                }
            }
        }

        // ── Bottom Cinema Dock ──
        AnimatedVisibility(
            visible = showControls && !isInPipMode && !isControlsLocked && !isHolding2x,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.86f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val displayPosition = if (isScrubbing) scrubPositionMs else currentPositionMs
                val remainingMs = (durationMs - displayPosition).coerceAtLeast(0L)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = FormatUtils.formatDuration(displayPosition),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )

                    ModernSeekBar(
                        value = if (durationMs > 0L) displayPosition.toFloat().coerceIn(0f, durationMs.toFloat()) else 0f,
                        valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                        onValueChange = {
                            isScrubbing = true
                            scrubPositionMs = it.toLong()
                            scrubDeltaLabel = null
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(scrubPositionMs)
                            isScrubbing = false
                            scrubDeltaLabel = null
                        },
                        activeColor = MaterialTheme.colorScheme.primary,
                        inactiveColor = Color.White.copy(alpha = 0.26f),
                        thumbColor = Color.White,
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showRemainingTime = !showRemainingTime }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (showRemainingTime) "-${FormatUtils.formatDuration(remainingMs)}" else FormatUtils.formatDuration(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Clean Action Rail
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockPillButton(
                        icon = Icons.Rounded.Lock,
                        label = "Lock",
                        onClick = { isControlsLocked = true }
                    )

                    DockPillButton(
                        icon = Icons.Rounded.ClosedCaption,
                        label = "Tracks",
                        onClick = { showTracksSheet = true }
                    )

                    DockPillButton(
                        icon = null,
                        label = if (playbackSpeed == 1.0f) "1.0x" else "${playbackSpeed}x",
                        highlighted = playbackSpeed != 1.0f,
                        onClick = { showSettingsSheet = true }
                    )

                    DockPillButton(
                        icon = Icons.Rounded.AspectRatio,
                        label = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Fill"
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Stretch"
                            else -> "Fit"
                        },
                        onClick = { cycleAspectRatio() }
                    )

                    DockPillButton(
                        icon = Icons.Rounded.ScreenRotation,
                        label = "Rotate",
                        onClick = {
                            activity?.let { act ->
                                val isLand = act.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                                act.requestedOrientation = if (isLand) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    // ── Modern Dark-Glass Bottom Sheets ──
    if (showSettingsSheet) {
        VideoSettingsSheet(
            playbackSpeed = playbackSpeed,
            onSpeedSelected = { speed ->
                playbackSpeed = speed
                exoPlayer.playbackParameters = PlaybackParameters(speed)
            },
            isLooping = isLooping,
            onToggleLoop = {
                isLooping = !isLooping
                exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            },
            useSoftwareDecoder = useSoftwareDecoder,
            onToggleDecoder = {
                resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                useSoftwareDecoder = !useSoftwareDecoder
            },
            sleepTimerMinutes = sleepTimerMinutes,
            onSelectSleepTimer = { mins ->
                sleepTimerMinutes = mins
                statusBannerText = if (mins == null) "Sleep timer off" else "Sleep timer: ${mins}m"
            },
            canEnterPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
            onEnterPip = { enterPip() },
            onOpenTracks = { showTracksSheet = true },
            onOpenInfo = { showInfoSheet = true },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showTracksSheet) {
        VideoTracksSheet(
            exoPlayer = exoPlayer,
            onDismiss = { showTracksSheet = false }
        )
    }

    if (showPlaylistSheet) {
        VideoPlaylistSheet(
            videos = siblingVideos,
            currentIndex = currentIndex,
            onSelectIndex = { idx ->
                resumePositionMs = 0L
                currentIndex = idx
            },
            onDismiss = { showPlaylistSheet = false }
        )
    }

    if (showInfoSheet) {
        VideoInfoSheet(
            file = activeVideoFile,
            durationMs = durationMs,
            exoPlayer = exoPlayer,
            useSoftwareDecoder = useSoftwareDecoder,
            onDismiss = { showInfoSheet = false }
        )
    }
}

@Composable
private fun GlassCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    sizeDp: Int = 40,
    iconSizeDp: Int = 21,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = GlassPillBg,
        border = BorderStroke(0.8.dp, GlassPillBorder),
        modifier = Modifier.size(sizeDp.dp)
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(iconSizeDp.dp))
        }
    }
}

@Composable
private fun MetaBadge(text: String, icon: ImageVector? = null) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(11.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun DockPillButton(
    icon: ImageVector?,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else GlassPillBg,
        border = BorderStroke(
            0.8.dp,
            if (highlighted) MaterialTheme.colorScheme.primary else GlassPillBorder
        ),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (highlighted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) MaterialTheme.colorScheme.primary else Color.White
            )
        }
    }
}
