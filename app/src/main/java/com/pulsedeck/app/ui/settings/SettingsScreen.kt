package com.pulsedeck.app.ui.settings

import android.content.Context
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.LaunchedEffect
import com.pulsedeck.app.data.VoicePitch
import com.pulsedeck.app.data.VoiceSpeed
import com.pulsedeck.app.session.CoachLines
import com.pulsedeck.app.session.CoachStyle
import com.pulsedeck.app.session.CueMoment
import com.pulsedeck.app.session.CuePlayer
import com.pulsedeck.app.session.VoiceOption
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.PermissionController
import com.pulsedeck.app.health.HealthSync
import com.pulsedeck.app.pro.ProManager
import com.pulsedeck.app.health.HeartRateMonitor
import com.pulsedeck.app.health.StrapDevice
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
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
import com.pulsedeck.app.PrivacyPolicyActivity
import com.pulsedeck.app.data.BackupManager
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.data.WorkoutStyle
import com.pulsedeck.app.ui.components.ChoiceRow
import com.pulsedeck.app.ui.components.StepperRow
import com.pulsedeck.core.timer.DistanceUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val backup: BackupManager,
    val health: HealthSync,
    val strap: HeartRateMonitor,
    pro: ProManager,
    private val cues: CuePlayer,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val isPro: StateFlow<Boolean> = pro.isPro

    /** Result of the last backup action, shown under the buttons. */
    val dataMessage = MutableStateFlow<String?>(null)

    fun exportBackup(uri: Uri) = runDataAction("Backup saved.") {
        context.contentResolver.openOutputStream(uri)?.use { backup.export(it) } ?: error("Couldn't open that file")
    }

    fun exportCsv(uri: Uri) = runDataAction("Log exported.") {
        context.contentResolver.openOutputStream(uri)?.use { backup.exportLogCsv(it) } ?: error("Couldn't open that file")
    }

    fun restore(uri: Uri) {
        viewModelScope.launch {
            dataMessage.value = runCatching {
                val result = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { backup.restore(it) } ?: error("Couldn't open that file")
                }
                "Restored ${result.workoutsAdded} workouts and ${result.logAdded} log entries. Anything already here was kept."
            }.getOrElse { "That file couldn't be restored. Pick a PulseDeck backup (.json)." }
        }
    }

    private fun runDataAction(success: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            dataMessage.value = runCatching { withContext(Dispatchers.IO) { block() } }
                .fold(onSuccess = { success }, onFailure = { "Something went wrong: ${it.message}" })
        }
    }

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
    fun setHealthConnect(on: Boolean) {
        viewModelScope.launch { repository.setHealthConnect(on) }
    }
    fun chooseStrap(device: StrapDevice?) {
        strap.stopScan()
        viewModelScope.launch { repository.setStrap(device?.address ?: "", device?.name ?: "") }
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

    /** Installed voices for the phone's language; null while the speech engine starts. */
    val voices = MutableStateFlow<List<VoiceOption>?>(null)

    fun loadVoices() {
        viewModelScope.launch { voices.value = cues.voices() }
    }

    fun setVoiceName(name: String) {
        viewModelScope.launch {
            repository.setVoiceName(name)
            cues.preview(settings.value.copy(voiceName = name))
        }
    }
    fun setVoiceSpeed(speed: VoiceSpeed) {
        viewModelScope.launch {
            repository.setVoiceSpeed(speed)
            cues.preview(settings.value.copy(voiceSpeed = speed))
        }
    }
    fun setVoicePitch(pitch: VoicePitch) {
        viewModelScope.launch {
            repository.setVoicePitch(pitch)
            cues.preview(settings.value.copy(voicePitch = pitch))
        }
    }
    fun setCoachStyle(style: CoachStyle) {
        viewModelScope.launch {
            repository.setCoachStyle(style)
            cues.preview(settings.value.copy(coachStyle = style), CoachLines.phase(style, CueMoment.WORK, "Work", 20_000))
        }
    }
    fun previewVoice() {
        viewModelScope.launch { cues.preview(settings.value) }
    }

    override fun onCleared() {
        cues.releasePreview()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenPro: () -> Unit = {}, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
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
            if (settings.voice) VoiceOptions(settings, viewModel)
            ToggleRow(
                "Lower music for voice",
                "Turns your music down while PulseDeck speaks, then back up",
                settings.duckMusic,
                viewModel::setDuckMusic,
            )

            ListItem(
                headlineContent = { Text("PulseDeck Pro") },
                trailingContent = { if (isPro) Icon(Icons.Filled.CheckCircle, contentDescription = "Unlocked", tint = MaterialTheme.colorScheme.primary) },
                supportingContent = { Text(if (isPro) "Unlocked. Thanks for your support." else "Health Connect, heart rate straps, circuits, full log history, backup") },
                modifier = Modifier.padding(top = 16.dp).clickable(onClick = onOpenPro),
            )
            ConnectionsSection(settings, viewModel, isPro, onOpenPro)
            DataSection(viewModel, isPro, onOpenPro)

            Text("About", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            ListItem(
                headlineContent = { Text("PulseDeck by Wise Wallet Wares") },
                supportingContent = { Text("Workout timer · version ${BuildConfig.VERSION_NAME}") },
            )
            val context = LocalContext.current
            ListItem(
                headlineContent = { Text("Privacy policy") },
                modifier = Modifier.clickable { context.startActivity(Intent(context, PrivacyPolicyActivity::class.java)) },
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

@Composable
private fun DataSection(viewModel: SettingsViewModel, isPro: Boolean, onOpenPro: () -> Unit) {
    val message by viewModel.dataMessage.collectAsStateWithLifecycle()
    val today = java.time.LocalDate.now().toString()
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(viewModel::exportCsv)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::restore)
    }
    Text("Your data", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
    Text(
        "Your workouts and log back up to your Google account automatically. You can also keep your own copy.",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
    )
    ListItem(
        headlineContent = { Text("Save a backup file") },
        supportingContent = { Text("Workouts and log, to Drive, Downloads or anywhere you like") },
        modifier = Modifier.clickable { if (!isPro) onOpenPro() else exportBackup.launch("pulsedeck-backup-$today.json") },
    )
    ListItem(
        headlineContent = { Text("Restore from a backup file") },
        supportingContent = { Text("Adds what's in the file; nothing here is deleted") },
        modifier = Modifier.clickable { if (!isPro) onOpenPro() else restore.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
    )
    ListItem(
        headlineContent = { Text("Export log as CSV") },
        supportingContent = { Text("Open it in Sheets or Excel") },
        modifier = Modifier.clickable { if (!isPro) onOpenPro() else exportCsv.launch("pulsedeck-log-$today.csv") },
    )
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
}

@Composable
private fun ConnectionsSection(settings: UserSettings, viewModel: SettingsViewModel, isPro: Boolean, onOpenPro: () -> Unit) {
    val context = LocalContext.current
    var note by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }

    val healthPermissions = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        val ok = granted.containsAll(viewModel.health.permissions)
        viewModel.setHealthConnect(ok)
        note = if (ok) null else "Health Connect permissions weren't granted, so syncing stays off."
    }
    val bluetoothPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) picking = true else note = "PulseDeck needs Bluetooth permission to find your strap."
    }

    Text("Connections", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
    ListItem(
        headlineContent = { Text("Sync to Health Connect") },
        supportingContent = { Text("Send workouts to Google Fit, Samsung Health and others, and pull in heart rate from your watch") },
        trailingContent = { Switch(checked = settings.healthConnect, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = settings.healthConnect, role = Role.Switch) { on ->
            when {
                !on -> viewModel.setHealthConnect(false)
                !isPro -> onOpenPro()
                !viewModel.health.isAvailable -> {
                    note = "Health Connect isn't on this phone yet. Install it from the Play Store, then try again."
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                else -> healthPermissions.launch(viewModel.health.permissions)
            }
        },
    )
    ListItem(
        headlineContent = { Text("Heart rate strap") },
        supportingContent = {
            Text(if (settings.strapName.isBlank()) "Not set up. Works with Polar, Garmin, Wahoo and other Bluetooth straps" else "${settings.strapName} · connects when a workout starts")
        },
        modifier = Modifier.clickable {
            if (!isPro) onOpenPro()
            else if (viewModel.strap.hasPermission) picking = true
            else bluetoothPermissions.launch(HeartRateMonitor.requiredPermissions)
        },
    )
    note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }

    if (picking) StrapPicker(viewModel, hasStrap = settings.strapAddress.isNotBlank(), onDone = { picking = false })
}

/** Which voice speaks the cues, how fast and how high. Every change plays a short sample. */
@Composable
private fun VoiceOptions(settings: UserSettings, viewModel: SettingsViewModel) {
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.loadVoices() }
    val current = voices?.firstOrNull { it.name == settings.voiceName }

    ListItem(
        headlineContent = { Text("Voice") },
        supportingContent = { Text(current?.label ?: "Phone default") },
        trailingContent = {
            IconButton(onClick = viewModel::previewVoice) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play a sample")
            }
        },
        modifier = Modifier.clickable(onClickLabel = "Choose a voice") { picking = true },
    )
    Text("Speed", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp))
    ChoiceRow(
        options = listOf(VoiceSpeed.SLOWER to "Slower", VoiceSpeed.NORMAL to "Normal", VoiceSpeed.FASTER to "Faster"),
        selected = settings.voiceSpeed,
        onSelect = viewModel::setVoiceSpeed,
    )
    Text("Pitch", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp))
    ChoiceRow(
        options = listOf(VoicePitch.LOWER to "Lower", VoicePitch.NORMAL to "Normal", VoicePitch.HIGHER to "Higher"),
        selected = settings.voicePitch,
        onSelect = viewModel::setVoicePitch,
    )

    var pickingStyle by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text("Coach style") },
        supportingContent = { Text(coachStyleName(settings.coachStyle)) },
        modifier = Modifier.padding(top = 8.dp).clickable(onClickLabel = "Choose a coach style") { pickingStyle = true },
    )
    if (pickingStyle) CoachStylePicker(settings.coachStyle, onPick = viewModel::setCoachStyle, onDone = { pickingStyle = false })

    if (picking) VoicePicker(voices, settings.voiceName, onPick = viewModel::setVoiceName, onDone = { picking = false })
}

