package com.islandstudio.android.media

import android.graphics.Bitmap
import android.media.session.MediaController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaPlaybackState(
    val packageName: String = "",
    val appName: String = "Spotify",
    val title: String = "Tidak ada lagu",
    val artist: String = "Putar lagu di Spotify",
    val albumArt: Bitmap? = null,
    val accentColor: Int = 0xFF1DB954.toInt(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasActiveSession: Boolean = false,
)

object MediaStateHolder {
    private val _state = MutableStateFlow(MediaPlaybackState())
    val state: StateFlow<MediaPlaybackState> = _state.asStateFlow()

    @Volatile
    private var activeController: MediaController? = null

    fun updateController(controller: MediaController?) {
        activeController = controller
    }

    fun updateState(newState: MediaPlaybackState) {
        _state.value = newState
    }

    fun togglePlayPause() {
        val controller = activeController ?: return
        if (_state.value.isPlaying) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun next() {
        activeController?.transportControls?.skipToNext()
    }

    fun previous() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
    }
}
