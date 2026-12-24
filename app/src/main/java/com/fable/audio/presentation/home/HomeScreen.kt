package com.fable.audio.presentation.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fable.audio.core.designsystem.FableColors
import com.fable.audio.core.designsystem.FableVisualizer
import com.fable.audio.core.designsystem.GlassCard
import com.fable.audio.core.designsystem.PresetArtwork
import com.fable.audio.core.designsystem.StatusPill
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.ProcessingSupportLevel
import com.fable.audio.presentation.FableViewModel

@Composable
fun HomeScreen(
    viewModel: FableViewModel,
    onOpenPresetDetails: (String) -> Unit,
    onOpenExplore: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val activePreset by viewModel.activePreset.collectAsState()
    val intensity by viewModel.intensity.collectAsState()
    val bypassCompare by viewModel.bypassCompare.collectAsState()
    val favorites by viewModel.favoritePresets.collectAsState()
    val recent by viewModel.recentPresets.collectAsState()
    val allPresets by viewModel.allPresets.collectAsState()
    val playback by viewModel.playbackState.collectAsState()
    val activeSource by viewModel.activeSource.collectAsState()
    val externalPlayback by viewModel.externalPlayback.collectAsState()
    val deviceInfo by viewModel.deviceInfo.collectAsState()
    val visualizer by viewModel.visualizer.collectAsState()
    val prefs by viewModel.preferences.collectAsState()

    val accent = Color(activePreset.accentHex)
    val secondary = Color(activePreset.secondaryAccentHex)

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val name = uri.lastPathSegment?.substringAfterLast('/')
            viewModel.playImportedUri(uri, name)
        }
    }

    val mediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val libraryPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.scanDeviceMusic()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FableColors.Background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CYMRA",
                        style = MaterialTheme.typography.displaySmall.copy(
                            letterSpacing = 2.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    )
                    Text(
                        text = "Feel Every Frequency.",
                        style = MaterialTheme.typography.bodySmall.copy(color = accent)
                    )
                }
                StatusPill(
                    text = if (deviceInfo.nativeDspLoaded) "C++ DSP • 48 kHz" else "DSP READY",
                    accent = FableColors.Emerald
                )
            }
        }

        // Honest External Playback Warning (if Spotify/Apple Music/etc. is detected)
        if (externalPlayback != null && !playback.isPlaying) {
            val extInfo = viewModel.evaluateExternalSource(externalPlayback!!)
            item {
                GlassCard(
                    borderColor = FableColors.Amber.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSettings() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = FableColors.Amber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${extInfo.displayName} detected — ${extInfo.supportLevel.badgeText}",
                                style = MaterialTheme.typography.labelLarge.copy(color = FableColors.Amber)
                            )
                            Text(
                                text = "Direct DSP processing is unavailable for this source. Use Sound Demo or Import Audio below.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Hero Active Preset Card
        item {
            GlassCard(
                borderColor = accent.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp)
                            .clickable { onOpenPresetDetails(activePreset.id) }
                    ) {
                        PresetArtwork(
                            preset = activePreset,
                            bassEnergy = visualizer.bassEnergy,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            StatusPill(
                                text = if (bypassCompare) "ORIGINAL (BYPASS)" else activePreset.category.displayName.uppercase(),
                                accent = if (bypassCompare) FableColors.TextSecondary else accent
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = activePreset.name,
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activePreset.description,
                                style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.8f)),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Global Intensity Control
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Preset Intensity", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (bypassCompare) "Bypassed" else "${(intensity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (bypassCompare) FableColors.TextMuted else accent
                            )
                        )
                    }
                    Slider(
                        value = intensity,
                        onValueChange = { viewModel.setIntensity(it) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = FableColors.SurfaceHighlight
                        )
                    )

                    // A/B Original vs Processed Compare + Studio Shortcut
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.toggleBypassCompare() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bypassCompare) "CYMRA Off" else "A/B Compare", maxLines = 1)
                        }
                        Button(
                            onClick = onOpenStudio,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tune Studio", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Source & Instant Audio Playback Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playback.currentTrack?.title ?: activeSource.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${deviceInfo.outputDeviceName} • ${activeSource.supportLevel.badgeText}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(accent, secondary))
                                )
                                .clickable { viewModel.togglePlayPause() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.toggleDemoSynth() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (playback.isDemoPlaying) "Stop Demo" else "Sound Demo",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Import File",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, mediaPermission
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    viewModel.scanDeviceMusic()
                                } else {
                                    libraryPermissionLauncher.launch(mediaPermission)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Library",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                maxLines = 1
                            )
                        }
                    }

                    if (playback.playlist.isNotEmpty() && !playback.isDemoPlaying) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(playback.playlist.take(12)) { track ->
                                val selected = playback.currentTrack?.id == track.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) accent.copy(alpha = 0.2f) else FableColors.SurfaceHighlight)
                                        .border(
                                            1.dp,
                                            if (selected) accent else Color.Transparent,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { viewModel.playTrack(track) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Column {
                                        Text(
                                            track.title,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            track.artist,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live FFT Mini Visualizer
        item {
            FableVisualizer(
                snapshot = visualizer,
                mode = prefs.visualizerMode,
                accent = accent,
                secondaryAccent = secondary,
                reducedMotion = prefs.reducedMotion,
                height = 104.dp
            )
        }

        // Favorites Carousel
        item {
            val favDisplay = favorites.ifEmpty { allPresets.take(4) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Quick Presets", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Explore all →",
                    style = MaterialTheme.typography.labelLarge.copy(color = FableColors.Cyan),
                    modifier = Modifier.clickable { onOpenExplore() }
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(favDisplay, key = { it.id }) { preset ->
                    QuickPresetCard(
                        preset = preset,
                        isActive = preset.id == activePreset.id,
                        onClick = { viewModel.activatePreset(preset) }
                    )
                }
            }
        }

        // Recently Used
        if (recent.isNotEmpty()) {
            item {
                Text("Recently Used", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.id }) { preset ->
                        QuickPresetCard(
                            preset = preset,
                            isActive = preset.id == activePreset.id,
                            onClick = { viewModel.activatePreset(preset) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPresetCard(
    preset: AudioPreset,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(preset.accentHex)
    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(FableColors.SurfaceElevated)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else FableColors.BorderSoft,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(10.dp)
    ) {
        PresetArtwork(
            preset = preset,
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = preset.name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = preset.category.displayName,
            style = MaterialTheme.typography.labelSmall.copy(color = accent, fontSize = 10.sp),
            maxLines = 1
        )
    }
}
