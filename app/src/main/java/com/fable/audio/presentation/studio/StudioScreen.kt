package com.fable.audio.presentation.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fable.audio.core.designsystem.EqResponseCurve
import com.fable.audio.core.designsystem.FableColors
import com.fable.audio.core.designsystem.FableVisualizer
import com.fable.audio.core.designsystem.GlassCard
import com.fable.audio.core.designsystem.RotaryKnob
import com.fable.audio.core.designsystem.StatusPill
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.ReverbMode
import com.fable.audio.domain.models.SaturationMode
import com.fable.audio.domain.models.VisualizerMode
import com.fable.audio.presentation.FableViewModel
import java.util.Locale

@Composable
fun StudioScreen(
    viewModel: FableViewModel,
    onOpenCustomBuilder: (String) -> Unit
) {
    val activePreset by viewModel.activePreset.collectAsState()
    val allPresets by viewModel.allPresets.collectAsState()
    val intensity by viewModel.intensity.collectAsState()
    val bypassCompare by viewModel.bypassCompare.collectAsState()
    val visualizer by viewModel.visualizer.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val morphA by viewModel.morphPresetAId.collectAsState()
    val morphB by viewModel.morphPresetBId.collectAsState()
    val morphBlend by viewModel.morphBlend.collectAsState()

    var advancedMode by remember { mutableStateOf(false) }
    val accent = Color(activePreset.accentHex)
    val secondary = Color(activePreset.secondaryAccentHex)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FableColors.Background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Audio Studio", style = MaterialTheme.typography.displaySmall)
                    Text(activePreset.name, style = MaterialTheme.typography.bodySmall.copy(color = accent))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        viewModel.updateLivePreset(activePreset.copy(equalizer = activePreset.equalizer.copy(bands = AudioPreset.defaultEqBands())))
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset EQ", tint = FableColors.TextSecondary)
                    }
                    IconButton(onClick = { onOpenCustomBuilder(activePreset.id) }) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save Custom Preset", tint = accent)
                    }
                }
            }
        }

        // Simple vs Advanced Toggle Pill
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(FableColors.Surface)
                    .border(1.dp, FableColors.Border, RoundedCornerShape(16.dp))
                    .padding(4.dp)
            ) {
                listOf(false to "Simple / DJ Knobs", true to "Pro 10-Band EQ").forEach { (isAdv, title) ->
                    val selected = advancedMode == isAdv
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { advancedMode = isAdv }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (selected) accent else FableColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        // Live FFT Visualizer + Mode Selector
        item {
            FableVisualizer(
                snapshot = visualizer,
                mode = prefs.visualizerMode,
                accent = accent,
                secondaryAccent = secondary,
                reducedMotion = prefs.reducedMotion,
                height = 126.dp
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VisualizerMode.entries) { mode ->
                    FilterChip(
                        selected = prefs.visualizerMode == mode,
                        onClick = { viewModel.setVisualizerMode(mode) },
                        label = { Text(mode.label, fontSize = 11.sp) }
                    )
                }
            }
        }

        // Output Peak / RMS / Limiter Monitor
        item {
            val m = visualizer.metering
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MeterStat("INPUT", "${m.inputPeakDb.coerceAtLeast(-60f).toInt()} dB", FableColors.TextSecondary)
                    MeterStat("OUTPUT", "${m.outputPeakDb.coerceAtLeast(-60f).toInt()} dB", accent)
                    MeterStat("COMP GR", "-${String.format(Locale.US, "%.1f", m.gainReductionDb)} dB", FableColors.Cyan)
                    StatusPill(
                        text = if (m.limiterActive) "LIMITING" else "CLEAN",
                        accent = if (m.limiterActive) FableColors.Amber else FableColors.Emerald
                    )
                }
            }
        }

        if (!advancedMode) {
            // ==================== SIMPLE / DJ ROTARY KNOBS ====================
            item {
                val bands = activePreset.equalizer.bands
                val bassVal = ((bands[0].gainDb + bands[1].gainDb) * 0.5f)
                val midVal = ((bands[4].gainDb + bands[5].gainDb) * 0.5f)
                val trebleVal = ((bands[8].gainDb + bands[9].gainDb) * 0.5f)

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Tone Sculptor", style = MaterialTheme.typography.titleLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            RotaryKnob(
                                label = "Bass",
                                value = bassVal,
                                valueRange = -10f..10f,
                                accent = FableColors.Amber,
                                valueFormatter = { "${if (it >= 0) "+" else ""}${String.format(Locale.US, "%.1f", it)} dB" },
                                onValueChange = { v ->
                                    val updated = bands.toMutableList()
                                    updated[0] = updated[0].copy(gainDb = v)
                                    updated[1] = updated[1].copy(gainDb = v)
                                    viewModel.updateLivePreset(activePreset.copy(equalizer = activePreset.equalizer.copy(bands = updated)))
                                }
                            )
                            RotaryKnob(
                                label = "Mid",
                                value = midVal,
                                valueRange = -10f..10f,
                                accent = FableColors.Emerald,
                                valueFormatter = { "${if (it >= 0) "+" else ""}${String.format(Locale.US, "%.1f", it)} dB" },
                                onValueChange = { v ->
                                    val updated = bands.toMutableList()
                                    updated[4] = updated[4].copy(gainDb = v)
                                    updated[5] = updated[5].copy(gainDb = v)
                                    viewModel.updateLivePreset(activePreset.copy(equalizer = activePreset.equalizer.copy(bands = updated)))
                                }
                            )
                            RotaryKnob(
                                label = "Treble",
                                value = trebleVal,
                                valueRange = -10f..10f,
                                accent = FableColors.Cyan,
                                valueFormatter = { "${if (it >= 0) "+" else ""}${String.format(Locale.US, "%.1f", it)} dB" },
                                onValueChange = { v ->
                                    val updated = bands.toMutableList()
                                    updated[8] = updated[8].copy(gainDb = v)
                                    updated[9] = updated[9].copy(gainDb = v)
                                    viewModel.updateLivePreset(activePreset.copy(equalizer = activePreset.equalizer.copy(bands = updated)))
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            RotaryKnob(
                                label = "Width",
                                value = activePreset.stereo.width,
                                valueRange = 0.5f..1.8f,
                                accent = FableColors.Violet,
                                valueFormatter = { "${(it * 100).toInt()}%" },
                                onValueChange = { w ->
                                    viewModel.updateLivePreset(activePreset.copy(stereo = activePreset.stereo.copy(enabled = true, width = w)))
                                }
                            )
                            RotaryKnob(
                                label = "Warmth",
                                value = activePreset.saturation.mix,
                                valueRange = 0f..0.8f,
                                accent = FableColors.Rose,
                                valueFormatter = { "${(it * 100).toInt()}%" },
                                onValueChange = { mix ->
                                    viewModel.updateLivePreset(
                                        activePreset.copy(
                                            saturation = activePreset.saturation.copy(
                                                enabled = mix > 0.01f,
                                                mode = if (activePreset.saturation.mode == SaturationMode.OFF) SaturationMode.TAPE else activePreset.saturation.mode,
                                                drive = mix.coerceAtLeast(0.15f),
                                                warmth = mix,
                                                mix = mix
                                            )
                                        )
                                    )
                                }
                            )
                            RotaryKnob(
                                label = "Space",
                                value = activePreset.reverb.mix,
                                valueRange = 0f..0.6f,
                                accent = FableColors.Blue,
                                valueFormatter = { "${(it * 100).toInt()}%" },
                                onValueChange = { mix ->
                                    viewModel.updateLivePreset(
                                        activePreset.copy(
                                            reverb = activePreset.reverb.copy(
                                                enabled = mix > 0.01f,
                                                mix = mix
                                            )
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Smooth Preset Morphing A -> B
            item {
                val pA = allPresets.firstOrNull { it.id == morphA }
                val pB = allPresets.firstOrNull { it.id == morphB }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Preset Morphing", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Blend smoothly between two sound profiles with zero clicks or dropouts.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(pA?.name ?: "Preset A", style = MaterialTheme.typography.labelLarge.copy(color = FableColors.Amber))
                            Text("${(morphBlend * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                            Text(pB?.name ?: "Preset B", style = MaterialTheme.typography.labelLarge.copy(color = FableColors.Cyan))
                        }
                        Slider(
                            value = morphBlend,
                            onValueChange = { viewModel.applyMorph(it) },
                            colors = SliderDefaults.colors(
                                thumbColor = FableColors.Cyan,
                                activeTrackColor = FableColors.Cyan,
                                inactiveTrackColor = FableColors.Amber.copy(alpha = 0.45f)
                            )
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(allPresets.take(6)) { p ->
                                FilterChip(
                                    selected = morphB == p.id,
                                    onClick = { viewModel.setMorphPresets(morphA, p.id) },
                                    label = { Text("B: ${p.name}", fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // ==================== ADVANCED 10-BAND EQ & MODULES ====================
            item {
                EqResponseCurve(
                    preset = activePreset,
                    intensity = if (bypassCompare) 0f else intensity,
                    accent = accent
                )
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("10-Band Parametric EQ", style = MaterialTheme.typography.titleLarge)
                            Switch(
                                checked = activePreset.equalizer.enabled,
                                onCheckedChange = {
                                    viewModel.updateLivePreset(activePreset.copy(equalizer = activePreset.equalizer.copy(enabled = it)))
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = accent)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        activePreset.equalizer.bands.forEachIndexed { idx, band ->
                            val label = AudioPreset.BAND_LABELS.getOrElse(idx) { "${band.frequencyHz.toInt()}" }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.width(34.dp)
                                )
                                Slider(
                                    value = band.gainDb,
                                    onValueChange = { g ->
                                        val next = activePreset.equalizer.bands.toMutableList()
                                        next[idx] = band.copy(gainDb = g)
                                        viewModel.updateLivePreset(
                                            activePreset.copy(equalizer = activePreset.equalizer.copy(bands = next))
                                        )
                                    },
                                    valueRange = -12f..12f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                                )
                                Text(
                                    "${if (band.gainDb >= 0) "+" else ""}${String.format(Locale.US, "%.1f", band.gainDb)}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = accent),
                                    modifier = Modifier.width(38.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Preamp & Effect Modules
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Gain & Filters", style = MaterialTheme.typography.titleMedium)
                        LabeledSlider(
                            label = "Preamp",
                            value = activePreset.preampDb,
                            range = -12f..12f,
                            display = "${String.format(Locale.US, "%.1f", activePreset.preampDb)} dB",
                            accent = accent,
                            onChange = { viewModel.updateLivePreset(activePreset.copy(preampDb = it)) }
                        )
                        LabeledSlider(
                            label = "Output Gain",
                            value = activePreset.outputGainDb,
                            range = -12f..6f,
                            display = "${String.format(Locale.US, "%.1f", activePreset.outputGainDb)} dB",
                            accent = FableColors.Emerald,
                            onChange = { viewModel.updateLivePreset(activePreset.copy(outputGainDb = it)) }
                        )
                        EffectToggleRow("Low-Pass Filter", activePreset.filters.lowPassEnabled, accent) {
                            viewModel.updateLivePreset(activePreset.copy(filters = activePreset.filters.copy(lowPassEnabled = it)))
                        }
                        if (activePreset.filters.lowPassEnabled) {
                            LabeledSlider(
                                label = "LPF Cutoff",
                                value = activePreset.filters.lowPassHz,
                                range = 400f..18000f,
                                display = "${activePreset.filters.lowPassHz.toInt()} Hz",
                                accent = accent,
                                onChange = { viewModel.updateLivePreset(activePreset.copy(filters = activePreset.filters.copy(lowPassHz = it))) }
                            )
                        }
                        EffectToggleRow("High-Pass Filter", activePreset.filters.highPassEnabled, accent) {
                            viewModel.updateLivePreset(activePreset.copy(filters = activePreset.filters.copy(highPassEnabled = it)))
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EffectToggleRow("Saturation (${activePreset.saturation.mode.label})", activePreset.saturation.enabled, FableColors.Amber) {
                            viewModel.updateLivePreset(activePreset.copy(saturation = activePreset.saturation.copy(enabled = it)))
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SaturationMode.entries) { mode ->
                                FilterChip(
                                    selected = activePreset.saturation.mode == mode,
                                    onClick = {
                                        viewModel.updateLivePreset(
                                            activePreset.copy(saturation = activePreset.saturation.copy(mode = mode, enabled = mode != SaturationMode.OFF))
                                        )
                                    },
                                    label = { Text(mode.label, fontSize = 11.sp) }
                                )
                            }
                        }
                        LabeledSlider(
                            label = "Drive",
                            value = activePreset.saturation.drive,
                            range = 0f..1f,
                            display = "${(activePreset.saturation.drive * 100).toInt()}%",
                            accent = FableColors.Amber,
                            onChange = { viewModel.updateLivePreset(activePreset.copy(saturation = activePreset.saturation.copy(drive = it))) }
                        )
                        LabeledSlider(
                            label = "Sat Mix",
                            value = activePreset.saturation.mix,
                            range = 0f..1f,
                            display = "${(activePreset.saturation.mix * 100).toInt()}%",
                            accent = FableColors.Amber,
                            onChange = { viewModel.updateLivePreset(activePreset.copy(saturation = activePreset.saturation.copy(mix = it))) }
                        )
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EffectToggleRow("Reverb (${activePreset.reverb.mode.label})", activePreset.reverb.enabled, FableColors.Cyan) {
                            viewModel.updateLivePreset(activePreset.copy(reverb = activePreset.reverb.copy(enabled = it)))
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReverbMode.entries) { mode ->
                                FilterChip(
                                    selected = activePreset.reverb.mode == mode,
                                    onClick = { viewModel.updateLivePreset(activePreset.copy(reverb = activePreset.reverb.copy(mode = mode, enabled = true))) },
                                    label = { Text(mode.label, fontSize = 11.sp) }
                                )
                            }
                        }
                        LabeledSlider(
                            label = "Reverb Mix",
                            value = activePreset.reverb.mix,
                            range = 0f..0.7f,
                            display = "${(activePreset.reverb.mix * 100).toInt()}%",
                            accent = FableColors.Cyan,
                            onChange = { viewModel.updateLivePreset(activePreset.copy(reverb = activePreset.reverb.copy(mix = it))) }
                        )
                        EffectToggleRow("Compressor", activePreset.compression.enabled, FableColors.Violet) {
                            viewModel.updateLivePreset(activePreset.copy(compression = activePreset.compression.copy(enabled = it)))
                        }
                        EffectToggleRow("Vinyl Texture", activePreset.vinyl.enabled, FableColors.Rose) {
                            viewModel.updateLivePreset(activePreset.copy(vinyl = activePreset.vinyl.copy(enabled = it)))
                        }
                        EffectToggleRow("Safety Limiter", activePreset.limiter.enabled, FableColors.Emerald) {
                            viewModel.updateLivePreset(activePreset.copy(limiter = activePreset.limiter.copy(enabled = it)))
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = { onOpenCustomBuilder(activePreset.id) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save As Custom Preset", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MeterStat(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = FableColors.TextMuted))
        Text(value, style = MaterialTheme.typography.labelLarge.copy(color = color, fontSize = 12.sp))
    }
}

@Composable
private fun EffectToggleRow(title: String, checked: Boolean, accent: Color, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = accent)
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(74.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
        Text(display, style = MaterialTheme.typography.labelSmall.copy(color = accent), modifier = Modifier.width(56.dp))
    }
}
