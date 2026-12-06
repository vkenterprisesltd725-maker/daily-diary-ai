package com.dailydiary.app.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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
    val MidnightText = Color(0xFFF6F0EC)
    val WhatsAppGreen = Color(0xFF25D366)
    val SuccessGreen = Color(0xFF2E7D5B)
}

private val MidnightDarkColors = darkColorScheme(
    primary = CozyPalette.AntiqueGold,
    onPrimary = Color(0xFF251A07),
    secondary = Color(0xFFD6C4A7),
    tertiary = Color(0xFFC0C6D9),
    background = CozyPalette.MidnightCanvas,
    surface = CozyPalette.MidnightSurface,
    onBackground = CozyPalette.MidnightText,
    onSurface = CozyPalette.MidnightText,
    outline = Color(0xFF8C8378),
    error = CozyPalette.MarginCrimson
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
            secondary = CozyPalette.CitrusAccent,
            background = CozyPalette.CitrusCanvas,
            surface = Color.White,
            onBackground = Color(0xFF2D2A26),
            onSurface = Color(0xFF2D2A26),
            outline = Color(0xFFEAE4DB),
            error = CozyPalette.MarginCrimson
        )
        JournalThemePreset.CLASSIC_PAPER -> lightColorScheme(
            primary = CozyPalette.EspressoPrimary,
            onPrimary = Color.White,
            secondary = CozyPalette.UmberSecondary,
            background = CozyPalette.ClassicPaperCanvas,
            surface = Color(0xFFFFF2E0),
            onBackground = Color(0xFF221A0D),
            onSurface = Color(0xFF221A0D),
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
            surface = Color(0xFFF9F2EF),
            onBackground = CozyPalette.InkOnSurface,
            onSurface = CozyPalette.InkOnSurface,
            onSurfaceVariant = CozyPalette.InkVariant,
            outline = CozyPalette.OutlineSoft,
            error = CozyPalette.MarginCrimson
        )
    }

    MaterialTheme(colorScheme = colors, content = content)
}
