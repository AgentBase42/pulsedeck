package com.pulsedeck.app.session

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Cumulative outdoor distance from the platform GPS provider. No Play Services dependency, so it works on
 * every device that has GPS.
 */
@Singleton
class GpsDistanceTracker @Inject constructor(@ApplicationContext private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Emits the total meters covered since collection started. */
    @SuppressLint("MissingPermission") // Checked by hasPermission() before requesting updates.
    fun distanceMeters(): Flow<Double> {
        if (!hasPermission()) return emptyFlow()
        val manager = context.getSystemService(LocationManager::class.java) ?: return emptyFlow()
        return callbackFlow {
            var last: Location? = null
            var total = 0.0
            val listener = LocationListener { fix ->
                // Poor fixes jitter around a standing runner and would inflate the distance.
                if (fix.hasAccuracy() && fix.accuracy > MAX_ACCURACY_METERS) return@LocationListener
                val previous = last
                if (previous == null) {
                    last = fix
                    trySend(total)
                    return@LocationListener
                }
                val step = previous.distanceTo(fix)
                if (step >= MIN_STEP_METERS) {
                    total += step
                    last = fix
                    trySend(total)
                }
            }
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, INTERVAL_MS, 0f, listener, Looper.getMainLooper())
            awaitClose { manager.removeUpdates(listener) }
        }
    }

    private companion object {
        const val INTERVAL_MS = 1_000L
        const val MAX_ACCURACY_METERS = 25f
        const val MIN_STEP_METERS = 2f
    }
}
