package com.pulsedeck.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsedeck.app.data.SavedWorkout
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.data.WorkoutRepository
import com.pulsedeck.app.session.WorkoutSession
import com.pulsedeck.core.timer.IntervalConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val workouts: List<SavedWorkout> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val loading: Boolean = true,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: WorkoutRepository,
    settingsRepository: SettingsRepository,
    private val session: WorkoutSession,
) : ViewModel() {

    val state: StateFlow<HomeUiState> =
        combine(repository.workouts, settingsRepository.settings) { workouts, settings ->
            HomeUiState(workouts, settings, loading = false)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun start(config: IntervalConfig) = session.start(config)

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }
}
