package com.pulsedeck.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pulsedeck.app.BuildConfig
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.data.WorkoutStyle
import com.pulsedeck.app.ui.components.ChoiceRow
import com.pulsedeck.app.ui.components.StepperRow
import com.pulsedeck.core.timer.DistanceUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    val settings: StateFlow<UserSettings> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    fun setUnit(unit: DistanceUnit) {
        viewModelScope.launch { repository.setUnit(unit) }
    }
    fun setSound(on: Boolean) {
        viewModelScope.launch { repository.setSound(on) }
    }
    fun setVibration(on: Boolean) {
        viewModelScope.launch { repository.setVibration(on) }
    }
    fun setDuckMusic(on: Boolean) {
        viewModelScope.launch { repository.setDuckMusic(on) }
    }
    fun setWeeklyGoal(goal: Int) {
        viewModelScope.launch { repository.setWeeklyGoal(goal) }
    }
    fun setWorkoutStyle(style: WorkoutStyle) {
        viewModelScope.launch { repository.setWorkoutStyle(style) }
    }
    fun setVoice(on: Boolean) {
        viewModelScope.launch { repository.setVoice(on) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 640.dp),
        ) {
            Text("Distance units", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
            ChoiceRow(
                options = listOf(DistanceUnit.KILOMETERS to "Kilometers", DistanceUnit.MILES to "Miles"),
                selected = settings.unit,
                onSelect = viewModel::setUnit,
            )
            Text("Weekly goal", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            StepperRow(
                "Workouts per week",
                if (settings.weeklyGoal == 0) "Off" else settings.weeklyGoal.toString(),
                onMinus = { viewModel.setWeeklyGoal(settings.weeklyGoal - 1) },
                onPlus = { viewModel.setWeeklyGoal(settings.weeklyGoal + 1) },
                minusEnabled = settings.weeklyGoal > 0,
            )
            Text("Workout screen", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
            ChoiceRow(
                options = listOf(WorkoutStyle.RING to "Pulse Ring", WorkoutStyle.FLOOD to "Phase Flood"),
                selected = settings.workoutStyle,
                onSelect = viewModel::setWorkoutStyle,
            )
            Text(
                if (settings.workoutStyle == WorkoutStyle.RING) "Dark screen with a countdown ring."
                else "The whole screen turns the phase colour. Easy to read from the floor.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text("Cues", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            ToggleRow("Beeps", "Countdown beeps and a tone at each phase change", settings.sound, viewModel::setSound)
            ToggleRow("Vibration", "Buzz at each phase change, handy with music on", settings.vibration, viewModel::setVibration)
            ToggleRow("Voice", "Says each phase out loud, like \"Work\", \"Rest\" or \"Run\"", settings.voice, viewModel::setVoice)
            ToggleRow(
                "Lower music for voice",
                "Turns your music down while PulseDeck speaks, then back up",
                settings.duckMusic,
                viewModel::setDuckMusic,
            )

            Text("About", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            ListItem(
                headlineContent = { Text("PulseDeck by Wise Wallet Wares") },
                supportingContent = { Text("Workout timer · version ${BuildConfig.VERSION_NAME}") },
            )
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}
