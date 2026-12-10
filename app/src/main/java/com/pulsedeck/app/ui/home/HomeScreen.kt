package com.pulsedeck.app.ui.home

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.pulsedeck.app.ui.components.SegmentStrip
import com.pulsedeck.app.ui.components.rememberStartGate
import com.pulsedeck.app.ui.preview
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PlanBuilder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNewWorkout: () -> Unit,
    onEditWorkout: (Long) -> Unit,
    onOpenSettings: () -> Unit,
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
                            "Workout timer by Wise Wallet Wares",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewWorkout,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Build a workout") },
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
    val plan = remember { PlanBuilder.build(IntervalConfig.TABATA) }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PulseColors.Night, contentColor = androidx.compose.ui.graphics.Color.White),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Quick Tabata", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("4:00", style = MaterialTheme.typography.titleLarge)
            }
            Text("20s work · 10s rest · 8 rounds", style = MaterialTheme.typography.bodyMedium, color = PulseColors.NightSoft)
            SegmentStrip(plan.segments, height = 14.dp, description = "8 rounds of 20 seconds work and 10 seconds rest")
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PulseColors.Work, contentColor = PulseColors.Ink),
            ) { Text("Start Tabata", fontWeight = FontWeight.ExtraBold) }
        }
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
    var menu by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.clickable(onClickLabel = "Start ${workout.config.name}", onClick = onStart),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 16.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(workout.config.name, style = MaterialTheme.typography.titleMedium)
                    Text(preview.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(preview.headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More for ${workout.config.name}") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                    }
                }
            }
            Box(Modifier.padding(end = 12.dp)) {
                SegmentStrip(preview.segments, height = 10.dp, description = preview.planLine ?: preview.summary)
            }
            preview.planLine?.let {
                Text(
                    if (preview.isEstimate) "About $it at your usual pace" else it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
