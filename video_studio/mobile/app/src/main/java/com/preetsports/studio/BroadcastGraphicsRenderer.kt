package com.preetsports.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Renders eight original Preet Sports broadcast slides as 1920x1080 PNG files.
 * Call on the main thread using a dedicated WebView attached to the Activity view
 * hierarchy. The renderer temporarily owns that WebView's WebViewClient.
 */
data class GraphicsMatch(
    val competition: String? = null,
    val dateTime: String? = null,
    val venue: String? = null,
    val matchNumber: String? = null,
    val format: String? = "T20",
    val stage: String? = null,
    val team1: String? = null,
    val team2: String? = null,
    val team1Short: String? = null,
    val team2Short: String? = null,
    val recentForm: RecentFormGraphics? = null,
    val headToHead: HeadToHeadGraphics? = null,
    val venueStats: VenueGraphics? = null,
    val topBatters: List<BatterGraphics> = emptyList(),
    val topBowlers: List<BowlerGraphics> = emptyList(),
    val playerBattles: List<PlayerBattleGraphics> = emptyList(),
    val analysis: TacticalGraphics? = null,
    val sourceLabel: String? = null
)

data class RecentFormGraphics(
    val team1: List<String> = emptyList(),
    val team2: List<String> = emptyList(),
    val team1Summary: String? = null,
    val team2Summary: String? = null
)
data class HeadToHeadGraphics(
    val team1Wins: String? = null,
    val team2Wins: String? = null,
    val draws: String? = null,
    val recent: List<H2HResultGraphics> = emptyList()
)
data class H2HResultGraphics(val date: String? = null, val match: String? = null, val result: String? = null)
data class VenueGraphics(
    val ground: String? = null,
    val averageFirstInnings: String? = null,
    val paceWickets: String? = null,
    val spinWickets: String? = null,
    val pitchType: String? = null,
    val pitchNote: String? = null,
    val weather: String? = null,
    val dew: String? = null
)
data class BatterGraphics(
    val name: String,
    val team: String? = null,
    val runs: String? = null,
    val average: String? = null,
    val strikeRate: String? = null
)
data class BowlerGraphics(
    val name: String,
    val team: String? = null,
    val wickets: String? = null,
    val economy: String? = null,
    val average: String? = null
)
data class PlayerBattleGraphics(
    val batter: String,
    val bowler: String,
    val batterNote: String? = null,
    val bowlerNote: String? = null,
    val evidence: String? = null
)
data class TacticalGraphics(
    val team1Strength: String? = null,
    val team1Risk: String? = null,
    val team2Strength: String? = null,
    val team2Risk: String? = null,
    val keyFactor: String? = null,
    val outlook: String? = null
)

data class GraphicsRenderResult(val files: List<File>, val errors: List<String>)

class BroadcastGraphicsRenderer {
    companion object {
        const val WIDTH = 1920
        const val HEIGHT = 1080
        private val slideIds = listOf("intro", "form", "h2h", "venue", "batting", "bowling", "battles", "verdict")
    }

    private val handler = Handler(Looper.getMainLooper())

    fun renderAll(
        webView: WebView,
        match: GraphicsMatch,
        outputDirectory: File,
        onProgress: (completed: Int, total: Int, slideName: String) -> Unit = { _, _, _ -> },
        onComplete: (GraphicsRenderResult) -> Unit
    ) {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "renderAll must be called on the Android main thread."
        }
        require(outputDirectory.mkdirs() || outputDirectory.isDirectory) {
            "Cannot create graphics output directory: ${outputDirectory.absolutePath}"
        }
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.setBackgroundColor(android.graphics.Color.rgb(8, 13, 25))
        val data = toJson(match).toString()
        val files = mutableListOf<File>()
        val errors = mutableListOf<String>()
        var finished = false

        fun finish() {
            if (!finished) {
                finished = true
                onComplete(GraphicsRenderResult(files.toList(), errors.toList()))
            }
        }

