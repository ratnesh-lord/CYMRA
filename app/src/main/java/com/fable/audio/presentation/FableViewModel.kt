package com.fable.audio.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fable.audio.audio.player.FableAudioController
import com.fable.audio.audio.player.PlaybackUiState
import com.fable.audio.audio.sources.AudioSourceCompatibilityManager
import com.fable.audio.audio.sources.ExternalPlaybackState
import com.fable.audio.audio.sources.FableMediaListenerService
import com.fable.audio.audio.transitions.PresetInterpolator
import com.fable.audio.data.local.PreferencesStore
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.data.repositories.PresetRepository
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.AudioQualityMode
import com.fable.audio.domain.models.AudioSourceInfo
import com.fable.audio.domain.models.DeviceAudioInfo
import com.fable.audio.domain.models.LatencyMode
import com.fable.audio.domain.models.TrackItem
import com.fable.audio.domain.models.UserPreferences
import com.fable.audio.domain.models.VisualizerMode
import com.fable.audio.domain.models.VisualizerSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FableViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val presetRepository: PresetRepository,
    private val preferencesStore: PreferencesStore,
    private val audioController: FableAudioController,
    private val compatibilityManager: AudioSourceCompatibilityManager
) : ViewModel() {

    val allPresets: StateFlow<List<AudioPreset>> = presetRepository.observeAllPresets()
        .stateIn(viewModelScope, SharingStarted.Eagerly, BuiltInPresets.ALL)

    val favoritePresets: StateFlow<List<AudioPreset>> = presetRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentPresets: StateFlow<List<AudioPreset>> = presetRepository.observeRecent()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val preferences: StateFlow<UserPreferences> = preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val playbackState: StateFlow<PlaybackUiState> = audioController.playbackState
    val deviceInfo: StateFlow<DeviceAudioInfo> = audioController.deviceInfo
    val activeSource: StateFlow<AudioSourceInfo> = audioController.activeSource
    val externalPlayback: StateFlow<ExternalPlaybackState?> = FableMediaListenerService.externalPlayback

    private val _activePreset = MutableStateFlow(BuiltInPresets.findById("animated_epic"))
    val activePreset: StateFlow<AudioPreset> = _activePreset.asStateFlow()

    private val _intensity = MutableStateFlow(0.80f)
    val intensity: StateFlow<Float> = _intensity.asStateFlow()

    private val _bypassCompare = MutableStateFlow(false)
    val bypassCompare: StateFlow<Boolean> = _bypassCompare.asStateFlow()

    private val _visualizer = MutableStateFlow(VisualizerSnapshot())
    val visualizer: StateFlow<VisualizerSnapshot> = _visualizer.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Preset morphing state (A -> B in DJ / Simple Studio mode)
    private val _morphPresetAId = MutableStateFlow("warm_lofi")
    val morphPresetAId: StateFlow<String> = _morphPresetAId.asStateFlow()

    private val _morphPresetBId = MutableStateFlow("animated_epic")
    val morphPresetBId: StateFlow<String> = _morphPresetBId.asStateFlow()

    private val _morphBlend = MutableStateFlow(0f)
    val morphBlend: StateFlow<Float> = _morphBlend.asStateFlow()

    val compatibilityMatrix: List<AudioSourceInfo> = compatibilityManager.getCompatibilityMatrix()

    init {
        viewModelScope.launch {
            presetRepository.seedBuiltInsIfNeeded()
            val prefs = preferencesStore.preferencesFlow.first()
            val initialPreset = presetRepository.getPreset(prefs.lastPresetId)
                ?: BuiltInPresets.findById(prefs.defaultPresetId)
            _activePreset.value = initialPreset
            _intensity.value = prefs.globalIntensity
            _bypassCompare.value = !prefs.processingEnabled
            audioController.applyPreset(
                preset = initialPreset,
                intensity = prefs.globalIntensity,
                bypass = !prefs.processingEnabled,
                transitionMs = prefs.transitionDurationMs,
                immediate = true
            )
        }

        audioController.onOutputDeviceChanged = { info ->
            viewModelScope.launch {
                val mappedId = preferences.value.devicePresetMap[info.outputDeviceType.name]
                if (!mappedId.isNullOrBlank()) {
                    presetRepository.getPreset(mappedId)?.let { activatePreset(it) }
                }
            }
        }

        // Poll real FFT snapshots + playback position at 30–50 FPS (battery-aware)
        viewModelScope.launch {
            while (isActive) {
                val prefs = preferences.value
                val intervalMs = when {
                    prefs.reducedMotion -> 200L
                    prefs.qualityMode == AudioQualityMode.BATTERY_EFFICIENT -> 50L
                    else -> 28L
                }
                audioController.refreshPosition()
                _visualizer.value = audioController.snapshotVisualizer()
                delay(intervalMs)
            }
        }
    }

    fun activatePreset(preset: AudioPreset, customIntensity: Float? = null) {
        val nextInten = (customIntensity ?: preset.defaultIntensity).coerceIn(0f, 1f)
        _activePreset.value = preset
        _intensity.value = nextInten
        _bypassCompare.value = false
        pushToEngine(preset, nextInten, bypass = false)

        viewModelScope.launch {
            preferencesStore.setLastPreset(preset.id)
            preferencesStore.setGlobalIntensity(nextInten)
            preferencesStore.setProcessingEnabled(true)
            presetRepository.recordActivation(preset, nextInten, deviceInfo.value.outputDeviceName)
        }
    }

    fun setIntensity(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _intensity.value = clamped
        pushToEngine(_activePreset.value, clamped, _bypassCompare.value)
        viewModelScope.launch { preferencesStore.setGlobalIntensity(clamped) }
    }

    fun toggleBypassCompare() {
        val nextBypass = !_bypassCompare.value
        _bypassCompare.value = nextBypass
        pushToEngine(_activePreset.value, _intensity.value, nextBypass)
        viewModelScope.launch { preferencesStore.setProcessingEnabled(!nextBypass) }
    }

    fun updateLivePreset(updated: AudioPreset) {
        val safe = updated.validated()
        _activePreset.value = safe
        pushToEngine(safe, _intensity.value, _bypassCompare.value)
    }

    fun setMorphPresets(aId: String, bId: String) {
        _morphPresetAId.value = aId
        _morphPresetBId.value = bId
        applyMorph(_morphBlend.value)
    }

    fun applyMorph(t: Float) {
        val clamped = t.coerceIn(0f, 1f)
        _morphBlend.value = clamped
        val presetA = allPresets.value.firstOrNull { it.id == _morphPresetAId.value } ?: BuiltInPresets.findById("warm_lofi")
        val presetB = allPresets.value.firstOrNull { it.id == _morphPresetBId.value } ?: BuiltInPresets.findById("animated_epic")
        val morphed = PresetInterpolator.morph(presetA, presetB, clamped)
        _activePreset.value = morphed
        _bypassCompare.value = false
        pushToEngine(morphed, _intensity.value, bypass = false)
    }

    fun toggleFavorite(presetId: String) {
        viewModelScope.launch {
            presetRepository.toggleFavorite(presetId)
            if (_activePreset.value.id == presetId) {
                _activePreset.value = _activePreset.value.copy(isFavorite = !_activePreset.value.isFavorite)
            }
        }
    }

    fun saveCustomPreset(preset: AudioPreset, activate: Boolean = true) {
        viewModelScope.launch {
            val saved = presetRepository.saveCustomPreset(preset)
            _statusMessage.value = "Saved \"${saved.name}\""
            if (activate) activatePreset(saved, saved.defaultIntensity)
        }
    }

    fun duplicatePreset(source: AudioPreset) {
        viewModelScope.launch {
            val copy = presetRepository.duplicatePreset(source)
            _statusMessage.value = "Duplicated as \"${copy.name}\""
        }
    }

    fun deleteCustomPreset(presetId: String) {
        viewModelScope.launch {
            presetRepository.deleteCustomPreset(presetId)
            if (_activePreset.value.id == presetId) {
                activatePreset(BuiltInPresets.findById("animated_epic"))
            }
            _statusMessage.value = "Custom preset deleted"
        }
    }

    fun toggleDemoSynth() = audioController.toggleDemoSynth()
    fun togglePlayPause() = audioController.togglePlayPause()
    fun playImportedUri(uri: Uri, name: String?) = audioController.playImportedUri(uri, name)
    fun playTrack(track: TrackItem) = audioController.playTrack(track)
    fun seekTo(ms: Long) = audioController.seekTo(ms)

    fun scanDeviceMusic() {
        viewModelScope.launch {
            val found = audioController.scanLocalLibrary()
            _statusMessage.value = if (found.isEmpty()) "No local music files found. Try Import File or Sound Demo."
            else "Found ${found.size} audio tracks on device"
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferencesStore.setOnboardingCompleted() }
    }

    fun setVisualizerMode(mode: VisualizerMode) {
        viewModelScope.launch { preferencesStore.setVisualizerMode(mode) }
    }

    fun setTransitionMs(ms: Float) {
        viewModelScope.launch { preferencesStore.setTransitionDuration(ms) }
    }

    fun setQualityMode(mode: AudioQualityMode) {
        viewModelScope.launch { preferencesStore.setQualityMode(mode) }
    }

    fun setLatencyMode(mode: LatencyMode) {
        viewModelScope.launch { preferencesStore.setLatencyMode(mode) }
    }

    fun setDefaultPreset(id: String) {
        viewModelScope.launch { preferencesStore.setDefaultPreset(id) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setReducedMotion(enabled) }
    }

    fun setDevicePresetMapping(deviceKey: String, presetId: String) {
        viewModelScope.launch {
            preferencesStore.setDevicePresetMapping(deviceKey, presetId)
            _statusMessage.value = "Saved device profile"
        }
    }

    fun buildExportJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(presetRepository.exportCustomPresetsJson(allPresets.value))
        }
    }

    fun importPresetsJson(rawJson: String) {
        viewModelScope.launch {
            presetRepository.importPresetsJson(rawJson)
                .onSuccess { list -> _statusMessage.value = "Imported ${list.size} preset(s)" }
                .onFailure { err -> _statusMessage.value = "Import failed: ${err.message}" }
        }
    }

    fun refreshExternalPlayback() {
        FableMediaListenerService.refreshActiveSessions(context)
    }

    fun evaluateExternalSource(ext: ExternalPlaybackState): AudioSourceInfo {
        return compatibilityManager.evaluateExternalPackage(ext.packageName, ext.title, ext.artist, ext.isPlaying)
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun pushToEngine(preset: AudioPreset, intensity: Float, bypass: Boolean) {
        audioController.applyPreset(
            preset = preset,
            intensity = intensity,
            bypass = bypass,
            transitionMs = preferences.value.transitionDurationMs
        )
    }

    override fun onCleared() {
        super.onCleared()
        audioController.release()
    }
}
