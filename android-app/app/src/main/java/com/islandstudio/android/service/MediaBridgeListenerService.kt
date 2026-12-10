package com.islandstudio.android.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import com.islandstudio.android.core.CoreEngineBridge
import com.islandstudio.android.media.MediaPlaybackState
import com.islandstudio.android.media.MediaStateHolder

/**
 * Listens directly to Android MediaSessionManager (Spotify Free & Premium, YouTube Music, etc.)
 * without needing any Spotify API key or Premium subscription.
 */
class MediaBridgeListenerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var trackedController: MediaController? = null
    private var coreBridge: CoreEngineBridge? = null

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            attachBestController(controllers)
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushCurrentMetadata()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushCurrentMetadata()
        }

        override fun onSessionDestroyed() {
            refreshActiveSessions()
        }
    }

    override fun onCreate() {
        super.onCreate()
        coreBridge = CoreEngineBridge(applicationContext)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val component = ComponentName(this, MediaBridgeListenerService::class.java)
        try {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            refreshActiveSessions()
        } catch (_: SecurityException) {
            // Notification access not yet granted
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        detachController()
        sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
    }

    private fun refreshActiveSessions() {
        val component = ComponentName(this, MediaBridgeListenerService::class.java)
        val controllers = try {
            sessionManager?.getActiveSessions(component)
        } catch (_: SecurityException) {
            null
        }
        attachBestController(controllers)
    }

    private fun attachBestController(controllers: List<MediaController>?) {
        if (controllers.isNullOrEmpty()) {
            detachController()
            MediaStateHolder.updateController(null)
            MediaStateHolder.updateState(MediaPlaybackState())
            return
        }

        // Prefer actively playing session, or Spotify specifically
        val preferred = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            it.packageName.contains("spotify", ignoreCase = true)
        } ?: controllers.first()

        if (trackedController?.sessionToken != preferred.sessionToken) {
            detachController()
            trackedController = preferred
            preferred.registerCallback(controllerCallback)
        }

        MediaStateHolder.updateController(preferred)
        pushCurrentMetadata()
    }

    private fun detachController() {
        trackedController?.unregisterCallback(controllerCallback)
        trackedController = null
    }

    private fun pushCurrentMetadata() {
        val controller = trackedController ?: return
        val meta = controller.metadata
        val pb = controller.playbackState

        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Tidak ada lagu"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: controller.packageName
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val position = pb?.position ?: 0L
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING

        val accent = coreBridge?.extractDominantColor(art) ?: 0xFF1DB954.toInt()
        val appLabel = when {
            controller.packageName.contains("spotify", ignoreCase = true) -> "Spotify"
            controller.packageName.contains("youtube", ignoreCase = true) -> "YouTube Music"
            else -> "Media"
        }

        MediaStateHolder.updateState(
            MediaPlaybackState(
                packageName = controller.packageName,
                appName = appLabel,
                title = title,
                artist = artist,
                albumArt = art,
                accentColor = accent,
                isPlaying = isPlaying,
                positionMs = position,
                durationMs = duration,
                hasActiveSession = true,
            )
        )
    }
}
