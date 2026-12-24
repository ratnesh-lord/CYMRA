package com.fable.audio.presentation.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fable.audio.core.designsystem.FableColors
import com.fable.audio.core.designsystem.PresetArtwork
import com.fable.audio.core.designsystem.StatusPill
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.PresetCategory
import com.fable.audio.presentation.FableViewModel

@Composable
fun ExploreScreen(
    viewModel: FableViewModel,
    onOpenDetails: (String) -> Unit,
    onCreateCustom: () -> Unit
) {
    val allPresets by viewModel.allPresets.collectAsState()
    val activePreset by viewModel.activePreset.collectAsState()
    var selectedCategory by remember { mutableStateOf<PresetCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(allPresets, selectedCategory, searchQuery) {
        allPresets.filter { preset ->
            val catOk = when (selectedCategory) {
                null -> true
                PresetCategory.CUSTOM -> !preset.isBuiltIn || preset.category == PresetCategory.CUSTOM
                else -> preset.category == selectedCategory
            }
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isEmpty() ||
                preset.name.lowercase().contains(q) ||
                preset.description.lowercase().contains(q) ||
                preset.soundCharacter.any { it.lowercase().contains(q) }
            catOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FableColors.Background)
            .padding(top = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Explore Sound", style = MaterialTheme.typography.displaySmall)
                Text(
                    "${allPresets.size} professionally tuned DSP profiles",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            SmallFloatingActionButton(
                onClick = onCreateCustom,
                containerColor = FableColors.Violet,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create Custom Preset")
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search cinematic, lo-fi, bass, vocal…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FableColors.Violet,
                unfocusedBorderColor = FableColors.Border,
                focusedContainerColor = FableColors.Surface,
                unfocusedContainerColor = FableColors.Surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        )

        Spacer(Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FableColors.Violet.copy(alpha = 0.25f),
                        selectedLabelColor = FableColors.TextPrimary
                    )
                )
            }
            items(PresetCategory.entries) { category ->
                val catColor = Color(category.accentHex)
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = { Text(category.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = catColor.copy(alpha = 0.24f),
                        selectedLabelColor = catColor
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No matching presets", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (selectedCategory == PresetCategory.CUSTOM)
                                "Tap + to build and save your first custom sound profile."
                            else "Try a different keyword or category.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { preset ->
                    ExplorePresetRowCard(
                        preset = preset,
                        isActive = preset.id == activePreset.id,
                        onOpen = { onOpenDetails(preset.id) },
                        onActivate = { viewModel.activatePreset(preset) },
                        onToggleFavorite = { viewModel.toggleFavorite(preset.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExplorePresetRowCard(
    preset: AudioPreset,
    isActive: Boolean,
    onOpen: () -> Unit,
    onActivate: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val accent = Color(preset.accentHex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(FableColors.SurfaceElevated)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else FableColors.BorderSoft,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable { onOpen() }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PresetArtwork(
            preset = preset,
            modifier = Modifier.size(78.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    preset.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isActive) StatusPill("ACTIVE", accent)
            }
            Text(
                preset.description,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = (listOf(preset.category.displayName) + preset.soundCharacter.take(2)).joinToString(" • "),
                style = MaterialTheme.typography.labelSmall.copy(color = accent, fontSize = 10.sp),
                maxLines = 1
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (preset.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (preset.isFavorite) FableColors.Rose else FableColors.TextMuted
                )
            }
            IconButton(onClick = onActivate) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Activate Preset",
                    tint = accent
                )
            }
        }
    }
}
