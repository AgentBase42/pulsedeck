package com.pulsedeck.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.app.ui.theme.phaseColor
import com.pulsedeck.core.timer.PhaseType
import com.pulsedeck.core.timer.Segment

/**
 * The whole workout as one strip of blocks sized by duration. A trimmed final block is striped so the
 * "we cut this one short to land on your distance" part is visible at a glance.
 *
 * @param progress 0..1 position of the playhead, or null for no playhead.
 */
@Composable
fun SegmentStrip(
    segments: List<Segment>,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    progress: Float? = null,
    dimAfterProgress: Boolean = progress != null,
    playheadColor: Color = Color.White,
    description: String = "Workout timeline",
) {
    val visible = segments.filter { it.type != PhaseType.PREPARE }
    val total = visible.sumOf { it.durationMs }.coerceAtLeast(1L).toFloat()
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description },
    ) {
        val gap = 2.dp.toPx()
        val usable = size.width - gap * (visible.size - 1).coerceAtLeast(0)
        val playheadX = progress?.let { it.coerceIn(0f, 1f) * size.width }
        var x = 0f
        for (segment in visible) {
            val w = (segment.durationMs / total) * usable
            val base = phaseColor(segment.type)
            val dim = dimAfterProgress && playheadX != null && x >= playheadX
            val color = if (dim) base.copy(alpha = 0.3f) else base
            drawRect(color, Offset(x, 0f), Size(w, size.height))
            if (segment.trimmed) {
                // Diagonal hatching inside the block.
                val stripe = PulseColors.WorkPale.copy(alpha = if (dim) 0.3f else 1f)
                clipRect(x, 0f, x + w, size.height) {
                    var sx = x - size.height
                    val step = 8.dp.toPx()
                    while (sx < x + w) {
                        drawLine(stripe, Offset(sx, size.height), Offset(sx + size.height, 0f), strokeWidth = 3.dp.toPx())
                        sx += step
                    }
                }
            }
            x += w + gap
        }
        if (playheadX != null) {
            drawRect(playheadColor, Offset(playheadX - 1.5.dp.toPx(), -4.dp.toPx()), Size(3.dp.toPx(), size.height + 8.dp.toPx()))
        }
    }
}
