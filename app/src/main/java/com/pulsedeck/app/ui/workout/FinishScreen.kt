package com.pulsedeck.app.ui.workout

import androidx.compose.animation.core.Animatable
import com.pulsedeck.app.ui.theme.FigureSize
import com.pulsedeck.app.ui.theme.PhaseLabelStyle
import com.pulsedeck.app.ui.theme.ButtonLabelStyle
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import com.pulsedeck.app.share.ShareCard
import com.pulsedeck.app.share.ShareCardData
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsedeck.app.session.SessionState
import com.pulsedeck.app.ui.log.StatsFields
import com.pulsedeck.app.ui.log.StatsInput
import com.pulsedeck.app.ui.log.StatsInputSaver
import com.pulsedeck.app.ui.theme.FigureStyle
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.core.timer.DistanceUnit
import com.pulsedeck.core.timer.Format

private val CHEERS = listOf(
    "That's one more in the bank.",
    "You showed up and finished. That's the hard part.",
    "Strong work. Your future self says thanks.",
    "Done and dusted. Go grab some water.",
    "Every round counted. Nice job.",
)

/**
 * Shown when the timer ends: confetti, a congrats message, the numbers, and optional stats that go
 * into the workout log (the session already saved the timer data there).
 */
@Composable
internal fun FinishScreen(
    state: SessionState,
    unit: DistanceUnit,
    onSaveStats: (StatsInput) -> Unit,
    onDone: () -> Unit,
) {
    val s = state.snapshot
    var stats by rememberSaveable(stateSaver = StatsInputSaver) { mutableStateOf(StatsInput()) }
    var showStats by rememberSaveable { mutableStateOf(false) }
    val cheer = rememberSaveable { CHEERS.random() }
    val badgeScale = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        badgeScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }

    Box(Modifier.fillMaxSize().background(PulseColors.Canvas)) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            Box(
                Modifier
                    .size(112.dp)
                    .graphicsLayer { scaleX = badgeScale.value; scaleY = badgeScale.value }
                    .background(PulseColors.Lime, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = PulseColors.Canvas, modifier = Modifier.size(64.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "Congrats!",
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 48.sp),
                color = PulseColors.Ink,
                modifier = Modifier.semantics { heading() },
            )
            Text("${state.config.name} complete", color = PulseColors.Lime, style = PhaseLabelStyle)
            Text(cheer, color = PulseColors.InkSoft, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))

            Spacer(Modifier.height(24.dp))
            Row(Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Time", Format.duration(s.elapsedMs), Modifier.weight(1f))
                s.distanceMeters?.let { StatTile("Distance", Format.distance(it, unit), Modifier.weight(1f)) }
                StatTile("Rounds", (s.segments.maxOfOrNull { it.round } ?: 0).toString(), Modifier.weight(1f))
            }

            Spacer(Modifier.height(20.dp))
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .background(PulseColors.Surface, PulseShapes.Card)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Saved to your log", color = PulseColors.Ink, fontWeight = FontWeight.Bold)
                        Text("Add calories, heart rate or notes if you like.", color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!showStats) TextButton(onClick = { showStats = true }) { Text("Add stats", color = PulseColors.Lime) }
                }
                if (showStats) StatsFields(stats, { stats = it }, Modifier.padding(top = 12.dp))
            }

            Spacer(Modifier.weight(1f).height(24.dp))
            val context = LocalContext.current
            OutlinedButton(
                onClick = {
                    ShareCard.share(
                        context,
                        ShareCardData(
                            workoutName = state.config.name,
                            dateLine = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())),
                            stats = buildList {
                                add("Time" to Format.duration(s.elapsedMs))
                                s.distanceMeters?.let { add("Distance" to Format.distance(it, unit)) }
                                add("Rounds" to (s.segments.maxOfOrNull { it.round } ?: 0).toString())
                            },
                        ),
                    )
                },
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().height(56.dp).padding(bottom = 8.dp),
                shape = PulseShapes.Pill,
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, tint = PulseColors.Ink)
                Text("  Share", color = PulseColors.Ink, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = {
                    if (!stats.isEmpty) onSaveStats(stats)
                    onDone()
                },
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().height(60.dp),
                shape = PulseShapes.Pill,
                colors = ButtonDefaults.buttonColors(containerColor = PulseColors.Lime, contentColor = PulseColors.Canvas),
            ) { Text(if (stats.isEmpty) "Done" else "Save and finish", style = ButtonLabelStyle) }
        }
        // Drawn last so it falls over the content; it takes no touches.
        ConfettiBurst(Modifier.fillMaxSize())
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(PulseColors.Surface, PulseShapes.Tile).padding(14.dp)) {
        Text(label, color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall)
        Text(value, color = PulseColors.Ink, style = FigureStyle.copy(fontSize = FigureSize.Tile), maxLines = 1)
    }
}
