package com.pulsedeck.app.ui.home

import androidx.compose.foundation.background
import com.pulsedeck.app.ui.theme.ButtonLabelStyle
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.pulsedeck.app.ui.theme.FigureStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsedeck.app.data.SavedWorkout
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.ui.components.rememberStartGate
import com.pulsedeck.app.ui.preview
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNewWorkout: () -> Unit,
    onEditWorkout: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLog: () -> Unit,
    onOpenPreset: (String) -> Unit,
    onWorkoutStarted: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<IntervalConfig?>(null) }
    val gate = rememberStartGate {
        pending?.let {
            viewModel.start(it)
            onWorkoutStarted()
        }
        pending = null
    }
    val startWorkout: (IntervalConfig) -> Unit = { config ->
        pending = config
        gate((config.goal as? Goal.Distance)?.source == DistanceSource.Gps)
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text("PulseDeck")
                        Text(
                            "by Wise Wallet Wares",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenLog) { Icon(Icons.Filled.BarChart, contentDescription = "Workout log") }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewWorkout,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New workout") },
            )
        },
    ) { padding ->
        // adaptive skill: one column on phones, more on tablets and unfolded foldables.
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 340.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "tabata") { QuickTabataCard(onStart = { startWorkout(IntervalConfig.TABATA) }) }
            state.weekly?.let { weekly ->
                item(key = "weekly") { WeeklyGoalCard(weekly, onClick = onOpenLog) }
            }
            item(key = "presets-header", span = { GridItemSpan(maxLineSpan) }) {
                Text("Ready-made", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }
            item(key = "presets", span = { GridItemSpan(maxLineSpan) }) {
                PresetRow(onOpen = onOpenPreset, onStart = startWorkout)
            }
            if (state.workouts.isNotEmpty()) {
                item(key = "saved-header", span = { GridItemSpan(maxLineSpan) }) {
                    Text("Saved workouts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
            }
            if (!state.loading && state.workouts.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "No saved workouts yet. Build your own intervals, or add a distance goal for a run and PulseDeck works out the rounds.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            items(state.workouts, key = { it.id }) { workout ->
                SavedWorkoutCard(
                    workout = workout,
                    settings = state.settings,
                    onStart = { startWorkout(workout.config) },
                    onEdit = { onEditWorkout(workout.id) },
                    onDelete = { viewModel.delete(workout.id) },
                )
            }
        }
    }
}

@Composable
private fun QuickTabataCard(onStart: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PulseShapes.Card)
            // Lime light leaking in from the top right, as in design option 1.
            .background(Brush.radialGradient(listOf(PulseColors.LimeDeep, PulseColors.Surface), center = Offset(900f, 0f), radius = 900f))
            .border(1.dp, PulseColors.LimeEdge, PulseShapes.Card)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Quick Tabata", style = MaterialTheme.typography.labelLarge, color = PulseColors.Lime)
        Text("20 / 10 × 8", style = MaterialTheme.typography.displayMedium.copy(fontSize = 52.sp, lineHeight = 54.sp))
        Text("4:00 total · work 20s · rest 10s", style = MaterialTheme.typography.bodyMedium, color = PulseColors.InkSoft)
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(52.dp),
            shape = PulseShapes.Pill,
        ) { Text("Start", style = ButtonLabelStyle) }
    }
}

@Composable
private fun SavedWorkoutCard(
    workout: SavedWorkout,
    settings: UserSettings,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val preview = remember(workout.config, settings) {
        preview(workout.config, settings.unit, settings.lastRunSpeedKmh, settings.lastWalkSpeedKmh)
    }
    val isDistance = workout.config.goal is Goal.Distance
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(PulseShapes.Card)
            .background(PulseColors.Surface)
            .clickable(onClickLabel = "Start ${workout.config.name}", onClick = onStart)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(workout.config.name, style = MaterialTheme.typography.titleMedium)
            Text(preview.summary, style = MaterialTheme.typography.bodyMedium, color = PulseColors.InkSoft)
            preview.planLine?.let {
                Text(
                    if (preview.isEstimate) "About $it" else it,
                    style = MaterialTheme.typography.bodySmall,
                    color = PulseColors.InkSoft,
                )
            }
        }
        Text(preview.headline, style = FigureStyle, color = if (isDistance) PulseColors.Lime else PulseColors.Blue)
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More for ${workout.config.name}") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}
