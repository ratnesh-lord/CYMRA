package com.fable.audio.audio.sources

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ExternalPlaybackState(
    val packageName: String,
    val title: String?,
    val artist: String?,
    val isPlaying: Boolean
)

/**
 * Optional, user-authorized NotificationListenerService solely for displaying
 * currently playing external app metadata (NEVER intercepts or modifies audio).
 */
class FableMediaListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshActiveSessions(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshActiveSessions(this)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshActiveSessions(this)
    }

    companion object {
        private val _externalPlayback = MutableStateFlow<ExternalPlaybackState?>(null)
        val externalPlayback: StateFlow<ExternalPlaybackState?> = _externalPlayback.asStateFlow()

        fun isPermissionGranted(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            return flat?.contains(context.packageName) == true
        }

        fun refreshActiveSessions(context: Context) {
            if (!isPermissionGranted(context)) {
                _externalPlayback.value = null
                return
            }
            runCatching {
                val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val component = ComponentName(context, FableMediaListenerService::class.java)
                val controllers: List<MediaController> = msm.getActiveSessions(component)
                val active = controllers.firstOrNull {
                    it.packageName != context.packageName &&
                        it.playbackState?.state == PlaybackState.STATE_PLAYING
                } ?: controllers.firstOrNull { it.packageName != context.packageName }

                _externalPlayback.value = active?.let { c ->
                    val meta = c.metadata
                    ExternalPlaybackState(
                        packageName = c.packageName,
                        title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE),
                        artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST),
                        isPlaying = c.playbackState?.state == PlaybackState.STATE_PLAYING
                    )
                }
            }.onFailure {
                _externalPlayback.value = null
            }
        }
    }
}
