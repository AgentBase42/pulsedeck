package com.pulsedeck.app.ui.workout

import androidx.compose.animation.animateColorAsState
import com.pulsedeck.app.ui.theme.PhaseLabelStyle
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsedeck.app.data.WorkoutStyle
import com.pulsedeck.app.session.SessionState
import com.pulsedeck.app.session.phaseLabel
import com.pulsedeck.app.ui.theme.CountdownStyle
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.app.ui.theme.phaseColor
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.DistanceUnit
import com.pulsedeck.core.timer.Format
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.PhaseType
import com.pulsedeck.core.timer.TimerStatus

@Composable
fun WorkoutScreen(onExit: () -> Unit, viewModel: WorkoutViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var confirmStop by rememberSaveable { mutableStateOf(false) }

    KeepScreenOn()
    // The session starts asynchronously, so only leave once a workout was shown and then ended.
    var seenWorkout by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state == null) {
        if (state != null) seenWorkout = true else if (seenWorkout) onExit()
    }
    val current = state ?: return

    if (current.snapshot.status == TimerStatus.FINISHED) {
        FinishScreen(current, settings.unit, onSaveStats = viewModel::saveStats, onDone = viewModel::stop)
    } else if (settings.workoutStyle == WorkoutStyle.FLOOD) {
        PhaseFloodWorkout(
            current,
            settings.unit,
            onSkip = viewModel::skip,
            onTogglePause = viewModel::togglePause,
            onStop = { confirmStop = true },
            onSwitchStyle = viewModel::toggleStyle,
        )
    } else Column(
        Modifier
            .fillMaxSize()
            .background(PulseColors.Canvas)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        run {
            TopRow(current, onClose = { confirmStop = true }, onSwitchStyle = viewModel::toggleStyle)
            // adaptive skill: ring beside the details on wide windows (tablets, landscape, foldables).
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                if (maxWidth >= 600.dp) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { PulseRing(current, settings.unit, Modifier.fillMaxHeight(0.9f)) }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Details(current, settings.unit)
                            Controls(current, viewModel::skip, viewModel::togglePause, onStop = { confirmStop = true })
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        PulseRing(current, settings.unit, Modifier.padding(top = 8.dp).fillMaxWidth(0.86f))
                        Details(current, settings.unit)
                        Spacer(Modifier.weight(1f))
                        Controls(current, viewModel::skip, viewModel::togglePause, onStop = { confirmStop = true })
                    }
                }
            }
        }
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("End workout?") },
            text = { Text("Your progress on this workout won't be kept.") },
            confirmButton = { TextButton(onClick = { confirmStop = false; viewModel.stop() }) { Text("End workout") } },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep going") } },
        )
    }
}

@Composable
private fun TopRow(state: SessionState, onClose: () -> Unit, onSwitchStyle: () -> Unit) {
    val s = state.snapshot
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "End workout", tint = PulseColors.Ink) }
        val round = s.segment?.round ?: 0
        Text(
            if (round > 0) "${state.config.name} · Round $round of ${s.projectedRounds}" else state.config.name,
            color = PulseColors.InkSoft,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSwitchStyle) {
            Icon(Icons.Filled.Palette, contentDescription = "Switch to Phase Flood screen", tint = PulseColors.InkSoft)
        }
    }
}

