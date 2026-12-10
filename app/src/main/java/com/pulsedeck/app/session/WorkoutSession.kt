package com.pulsedeck.app.session

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pulsedeck.app.data.LogKind
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.UserSettings
import com.pulsedeck.app.data.WorkoutLogEntity
import com.pulsedeck.app.data.WorkoutLogRepository
import com.pulsedeck.app.di.ApplicationScope
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PlanBuilder
import com.pulsedeck.core.timer.TimerEngine
import com.pulsedeck.core.timer.TimerEvent
import com.pulsedeck.core.timer.TimerSnapshot
import com.pulsedeck.core.timer.TimerStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SessionState(
    val config: IntervalConfig,
    val snapshot: TimerSnapshot,
    /** True for a GPS goal that has no location permission or no fix yet. */
    val waitingForGps: Boolean,
    /** Row in the workout log, set once a finished workout has been saved there. */
    val logEntryId: Long? = null,
)

/**
 * The one running workout. Lives in the application scope so the timer keeps going through screen
 * rotation, navigation and the activity being destroyed; [WorkoutService] keeps the process alive.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class WorkoutSession @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val cues: CuePlayer,
    private val gps: GpsDistanceTracker,
    private val log: WorkoutLogRepository,
    settingsRepository: SettingsRepository,
) {
    // Every engine call runs on this single lane, so the engine needs no locking.
    private val lane = Dispatchers.Default.limitedParallelism(1)

    private val settings: StateFlow<UserSettings> =
        settingsRepository.settings.stateIn(scope, SharingStarted.Eagerly, UserSettings())

    private val _state = MutableStateFlow<SessionState?>(null)
    val state: StateFlow<SessionState?> = _state.asStateFlow()

    private var engine: TimerEngine? = null
    private var config: IntervalConfig? = null
    private var ticker: Job? = null
    private var gpsJob: Job? = null
    @Volatile private var gpsMeters: Double? = null
    private var logEntryId: Long? = null

    val hasActiveWorkout: Boolean
        get() = _state.value?.snapshot?.status.let { it == TimerStatus.RUNNING || it == TimerStatus.PAUSED }

    fun start(newConfig: IntervalConfig) {
        scope.launch(lane) {
            stopInternal()
            val plan = PlanBuilder.build(newConfig)
            val newEngine = TimerEngine(plan)
            engine = newEngine
            config = newConfig
            cues.prepare(settings.value)

            val usesGps = (newConfig.goal as? Goal.Distance)?.source == DistanceSource.Gps
            if (usesGps) {
                gpsMeters = null
                gpsJob = scope.launch { gps.distanceMeters().collect { gpsMeters = it } }
            }

            handle(newEngine.start(now()))
            publish()
            ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
            ticker = scope.launch(lane) {
                while (isActive) {
                    val e = engine ?: break
                    handle(e.tick(now(), gpsMeters))
                    publish()
                    if (e.status == TimerStatus.FINISHED) break
                    delay(TICK_MS)
                }
            }
        }
    }

    fun pause() {
        scope.launch(lane) {
            engine?.pause(now())
            publish()
        }
    }

    fun resume() {
        scope.launch(lane) {
            engine?.resume(now())
            publish()
        }
    }

    fun togglePause() {
        scope.launch(lane) {
            val e = engine ?: return@launch
            if (e.status == TimerStatus.PAUSED) e.resume(now()) else e.pause(now())
            publish()
        }
    }

    fun skip() {
        scope.launch(lane) {
            engine?.let { handle(it.skip(now())) }
            publish()
        }
    }

    fun stop() {
        scope.launch(lane) { stopInternal() }
    }

    private fun stopInternal() {
        ticker?.cancel()
        gpsJob?.cancel()
        ticker = null
        gpsJob = null
        engine = null
        config = null
        logEntryId = null
        _state.value = null
        cues.release()
        // A finished workout leaves its summary notification behind; clear it with the session.
        NotificationManagerCompat.from(context).cancel(WorkoutService.NOTIFICATION_ID)
    }

    private fun publish() {
        val e = engine ?: return
        val c = config ?: return
        val usesGps = (c.goal as? Goal.Distance)?.source == DistanceSource.Gps
        _state.value = SessionState(
            config = c,
            snapshot = e.snapshot(now()),
            waitingForGps = usesGps && gpsMeters == null,
            logEntryId = logEntryId,
        )
    }

    private fun handle(events: List<TimerEvent>) {
        val c = config ?: return
        val s = settings.value
        // After a long sleep several segments may have passed; only cue the latest one.
        events.lastOrNull { it is TimerEvent.SegmentStarted }?.let {
            cues.phaseStart(s, phaseLabel((it as TimerEvent.SegmentStarted).segment.type, c))
        }
        for (event in events) {
            when (event) {
                is TimerEvent.Countdown -> cues.countdown(s, event.secondsLeft)
                TimerEvent.GoalReached -> cues.announce(s, "Goal reached")
                TimerEvent.Finished -> {
                    cues.announce(s, "Workout complete")
                    saveToLog(c)
                }
                is TimerEvent.SegmentStarted, is TimerEvent.RoundAdded -> Unit
            }
        }
    }

    /**
     * Edits the finished workout's log entry. Runs in the application scope so the write survives the
     * workout screen closing straight after.
     */
    fun updateLogEntry(change: (WorkoutLogEntity) -> WorkoutLogEntity) {
        scope.launch(lane) {
            val id = logEntryId ?: return@launch
            log.get(id)?.let { log.save(change(it)) }
        }
    }

    /** Every finished workout goes into the log; the finish screen can then add stats to it. */
    private fun saveToLog(c: IntervalConfig) {
        val e = engine ?: return
        val snap = e.snapshot(now())
        val source = (c.goal as? Goal.Distance)?.source
        val entry = WorkoutLogEntity(
            name = c.name,
            kind = when (source) {
                null -> LogKind.WORKOUT
                DistanceSource.Gps -> LogKind.GPS
                is DistanceSource.Treadmill -> LogKind.TREADMILL
            }.name,
            finishedAt = System.currentTimeMillis(),
            durationMs = snap.elapsedMs,
            distanceMeters = snap.distanceMeters,
            rounds = snap.segments.maxOfOrNull { it.round } ?: 0,
        )
        scope.launch(lane) {
            val id = log.save(entry)
            // Only attach the id if this is still the same workout on screen.
            if (engine === e) {
                logEntryId = id
                publish()
            }
        }
    }

    private fun now() = SystemClock.elapsedRealtime()

    private companion object {
        const val TICK_MS = 100L
    }
}
