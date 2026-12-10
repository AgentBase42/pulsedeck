package com.pulsedeck.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pulsedeck.core.timer.PhaseType

// "Track Bars" direction: run orange and walk blue tell apart by lightness too, not hue alone.
object PulseColors {
    val Ink = Color(0xFF10161F)
    val InkSoft = Color(0xFF4A5462)
    val Paper = Color(0xFFFFFFFF)
    val Mist = Color(0xFFE9EDF2)
    val Night = Color(0xFF10161F)
    val NightRaised = Color(0xFF1C2532)
    val NightSoft = Color(0xFFA8B3C2)
    val Work = Color(0xFFFF7A1A)
    val WorkPale = Color(0xFFFFC59A)
    val Rest = Color(0xFF2F6FE4)
    val RestPale = Color(0xFF7FA6F0)
    val Prepare = Color(0xFF8A94A6)
}

fun phaseColor(type: PhaseType): Color = when (type) {
    PhaseType.WORK -> PulseColors.Work
    PhaseType.REST, PhaseType.SET_REST -> PulseColors.Rest
    PhaseType.WARMUP, PhaseType.COOLDOWN -> PulseColors.RestPale
    PhaseType.PREPARE -> PulseColors.Prepare
}

private val Light = lightColorScheme(
    primary = PulseColors.Ink,
    onPrimary = Color.White,
    secondary = PulseColors.Work,
    onSecondary = PulseColors.Ink,
    tertiary = PulseColors.Rest,
    background = PulseColors.Paper,
    onBackground = PulseColors.Ink,
    surface = PulseColors.Paper,
    onSurface = PulseColors.Ink,
    surfaceVariant = PulseColors.Mist,
    onSurfaceVariant = PulseColors.InkSoft,
    surfaceContainer = PulseColors.Mist,
    outlineVariant = Color(0xFFE3E8EE),
)

private val Dark = darkColorScheme(
    primary = Color.White,
    onPrimary = PulseColors.Ink,
    secondary = PulseColors.Work,
    onSecondary = PulseColors.Ink,
    tertiary = PulseColors.RestPale,
    background = PulseColors.Night,
    onBackground = Color.White,
    surface = PulseColors.Night,
    onSurface = Color.White,
    surfaceVariant = PulseColors.NightRaised,
    onSurfaceVariant = PulseColors.NightSoft,
    surfaceContainer = PulseColors.NightRaised,
    outlineVariant = Color(0xFF2A3544),
)

private val Base = Typography()

val PulseTypography = Base.copy(
    headlineLarge = Base.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.Bold),
)

/** The giant countdown digits. Tabular so the number doesn't wobble as it ticks. */
val CountdownStyle = TextStyle(
    fontWeight = FontWeight.Black,
    fontSize = 120.sp,
    lineHeight = 120.sp,
    letterSpacing = (-3).sp,
    fontFeatureSettings = "tnum",
)

@Composable
fun PulseDeckTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) Dark else Light, typography = PulseTypography, content = content)
}
