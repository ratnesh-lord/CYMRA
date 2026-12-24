package com.fable.audio.data.presets

import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.CompressorConfig
import com.fable.audio.domain.models.EqBand
import com.fable.audio.domain.models.EqualizerConfig
import com.fable.audio.domain.models.FilterType
import com.fable.audio.domain.models.LimiterConfig
import com.fable.audio.domain.models.PresetCategory
import com.fable.audio.domain.models.ReverbConfig
import com.fable.audio.domain.models.ReverbMode
import com.fable.audio.domain.models.SaturationConfig
import com.fable.audio.domain.models.SaturationMode
import com.fable.audio.domain.models.StereoConfig
import com.fable.audio.domain.models.ToneFilterConfig
import com.fable.audio.domain.models.VinylConfig

object BuiltInPresets {

    private fun bands(
        f31: Float = 0f, f62: Float = 0f, f125: Float = 0f, f250: Float = 0f, f500: Float = 0f,
        f1k: Float = 0f, f2k: Float = 0f, f4k: Float = 0f, f8k: Float = 0f, f16k: Float = 0f,
        qMid: Float = 1.0f,
        lowFreq: Float = 31f,
        highFreq: Float = 16000f
    ): EqualizerConfig = EqualizerConfig(
        enabled = true,
        bands = listOf(
            EqBand(lowFreq, f31, 0.707f, FilterType.LOW_SHELF),
            EqBand(62f, f62, 0.85f, FilterType.PEAKING),
            EqBand(125f, f125, 0.9f, FilterType.PEAKING),
            EqBand(250f, f250, qMid, FilterType.PEAKING),
            EqBand(500f, f500, qMid, FilterType.PEAKING),
            EqBand(1000f, f1k, qMid, FilterType.PEAKING),
            EqBand(2000f, f2k, 0.95f, FilterType.PEAKING),
            EqBand(4000f, f4k, 0.9f, FilterType.PEAKING),
            EqBand(8000f, f8k, 0.85f, FilterType.PEAKING),
            EqBand(highFreq, f16k, 0.707f, FilterType.HIGH_SHELF)
        )
    )

