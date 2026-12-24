package com.fable.audio.audio.player

import android.content.ContentUris
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.fable.audio.audio.dsp.FableDspAudioProcessor
import com.fable.audio.audio.engine.ReferenceSynthPlayer
import com.fable.audio.audio.sources.AudioSourceCompatibilityManager
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.AudioSourceInfo
import com.fable.audio.domain.models.DeviceAudioInfo
import com.fable.audio.domain.models.ProcessingSupportLevel
import com.fable.audio.domain.models.SourceType
import com.fable.audio.domain.models.TrackItem
import com.fable.audio.domain.models.VisualizerSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackUiState(
    val isPlaying: Boolean = false,
    val isDemoPlaying: Boolean = false,
    val currentTrack: TrackItem? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playlist: List<TrackItem> = emptyList()
)

/**
 * Single coordinator unifying:
 *  - Integrated Media3 ExoPlayer with FableDspAudioProcessor
 *  - Real-time harmonic ReferenceSynthPlayer (instant sound demo with zero files required)
 *  - Output device routing listener (Nothing Phone 2a speakers / Bluetooth / USB-C DAC)
 *  - Local audio file loading via MediaStore & SAF document picker
 */
@OptIn(UnstableApi::class)
@Singleton
class FableAudioController @Inject constructor(
    @ApplicationContext private val context: Context,
    val dspProcessor: FableDspAudioProcessor,
    private val compatibilityManager: AudioSourceCompatibilityManager
) {
    private val synthPlayer = ReferenceSynthPlayer()
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var exoPlayer: ExoPlayer? = null
    private var deviceCallback: AudioDeviceCallback? = null

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _deviceInfo = MutableStateFlow(compatibilityManager.detectDeviceAudioInfo())
    val deviceInfo: StateFlow<DeviceAudioInfo> = _deviceInfo.asStateFlow()

    private val _activeSource = MutableStateFlow(
        compatibilityManager.getCompatibilityMatrix().first { it.type == SourceType.TEST_GENERATOR }
    )
    val activeSource: StateFlow<AudioSourceInfo> = _activeSource.asStateFlow()

    var onOutputDeviceChanged: ((DeviceAudioInfo) -> Unit)? = null

    private var lastPreset: AudioPreset = BuiltInPresets.findById("animated_epic")
    private var lastIntensity: Float = 0.80f
    private var lastBypass: Boolean = false
    private var lastTransitionMs: Float = 250f

    init {
        registerDeviceCallback()
    }

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(ctx)
                    .setAudioProcessors(arrayOf(dspProcessor))
                    .setEnableFloatOutput(true)
                    .build()
            }
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _playbackState.value = _playbackState.value.copy(
                            isPlaying = isPlaying,
                            durationMs = duration.coerceAtLeast(0L)
                        )
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val id = mediaItem?.mediaId ?: return
                        val match = _playbackState.value.playlist.firstOrNull { it.id == id }
                        if (match != null) {
                            _playbackState.value = _playbackState.value.copy(currentTrack = match)
                        }
                    }
                })
            }
        exoPlayer = player
        return player
    }

    fun applyPreset(
        preset: AudioPreset,
        intensity: Float,
        bypass: Boolean,
        transitionMs: Float = 250f,
        immediate: Boolean = false
    ) {
        lastPreset = preset
        lastIntensity = intensity
        lastBypass = bypass
        lastTransitionMs = transitionMs
        dspProcessor.applyPreset(preset, intensity, bypass, transitionMs, immediate)
        synthPlayer.applyPreset(preset, intensity, bypass, transitionMs, immediate)
    }

    fun toggleDemoSynth() {
        if (synthPlayer.isPlaying) {
            synthPlayer.stop()
            _playbackState.value = _playbackState.value.copy(isDemoPlaying = false, isPlaying = exoPlayer?.isPlaying == true)
        } else {
            exoPlayer?.pause()
            synthPlayer.start(lastPreset, lastIntensity, lastBypass, lastTransitionMs)
            _activeSource.value = AudioSourceInfo(
                type = SourceType.TEST_GENERATOR,
                displayName = "Built-in Sound Demo",
                trackTitle = "Harmonic Reference Pad (48 kHz)",
                artistName = "CYMRA Live DSP Synth",
                isPlaying = true,
                supportLevel = ProcessingSupportLevel.FULL_NATIVE_DSP,
                explanation = "Live stereo chord progression flowing directly through CYMRA's real-time DSP engine.",
                officialApiNotes = "AudioTrack PCM Float 48 kHz -> CYMRA DSP."
            )
            _playbackState.value = _playbackState.value.copy(
                isDemoPlaying = true,
                isPlaying = true,
                currentTrack = TrackItem(
                    id = "fable_demo_pad",
                    uriString = "",
                    title = "Harmonic Reference Pad",
                    artist = "CYMRA Live DSP Synth",
                    durationMs = 0L
                )
            )
        }
    }

    fun playImportedUri(uri: Uri, displayName: String? = null) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val title = displayName?.substringBeforeLast('.')?.ifBlank { "Imported Audio" } ?: "Imported Audio"
        val item = TrackItem(
            id = uri.toString(),
            uriString = uri.toString(),
            title = title,
            artist = "Local File",
            durationMs = 0L,
            isImported = true
        )
        val updated = (listOf(item) + _playbackState.value.playlist.filterNot { it.id == item.id })
        _playbackState.value = _playbackState.value.copy(playlist = updated)
        playTrack(item)
    }

    fun playTrack(track: TrackItem) {
        if (synthPlayer.isPlaying) {
            synthPlayer.stop()
        }
        val player = ensurePlayer()
        val mediaItem = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(track.uriString))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .build()
            )
            .build()

        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()
        dspProcessor.applyPreset(lastPreset, lastIntensity, lastBypass, lastTransitionMs, immediate = true)

        _activeSource.value = AudioSourceInfo(
            type = if (track.isImported) SourceType.IMPORTED_AUDIO else SourceType.LOCAL_FILE,
            displayName = "CYMRA Local Player",
            trackTitle = track.title,
            artistName = track.artist,
            isPlaying = true,
            supportLevel = ProcessingSupportLevel.FULL_NATIVE_DSP,
            explanation = "Playing directly through CYMRA's full real-time DSP engine.",
            officialApiNotes = "Media3 ExoPlayer -> FableDspAudioProcessor."
        )
        _playbackState.value = _playbackState.value.copy(
            isDemoPlaying = false,
            isPlaying = true,
            currentTrack = track
        )
    }

    fun togglePlayPause() {
        if (synthPlayer.isPlaying) {
            toggleDemoSynth()
            return
        }
        val player = exoPlayer
        if (player != null && player.mediaItemCount > 0) {
            if (player.isPlaying) player.pause() else player.play()
        } else {
            toggleDemoSynth()
        }
    }

    fun seekTo(positionMs: Long) {
        if (!synthPlayer.isPlaying) {
            exoPlayer?.seekTo(positionMs.coerceAtLeast(0L))
        }
    }

    fun refreshPosition() {
        val player = exoPlayer ?: return
        if (!synthPlayer.isPlaying) {
            _playbackState.value = _playbackState.value.copy(
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.coerceAtLeast(0L),
                isPlaying = player.isPlaying
            )
        }
    }

    fun snapshotVisualizer(): VisualizerSnapshot {
        return if (synthPlayer.isPlaying) {
            synthPlayer.snapshotVisualizer()
        } else {
            dspProcessor.snapshotVisualizer()
        }
    }

    fun scanLocalLibrary(): List<TrackItem> {
        val items = mutableListOf<TrackItem>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                while (cursor.moveToNext() && items.size < 200) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    items.add(
                        TrackItem(
                            id = uri.toString(),
                            uriString = uri.toString(),
                            title = cursor.getString(titleCol) ?: "Unknown Track",
                            artist = cursor.getString(artistCol)?.takeUnless { it == "<unknown>" } ?: "Unknown Artist",
                            durationMs = cursor.getLong(durCol)
                        )
                    )
                }
            }
        }
        _playbackState.value = _playbackState.value.copy(playlist = items)
        return items
    }

    private fun registerDeviceCallback() {
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = notifyDeviceChange()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = notifyDeviceChange()
        }
        deviceCallback = cb
        audioManager.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
    }

    private fun notifyDeviceChange() {
        val info = compatibilityManager.detectDeviceAudioInfo()
        _deviceInfo.value = info
        onOutputDeviceChanged?.invoke(info)
    }

    fun release() {
        deviceCallback?.let { audioManager.unregisterAudioDeviceCallback(it) }
        synthPlayer.release()
        exoPlayer?.release()
        exoPlayer = null
        dspProcessor.releaseNative()
    }
}
