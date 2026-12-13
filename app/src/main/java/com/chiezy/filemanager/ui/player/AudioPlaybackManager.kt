package com.chiezy.filemanager.ui.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.chiezy.filemanager.service.AudioPlayerService
import com.chiezy.filemanager.util.FileUtils
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class AudioPlayerState(
    val hasActiveMedia: Boolean = false,
    val isPlaying: Boolean = false,
    val currentTitle: String = "",
    val currentArtist: String = "",
    val currentPath: String = "",
    val currentFolder: String = "",
    val currentIndex: Int = 0,
    val totalTracks: Int = 0,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffle: Boolean = false,
    val isRepeat: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF
)

object AudioPlaybackManager {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _playerState = MutableStateFlow(AudioPlayerState())
    val playerState: StateFlow<AudioPlayerState> = _playerState.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var progressTickerJob: Job? = null

    fun initialize(context: Context) {
        if (controllerFuture != null) return

        val sessionToken = SessionToken(
            context.applicationContext,
            ComponentName(context.applicationContext, AudioPlayerService::class.java)
        )

        controllerFuture = MediaController.Builder(context.applicationContext, sessionToken).buildAsync()
        controllerFuture?.addListener({
            try {
                mediaController = controllerFuture?.get()
                setupPlayerListener()
                updateStateFromController()
            } catch (e: Exception) {
                // Connection failed
            }
        }, MoreExecutors.directExecutor())
    }

    private fun setupPlayerListener() {
        val controller = mediaController ?: return
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _playerState.value = _playerState.value.copy(isPlaying = isPlaying)
                if (isPlaying) startProgressTicker() else stopProgressTicker()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateStateFromController()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updateStateFromController()
            }
        })
    }

    private fun startProgressTicker() {
        progressTickerJob?.cancel()
        progressTickerJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.coerceAtLeast(0L)
                    _playerState.value = _playerState.value.copy(
                        currentPositionMs = pos,
                        durationMs = dur
                    )
                }
                delay(500)
            }
        }
    }

    private fun stopProgressTicker() {
        progressTickerJob?.cancel()
    }

    private fun updateStateFromController() {
        val controller = mediaController ?: return
        val currentItem = controller.currentMediaItem
        val metadata = currentItem?.mediaMetadata

        val hasMedia = controller.mediaItemCount > 0 && currentItem != null
        val title = metadata?.title?.toString() ?: currentItem?.localConfiguration?.uri?.lastPathSegment ?: "Unknown Track"
        val artist = metadata?.artist?.toString() ?: "Local Audio"
        val dur = controller.duration.coerceAtLeast(0L)
        val pos = controller.currentPosition.coerceAtLeast(0L)

        _playerState.value = _playerState.value.copy(
            hasActiveMedia = hasMedia,
            isPlaying = controller.isPlaying,
            currentTitle = title,
            currentArtist = artist,
            currentPositionMs = pos,
            durationMs = dur,
            currentIndex = controller.currentMediaItemIndex,
            totalTracks = controller.mediaItemCount,
            isShuffle = controller.shuffleModeEnabled,
            isRepeat = controller.repeatMode != Player.REPEAT_MODE_OFF,
            repeatMode = controller.repeatMode
        )
    }

    fun playFolder(folderPath: String, startIndex: Int = 0) {
        val controller = mediaController ?: return
        val folder = File(folderPath)
        val audioFiles = folder.listFiles()
            ?.filter { it.isFile && !FileUtils.isHiddenFile(it) && FileUtils.isAudio(it) }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

        if (audioFiles.isEmpty()) return

        val mediaItems = audioFiles.map { file ->
            MediaItem.Builder()
                .setUri(Uri.fromFile(file))
                .setMediaId(file.absolutePath)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(file.nameWithoutExtension)
                        .setArtist(folder.name)
                        .setDisplayTitle(file.nameWithoutExtension)
                        .build()
                )
                .build()
        }

        controller.setMediaItems(mediaItems, startIndex.coerceIn(0, mediaItems.size - 1), 0L)
        controller.prepare()
        controller.play()

        _playerState.value = _playerState.value.copy(
            currentFolder = folderPath,
            totalTracks = mediaItems.size
        )
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs)
        _playerState.value = _playerState.value.copy(currentPositionMs = positionMs)
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val newShuffle = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = newShuffle
        _playerState.value = _playerState.value.copy(isShuffle = newShuffle)
    }

    fun toggleRepeat() {
        val controller = mediaController ?: return
        val newMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = newMode
        _playerState.value = _playerState.value.copy(
            isRepeat = newMode != Player.REPEAT_MODE_OFF,
            repeatMode = newMode
        )
    }

    fun stop() {
        val controller = mediaController ?: return
        controller.stop()
        controller.clearMediaItems()
        _playerState.value = AudioPlayerState()
    }
}
