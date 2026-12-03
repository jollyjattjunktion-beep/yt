package com.preetsports.studio

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Browser-rendered fallback adapted from the WebCapture project's WebView approach.
 * It reads the rendered DOM after JavaScript has executed; the graphics themselves
 * remain generated from Preet Sports templates, not screenshots of third-party pages.
 */
class BrowserRenderedMatchCapture(context: Context) {
    private val appContext = context.applicationContext

    suspend fun capture(rawUrl: String): MatchSourcePage = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val webView = WebView(appContext)
            val finished = AtomicBoolean(false)
            fun cleanup() {
                webView.stopLoading()
                webView.webViewClient = WebViewClient()
                (webView.parent as? android.view.ViewGroup)?.removeView(webView)
                webView.destroy()
            }
            continuation.invokeOnCancellation { webView.post { cleanup() } }
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.loadsImagesAutomatically = true
            webView.settings.useWideViewPort = true
            webView.settings.loadWithOverviewMode = true
            webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            webView.webChromeClient = WebChromeClient()
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    if (finished.get()) return
                    view.postDelayed({
                        if (finished.get()) return@postDelayed
                        val js = """
                            (function(){
                              const clean=s=>(s||'').replace(/\\s+/g,' ').trim();
                              const links=[...document.querySelectorAll('a[href]')].map(a=>({
                                label:clean(a.innerText||a.getAttribute('aria-label')),
                                url:a.href
                              })).filter(x=>x.label && /^https:\\/\\//i.test(x.url));
                              const images=[...document.images].map(i=>({
                                label:clean(i.alt||i.title),url:i.currentSrc||i.src
                              })).filter(x=>x.label && /^https:\\/\\//i.test(x.url));
                              return JSON.stringify({
                                title:clean(document.querySelector('meta[property="og:title"]')?.content||document.title),
                                description:clean(document.querySelector('meta[name="description"]')?.content||''),
                                text:clean((document.querySelector('main,article,[role="main"]')||document.body).innerText),
                                links:links,images:images
                              });
                            })();
                        """.trimIndent()
                        view.evaluateJavascript(js) { encoded ->
                            if (!finished.compareAndSet(false, true)) return@evaluateJavascript
                            try {
                                val decoded = if (encoded == null || encoded == "null") "" else
                                    org.json.JSONTokener(encoded).nextValue() as? String ?: ""
                                val json = JSONObject(decoded)
                                val linkMap = linkedMapOf<String, String>()
                                val linkArray = json.optJSONArray("links")
                                if (linkArray != null) for (i in 0 until linkArray.length()) {
                                    val item = linkArray.getJSONObject(i)
                                    linkMap[item.optString("label").take(60)] = item.optString("url")
                                }
                                val imageMap = linkedMapOf<String, String>()
                                val imageArray = json.optJSONArray("images")
                                if (imageArray != null) for (i in 0 until minOf(imageArray.length(), 40)) {
                                    val item = imageArray.getJSONObject(i)
                                    imageMap[item.optString("label").take(80)] = item.optString("url")
                                }
                                continuation.resume(
                                    MatchSourcePage(
                                        source = "AI11 browser-rendered",
                                        url = rawUrl,
                                        title = json.optString("title"),
                                        description = json.optString("description"),
                                        extractedText = json.optString("text").take(18000),
                                        relatedLinks = linkMap,
                                        imageLinks = imageMap
                                    )
                                )
                            } catch (e: Exception) {
                                continuation.resumeWithException(e)
                            } finally { cleanup() }
                        }
                    }, 1800L)
                }
            }
            webView.loadUrl(rawUrl)
        }
    }
}
