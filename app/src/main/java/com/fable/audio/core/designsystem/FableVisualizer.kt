package com.fable.audio.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fable.audio.domain.models.VisualizerMode
import com.fable.audio.domain.models.VisualizerSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real FFT & waveform audio visualizer driven strictly by actual PCM snapshots
 * from FableDspAudioProcessor / ReferenceSynthPlayer.
 */
@Composable
fun FableVisualizer(
    snapshot: VisualizerSnapshot,
    mode: VisualizerMode,
    accent: Color,
    secondaryAccent: Color,
    reducedMotion: Boolean = false,
    height: Dp = 120.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF0B0B13))
            .border(1.dp, FableColors.BorderSoft, RoundedCornerShape(20.dp))
            .padding(10.dp)
    ) {
        if (!snapshot.isRealAudioData && reducedMotion) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Reduced motion active — Play audio to inspect meters",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bins = snapshot.spectrumBins
                val wave = snapshot.waveform
                val w = size.width
                val h = size.height

                when (mode) {
                    VisualizerMode.SPECTRUM_BARS -> {
                        val barCount = 32
                        val gap = 4.dp.toPx()
                        val barW = ((w - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
                        for (i in 0 until barCount) {
                            val srcIdx = (i * bins.size / barCount).coerceIn(0, bins.lastIndex)
                            val v = if (snapshot.isRealAudioData) bins[srcIdx].coerceIn(0.03f, 1f) else 0.04f
                            val barH = v * h * 0.9f
                            drawRoundRect(
                                brush = Brush.verticalGradient(listOf(secondaryAccent, accent)),
                                topLeft = Offset(i * (barW + gap), h - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                    VisualizerMode.CIRCULAR -> {
                        val cx = w * 0.5f
                        val cy = h * 0.5f
                        val baseR = minOf(w, h) * 0.28f
                        val count = 48
                        for (i in 0 until count) {
                            val angle = (i.toFloat() / count) * 2f * PI.toFloat()
                            val v = if (snapshot.isRealAudioData) bins[(i * bins.size / count).coerceIn(0, bins.lastIndex)] else 0.04f
                            val len = baseR * 0.15f + v * baseR * 0.9f
                            val start = Offset(cx + cos(angle) * baseR, cy + sin(angle) * baseR)
                            val end = Offset(cx + cos(angle) * (baseR + len), cy + sin(angle) * (baseR + len))
                            drawLine(
                                color = if (i % 2 == 0) accent else secondaryAccent,
                                start = start,
                                end = end,
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            color = accent.copy(alpha = 0.25f + snapshot.bassEnergy * 0.4f),
                            radius = baseR * (0.85f + snapshot.bassEnergy * 0.15f),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    VisualizerMode.WAVEFORM -> {
                        val path = Path()
                        val mid = h * 0.5f
                        val count = wave.size.coerceAtLeast(2)
                        for (i in 0 until count) {
                            val x = (i / (count - 1f)) * w
                            val s = if (snapshot.isRealAudioData) wave[i].coerceIn(-1f, 1f) else 0f
                            val y = mid - s * h * 0.45f
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            brush = Brush.horizontalGradient(listOf(accent, secondaryAccent)),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    VisualizerMode.NEON_PULSE -> {
                        val cx = w * 0.5f
                        val cy = h * 0.5f
                        val r = minOf(w, h) * (0.28f + snapshot.bassEnergy * 0.42f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(accent.copy(alpha = 0.7f), secondaryAccent.copy(alpha = 0.2f), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = r * 1.4f
                            ),
                            radius = r * 1.4f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.7f),
                            radius = r * 0.35f,
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    VisualizerMode.CINEMATIC -> {
                        val mid = h * 0.5f
                        val count = 40
                        val gap = 3.dp.toPx()
                        val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(2f)
                        for (i in 0 until count) {
                            val mirror = kotlin.math.abs(i - count / 2)
                            val srcIdx = (mirror * bins.size / (count / 2 + 1)).coerceIn(0, bins.lastIndex)
                            val v = if (snapshot.isRealAudioData) bins[srcIdx].coerceIn(0.03f, 1f) else 0.04f
                            val halfH = v * h * 0.44f
                            drawRoundRect(
                                brush = Brush.verticalGradient(listOf(secondaryAccent, accent, secondaryAccent)),
                                topLeft = Offset(i * (barW + gap), mid - halfH),
                                size = Size(barW, halfH * 2f),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        // Honest live audio indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (snapshot.isRealAudioData) "LIVE FFT • ${mode.label.uppercase()}" else "WAITING FOR AUDIO",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    color = if (snapshot.isRealAudioData) accent else FableColors.TextMuted
                )
            )
            if (snapshot.isRealAudioData) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("B ${(snapshot.bassEnergy * 100).toInt()}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                    Text("M ${(snapshot.midEnergy * 100).toInt()}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                    Text("T ${(snapshot.trebleEnergy * 100).toInt()}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                }
            }
        }

        if (!snapshot.isRealAudioData && !reducedMotion) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Tap Play Demo or open a song to visualize live audio",
                    style = MaterialTheme.typography.bodySmall.copy(color = FableColors.TextMuted)
                )
            }
        }
    }
}
