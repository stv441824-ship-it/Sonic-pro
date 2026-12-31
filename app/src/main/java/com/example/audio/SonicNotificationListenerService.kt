package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.SonicApplication
import com.example.model.NowPlayingInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks active system media sessions (Spotify, YouTube, Apple Music, etc.) when Notification
 * Listener permission is granted, powering the Mini-Player Bar and App-based Auto-Switch rules.
 */
class SonicNotificationListenerService : NotificationListenerService() {

    companion object {
        private val _nowPlaying = MutableStateFlow(NowPlayingInfo())
        val nowPlaying: StateFlow<NowPlayingInfo> = _nowPlaying.asStateFlow()

        private var activeController: MediaController? = null

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val flat = ComponentName(context, SonicNotificationListenerService::class.java).flattenToString()
            return enabled.contains(flat)
        }

        fun togglePlayPause() {
            val ctrl = activeController ?: return
            val state = ctrl.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING) {
                ctrl.transportControls.pause()
            } else {
                ctrl.transportControls.play()
            }
        }

        fun skipToNext() {
            activeController?.transportControls?.skipToNext()
        }

        fun pausePlaybackForSleepTimer() {
            activeController?.transportControls?.pause()
        }
    }

    private var sessionManager: MediaSessionManager? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        updateFromControllers(controllers)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val comp = ComponentName(this, SonicNotificationListenerService::class.java)
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, comp)
            updateFromControllers(sessionManager?.getActiveSessions(comp))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshSessions()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshSessions()
    }

    override fun onListenerDisconnected() {
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        activeController = null
        super.onListenerDisconnected()
    }

    private fun refreshSessions() {
        runCatching {
            val comp = ComponentName(this, SonicNotificationListenerService::class.java)
            updateFromControllers(sessionManager?.getActiveSessions(comp))
        }
    }

    private fun updateFromControllers(controllers: List<MediaController>?) {
        val chosen = controllers?.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers?.firstOrNull()

        activeController = chosen
        if (chosen == null) {
            _nowPlaying.value = NowPlayingInfo()
            return
        }

        val meta = chosen.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Playing Media"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: chosen.packageName.substringAfterLast('.')
        val playing = chosen.playbackState?.state == PlaybackState.STATE_PLAYING

        _nowPlaying.value = NowPlayingInfo(
            title = title,
            artist = artist,
            packageName = chosen.packageName,
            isPlaying = playing,
            canControl = true
        )

        val app = applicationContext as? SonicApplication
        app?.container?.onActiveMediaAppDetected(chosen.packageName)
    }
}
