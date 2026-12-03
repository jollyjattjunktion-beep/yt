package com.preetsports.studio

import androidx.activity.ComponentActivity
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.net.URI

class MainActivity : ComponentActivity() {
    private val importer = MatchUrlImporter()
    private lateinit var urlInput: EditText
    private lateinit var status: TextView
    private lateinit var importButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun showHome() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
            setBackgroundColor(Color.rgb(8, 13, 25))
        }
        val title = TextView(this).apply {
            text = "PREET SPORTS\nCRICKET PRE-ANALYSIS STUDIO"
            textSize = 25f
            setTextColor(Color.WHITE)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        page.addView(title)
        page.addView(label("Paste one AI11, PerfectLineup, CREX or Cricbuzz match URL."))
        urlInput = EditText(this).apply {
            hint = "https://www.ai11.in/cricket/series/…/match/…"
            setHintTextColor(0xFF8290A8.toInt())
            setTextColor(Color.WHITE)
            minLines = 2
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(0xFF17243A.toInt())
        }
        page.addView(urlInput, LinearLayout.LayoutParams(-1, dp(100)).apply { topMargin = dp(18) })
        importButton = Button(this).apply {
            text = "IMPORT MATCH & CREATE GRAPHICS"
            setOnClickListener { importMatch() }
        }
        page.addView(importButton, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(16) })
        status = label("Ready. Only source-verified details are populated; missing facts stay unverified.")
        page.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        page.addView(label("OUTPUT\n8 broadcast-style 1920 × 1080 PNG graphics\nPreview • thumbnails • regenerate • Gallery export"))
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private fun importMatch() {
        val url = urlInput.text.toString().trim()
        if (!isAllowedUrl(url)) {
            status.text = "Enter a valid HTTPS match URL from AI11, PerfectLineup, CREX, Cricbuzz, ICC or ESPNcricinfo."
            return
        }
        importButton.isEnabled = false
        status.text = "Reading match page…"
        lifecycleScope.launch {
            try {
                var research = try {
                    importer.importMatch(url)
                } catch (httpError: Exception) {
                    // WebCapture-style WebView fallback handles JavaScript-rendered fixture pages.
                    val rendered = BrowserRenderedMatchCapture(this@MainActivity).capture(url)
                    MatchResearch(
                        pages = listOf(rendered),
                        matchTitle = rendered.title,
                        venue = null,
                        dateTime = null,
                        squadUrl = null,
                        scorecardUrl = null,
                        warnings = listOf("Used browser-rendered extraction because direct HTML retrieval failed: ${httpError.message}")
                    )
                }
                val firstPage = research.pages.firstOrNull()
                if (firstPage == null || firstPage.extractedText.length < 350) {
                    try {
                        val rendered = BrowserRenderedMatchCapture(this@MainActivity).capture(url)
                        research = research.copy(
                            pages = listOf(rendered) + research.pages,
                            matchTitle = rendered.title.ifBlank { research.matchTitle },
                            warnings = research.warnings + "Added JavaScript-rendered page content using the WebCapture WebView fallback."
                        )
                    } catch (browserError: Exception) {
                        research = research.copy(warnings = research.warnings + "Browser-rendered extraction also failed: ${browserError.message}")
                    }
                }
                val primary = research.pages.first()
                val names = splitTeams(research.matchTitle)
                val match = GraphicsMatch(
                    competition = competitionFromUrl(url),
                    dateTime = research.dateTime,
                    venue = research.venue,
                    matchNumber = Regex("(?i)(\\d{1,3})(?:st|nd|rd|th)[ -]?match")
                        .find(research.matchTitle)?.groupValues?.getOrNull(1),
                    format = "T20",
                    team1 = names.first,
                    team2 = names.second,
                    team1Short = names.first?.split(" ")?.mapNotNull { it.firstOrNull()?.toString() }?.joinToString(""),
                    team2Short = names.second?.split(" ")?.mapNotNull { it.firstOrNull()?.toString() }?.joinToString(""),
                    sourceLabel = primary.source + " · " + primary.url
                )
                status.text = buildString {
                    appendLine("Imported: " + research.matchTitle)
                    appendLine("Venue: " + (research.venue ?: "Needs verification"))
                    appendLine("Date/time: " + (research.dateTime ?: "Needs verification"))
                    appendLine("Sources: " + research.pages.size)
                    research.warnings.forEach { appendLine("• " + it) }
                    appendLine()
                    append("Research is not a confirmed playing XI. Missing facts are not fabricated.")
                }
                setContentView(GraphicsPreviewScreen(this@MainActivity, match))
            } catch (e: Exception) {
                status.text = "Import failed: " + (e.message ?: "Unknown error") + ". Try a directly accessible fixture page."
            } finally {
                importButton.isEnabled = true
            }
        }
    }

    private fun splitTeams(title: String): Pair<String?, String?> {
        val infoIndex = title.indexOf(" Match Info", ignoreCase = true)
        val withoutInfo = if (infoIndex >= 0) title.substring(0, infoIndex) else title
        val clean = withoutInfo.substringBefore(" - ")
            .replace(Regex("(?i)^imported:\\s*"), "").trim()
        val parts = clean.split(Regex("(?i)\\s+vs\\.?\\s+"), limit = 2)
        return if (parts.size == 2) parts[0].trim() to parts[1].trim() else null to null
    }

    private fun competitionFromUrl(url: String): String? {
        val path = runCatching { URI(url).path }.getOrNull() ?: return null
        val slug = Regex("/series/([^/]+)/").find(path)?.groupValues?.getOrNull(1) ?: return null
        return slug.split("-").joinToString(" ") { it.replaceFirstChar { ch -> ch.uppercase() } }
    }

    private fun isAllowedUrl(raw: String): Boolean = runCatching {
        val uri = URI(raw)
        val host = uri.host?.lowercase().orEmpty()
        uri.scheme == "https" && listOf("ai11.in", "perfectlineup.in", "crex.com", "cricbuzz.com", "icc-cricket.com", "espncricinfo.com", "howstat.com")
            .any { host == it || host.endsWith("." + it) }
    }.getOrDefault(false)

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 15f
        setTextColor(0xFFEAF0FF.toInt())
        setPadding(0, dp(14), 0, dp(6))
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
