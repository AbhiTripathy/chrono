# Release verification — Chrono 2.0

## Executed in the source authoring environment
- PASS: `bash tests/run-session-checks.sh` compiled and executed pure Kotlin state/analytics assertions. Includes original transitions, repeated break/resume, rename, stopping mid-break, chronological accounting, logical lap aggregation, history search/star filter, timeline fraction boundaries, midnight overlap, 23-hour DST day, CSV formula escaping and backwards-clock transition guards.
- PASS: Kotlin PSI parser reported no syntax errors in `.kt` and `.kts` sources. This is NOT type checking against Android or Compose libraries.
- PASS: XML parsing and source archive integrity (see packaging verification).
- NOT RUN: Android Gradle build, emulator/phone installation, Android Compose type checking, instrumented UI tests, visual review, frame profiling, actual update from v1.1. The Android SDK and Gradle were unavailable; dependency network lookup failed.

## Required before publishing an APK
- Build from a clean checkout with the intended GitHub Actions workflow and JDK 17. Verify artifact and signing certificate. Test a signed upgrade with existing records, including a running session and a running break. Never delete app data to fix an unrelated error.
- Start, rename, lap, rename prior lap, break, screen lock, app relaunch, stop break, lap again, finish while focusing and while on break. Compare focused and break totals to actual elapsed; check session history and labels. Check 1h+ durations and near-zero intervals.
- Open/close visible and offscreen history items; rapidly open/back/open, pull handle below and above threshold, interrupt spring return, rotate. Confirm actual card morph, no phantom cards, fallback when source unavailable, preserved search/scroll and focused row selection. Verify touch timeline across narrow intervals and at endpoints; change lap labels and check summary updates.
- Search by title, notes and lap label; star/unstar in filtered history, repeat session, delete/cancel/undo, export selected/all with picker cancellation and failure. Confirm CSV content and that old storage remains readable. Export is not a restore format.
- Test insights around local midnight and DST; confirm goal and settings persist and chart selection updates day/subjects. Test process death, clock adjustments, foreground/background behavior, keyboard open, font scale, talkback, landscape, compact phone, and animation scale 0.
- Measure scrolling and transition frame performance on real hardware. Check clipping, text wrapping, touch targets, and that controls remain reachable. If there are build errors, retain the user's working workflow and diagnose the actual failed step rather than blindly changing Gradle versions.
