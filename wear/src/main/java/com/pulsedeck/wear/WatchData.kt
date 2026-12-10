package com.pulsedeck.wear

import android.content.Context
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.pulsedeck.core.timer.Exercise
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.wire.Wire
import com.pulsedeck.core.wire.WireLogEntry
import com.pulsedeck.core.wire.WirePaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/** Built in, so the watch is useful before (or without) the phone app. */
val BUILT_IN = listOf(
    IntervalConfig.TABATA,
    IntervalConfig(name = "30/30 HIIT", workSec = 30, restSec = 30, rounds = 10),
    IntervalConfig(name = "EMOM 10", workSec = 60, restSec = 0, rounds = 10, exercises = listOf(Exercise("Every minute"))),
    IntervalConfig(name = "Boxing rounds", workSec = 180, restSec = 60, rounds = 6, restLabel = "Corner", exercises = listOf(Exercise("Fight"))),
)

/** The workout list synced from the phone, plus sending finished workouts back to the phone's log. */
class WatchData(private val context: Context) : DataClient.OnDataChangedListener {

    private val _workouts = MutableStateFlow(BUILT_IN)
    val workouts: StateFlow<List<IntervalConfig>> = _workouts.asStateFlow()

    private val dataClient get() = Wearable.getDataClient(context)

    suspend fun load() {
        runCatching {
            val items = dataClient.dataItems.await()
            try {
                items.forEach { item -> if (item.uri.path == WirePaths.WORKOUTS) apply(DataMapItem.fromDataItem(item).dataMap.getString(KEY_JSON)) }
            } finally {
                items.release()
            }
        }
    }

    fun listen() = dataClient.addListener(this)
    fun stopListening() = dataClient.removeListener(this)

    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == WirePaths.WORKOUTS) {
                apply(DataMapItem.fromDataItem(event.dataItem).dataMap.getString(KEY_JSON))
            }
        }
    }

    private fun apply(json: String?) {
        val synced = Wire.decodeWorkouts(json ?: return).mapNotNull(Wire::toConfig)
        if (synced.isNotEmpty()) _workouts.value = synced
    }

    /** Best effort: sends to every connected phone. Returns true if at least one got it. */
    suspend fun sendToPhoneLog(entry: WireLogEntry): Boolean = runCatching {
        val bytes = Wire.encodeLog(entry).toByteArray()
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        nodes.forEach { Wearable.getMessageClient(context).sendMessage(it.id, WirePaths.LOG, bytes).await() }
        nodes.isNotEmpty()
    }.getOrDefault(false)

    private companion object {
        const val KEY_JSON = "json" // matches the phone's WearSync.KEY_JSON
    }
}
