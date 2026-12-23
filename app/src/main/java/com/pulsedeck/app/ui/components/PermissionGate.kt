package com.pulsedeck.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Asks for what a workout needs right before it starts: notifications (Android 13+) for the lock-screen
 * controls, and location only for outdoor distance goals. Before the system prompt, a short primer says
 * why, so the request never arrives cold. The workout starts whatever the answer is; a GPS goal without
 * location just shows that it is waiting for GPS.
 */
/**
 * Permissions already explained in this app run, so a denied one doesn't nag before every workout. Tracked
 * per permission: having explained notifications must never let the location prompt appear cold.
 */
private val primedThisRun = mutableSetOf<String>()

@Composable
fun rememberStartGate(onReady: () -> Unit): (needsLocation: Boolean) -> Unit {
    val context = LocalContext.current
    val latestOnReady = rememberUpdatedState(onReady)
    var primer by remember { mutableStateOf<List<String>?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        latestOnReady.value()
    }

    primer?.let { missing ->
        val location = missing.any { it == Manifest.permission.ACCESS_FINE_LOCATION }
        val notifications = missing.any { it == Manifest.permission.POST_NOTIFICATIONS }
        AlertDialog(
            onDismissRequest = { primer = null },
            title = { Text(if (location) "Measure your run" else "Keep the timer on your lock screen") },
            text = {
                Text(
                    buildString {
                        if (location) append("PulseDeck uses GPS while this run is going to count your distance and add rounds until you reach your goal. Your total distance is saved in your log. Your route isn't saved, and your location isn't sent anywhere.")
                        if (location && notifications) append("\n\n")
                        if (notifications) append("A notification shows the countdown with pause and skip, so you can lock your phone mid-workout.")
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    primer = null
                    launcher.launch(missing.toTypedArray())
                }) { Text("Continue") }
            },
            dismissButton = {
                // Starting anyway is fine: the timer works without either permission.
                TextButton(onClick = {
                    primer = null
                    latestOnReady.value()
                }) { Text("Start without") }
            },
        )
    }

    return remember(launcher) {
        { needsLocation: Boolean ->
            val missing = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
                if (needsLocation) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
            when {
                missing.isEmpty() -> latestOnReady.value()
                primedThisRun.containsAll(missing) -> launcher.launch(missing.toTypedArray())
                else -> {
                    primedThisRun += missing
                    primer = missing
                }
            }
        }
    }
}
