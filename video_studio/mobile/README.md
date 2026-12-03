# Preet Sports AI Cricket Pre-Analysis Studio (Android)

Android-first app for creating 8–12 minute, 16:9 cricket pre-analysis videos.

## Current milestone

- Native Kotlin + Jetpack Compose app scaffold.
- Existing `MatchUrlImporter` is retained and called from the match URL screen.
- Local Mithi bridge uses a Termux/Ubuntu localhost sidecar; this is experimental until verified on the target phone.
- 1080p data-driven probable-XI and pace-vs-spin slide renderers are included.
- MP4 assembly uses the LGPL `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7` package with a device-encoder fallback.
- CREX/Cricbuzz/ICC/ESPNcricinfo/Howstat domain allow-list remains enforced by the importer.
- Import warnings are displayed rather than silently filling missing facts.

## Build

Requirements: JDK 17, Android SDK 35, Gradle 8.9.

```bash
cd video_studio/mobile
gradle :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Planned milestones

1. Android app scaffold and match import.
2. Typed match-data schema and verified statistics extraction.
3. Cricket analysis script pipeline using the repository's YouTube Agent skills as prompt/workflow references.
4. Mithi v2 Flash runtime feasibility spike for Android; do not claim on-device inference until it passes a real-device test.
5. Data-driven HTML/CSS/SVG slide templates.
6. Native FFmpeg rendering and background job handling.
7. End-to-end APK tests on physical Android devices.

## Important runtime note

Mithi v2 Flash's published reference runner currently documents Python 3.10+, PyTorch, Transformers and safetensors. The model card documents CPU execution but does not provide an Android APK/NDK runtime. Android-native deployment is therefore a separate engineering milestone, not assumed to work merely because the weights are small.

## Licensing

Mithi v2 Flash is Apache-2.0. Review and include the licenses/notices for every bundled model, native library, font, image and music asset. Use the non-GPL FFmpeg distribution unless the app's licensing strategy explicitly supports GPL.
