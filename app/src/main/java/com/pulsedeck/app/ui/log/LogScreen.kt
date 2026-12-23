package com.pulsedeck.app.ui.log

import androidx.compose.foundation.Canvas
import com.pulsedeck.app.ui.theme.FigureSize
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsedeck.app.data.LogPeriod
import com.pulsedeck.app.data.LogSummary
import com.pulsedeck.app.data.WorkoutLogEntity
import com.pulsedeck.app.data.logKind
import com.pulsedeck.app.ui.components.ChoiceRow
import com.pulsedeck.app.ui.theme.FigureStyle
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.core.timer.DistanceUnit
import com.pulsedeck.core.timer.Format
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Sentinel for "the editor is showing a brand-new manual entry". */
private const val NEW_ENTRY = 0L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogScreen(onBack: () -> Unit, onOpenPro: () -> Unit = {}, viewModel: LogViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        containerColor = PulseColors.Canvas,
        topBar = {
            TopAppBar(
                title = { Text("Workout log") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editingId = NEW_ENTRY },
                containerColor = PulseColors.Lime,
                contentColor = PulseColors.Canvas,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add workout", fontWeight = FontWeight.Bold) },
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            section {
                ChoiceRow(
                    options = listOf(LogPeriod.WEEK to "Week", LogPeriod.MONTH to "Month", LogPeriod.YEAR to "Year"),
                    selected = s.window.period,
                    onSelect = viewModel::setPeriod,
                    modifier = Modifier.widthIn(max = 640.dp),
                )
            }
            section {
                Row(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = viewModel::previous) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Earlier", tint = PulseColors.Ink)
                    }
                    Text(
                        s.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PulseColors.Ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    IconButton(onClick = viewModel::next, enabled = s.canGoForward) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Later",
                            tint = if (s.canGoForward) PulseColors.Ink else PulseColors.Border,
                        )
                    }
                }
            }
            if (s.historyLocked) {
                section {
                    Row(
                        Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .background(PulseColors.LimeWash, PulseShapes.Tile)
                            .clickable(onClickLabel = "See PulseDeck Pro", onClick = onOpenPro)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "The free log shows your last 30 days. Unlock Pro to see everything you've logged.",
                            color = PulseColors.Ink,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text("Pro", color = PulseColors.Lime, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            section { SummaryGrid(s.summary, s.unit, Modifier.widthIn(max = 640.dp)) }
            section { MinutesChart(s.summary, Modifier.widthIn(max = 640.dp)) }
            if (s.entries.isEmpty()) {
                section {
                    Text(
                        "No workouts logged here yet. Finish a timer or tap Add workout to log one.",
                        color = PulseColors.InkSoft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 640.dp).padding(24.dp),
                    )
                }
            } else {
                section {
                    Text(
                        "Workouts",
                        style = MaterialTheme.typography.titleMedium,
                        color = PulseColors.Ink,
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(top = 8.dp).semantics { heading() },
                    )
                }
                // One grouped surface with hairlines, not a stack of separate cards.
                itemsIndexed(s.entries, key = { _, e -> e.id }) { index, entry ->
                    val last = s.entries.lastIndex
                    val shape = when {
                        last == 0 -> PulseShapes.Card
                        index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                        index == last -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
                        else -> RectangleShape
                    }
                    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(shape).background(PulseColors.Surface)) {
                        if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp), thickness = Dp.Hairline, color = PulseColors.Border)
                        EntryRow(entry, s.unit, s.zone, onClick = { editingId = entry.id })
                    }
                }
            }
        }

        editingId?.let { id ->
            LogEntrySheet(
                entry = if (id == NEW_ENTRY) null else s.entries.firstOrNull { it.id == id },
                unit = s.unit,
                zone = s.zone,
                onSave = { viewModel.save(it); editingId = null },
                onDelete = { viewModel.delete(id); editingId = null },
                onDismiss = { editingId = null },
            )
        }
    }
}

