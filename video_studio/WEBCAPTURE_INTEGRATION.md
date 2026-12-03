# WebCapture integration

Preet Sports uses the architectural approach demonstrated by
[shivampip/WebCapture](https://github.com/shivampip/WebCapture): Android WebView,
JavaScript-enabled page loading, and waiting for the rendered page before extracting
content. This is used as a fallback for cricket fixture sites whose match data is
inserted by client-side JavaScript.

## What is integrated

- `BrowserRenderedMatchCapture.kt` creates an Android WebView on the main thread.
- It waits until the page finishes loading and then reads the rendered DOM:
  title, description, main visible text, relevant links and labelled image URLs.
- `MainActivity.kt` invokes it when the direct OkHttp/Jsoup fetch fails or returns
  too little page text.
- Extracted source data feeds the existing Preet Sports template renderer.
- Final graphics remain original 1920x1080 broadcast-style templates; this does not
  copy screenshots of AI11 or PerfectLineup into the finished YouTube video.

## Deliberately not copied

The old WebCapture application's legacy support libraries, external-storage
permissions, file-path gallery writes, and screenshot UI are not carried over.
Preet Sports retains AndroidX and its MediaStore PNG exporter.

## Attribution and licensing

WebCapture repository: https://github.com/shivampip/WebCapture

The public repository README identifies the project and author, but the repository
tree inspected for this integration did not expose a LICENSE file. This change
therefore reuses the general WebView capture technique, not its source files or
assets. Review the upstream repository's licensing before copying any code or assets.

## Limitations

- Some sites can block WebView, require login, or render data after longer delays.
- The fallback reads DOM text and links; it does not guarantee that every hidden
  statistic or dynamically loaded player record is available.
- Unverified facts must remain labelled as unavailable, not guessed.
- A full-page screenshot of a third-party site is not used as a substitute for
  original graphics or licensed player imagery.
