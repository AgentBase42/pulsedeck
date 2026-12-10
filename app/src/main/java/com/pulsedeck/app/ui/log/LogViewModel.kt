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
import com.pulsedeck.app.pro.ProManager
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
    /** True when some of this window is older than the free 30-day history and is hidden. */
    val historyLocked: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LogViewModel @Inject constructor(
    private val repository: WorkoutLogRepository,
    private val health: HealthSync,
    settingsRepository: SettingsRepository,
    pro: ProManager,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val window = MutableStateFlow(LogWindow.of(LogPeriod.WEEK, LocalDate.now(zone)))

    private val entries = window.flatMapLatest { w ->
        repository.observeBetween(w.startMillis(zone), w.endMillis(zone)).map { w to it }
    }

    val state: StateFlow<LogUiState?> = combine(entries, settingsRepository.settings, pro.isPro) { (w, all), settings, isPro ->
        val today = LocalDate.now(zone)
        // Free history covers the last 30 days; Pro sees everything.
        val cutoff = today.minusDays(FREE_HISTORY_DAYS).atStartOfDay(zone).toInstant().toEpochMilli()
        val locked = !isPro && w.startMillis(zone) < cutoff
        val rows = if (isPro) all else all.filter { it.finishedAt >= cutoff }
        LogUiState(
            window = w,
            title = w.title(today),
            canGoForward = !w.contains(today) && w.start.isBefore(today),
            summary = LogStats.summarize(rows, w, zone),
            entries = rows,
            historyLocked = locked,
            unit = settings.unit,
            zone = zone,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private companion object {
        const val FREE_HISTORY_DAYS = 30L
    }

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
