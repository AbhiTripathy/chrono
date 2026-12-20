# Chrono 2.0

A native, offline Android study stopwatch. Kotlin + Jetpack Compose, Android 8.0+.

## What changed in 2.0

- A three-tab workspace with a spring-driven selection dock; dedicated, distraction-light focus view; quick-start recent subjects and live daily goal.
- A real Compose shared-bounds transition between history cards and detail headers, draggable detail handle with interruptible spring return, proportional timeline scrubbing, stable lazy-item layout animations, animated control emphasis when taking a break, and modal sheet editing.
- Search and starred filtering, notes, grouped lap totals and chronological intervals, session repeat, safe delete confirmation with immediate undo, CSV export through Android's document picker.
- Seven-day focus/break chart, selectable days, per-subject totals and daily goal preferences; calendar-day overlap accounts for sessions spanning midnight and DST.
- Local preferences for daily goal (default 2 hours), haptics and keeping the display awake. No network, accounts or additional runtime permissions.

## Upgrade an existing repository

Copy the contents of this directory into your existing repository; preserve `.git` and **any locally corrected `.github/workflows/build.yml`**. The archive contains the same stock workflow as v1.1, not your private repository's subsequent changes. Review `git diff` before committing. An optional unified patch (distributed separately) applies to the stock v1.1 project, and does not touch CI, launcher assets, or the existing Gradle toolchain.

The application ID remains `com.example.studychrono`, and `studychrono` SharedPreferences use the same session JSON layout plus optional `note` and `starred` fields. Old records default to no note and unstarred. The display name and launcher icon remain Chrono. A compatible signed APK update is required to preserve app data; export existing records before an upgrade if possible. Debug APKs from different GitHub-hosted runs may have different signing certificates. Do not uninstall an existing app just to resolve an installation signature conflict if you need its data.

## Build

Requires JDK 17, Gradle 8.9, Android SDK platform 35 and build tools 35.0.0. Kotlin 2.0.21, Android Gradle Plugin 8.7.3, Compose BOM 2024.12.01. No new library dependencies were added in 2.0.

```sh
gradle assembleDebug --no-daemon --stacktrace
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. No Gradle wrapper is included. Alternatively use Android Studio or the existing GitHub Actions `Build Android APK` workflow. If you already repaired the workflow in your repo, keep that repaired copy rather than overwriting it from this archive. This source package does not include a built APK.

## Verify

```sh
bash tests/run-session-checks.sh
```

Requires `kotlinc` and Java. Compiles the platform-independent `Session.kt` and `StudyData.kt`, and tests break/resume, lap identity, accounting, chronology, filters, lap summaries, scrub hit testing, day boundaries/DST, CSV escaping and backward-clock guards. See `QA.md` for release checklist and actual verification scope.

## Structure

- `MainActivity.kt`: lifecycle, navigation, sheets, persisted state and export coordination
- `Workspace.kt`: stopwatch, focus view, dock, shared controls and timeline
- `History.kt`: searchable history and expanded interactive detail
- `Insights.kt`: day chart, subjects and preferences
- `ChronoDesign.kt`: tokens and motion primitives
- `Session.kt`, `StudyData.kt`: pure state transitions and analytics
- `Store.kt`: backward-compatible storage and preferences

`DESIGN.md` defines the UX and motion contract. `AGENTS.md` instructs future coding agents to preserve behavior and design.

## Limitations

This release retains epoch-based timekeeping for backward compatibility; clock adjustments can still skew elapsed time even though transitions clamp backwards timestamps. Active sessions continue from timestamps when the app is closed, not by background ticking. No notification controls, restore/import, cloud sync, persistent undo, or automated Android UI tests are included. CSV is a portable report, not an automatic restore format. Shared bounds depend on a visible/composed source and destination; if a history card is offscreen, ordinary navigation is the fallback.

The pure Kotlin checks and Kotlin syntax parsing passed in the authoring environment. Android SDK/Gradle were unavailable and dependency download access was blocked, so the Android app was not compiled, installed, profiled, or visually tested on a device. Treat this as a production-oriented source candidate, not a verified production release.
