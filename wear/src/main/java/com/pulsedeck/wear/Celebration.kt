package com.pulsedeck.wear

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Pulse Ring lime and blue plus the Phase Flood colours, so the finish uses the whole palette. */
internal val CELEBRATION_COLORS = listOf(
    Color(0xFFC6F432), Color(0xFF3D8BFF), Color(0xFFE8402F), Color(0xFFFFD23F), Color(0xFF19B5AE), Color.White,
)

/** How long the burst runs. After this the screen holds still, which keeps the watch battery happy. */
internal const val CELEBRATION_S = 3.2f

/** True when the user turned system animations off; the screen then shows its final state at once. */
@Composable
internal fun animationsOff(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Seconds since first composition, stopping at [CELEBRATION_S]. Jumps straight to the end when animations are off. */
@Composable
internal fun celebrationClock(): Float {
    val off = animationsOff()
    var t by remember { mutableFloatStateOf(if (off) CELEBRATION_S else 0f) }
    LaunchedEffect(Unit) {
        if (off) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (t < CELEBRATION_S) t = withFrameNanos { ((it - start) / 1_000_000_000f).coerceAtMost(CELEBRATION_S) }
    }
    return t
}

/** One confetti piece shot out from the centre. Angles and speeds are fixed up front so frames never drift. */
private class Shard(rnd: Random) {
    val angle = rnd.nextFloat() * 2f * PI.toFloat()
    val speed = 0.55f + rnd.nextFloat() * 0.6f // screen radii per second
    val delay = rnd.nextFloat() * 0.25f
    val spin = (rnd.nextFloat() - 0.5f) * 1080f
    val w = 4f + rnd.nextFloat() * 4f
    val h = 7f + rnd.nextFloat() * 7f
    val color = CELEBRATION_COLORS[rnd.nextInt(CELEBRATION_COLORS.size)]
}

/**
 * The finish burst, built for a round screen: a colour halo sweeps around the bezel, three shock
 * rings pulse out from the middle, and confetti fans out radially and falls. Time-driven, so a slow
 * frame never changes the picture, only skips part of it.
 */
@Composable
fun Celebration(t: Float, modifier: Modifier = Modifier) {
    val shards = remember { Random(7).let { rnd -> List(72) { Shard(rnd) } } }
    Canvas(modifier) {
        val r = min(size.width, size.height) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)

        // Halo: a sweep-gradient ring that draws itself around the bezel, then turns slowly.
        val halo = Brush.sweepGradient(CELEBRATION_COLORS.dropLast(1) + CELEBRATION_COLORS.first(), center = c)
        val haloWidth = r * 0.07f
        val reveal = (t / 0.7f).coerceIn(0f, 1f)
        rotate(-90f + t * 40f, pivot = c) {
            drawArc(
                brush = halo,
                startAngle = 0f,
                sweepAngle = 360f * easeOut(reveal),
                useCenter = false,
                topLeft = Offset(c.x - r + haloWidth / 2, c.y - r + haloWidth / 2),
                size = Size(2 * r - haloWidth, 2 * r - haloWidth),
                style = Stroke(width = haloWidth),
            )
        }

        // Shock rings: lime, blue, yellow, each a little later, growing and fading.
        listOf(0f to CELEBRATION_COLORS[0], 0.18f to CELEBRATION_COLORS[1], 0.36f to CELEBRATION_COLORS[3]).forEach { (start, color) ->
            val p = ((t - start) / 0.9f).coerceIn(0f, 1f)
            if (p in 0.001f..0.999f) {
                drawCircle(
                    color = color.copy(alpha = 1f - p),
                    radius = r * 0.15f + r * 0.85f * easeOut(p),
                    center = c,
                    style = Stroke(width = r * 0.05f * (1f - p) + 1f),
                )
            }
        }

        // Confetti: out from the centre, then gravity takes over; fades over the last 0.8 s.
        val fade = ((CELEBRATION_S - t) / 0.8f).coerceIn(0f, 1f)
        if (fade > 0f) shards.forEach { s ->
            val age = t - s.delay
            if (age <= 0f) return@forEach
            val travel = s.speed * r * (1f - kotlin.math.exp(-2.2f * age)) / 1.1f
            val x = c.x + cos(s.angle) * travel
            val y = c.y + sin(s.angle) * travel + 0.45f * r * age * age
            rotate(s.spin * age, pivot = Offset(x, y)) {
                drawRect(
                    color = s.color.copy(alpha = fade),
                    topLeft = Offset(x - s.w * density / 2, y - s.h * density / 2),
                    size = Size(s.w * density, s.h * density),
                )
            }
        }
    }
}

internal fun easeOut(p: Float): Float = 1f - (1f - p) * (1f - p) * (1f - p)

/** A damped spring from 0: overshoots to about 1.16, then settles at 1. */
internal fun popScale(t: Float, start: Float = 0f): Float {
    val p = ((t - start) / 0.7f).coerceIn(0f, 1f)
    if (p >= 1f) return 1f
    return 1f - kotlin.math.exp(-6f * p) * cos(10f * p)
}
