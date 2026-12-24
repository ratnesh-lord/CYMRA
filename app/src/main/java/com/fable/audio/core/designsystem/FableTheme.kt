package com.fable.audio.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object FableColors {
    val Background = Color(0xFF0A0A0F)
    val Surface = Color(0xFF13131C)
    val SurfaceElevated = Color(0xFF1B1B28)
    val SurfaceHighlight = Color(0xFF232334)
    val Border = Color(0xFF2B2B3E)
    val BorderSoft = Color(0x1FFFFFFF)

    val TextPrimary = Color(0xFFF5F6FA)
    val TextSecondary = Color(0xFFA7ACC0)
    val TextMuted = Color(0xFF6E748B)

    val Violet = Color(0xFF8B5CF6)
    val Cyan = Color(0xFF06B6D4)
    val Blue = Color(0xFF3B82F6)
    val Amber = Color(0xFFF59E0B)
    val Emerald = Color(0xFF10B981)
    val Rose = Color(0xFFF43F5E)
}

private val FableColorScheme = darkColorScheme(
    primary = FableColors.Violet,
    onPrimary = Color.White,
    secondary = FableColors.Cyan,
    onSecondary = Color(0xFF03171C),
    tertiary = FableColors.Amber,
    background = FableColors.Background,
    onBackground = FableColors.TextPrimary,
    surface = FableColors.Surface,
    onSurface = FableColors.TextPrimary,
    surfaceVariant = FableColors.SurfaceElevated,
    onSurfaceVariant = FableColors.TextSecondary,
    outline = FableColors.Border
)

val FableTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        letterSpacing = (-0.5).sp,
        color = FableColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.25).sp,
        color = FableColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        color = FableColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        color = FableColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = FableColors.TextSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = FableColors.TextMuted
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.2.sp,
        color = FableColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.6.sp,
        color = FableColors.TextSecondary
    )
)

val FableShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun FableTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FableColorScheme,
        typography = FableTypography,
        shapes = FableShapes,
        content = content
    )
}
