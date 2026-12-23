package com.pulsedeck.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pulsedeck.app.ui.theme.PulseDeckTheme

/** The documents in assets/legal, in the order Settings lists them. */
enum class LegalDoc(val title: String, val asset: String) {
    PRIVACY("Privacy policy", "legal/privacy-policy.md"),
    TERMS("Terms of use", "legal/terms.md"),
    LICENSES("Open-source licenses", "legal/licenses.md"),
}

/** Shows one legal document. Health Connect opens it with no extra, which means the privacy policy. */
class LegalActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val requested = intent.getStringExtra(EXTRA_DOC)
        val doc = LegalDoc.entries.firstOrNull { it.name == requested } ?: LegalDoc.PRIVACY
        val blocks = parseLegalText(assets.open(doc.asset).bufferedReader().use { it.readText() })
            // The app bar already shows the title.
            .filterNot { it is LegalBlock.Title }
        setContent {
            PulseDeckTheme {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(doc.title) },
                            navigationIcon = { IconButton(onClick = ::finish) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                        )
                    },
                ) { padding ->
                    LazyColumn(
                        Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        items(blocks) { LegalBlockText(it) }
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_DOC = "legal_doc"

        fun open(context: Context, doc: LegalDoc) =
            context.startActivity(Intent(context, LegalActivity::class.java).putExtra(EXTRA_DOC, doc.name))
    }
}

@Composable
private fun LegalBlockText(block: LegalBlock) {
    val width = Modifier.widthIn(max = 640.dp).fillMaxWidth()
    val body = MaterialTheme.typography.bodyMedium
    when (block) {
        is LegalBlock.Title, is LegalBlock.Heading -> Text(
            block.text,
            style = MaterialTheme.typography.titleMedium,
            modifier = width.padding(top = 20.dp, bottom = 4.dp).semantics { heading() },
        )
        is LegalBlock.Bullet -> Row(width.padding(vertical = 4.dp)) {
            Text("•", style = body, modifier = Modifier.padding(end = 10.dp).clearAndSetSemantics {})
            Text(block.text, style = body)
        }
        is LegalBlock.Paragraph -> Text(block.text, style = body, modifier = width.padding(vertical = 6.dp))
    }
}
