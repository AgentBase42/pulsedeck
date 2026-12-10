package com.pulsedeck.app.ui.home

import androidx.compose.foundation.background
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulsedeck.app.data.Preset
import com.pulsedeck.app.data.Presets
import com.pulsedeck.app.data.WeeklyProgress
import com.pulsedeck.app.ui.theme.FigureStyle
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.core.timer.Format
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PlanBuilder

/** This week's count against the goal, one dot per workout, plus the week streak. */
@Composable
internal fun WeeklyGoalCard(weekly: WeeklyProgress, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PulseShapes.Card)
            .background(PulseColors.Surface)
            .clickable(onClickLabel = "Open workout log", onClick = onClick)
            .padding(18.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("This week", style = MaterialTheme.typography.labelLarge, color = PulseColors.InkSoft)
                Text(
                    "${weekly.doneThisWeek} of ${weekly.goal} workouts",
                    style = FigureStyle,
                    color = if (weekly.goalMet) PulseColors.Lime else PulseColors.Ink,
                )
            }
            if (weekly.weekStreak > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = PulseColors.Lime)
                    Text(
                        "${weekly.weekStreak}-week streak",
                        color = PulseColors.Ink,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.semantics { contentDescription = "${weekly.doneThisWeek} of ${weekly.goal} done" },
        ) {
            repeat(maxOf(weekly.goal, weekly.doneThisWeek)) { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(PulseShapes.Pill)
                        .background(if (i < weekly.doneThisWeek) PulseColors.Lime else PulseColors.SurfaceHigh),
                )
            }
        }
        Text(
            when {
                weekly.goalMet -> "Goal hit. Anything extra is a bonus."
                weekly.goal - weekly.doneThisWeek == 1 -> "One more to hit your goal."
                else -> "${weekly.goal - weekly.doneThisWeek} to go this week."
            },
            style = MaterialTheme.typography.bodySmall,
            color = PulseColors.InkSoft,
        )
    }
}

/** Horizontally scrolling ready-made workouts. Tap to open in the builder, play to start straight away. */
@Composable
internal fun PresetRow(onOpen: (String) -> Unit, onStart: (IntervalConfig) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 8.dp)) {
        items(Presets.all, key = { it.id }) { preset -> PresetCard(preset, onOpen, onStart) }
    }
}

@Composable
private fun PresetCard(preset: Preset, onOpen: (String) -> Unit, onStart: (IntervalConfig) -> Unit) {
    val total = PlanBuilder.build(preset.config).totalDurationMs
    Column(
        Modifier
            .width(176.dp)
            .clip(PulseShapes.Card)
            .background(PulseColors.Surface)
            .clickable(onClickLabel = "Customize ${preset.config.name}") { onOpen(preset.id) }
            .padding(14.dp),
    ) {
        Text(preset.tag.uppercase(), style = MaterialTheme.typography.labelSmall, color = PulseColors.Lime)
        Text(
            preset.config.name,
            style = MaterialTheme.typography.titleMedium,
            color = PulseColors.Ink,
            maxLines = 2,
            minLines = 2,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                // Treadmill presets depend on speed, so the time is an estimate.
                (if (preset.config.goal is com.pulsedeck.core.timer.Goal.Distance) "≈ " else "") + Format.duration(total),
                style = FigureStyle,
                color = PulseColors.InkSoft,
                modifier = Modifier.weight(1f),
            )
            FilledIconButton(
                onClick = { onStart(preset.config) },
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = PulseColors.Lime, contentColor = PulseColors.Canvas),
            ) { Icon(Icons.Filled.PlayArrow, contentDescription = "Start ${preset.config.name}") }
        }
    }
}
