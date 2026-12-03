package com.preetsports.studio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.net.URI
import java.util.concurrent.TimeUnit

data class MatchSourcePage(
    val source: String,
    val url: String,
    val title: String,
    val description: String,
    val extractedText: String,
    val relatedLinks: Map<String, String>,
    val imageLinks: Map<String, String>
)

data class MatchResearch(
    val pages: List<MatchSourcePage>,
    val matchTitle: String,
    val venue: String?,
    val dateTime: String?,
    val squadUrl: String?,
    val scorecardUrl: String?,
    val warnings: List<String>
) {
    fun toPromptContext(): String = buildString {
        appendLine("MATCH RESEARCH — cite each source when presenting a fact.")
        pages.forEach { page ->
            appendLine("SOURCE: ${page.source} — ${page.url}")
            appendLine("PAGE TITLE: ${page.title}")
            if (page.description.isNotBlank()) appendLine("DESCRIPTION: ${page.description}")
            appendLine("EXTRACTED PAGE TEXT: ${page.extractedText.take(9000)}")
            page.relatedLinks.forEach { (label, url) -> appendLine("RELATED $label: $url") }
            page.imageLinks.forEach { (label, url) -> appendLine("IMAGE $label: $url") }
        }
        appendLine("VENUE: ${venue ?: "Not verified from supplied pages"}")
        appendLine("DATE/TIME: ${dateTime ?: "Not verified from supplied pages"}")
        appendLine("SQUAD URL: ${squadUrl ?: "Not found"}")
        appendLine("SCORECARD URL: ${scorecardUrl ?: "Not found"}")
        appendLine("Do not infer missing pitch reports, head-to-head figures, squads or player identities.")
        appendLine("A page being imported does not mean every statistic on it has been verified or extracted.")
    }
}

class MatchUrlImporter {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /** Import a primary fixture URL plus any optional research URLs, one per line in the UI. */
    suspend fun importMatch(matchUrls: List<String>): MatchResearch = withContext(Dispatchers.IO) {
        val urls = matchUrls.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        require(urls.isNotEmpty()) { "Enter at least one cricket match or research URL." }

        val pages = mutableListOf<MatchSourcePage>()
        val warnings = mutableListOf<String>()
        urls.forEachIndexed { index, url ->
            try {
                pages += fetch(url, if (index == 0) "Primary match source" else "Supplementary source")
            } catch (e: Exception) {
                warnings += "Could not import $url: ${e.message ?: "unknown error"}"
            }
        }
        require(pages.isNotEmpty()) {
            "No source could be imported. Check the URLs, internet connection and source availability."
        }

        val allText = pages.joinToString("\n") { it.extractedText }
        val venue = Regex(
            "(?:Venue|Ground|Stadium|Match venue)\\s*[:：-]\\s*([^|•·]{3,100})",
            RegexOption.IGNORE_CASE
        ).find(allText)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', ',')
        val date = Regex(
            "(?:Date\\s*(?:&|and)?\\s*Time|Match Date|Start Date|Date)\\s*[:：-]\\s*([^|•·]{3,100})",
            RegexOption.IGNORE_CASE
        ).find(allText)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', ',')
        val squad = pages.asSequence().flatMap { it.relatedLinks.entries.asSequence() }
            .firstOrNull { it.key.contains("squad", true) || it.key.contains("line-up", true) }?.value
        val scorecard = pages.asSequence().flatMap { it.relatedLinks.entries.asSequence() }
            .firstOrNull { it.key.contains("scorecard", true) || it.key.contains("score card", true) }?.value
        val title = pages.firstOrNull { it.title.isNotBlank() }?.title
            ?: "Cricket match research"

        if (venue == null) warnings += "Venue was not extracted from the supplied pages; verify it before narration."
        if (date == null) warnings += "Date/time was not extracted from the supplied pages; verify it before narration."
        if (squad == null) warnings += "No squad/line-up link was found. Do not present a confirmed playing XI."
        if (scorecard == null) warnings += "No scorecard link was found. Recent-match scorecards need a separate source."
        warnings += "Pitch report, head-to-head and recent-match statistics require explicit source evidence; a fixture page alone is not proof."
        MatchResearch(pages, title, venue, date, squad, scorecard, warnings)
    }

    /** Backward-compatible entry point for the earlier two-field importer. */
    suspend fun importMatch(iccUrl: String, cricbuzzUrl: String): MatchResearch =
        importMatch(listOf(iccUrl, cricbuzzUrl))

