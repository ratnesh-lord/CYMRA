package com.fable.audio.presentation.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fable.audio.audio.sources.FableMediaListenerService
import com.fable.audio.core.designsystem.FableColors
import com.fable.audio.core.designsystem.GlassCard
import com.fable.audio.core.designsystem.StatusPill
import com.fable.audio.domain.models.AudioQualityMode
import com.fable.audio.domain.models.LatencyMode
import com.fable.audio.domain.models.ProcessingSupportLevel
import com.fable.audio.presentation.FableViewModel

@Composable
fun SettingsScreen(viewModel: FableViewModel) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsState()
    val deviceInfo by viewModel.deviceInfo.collectAsState()
    val activePreset by viewModel.activePreset.collectAsState()
    val listenerGranted = FableMediaListenerService.isPermissionGranted(context)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.buildExportJson { json ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!raw.isNullOrBlank()) viewModel.importPresetsJson(raw)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FableColors.Background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.displaySmall)
            Text("Audio quality, Nothing Phone (2a) routing & compatibility", style = MaterialTheme.typography.bodySmall)
        }

        // Device Hardware Info
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Device & Engine", style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            text = if (deviceInfo.nativeDspLoaded) "NATIVE C++ DSP" else "KOTLIN DSP",
                            accent = if (deviceInfo.nativeDspLoaded) FableColors.Emerald else FableColors.Cyan
                        )
                    }
                    Text("${deviceInfo.modelName} • ${deviceInfo.androidVersion}", style = MaterialTheme.typography.bodySmall)
                    Text("Output: ${deviceInfo.outputDeviceName}", style = MaterialTheme.typography.bodySmall)
                    Text("Sample Rate: ${deviceInfo.nativeSampleRateHz} Hz • Buffer: ${deviceInfo.framesPerBuffer} frames", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "System APIs: DynamicsProcessing=${deviceInfo.hasDynamicsProcessing}, Equalizer=${deviceInfo.hasEqualizerApi} (${deviceInfo.equalizerBandCount} bands)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { viewModel.setDevicePresetMapping(deviceInfo.outputDeviceType.name, activePreset.id) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Link \"${activePreset.name}\" to ${deviceInfo.outputDeviceType.label}", fontSize = 12.sp)
                    }
                }
            }
        }

        // Audio Quality & Latency & Transition Time
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Processing Quality", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioQualityMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.qualityMode == mode,
                                onClick = { viewModel.setQualityMode(mode) },
                                label = { Text(mode.label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Text("Latency Profile", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LatencyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.latencyMode == mode,
                                onClick = { viewModel.setLatencyMode(mode) },
                                label = { Text(mode.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Preset Transition Smoothing", style = MaterialTheme.typography.titleMedium)
                        Text("${prefs.transitionDurationMs.toInt()} ms", style = MaterialTheme.typography.labelLarge.copy(color = FableColors.Cyan))
                    }
                    Slider(
                        value = prefs.transitionDurationMs,
                        onValueChange = { viewModel.setTransitionMs(it) },
                        valueRange = 150f..500f,
                        colors = SliderDefaults.colors(thumbColor = FableColors.Cyan, activeTrackColor = FableColors.Cyan)
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Reduced Motion", style = MaterialTheme.typography.titleMedium)
                            Text("Pauses heavy visualizer animation for battery & comfort", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = prefs.reducedMotion, onCheckedChange = { viewModel.setReducedMotion(it) })
                    }
                }
            }
        }

        // Preset Backup JSON Export / Import
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Preset Backup (JSON)", style = MaterialTheme.typography.titleMedium)
                    Text("All presets remain 100% on-device. Export or import validated JSON bundles.", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("cymra_presets_backup.json") },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = FableColors.Violet),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Export JSON") }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Import JSON") }
                    }
                }
            }
        }

        // Optional Playback Detector Permission
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("External Playback Detection", style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            text = if (listenerGranted) "ENABLED" else "OFF",
                            accent = if (listenerGranted) FableColors.Emerald else FableColors.TextMuted
                        )
                    }
                    Text(
                        "Optional Notification Access lets CYMRA show which music app is playing — it NEVER intercepts or modifies DRM-protected audio.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (listenerGranted) "Manage Access" else "Enable Detection")
                    }
                }
            }
        }

        // Honest Audio Source Compatibility Matrix
        item {
            Text("Audio Source Compatibility", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "CYMRA complies strictly with Android policies and DRM rules — no fake global EQ claims.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        items(viewModel.compatibilityMatrix) { src ->
            val badgeColor = when (src.supportLevel) {
                ProcessingSupportLevel.FULL_NATIVE_DSP -> FableColors.Emerald
                ProcessingSupportLevel.SESSION_EFFECTS_ONLY -> FableColors.Cyan
                ProcessingSupportLevel.DETECT_ONLY_UNSUPPORTED -> FableColors.Amber
                ProcessingSupportLevel.UNAVAILABLE -> FableColors.Rose
            }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(src.displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        StatusPill(src.supportLevel.badgeText, badgeColor)
                    }
                    Text(src.explanation, style = MaterialTheme.typography.bodySmall)
                    Text("API: ${src.officialApiNotes}", style = MaterialTheme.typography.labelSmall.copy(color = FableColors.TextMuted, fontSize = 10.sp))
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("About CYMRA", style = MaterialTheme.typography.titleMedium)
                    Text("CYMRA v1.0.0 — Feel Every Frequency.", style = MaterialTheme.typography.bodySmall)
                    Text("100% on-device DSP processing. Zero telemetry, zero cloud audio uploads, no Accessibility Service workarounds.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
