package com.fable.audio.presentation.preset_details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fable.audio.core.designsystem.EqResponseCurve
import com.fable.audio.core.designsystem.FableColors
import com.fable.audio.core.designsystem.GlassCard
import com.fable.audio.core.designsystem.PresetArtwork
import com.fable.audio.core.designsystem.StatusPill
import com.fable.audio.data.presets.BuiltInPresets
import com.fable.audio.presentation.FableViewModel

@Composable
fun PresetDetailsScreen(
    presetId: String,
    viewModel: FableViewModel,
    onBack: () -> Unit,
    onEditCustom: (String) -> Unit,
    onOpenRelated: (String) -> Unit
) {
    val allPresets by viewModel.allPresets.collectAsState()
    val preset = allPresets.firstOrNull { it.id == presetId } ?: BuiltInPresets.findById(presetId)
    val accent = Color(preset.accentHex)
    var localIntensity by remember(preset.id) { mutableFloatStateOf(preset.defaultIntensity) }
    val related = remember(allPresets, preset.id) {
        allPresets.filter { it.category == preset.category && it.id != preset.id }.take(5)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FableColors.Background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = FableColors.TextPrimary)
                }
                Row {
                    IconButton(onClick = { viewModel.toggleFavorite(preset.id) }) {
                        Icon(
                            if (preset.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (preset.isFavorite) FableColors.Rose else FableColors.TextSecondary
                        )
                    }
                    if (!preset.isBuiltIn) {
                        IconButton(onClick = {
                            viewModel.deleteCustomPreset(preset.id)
                            onBack()
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = FableColors.Rose)
                        }
                    }
                }
            }
        }

        item {
            PresetArtwork(
                preset = preset,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(preset.category.displayName.uppercase(), accent)
                Text(preset.name, style = MaterialTheme.typography.displaySmall)
                Text(preset.description, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Best for: ${preset.recommendedFor}",
                    style = MaterialTheme.typography.bodySmall.copy(color = accent)
                )
                if (preset.soundCharacter.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        preset.soundCharacter.forEach { StatusPill(it, FableColors.TextSecondary) }
                    }
                }
            }
        }

        item {
            EqResponseCurve(preset = preset, intensity = localIntensity, accent = accent)
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Activation Intensity", style = MaterialTheme.typography.titleMedium)
                        Text("${(localIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge.copy(color = accent))
                    }
                    Slider(
                        value = localIntensity,
                        onValueChange = { localIntensity = it },
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                    Button(
                        onClick = { viewModel.activatePreset(preset, localIntensity) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text("Activate Sound Profile")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onEditCustom(preset.id) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (preset.isBuiltIn) "Customize Copy" else "Edit")
                        }
                        OutlinedButton(
                            onClick = { viewModel.duplicatePreset(preset) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Duplicate")
                        }
                    }
                }
            }
        }

        if (related.isNotEmpty()) {
            item {
                Text("Related Profiles", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(related, key = { it.id }) { rel ->
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .clickable { onOpenRelated(rel.id) }
                        ) {
                            PresetArtwork(preset = rel, modifier = Modifier.fillMaxWidth().height(84.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(rel.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
