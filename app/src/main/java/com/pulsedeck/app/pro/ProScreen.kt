package com.pulsedeck.app.pro

import androidx.activity.compose.LocalActivity
import com.pulsedeck.app.ui.theme.ButtonLabelStyle
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.pulsedeck.app.BuildConfig
import com.pulsedeck.app.LegalActivity
import com.pulsedeck.app.LegalDoc
import com.pulsedeck.app.ui.theme.PulseColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ProViewModel @Inject constructor(val pro: ProManager) : ViewModel()

/** What Pro adds. The free app stays a complete workout timer. */
val PRO_FEATURES = listOf(
    "Health Connect sync" to "Share workouts with other apps that use Health Connect",
    "Heart rate straps" to "Live BPM from straps that use standard Bluetooth heart rate",
    "Your own circuits" to "Build workouts with as many moves as you like",
    "Full log history" to "Every week, month and year, not just the last 30 days",
    "Backup and CSV export" to "Keep your own copy and open your log in a spreadsheet",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProScreen(onBack: () -> Unit, viewModel: ProViewModel = hiltViewModel()) {
    val isPro by viewModel.pro.isPro.collectAsStateWithLifecycle()
    val price by viewModel.pro.price.collectAsStateWithLifecycle()
    val message by viewModel.pro.message.collectAsStateWithLifecycle()
    val debugUnlocked by viewModel.pro.debugUnlocked.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val context = LocalContext.current

    Scaffold(
        containerColor = PulseColors.Canvas,
        topBar = {
            TopAppBar(
                title = { Text("PulseDeck Pro") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    if (isPro) "You have Pro" else "One payment. No subscription.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (isPro) PulseColors.Lime else PulseColors.Ink,
                )
                Text(
                    if (isPro) "Thanks for supporting PulseDeck by Wise Wallet Wares." else "The timer, ready-made workouts, widget and sharing stay free.",
                    color = PulseColors.InkSoft,
                )
                Column(
                    Modifier.fillMaxWidth().background(PulseColors.Surface, PulseShapes.Card).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PRO_FEATURES.forEach { (title, detail) ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PulseColors.Lime, modifier = Modifier.padding(end = 12.dp, top = 2.dp))
                            Column {
                                Text(title, color = PulseColors.Ink, fontWeight = FontWeight.Bold)
                                Text(detail, color = PulseColors.InkSoft, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (!isPro) {
                    Button(
                        onClick = { activity?.let(viewModel.pro::buy) },
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        shape = PulseShapes.Pill,
                        colors = ButtonDefaults.buttonColors(containerColor = PulseColors.Lime, contentColor = PulseColors.Canvas),
                    ) { Text(price?.let { "Unlock Pro · $it" } ?: "Unlock Pro", style = ButtonLabelStyle) }
                    TextButton(onClick = viewModel.pro::restore, modifier = Modifier.fillMaxWidth()) { Text("Restore purchase") }
                }
                Text(
                    "Google Play handles payment and refunds. Ask Google Play within 48 hours of buying, or contact us after that through the support email on our Google Play page. Your legal rights still apply.",
                    color = PulseColors.InkSoft,
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { LegalActivity.open(context, LegalDoc.TERMS) }) { Text("Terms of use") }
                    TextButton(onClick = { LegalActivity.open(context, LegalDoc.PRIVACY) }) { Text("Privacy policy") }
                }
                message?.let { Text(it, color = PulseColors.InkSoft) }
                if (BuildConfig.DEBUG) {
                    ListItem(
                        headlineContent = { Text("Unlock Pro for testing") },
                        supportingContent = { Text("Debug builds only. Release builds never show this.") },
                        trailingContent = { Switch(checked = debugUnlocked, onCheckedChange = null) },
                        modifier = Modifier.toggleable(debugUnlocked, role = Role.Switch, onValueChange = viewModel.pro::setDebugUnlock),
                    )
                }
            }
        }
    }
}
