package com.pulsedeck.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.session.SessionState
import com.pulsedeck.app.session.WorkoutSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class WorkoutViewModel @Inject constructor(
    private val session: WorkoutSession,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<SessionState?> = session.state

    val settings: StateFlow<UserSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    fun togglePause() = session.togglePause()
    fun skip() = session.skip()
    fun stop() = session.stop()
}
