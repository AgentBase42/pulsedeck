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
import com.pulsedeck.app.ui.components.ChoiceRow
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
            Text("Cues", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            ToggleRow("Beeps", "Countdown beeps and a tone at each phase change", settings.sound, viewModel::setSound)
            ToggleRow("Vibration", "Buzz at each phase change, handy with music on", settings.vibration, viewModel::setVibration)
            ToggleRow("Voice", "Says each phase out loud, like \"Work\", \"Rest\" or \"Run\"", settings.voice, viewModel::setVoice)

            Text("About", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            ListItem(
                headlineContent = { Text("PulseDeck ${BuildConfig.VERSION_NAME}") },
                supportingContent = { Text("A Wise Wallet Wares product. Smart picks and sharp tools.") },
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
