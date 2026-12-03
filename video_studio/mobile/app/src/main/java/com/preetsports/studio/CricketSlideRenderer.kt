package com.preetsports.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.io.File
import java.io.FileOutputStream

/**
 * Data-driven 16:9 slide renderer. It deliberately renders only supplied values;
 * absent statistics are labelled "Not available" rather than invented.
 */
class CricketSlideRenderer(private val context: Context) {
    companion object {
        const val WIDTH = 1920
        const val HEIGHT = 1080
    }

    private val ink = Color.rgb(18, 25, 42)
    private val muted = Color.rgb(103, 113, 132)
    private val teal = Color.rgb(17, 166, 166)
    private val orange = Color.rgb(238, 105, 65)
    private val paper = Color.rgb(246, 248, 252)
    private val white = Color.WHITE

    fun renderProbableXi(
        match: CricketMatchPresentation,
        team: CricketTeamPresentation,
        output: File
    ): File {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas)
        drawHeader(canvas, match, "PROBABLE XI", team.fullName)
        val players = team.players.take(11)
        val columns = 6
        val cardW = 250f
        val cardH = 330f
        val gapX = 30f
        val gapY = 42f
        val startX = 105f
        val startY = 245f
        players.forEachIndexed { index, player ->
            val row = index / columns
            val col = index % columns
            val x = startX + col * (cardW + gapX)
            val y = startY + row * (cardH + gapY)
            drawPlayerCard(canvas, player, x, y, cardW, cardH, team.primaryHex)
        }
        if (players.isEmpty()) {
            drawText(canvas, "No confirmed XI data supplied", 110f, 430f, 48f, muted)
        }
        drawFooter(canvas, match.sourceNotes)
        save(bitmap, output)
        return output
    }

    fun renderPaceVsSpin(match: CricketMatchPresentation, output: File): File {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas)
        drawHeader(canvas, match, "PACE VS SPIN", "VENUE WICKET PROFILE")
        val stats = match.paceSpin
        val pace = stats?.paceWickets
        val spin = stats?.spinWickets
        val total = if (pace != null && spin != null) (pace + spin).coerceAtLeast(1) else null
        drawMetricPanel(canvas, 105f, 270f, 820f, 570f, "PACE", pace?.toString() ?: "N/A",
            "WICKETS", teal)
        drawMetricPanel(canvas, 995f, 270f, 820f, 570f, "SPIN", spin?.toString() ?: "N/A",
            "WICKETS", orange)
        if (total != null) {
            val paceValue = pace!!
            val spinValue = spin!!
            val barX = 220f
            val barY = 760f
            val barW = 1480f
            val paceW = barW * paceValue.toFloat() / total.toFloat()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teal }
            canvas.drawRoundRect(RectF(barX, barY, barX + paceW, barY + 34f), 17f, 17f, paint)
            paint.color = orange
            canvas.drawRoundRect(RectF(barX + paceW, barY, barX + barW, barY + 34f), 17f, 17f, paint)
            drawText(canvas, "PACE ${(paceValue * 100 / total)}%", barX, 840f, 30f, teal)
            drawText(canvas, "SPIN ${(spinValue * 100 / total)}%", barX + 820f, 840f, 30f, orange)
        }
        val sample = stats?.sampleMatches?.let { "Sample: last $it matches" } ?: "Sample size not supplied"
        drawText(canvas, sample, 110f, 930f, 27f, muted)
        stats?.periodLabel?.let { drawText(canvas, it, 110f, 975f, 23f, muted) }
        drawFooter(canvas, match.sourceNotes)
        save(bitmap, output)
        return output
    }

    private fun drawBackground(canvas: Canvas) {
        canvas.drawColor(paper)
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(225, 242, 242) }
        canvas.drawCircle(1760f, 80f, 280f, accent)
        val warm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 238, 231) }
        canvas.drawCircle(80f, 1020f, 260f, warm)
    }

    private fun drawHeader(canvas: Canvas, match: CricketMatchPresentation, title: String, subtitle: String) {
        drawText(canvas, match.competition.uppercase(), 105f, 90f, 25f, teal)
        drawText(canvas, title, 105f, 175f, 74f, ink, bold = true)
        drawText(canvas, subtitle.uppercase(), 108f, 225f, 27f, muted)
        drawText(canvas, match.matchTitle, 1430f, 95f, 25f, ink)
        match.venue?.let { drawText(canvas, it, 1430f, 135f, 20f, muted) }
    }

    private fun drawPlayerCard(
        canvas: Canvas, player: CricketPlayer, x: Float, y: Float,
        width: Float, height: Float, teamHex: String
    ) {
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 231, 240) }
        canvas.drawRoundRect(RectF(x, y + 10, x + width, y + height + 10), 24f, 24f, shadow)
        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = white }
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), 24f, 24f, card)
        val teamColor = runCatching { Color.parseColor(teamHex) }.getOrDefault(teal)
        card.color = teamColor
        canvas.drawRoundRect(RectF(x, y + height - 62, x + width, y + height), 0f, 0f, card)
        val avatar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(222, 239, 240) }
        canvas.drawCircle(x + width / 2, y + 105f, 65f, avatar)
        drawText(canvas, player.name.take(22), x + 18f, y + 220f, 28f, ink, bold = true)
        drawText(canvas, player.role.uppercase(), x + 18f, y + 263f, 20f, muted)
        player.battingStyle?.let { drawText(canvas, it, x + 18f, y + 300f, 18f, muted) }
        player.bowlingStyle?.let { drawText(canvas, it, x + 18f, y + 326f, 18f, muted) }
        drawText(canvas, player.battingPosition?.let { "BAT #$it" } ?: "PLAYER",
            x + 18f, y + height - 22f, 19f, white, bold = true)
    }

    private fun drawMetricPanel(
        canvas: Canvas, x: Float, y: Float, w: Float, h: Float,
        label: String, value: String, unit: String, accent: Int
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = white }
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), 32f, 32f, p)
        drawText(canvas, label, x + 55f, y + 100f, 38f, ink, bold = true)
        drawText(canvas, value, x + 55f, y + 330f, 150f, accent, bold = true)
        drawText(canvas, unit, x + 60f, y + 395f, 27f, muted)
    }

    private fun drawFooter(canvas: Canvas, notes: List<String>) {
        drawText(canvas, "PREET SPORTS", 105f, 1030f, 23f, ink, bold = true)
        val note = notes.firstOrNull()?.take(105)
        if (note != null) drawText(canvas, "SOURCE NOTE: $note", 420f, 1030f, 17f, muted)
    }

    private fun drawText(
        canvas: Canvas, text: String, x: Float, y: Float, size: Float,
        color: Int, bold: Boolean = false
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = if (bold) android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
                else android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        }
        canvas.drawText(text, x, y, paint)
    }

    private fun save(bitmap: Bitmap, output: File) {
        output.parentFile?.mkdirs()
        FileOutputStream(output).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
