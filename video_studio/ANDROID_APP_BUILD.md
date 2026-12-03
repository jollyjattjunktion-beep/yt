# Preet Sports Studio — Android app build

## Project

The Android Gradle project lives in this folder. It includes:
- Native Android URL-entry home screen.
- One-URL import for AI11, PerfectLineup, CREX, Cricbuzz, ICC and ESPNcricinfo.
- Eight original 1920×1080 graphics rendered from the local HTML template using Android WebView.
- Preview, thumbnails, slide navigation and regenerate controls.
- MediaStore export into **Pictures/Preet Sports**.
- An Android instrumentation test that writes a PNG to MediaStore, reads it back, verifies its name/MIME/folder and deletes the test row.

## Build locally

Install Android Studio / Android SDK and JDK 17, then:

```bash
cd video_studio
gradle :app:assembleDebug
```

APK output:

```
video_studio/mobile/app/build/outputs/apk/debug/app-debug.apk
```

## Test Gallery export on an emulator

```bash
cd video_studio
gradle :app:connectedDebugAndroidTest
```

GitHub Actions runs both commands on an API 35 emulator and uploads the debug APK as a workflow artifact.

## Importer limitation

The current importer uses OkHttp + Jsoup to read server-delivered HTML and metadata. AI11 / PerfectLineup pages that populate match statistics only after browser-side JavaScript may return only their page title and metadata. In that case, the app intentionally leaves player, pitch, H2H and other unsupported fields unverified rather than inventing them. A browser-rendered extraction adapter is the next data-integration step.

## Real-device Gallery check

After installing the debug APK on Android 12:
1. Paste a fixture URL and import.
2. Wait for all eight slides to finish rendering.
3. Tap **Export all PNGs**.
4. Open Photos / Gallery → Albums → Pictures → Preet Sports.
5. Confirm eight PNGs are present and open at 1920×1080.

Android 10+ uses MediaStore and does not request broad storage permission. Android 9 and below will need the legacy storage permission flow before export.
