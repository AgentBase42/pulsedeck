package com.pulsedeck.app.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * Asks for what a workout needs right before it starts: notifications (Android 13+) for the lock-screen
 * controls, and location only for outdoor distance goals. The workout starts whatever the answer is; a
 * GPS goal without location just shows that it is waiting for GPS.
 */
@Composable
fun rememberStartGate(onReady: () -> Unit): (needsLocation: Boolean) -> Unit {
    val latestOnReady = rememberUpdatedState(onReady)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        latestOnReady.value()
    }
    return remember(launcher) {
        { needsLocation: Boolean ->
            val permissions = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
                if (needsLocation) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }
            if (permissions.isEmpty()) latestOnReady.value() else launcher.launch(permissions.toTypedArray())
        }
    }
}
