package com.fable.audio.audio.sources

import android.content.Context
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
 * Notification Listener access (BIND_NOTIFICATION_LISTENER_SERVICE) is intentionally NOT
 * declared in CYMRA's AndroidManifest.xml so the app never reads user notifications and
 * complies with Google Play Protect Enhanced Fraud Protection.
 *
 * This lightweight state holder preserves the compatibility-layer API cleanly without
 * requesting sensitive permissions.
 */
object FableMediaListenerService {
    private val _externalPlayback = MutableStateFlow<ExternalPlaybackState?>(null)
    val externalPlayback: StateFlow<ExternalPlaybackState?> = _externalPlayback.asStateFlow()

    @Suppress("UNUSED_PARAMETER")
    fun isPermissionGranted(context: Context): Boolean = false

    @Suppress("UNUSED_PARAMETER")
    fun refreshActiveSessions(context: Context) {
        // Intentionally no-op: notification-reading permission is omitted for privacy & safety.
        _externalPlayback.value = null
    }
}
