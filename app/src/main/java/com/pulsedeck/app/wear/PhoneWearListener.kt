package com.pulsedeck.app.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.pulsedeck.app.data.LogKind
import com.pulsedeck.app.data.WorkoutLogEntity
import com.pulsedeck.app.data.WorkoutLogRepository
import com.pulsedeck.app.health.HealthSync
import com.pulsedeck.core.wire.Wire
import com.pulsedeck.core.wire.WirePaths
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.runBlocking

/** Receives workouts finished on the watch and adds them to the phone's log. */
@AndroidEntryPoint
class PhoneWearListener : WearableListenerService() {

    @Inject lateinit var log: WorkoutLogRepository
    @Inject lateinit var health: HealthSync

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WirePaths.LOG) return
        val wire = Wire.decodeLog(event.data.decodeToString()) ?: return
        // Called on a background thread; blocking keeps the service alive until the write finishes.
        runBlocking {
            val id = log.save(
                WorkoutLogEntity(
                    name = wire.name,
                    kind = runCatching { LogKind.valueOf(wire.kind) }.getOrDefault(LogKind.WORKOUT).name,
                    finishedAt = wire.finishedAt,
                    durationMs = wire.durationMs,
                    distanceMeters = wire.distanceMeters,
                    rounds = wire.rounds,
                    notes = "Logged on watch",
                ),
            )
            log.get(id)?.let { health.sync(it) }
        }
    }
}
