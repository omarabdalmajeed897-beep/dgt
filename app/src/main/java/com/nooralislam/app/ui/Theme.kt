package com.nooralislam.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object NoorColors {
    val CreamBg = Color(0xFFFAF8F4)
    val CardLight = Color(0xFFFFFFFF)
    val SurfaceAltLight = Color(0xFFF3EFE6)
    val BorderLight = Color(0xFFE5DEC9)
    val MushafPaperLight = Color(0xFFFCF8EE)

    val DarkBg = Color(0xFF0B1312)
    val DarkSurface = Color(0xFF131F1D)
    val DarkSurfaceAlt = Color(0xFF0E1816)
    val BorderDark = Color(0xFF243734)
    val MushafPaperDark = Color(0xFF111C1A)

    val EmeraldPrimary = Color(0xFF0F5E4D)
    val EmeraldDark = Color(0xFF0B4A3C)
    val EmeraldBright = Color(0xFF34D399)

    val GoldAccent = Color(0xFFB68A35)
    val GoldText = Color(0xFF8B641E)
    val GoldSoft = Color(0xFFFBBF24)

    val TextPrimaryLight = Color(0xFF1C2422)
    val TextSecondaryLight = Color(0xFF5B6864)
    val TextPrimaryDark = Color(0xFFECF1EF)
    val TextSecondaryDark = Color(0xFF9BB0AA)

    val StatusLate = Color(0xFFD97706)
    val StatusMissed = Color(0xFFDC2626)
}

private val LightScheme = lightColorScheme(
    primary = NoorColors.EmeraldPrimary,
    onPrimary = Color.White,
    secondary = NoorColors.GoldAccent,
    onSecondary = Color.White,
    background = NoorColors.CreamBg,
    onBackground = NoorColors.TextPrimaryLight,
    surface = NoorColors.CardLight,
    onSurface = NoorColors.TextPrimaryLight,
    surfaceVariant = NoorColors.SurfaceAltLight,
    onSurfaceVariant = NoorColors.TextSecondaryLight,
    outline = NoorColors.BorderLight
)

private val DarkScheme = darkColorScheme(
    primary = NoorColors.EmeraldBright,
    onPrimary = Color(0xFF062921),
    secondary = NoorColors.GoldSoft,
    onSecondary = Color(0xFF231702),
    background = NoorColors.DarkBg,
    onBackground = NoorColors.TextPrimaryDark,
    surface = NoorColors.DarkSurface,
    onSurface = NoorColors.TextPrimaryDark,
    surfaceVariant = NoorColors.DarkSurfaceAlt,
    onSurfaceVariant = NoorColors.TextSecondaryDark,
    outline = NoorColors.BorderDark
)

@Composable
fun NoorAlIslamTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content
    )
}
