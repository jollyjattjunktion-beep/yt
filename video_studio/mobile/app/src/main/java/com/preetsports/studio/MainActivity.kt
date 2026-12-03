package com.preetsports.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PreAnalysisHome()
                }
            }
        }
    }
}

@Composable
private fun PreAnalysisHome() {
    var matchUrl by remember { mutableStateOf("") }
    var research by remember { mutableStateOf<MatchResearch?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("PREET SPORTS", style = MaterialTheme.typography.labelLarge)
        Text("AI Cricket Pre-Analysis Studio", style = MaterialTheme.typography.headlineMedium)
        Text("Create an 8–12 minute, 16:9 cricket analysis video from a match URL.")
        OutlinedTextField(
            value = matchUrl,
            onValueChange = { matchUrl = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("CREX / Cricbuzz match URL") },
            placeholder = { Text("https://...") },
            singleLine = true
        )
        Button(
            onClick = {
                scope.launch {
                    loading = true
                    error = null
                    research = null
                    try {
                        research = MatchUrlImporter().importMatch(iccUrl = "", cricbuzzUrl = matchUrl)
                    } catch (e: Exception) {
                        error = e.message ?: "Could not import this match."
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading && matchUrl.startsWith("https://")
        ) { Text(if (loading) "Importing match…" else "Import match data") }

        if (loading) CircularProgressIndicator()
        error?.let { Text("Import error: $it", color = MaterialTheme.colorScheme.error) }
        research?.let { result ->
            Text("Imported: ${result.matchTitle}", style = MaterialTheme.typography.titleLarge)
            Text("Venue: ${result.venue ?: "Needs verification"}")
            Text("Date/time: ${result.dateTime ?: "Needs verification"}")
            Text("Sources: ${result.pages.size}")
            result.warnings.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(8.dp))
            Text("Next modules: verified cricket analysis → Hinglish script → Mithi voice → graphics → MP4.")
        }
    }
}
