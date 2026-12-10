package com.pulsedeck.app.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.pulsedeck.app.MainActivity
import com.pulsedeck.app.R
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Format
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.TimerStatus
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the process alive while a workout runs and shows a lock-screen
 * notification with pause, skip and stop. The timer itself lives in [WorkoutSession].
 */
@AndroidEntryPoint
class WorkoutService : LifecycleService() {

    @Inject lateinit var session: WorkoutSession
    @Inject lateinit var gps: GpsDistanceTracker

    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }
    private var inForeground = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
        lifecycleScope.launch {
            // The notification uses a system chronometer, so it only needs rebuilding when the segment or
            // pause state changes, not every tick.
            session.state
                .map { state -> state?.let { Triple(it.snapshot.segmentIndex, it.snapshot.status, it.snapshot.segments.size) } to state }
                .distinctUntilChanged { old, new -> old.first == new.first }
                .collect { (_, state) ->
                    when {
                        state == null -> stopService()
                        state.snapshot.status == TimerStatus.FINISHED -> {
                            notificationManager.notify(NOTIFICATION_ID, buildNotification(state))
                            stopService(keepNotification = true)
                        }
                        else -> {
                            val notification = buildNotification(state)
                            if (!inForeground) goForeground(notification, state) else notificationManager.notify(NOTIFICATION_ID, notification)
                        }
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> session.togglePause()
            ACTION_SKIP -> session.skip()
            ACTION_STOP -> session.stop()
        }
        // Android requires startForeground soon after startForegroundService, even before the first state.
        if (!inForeground) {
            session.state.value?.let { goForeground(buildNotification(it), it) }
                ?: goForeground(placeholderNotification(), null)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    private fun goForeground(notification: Notification, state: SessionState?) {
        val usesGps = (state?.config?.goal as? Goal.Distance)?.source == DistanceSource.Gps
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // The location type is only allowed with location permission; without it the timer still runs.
            if (usesGps && gps.hasPermission()) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && usesGps && gps.hasPermission()) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        inForeground = true
    }

    private fun stopService(keepNotification: Boolean = false) {
        ServiceCompat.stopForeground(this, if (keepNotification) ServiceCompat.STOP_FOREGROUND_DETACH else ServiceCompat.STOP_FOREGROUND_REMOVE)
        inForeground = false
        stopSelf()
    }

    private fun buildNotification(state: SessionState): Notification {
        val snapshot = state.snapshot
        val segment = snapshot.segment
        val finished = snapshot.status == TimerStatus.FINISHED
        val paused = snapshot.status == TimerStatus.PAUSED
        val title = when {
            finished -> "Workout complete"
            segment == null -> state.config.name
            else -> buildString {
                append(phaseLabel(segment.type, state.config))
                if (segment.round > 0) append(" · round ${segment.round} of ${snapshot.projectedRounds}")
            }
        }
        val text = when {
            finished -> "${state.config.name} · ${Format.duration(snapshot.elapsedMs)}"
            paused -> "Paused · ${Format.countdown(snapshot.segmentRemainingMs)} left"
            else -> snapshot.next?.let { "Next: ${phaseLabel(it.type, state.config)} ${Format.duration(it.durationMs)}" } ?: "Last one"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent())
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(!finished)
            .apply {
                if (!finished && !paused) {
                    setUsesChronometer(true)
                    setChronometerCountDown(true)
                    setShowWhen(true)
                    setWhen(System.currentTimeMillis() + snapshot.segmentRemainingMs)
                }
                if (!finished) {
                    addAction(0, getString(if (paused) R.string.action_resume else R.string.action_pause), serviceIntent(ACTION_TOGGLE_PAUSE))
                    addAction(0, getString(R.string.action_skip), serviceIntent(ACTION_SKIP))
                    addAction(0, getString(R.string.action_stop), serviceIntent(ACTION_STOP))
                }
            }
            .build()
    }

    private fun placeholderNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(getString(R.string.app_name))
            .setSilent(true)
            .build()

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_WORKOUT, true),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun serviceIntent(action: String): PendingIntent = PendingIntent.getService(
        this,
        action.hashCode(),
        Intent(this, WorkoutService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_LOW)
            .apply { description = getString(R.string.notification_channel_description) }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "active_workout"
        const val NOTIFICATION_ID = 42
        const val ACTION_TOGGLE_PAUSE = "com.pulsedeck.app.action.TOGGLE_PAUSE"
        const val ACTION_SKIP = "com.pulsedeck.app.action.SKIP"
        const val ACTION_STOP = "com.pulsedeck.app.action.STOP"
    }
}
