package com.pulsedeck.app.ui.builder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsedeck.app.ui.WorkoutPreview
import com.pulsedeck.app.ui.components.ChoiceRow
import com.pulsedeck.app.ui.components.SegmentStrip
import com.pulsedeck.app.ui.components.StepperRow
import com.pulsedeck.app.ui.components.rememberStartGate
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.core.timer.DistanceUnit
import com.pulsedeck.core.timer.Exercise
import com.pulsedeck.core.timer.Format
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(viewModel: BuilderViewModel, onBack: () -> Unit, onWorkoutStarted: () -> Unit, onOpenPro: () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val draft = state.draft
    val unit = state.settings.unit
    val gate = rememberStartGate {
        viewModel.save { config ->
            viewModel.start(config)
            onWorkoutStarted()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "New workout" else "Edit workout") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.save { onBack() } },
                        enabled = state.preview != null,
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = PulseShapes.Tile,
                    ) { Text("Save") }
                    Button(
                        onClick = { gate(draft.goalKind == GoalKind.DISTANCE && draft.source == SourceKind.GPS) },
                        enabled = state.preview != null,
                        modifier = Modifier.weight(2f).height(52.dp),
                        shape = PulseShapes.Tile,
                    ) { Text("Save and start", fontWeight = FontWeight.ExtraBold) }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Keeps the form a readable width on tablets instead of stretching edge to edge.
            Column(Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { v -> viewModel.edit { it.copy(name = v.take(40)) } },
                    label = { Text("Name") },
                    placeholder = { Text("Optional") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )

                // One picker for the workout type. Workout comes first: PulseDeck is a workout timer that can also run.
                val mode = when {
                    draft.goalKind == GoalKind.ROUNDS -> WorkoutMode.WORKOUT
                    draft.source == SourceKind.GPS -> WorkoutMode.GPS
                    else -> WorkoutMode.TREADMILL
                }
                ChoiceRow(
                    options = listOf(WorkoutMode.WORKOUT to "Workout", WorkoutMode.GPS to "Outdoor GPS", WorkoutMode.TREADMILL to "Treadmill"),
                    selected = mode,
                    onSelect = { m ->
                        viewModel.edit {
                            when (m) {
                                WorkoutMode.WORKOUT -> it.copy(goalKind = GoalKind.ROUNDS)
                                else -> {
                                    val source = if (m == WorkoutMode.GPS) SourceKind.GPS else SourceKind.TREADMILL
                                    // Switching an untouched 40/20 workout to running suggests a 3:00 run / 1:00 walk.
                                    if (it.goalKind == GoalKind.ROUNDS && it.workSec == 40 && it.restSec == 20) {
                                        it.copy(goalKind = GoalKind.DISTANCE, source = source, workSec = 180, restSec = 60)
                                    } else it.copy(goalKind = GoalKind.DISTANCE, source = source)
                                }
                            }
                        }
                    },
                )

                state.preview?.let { PlanCard(it, isDistance = draft.goalKind == GoalKind.DISTANCE) }

                if (draft.goalKind == GoalKind.DISTANCE) DistanceSection(draft, unit, viewModel::edit, viewModel::setUnit)
                TimingSection(draft, unit, viewModel::edit, canAddMoves = state.isPro, onOpenPro = onOpenPro)
            }
        }
    }
}