        fun capture(index: Int) {
            if (index >= slideIds.size) {
                finish()
                return
            }
            val slideId = slideIds[index]
            webView.evaluateJavascript("window.renderSlide('$slideId')") {
                handler.postDelayed({
                    try {
                        webView.measure(
                            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY)
                        )
                        webView.layout(0, 0, WIDTH, HEIGHT)
                        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
                        webView.draw(Canvas(bitmap))
                        val file = File(outputDirectory, "preet-sports-%02d-%s.png".format(index + 1, slideId))
                        FileOutputStream(file).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        bitmap.recycle()
                        files += file
                        onProgress(index + 1, slideIds.size, slideId)
                    } catch (e: Exception) {
                        errors += "$slideId: ${e.message ?: "PNG capture failed"}"
                    }
                    capture(index + 1)
                }, 650L)
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                webView.evaluateJavascript("window.setMatchData($data)") {
                    capture(0)
                }
            }
        }
        webView.loadUrl("file:///android_asset/preet_graphics/index.html")
    }

    private fun toJson(m: GraphicsMatch): JSONObject = JSONObject().apply {
        put("sourceLabel", m.sourceLabel ?: "DATA-LED ANALYSIS · VERIFY BEFORE MATCH")
        put("match", JSONObject().apply {
            putNullable("competition", m.competition); putNullable("dateTime", m.dateTime)
            putNullable("venue", m.venue); putNullable("matchNumber", m.matchNumber)
            putNullable("format", m.format); putNullable("stage", m.stage)
            putNullable("team1", m.team1); putNullable("team2", m.team2)
            putNullable("team1Short", m.team1Short); putNullable("team2Short", m.team2Short)
        })
        m.recentForm?.let { f -> put("recentForm", JSONObject().apply {
            put("team1", JSONArray(f.team1)); put("team2", JSONArray(f.team2))
            putNullable("team1Summary", f.team1Summary); putNullable("team2Summary", f.team2Summary)
        }) }
        m.headToHead?.let { h -> put("headToHead", JSONObject().apply {
            putNullable("team1Wins", h.team1Wins); putNullable("team2Wins", h.team2Wins)
            putNullable("draws", h.draws)
            put("recent", JSONArray().apply { h.recent.forEach { r -> put(JSONObject().apply {
                putNullable("date", r.date); putNullable("match", r.match); putNullable("result", r.result)
            }) } })
        }) }
        m.venueStats?.let { v -> put("venueStats", JSONObject().apply {
            putNullable("ground", v.ground); putNullable("averageFirstInnings", v.averageFirstInnings)
            putNullable("paceWickets", v.paceWickets); putNullable("spinWickets", v.spinWickets)
            putNullable("pitchType", v.pitchType); putNullable("pitchNote", v.pitchNote)
            putNullable("weather", v.weather); putNullable("dew", v.dew)
        }) }
        put("topBatters", JSONArray().apply { m.topBatters.forEach { p -> put(JSONObject().apply {
            put("name", p.name); putNullable("team", p.team); putNullable("runs", p.runs)
            putNullable("average", p.average); putNullable("strikeRate", p.strikeRate)
        }) } })
        put("topBowlers", JSONArray().apply { m.topBowlers.forEach { p -> put(JSONObject().apply {
            put("name", p.name); putNullable("team", p.team); putNullable("wickets", p.wickets)
            putNullable("economy", p.economy); putNullable("average", p.average)
        }) } })
        put("playerBattles", JSONArray().apply { m.playerBattles.forEach { p -> put(JSONObject().apply {
            put("batter", p.batter); put("bowler", p.bowler)
            putNullable("batterNote", p.batterNote); putNullable("bowlerNote", p.bowlerNote)
            putNullable("evidence", p.evidence)
        }) } })
        m.analysis?.let { a -> put("analysis", JSONObject().apply {
            putNullable("team1Strength", a.team1Strength); putNullable("team1Risk", a.team1Risk)
            putNullable("team2Strength", a.team2Strength); putNullable("team2Risk", a.team2Risk)
            putNullable("keyFactor", a.keyFactor); putNullable("outlook", a.outlook)
        }) }
    }

    private fun JSONObject.putNullable(key: String, value: String?) {
        put(key, value ?: JSONObject.NULL)
    }
}
