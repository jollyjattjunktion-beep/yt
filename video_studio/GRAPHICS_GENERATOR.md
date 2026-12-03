# Preet Sports Static Broadcast Graphics Generator

## What this module creates

Eight original, data-driven 16:9 PNG slides at **1920 × 1080**:

1. Match introduction
2. Recent form
3. Head-to-head
4. Venue and pitch report
5. Top batting performers
6. Top bowling performers
7. Key player battles
8. Tactical verdict

The design uses an original Preet Sports visual system (deep navy, purple, cyan and amber). It follows the information hierarchy of a televised cricket pre-show; it does not reproduce Hotstar or another broadcaster's protected graphics.

## Android source locations

- `mobile/app/src/main/assets/preet_graphics/index.html` — slide layouts and CSS.
- `mobile/app/src/main/java/com/preetsports/studio/BroadcastGraphicsRenderer.kt` — typed data models, JSON bridge and WebView-to-PNG renderer.

## Integration example

Create a dedicated WebView on the Android main thread and attach it to the Activity's view hierarchy. A hidden/off-screen FrameLayout can host it. Then call:

```kotlin
val renderer = BroadcastGraphicsRenderer()
val output = File(filesDir, "preet-graphics/${System.currentTimeMillis()}")

renderer.renderAll(
    webView = graphicsWebView,
    match = GraphicsMatch(
        competition = "Women's Big Bash League",
        dateTime = "Verified fixture date/time",
        venue = "Verified venue",
        format = "T20",
        team1 = "Perth Scorchers Women",
        team2 = "Opponent from verified fixture"
    ),
    outputDirectory = output,
    onProgress = { done, total, slide ->
        // Update progress UI
    },
    onComplete = { result ->
        // result.files contains the generated PNGs.
        // result.errors contains any failed slide captures.
    }
)
```

Do not use example or placeholder values as real match facts. Leave unknown fields null. The slide displays a clear not-verified or empty-state message instead of inventing a value.

## Android notes

- Call the renderer on the main thread.
- The supplied WebView should be attached to the Activity view hierarchy so Android can draw its contents.
- PNGs are saved to app-private storage. Use Android's Storage Access Framework or MediaStore for a user-initiated export to Downloads/Gallery.
- The renderer temporarily replaces the WebViewClient on the supplied WebView. Use a dedicated graphics WebView rather than sharing the match-import browser.
- No network, paid API, Mithi TTS or FFmpeg dependency is needed to generate these PNGs.
- The first implementation waits 650 ms after each slide render. Tune this after device testing; low-end devices may need a longer paint delay.

## Current scope / next integration

This module is intentionally independent of the importer. The next integration step is to map verified AI11 / PerfectLineup / other source fields into GraphicsMatch, then add a preview/export screen. Do not treat research tables as a confirmed playing XI or use post-match results as pre-match evidence.
