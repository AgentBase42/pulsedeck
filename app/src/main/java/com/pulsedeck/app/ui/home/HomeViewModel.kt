package com.pulsedeck.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsedeck.app.data.SavedWorkout
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.data.Streaks
import com.pulsedeck.app.data.WeeklyProgress
import com.pulsedeck.app.data.WorkoutLogRepository
import com.pulsedeck.app.data.WorkoutRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import com.pulsedeck.app.session.WorkoutSession
import com.pulsedeck.core.timer.IntervalConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val workouts: List<SavedWorkout> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val loading: Boolean = true,
    val weekly: WeeklyProgress? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: WorkoutRepository,
    settingsRepository: SettingsRepository,
    log: WorkoutLogRepository,
    private val session: WorkoutSession,
) : ViewModel() {

    private val zone = ZoneId.systemDefault()

    // Two years of finish times is plenty for any realistic weekly streak and stays a tiny query.
    private val workoutDays = log.observeFinishTimesSince(
        LocalDate.now(zone).minusYears(2).atStartOfDay(zone).toInstant().toEpochMilli(),
    ).map { times -> times.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } }

    val state: StateFlow<HomeUiState> =
        combine(repository.workouts, settingsRepository.settings, workoutDays) { workouts, settings, days ->
            HomeUiState(
                workouts,
                settings,
                loading = false,
                weekly = Streaks.weekly(days, settings.weeklyGoal, LocalDate.now(zone)).takeIf { settings.weeklyGoal > 0 },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun start(config: IntervalConfig) = session.start(config)

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }
}