    suspend fun fetchTrustedSupplementary(rawUrl: String, source: String): MatchSourcePage =
        withContext(Dispatchers.IO) { fetch(rawUrl, source) }

    private fun sourceName(host: String): String = when {
        host == "ai11.in" || host.endsWith(".ai11.in") -> "AI11"
        host == "perfectlineup.in" || host.endsWith(".perfectlineup.in") -> "PerfectLineup"
        host == "teamgeneration.in" || host.endsWith(".teamgeneration.in") -> "TeamGeneration"
        host == "crex.com" || host.endsWith(".crex.com") -> "CREX"
        host == "cricbuzz.com" || host.endsWith(".cricbuzz.com") -> "Cricbuzz"
        host == "espncricinfo.com" || host.endsWith(".espncricinfo.com") -> "ESPNcricinfo"
        host == "icc-cricket.com" || host.endsWith(".icc-cricket.com") -> "ICC"
        host == "howstat.com" || host.endsWith(".howstat.com") -> "Howstat"
        else -> "Cricket source"
    }

    private fun fetch(rawUrl: String, source: String): MatchSourcePage {
        val uri = URI(rawUrl.trim())
        val host = uri.host?.lowercase().orEmpty()
        val approvedHosts = listOf(
            "icc-cricket.com", "cricbuzz.com", "espncricinfo.com", "howstat.com",
            "crex.com", "ai11.in", "perfectlineup.in", "teamgeneration.in"
        )
        require(uri.scheme == "https" && approvedHosts.any { host == it || host.endsWith(".$it") }) {
            "Only approved HTTPS cricket-source domains are accepted (AI11, PerfectLineup, TeamGeneration, CREX, Cricbuzz, ICC, ESPNcricinfo and Howstat)."
        }
        val request = Request.Builder().url(uri.toASCIIString())
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
            .header("Accept-Language", "en-US,en;q=0.9")
            .get().build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("$source returned HTTP ${response.code}")
            val html = response.body?.string().orEmpty()
            require(html.isNotBlank()) { "$source returned an empty page." }
            val doc = Jsoup.parse(html, uri.toString())
            val title = doc.selectFirst("meta[property=og:title]")?.attr("content")
                ?.takeIf { it.isNotBlank() } ?: doc.title()
            val description = doc.selectFirst("meta[name=description]")?.attr("content")
                ?: doc.selectFirst("meta[property=og:description]")?.attr("content").orEmpty()

            // Capture useful structured metadata before removing scripts.
            val structuredText = doc.select("script[type=application/ld+json]")
                .joinToString(" ") { it.data().ifBlank { it.html() } }
            val headings = doc.select("h1, h2, h3").joinToString(" ") { it.text() }
            doc.select(
                "script, style, nav, footer, header, noscript, aside, form, [role=navigation], " +
                    "[aria-label*=menu i], .navbar, .navigation, .trending, .recommendations, " +
                    ".video-recommendations, .ad, .advertisement"
            ).remove()
            val main = doc.selectFirst("main, article, [role=main]") ?: doc.body()
            val bodyText = main?.text().orEmpty().replace(Regex("\\s+"), " ").trim()
                .takeIf { it.length >= 60 }
                ?: doc.body()?.text().orEmpty().replace(Regex("\\s+"), " ").trim()
            val text = listOf(title, description, headings, structuredText, bodyText)
                .filter { it.isNotBlank() }.distinct().joinToString(" ")
                .replace(Regex("\\s+"), " ").trim()

            val links = linkedMapOf<String, String>()
            doc.select("a[href]").forEach { a ->
                val label = a.text().trim().ifBlank { a.attr("aria-label").trim() }
                val href = a.absUrl("href")
                val relevant = listOf("squad", "scorecard", "info", "pitch", "head to head",
                    "recent", "results", "stats", "playing xi", "line-up", "lineup", "venue")
                    .any { label.contains(it, true) || href.contains(it, true) }
                if (label.isNotBlank() && href.startsWith("https://") && relevant) {
                    links[label.take(60)] = href
                }
            }
            val images = linkedMapOf<String, String>()
            doc.select("img").forEach { img ->
                val label = img.attr("alt").ifBlank { img.attr("title") }.trim()
                val imageUrl = img.absUrl("src").ifBlank { img.absUrl("data-src") }
                if (label.isNotBlank() && imageUrl.startsWith("https://") && images.size < 40) {
                    images[label.take(80)] = imageUrl
                }
            }
            MatchSourcePage(sourceName(host).ifBlank { source }, uri.toString(), title,
                description, text.take(24000), links, images)
        }
    }
}
