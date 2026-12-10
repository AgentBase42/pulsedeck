package com.pulsedeck.app.ui.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulsedeck.app.data.LogPeriod
import com.pulsedeck.app.data.LogStats
import com.pulsedeck.app.data.LogSummary
import com.pulsedeck.app.data.LogWindow
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.WorkoutLogEntity
import com.pulsedeck.app.data.WorkoutLogRepository
import com.pulsedeck.app.health.HealthSync
import com.pulsedeck.core.timer.DistanceUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LogUiState(
    val window: LogWindow,
    val title: String,
    val canGoForward: Boolean,
    val summary: LogSummary,
    val entries: List<WorkoutLogEntity>,
    val unit: DistanceUnit,
    val zone: ZoneId,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LogViewModel @Inject constructor(
    private val repository: WorkoutLogRepository,
    private val health: HealthSync,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val window = MutableStateFlow(LogWindow.of(LogPeriod.WEEK, LocalDate.now(zone)))

    private val entries = window.flatMapLatest { w ->
        repository.observeBetween(w.startMillis(zone), w.endMillis(zone)).map { w to it }
    }

    val state: StateFlow<LogUiState?> = combine(entries, settingsRepository.settings) { (w, rows), settings ->
        val today = LocalDate.now(zone)
        LogUiState(
            window = w,
            title = w.title(today),
            canGoForward = !w.contains(today) && w.start.isBefore(today),
            summary = LogStats.summarize(rows, w, zone),
            entries = rows,
            unit = settings.unit,
            zone = zone,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setPeriod(period: LogPeriod) {
        // Keep looking at the same stretch of time: today if it's in view, otherwise the window's start.
        window.update { w ->
            val today = LocalDate.now(zone)
            LogWindow.of(period, if (w.contains(today)) today else w.start)
        }
    }

    fun previous() = window.update { it.shift(-1) }
    fun next() = window.update { it.shift(1) }

    fun save(entry: WorkoutLogEntity) {
        viewModelScope.launch {
            val id = repository.save(entry)
            repository.get(id)?.let { health.sync(it) }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            repository.delete(id)
            health.delete(id)
        }
    }
}
