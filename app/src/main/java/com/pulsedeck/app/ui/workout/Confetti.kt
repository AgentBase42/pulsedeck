package com.pulsedeck.app.ui.workout

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import com.pulsedeck.app.ui.theme.FloodColors
import com.pulsedeck.app.ui.theme.PulseColors
import kotlin.math.sin
import kotlin.random.Random

private val CONFETTI_COLORS = listOf(PulseColors.Lime, PulseColors.Blue, FloodColors.Work, FloodColors.Easy, FloodColors.Rest, Color.White)
private const val PIECES = 140
private const val DURATION_S = 5f

/** One piece. Positions are fractions of the canvas so the burst scales to any screen. */
private class Piece(rnd: Random) {
    val delay = rnd.nextFloat() * 1.2f
    val startX = rnd.nextFloat()
    val fallSpeed = 0.18f + rnd.nextFloat() * 0.22f
    val drift = (rnd.nextFloat() - 0.5f) * 0.12f
    val swayAmp = 0.01f + rnd.nextFloat() * 0.03f
    val swayFreq = 2f + rnd.nextFloat() * 4f
    val spin = (rnd.nextFloat() - 0.5f) * 900f
    val w = 6f + rnd.nextFloat() * 8f
    val h = 10f + rnd.nextFloat() * 10f
    val color = CONFETTI_COLORS[rnd.nextInt(CONFETTI_COLORS.size)]
}

/**
 * A one-off confetti shower. Time-driven rather than physics-stepped, so a dropped frame never
 * changes where a piece lands. Skipped when the user has turned animations off.
 */
@Composable
fun ConfettiBurst(modifier: Modifier = Modifier, seed: Int = 0) {
    val context = LocalContext.current
    val animationsOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    if (animationsOff) return
    val pieces = remember(seed) { Random(seed).let { rnd -> List(PIECES) { Piece(rnd) } } }
    var t by remember(seed) { mutableFloatStateOf(0f) }
    LaunchedEffect(seed) {
        val start = withFrameNanos { it }
        while (t < DURATION_S) {
            t = withFrameNanos { (it - start) / 1_000_000_000f }
        }
    }
    if (t >= DURATION_S) return
    Canvas(modifier) {
        pieces.forEach { p ->
            val age = t - p.delay
            if (age < 0f) return@forEach
            val y = (-0.05f + p.fallSpeed * age + 0.06f * age * age) * size.height
            if (y > size.height + 40f) return@forEach
            val x = (p.startX + p.drift * age + p.swayAmp * sin(age * p.swayFreq)) * size.width
            // Fade out over the last second so the shower doesn't stop abruptly.
            val alpha = ((DURATION_S - t) / 1f).coerceIn(0f, 1f)
            rotate(p.spin * age, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = alpha),
                    topLeft = Offset(x - p.w * density / 2, y - p.h * density / 2),
                    size = Size(p.w * density, p.h * density * (0.4f + 0.6f * kotlin.math.abs(sin(age * p.swayFreq)))),
                )
            }
        }
    }
}
