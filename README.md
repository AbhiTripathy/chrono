# Chrono

A minimal, offline Android study stopwatch with a matte, navy-and-blue visual system inspired by the provided stopwatch and icon references.

## Features
- One active named study session at a time.
- Tap session titles and lap names to edit them.
- Lap creates a new labeled interval.
- Break pauses the current lap; Stop break resumes the **same** lap ID and label.
- Break time and focused time are counted separately.
- Persistent history with compact proportional color timelines and full-screen detail views.
- Locally stored data; no accounts, network permissions, or backend.

## Build an APK
1. Open this folder in Android Studio (JDK 17, Android SDK 35).
2. Let Gradle sync, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
3. Find `app/build/outputs/apk/debug/app-debug.apk` and install it on your Android device.

Alternatively, push this repository to GitHub and run the included **Build Android APK** workflow; download its APK artifact.

## Notes
- The app saves data after each action. The active timer uses wall-clock timestamps, so it keeps progressing when the UI is closed; changing the device clock can affect timing.
- The UI shows hundredths of a second for presentation; these are not a guarantee of subsecond clock precision.
- Only one stopwatch may run at a time. This is a deliberate v1 simplification.
- The source is provided without a locally verified build, because Android SDK/Gradle are not installed in the generation environment.

## Design and future development
- `DESIGN.md`: visual principles, tokens, interaction and navigation rules.
- `AGENTS.md`: coding-agent instructions and persistence/stopwatch invariants.
- `design/chrono-icon-concept.png`: generated concept artwork. Launcher uses a simplified matte adaptive vector, with legacy fallback.
- App display name changed to Chrono; existing application ID and storage keys remain unchanged. Updating an existing install also requires the same signing certificate.
- Version 1.1: matte navy/blue redesign, animated screen transitions, press/focus feedback, live timeline and new icon. Build/device validation is still required.

## Verification
Run `bash tests/run-session-checks.sh` with Kotlin CLI and Java installed. These pure Kotlin checks passed in the editing environment; the Android build, launcher appearance and UI transitions still need verification through GitHub Actions and an Android device.
