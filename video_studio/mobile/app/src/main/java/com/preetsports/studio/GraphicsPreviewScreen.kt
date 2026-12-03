package com.preetsports.studio

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileInputStream

/**
 * Drop-in Android preview/export screen for Preet Sports static cricket graphics.
 *
 * Add this View to an existing Activity's content container:
 *   val screen = GraphicsPreviewScreen(this, match)
 *   setContentView(screen)
 *
 * No third-party UI or image library is required. The renderer uses a dedicated
 * attached WebView, kept off-screen while the native Android UI displays PNGs.
 */
class GraphicsPreviewScreen(
    context: Context,
    private val match: GraphicsMatch
) : FrameLayout(context) {

    private data class Slide(val id: String, val title: String, val file: File)

    private val renderer = BroadcastGraphicsRenderer()
    private val outputDirectory = File(context.filesDir, "preet-sports/graphics/${System.currentTimeMillis()}")
    private val slides = mutableListOf<Slide>()
    private var selectedIndex = 0
    private var isRendering = false
    private var requestedSlideId: String? = null
    private var hasStarted = false

    private val status = TextView(context)
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal)
    private val preview = ImageView(context)
    private val thumbnailRow = LinearLayout(context)
    private val previousButton = Button(context)
    private val nextButton = Button(context)
    private val regenerateButton = Button(context)
    private val exportButton = Button(context)
    private val hiddenRendererHost = FrameLayout(context)
    private val webView = WebView(context)

    private val slideTitles = listOf(
        "Match intro", "Recent form", "Head-to-head", "Venue & pitch",
        "Batting", "Bowling", "Player battles", "Tactical verdict"
    )
    private val slideIds = listOf("intro", "form", "h2h", "venue", "batting", "bowling", "battles", "verdict")

    init {
        setBackgroundColor(0xFF0B1020.toInt())
        buildUi()
        attachRendererWebView()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!hasStarted) {
            hasStarted = true
            generateAll()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val main = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        addView(main, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val heading = TextView(context).apply {
            text = "PREET SPORTS  •  GRAPHICS STUDIO"
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            letterSpacing = 0.06f
        }
        main.addView(heading)

        status.apply {
            text = "Preparing graphics renderer…"
            textSize = 13f
            setTextColor(0xFFB9C4D8.toInt())
            setPadding(0, dp(8), 0, dp(8))
        }
        main.addView(status)

        progress.max = 8
        progress.progress = 0
        main.addView(progress, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(5)))

        preview.apply {
            contentDescription = "Selected cricket graphic preview"
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(0xFF111B2C.toInt())
            adjustViewBounds = false
        }
        val previewParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
        previewParams.topMargin = dp(12)
        previewParams.bottomMargin = dp(10)
        main.addView(preview, previewParams)

        val thumbsScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }
        thumbnailRow.orientation = LinearLayout.HORIZONTAL
        thumbsScroll.addView(thumbnailRow)
        main.addView(thumbsScroll, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(100)))

        val nav = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        previousButton.text = "‹ Previous"
        nextButton.text = "Next ›"
        previousButton.setOnClickListener { selectSlide(selectedIndex - 1) }
        nextButton.setOnClickListener { selectSlide(selectedIndex + 1) }
        nav.addView(previousButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        nav.addView(nextButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        main.addView(nav)

        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        regenerateButton.text = "Regenerate"
        exportButton.text = "Export all PNGs"
        regenerateButton.setOnClickListener { regenerateSelected() }
        exportButton.setOnClickListener { exportAll() }
        actions.addView(regenerateButton, LinearLayout.LayoutParams(0, dp(54), 1f))
        actions.addView(exportButton, LinearLayout.LayoutParams(0, dp(54), 1.3f))
        main.addView(actions)

        // Keep the WebView attached (required for reliable Android drawing) but
        // outside the visible viewport. It is measured at the renderer's 1920x1080.
        hiddenRendererHost.alpha = 0.01f
        hiddenRendererHost.isClickable = false
        hiddenRendererHost.isFocusable = false
        val hiddenParams = LayoutParams(BroadcastGraphicsRenderer.WIDTH, BroadcastGraphicsRenderer.HEIGHT)
        hiddenParams.gravity = Gravity.TOP or Gravity.START
        hiddenParams.leftMargin = -BroadcastGraphicsRenderer.WIDTH - dp(20)
        addView(hiddenRendererHost, hiddenParams)
    }

    private fun attachRendererWebView() {
        webView.setBackgroundColor(0xFF080D19.toInt())
        webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        hiddenRendererHost.addView(
            webView,
            FrameLayout.LayoutParams(BroadcastGraphicsRenderer.WIDTH, BroadcastGraphicsRenderer.HEIGHT)
        )
    }

    private fun generateAll() {
        if (isRendering) return
        isRendering = true
        slides.clear()
        thumbnailRow.removeAllViews()
        progress.progress = 0
        progress.max = slideIds.size
        status.text = "Generating 8 broadcast graphics…"
        setActionsEnabled(false)

        renderer.renderAll(
            webView = webView,
            match = match,
            outputDirectory = outputDirectory,
            onProgress = { completed, total, slideName ->
                progress.progress = completed
                status.text = "Rendering $completed / $total  •  $slideName"
            },
            onComplete = { result ->
                isRendering = false
                val filesByName = result.files.associateBy { file ->
                    slideIds.firstOrNull { id -> file.name.endsWith("-$id.png") } ?: ""
                }
                slideIds.forEachIndexed { index, id ->
                    filesByName[id]?.let { file ->
                        slides += Slide(id, slideTitles[index], file)
                    }
                }
                buildThumbnails()
                if (slides.isNotEmpty()) {
                    val restoreIndex = requestedSlideId?.let { wanted -> slides.indexOfFirst { it.id == wanted } } ?: -1
                    requestedSlideId = null
                    selectSlide(if (restoreIndex >= 0) restoreIndex else 0)
                }
                val errors = result.errors.size
                status.text = if (errors == 0) {
                    "Ready • ${slides.size} / 8 graphics generated"
                } else {
                    "Generated ${slides.size} / 8 • $errors slide(s) need retry"
                }
                progress.progress = slides.size
                setActionsEnabled(true)
                if (slides.isEmpty()) {
                    Toast.makeText(context, "No graphics were generated. Check the match data and try again.", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun buildThumbnails() {
        thumbnailRow.removeAllViews()
        slides.forEachIndexed { index, slide ->
            val item = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(3), dp(4), dp(3))
                setBackgroundColor(0xFF17243A.toInt())
                isClickable = true
                isFocusable = true
                setOnClickListener { selectSlide(index) }
            }
            val thumb = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(decodeThumbnail(slide.file))
                contentDescription = "${slide.title} thumbnail"
            }
            item.addView(thumb, LinearLayout.LayoutParams(dp(116), dp(65)))
            val label = TextView(context).apply {
                text = "${index + 1}. ${slide.title}"
                textSize = 10f
                setTextColor(0xFFEAF0FF.toInt())
                gravity = Gravity.CENTER
                maxLines = 1
            }
            item.addView(label, LinearLayout.LayoutParams(dp(116), dp(22)))
            val params = LinearLayout.LayoutParams(dp(124), dp(94))
            params.marginEnd = dp(7)
            thumbnailRow.addView(item, params)
        }
    }

    private fun decodeThumbnail(file: File): android.graphics.Bitmap? {
        val options = BitmapFactory.Options().apply { inSampleSize = 8 }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }

    private fun selectSlide(index: Int) {
        if (slides.isEmpty()) return
        selectedIndex = index.coerceIn(0, slides.lastIndex)
        val slide = slides[selectedIndex]
        val bitmap = BitmapFactory.decodeFile(slide.file.absolutePath)
        preview.setImageBitmap(bitmap)
        status.text = "${selectedIndex + 1} / ${slides.size}  •  ${slide.title}"
        previousButton.isEnabled = selectedIndex > 0
        nextButton.isEnabled = selectedIndex < slides.lastIndex
    }

    /**
     * Re-renders the full eight-slide set to keep a single source of truth, then
     * refreshes the currently selected slide. A future optimization can render
     * only one slide after the renderer exposes a single-slide API.
     */
    private fun regenerateSelected() {
        if (isRendering) return
        requestedSlideId = slides.getOrNull(selectedIndex)?.id
        status.text = "Regenerating graphics…"
        generateAll()
    }

    private fun setActionsEnabled(enabled: Boolean) {
        regenerateButton.isEnabled = enabled
        exportButton.isEnabled = enabled && slides.isNotEmpty()
        previousButton.isEnabled = enabled && selectedIndex > 0
        nextButton.isEnabled = enabled && selectedIndex < slides.lastIndex
    }

    private fun exportAll() {
        if (slides.isEmpty()) return
        var exported = 0
        var failed = 0
        slides.forEach { slide ->
            try {
                saveImageToGallery(slide.file, slide.file.name)
                exported++
            } catch (_: Exception) {
                failed++
            }
        }
        val message = if (failed == 0) {
            "$exported PNGs exported to Pictures/Preet Sports"
        } else {
            "$exported exported, $failed failed. Check storage access."
        }
        status.text = message
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    private fun saveImageToGallery(source: File, displayName: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Preet Sports")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val uri = resolver.insert(collection, values) ?: throw IllegalStateException("Gallery entry could not be created")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                FileInputStream(source).use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Gallery output stream unavailable")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, ready, null, null)
            }
            return uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}
