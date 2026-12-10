package com.pulsedeck.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pulsedeck.app.ui.theme.PulseDeckTheme

/** Shows the privacy policy. Health Connect opens this to explain why PulseDeck asks for access. */
class PrivacyPolicyActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContent {
            PulseDeckTheme {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("Privacy policy") },
                            navigationIcon = { IconButton(onClick = ::finish) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                        )
                    },
                ) { padding ->
                    Text(
                        PRIVACY_POLICY,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                    )
                }
            }
        }
    }
}

/** Kept in sync with docs/privacy-policy.md, which is the copy to host for the Play Store listing. */
const val PRIVACY_POLICY = """PulseDeck by Wise Wallet Wares

PulseDeck is a workout timer. Everything it stores stays on your phone. PulseDeck has no account, no ads and no analytics, and it does not send your data to Wise Wallet Wares or anyone else.

What PulseDeck stores on your phone
• Your saved workouts and settings.
• Your workout log: date, time, duration, distance, rounds, and any calories, heart rate, effort and notes you enter.

Location
Only for outdoor (GPS) distance goals, and only while that workout runs, to measure how far you've gone. PulseDeck does not store your route or location history.

Bluetooth
Only if you set up a heart rate strap, to read your heart rate during a workout.

Health Connect
Only if you turn on syncing. PulseDeck writes each logged workout (exercise session, distance and calories) and reads heart rate for the time of each workout to show its average in your log. PulseDeck does not read any other health data and never shares Health Connect data with anyone. You can remove access at any time in Health Connect settings.

Backups
Android may back up PulseDeck's data to your Google account if you have device backup on. Backup files and CSV exports you create are saved where you choose and are under your control.

Sharing
When you tap Share, PulseDeck creates an image of your workout summary and hands it to the app you pick. Nothing is shared unless you do this.

Deleting your data
Delete entries in the log, or uninstall the app to remove everything it stores.

Contact
Questions? Contact Wise Wallet Wares through the support email on the PulseDeck Play Store listing.
"""
