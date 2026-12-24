package com.fable.audio.domain.models

enum class SourceType {
    LOCAL_FILE,
    TEST_GENERATOR,
    IMPORTED_AUDIO,
    EXTERNAL_COMPATIBLE_SESSION,
    SPOTIFY,
    APPLE_MUSIC,
    AMAZON_MUSIC,
    YOUTUBE_MUSIC,
    OTHER_APP
}

enum class ProcessingSupportLevel(val badgeText: String) {
    FULL_NATIVE_DSP("Full CYMRA DSP"),
    SESSION_EFFECTS_ONLY("Session EQ Only"),
    DETECT_ONLY_UNSUPPORTED("Detection Only"),
    UNAVAILABLE("Unavailable")
}

data class AudioSourceInfo(
    val type: SourceType,
    val displayName: String,
    val packageName: String? = null,
    val trackTitle: String? = null,
    val artistName: String? = null,
    val isPlaying: Boolean = false,
    val supportLevel: ProcessingSupportLevel,
    val explanation: String,
    val officialApiNotes: String,
    val drmRestricted: Boolean = false,
    val fallbackRecommendation: String? = null
)

data class TrackItem(
    val id: String,
    val uriString: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val isImported: Boolean = false
)

sealed interface AudioEngineResult {
    data class Success(val message: String = "OK") : AudioEngineResult
    data class Unavailable(val reason: String) : AudioEngineResult
    data class Error(val message: String, val cause: Throwable? = null) : AudioEngineResult
}
