package com.fable.audio.presentation.custom_editor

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.fable.audio.core.designsystem.EqResponseCurve
import com.fable.audio.core.designsystem.FableColors
import com.fable.audio.core.designsystem.GlassCard
import com.fable.audio.core.designsystem.PresetArtwork
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.PresetCategory
import com.fable.audio.presentation.FableViewModel
import java.util.Locale

@Composable
fun CustomPresetBuilderScreen(
    sourcePresetId: String,
    viewModel: FableViewModel,
    onBack: () -> Unit
) {
    val allPresets by viewModel.allPresets.collectAsState()
    val seed = allPresets.firstOrNull { it.id == sourcePresetId } ?: BuiltInPresets.findById(sourcePresetId)

    var draft by remember(seed.id) {
        mutableStateOf(
            if (seed.isBuiltIn) seed.copy(
                id = "",
                name = "${seed.name} Custom",
                category = PresetCategory.CUSTOM,
                isBuiltIn = false
            ) else seed
        )
    }

    val colorChoices = listOf(0xFF8B5CF6, 0xFF06B6D4, 0xFFF59E0B, 0xFF10B981, 0xFFF43F5E, 0xFF3B82F6)
    val accent = Color(draft.accentHex)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FableColors.Background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Custom Preset Builder", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { draft = draft.copy(equalizer = seed.equalizer, saturation = seed.saturation, reverb = seed.reverb, stereo = seed.stereo) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset")
                }
            }
        }

        item {
            PresetArtwork(preset = draft, modifier = Modifier.fillMaxWidth().height(124.dp))
        }

        item {
            OutlinedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                label = { Text("Preset Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draft.description,
                onValueChange = { draft = draft.copy(description = it) },
                label = { Text("Sound Description") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Text("Accent Color", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                colorChoices.forEach { hex ->
                    val c = Color(hex)
                    val selected = draft.accentHex == hex
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(if (selected) 2.5.dp else 0.dp, Color.White, CircleShape)
                            .clickable { draft = draft.copy(accentHex = hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item {
            EqResponseCurve(preset = draft, intensity = draft.defaultIntensity, accent = accent)
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Equalizer Bands", style = MaterialTheme.typography.titleMedium)
                    draft.equalizer.bands.forEachIndexed { idx, band ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(AudioPreset.BAND_LABELS[idx], style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(34.dp))
                            Slider(
                                value = band.gainDb,
                                onValueChange = { g ->
                                    val next = draft.equalizer.bands.toMutableList()
                                    next[idx] = band.copy(gainDb = g)
                                    draft = draft.copy(equalizer = draft.equalizer.copy(bands = next))
                                    viewModel.updateLivePreset(draft)
                                },
                                valueRange = -12f..12f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                            )
                            Text(String.format(Locale.US, "%+.1f", band.gainDb), style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(38.dp))
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tape Saturation", style = MaterialTheme.typography.titleMedium)
                        Switch(checked = draft.saturation.enabled, onCheckedChange = {
                            draft = draft.copy(saturation = draft.saturation.copy(enabled = it, drive = if (it) 0.25f else 0f, mix = if (it) 0.25f else 0f))
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Spatial Reverb", style = MaterialTheme.typography.titleMedium)
                        Switch(checked = draft.reverb.enabled, onCheckedChange = {
                            draft = draft.copy(reverb = draft.reverb.copy(enabled = it, mix = if (it) 0.18f else 0f))
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Vinyl Texture", style = MaterialTheme.typography.titleMedium)
                        Switch(checked = draft.vinyl.enabled, onCheckedChange = {
                            draft = draft.copy(vinyl = draft.vinyl.copy(enabled = it, noiseLevel = 0.25f, crackleAmount = 0.22f))
                        })
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    viewModel.saveCustomPreset(draft, activate = true)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text("Save to My Presets")
            }
        }
    }
}
