package com.pulsedeck.app

import android.content.Context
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
import androidx.lifecycle.lifecycleScope
import com.pulsedeck.app.data.WorkoutRepository
import com.pulsedeck.app.navigation.PulseDeckNavigation
import com.pulsedeck.app.widget.QuickStartWidget
import com.pulsedeck.core.timer.IntervalConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.pulsedeck.app.session.WorkoutSession
import com.pulsedeck.app.ui.theme.PulseDeckTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var session: WorkoutSession
    @Inject lateinit var workouts: WorkoutRepository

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
        // Only act on a fresh launch, not when the activity is recreated after rotation.
        if (savedInstanceState == null) handleQuickStart(intent)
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
        handleQuickStart(intent)
    }

    override fun onStart() {
        super.onStart()
        // Cheap way to keep the widget's "latest workout" fresh after the user edits workouts.
        QuickStartWidget.refresh(this)
    }

    /** Starts a workout requested by the home screen widget or the Quick Settings tile. */
    private fun handleQuickStart(intent: Intent?) {
        val which = intent?.getStringExtra(EXTRA_QUICK_START) ?: return
        intent.removeExtra(EXTRA_QUICK_START)
        lifecycleScope.launch {
            val config = when (which) {
                QUICK_START_LATEST -> workouts.workouts.first().firstOrNull()?.config ?: IntervalConfig.TABATA
                else -> IntervalConfig.TABATA
            }
            if (session.state.value == null) session.start(config)
            // The session starts asynchronously; wait for it before switching screens.
            session.state.first { it != null }
            openWorkoutRequest++
        }
    }

    private fun Intent?.wantsWorkout() = this?.getBooleanExtra(EXTRA_OPEN_WORKOUT, false) == true

    companion object {
        const val EXTRA_OPEN_WORKOUT = "open_workout"
        const val EXTRA_QUICK_START = "quick_start"
        const val QUICK_START_TABATA = "tabata"
        const val QUICK_START_LATEST = "latest"

        fun quickStartIntent(context: Context, which: String): Intent =
            Intent(context, MainActivity::class.java)
                .setAction("com.pulsedeck.app.QUICK_START.$which") // distinct actions keep PendingIntents apart
                .putExtra(EXTRA_QUICK_START, which)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
