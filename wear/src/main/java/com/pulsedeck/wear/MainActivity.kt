package com.pulsedeck.wear

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.CompactButton
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.pulsedeck.core.timer.Format
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PhaseType
import com.pulsedeck.core.timer.PlanBuilder
import com.pulsedeck.core.timer.Segment
import com.pulsedeck.core.timer.TimerStatus
import com.pulsedeck.core.wire.WireLogEntry
import kotlinx.coroutines.launch

private val LIME = Color(0xFFC6F432)
private val BLUE = Color(0xFF3D8BFF)
private val BLUE_SOFT = Color(0xFF8DB8FF)
private val GREY = Color(0xFF8A919A)

private fun phaseColor(type: PhaseType) = when (type) {
    PhaseType.WORK -> LIME
    PhaseType.REST, PhaseType.SET_REST -> BLUE
    PhaseType.WARMUP, PhaseType.COOLDOWN -> BLUE_SOFT
    PhaseType.PREPARE -> GREY
}

private fun label(segment: Segment, config: IntervalConfig): String = segment.label?.takeIf { it.isNotBlank() } ?: when (segment.type) {
    PhaseType.PREPARE -> "Get ready"
    PhaseType.WARMUP -> "Warm-up"
    PhaseType.WORK -> if (config.goal is com.pulsedeck.core.timer.Goal.Distance) "Run" else "Work"
    PhaseType.REST -> config.restLabel.ifBlank { if (config.goal is com.pulsedeck.core.timer.Goal.Distance) "Walk" else "Rest" }
    PhaseType.SET_REST -> "Set rest"
    PhaseType.COOLDOWN -> "Cool-down"
}

/** PulseDeck on Wear OS: pick a workout, run it on the wrist, and it lands in the phone's log. */
class MainActivity : ComponentActivity() {

    private lateinit var data: WatchData
    private lateinit var timer: WatchTimer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        data = WatchData(applicationContext)
        timer = WatchTimer(applicationContext, lifecycleScope)
        lifecycleScope.launch { data.load() }
        setContent { MaterialTheme { WatchApp(data, timer, ::keepScreenOn) } }
    }

    override fun onResume() {
        super.onResume()
        data.listen()
    }

    override fun onPause() {
        super.onPause()
        data.stopListening()
    }

    private fun keepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun WatchApp(data: WatchData, timer: WatchTimer, keepScreenOn: (Boolean) -> Unit) {
    val session by timer.session.collectAsStateWithLifecycle()
    LaunchedEffect(session != null) { keepScreenOn(session != null) }
    val current = session
    when {
        current == null -> WorkoutList(data, onStart = timer::start)
        current.snapshot.status == TimerStatus.FINISHED -> Finished(current, data, onDone = timer::stop)
        else -> Running(current, timer)
    }
}

@Composable
private fun WorkoutList(data: WatchData, onStart: (IntervalConfig) -> Unit) {
    val workouts by data.workouts.collectAsStateWithLifecycle()
    val listState = rememberScalingLazyListState()
    Scaffold(timeText = { TimeText() }, positionIndicator = { PositionIndicator(listState) }) {
        ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            item { ListHeader { Text("PulseDeck", color = LIME, fontWeight = FontWeight.Bold) } }
            items(workouts) { w ->
                Chip(
                    onClick = { onStart(w) },
                    label = { Text(w.name, maxLines = 1) },
                    secondaryLabel = {
                        Text(
                            (if (w.goal is com.pulsedeck.core.timer.Goal.Distance) "≈ " else "") +
                                Format.duration(PlanBuilder.build(w).totalDurationMs),
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Running(session: WatchSession, timer: WatchTimer) {
    val s = session.snapshot
    val segment = s.segment ?: return
    val color = phaseColor(segment.type)
    val paused = s.status == TimerStatus.PAUSED
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = 1f - s.segmentProgress,
            modifier = Modifier.fillMaxSize().padding(2.dp),
            indicatorColor = color,
            trackColor = Color(0xFF1C2027),
            strokeWidth = 8.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label(segment, session.config).uppercase() + if (paused) " · PAUSED" else "", color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Text(Format.countdown(s.segmentRemainingMs), fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = if (paused) GREY else Color.White)
            if (segment.round > 0) Text("Round ${segment.round}/${s.projectedRounds}", fontSize = 12.sp, color = GREY)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactButton(onClick = timer::stop, colors = ButtonDefaults.secondaryButtonColors()) {
                    Icon(Icons.Filled.Stop, contentDescription = "End workout")
                }
                CompactButton(onClick = timer::togglePause, colors = ButtonDefaults.primaryButtonColors(backgroundColor = LIME)) {
                    Icon(
                        if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = if (paused) "Resume" else "Pause",
                        tint = Color.Black,
                    )
                }
                CompactButton(onClick = timer::skip, colors = ButtonDefaults.secondaryButtonColors()) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Skip to next phase")
                }
            }
        }
    }
}

@Composable
private fun Finished(session: WatchSession, data: WatchData, onDone: () -> Unit) {
    val s = session.snapshot
    val scope = rememberCoroutineScope()
    var sent by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        sent = data.sendToPhoneLog(
            WireLogEntry(
                name = session.config.name,
                kind = if (session.config.goal is com.pulsedeck.core.timer.Goal.Distance) "TREADMILL" else "WORKOUT",
                finishedAt = System.currentTimeMillis(),
                durationMs = s.elapsedMs,
                rounds = s.segments.maxOfOrNull { it.round } ?: 0,
                distanceMeters = s.distanceMeters,
            ),
        )
    }
    val t = celebrationClock()
    // The total counts up from zero while the burst plays, then holds.
    val shownMs = (s.elapsedMs * easeOut(((t - 0.5f) / 1.0f).coerceIn(0f, 1f))).toLong()
    // The title runs through the palette as it pops in, then settles on lime.
    val titleColors = CELEBRATION_COLORS.dropLast(1) + LIME
    val colorPhase = (t / 0.3f).coerceAtMost(titleColors.size - 1f)
    val i = colorPhase.toInt().coerceAtMost(titleColors.size - 2)
    val titleColor = lerp(titleColors[i], titleColors[i + 1], (colorPhase - i).coerceIn(0f, 1f))
    val late = ((t - 1.3f) / 0.4f).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Celebration(t, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                "Congrats!",
                color = titleColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.graphicsLayer { popScale(t, 0.1f).let { scaleX = it; scaleY = it } },
            )
            Text(
                session.config.name,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.graphicsLayer { alpha = ((t - 0.5f) / 0.4f).coerceIn(0f, 1f) },
            )
            Text(Format.duration(shownMs), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(
                when (sent) {
                    null -> "Saving to phone…"
                    true -> "Saved to your phone log"
                    false -> "Phone not connected"
                },
                fontSize = 11.sp,
                color = GREY,
                modifier = Modifier.graphicsLayer { alpha = late },
            )
            CompactButton(
                onClick = { scope.launch { onDone() } },
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(48.dp)
                    .graphicsLayer { popScale(t, 1.3f).let { scaleX = it; scaleY = it } },
                colors = ButtonDefaults.primaryButtonColors(backgroundColor = LIME),
            ) {
                Icon(Icons.Filled.Check, contentDescription = "Done", tint = Color.Black)
            }
        }
    }
}
