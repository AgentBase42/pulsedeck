package com.pulsedeck.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.data.WorkoutStyle
import com.pulsedeck.app.ui.log.StatsInput
import com.pulsedeck.app.session.SessionState
import com.pulsedeck.app.session.WorkoutSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class WorkoutViewModel @Inject constructor(
    private val session: WorkoutSession,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<SessionState?> = session.state

    val settings: StateFlow<UserSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    fun togglePause() = session.togglePause()
    fun skip() = session.skip()
    fun stop() = session.stop()

    /** Adds the user's stats to the log entry saved when the timer ended. */
    fun saveStats(stats: StatsInput) = session.updateLogEntry { stats.applyTo(it) }

    /** Flips between Pulse Ring and Phase Flood mid-workout; the choice is saved for next time. */
    fun toggleStyle() {
        val next = if (settings.value.workoutStyle == WorkoutStyle.RING) WorkoutStyle.FLOOD else WorkoutStyle.RING
        viewModelScope.launch { settingsRepository.setWorkoutStyle(next) }
    }
}
