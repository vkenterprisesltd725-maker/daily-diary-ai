package com.dailydiary.app.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class JournalThemePreset { LIQUID_GLASS, CLASSIC_PAPER, SUNNY_CITRUS }

object CozyPalette {
    val EspressoPrimary = Color(0xFF453722)
    val EspressoContainer = Color(0xFF5D4E37)
    val CreamCanvas = Color(0xFFFEF8F4)
    val ClassicPaperCanvas = Color(0xFFFFF8F3)
    val ApricotFixed = Color(0xFFF6DFC1)
    val AntiqueGold = Color(0xFFD9C3A6)
    val UmberSecondary = Color(0xFF6A5D45)
    val SlateTertiary = Color(0xFF333948)
    val DuskPeriwinkle = Color(0xFFDDE2F6)
    val MarginCrimson = Color(0xFFBA1A1A)
    val InkOnSurface = Color(0xFF1D1B19)
    val InkVariant = Color(0xFF4C463D)
    val OutlineSoft = Color(0xFFCFC5B9)

    val CitrusPrimary = Color(0xFFFF6B35)
    val CitrusAccent = Color(0xFF06D6A0)
    val CitrusCanvas = Color(0xFFFFF8F0)

    val MidnightCanvas = Color(0xFF181614)
    val MidnightSurface = Color(0xFF23201D)
    val MidnightGlass = Color(0xFF2A2622)
    val MidnightText = Color(0xFFF6F0EC)
    val WhatsAppGreen = Color(0xFF25D366)
    val SuccessGreen = Color(0xFF2E7D5B)
}

private val MidnightDarkColors = darkColorScheme(
    primary = CozyPalette.AntiqueGold,
    onPrimary = Color(0xFF251A07),
    primaryContainer = Color(0xFF3A3126),
    secondary = Color(0xFFD6C4A7),
    secondaryContainer = Color(0xFF352F27),
    tertiary = Color(0xFFC0C6D9),
    background = CozyPalette.MidnightCanvas,
    surface = CozyPalette.MidnightSurface,
    surfaceVariant = Color(0xFF2E2A26),
    onBackground = CozyPalette.MidnightText,
    onSurface = CozyPalette.MidnightText,
    onSurfaceVariant = Color(0xFFD2C7B9),
    outline = Color(0xFF6E655B),
    error = Color(0xFFFFB4AB)
)

private val CozyTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 17.sp
    )
)

@Composable
fun DailyDiaryTheme(
    darkTheme: Boolean,
    preset: JournalThemePreset = JournalThemePreset.LIQUID_GLASS,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) {
        MidnightDarkColors
    } else when (preset) {
        JournalThemePreset.SUNNY_CITRUS -> lightColorScheme(
            primary = CozyPalette.CitrusPrimary,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE4D6),
            secondary = CozyPalette.CitrusAccent,
            secondaryContainer = Color(0xFFDDFBF1),
            background = CozyPalette.CitrusCanvas,
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFFFEFE0),
            onBackground = Color(0xFF2D2A26),
            onSurface = Color(0xFF2D2A26),
            onSurfaceVariant = Color(0xFF635A4E),
            outline = Color(0xFFEAE4DB),
            error = CozyPalette.MarginCrimson
        )
        JournalThemePreset.CLASSIC_PAPER -> lightColorScheme(
            primary = CozyPalette.EspressoPrimary,
            onPrimary = Color.White,
            primaryContainer = CozyPalette.ApricotFixed,
            secondary = CozyPalette.UmberSecondary,
            secondaryContainer = Color(0xFFF3DFC5),
            background = CozyPalette.ClassicPaperCanvas,
            surface = Color(0xFFFFF5EB),
            surfaceVariant = Color(0xFFF6E7D7),
            onBackground = Color(0xFF221A0D),
            onSurface = Color(0xFF221A0D),
            onSurfaceVariant = Color(0xFF5A4E3F),
            outline = CozyPalette.OutlineSoft,
            error = CozyPalette.MarginCrimson
        )
        JournalThemePreset.LIQUID_GLASS -> lightColorScheme(
            primary = CozyPalette.EspressoPrimary,
            onPrimary = Color.White,
            primaryContainer = CozyPalette.EspressoContainer,
            secondary = CozyPalette.UmberSecondary,
            secondaryContainer = CozyPalette.ApricotFixed,
            tertiary = CozyPalette.SlateTertiary,
            tertiaryContainer = CozyPalette.DuskPeriwinkle,
            background = CozyPalette.CreamCanvas,
            surface = Color(0xFFFDF8F4),
            surfaceVariant = Color(0xFFF3ECE6),
            onBackground = CozyPalette.InkOnSurface,
            onSurface = CozyPalette.InkOnSurface,
            onSurfaceVariant = CozyPalette.InkVariant,
            outline = CozyPalette.OutlineSoft,
            error = CozyPalette.MarginCrimson
        )
    }

    MaterialTheme(colorScheme = colors, typography = CozyTypography, content = content)
}

@Composable
fun CozyAuraBackground(
    darkTheme: Boolean,
    preset: JournalThemePreset,
    content: @Composable BoxScope.() -> Unit
) {
    val topGlow = when {
        darkTheme -> Color(0xFF2D241C)
        preset == JournalThemePreset.SUNNY_CITRUS -> Color(0xFFFFD8C2)
        else -> CozyPalette.ApricotFixed.copy(alpha = 0.72f)
    }
    val bottomGlow = when {
        darkTheme -> Color(0xFF1F2430)
        preset == JournalThemePreset.SUNNY_CITRUS -> Color(0xFFD5FAF0)
        else -> CozyPalette.DuskPeriwinkle.copy(alpha = 0.75f)
    }
    val base = MaterialTheme.colorScheme.background
    val infinite = rememberInfiniteTransition(label = "auraFloat")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraDrift"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(base)
            .background(
                Brush.radialGradient(
                    colors = listOf(topGlow, Color.Transparent),
                    center = Offset(110f + drift * 180f, 130f + drift * 90f),
                    radius = 760f + drift * 80f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(bottomGlow, Color.Transparent),
                    center = Offset(940f - drift * 160f, 1740f - drift * 110f),
                    radius = 860f + drift * 90f
                )
            ),
        content = content
    )
}

@Composable
fun LiquidGlassCard(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    containerColor: Color = if (darkTheme) CozyPalette.MidnightSurface.copy(alpha = 0.88f)
    else Color.White.copy(alpha = 0.86f),
    borderColor: Color = if (darkTheme) CozyPalette.OutlineSoft.copy(alpha = 0.16f)
    else CozyPalette.OutlineSoft.copy(alpha = 0.45f),
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (darkTheme) 2.dp else 4.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}
