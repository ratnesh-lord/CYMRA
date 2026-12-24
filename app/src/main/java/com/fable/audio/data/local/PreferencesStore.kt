package com.fable.audio.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fable.audio.domain.models.AudioQualityMode
import com.fable.audio.domain.models.LatencyMode
import com.fable.audio.domain.models.UserPreferences
import com.fable.audio.domain.models.VisualizerMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.fableDataStore: DataStore<Preferences> by preferencesDataStore(name = "fable_preferences")

@Singleton
class PreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val LAST_PRESET_ID = stringPreferencesKey("last_preset_id")
        val DEFAULT_PRESET_ID = stringPreferencesKey("default_preset_id")
        val GLOBAL_INTENSITY = floatPreferencesKey("global_intensity")
        val TRANSITION_MS = floatPreferencesKey("transition_ms")
        val PROCESSING_ENABLED = booleanPreferencesKey("processing_enabled")
        val QUALITY_MODE = stringPreferencesKey("quality_mode")
        val LATENCY_MODE = stringPreferencesKey("latency_mode")
        val VISUALIZER_MODE = stringPreferencesKey("visualizer_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val DEVICE_PRESET_MAP = stringPreferencesKey("device_preset_map")
    }

    private val json = Json { ignoreUnknownKeys = true }

    val preferencesFlow: Flow<UserPreferences> = context.fableDataStore.data.map { prefs ->
        val deviceMap = prefs[Keys.DEVICE_PRESET_MAP]?.let { raw ->
            runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
        } ?: emptyMap()

        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            lastPresetId = prefs[Keys.LAST_PRESET_ID] ?: "animated_epic",
            defaultPresetId = prefs[Keys.DEFAULT_PRESET_ID] ?: "animated_epic",
            globalIntensity = prefs[Keys.GLOBAL_INTENSITY] ?: 0.80f,
            transitionDurationMs = prefs[Keys.TRANSITION_MS] ?: 250f,
            processingEnabled = prefs[Keys.PROCESSING_ENABLED] ?: true,
            qualityMode = prefs[Keys.QUALITY_MODE]?.let {
                runCatching { AudioQualityMode.valueOf(it) }.getOrNull()
            } ?: AudioQualityMode.HIGH_QUALITY,
            latencyMode = prefs[Keys.LATENCY_MODE]?.let {
                runCatching { LatencyMode.valueOf(it) }.getOrNull()
            } ?: LatencyMode.BALANCED,
            visualizerMode = prefs[Keys.VISUALIZER_MODE]?.let {
                runCatching { VisualizerMode.valueOf(it) }.getOrNull()
            } ?: VisualizerMode.SPECTRUM_BARS,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            devicePresetMap = deviceMap
        )
    }

    suspend fun setOnboardingCompleted() {
        context.fableDataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    suspend fun setLastPreset(id: String) {
        context.fableDataStore.edit { it[Keys.LAST_PRESET_ID] = id }
    }

    suspend fun setDefaultPreset(id: String) {
        context.fableDataStore.edit { it[Keys.DEFAULT_PRESET_ID] = id }
    }

    suspend fun setGlobalIntensity(intensity: Float) {
        context.fableDataStore.edit { it[Keys.GLOBAL_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun setTransitionDuration(ms: Float) {
        context.fableDataStore.edit { it[Keys.TRANSITION_MS] = ms.coerceIn(150f, 500f) }
    }

    suspend fun setProcessingEnabled(enabled: Boolean) {
        context.fableDataStore.edit { it[Keys.PROCESSING_ENABLED] = enabled }
    }

    suspend fun setQualityMode(mode: AudioQualityMode) {
        context.fableDataStore.edit { it[Keys.QUALITY_MODE] = mode.name }
    }

    suspend fun setLatencyMode(mode: LatencyMode) {
        context.fableDataStore.edit { it[Keys.LATENCY_MODE] = mode.name }
    }

    suspend fun setVisualizerMode(mode: VisualizerMode) {
        context.fableDataStore.edit { it[Keys.VISUALIZER_MODE] = mode.name }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.fableDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setDevicePresetMapping(deviceKey: String, presetId: String) {
        context.fableDataStore.edit { prefs ->
            val current = prefs[Keys.DEVICE_PRESET_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updated = current.toMutableMap().apply { put(deviceKey, presetId) }
            prefs[Keys.DEVICE_PRESET_MAP] = json.encodeToString(updated)
        }
    }
}
