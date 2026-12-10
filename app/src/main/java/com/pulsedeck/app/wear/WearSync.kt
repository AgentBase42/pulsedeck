package com.pulsedeck.app.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.pulsedeck.app.data.Presets
import com.pulsedeck.app.data.WorkoutRepository
import com.pulsedeck.app.di.ApplicationScope
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.wire.Wire
import com.pulsedeck.core.wire.WirePaths
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Keeps the watch's workout list in step with the phone: Quick Tabata, the user's saved workouts, then
 * the ready-made ones. Published as one DataItem, so the watch gets it even if it connects later.
 */
@Singleton
class WearSync @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val workouts: WorkoutRepository,
) {
    fun start() {
        scope.launch {
            workouts.workouts.distinctUntilChanged().collect { saved ->
                val list = (listOf(IntervalConfig.TABATA) + saved.map { it.config } + Presets.all.map { it.config })
                    .mapNotNull(Wire::fromConfig)
                    .take(MAX_WORKOUTS)
                // Fails quietly on phones without Wear OS support (no Play services wearable API).
                runCatching {
                    val request = PutDataMapRequest.create(WirePaths.WORKOUTS).apply {
                        dataMap.putString(KEY_JSON, Wire.encodeWorkouts(list))
                    }.asPutDataRequest().setUrgent()
                    Wearable.getDataClient(context).putDataItem(request).await()
                }
            }
        }
    }

    companion object {
        const val KEY_JSON = "json"
        /** DataItems are capped at 100 KB; 60 workouts is far below that. */
        private const val MAX_WORKOUTS = 60
    }
}
