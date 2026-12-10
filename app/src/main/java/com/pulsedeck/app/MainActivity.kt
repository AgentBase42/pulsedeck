package com.pulsedeck.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.pulsedeck.app.navigation.PulseDeckNavigation
import com.pulsedeck.app.session.WorkoutSession
import com.pulsedeck.app.ui.theme.PulseDeckTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var session: WorkoutSession

    private var openWorkoutRequest by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        // edge-to-edge skill: enable before setContent; every screen applies insets through Scaffold.
        // The app is always dark, so system bar icons stay light whatever the device theme is.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (intent.wantsWorkout()) openWorkoutRequest++
        setContent {
            PulseDeckTheme {
                PulseDeckNavigation(
                    openWorkoutRequest = openWorkoutRequest,
                    hasActiveWorkout = { session.state.value != null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.wantsWorkout()) openWorkoutRequest++
    }

    private fun Intent?.wantsWorkout() = this?.getBooleanExtra(EXTRA_OPEN_WORKOUT, false) == true

    companion object {
        const val EXTRA_OPEN_WORKOUT = "open_workout"
    }
}
