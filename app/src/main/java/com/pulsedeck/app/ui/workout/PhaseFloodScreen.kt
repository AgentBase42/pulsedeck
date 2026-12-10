package com.pulsedeck.app.ui.workout

import androidx.compose.animation.animateColorAsState
import com.pulsedeck.app.ui.theme.PhaseLabelStyle
import com.pulsedeck.app.ui.theme.ButtonLabelStyle
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.pulsedeck.app.session.SessionState
import com.pulsedeck.app.session.phaseLabel
import com.pulsedeck.app.ui.theme.Condensed
import com.pulsedeck.app.ui.theme.CountdownStyle
import com.pulsedeck.app.ui.theme.floodColor
import com.pulsedeck.app.ui.theme.floodInk
import com.pulsedeck.core.timer.DistanceUnit
import com.pulsedeck.core.timer.Format
import com.pulsedeck.core.timer.TimerStatus

/** Above this many rounds the per-round bars get too thin, so one progress bar is shown instead. */
private const val MAX_ROUND_BARS = 24

/**
 * Optional workout screen from design option 2, "Phase Flood": the whole screen takes the phase
 * colour and the countdown fills the width, so the phase reads from the floor mid-burpee.
 */
@Composable
internal fun PhaseFloodWorkout(
    state: SessionState,
    unit: DistanceUnit,
    onSkip: () -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onSwitchStyle: () -> Unit,
) {
    val s = state.snapshot
    val segment = s.segment ?: return
    val background by animateColorAsState(floodColor(segment.type), label = "flood")
    val ink by animateColorAsState(floodInk(segment.type), label = "floodInk")
    val paused = s.status == TimerStatus.PAUSED

    Column(
        Modifier
            .fillMaxSize()
            .background(background)
            .safeDrawingPadding()
            .padding(horizontal = 22.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onStop) { Icon(Icons.Filled.Close, contentDescription = "End workout", tint = ink) }
            val round = segment.round
            Text(
                if (round > 0) "Round $round / ${s.projectedRounds}" else state.config.name,
                color = ink,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            val distance = s.distanceMeters
            val goal = s.goalMeters
            Text(
                if (distance != null && goal != null) "${"%.2f".format(distance / unit.meters)} / ${Format.distance(goal, unit)}"
                else "${Format.duration(s.elapsedMs)} / ${Format.duration(s.plannedTotalMs)}",
                color = ink,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
            IconButton(onClick = onSwitchStyle) {
                Icon(Icons.Filled.Palette, contentDescription = "Switch to Pulse Ring screen", tint = ink)
            }
        }
        RoundBars(state, ink, Modifier.padding(top = 6.dp))
        if (state.waitingForGps) {
            Text(
                "Waiting for GPS. Time still counts.",
                color = ink,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        Spacer(Modifier.weight(1f))
        Text(
            phaseLabel(segment, state.config).uppercase(),
            color = ink,
            fontFamily = Condensed,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 64.sp,
            lineHeight = 64.sp,
            maxLines = 1,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        BasicText(
            Format.countdown(s.segmentRemainingMs),
            style = CountdownStyle.copy(color = if (paused) ink.copy(alpha = 0.6f) else ink, lineHeight = 1.em),
            maxLines = 1,
            // Fill the width on any phone; step sizes keep the digits from jittering each second.
            autoSize = TextAutoSize.StepBased(minFontSize = 72.sp, maxFontSize = 220.sp, stepSize = 4.sp),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            if (paused) "Paused" else phaseSubline(state, unit),
            color = ink,
            style = PhaseLabelStyle.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.weight(1.4f))

        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onSkip,
                modifier = Modifier.weight(1f).height(60.dp),
                shape = PulseShapes.Pill,
                border = BorderStroke(2.dp, ink),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ink),
            ) { Text("Skip", style = ButtonLabelStyle) }
            Button(
                onClick = onTogglePause,
                modifier = Modifier.weight(1.4f).height(60.dp),
                shape = PulseShapes.Pill,
                colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = background),
            ) { Text(if (paused) "Resume" else "Pause", style = ButtonLabelStyle) }
        }
    }
}

/** One bar per round: done rounds solid, the current one half-strength, the rest faint. */
@Composable
private fun RoundBars(state: SessionState, ink: Color, modifier: Modifier = Modifier) {
    val s = state.snapshot
    val total = s.projectedRounds
    val current = s.segment?.round ?: 0
    if (total <= 0) return
    val label = "Round $current of $total"
    if (total > MAX_ROUND_BARS) {
        val progress = (s.elapsedMs.toFloat() / s.plannedTotalMs.coerceAtLeast(1)).coerceIn(0f, 1f)
        Box(modifier.fillMaxWidth().height(6.dp).clip(PulseShapes.Pill).background(ink.copy(alpha = 0.3f)).semantics { contentDescription = label }) {
            Box(Modifier.fillMaxWidth(progress).height(6.dp).clip(PulseShapes.Pill).background(ink))
        }
        return
    }
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { i ->
            val round = i + 1
            val alpha = when {
                round < current -> 1f
                round == current -> 0.6f
                else -> 0.25f
            }
            Box(Modifier.weight(1f).height(6.dp).clip(PulseShapes.Pill).background(ink.copy(alpha = alpha)))
        }
    }
}