private fun coachStyleName(style: CoachStyle) = when (style) {
    CoachStyle.PLAIN -> "Plain"
    CoachStyle.CALM -> "Calm"
    CoachStyle.HYPE -> "Hype"
    CoachStyle.DRILL -> "Drill"
    CoachStyle.INSPIRATIONAL -> "Inspirational"
}

private fun coachStyleExample(style: CoachStyle) = when (style) {
    CoachStyle.PLAIN -> "Just the phase name: \"Work\", \"Rest\""
    CoachStyle.CALM -> "\"Work. Steady and strong.\""
    CoachStyle.HYPE -> "\"Work. Go go go!\""
    CoachStyle.DRILL -> "\"Work. No quitting. Push.\""
    CoachStyle.INSPIRATIONAL -> "\"Work. Discomfort is where you grow.\""
}

@Composable
private fun CoachStylePicker(selected: CoachStyle, onPick: (CoachStyle) -> Unit, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Coach style") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                CoachStyle.entries.forEach { style ->
                    VoiceRow(coachStyleName(style), coachStyleExample(style), style == selected) { onPick(style) }
                }
                Text(
                    "Tap a style to hear it. Short phases (under 8 seconds) only get the phase name.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Done") } },
    )
}

@Composable
private fun VoicePicker(voices: List<VoiceOption>?, selected: String, onPick: (String) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Choose a voice") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                VoiceRow("Phone default", "Whatever your phone uses for speech", selected.isBlank()) { onPick("") }
                when {
                    voices == null -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("  Loading voices…")
                    }
                    voices.isEmpty() -> Text(
                        "No other voices are installed for your language.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                    else -> voices.forEach { v -> VoiceRow(v.label, v.detail, v.name == selected) { onPick(v.name) } }
                }
                Text(
                    "Tap a voice to hear it. More voices can be downloaded in your phone's text-to-speech settings.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Done") } },
        dismissButton = {
            TextButton(onClick = {
                // Not every phone exposes this screen; fall back to nothing rather than crash.
                runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text("Get more voices") }
        },
    )
}

@Composable
private fun VoiceRow(label: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = { Text(detail) },
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    )
}

@Composable
private fun StrapPicker(viewModel: SettingsViewModel, hasStrap: Boolean, onDone: () -> Unit) {
    val found by viewModel.strap.found.collectAsStateWithLifecycle()
    DisposableEffect(Unit) {
        viewModel.strap.startScan()
        onDispose { viewModel.strap.stopScan() }
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Pick your strap") },
        text = {
            Column {
                when {
                    !viewModel.strap.isBluetoothOn -> Text("Turn on Bluetooth, then open this again.")
                    found.isEmpty() -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("  Wear your strap so it wakes up…")
                    }
                }
                found.forEach { device ->
                    ListItem(
                        headlineContent = { Text(device.name) },
                        modifier = Modifier.clickable { viewModel.chooseStrap(device); onDone() },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Close") } },
        dismissButton = {
            if (hasStrap) TextButton(onClick = { viewModel.chooseStrap(null); onDone() }) { Text("Forget strap") }
        },
    )
}
