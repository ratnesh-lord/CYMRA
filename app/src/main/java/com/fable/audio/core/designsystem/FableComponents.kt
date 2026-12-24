package com.fable.audio.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fable.audio.audio.dsp.KotlinDspEngine
import com.fable.audio.domain.models.AudioPreset
import com.fable.audio.domain.models.PresetCategory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = FableColors.BorderSoft,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(FableColors.SurfaceElevated, FableColors.Surface)
                )
            )
            .border(1.dp, borderColor, RoundedCornerShape(22.dp))
    ) {
        content()
    }
}

@Composable
fun PresetArtwork(
    preset: AudioPreset,
    modifier: Modifier = Modifier,
    bassEnergy: Float = 0f
) {
    val primary = Color(preset.accentHex)
    val secondary = Color(preset.secondaryAccentHex)
    val seed = preset.id.hashCode()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        primary.copy(alpha = 0.28f),
                        Color(0xFF0E0E18),
                        secondary.copy(alpha = 0.22f)
                    )
                )
            )
            .border(1.dp, primary.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.48f
            val pulse = 1f + bassEnergy * 0.14f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.55f * pulse
                ),
                radius = w * 0.55f * pulse,
                center = Offset(cx, cy)
            )

            // Concentric acoustic rings
            val ringCount = when (preset.category) {
                PresetCategory.CINEMATIC -> 4
                PresetCategory.LO_FI -> 5
                PresetCategory.EXPERIMENTAL -> 6
                else -> 3
            }
            for (i in 1..ringCount) {
                val r = (minOf(w, h) * 0.12f * i) * (0.95f + bassEnergy * 0.08f)
                drawCircle(
                    color = (if (i % 2 == 0) secondary else primary).copy(alpha = 0.22f / i + 0.08f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Signature frequency curve embedded in artwork
            val path = Path()
            val phase = (seed % 360) * 0.017f
            val steps = 48
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = t * w
                val bandIdx = (t * 9).toInt().coerceIn(0, 9)
                val bandGain = preset.equalizer.bands.getOrNull(bandIdx)?.gainDb ?: 0f
                val wave = sin(t * 2f * PI.toFloat() * 2f + phase) * 0.10f * h
                val eqOffset = (-bandGain / 18f) * h * 0.35f
                val y = cy + wave * (0.6f + bassEnergy * 0.6f) + eqOffset
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(listOf(primary, secondary)),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.SemiBold)
        )
    }
}

/**
 * Interactive DJ-style rotary knob with smooth drag and haptic detent near center.
 */
@Composable
fun RotaryKnob(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    accent: Color,
    valueFormatter: (Float) -> String,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val haptic = LocalHapticFeedback.current
    val normalized = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    var dragAccumulator by remember(valueRange) { mutableFloatStateOf(normalized) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .pointerInput(valueRange) {
                    detectDragGestures(
                        onDragStart = { dragAccumulator = normalized },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val prev = dragAccumulator
                            dragAccumulator = (dragAccumulator - dragAmount.y / 220f).coerceIn(0f, 1f)
                            if ((prev < 0.5f && dragAccumulator >= 0.5f) || (prev > 0.5f && dragAccumulator <= 0.5f)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            val nextVal = valueRange.start + dragAccumulator * (valueRange.endInclusive - valueRange.start)
                            onValueChange(nextVal)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 7.dp.toPx()
                val inset = strokeW
                val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                val startAngle = 135f
                val sweepMax = 270f

                // Track background
                drawArc(
                    color = FableColors.SurfaceHighlight,
                    startAngle = startAngle,
                    sweepAngle = sweepMax,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                // Active glow arc
                drawArc(
                    brush = Brush.sweepGradient(listOf(accent.copy(alpha = 0.7f), accent, Color.White)),
                    startAngle = startAngle,
                    sweepAngle = sweepMax * normalized,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Inner dial cap
                val innerR = this.size.minDimension * 0.34f
                drawCircle(
                    brush = Brush.verticalGradient(listOf(Color(0xFF252536), Color(0xFF13131E))),
                    radius = innerR,
                    center = center
                )
                drawCircle(
                    color = accent.copy(alpha = 0.3f),
                    radius = innerR,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Pointer notch
                val angleRad = ((startAngle + sweepMax * normalized) * PI / 180.0).toFloat()
                val notchStart = Offset(
                    center.x + cos(angleRad) * (innerR * 0.4f),
                    center.y + sin(angleRad) * (innerR * 0.4f)
                )
                val notchEnd = Offset(
                    center.x + cos(angleRad) * (innerR * 0.85f),
                    center.y + sin(angleRad) * (innerR * 0.85f)
                )
                drawLine(
                    color = accent,
                    start = notchStart,
                    end = notchEnd,
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, color = FableColors.TextSecondary)
        )
        Text(
            text = valueFormatter(value),
            style = MaterialTheme.typography.labelSmall.copy(color = accent, fontSize = 11.sp)
        )
    }
}

/**
 * Analytical frequency-response curve rendered from exact RBJ biquad equations.
 */
@Composable
fun EqResponseCurve(
    preset: AudioPreset,
    intensity: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val freqPoints = remember {
        FloatArray(64) { i ->
            val t = i / 63f
            20f * exp(ln(1000f) * t)
        }
    }
    val curveDb = remember(preset, intensity) {
        KotlinDspEngine.computeEqCurveDb(preset, intensity, freqPoints)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0E0E16))
            .border(1.dp, FableColors.Border, RoundedCornerShape(18.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val midY = h * 0.5f

            // Subtle dB grid lines (+6, 0, -6)
            for (db in listOf(-6f, 0f, 6f)) {
                val y = midY - (db / 14f) * (h * 0.45f)
                drawLine(
                    color = if (db == 0f) FableColors.Border else FableColors.Border.copy(alpha = 0.4f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (db == 0f) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }

            val linePath = Path()
            val fillPath = Path()
            curveDb.forEachIndexed { idx, db ->
                val x = (idx / (curveDb.size - 1f)) * w
                val y = (midY - (db / 14f) * (h * 0.45f)).coerceIn(4f, h - 4f)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, midY)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, midY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.02f))
                )
            )
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(listOf(accent, FableColors.Cyan)),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("31 Hz", "125", "500", "2k", "8k", "16 kHz").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = FableColors.TextMuted))
            }
        }
    }
}
