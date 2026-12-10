package com.pulsedeck.app.ui.workout

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsedeck.app.session.SessionState
import com.pulsedeck.app.session.phaseLabel
import com.pulsedeck.app.ui.components.SegmentStrip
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

    KeepScreenOnWithLightSystemBars()
    // The session starts asynchronously, so only leave once a workout was shown and then ended.
    var seenWorkout by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state == null) {
        if (state != null) seenWorkout = true else if (seenWorkout) onExit()
    }
    val current = state ?: return

    Column(
        Modifier
            .fillMaxSize()
            .background(PulseColors.Night)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        if (current.snapshot.status == TimerStatus.FINISHED) {
            FinishedSummary(current, settings.unit, onDone = { viewModel.stop() })
        } else {
            TopRow(current, onClose = { confirmStop = true })
            Spacer(Modifier.height(16.dp))
            val s = current.snapshot
            SegmentStrip(
                s.segments,
                height = 22.dp,
                progress = (s.elapsedMs.toFloat() / s.plannedTotalMs.coerceAtLeast(1)).coerceIn(0f, 1f),
                description = "Workout progress",
            )
            // adaptive skill: side-by-side on wide windows (tablets, landscape, unfolded foldables).
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                if (maxWidth >= 600.dp) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { PhaseBlock(current, settings.unit) }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Details(current, settings.unit)
                            Controls(current, viewModel::skip, viewModel::togglePause)
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Spacer(Modifier.height(24.dp))
                        PhaseBlock(current, settings.unit)
                        Details(current, settings.unit)
                        Spacer(Modifier.weight(1f))
                        Controls(current, viewModel::skip, viewModel::togglePause)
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
private fun TopRow(state: SessionState, onClose: () -> Unit) {
    val s = state.snapshot
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "End workout", tint = Color.White) }
        val round = s.segment?.round ?: 0
        Text(
            if (round > 0) "Round $round of ${s.projectedRounds}" else state.config.name,
            color = PulseColors.NightSoft,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        Text("${Format.duration(s.elapsedMs)} / ${Format.duration(s.plannedTotalMs)}", color = PulseColors.NightSoft, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun ColumnScope.PhaseBlock(state: SessionState, unit: DistanceUnit) {
    val s = state.snapshot
    val segment = s.segment ?: return
    val color by animateColorAsState(phaseColor(segment.type), label = "phase")
    val treadmill = (state.config.goal as? Goal.Distance)?.source as? DistanceSource.Treadmill
    val label = buildString {
        append(phaseLabel(segment.type, state.config))
        if (treadmill != null && segment.type != PhaseType.PREPARE) {
            val speed = treadmill.speedFor(segment.type) * 1_000 / unit.meters
            append(" · %.1f %s".format(speed, if (unit == DistanceUnit.MILES) "mph" else "km/h"))
        }
        if (s.status == TimerStatus.PAUSED) append(" · paused")
    }
    Text(label, color = color, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
    Text(
        Format.countdown(s.segmentRemainingMs),
        style = CountdownStyle,
        color = if (s.status == TimerStatus.PAUSED) PulseColors.NightSoft else Color.White,
        // Announce phase changes to TalkBack users without reading every second.
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        maxLines = 1,
    )
    if (state.waitingForGps) {
        Text("Waiting for GPS. Time still counts; distance starts when a fix arrives.", color = PulseColors.WorkPale, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Details(state: SessionState, unit: DistanceUnit) {
    val s = state.snapshot
    val distance = s.distanceMeters
    val goal = s.goalMeters
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (distance != null && goal != null) {
            Tile("Distance", Format.distance(distance, unit), Modifier.weight(1f))
            Tile("To goal", Format.distance((goal - distance).coerceAtLeast(0.0), unit), Modifier.weight(1f))
        } else {
            Tile("Elapsed", Format.duration(s.elapsedMs), Modifier.weight(1f))
            Tile("Left", Format.duration(s.plannedTotalMs - s.elapsedMs), Modifier.weight(1f))
        }
    }
    s.next?.let { next ->
        Row(
            Modifier
                .fillMaxWidth()
                .background(PulseColors.NightRaised, RoundedCornerShape(14.dp))
                .padding(14.dp),
        ) {
            Text("Up next", color = PulseColors.NightSoft, modifier = Modifier.weight(1f))
            Text(
                "${phaseLabel(next.type, state.config)} ${Format.duration(next.durationMs)}",
                color = if (next.type == PhaseType.WORK) PulseColors.WorkPale else PulseColors.RestPale,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(PulseColors.NightRaised, RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text(label, color = PulseColors.NightSoft, style = MaterialTheme.typography.bodySmall)
        Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun Controls(state: SessionState, onSkip: () -> Unit, onTogglePause: () -> Unit) {
    val paused = state.snapshot.status == TimerStatus.PAUSED
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onSkip,
            modifier = Modifier.weight(1f).height(60.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PulseColors.NightRaised, contentColor = Color.White),
        ) { Text("Skip", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        Button(
            onClick = onTogglePause,
            modifier = Modifier.weight(2f).height(60.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PulseColors.Work, contentColor = PulseColors.Ink),
        ) { Text(if (paused) "Resume" else "Pause", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
private fun ColumnScope.FinishedSummary(state: SessionState, unit: DistanceUnit, onDone: () -> Unit) {
    val s = state.snapshot
    Spacer(Modifier.weight(1f))
    Text("Workout complete", color = PulseColors.Work, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
    Text(state.config.name, color = Color.White, style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Tile("Time", Format.duration(s.elapsedMs), Modifier.weight(1f))
        s.distanceMeters?.let { Tile("Distance", Format.distance(it, unit), Modifier.weight(1f)) }
        Tile("Rounds", s.segments.maxOfOrNull { it.round }?.toString() ?: "0", Modifier.weight(1f))
    }
    Spacer(Modifier.height(16.dp))
    SegmentStrip(s.segments, height = 22.dp, description = "Completed workout")
    Spacer(Modifier.weight(1f))
    Button(
        onClick = onDone,
        modifier = Modifier.fillMaxWidth().height(60.dp).padding(bottom = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PulseColors.Work, contentColor = PulseColors.Ink),
    ) { Text("Done", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
}

/** The workout screen is always dark: keep the display awake and make the status bar icons light. */
@Composable
private fun KeepScreenOnWithLightSystemBars() {
    val view = LocalView.current
    val window = LocalActivity.current?.window
    DisposableEffect(view, window) {
        view.keepScreenOn = true
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val wasLight = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            view.keepScreenOn = false
            if (wasLight != null) {
                controller.isAppearanceLightStatusBars = wasLight
                controller.isAppearanceLightNavigationBars = wasLight
            }
        }
    }
}
