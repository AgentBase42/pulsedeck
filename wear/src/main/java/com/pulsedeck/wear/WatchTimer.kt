package com.pulsedeck.wear

import android.content.Context
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PlanBuilder
import com.pulsedeck.core.timer.TimerEngine
import com.pulsedeck.core.timer.TimerEvent
import com.pulsedeck.core.timer.TimerSnapshot
import com.pulsedeck.core.timer.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class WatchSession(val config: IntervalConfig, val snapshot: TimerSnapshot)

/** Runs the same pure timer engine as the phone, with wrist haptics as the cues. */
class WatchTimer(context: Context, private val scope: CoroutineScope) {

    private val vibrator: Vibrator? = context.getSystemService(VibratorManager::class.java)?.defaultVibrator

    private val _session = MutableStateFlow<WatchSession?>(null)
    val session: StateFlow<WatchSession?> = _session.asStateFlow()

    private var engine: TimerEngine? = null
    private var config: IntervalConfig? = null
    private var ticker: Job? = null

    fun start(newConfig: IntervalConfig) {
        stop()
        val e = TimerEngine(PlanBuilder.build(newConfig))
        engine = e
        config = newConfig
        handle(e.start(now()))
        publish()
        ticker = scope.launch {
            while (isActive) {
                handle(e.tick(now(), null))
                publish()
                if (e.status == TimerStatus.FINISHED) break
                delay(100)
            }
        }
    }

    fun togglePause() {
        val e = engine ?: return
        if (e.status == TimerStatus.PAUSED) e.resume(now()) else e.pause(now())
        publish()
    }

    fun skip() {
        engine?.let { handle(it.skip(now())) }
        publish()
    }

    fun stop() {
        ticker?.cancel()
        ticker = null
        engine = null
        config = null
        _session.value = null
    }

    private fun publish() {
        val e = engine ?: return
        _session.value = WatchSession(config ?: return, e.snapshot(now()))
    }

    private fun handle(events: List<TimerEvent>) {
        if (events.any { it is TimerEvent.Finished }) buzz(longArrayOf(0, 300, 120, 300, 120, 300))
        else if (events.any { it is TimerEvent.SegmentStarted }) buzz(longArrayOf(0, 220, 100, 220))
        else if (events.any { it is TimerEvent.Countdown }) buzz(longArrayOf(0, 60))
    }

    private fun buzz(pattern: LongArray) {
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private fun now() = SystemClock.elapsedRealtime()
}
