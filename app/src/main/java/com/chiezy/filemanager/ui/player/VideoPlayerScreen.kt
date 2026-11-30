package com.chiezy.filemanager.ui.player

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    filePath: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Window Insets Controller for TRUE edge-to-edge immersive playback
    val insetsController = remember(activity) {
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView)
        }
    }

    // Screen Keep Awake, Screen-Sharing Compatibility, Insets & Brightness Lifecycle Restoration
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

    // Discover Sibling Videos in same directory for seamless playlist traversal
    val initialFile = remember(filePath) { File(filePath) }
    val siblingVideos = remember(initialFile) {
        val parent = initialFile.parentFile
        if (parent != null && parent.exists() && parent.isDirectory) {
            val list = parent.listFiles()
                ?.filter { !it.isDirectory && !FileUtils.isHiddenFile(it) && FileUtils.isVideo(it) }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
            if (list.any { it.absolutePath == initialFile.absolutePath }) {
                list
            } else if (initialFile.exists()) {
                (list + initialFile).sortedBy { it.name.lowercase() }
            } else {
                listOf(initialFile)
            }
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

    // ExoPlayer Instance with AudioFocus Handling, Software Decoder Fallback & Broad Format Extractors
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

    // Player State
    var isPlaying by remember { mutableStateOf(false) }
    var playbackState by remember { mutableIntStateOf(Player.STATE_IDLE) }
    var isBuffering by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isControlsLocked by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var showUnlockPill by remember { mutableStateOf(false) }

    // Scrubbing State
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var showRemainingTime by remember { mutableStateOf(false) }

    // Display & Sound Adjustments
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    // Gesture Feedback HUD
    var gestureDragMode by remember { mutableStateOf(GestureDragMode.NONE) }
    var gestureHUDText by remember { mutableStateOf<String?>(null) }
    var gestureHUDIcon by remember { mutableStateOf<ImageVector?>(null) }
    var gestureHUDProgress by remember { mutableFloatStateOf(0f) }
    var doubleTapSide by remember { mutableStateOf<DoubleTapSide?>(null) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var accumulatedVolume by remember { mutableFloatStateOf(0f) }
    var accumulatedBrightness by remember { mutableFloatStateOf(0.5f) }

    // ExoPlayer Lifecycle, MediaCodec Release & Zero-Lag State Listener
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

    // System Bars Visibility Sync with Controls
    LaunchedEffect(showControls, isControlsLocked) {
        if (showControls && !isControlsLocked) {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
            insetsController?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    // Load Video File
    LaunchedEffect(activeVideoFile, exoPlayer) {
        playbackError = null
        val mediaItem = MediaItem.fromUri(Uri.fromFile(activeVideoFile))
        exoPlayer.setMediaItem(mediaItem)
        if (resumePositionMs > 0L) {
            exoPlayer.seekTo(resumePositionMs)
        }
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.prepare()
        exoPlayer.play()
    }

    // Periodic Progress Tracking
    LaunchedEffect(exoPlayer) {
        while (isActive) {
            if (!isScrubbing) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            delay(250)
        }
    }

    // Auto-hide Controls after 5s of inactivity
    LaunchedEffect(showControls, isControlsLocked, isPlaying, isScrubbing) {
        if (showControls && !isControlsLocked && isPlaying && !isScrubbing) {
            delay(5000)
            showControls = false
        }
    }

    // Auto-hide Unlock Floating Pill
    LaunchedEffect(showUnlockPill) {
        if (showUnlockPill) {
            delay(3500)
            showUnlockPill = false
        }
    }

    // Auto-dismiss Double Tap Ripple
    LaunchedEffect(doubleTapSide) {
        if (doubleTapSide != null) {
            delay(650)
            doubleTapSide = null
        }
    }

    // Auto-dismiss Aspect Ratio & Gesture HUD Pill after 1500ms
    LaunchedEffect(gestureHUDText) {
        if (gestureHUDText != null) {
            delay(1500)
            gestureHUDText = null
        }
    }

    // Aspect Ratio Cycle Helper
    fun cycleAspectRatio() {
        resizeMode = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        val label = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> "Fit (Best for Aspect)"
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Crop to Fill Screen"
            else -> "Stretch 100%"
        }
        gestureHUDText = label
        gestureHUDIcon = Icons.Rounded.AspectRatio
        gestureHUDProgress = 1f
    }

    // PiP Mode Trigger
    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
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
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(rational)
                .build()
            activity.enterPictureInPictureMode(params)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            // Tap & Double Tap Gestures
            .pointerInput(isControlsLocked) {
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
                            if (isLeft) {
                                val target = (exoPlayer.currentPosition - 10000).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                doubleTapSide = DoubleTapSide.LEFT
                            } else {
                                val target = (exoPlayer.currentPosition + 10000).coerceAtMost(exoPlayer.duration)
                                exoPlayer.seekTo(target)
                                doubleTapSide = DoubleTapSide.RIGHT
                            }
                        }
                    }
                )
            }
            // Multi-Touch Pinch-to-Zoom & Distance-Accumulated Drag Gestures
            .pointerInput(isControlsLocked) {
                if (isControlsLocked) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val dragOriginX = down.position.x
                    val dragOriginY = down.position.y
                    val dragStartPos = exoPlayer.currentPosition
                    var isPinching = false
                    var totalZoom = 1.0f
                    var initialBrightness = 0.5f
                    var initialVolume = 0f
                    gestureDragMode = GestureDragMode.NONE

                    do {
                        val event = awaitPointerEvent()
                        val activePointers = event.changes.filter { it.pressed }

                        if (activePointers.size >= 2) {
                            // Multi-touch pinch for Aspect Ratio switching
                            if (gestureDragMode == GestureDragMode.SEEK) {
                                isScrubbing = false
                            }
                            gestureDragMode = GestureDragMode.NONE
                            isPinching = true

                            val zoomChange = event.calculateZoom()
                            totalZoom *= zoomChange

                            if (totalZoom > 1.15f) {
                                // Pinch outward: Fit -> Zoom (Crop to Fill) -> Fill (Stretch)
                                when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> {
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        gestureHUDText = "Crop to Fill Screen"
                                        gestureHUDIcon = Icons.Rounded.AspectRatio
                                        gestureHUDProgress = 1f
                                    }
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> {
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        gestureHUDText = "Stretch 100%"
                                        gestureHUDIcon = Icons.Rounded.AspectRatio
                                        gestureHUDProgress = 1f
                                    }
                                }
                                totalZoom = 1.0f
                            } else if (totalZoom < 0.85f) {
                                // Pinch inward: Fill (Stretch) -> Zoom (Crop to Fill) -> Fit
                                when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> {
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        gestureHUDText = "Crop to Fill Screen"
                                        gestureHUDIcon = Icons.Rounded.AspectRatio
                                        gestureHUDProgress = 1f
                                    }
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> {
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        gestureHUDText = "Fit (Best for Aspect)"
                                        gestureHUDIcon = Icons.Rounded.AspectRatio
                                        gestureHUDProgress = 1f
                                    }
                                }
                                totalZoom = 1.0f
                            }
                            event.changes.forEach { it.consume() }
                        } else if (activePointers.size == 1 && !isPinching) {
                            val pointer = activePointers.first()
                            val dx = pointer.position.x - dragOriginX
                            val dy = pointer.position.y - dragOriginY

                            if (gestureDragMode == GestureDragMode.NONE) {
                                if (abs(dx) > abs(dy) * 1.5f && abs(dx) > 25f) {
                                    gestureDragMode = GestureDragMode.SEEK
                                    pointer.consume()
                                } else if (abs(dy) > 25f) {
                                    if (dragOriginX < size.width / 2) {
                                        gestureDragMode = GestureDragMode.BRIGHTNESS
                                        activity?.let { act ->
                                            val lp = act.window.attributes
                                            initialBrightness = if (lp.screenBrightness >= 0f) {
                                                lp.screenBrightness
                                            } else {
                                                try {
                                                    Settings.System.getInt(
                                                        act.contentResolver,
                                                        Settings.System.SCREEN_BRIGHTNESS
                                                    ) / 255f
                                                } catch (_: Exception) {
                                                    0.5f
                                                }
                                            }
                                        }
                                        accumulatedBrightness = initialBrightness
                                    } else {
                                        gestureDragMode = GestureDragMode.VOLUME
                                        initialVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                        accumulatedVolume = initialVolume
                                    }
                                    pointer.consume()
                                }
                            } else {
                                val screenHeight = size.height.toFloat().coerceAtLeast(1f)
                                val dragAmountY = pointer.position.y - pointer.previousPosition.y

                                when (gestureDragMode) {
                                    GestureDragMode.BRIGHTNESS -> {
                                        activity?.let { act ->
                                            val delta = -dragAmountY / (screenHeight * 0.75f)
                                            accumulatedBrightness = (accumulatedBrightness + delta).coerceIn(0.01f, 1.0f)
                                            val lp = act.window.attributes
                                            lp.screenBrightness = accumulatedBrightness
                                            act.window.attributes = lp
                                            val pct = (accumulatedBrightness * 100).toInt()
                                            gestureHUDText = "Brightness $pct%"
                                            gestureHUDIcon = Icons.Rounded.BrightnessMedium
                                            gestureHUDProgress = accumulatedBrightness
                                        }
                                        pointer.consume()
                                    }
                                    GestureDragMode.VOLUME -> {
                                        val volumeDelta = (-dragAmountY / (screenHeight * 0.75f)) * maxVolume
                                        accumulatedVolume = (accumulatedVolume + volumeDelta).coerceIn(0f, maxVolume.toFloat())
                                        val targetIntVolume = accumulatedVolume.roundToInt().coerceIn(0, maxVolume)
                                        val currentV = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        if (targetIntVolume != currentV) {
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIntVolume, 0)
                                        }
                                        val pct = ((targetIntVolume.toFloat() / maxVolume.toFloat()) * 100).toInt()
                                        gestureHUDText = "Volume $pct%"
                                        gestureHUDIcon = if (targetIntVolume == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp
                                        gestureHUDProgress = targetIntVolume.toFloat() / maxVolume.toFloat()
                                        pointer.consume()
                                    }
                                    GestureDragMode.SEEK -> {
                                        isScrubbing = true
                                        val duration = exoPlayer.duration.coerceAtLeast(1L)
                                        val deltaMs = (dx * 180).toLong()
                                        val target = (dragStartPos + deltaMs).coerceIn(0L, duration)
                                        scrubPositionMs = target
                                        val diff = target - dragStartPos
                                        val diffPrefix = if (diff >= 0) "+${FormatUtils.formatDuration(diff)}" else "-${FormatUtils.formatDuration(abs(diff))}"
                                        gestureHUDText = "${FormatUtils.formatDuration(target)} ($diffPrefix)"
                                        gestureHUDIcon = if (diff >= 0) Icons.Rounded.Forward10 else Icons.Rounded.Replay10
                                        gestureHUDProgress = target.toFloat() / duration.toFloat()
                                        pointer.consume()
                                    }
                                    GestureDragMode.NONE -> {}
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (gestureDragMode == GestureDragMode.SEEK) {
                        exoPlayer.seekTo(scrubPositionMs)
                        isScrubbing = false
                    }
                    gestureDragMode = GestureDragMode.NONE
                }
            }
    ) {
        // ── Video View Surface (TextureView-backed PlayerView for Compose & Emulator stability) ──
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.exo_texture_player_view, null) as PlayerView).apply {
                    player = exoPlayer
                    useController = false
                    this.resizeMode = resizeMode
                }
            },
            update = { view ->
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // ── Center Buffering Spinner ──
        if (isBuffering && playbackError == null) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(56.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 4.dp
                )
            }
        }

        // ── Playback Error Banner / Overlay ──
        if (playbackError != null) {
            Surface(
                color = Color.Black.copy(alpha = 0.92f),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Playback Error",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = playbackError ?: "Unable to play video",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onNavigateBack,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Text("Exit")
                        }
                        OutlinedButton(
                            onClick = { FileUtils.openFile(context, activeVideoFile) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("External")
                        }
                        Button(
                            onClick = {
                                playbackError = null
                                val mediaItem = MediaItem.fromUri(Uri.fromFile(activeVideoFile))
                                exoPlayer.setMediaItem(mediaItem)
                                exoPlayer.prepare()
                                exoPlayer.play()
                            }
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        }

        // ── Double Tap Ripple Indicators (Left / Right) ──
        if (doubleTapSide != null) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .align(if (doubleTapSide == DoubleTapSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
                    .background(
                        Brush.horizontalGradient(
                            if (doubleTapSide == DoubleTapSide.LEFT) {
                                listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                            } else {
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.22f))
                            }
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (doubleTapSide == DoubleTapSide.LEFT) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (doubleTapSide == DoubleTapSide.LEFT) "-10 seconds" else "+10 seconds",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // ── HUD Feedback Pill (Brightness / Volume / Scrubbing / Aspect Ratio) ──
        if (gestureHUDText != null) {
            val isLayoutHud = gestureHUDIcon == Icons.Rounded.AspectRatio
            Surface(
                color = Color.Black.copy(alpha = 0.85f),
                shape = RoundedCornerShape(if (isLayoutHud) 24.dp else 20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                modifier = if (isLayoutHud) {
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 68.dp)
                } else {
                    Modifier.align(Alignment.Center)
                }
            ) {
                if (isLayoutHud) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = gestureHUDText!!,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        gestureHUDIcon?.let { icon ->
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(
                            text = gestureHUDText!!,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (gestureDragMode == GestureDragMode.BRIGHTNESS || gestureDragMode == GestureDragMode.VOLUME) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { gestureHUDProgress },
                                modifier = Modifier
                                    .width(130.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }

        // ── Locked State Floating Unlock Pill ──
        AnimatedVisibility(
            visible = isControlsLocked && showUnlockPill,
            enter = fadeIn() + scaleIn(spring()),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = "Unlock",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tap to Unlock",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // ── Top Bar Controls (Modern Layout with Full-Flex Title & Overflow Menu) ──
        AnimatedVisibility(
            visible = showControls && !isControlsLocked,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.6f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back Button (48x48dp Touch Target)
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.15f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Title Column with Modifier.weight(1f) to prevent truncation
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = activeVideoFile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val format = exoPlayer.videoFormat
                    val subtext = buildString {
                        if (siblingVideos.size > 1) {
                            append("${currentIndex + 1} of ${siblingVideos.size} • ")
                        }
                        if (format != null && format.width > 0 && format.height > 0) {
                            val res = when {
                                format.height >= 2160 -> "4K"
                                format.height >= 1080 -> "1080p"
                                format.height >= 720 -> "720p"
                                format.height >= 480 -> "480p"
                                else -> "${format.width}×${format.height}"
                            }
                            append("$res • ")
                        }
                        append(FormatUtils.formatBytes(activeVideoFile.length()))
                    }
                    Text(
                        text = subtext,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Screen Rotation Toggle (Portrait / Landscape) (48x48dp Touch Target)
                IconButton(
                    onClick = {
                        activity?.let { act ->
                            val isLand = act.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                            act.requestedOrientation = if (isLand) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    // Screen Rotation Toggle (Portrait / Landscape)
                    Icon(
                        imageVector = Icons.Rounded.ScreenRotation,
                        contentDescription = "Rotate Screen",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Streamlined Overflow Menu Button (48x48dp Touch Target)
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More Options",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            DropdownMenuItem(
                                text = { Text("Picture in Picture") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    enterPip()
                                }
                            )
                        }

                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (useSoftwareDecoder) "Hardware Decoder" else "Screen-Share Safe Mode"
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.AspectRatio, contentDescription = null)
                            },
                            onClick = {
                                showOverflowMenu = false
                                resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                useSoftwareDecoder = !useSoftwareDecoder
                            }
                        )

                        DropdownMenuItem(
                            text = { Text("Video Information") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Info, contentDescription = null)
                            },
                            onClick = {
                                showOverflowMenu = false
                                showInfoDialog = true
                            }
                        )
                    }
                }
            }
        }

        // ── Center Control Cluster (Prev, Seek -10s, Play/Pause/Replay, Seek +10s, Next) ──
        AnimatedVisibility(
            visible = showControls && !isControlsLocked,
            enter = fadeIn() + scaleIn(spring()),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Previous Video (48x48dp Touch Target)
                if (siblingVideos.size > 1) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (currentIndex > 0) currentIndex-- else currentIndex = siblingVideos.size - 1
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous Video", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }

                // -10s Rewind (54x54dp Touch Target)
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier.size(54.dp)
                ) {
                    IconButton(
                        onClick = {
                            val newPos = (exoPlayer.currentPosition - 10000).coerceAtLeast(0L)
                            exoPlayer.seekTo(newPos)
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }

                // Primary Play / Pause / Replay Button (Elevated 72dp Disc)
                val playScale by animateFloatAsState(targetValue = if (isPlaying) 1f else 1.05f, label = "playScale")
                val isEnded = playbackState == Player.STATE_ENDED

                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(72.dp)
                        .scale(playScale)
                ) {
                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                            } else {
                                if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                    exoPlayer.seekTo(0L)
                                }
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
                            contentDescription = when {
                                isEnded -> "Replay"
                                isPlaying -> "Pause"
                                else -> "Play"
                            },
                            tint = Color.Black,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }

                // +10s Fast Forward (54x54dp Touch Target)
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier.size(54.dp)
                ) {
                    IconButton(
                        onClick = {
                            val newPos = (exoPlayer.currentPosition + 10000).coerceAtMost(exoPlayer.duration)
                            exoPlayer.seekTo(newPos)
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }

                // Next Video (48x48dp Touch Target)
                if (siblingVideos.size > 1) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (currentIndex < siblingVideos.size - 1) currentIndex++ else currentIndex = 0
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next Video", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
        }

        // ── Bottom Dock Bar (Scrubber, Scrub Tooltip, Time Pills, Quick Controls) ──
        AnimatedVisibility(
            visible = showControls && !isControlsLocked,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f), Color.Black.copy(alpha = 0.95f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                val displayPosition = if (isScrubbing) scrubPositionMs else currentPositionMs
                val remainingMs = (durationMs - displayPosition).coerceAtLeast(0L)

                // Floating Scrub Tooltip
                if (isScrubbing) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(8.dp),
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = FormatUtils.formatDuration(displayPosition),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                // Precision Seekbar Row (Current Time | High Precision Slider | Total/Remaining Time)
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
                        value = displayPosition.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                        valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                        onValueChange = {
                            isScrubbing = true
                            scrubPositionMs = it.toLong()
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(scrubPositionMs)
                            isScrubbing = false
                        },
                        activeColor = MaterialTheme.colorScheme.primary,
                        inactiveColor = Color.White.copy(alpha = 0.28f),
                        thumbColor = Color.White,
                        modifier = Modifier.weight(1f)
                    )

                    // Clickable to toggle between Total Duration and Remaining Time countdown (>=48dp touch target)
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { showRemainingTime = !showRemainingTime },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (showRemainingTime) "-${FormatUtils.formatDuration(remainingMs)}" else FormatUtils.formatDuration(durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Quick Functionality Row (Lock, Mute, Speed badge, Loop, Aspect) - All >= 48x48dp Touch Targets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Lock Controls Button (48x48dp)
                    IconButton(
                        onClick = { isControlsLocked = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Lock Controls",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Mute / Unmute Toggle (48x48dp)
                    IconButton(
                        onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = if (isMuted) MaterialTheme.colorScheme.error else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Playback Speed Pill (48dp Minimum Touch Height)
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { showSpeedDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (playbackSpeed != 1.0f) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (playbackSpeed != 1.0f) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f)
                            )
                        ) {
                            Text(
                                text = "${playbackSpeed}x Speed",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (playbackSpeed != 1.0f) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Loop / Repeat Toggle (48x48dp)
                    IconButton(
                        onClick = {
                            isLooping = !isLooping
                            exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Loop Video",
                            tint = if (isLooping) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Aspect Ratio Quick Toggle (48x48dp)
                    IconButton(
                        onClick = { cycleAspectRatio() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = "Aspect Ratio",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    // ── Playback Speed Selection Dialog ──
    if (showSpeedDialog) {
        val speedOptions = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Playback Speed", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    speedOptions.forEach { speed ->
                        val isSelected = playbackSpeed == speed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    playbackSpeed = speed
                                    exoPlayer.playbackParameters = PlaybackParameters(speed)
                                    showSpeedDialog = false
                                }
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (speed == 1.0f) "1.0x (Normal)" else "${speed}x",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // ── Professional Video Details Dialog ──
    if (showInfoDialog) {
        val format = exoPlayer.videoFormat
        val audioFmt = exoPlayer.audioFormat

        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Video Information", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow(label = "File Name", value = activeVideoFile.name)
                    DetailRow(label = "File Size", value = FormatUtils.formatBytes(activeVideoFile.length()))
                    DetailRow(label = "Duration", value = FormatUtils.formatDuration(durationMs))
                    if (format != null && format.width > 0 && format.height > 0) {
                        val resolutionLabel = when {
                            format.height >= 2160 -> "4K UHD (${format.width} × ${format.height})"
                            format.height >= 1080 -> "1080p Full HD (${format.width} × ${format.height})"
                            format.height >= 720 -> "720p HD (${format.width} × ${format.height})"
                            else -> "${format.width} × ${format.height}"
                        }
                        DetailRow(label = "Resolution", value = resolutionLabel)
                    }
                    if (format?.frameRate != null && format.frameRate > 0) {
                        DetailRow(label = "Frame Rate", value = "${format.frameRate.toInt()} fps")
                    }
                    if (format?.sampleMimeType != null) {
                        DetailRow(label = "Video Codec", value = format.sampleMimeType ?: "Unknown")
                    }
                    if (audioFmt?.sampleMimeType != null) {
                        val channels = when (audioFmt.channelCount) {
                            1 -> "Mono"
                            2 -> "Stereo"
                            6 -> "5.1 Surround"
                            else -> "${audioFmt.channelCount} channels"
                        }
                        DetailRow(label = "Audio Codec", value = "${audioFmt.sampleMimeType} ($channels)")
                    }
                    DetailRow(label = "Folder Location", value = activeVideoFile.parent ?: "")
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.6f)
        )
    }
}