/**
 * A list section with a fixed gap below it. The column itself has no spacing so the grouped
 * entry rows can sit flush against each other.
 */
private fun LazyListScope.section(content: @Composable () -> Unit) = item {
    Box(Modifier.padding(bottom = 12.dp)) { content() }
}

/**
 * One hero number (workouts in the period) with the rest as a single line underneath, rather than a
 * grid of equal stat tiles that all compete for attention.
 */
@Composable
private fun SummaryGrid(summary: LogSummary, unit: DistanceUnit, modifier: Modifier = Modifier) {
    val secondary = buildList {
        add(Format.duration(summary.totalMs))
        if (summary.distanceMeters > 0) add(Format.distance(summary.distanceMeters, unit))
        if (summary.calories > 0) add("${summary.calories} kcal")
        summary.avgEffort?.let { add("effort %.1f".format(it)) }
    }.joinToString(" · ")
    Column(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                summary.workouts.toString(),
                color = PulseColors.Lime,
                style = FigureStyle.copy(fontSize = FigureSize.Hero),
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                if (summary.workouts == 1) "  workout" else "  workouts",
                color = PulseColors.Ink,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Text(secondary, color = PulseColors.InkSoft, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Training minutes per day (week, month) or per month (year), as lime bars. */
@Composable
private fun MinutesChart(summary: LogSummary, modifier: Modifier = Modifier) {
    val buckets = summary.buckets
    val peak = buckets.maxOfOrNull { it.minutes } ?: 0.0
    Column(
        modifier
            .fillMaxWidth()
            .background(PulseColors.Surface, PulseShapes.Tile)
            .padding(14.dp),
    ) {
        Row {
            Text("Minutes trained", color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            if (peak > 0) Text("Best ${peak.roundToInt()} min", color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall)
        }
        val description = "Minutes trained: " + buckets.filter { it.minutes > 0 }.joinToString { "${it.name} ${it.minutes.roundToInt()}" }.ifEmpty { "none" }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .padding(top = 10.dp)
                .semantics { contentDescription = description },
        ) {
            val slot = size.width / buckets.size
            val barWidth = (slot * 0.62f).coerceAtMost(28.dp.toPx())
            val radius = CornerRadius(barWidth / 2, barWidth / 2)
            buckets.forEachIndexed { i, b ->
                val left = i * slot + (slot - barWidth) / 2
                // Empty days get a short stub so the timeline still reads.
                val h = if (peak > 0 && b.minutes > 0) (b.minutes / peak * size.height).toFloat().coerceAtLeast(barWidth) else 3.dp.toPx()
                drawRoundRect(
                    color = if (b.minutes > 0) PulseColors.Lime else PulseColors.SurfaceHigh,
                    topLeft = Offset(left, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = radius,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            buckets.forEach { b ->
                Text(
                    b.label,
                    color = PulseColors.InkSoft,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

@Composable
private fun EntryRow(entry: WorkoutLogEntity, unit: DistanceUnit, zone: ZoneId, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val date = Instant.ofEpochMilli(entry.finishedAt).atZone(zone)
    val details = buildList {
        add(Format.duration(entry.durationMs))
        entry.distanceMeters?.takeIf { it > 0 }?.let { add(Format.distance(it, unit)) }
        if (entry.rounds > 0) add("${entry.rounds} rounds")
        entry.calories?.let { add("$it kcal") }
        entry.avgHeartRate?.let { add("$it bpm") }
    }.joinToString(" · ")
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Edit", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("${DAY_FORMAT.format(date)} · ${entry.logKind.label}", color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall)
            Text(entry.name, color = PulseColors.Ink, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(details, color = PulseColors.InkSoft, style = MaterialTheme.typography.bodyMedium)
            if (entry.notes.isNotBlank()) {
                Text(entry.notes, color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
        }
        entry.effort?.let {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 12.dp)) {
                Text("$it", color = PulseColors.Lime, style = FigureStyle.copy(fontSize = FigureSize.Tile))
                Text("effort", color = PulseColors.InkSoft, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
