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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.File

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
    var supplementaryUrls by remember { mutableStateOf("") }
    var research by remember { mutableStateOf<MatchResearch?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var ttsStatus by remember { mutableStateOf("Mithi runtime not checked") }
    var ttsBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("PREET SPORTS", style = MaterialTheme.typography.labelLarge)
        Text("AI Cricket Pre-Analysis Studio", style = MaterialTheme.typography.headlineMedium)
        Text("Create an 8–12 minute, 16:9 cricket analysis video.")
        OutlinedTextField(
            value = matchUrl,
            onValueChange = { matchUrl = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Primary match URL (AI11 / CREX / Cricbuzz)") },
            placeholder = { Text("https://www.ai11.in/cricket/...") },
            singleLine = true
        )
        OutlinedTextField(
            value = supplementaryUrls,
            onValueChange = { supplementaryUrls = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Optional research URLs (one per line)") },
            placeholder = { Text("PerfectLineup, CREX, venue stats, scorecards…") },
            minLines = 2
        )
        Button(
            onClick = {
                scope.launch {
                    loading = true
                    error = null
                    research = null
                    try {
                        val urls = listOf(matchUrl) + supplementaryUrls
                            .lines().flatMap { it.split(",") }.map { it.trim() }
                        research = MatchUrlImporter().importMatch(urls)
                    } catch (e: Exception) {
                        error = e.message ?: "Could not import this match."
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading && matchUrl.startsWith("https://")
        ) { Text(if (loading) "Importing sources…" else "Import match + research sources") }

        if (loading) CircularProgressIndicator()
        error?.let { Text("Import error: $it", color = MaterialTheme.colorScheme.error) }
        research?.let { result ->
            Text("Imported: ${result.matchTitle}", style = MaterialTheme.typography.titleLarge)
            Text("Venue: ${result.venue ?: "Needs verification"}")
            Text("Date/time: ${result.dateTime ?: "Needs verification"}")
            Text("Sources imported: ${result.pages.size}")
            result.pages.forEach { page ->
                Text("• ${page.source}: ${page.title}", style = MaterialTheme.typography.bodySmall)
            }
            result.warnings.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            Text("Research is not a confirmed playing XI. Imported page text is not automatically verified match statistics.")
            Spacer(Modifier.height(8.dp))
            Text("Next: cricket analysis → Hinglish script → voice → graphics → MP4.")
        }

        Spacer(Modifier.height(18.dp))
        Text("LOCAL HINDI VOICE", style = MaterialTheme.typography.titleMedium)
        Text(ttsStatus, style = MaterialTheme.typography.bodySmall)
        Button(
            enabled = !ttsBusy,
            onClick = {
                scope.launch {
                    ttsBusy = true
                    ttsStatus = "Checking localhost Mithi runtime…"
                    val available = MithiLocalTtsEngine().isAvailable()
                    ttsStatus = if (available) "Mithi local runtime connected."
                        else "Not connected. Start the Termux Mithi runtime; see mobile/mithi_runtime/README.md."
                    ttsBusy = false
                }
            }
        ) { Text("Check Mithi connection") }
        Button(
            enabled = !ttsBusy,
            onClick = {
                scope.launch {
                    ttsBusy = true
                    ttsStatus = "Generating a short local Hindi voice preview…"
                    try {
                        val out = File(context.filesDir, "voice-preview.wav")
                        MithiLocalTtsEngine().synthesize(
                            text = "नमस्कार दोस्तों, प्रीत स्पोर्ट्स में आपका स्वागत है। आज के मुकाबले का विश्लेषण शुरू करते हैं।",
                            outputWav = out,
                            voice = "satvik",
                            language = "hi"
                        )
                        ttsStatus = "Voice preview created: ${out.name} (${out.length()} bytes)"
                    } catch (e: Exception) {
                        ttsStatus = "Voice preview failed: ${e.message}"
                    } finally {
                        ttsBusy = false
                    }
                }
            }
        ) { Text("Generate Hindi voice preview") }
    }
}
