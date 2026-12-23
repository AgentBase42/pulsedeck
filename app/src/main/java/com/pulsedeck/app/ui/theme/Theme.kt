package com.pulsedeck.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pulsedeck.app.R
import com.pulsedeck.core.timer.PhaseType

/*
 * Design option 1, "Pulse Ring": a dark, low-glare UI with a glowing progress ring.
 * Lime means work, blue means rest. Built for low light and quick glances mid-set.
 */
object PulseColors {
    val Canvas = Color(0xFF07080A)
    val Surface = Color(0xFF15181C)
    val SurfaceHigh = Color(0xFF1C2027)
    val Border = Color(0xFF23262B)
    val BorderStrong = Color(0xFF2A2E34)
    val Ink = Color(0xFFF2F4F5)
    val InkSoft = Color(0xFFA3A9B0)
    val Lime = Color(0xFFC6F432)
    val LimeDeep = Color(0xFF2B3A10)
    val LimeWash = Color(0xFF10140A)
    val Blue = Color(0xFF3D8BFF)
    val BlueSoft = Color(0xFF8DB8FF)
    val Prepare = Color(0xFF8A919A)
    /** Text field borders. At least 4:1 on every surface, because the border is what shows where to type. */
    val FieldBorder = Color(0xFF7A828C)
    /** Hairline around the Quick Tabata hero card. */
    val LimeEdge = Color(0xFF2F3A17)
}

fun phaseColor(type: PhaseType): Color = when (type) {
    PhaseType.WORK -> PulseColors.Lime
    PhaseType.REST, PhaseType.SET_REST -> PulseColors.Blue
    PhaseType.WARMUP, PhaseType.COOLDOWN -> PulseColors.BlueSoft
    PhaseType.PREPARE -> PulseColors.Prepare
}

/*
 * Optional "Phase Flood" workout screen (from design option 2): the whole screen
 * takes the phase colour so the phase reads from across the room.
 */
object FloodColors {
    // White text on this is 4.8:1, so small labels pass WCAG AA.
    val Work = Color(0xFFD63324)
    val Rest = Color(0xFF0F7C78)
    val Easy = Color(0xFFFFD23F)
    val Prepare = Color(0xFF141414)
    val Light = Color(0xFFFFFFFF)
    val Dark = Color(0xFF141414)
}

fun floodColor(type: PhaseType): Color = when (type) {
    PhaseType.WORK -> FloodColors.Work
    PhaseType.REST, PhaseType.SET_REST -> FloodColors.Rest
    PhaseType.WARMUP, PhaseType.COOLDOWN -> FloodColors.Easy
    PhaseType.PREPARE -> FloodColors.Prepare
}

/** Text colour on top of [floodColor]: dark on the yellow warm-up/cool-down, white elsewhere. */
fun floodInk(type: PhaseType): Color =
    if (type == PhaseType.WARMUP || type == PhaseType.COOLDOWN) FloodColors.Dark else FloodColors.Light

/** Condensed display face for every big number (Barlow Condensed, OFL). */
val Condensed = FontFamily(
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
)

private val Scheme = darkColorScheme(
    primary = PulseColors.Lime,
    onPrimary = PulseColors.Canvas,
    primaryContainer = PulseColors.LimeDeep,
    onPrimaryContainer = PulseColors.Lime,
    secondary = PulseColors.Blue,
    onSecondary = PulseColors.Canvas,
    secondaryContainer = PulseColors.SurfaceHigh,
    onSecondaryContainer = PulseColors.Ink,
    tertiary = PulseColors.Blue,
    background = PulseColors.Canvas,
    onBackground = PulseColors.Ink,
    surface = PulseColors.Canvas,
    onSurface = PulseColors.Ink,
    surfaceVariant = PulseColors.Surface,
    onSurfaceVariant = PulseColors.InkSoft,
    surfaceContainerLowest = PulseColors.Canvas,
    surfaceContainerLow = PulseColors.Surface,
    surfaceContainer = PulseColors.Surface,
    surfaceContainerHigh = PulseColors.SurfaceHigh,
    surfaceContainerHighest = PulseColors.SurfaceHigh,
    outline = PulseColors.FieldBorder,
    outlineVariant = PulseColors.Border,
)

private val Base = Typography()

val PulseTypography = Base.copy(
    displayLarge = Base.displayLarge.copy(fontFamily = Condensed, fontWeight = FontWeight.ExtraBold),
    displayMedium = Base.displayMedium.copy(fontFamily = Condensed, fontWeight = FontWeight.ExtraBold),
    headlineLarge = Base.headlineLarge.copy(fontFamily = Condensed, fontWeight = FontWeight.ExtraBold),
    headlineMedium = Base.headlineMedium.copy(fontFamily = Condensed, fontWeight = FontWeight.ExtraBold),
    headlineSmall = Base.headlineSmall.copy(fontFamily = Condensed, fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.Bold),
)

/** The giant countdown digits inside the ring. Tabular so the number doesn't wobble as it ticks. */
val CountdownStyle = TextStyle(
    fontFamily = Condensed,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 96.sp,
    lineHeight = 96.sp,
    fontFeatureSettings = "tnum",
)

/** Big figures on cards: "20 / 10 × 8", "3.50 km", "24:57". */
val FigureStyle = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, fontFeatureSettings = "tnum")

/** Text on big pill buttons (Start, Done, Unlock Pro). */
val ButtonLabelStyle = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)

/** Phase name above the countdown ("WORK", "REST"). */
val PhaseLabelStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 0.5.sp)

/** Big figure sizes, so screens pick a role instead of a number. */
object FigureSize {
    val Tile = 28.sp
    val Hero = 44.sp
}

/**
 * Shape lock: one radius per role. Cards and grouped surfaces 20, tiles and inner rows 16,
 * progress bars and buttons fully rounded.
 */
object PulseShapes {
    val Card = RoundedCornerShape(20.dp)
    val Tile = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(percent = 50)
}

@Composable
fun PulseDeckTheme(content: @Composable () -> Unit) {
    // Always dark: the design is built around a low-glare canvas for workouts in any light.
    MaterialTheme(colorScheme = Scheme, typography = PulseTypography, content = content)
}