    val ALL: List<AudioPreset> = listOf(
        // ==================== CATEGORY A: CINEMATIC ====================
        AudioPreset(
            id = "animated_epic",
            name = "Animated Epic",
            category = PresetCategory.CINEMATIC,
            description = "Wide, clear, animated-movie-inspired sound with articulate vocals, punchy bass, and crisp detail.",
            soundCharacter = listOf("Wide", "Articulate", "Punchy"),
            recommendedFor = "Anime soundtracks, trailers, pop-orchestral",
            accentHex = 0xFF06B6D4,
            secondaryAccentHex = 0xFF8B5CF6,
            defaultIntensity = 0.80f,
            preampDb = -1.5f,
            equalizer = EqualizerConfig(
                enabled = true,
                bands = listOf(
                    EqBand(90f, 2.5f, 0.75f, FilterType.LOW_SHELF),
                    EqBand(62f, 1.0f, 0.85f, FilterType.PEAKING),
                    EqBand(125f, 0.5f, 0.9f, FilterType.PEAKING),
                    EqBand(250f, -1.0f, 1.0f, FilterType.PEAKING),
                    EqBand(500f, 0.0f, 1.0f, FilterType.PEAKING),
                    EqBand(1000f, 0.0f, 1.0f, FilterType.PEAKING),
                    EqBand(3000f, 2.0f, 0.9f, FilterType.PEAKING),
                    EqBand(5000f, 1.0f, 0.9f, FilterType.PEAKING),
                    EqBand(8000f, 1.5f, 0.8f, FilterType.PEAKING),
                    EqBand(10000f, 2.0f, 0.707f, FilterType.HIGH_SHELF)
                )
            ),
            stereo = StereoConfig(enabled = true, width = 1.12f, monoCompatBass = true),
            compression = CompressorConfig(enabled = true, thresholdDb = -18f, ratio = 1.6f, attackMs = 20f, releaseMs = 150f, makeupGainDb = 0.5f),
            reverb = ReverbConfig(enabled = false, mode = ReverbMode.HALL, size = 0.3f, damping = 0.55f, mix = 0.0f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "animated_epic_battle",
            name = "Animated Epic: Battle",
            category = PresetCategory.CINEMATIC,
            description = "High-impact orchestral action profile with tighter low-end slam and aggressive brass clarity.",
            soundCharacter = listOf("Impactful", "Energetic", "Crisp"),
            recommendedFor = "Battle themes, electronic-orchestral, gaming",
            accentHex = 0xFFEF4444,
            secondaryAccentHex = 0xFF3B82F6,
            defaultIntensity = 0.85f,
            preampDb = -2.5f,
            equalizer = bands(f31 = 2.5f, f62 = 3.5f, f125 = 1.5f, f250 = -1.5f, f500 = -0.5f, f1k = 0.5f, f2k = 2.0f, f4k = 2.5f, f8k = 2.0f, f16k = 1.5f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.SOFT_CLIP, drive = 0.2f, warmth = 0.1f, mix = 0.15f),
            stereo = StereoConfig(enabled = true, width = 1.22f, monoCompatBass = true),
            compression = CompressorConfig(enabled = true, thresholdDb = -16f, ratio = 2.4f, attackMs = 12f, releaseMs = 120f, makeupGainDb = 1.0f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "animated_epic_emotional",
            name = "Animated Epic: Emotional",
            category = PresetCategory.CINEMATIC,
            description = "Intimate piano, luminous strings, and airy vocals with a delicate touch of hall depth.",
            soundCharacter = listOf("Warm", "Lush", "Vocal-first"),
            recommendedFor = "Piano ballads, emotional scores, acoustic vocals",
            accentHex = 0xFF38BDF8,
            secondaryAccentHex = 0xFFA855F7,
            defaultIntensity = 0.78f,
            preampDb = -1.0f,
            equalizer = bands(f31 = 1.0f, f62 = 1.0f, f125 = 0.5f, f250 = 0.5f, f500 = 0.0f, f1k = 1.0f, f2k = 1.8f, f4k = 1.2f, f8k = 1.5f, f16k = 2.0f),
            stereo = StereoConfig(enabled = true, width = 1.18f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.HALL, size = 0.55f, damping = 0.45f, mix = 0.14f),
            compression = CompressorConfig(enabled = true, thresholdDb = -20f, ratio = 1.4f, attackMs = 28f, releaseMs = 220f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "epic_orchestra",
            name = "Epic Orchestra",
            category = PresetCategory.CINEMATIC,
            description = "Full-bodied cellos, detailed strings, natural dynamics, and a spacious concert-hall stage.",
            soundCharacter = listOf("Spacious", "Dynamic", "Rich"),
            recommendedFor = "Film scores, symphonies, classical",
            accentHex = 0xFF0EA5E9,
            secondaryAccentHex = 0xFF6366F1,
            defaultIntensity = 0.85f,
            preampDb = -1.5f,
            equalizer = bands(f31 = 2.0f, f62 = 2.2f, f125 = 1.0f, f250 = -0.5f, f500 = 0.5f, f1k = 0.5f, f2k = 1.5f, f4k = 2.0f, f8k = 2.2f, f16k = 1.5f),
            stereo = StereoConfig(enabled = true, width = 1.28f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.HALL, size = 0.65f, damping = 0.5f, mix = 0.16f),
            compression = CompressorConfig(enabled = true, thresholdDb = -22f, ratio = 1.4f, attackMs = 35f, releaseMs = 250f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "heroic_atmosphere",
            name = "Heroic Atmosphere",
            category = PresetCategory.CINEMATIC,
            description = "Warm low mids, crisp percussion transients, and commanding theatrical presence.",
            soundCharacter = listOf("Bold", "Warm", "Theatrical"),
            recommendedFor = "Movie trailers, synthwave scores, rock anthems",
            accentHex = 0xFF2563EB,
            secondaryAccentHex = 0xFF06B6D4,
            defaultIntensity = 0.82f,
            preampDb = -1.5f,
            equalizer = bands(f31 = 1.5f, f62 = 2.5f, f125 = 2.0f, f250 = 1.0f, f500 = -0.5f, f1k = 0.5f, f2k = 2.0f, f4k = 2.2f, f8k = 1.0f, f16k = 1.0f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TUBE, drive = 0.18f, warmth = 0.25f, mix = 0.18f),
            stereo = StereoConfig(enabled = true, width = 1.2f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.PLATE, size = 0.45f, damping = 0.4f, mix = 0.10f),
            compression = CompressorConfig(enabled = true, thresholdDb = -17f, ratio = 2.0f, attackMs = 15f, releaseMs = 160f, makeupGainDb = 0.5f),
            isBuiltIn = true
        ),

        // ==================== CATEGORY B: LO-FI ====================
        AudioPreset(
            id = "warm_lofi",
            name = "Warm Lo-Fi",
            category = PresetCategory.LO_FI,
            description = "Softened treble, rounded bass, cozy mids, and gentle tape warmth for relaxed listening.",
            soundCharacter = listOf("Warm", "Soft", "Analog"),
            recommendedFor = "Lo-fi beats, study playlists, chillhop",
            accentHex = 0xFFF59E0B,
            secondaryAccentHex = 0xFF9333EA,
            defaultIntensity = 0.85f,
            preampDb = -1.0f,
            equalizer = EqualizerConfig(
                enabled = true,
                bands = listOf(
                    EqBand(120f, 2.0f, 0.7f, FilterType.LOW_SHELF),
                    EqBand(62f, 1.5f, 0.85f, FilterType.PEAKING),
                    EqBand(125f, 1.2f, 0.9f, FilterType.PEAKING),
                    EqBand(250f, 0.8f, 1.0f, FilterType.PEAKING),
                    EqBand(500f, 1.0f, 1.0f, FilterType.PEAKING),
                    EqBand(1000f, 0.0f, 1.0f, FilterType.PEAKING),
                    EqBand(2000f, -1.0f, 0.9f, FilterType.PEAKING),
                    EqBand(4000f, -2.0f, 0.9f, FilterType.PEAKING),
                    EqBand(8000f, -3.5f, 0.8f, FilterType.PEAKING),
                    EqBand(9000f, -4.0f, 0.707f, FilterType.HIGH_SHELF)
                )
            ),
            filters = ToneFilterConfig(lowPassEnabled = true, lowPassHz = 11500f, lowPassQ = 0.707f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TAPE, drive = 0.28f, warmth = 0.45f, mix = 0.28f),
            stereo = StereoConfig(enabled = true, width = 0.94f, monoCompatBass = true),
            compression = CompressorConfig(enabled = true, thresholdDb = -20f, ratio = 2.0f, attackMs = 25f, releaseMs = 220f, makeupGainDb = 0.5f),
            vinyl = VinylConfig(enabled = false, noiseLevel = 0.22f, crackleAmount = 0.18f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "vinyl_dreams",
            name = "Vinyl Dreams",
            category = PresetCategory.LO_FI,
            description = "Vintage turntable glow with rolled-off highs, tube richness, and delicate vinyl surface crackle.",
            soundCharacter = listOf("Nostalgic", "Vinyl", "Cozy"),
            recommendedFor = "Jazz, soul, vintage records, indie",
            accentHex = 0xFFD97706,
            secondaryAccentHex = 0xFFF43F5E,
            defaultIntensity = 0.80f,
            preampDb = -1.0f,
            equalizer = bands(f31 = -0.5f, f62 = 2.0f, f125 = 2.0f, f250 = 1.5f, f500 = 1.0f, f1k = 0.5f, f2k = -0.5f, f4k = -2.5f, f8k = -4.5f, f16k = -6.0f),
            filters = ToneFilterConfig(highPassEnabled = true, highPassHz = 38f, lowPassEnabled = true, lowPassHz = 9800f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TUBE, drive = 0.35f, warmth = 0.55f, mix = 0.32f),
            stereo = StereoConfig(enabled = true, width = 0.86f, monoCompatBass = true),
            vinyl = VinylConfig(enabled = true, noiseLevel = 0.35f, crackleAmount = 0.42f),
            compression = CompressorConfig(enabled = true, thresholdDb = -22f, ratio = 2.2f, attackMs = 30f, releaseMs = 260f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "rainy_afternoon",
            name = "Rainy Afternoon",
            category = PresetCategory.LO_FI,
            description = "Gentle mellow highs, soft enveloping room ambience, and relaxed dynamics for calm focus.",
            soundCharacter = listOf("Calm", "Mellow", "Ambient"),
            recommendedFor = "Reading, ambient piano, late-night study",
            accentHex = 0xFFFBBF24,
            secondaryAccentHex = 0xFF60A5FA,
            defaultIntensity = 0.75f,
            preampDb = -1.0f,
            equalizer = bands(f31 = 1.5f, f62 = 2.0f, f125 = 1.0f, f250 = 0.5f, f500 = 0.8f, f1k = 0.0f, f2k = -1.2f, f4k = -2.5f, f8k = -3.8f, f16k = -4.5f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TAPE, drive = 0.18f, warmth = 0.5f, mix = 0.22f),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.ROOM, size = 0.5f, damping = 0.7f, mix = 0.18f),
            compression = CompressorConfig(enabled = true, thresholdDb = -21f, ratio = 1.8f, attackMs = 30f, releaseMs = 280f),
            vinyl = VinylConfig(enabled = true, noiseLevel = 0.18f, crackleAmount = 0.10f),
            isBuiltIn = true
        ),

        // ==================== CATEGORY C: MUSIC ENHANCEMENT ====================
        AudioPreset(
            id = "vocal_clarity",
            name = "Vocal Clarity",
            category = PresetCategory.MUSIC_ENHANCEMENT,
            description = "Cuts low-mid muddiness and lifts midrange intelligibility while taming harsh sibilance.",
            soundCharacter = listOf("Clear", "Focused", "Intimate"),
            recommendedFor = "Podcasts, pop vocals, R&B, ballads",
            accentHex = 0xFF10B981,
            secondaryAccentHex = 0xFF06B6D4,
            defaultIntensity = 0.80f,
            preampDb = -1.0f,
            equalizer = bands(f31 = -1.5f, f62 = -1.0f, f125 = -0.5f, f250 = -2.0f, f500 = 0.5f, f1k = 2.0f, f2k = 3.0f, f4k = 2.0f, f8k = -0.5f, f16k = 1.0f),
            filters = ToneFilterConfig(highPassEnabled = true, highPassHz = 45f),
            stereo = StereoConfig(enabled = true, width = 0.96f, midGainDb = 1.0f, monoCompatBass = true),
            compression = CompressorConfig(enabled = true, thresholdDb = -18f, ratio = 2.0f, attackMs = 15f, releaseMs = 140f, makeupGainDb = 0.8f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "deep_bass",
            name = "Deep Bass",
            category = PresetCategory.MUSIC_ENHANCEMENT,
            description = "Sub-bass extension and punchy kick definition with clean low-mids and zero muddy boom.",
            soundCharacter = listOf("Deep", "Punchy", "Clean"),
            recommendedFor = "Hip-hop, EDM, trap, bass music",
            accentHex = 0xFF059669,
            secondaryAccentHex = 0xFF8B5CF6,
            defaultIntensity = 0.80f,
            preampDb = -3.0f,
            equalizer = bands(f31 = 4.5f, f62 = 5.0f, f125 = 2.5f, f250 = -1.5f, f500 = -0.5f, f1k = 0.0f, f2k = 0.5f, f4k = 1.0f, f8k = 1.5f, f16k = 1.0f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TAPE, drive = 0.16f, warmth = 0.2f, mix = 0.14f),
            stereo = StereoConfig(enabled = true, width = 1.08f, monoCompatBass = true),
            compression = CompressorConfig(enabled = true, thresholdDb = -16f, ratio = 2.2f, attackMs = 18f, releaseMs = 130f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "acoustic_warmth",
            name = "Acoustic Warmth",
            category = PresetCategory.MUSIC_ENHANCEMENT,
            description = "Natural woody resonance for guitars, strings, and pianos with gentle studio air.",
            soundCharacter = listOf("Natural", "Woody", "Open"),
            recommendedFor = "Acoustic guitar, folk, singer-songwriter",
            accentHex = 0xFF34D399,
            secondaryAccentHex = 0xFFF59E0B,
            defaultIntensity = 0.78f,
            preampDb = -1.0f,
            equalizer = bands(f31 = 0.5f, f62 = 1.0f, f125 = 1.5f, f250 = 1.0f, f500 = 0.0f, f1k = 0.5f, f2k = 1.2f, f4k = 1.8f, f8k = 1.5f, f16k = 1.8f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TUBE, drive = 0.12f, warmth = 0.25f, mix = 0.12f),
            stereo = StereoConfig(enabled = true, width = 1.1f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.ROOM, size = 0.35f, damping = 0.55f, mix = 0.08f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "studio_reference",
            name = "Studio Reference",
            category = PresetCategory.MUSIC_ENHANCEMENT,
            description = "Transparent, near-flat calibration curve with safety limiting for faithful critical listening.",
            soundCharacter = listOf("Neutral", "Accurate", "Flat"),
            recommendedFor = "Mixing checks, lossless FLAC, reference listening",
            accentHex = 0xFF64748B,
            secondaryAccentHex = 0xFF10B981,
            defaultIntensity = 1.0f,
            preampDb = 0.0f,
            equalizer = bands(),
            stereo = StereoConfig(enabled = true, width = 1.0f, monoCompatBass = false),
            limiter = LimiterConfig(enabled = true, ceilingDb = -0.3f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "live_concert",
            name = "Live Concert",
            category = PresetCategory.MUSIC_ENHANCEMENT,
            description = "Expansive stereo stage, sparkling highs, and realistic hall decay that brings music alive.",
            soundCharacter = listOf("Live", "Airy", "Expansive"),
            recommendedFor = "Live recordings, rock, pop concerts",
            accentHex = 0xFF14B8A6,
            secondaryAccentHex = 0xFF3B82F6,
            defaultIntensity = 0.80f,
            preampDb = -2.0f,
            equalizer = bands(f31 = 2.0f, f62 = 2.5f, f125 = 1.0f, f250 = -1.0f, f500 = -0.5f, f1k = 0.5f, f2k = 1.5f, f4k = 2.5f, f8k = 2.5f, f16k = 2.0f),
            stereo = StereoConfig(enabled = true, width = 1.32f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.HALL, size = 0.72f, damping = 0.42f, mix = 0.22f),
            compression = CompressorConfig(enabled = true, thresholdDb = -19f, ratio = 1.6f, attackMs = 20f, releaseMs = 180f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "balanced_listening",
            name = "Balanced Listening",
            category = PresetCategory.MUSIC_ENHANCEMENT,
            description = "Everyday musical polish tuned for Nothing Phone (2a) stereo speakers and wireless earbuds.",
            soundCharacter = listOf("Balanced", "Smooth", "Everyday"),
            recommendedFor = "Daily listening, mixed playlists",
            accentHex = 0xFF2DD4BF,
            secondaryAccentHex = 0xFF8B5CF6,
            defaultIntensity = 0.75f,
            preampDb = -1.0f,
            equalizer = bands(f31 = 1.0f, f62 = 1.5f, f125 = 0.5f, f250 = -0.5f, f500 = 0.0f, f1k = 0.3f, f2k = 1.0f, f4k = 1.2f, f8k = 1.0f, f16k = 0.8f),
            stereo = StereoConfig(enabled = true, width = 1.06f, monoCompatBass = true),
            compression = CompressorConfig(enabled = true, thresholdDb = -20f, ratio = 1.5f, attackMs = 22f, releaseMs = 170f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "night_listening",
            name = "Night Listening",
            category = PresetCategory.MUSIC_ENHANCEMENT,
            description = "Comfortable late-night dynamics with gentle volume leveling and soft high frequencies.",
            soundCharacter = listOf("Gentle", "Quiet-friendly", "Smooth"),
            recommendedFor = "Low-volume bedtime listening",
            accentHex = 0xFF4F46E5,
            secondaryAccentHex = 0xFF10B981,
            defaultIntensity = 0.82f,
            preampDb = 0.0f,
            equalizer = bands(f31 = 2.0f, f62 = 2.0f, f125 = 1.0f, f250 = 0.0f, f500 = 0.0f, f1k = 0.5f, f2k = -0.5f, f4k = -1.5f, f8k = -2.0f, f16k = -2.5f),
            compression = CompressorConfig(enabled = true, thresholdDb = -24f, ratio = 3.0f, attackMs = 10f, releaseMs = 260f, makeupGainDb = 2.0f),
            stereo = StereoConfig(enabled = true, width = 0.96f, monoCompatBass = true),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "rock_arena",
            name = "Rock Arena",
            category = PresetCategory.MUSIC_ENHANCEMENT,
            description = "Forward electric guitars, tight snare crack, and controlled bass built for rock and metal.",
            soundCharacter = listOf("Crunchy", "Driving", "Punchy"),
            recommendedFor = "Rock, alternative, metal, punk",
            accentHex = 0xFFF97316,
            secondaryAccentHex = 0xFFEF4444,
            defaultIntensity = 0.82f,
            preampDb = -2.0f,
            equalizer = bands(f31 = 1.5f, f62 = 2.5f, f125 = 1.0f, f250 = -1.5f, f500 = 0.5f, f1k = 1.5f, f2k = 2.5f, f4k = 3.0f, f8k = 2.0f, f16k = 1.0f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TUBE, drive = 0.25f, warmth = 0.2f, mix = 0.20f),
            stereo = StereoConfig(enabled = true, width = 1.15f, monoCompatBass = true),
            compression = CompressorConfig(enabled = true, thresholdDb = -16f, ratio = 2.2f, attackMs = 12f, releaseMs = 120f),
            isBuiltIn = true
        ),

        // ==================== CATEGORY D: EXPERIMENTAL ====================
        AudioPreset(
            id = "dreamscape",
            name = "Dreamscape",
            category = PresetCategory.EXPERIMENTAL,
            description = "Floating ambient wash with silky air, softened punch, and wide stereo bloom.",
            soundCharacter = listOf("Ethereal", "Wide", "Dreamy"),
            recommendedFor = "Shoegaze, dream pop, ambient",
            accentHex = 0xFF8B5CF6,
            secondaryAccentHex = 0xFFEC4899,
            defaultIntensity = 0.85f,
            preampDb = -1.5f,
            equalizer = bands(f31 = 1.0f, f62 = 1.5f, f125 = 0.0f, f250 = -1.0f, f500 = 0.0f, f1k = -0.5f, f2k = 1.0f, f4k = 2.0f, f8k = 2.5f, f16k = 3.0f),
            stereo = StereoConfig(enabled = true, width = 1.48f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.AMBIENT, size = 0.85f, damping = 0.35f, mix = 0.36f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TAPE, drive = 0.2f, warmth = 0.35f, mix = 0.18f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "underwater",
            name = "Underwater",
            category = PresetCategory.EXPERIMENTAL,
            description = "Submerged deep low-pass filter, resonant sub-bass, and liquid muffled echoes.",
            soundCharacter = listOf("Submerged", "Filtered", "Deep"),
            recommendedFor = "Creative intros, chill transitions, ambient",
            accentHex = 0xFF0284C7,
            secondaryAccentHex = 0xFF14B8A6,
            defaultIntensity = 0.85f,
            preampDb = -1.0f,
            equalizer = bands(f31 = 2.0f, f62 = 3.5f, f125 = 2.5f, f250 = 1.0f, f500 = -1.5f, f1k = -3.5f, f2k = -6.0f, f4k = -8.0f, f8k = -10.0f, f16k = -12.0f),
            filters = ToneFilterConfig(lowPassEnabled = true, lowPassHz = 880f, lowPassQ = 1.6f),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.AMBIENT, size = 0.78f, damping = 0.82f, mix = 0.30f),
            stereo = StereoConfig(enabled = true, width = 1.15f, monoCompatBass = true),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "retro_tape",
            name = "Retro Tape",
            category = PresetCategory.EXPERIMENTAL,
            description = "Characterful 1980s cassette saturation with sculpted band edges and analog grit.",
            soundCharacter = listOf("Cassette", "Saturated", "Retro"),
            recommendedFor = "Synthwave, vaporwave, indie rock",
            accentHex = 0xFFEC4899,
            secondaryAccentHex = 0xFFF59E0B,
            defaultIntensity = 0.85f,
            preampDb = -1.5f,
            equalizer = bands(f31 = -4.0f, f62 = 0.5f, f125 = 2.0f, f250 = 2.5f, f500 = 1.5f, f1k = 1.0f, f2k = 0.5f, f4k = -1.5f, f8k = -3.5f, f16k = -6.0f),
            filters = ToneFilterConfig(highPassEnabled = true, highPassHz = 65f, lowPassEnabled = true, lowPassHz = 9500f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TAPE, drive = 0.55f, warmth = 0.6f, mix = 0.45f),
            vinyl = VinylConfig(enabled = true, noiseLevel = 0.30f, crackleAmount = 0.12f),
            stereo = StereoConfig(enabled = true, width = 0.82f, monoCompatBass = true),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "midnight_drive",
            name = "Midnight Drive",
            category = PresetCategory.EXPERIMENTAL,
            description = "Neon synth depth, glossy plate reverb, wide night-highway stereo image, and velvet lows.",
            soundCharacter = listOf("Nocturnal", "Sleek", "Deep"),
            recommendedFor = "Synthwave, electronic, late drives",
            accentHex = 0xFF7C3AED,
            secondaryAccentHex = 0xFF06B6D4,
            defaultIntensity = 0.85f,
            preampDb = -2.0f,
            equalizer = bands(f31 = 3.0f, f62 = 3.5f, f125 = 1.5f, f250 = -1.0f, f500 = -0.5f, f1k = 0.0f, f2k = 1.0f, f4k = 2.0f, f8k = 2.5f, f16k = 1.5f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.TUBE, drive = 0.22f, warmth = 0.3f, mix = 0.22f),
            stereo = StereoConfig(enabled = true, width = 1.35f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.PLATE, size = 0.62f, damping = 0.48f, mix = 0.20f),
            compression = CompressorConfig(enabled = true, thresholdDb = -18f, ratio = 2.0f, attackMs = 16f, releaseMs = 150f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "cosmic_space",
            name = "Cosmic Space",
            category = PresetCategory.EXPERIMENTAL,
            description = "Vast interstellar soundstage with shimmering top air and deep ambient tail.",
            soundCharacter = listOf("Vast", "Shimmering", "Atmospheric"),
            recommendedFor = "Space ambient, sci-fi OST, meditation",
            accentHex = 0xFF6366F1,
            secondaryAccentHex = 0xFF22D3EE,
            defaultIntensity = 0.82f,
            preampDb = -2.0f,
            equalizer = bands(f31 = 2.5f, f62 = 2.0f, f125 = 0.0f, f250 = -1.5f, f500 = -0.5f, f1k = 0.5f, f2k = 1.5f, f4k = 2.5f, f8k = 3.5f, f16k = 4.0f),
            stereo = StereoConfig(enabled = true, width = 1.58f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.AMBIENT, size = 0.92f, damping = 0.25f, mix = 0.42f),
            isBuiltIn = true
        ),
        AudioPreset(
            id = "dark_cinema",
            name = "Dark Cinema",
            category = PresetCategory.EXPERIMENTAL,
            description = "Brooding sub-bass tension, ominous low-mids, recessed brightness, and gritty analog weight.",
            soundCharacter = listOf("Moody", "Heavy", "Dramatic"),
            recommendedFor = "Dark soundtracks, industrial, moody hip-hop",
            accentHex = 0xFFF43F5E,
            secondaryAccentHex = 0xFF475569,
            defaultIntensity = 0.85f,
            preampDb = -2.0f,
            equalizer = bands(f31 = 3.5f, f62 = 3.5f, f125 = 2.0f, f250 = 1.0f, f500 = 0.0f, f1k = -1.0f, f2k = -0.5f, f4k = -1.5f, f8k = -2.5f, f16k = -3.0f),
            saturation = SaturationConfig(enabled = true, mode = SaturationMode.SOFT_CLIP, drive = 0.30f, warmth = 0.45f, mix = 0.26f),
            stereo = StereoConfig(enabled = true, width = 1.18f, monoCompatBass = true),
            reverb = ReverbConfig(enabled = true, mode = ReverbMode.HALL, size = 0.7f, damping = 0.72f, mix = 0.18f),
            compression = CompressorConfig(enabled = true, thresholdDb = -16f, ratio = 2.6f, attackMs = 15f, releaseMs = 190f),
            isBuiltIn = true
        )
    )

    fun findById(id: String): AudioPreset = ALL.firstOrNull { it.id == id } ?: ALL.first()
}