@Composable
private fun PlanCard(preview: WorkoutPreview, isDistance: Boolean) {
    // Option 1's "PulseDeck worked it out" callout: lime-edged, the answer in one line.
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PulseShapes.Card)
            .background(PulseColors.LimeWash)
            .border(1.dp, PulseColors.LimeDeep, PulseShapes.Card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (preview.isEstimate) "PulseDeck's estimate" else if (isDistance) "PulseDeck worked it out" else "Your workout",
            style = MaterialTheme.typography.labelLarge,
            color = PulseColors.Lime,
        )
        Text(
            preview.planLine ?: preview.summary,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "${Format.duration(preview.totalMs)} total" + when {
                preview.isEstimate -> " at your usual pace. Outdoors, GPS adds or drops rounds as you go."
                preview.finalMs != null -> " · last interval trimmed to land on ${preview.headline}"
                else -> ""
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SegmentStrip(preview.segments, height = 10.dp, description = preview.planLine ?: preview.summary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DistanceSection(draft: Draft, unit: DistanceUnit, edit: ((Draft) -> Draft) -> Unit, setUnit: (DistanceUnit) -> Unit) {
    val shown = draft.goalMeters / unit.meters
    var typing by remember { mutableStateOf(false) }
    if (typing) {
        CustomDistanceDialog(
            meters = draft.goalMeters,
            unit = unit,
            onUnit = setUnit,
            onSet = { meters -> edit { it.copy(goalMeters = meters) }; typing = false },
            onDismiss = { typing = false },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(
                onClick = { edit { it.copy(goalMeters = stepDistance(it.goalMeters, unit, -0.1)) } },
                enabled = shown > 0.15,
                modifier = Modifier.size(52.dp),
            ) { Icon(Icons.Filled.Remove, contentDescription = "Shorter goal") }
            Text(
                buildAnnotatedString {
                    append("%.2f".format(shown))
                    withStyle(SpanStyle(fontSize = 28.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(" ${unit.label}") }
                },
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 72.sp, lineHeight = 76.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(PulseShapes.Tile)
                    .clickable(onClickLabel = "Type a distance") { typing = true },
            )
            FilledTonalIconButton(
                onClick = { edit { it.copy(goalMeters = stepDistance(it.goalMeters, unit, +0.1)) } },
                modifier = Modifier.size(52.dp),
            ) { Icon(Icons.Filled.Add, contentDescription = "Longer goal") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
            val presets = listOf(1.0, 3.0, 3.5, 5.0, 10.0, 21.1)
            presets.forEach { preset ->
                val meters = preset * unit.meters
                FilterChip(
                    selected = (draft.goalMeters - meters) in -1.0..1.0,
                    onClick = { edit { it.copy(goalMeters = meters) } },
                    label = { Text(if (preset == 21.1) "Half" else "${preset.toString().removeSuffix(".0")} ${unit.label}") },
                )
            }
            FilterChip(
                selected = presets.none { (draft.goalMeters - it * unit.meters) in -1.0..1.0 },
                onClick = { typing = true },
                label = { Text("Custom") },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }
        if (draft.source == SourceKind.TREADMILL) {
            val speedUnit = if (unit == DistanceUnit.MILES) "mph" else "km/h"
            StepperRow(
                label = "Run speed",
                value = "%.1f %s".format(draft.runKmh / unit.meters * 1_000, speedUnit),
                onMinus = { edit { it.copy(runKmh = stepSpeed(it.runKmh, unit, -0.1)) } },
                onPlus = { edit { it.copy(runKmh = stepSpeed(it.runKmh, unit, +0.1)) } },
                swatch = PulseColors.Lime,
                minusEnabled = draft.runKmh > 1.0,
            )
            StepperRow(
                label = "Walk speed",
                value = "%.1f %s".format(draft.walkKmh / unit.meters * 1_000, speedUnit),
                onMinus = { edit { it.copy(walkKmh = stepSpeed(it.walkKmh, unit, -0.1)) } },
                onPlus = { edit { it.copy(walkKmh = stepSpeed(it.walkKmh, unit, +0.1)) } },
                swatch = PulseColors.Blue,
                minusEnabled = draft.walkKmh > 0.05,
            )
            Text(
                "Use the speeds shown on your treadmill. PulseDeck uses them to count distance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TimingSection(
    draft: Draft,
    unit: DistanceUnit,
    edit: ((Draft) -> Draft) -> Unit,
    canAddMoves: Boolean = true,
    onOpenPro: () -> Unit = {},
) {
    val distance = draft.goalKind == GoalKind.DISTANCE
    val treadmill = distance && draft.source == SourceKind.TREADMILL
    val speedUnit = if (unit == DistanceUnit.MILES) "mph" else "km/h"
    Column {
        Text("Start", style = MaterialTheme.typography.titleMedium)
        StepperRow(
            "Get ready", Format.duration(draft.prepareSec * 1_000L),
            onMinus = { edit { it.copy(prepareSec = stepSeconds(it.prepareSec, -1)) } },
            onPlus = { edit { it.copy(prepareSec = stepSeconds(it.prepareSec, +1)) } },
            minusEnabled = draft.prepareSec > 0,
        )
        StepperRow(
            "Warm-up", Format.duration(draft.warmupSec * 1_000L),
            onMinus = { edit { it.copy(warmupSec = stepSeconds(it.warmupSec, -1)) } },
            onPlus = { edit { it.copy(warmupSec = stepSeconds(it.warmupSec, +1)) } },
            swatch = PulseColors.BlueSoft,
            minusEnabled = draft.warmupSec > 0,
        )
        if (treadmill && draft.warmupSec > 0) {
            StepperRow(
                "Warm-up speed", "%.1f %s".format(draft.warmupKmh / unit.meters * 1_000, speedUnit),
                onMinus = { edit { it.copy(warmupKmh = stepSpeed(it.warmupKmh, unit, -0.1)) } },
                onPlus = { edit { it.copy(warmupKmh = stepSpeed(it.warmupKmh, unit, +0.1)) } },
                minusEnabled = draft.warmupKmh > 0.05,
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Intervals", style = MaterialTheme.typography.titleMedium)
        StepperRow(
            if (distance) "Run" else "Work", Format.duration(draft.workSec * 1_000L),
            onMinus = { edit { it.copy(workSec = stepSeconds(it.workSec, -1, min = 5)) } },
            onPlus = { edit { it.copy(workSec = stepSeconds(it.workSec, +1)) } },
            swatch = PulseColors.Lime,
            minusEnabled = draft.workSec > 5,
        )
        StepperRow(
            if (distance) "Walk" else "Rest", Format.duration(draft.restSec * 1_000L),
            onMinus = { edit { it.copy(restSec = stepSeconds(it.restSec, -1)) } },
            onPlus = { edit { it.copy(restSec = stepSeconds(it.restSec, +1)) } },
            swatch = PulseColors.Blue,
            minusEnabled = draft.restSec > 0,
        )
        if (!distance) {
            OutlinedTextField(
                value = draft.restLabel,
                onValueChange = { v -> edit { it.copy(restLabel = v.take(24)) } },
                label = { Text("Rest name (optional)") },
                placeholder = { Text("Rest") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            )
            MovesSection(draft, edit, canAddMoves, onOpenPro)
            StepperRow(
                if (draft.moves.isEmpty()) "Rounds" else "Laps of all moves", draft.rounds.toString(),
                onMinus = { edit { it.copy(rounds = (it.rounds - 1).coerceAtLeast(1)) } },
                onPlus = { edit { it.copy(rounds = (it.rounds + 1).coerceAtMost(99)) } },
                minusEnabled = draft.rounds > 1,
            )
            StepperRow(
                "Sets", draft.sets.toString(),
                onMinus = { edit { it.copy(sets = (it.sets - 1).coerceAtLeast(1)) } },
                onPlus = { edit { it.copy(sets = (it.sets + 1).coerceAtMost(20)) } },
                minusEnabled = draft.sets > 1,
            )
            if (draft.sets > 1) {
                StepperRow(
                    "Rest between sets", Format.duration(draft.setRestSec * 1_000L),
                    onMinus = { edit { it.copy(setRestSec = stepSeconds(it.setRestSec, -1)) } },
                    onPlus = { edit { it.copy(setRestSec = stepSeconds(it.setRestSec, +1)) } },
                    minusEnabled = draft.setRestSec > 0,
                )
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Finish", style = MaterialTheme.typography.titleMedium)
        StepperRow(
            "Cool-down", Format.duration(draft.cooldownSec * 1_000L),
            onMinus = { edit { it.copy(cooldownSec = stepSeconds(it.cooldownSec, -1)) } },
            onPlus = { edit { it.copy(cooldownSec = stepSeconds(it.cooldownSec, +1)) } },
            swatch = PulseColors.BlueSoft,
            minusEnabled = draft.cooldownSec > 0,
        )
        if (treadmill && draft.cooldownSec > 0) {
            StepperRow(
                "Cool-down speed", "%.1f %s".format(draft.cooldownKmh / unit.meters * 1_000, speedUnit),
                onMinus = { edit { it.copy(cooldownKmh = stepSpeed(it.cooldownKmh, unit, -0.1)) } },
                onPlus = { edit { it.copy(cooldownKmh = stepSpeed(it.cooldownKmh, unit, +0.1)) } },
                minusEnabled = draft.cooldownKmh > 0.05,
            )
        }
        if (distance) {
            Text(
                "The warm-up counts toward your distance. The cool-down starts once you reach the goal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Finer steps for short durations, coarser for long ones, so every value is a few taps away. */
internal fun stepSeconds(current: Int, direction: Int, min: Int = 0, max: Int = 3 * 3_600): Int {
    val step = when {
        direction > 0 && current < 60 || direction < 0 && current <= 60 -> 5
        direction > 0 && current < 300 || direction < 0 && current <= 300 -> 15
        else -> 30
    }
    return (current + direction * step).coerceIn(min, max)
}

/** Type any goal, in km or miles. Switching the unit here switches it for the whole app, like Settings does. */
@Composable
private fun CustomDistanceDialog(
    meters: Double,
    unit: DistanceUnit,
    onUnit: (DistanceUnit) -> Unit,
    onSet: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(formatGoal(meters / unit.meters)) }
    // Keep the typed number when the unit flips: "5" means 5 of whichever unit is picked.
    val value = parseGoal(text)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom distance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { new -> text = new.filter { it.isDigit() || it == '.' || it == ',' }.take(6) },
                    label = { Text("Distance") },
                    suffix = { Text(unit.label) },
                    singleLine = true,
                    isError = text.isNotBlank() && value == null,
                    supportingText = {
                        if (text.isNotBlank() && value == null) Text("Enter a distance between 0.01 and ${MAX_GOAL.toInt()} ${unit.label}")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { value?.let { onSet(it * unit.meters) } }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                ChoiceRow(
                    options = listOf(DistanceUnit.KILOMETERS to "Kilometers", DistanceUnit.MILES to "Miles"),
                    selected = unit,
                    onSelect = onUnit,
                )
                Text(
                    "This also sets km or miles for the whole app. You can change it any time in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { value?.let { onSet(it * unit.meters) } }, enabled = value != null) { Text("Set distance") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun stepDistance(meters: Double, unit: DistanceUnit, delta: Double): Double {
    val shown = ((meters / unit.meters + delta) * 10).roundToInt() / 10.0
    return shown.coerceIn(0.1, MAX_GOAL) * unit.meters
}

private fun stepSpeed(kmh: Double, unit: DistanceUnit, delta: Double): Double {
    val factor = unit.meters / 1_000
    val shown = ((kmh / factor + delta) * 10).roundToInt() / 10.0
    return shown.coerceIn(0.0, 40.0) * factor
}

/** What the type picker shows; maps onto the draft's goal kind and distance source. */
private enum class WorkoutMode { WORKOUT, GPS, TREADMILL }

/**
 * Named moves. One move renames every work block ("Burpees"); several make a circuit, each with an
 * optional time of its own.
 */
@Composable
private fun MovesSection(draft: Draft, edit: ((Draft) -> Draft) -> Unit, isPro: Boolean, onOpenPro: () -> Unit) {
    fun update(index: Int, change: (Exercise) -> Exercise) =
        edit { d -> d.copy(moves = d.moves.mapIndexed { i, m -> if (i == index) change(m) else m }) }

    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text("Moves", style = MaterialTheme.typography.titleSmall)
        Text(
            if (draft.moves.isEmpty()) "Name your work blocks, like Burpees, or add several to make a circuit."
            else "Rounds go through these in order.",
            style = MaterialTheme.typography.bodySmall,
            color = PulseColors.InkSoft,
        )
        draft.moves.forEachIndexed { index, move ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(PulseColors.Surface, PulseShapes.Tile)
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = move.name,
                        onValueChange = { v -> update(index) { it.copy(name = v.take(32)) } },
                        label = { Text("Move ${index + 1}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { edit { d -> d.copy(moves = d.moves.filterIndexed { i, _ -> i != index }) } }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove ${move.name.ifBlank { "move ${index + 1}" }}")
                    }
                }
                StepperRow(
                    "Time",
                    move.workSec?.let { Format.duration(it * 1_000L) } ?: "Same (${Format.duration(draft.workSec * 1_000L)})",
                    onMinus = {
                        update(index) { m ->
                            val next = stepSeconds(m.workSec ?: draft.workSec, -1, min = 5)
                            // Stepping back onto the workout's own time clears the override.
                            m.copy(workSec = next.takeIf { it != draft.workSec })
                        }
                    },
                    onPlus = {
                        update(index) { m ->
                            val next = stepSeconds(m.workSec ?: draft.workSec, +1)
                            m.copy(workSec = next.takeIf { it != draft.workSec })
                        }
                    },
                    minusEnabled = (move.workSec ?: draft.workSec) > 5,
                    swatch = PulseColors.Lime,
                )
            }
        }
        // Naming one move is free; building circuits of two or more moves is a Pro feature.
        val locked = !isPro && draft.moves.isNotEmpty()
        TextButton(
            onClick = { if (locked) onOpenPro() else edit { d -> d.copy(moves = d.moves + Exercise("")) } },
            enabled = draft.moves.size < 30,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(if (locked) "  Add move (Pro)" else "  Add move", color = PulseColors.Lime)
        }
    }
}
