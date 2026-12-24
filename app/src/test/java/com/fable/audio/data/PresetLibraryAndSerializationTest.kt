package com.fable.audio.data

import com.fable.audio.audio.transitions.PresetInterpolator
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.data.serialization.PresetJsonCodec
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.PresetCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetLibraryAndSerializationTest {

    @Test
    fun `built in library ships at least 15 unique validated presets across all 4 categories`() {
        val all = BuiltInPresets.ALL
        assertTrue("Expected >= 15 presets, got ${all.size}", all.size >= 15)
        assertEquals("Preset IDs must be unique", all.size, all.map { it.id }.toSet().size)

        listOf(
            PresetCategory.CINEMATIC,
            PresetCategory.LO_FI,
            PresetCategory.MUSIC_ENHANCEMENT,
            PresetCategory.EXPERIMENTAL
        ).forEach { cat ->
            assertTrue("Category $cat must have presets", all.any { it.category == cat })
        }

        all.forEach { preset ->
            assertEquals("Preset ${preset.id} must have 10 EQ bands", 10, preset.equalizer.bands.size)
            assertTrue("Intensity bounded", preset.defaultIntensity in 0f..1f)
            assertTrue("Preamp bounded", preset.preampDb in -12f..12f)
        }
    }

    @Test
    fun `preset json encode and decode round trip preserves parameters`() {
        val original = BuiltInPresets.findById("animated_epic")
        val json = PresetJsonCodec.encodePreset(original)
        val decoded = PresetJsonCodec.decodePresets(json).getOrThrow().single()
        assertEquals(original.id, decoded.id)
        assertEquals(original.name, decoded.name)
        assertEquals(original.stereo.width, decoded.stereo.width, 0.001f)
        assertEquals(original.equalizer.bands.size, decoded.equalizer.bands.size)
    }

    @Test
    fun `bundle export and import rejects unsupported schema versions`() {
        val bundleJson = PresetJsonCodec.encodeBundle(BuiltInPresets.ALL.take(3))
        val parsed = PresetJsonCodec.decodePresets(bundleJson).getOrThrow()
        assertEquals(3, parsed.size)

        val badJson = """{"schemaVersion":99,"id":"bad","name":"Bad","category":"CUSTOM","description":"Bad"}"""
        assertTrue(PresetJsonCodec.decodePresets(badJson).isFailure)
    }

    @Test
    fun `validation clamps out of range parameters safely`() {
        val unsafe = BuiltInPresets.findById("warm_lofi").copy(
            preampDb = 99f,
            outputGainDb = 50f,
            defaultIntensity = 5f,
            equalizer = BuiltInPresets.findById("warm_lofi").equalizer.copy(
                bands = AudioPreset.defaultEqBands(List(10) { 40f })
            )
        ).validated()

        assertEquals(12f, unsafe.preampDb, 0.001f)
        assertEquals(6f, unsafe.outputGainDb, 0.001f)
        assertEquals(1f, unsafe.defaultIntensity, 0.001f)
        assertTrue(unsafe.equalizer.bands.all { it.gainDb <= 12f })
    }

    @Test
    fun `preset morph interpolates smoothly between endpoints`() {
        val lofi = BuiltInPresets.findById("warm_lofi")
        val epic = BuiltInPresets.findById("animated_epic")

        val at0 = PresetInterpolator.morph(lofi, epic, 0f)
        val at50 = PresetInterpolator.morph(lofi, epic, 0.5f)
        val at100 = PresetInterpolator.morph(lofi, epic, 1f)

        assertEquals(lofi.id, at0.id)
        assertEquals(epic.id, at100.id)
        assertTrue(at50.stereo.width > lofi.stereo.width && at50.stereo.width < epic.stereo.width)
    }
}
