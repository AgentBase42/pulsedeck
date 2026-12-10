package com.pulsedeck.app.ui.builder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.data.WorkoutRepository
import com.pulsedeck.app.navigation.Builder
import com.pulsedeck.app.session.WorkoutSession
import com.pulsedeck.app.ui.WorkoutPreview
import com.pulsedeck.app.ui.preview
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GoalKind { ROUNDS, DISTANCE }
enum class SourceKind { GPS, TREADMILL }

/** Everything the builder edits, always in metric. The screen converts for display. */
data class Draft(
    val name: String = "",
    val prepareSec: Int = 10,
    val warmupSec: Int = 0,
    val workSec: Int = 40,
    val restSec: Int = 20,
    val rounds: Int = 8,
    val sets: Int = 1,
    val setRestSec: Int = 60,
    val cooldownSec: Int = 0,
    // Workouts first: a new workout is a plain interval timer; distance goals are opt-in.
    val goalKind: GoalKind = GoalKind.ROUNDS,
    val source: SourceKind = SourceKind.TREADMILL,
    val goalMeters: Double = 3_500.0,
    val runKmh: Double = 9.5,
    val walkKmh: Double = 5.0,
    val warmupKmh: Double = 5.0,
    val cooldownKmh: Double = 5.0,
) {
    fun toConfig(): IntervalConfig = IntervalConfig(
        name = name.ifBlank { defaultName() },
        prepareSec = prepareSec,
        warmupSec = warmupSec,
        workSec = workSec,
        restSec = restSec,
        rounds = if (goalKind == GoalKind.ROUNDS) rounds else 1,
        sets = if (goalKind == GoalKind.ROUNDS) sets else 1,
        setRestSec = if (goalKind == GoalKind.ROUNDS && sets > 1) setRestSec else 0,
        cooldownSec = cooldownSec,
        goal = when (goalKind) {
            GoalKind.ROUNDS -> Goal.Rounds
            GoalKind.DISTANCE -> Goal.Distance(
                goalMeters,
                when (source) {
                    SourceKind.GPS -> DistanceSource.Gps
                    SourceKind.TREADMILL -> DistanceSource.Treadmill(runKmh, walkKmh, warmupKmh, cooldownKmh)
                },
            )
        },
    )

    private fun defaultName(): String = when (goalKind) {
        GoalKind.ROUNDS -> "$rounds-round intervals"
        GoalKind.DISTANCE -> "Run/walk to %.1f km".format(goalMeters / 1_000)
    }

    companion object {
        fun from(config: IntervalConfig): Draft {
            val distance = config.goal as? Goal.Distance
            val treadmill = distance?.source as? DistanceSource.Treadmill
            return Draft(
                name = config.name,
                prepareSec = config.prepareSec,
                warmupSec = config.warmupSec,
                workSec = config.workSec,
                restSec = config.restSec,
                rounds = config.rounds,
                sets = config.sets,
                setRestSec = config.setRestSec.takeIf { it > 0 } ?: 60,
                cooldownSec = config.cooldownSec,
                goalKind = if (distance != null) GoalKind.DISTANCE else GoalKind.ROUNDS,
                source = if (distance != null && treadmill == null) SourceKind.GPS else SourceKind.TREADMILL,
                goalMeters = distance?.meters ?: 3_500.0,
                runKmh = treadmill?.workSpeedKmh ?: 9.5,
                walkKmh = treadmill?.restSpeedKmh ?: 5.0,
                warmupKmh = treadmill?.warmupSpeedKmh ?: 5.0,
                cooldownKmh = treadmill?.cooldownSpeedKmh ?: 5.0,
            )
        }
    }
}

data class BuilderUiState(
    val draft: Draft = Draft(),
    val settings: UserSettings = UserSettings(),
    val preview: WorkoutPreview? = null,
    val isNew: Boolean = true,
    val loaded: Boolean = false,
)

@HiltViewModel(assistedFactory = BuilderViewModel.Factory::class)
class BuilderViewModel @AssistedInject constructor(
    @Assisted private val key: Builder,
    private val repository: WorkoutRepository,
    private val settingsRepository: SettingsRepository,
    private val session: WorkoutSession,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(key: Builder): BuilderViewModel
    }

    private val draft = MutableStateFlow(Draft())
    private val loaded = MutableStateFlow(false)
    private var savedId = key.workoutId

    val state: StateFlow<BuilderUiState> =
        combine(draft, settingsRepository.settings, loaded) { d, s, l ->
            BuilderUiState(
                draft = d,
                settings = s,
                preview = runCatching { preview(d.toConfig(), s.unit, s.lastRunSpeedKmh, s.lastWalkSpeedKmh) }.getOrNull(),
                isNew = key.workoutId == 0L,
                loaded = l,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BuilderUiState())

    init {
        viewModelScope.launch {
            val existing = if (key.workoutId != 0L) repository.get(key.workoutId) else null
            draft.value = if (existing != null) {
                Draft.from(existing.config)
            } else {
                // New treadmill workouts start from the speeds the user ran last time.
                val s = settingsRepository.settings.first()
                Draft(
                    runKmh = s.lastRunSpeedKmh,
                    walkKmh = s.lastWalkSpeedKmh,
                    warmupKmh = s.lastWalkSpeedKmh,
                    cooldownKmh = s.lastWalkSpeedKmh,
                    warmupSec = 300,
                    cooldownSec = 300,
                )
            }
            loaded.value = true
        }
    }

    fun edit(transform: (Draft) -> Draft) = draft.update(transform)

    /** Saves, then hands the config to [then] (for example to start it). */
    fun save(then: (IntervalConfig) -> Unit = {}) {
        val config = runCatching { draft.value.toConfig() }.getOrNull() ?: return
        viewModelScope.launch {
            savedId = repository.save(config, savedId)
            val d = draft.value
            if (d.goalKind == GoalKind.DISTANCE && d.source == SourceKind.TREADMILL) {
                settingsRepository.setTreadmillSpeeds(d.runKmh, d.walkKmh)
            }
            then(config)
        }
    }

    fun start(config: IntervalConfig) = session.start(config)
}
