# Android Graphics Preview & Export Screen

## What was added

`GraphicsPreviewScreen.kt` is a native Android View that hosts the existing `BroadcastGraphicsRenderer` and provides:

- Automatic generation of the eight 1920×1080 PNG slides.
- A large 16:9 preview of the selected slide.
- A horizontally scrolling strip of slide thumbnails.
- Previous / Next navigation.
- Regenerate action (currently regenerates the full set and restores the selected slide).
- Export all generated PNGs into the device Gallery under `Pictures/Preet Sports`.

The screen uses Android framework widgets and MediaStore; it does not add third-party dependencies.

## Add it to an Activity

After your URL importer has populated a `GraphicsMatch` object with verified data:

```kotlin
val match = GraphicsMatch(
    competition = "Women's Big Bash League",
    dateTime = verifiedDateTime,
    venue = verifiedVenue,
    matchNumber = verifiedMatchNumber,
    format = "T20",
    team1 = verifiedTeam1,
    team2 = verifiedTeam2,
    team1Short = verifiedTeam1Short,
    team2Short = verifiedTeam2Short,
    recentForm = verifiedRecentForm,
    headToHead = verifiedHeadToHead,
    venueStats = verifiedVenueStats,
    topBatters = verifiedBatters,
    topBowlers = verifiedBowlers,
    playerBattles = verifiedBattles,
    analysis = evidenceBasedAnalysis,
    sourceLabel = "AI11 + verified fixture sources"
)

setContentView(GraphicsPreviewScreen(this, match))
```

Use the real values supplied by the importer. Do not copy the example labels above into a real match. Unknown fields should remain null / empty and the template will show a not-verified state.

## Permissions and Android version

- Android 10 (API 29) and later: MediaStore writes to `Pictures/Preet Sports` without broad storage permission.
- Android 9 (API 28) and earlier: declare `WRITE_EXTERNAL_STORAGE` with maxSdkVersion 28 and request it at runtime before exporting.
- The current target phone (Android 12) uses the Android 10+ MediaStore path.

For older Android support, add this to the manifest and request the permission on API 28 and lower:

```xml
<uses-permission
    android:name="android.permission.WRITE_EXTERNAL_STORAGE"
    android:maxSdkVersion="28" />
```

## Important implementation notes

- `GraphicsPreviewScreen` is a drop-in View, not an Activity. Add it to the existing Activity with `setContentView(...)` or `container.addView(...)`.
- The renderer WebView is attached off-screen because Android WebView drawing requires an attached view hierarchy.
- Use one screen / renderer instance per generation job. Do not reuse the WebView for the match importer.
- PNGs are first stored in app-private files, then copied to Gallery only after the user taps Export.
- Regenerate currently re-renders all eight slides to maintain one reliable renderer path. The selected slide is restored afterwards. Single-slide regeneration is a future optimization.
- Device validation is still required. This repository path does not currently include a complete Gradle app shell / manifest, so an APK build cannot be claimed from this change alone.

## Suggested device test

1. Open a fixture with a complete, verified `GraphicsMatch`.
2. Confirm all eight slides generate and the progress reaches 8 / 8.
3. Tap every thumbnail and verify the large preview changes.
4. Test Previous and Next at the first and last slides.
5. Regenerate the selected slide and confirm the same slide remains selected.
6. Tap Export all PNGs and confirm eight PNGs appear in Gallery under Pictures / Preet Sports.
7. Test missing venue, date, pitch, and player data to confirm no facts are fabricated.