/** Design option 1's centrepiece: a glowing ring that drains as the phase runs, with the countdown inside. */
@Composable
private fun PulseRing(state: SessionState, unit: DistanceUnit, modifier: Modifier = Modifier) {
    val s = state.snapshot
    val segment = s.segment ?: return
    val color by animateColorAsState(phaseColor(segment.type), label = "phase")
    val paused = s.status == TimerStatus.PAUSED
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.055f
            val inset = stroke / 2 + size.minDimension * 0.04f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(PulseColors.SurfaceHigh, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            val sweep = 360f * (1f - s.segmentProgress)
            // Soft glow: the same arc drawn wider and faint underneath.
            drawArc(color.copy(alpha = 0.18f), -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke * 2.4f, cap = StrokeCap.Round))
            drawArc(color, -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                phaseLabel(segment, state.config).uppercase() + if (paused) " · PAUSED" else "",
                color = color,
                style = PhaseLabelStyle,
                // TalkBack announces each new phase; the countdown itself is not a live region, or it would talk every second.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            // Auto-sized so large system font sizes still fit inside the ring.
            BasicText(
                Format.countdown(s.segmentRemainingMs),
                style = CountdownStyle.copy(color = if (paused) PulseColors.InkSoft else PulseColors.Ink, textAlign = TextAlign.Center),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 40.sp, maxFontSize = CountdownStyle.fontSize, stepSize = 4.sp),
                modifier = Modifier.fillMaxWidth(0.72f),
            )
            Text(
                phaseSubline(state, unit),
                color = PulseColors.InkSoft,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** The line under the countdown: treadmill speed and what comes next. Shared by both workout screens. */
internal fun phaseSubline(state: SessionState, unit: DistanceUnit): String {
    val s = state.snapshot
    val segment = s.segment ?: return ""
    val treadmill = (state.config.goal as? Goal.Distance)?.source as? DistanceSource.Treadmill
    val next = s.next
    val heart = state.heartRate?.let { "$it bpm · " } ?: ""
    return heart + when {
        treadmill != null && segment.type != PhaseType.PREPARE -> {
            val speed = treadmill.speedFor(segment.type) * 1_000 / unit.meters
            "%.1f %s".format(speed, if (unit == DistanceUnit.MILES) "mph" else "km/h") +
                (next?.let { " · next ${phaseLabel(it, state.config).lowercase()} ${Format.duration(it.durationMs)}" } ?: "")
        }
        next != null -> "Next: ${phaseLabel(next, state.config).lowercase()} ${Format.duration(next.durationMs)}"
        else -> "Last one"
    }
}

@Composable
private fun Details(state: SessionState, unit: DistanceUnit) {
    val s = state.snapshot
    val distance = s.distanceMeters
    val goal = s.goalMeters
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.waitingForGps) {
            Text("Waiting for GPS. Time still counts; distance starts when a fix arrives.", color = PulseColors.BlueSoft, style = MaterialTheme.typography.bodyMedium)
        }
        val (label, value, progress) = if (distance != null && goal != null) {
            Triple("Distance", "${"%.2f".format(distance / unit.meters)} / ${Format.distance(goal, unit)}", s.goalProgress ?: 0f)
        } else {
            Triple("Workout", "${Format.duration(s.elapsedMs)} / ${Format.duration(s.plannedTotalMs)}", (s.elapsedMs.toFloat() / s.plannedTotalMs.coerceAtLeast(1)))
        }
        Row {
            Text(label, color = PulseColors.InkSoft, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(value, color = PulseColors.Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(PulseShapes.Pill).background(PulseColors.SurfaceHigh)) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(10.dp).clip(PulseShapes.Pill).background(PulseColors.Lime))
        }
        Row {
            Text("Elapsed ${Format.duration(s.elapsedMs)}", color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text("Left ${Format.duration(s.plannedTotalMs - s.elapsedMs)}", color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Stop · big Pause · Skip, as round buttons. */
@Composable
private fun Controls(state: SessionState, onSkip: () -> Unit, onTogglePause: () -> Unit, onStop: () -> Unit) {
    val paused = state.snapshot.status == TimerStatus.PAUSED
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(onClick = onStop, size = 64.dp, description = "End workout") { Icon(Icons.Filled.Stop, null) }
        FilledIconButton(
            onClick = onTogglePause,
            modifier = Modifier.size(88.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = PulseColors.Lime, contentColor = PulseColors.Canvas),
        ) {
            Icon(
                if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = if (paused) "Resume" else "Pause",
                modifier = Modifier.size(36.dp),
            )
        }
        RoundButton(onClick = onSkip, size = 64.dp, description = "Skip to next phase") { Icon(Icons.Filled.SkipNext, null) }
    }
}

@Composable
private fun RoundButton(onClick: () -> Unit, size: Dp, description: String, icon: @Composable () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.size(size).semantics { contentDescription = description },
        border = BorderStroke(1.dp, PulseColors.BorderStrong),
        colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = PulseColors.Surface, contentColor = PulseColors.Ink),
    ) { icon() }
}

/** Keeps the display awake for the whole workout. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
