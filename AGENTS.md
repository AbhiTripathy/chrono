# AGENTS.md — Chrono

Instructions for coding agents working on this repository.

## Project overview

Chrono is a minimal, **offline-first Android study stopwatch**. The main goals are fast study-time tracking, labeled laps, separately tracked breaks, and a readable history timeline.

The UI is based on a dark stopwatch reference: near-black navy background, cool off-white text, a large timer, and an electric-blue primary action. Favor simplicity and good one-handed usability over adding features.

## Current implementation (inspect before changing)

- **Language/UI:** Kotlin and Jetpack Compose (Material 3).
- **Build:** Gradle Kotlin DSL; Android application ID `com.example.studychrono`.
- **Android:** `minSdk 26`, `compileSdk 35`, `targetSdk 35`, Java/JVM 17.
- **Main implementation:** `MainActivity.kt` (UI and storage), `Session.kt` (pure stopwatch transitions), `ChronoDesign.kt` (design tokens and shared components), under `app/src/main/java/com/example/studychrono/`.
- **Storage:** JSON serialized to Android `SharedPreferences` through the private `Store` class. **Room is not implemented.**
- **CI:** `.github/workflows/build.yml` builds a debug APK with Gradle 8.9.
- **Tests:** `tests/run-session-checks.sh` runs pure Kotlin session checks using `kotlinc` and Java; Android UI tests are not included.

Read `DESIGN.md`, `README.md`, the Gradle files, `Session.kt`, `ChronoDesign.kt`, and `MainActivity.kt` before making major changes. The design tokens and reusable controls live in `ChronoDesign.kt`; modularize further only when the change justifies it.

## Product behavior that must be preserved

1. A session (stopwatch) has an editable title and consists of timestamped segments.
2. Only **one active session** is allowed at a time in v1.
3. Pressing **Lap** closes the current focus segment and starts a **new lap with a new `lapId`**.
4. Pressing **Break** closes the current focus segment and starts a break segment.
5. Pressing **Stop break** closes the break and **resumes the interrupted lap**, preserving that lap's **`lapId` and label**. A break must not accidentally create a new lap.
6. Lap is disabled during a break.
7. **Stop** finishes the current session and saves it in History.
8. A lap's total focused duration is the sum of all its non-break segments sharing its `lapId`. Break duration is accounted for separately.
9. Session and lap labels are editable by tapping them. Renaming a lap must update all focus segments with that `lapId`.
10. History lists completed sessions in vertically stacked, tappable cards. Each displays a proportional, chronological, color-coded timeline. Tapping a card opens the full-screen detail view.
11. Data remains local. Do not introduce accounts, a backend, telemetry, internet permissions, or cloud synchronization unless explicitly requested.

## Data model and timekeeping

The current data classes are `Session` and `Segment` in `Session.kt`:

- `Session`: `id`, `title`, `start`, nullable `end`, `segments`.
- `Segment`: `id`, `lapId`, `label`, `isBreak`, `start`, nullable `end`.
- A *lap* can comprise multiple non-break segments because breaks interrupt and resume it.
- `end == null` indicates an active session/segment.
- Existing persisted timestamps are **epoch milliseconds** (`System.currentTimeMillis()`), not monotonic timestamps.

Do not silently change the on-disk schema or clock representation. If you improve timekeeping or move to Room/DataStore, provide a migration path for existing `SharedPreferences` records. Wall-clock changes can affect the current timer; this is a known limitation, not something to conceal.

Ensure segments remain chronological and non-overlapping. Only the final segment of an active session should have a null end. Closed sessions should have no open segments. Validate that focus time + break time equals the sum of recorded intervals, allowing only intentional gaps.

## UI expectations

`DESIGN.md` is the visual contract. All UI changes must follow it and reuse `ChronoDesign.kt` tokens. Keep the existing application ID and storage keys despite the display-name change.

- Preserve the simple **Stopwatch** and **History** tabs.
- Keep the timer prominent and the **Stop**, **Break / Stop break**, and **Lap** actions easy to reach.
- Make editing labels intuitive and prevent accidental loss of session data.
- Keep timeline colors consistent for the same lap within a session; use a distinct color for breaks.
- Use accessible touch targets, readable contrast, appropriate content descriptions, and responsive layouts for small Android screens.
- Avoid unnecessary dependencies, animations, screens, and settings.

## Engineering guidelines

- Prefer idiomatic Kotlin, small composables, immutable state updates, and clear names.
- Keep business rules separate from UI as the code evolves; avoid large rewrites without a user request.
- Persist after every state-changing action. Never overwrite saved history inadvertently.
- Do not add runtime permissions without a documented product need.
- Handle process death and app relaunch without losing the saved active session.
- Add focused unit tests when changing session transitions, persistence, or timing. Important cases: multiple laps, break/resume within a lap, consecutive breaks (if enabled), stop during break, rename across resumed segments, relaunch, and clock changes.
- Avoid claiming the app, APK, or CI build has been verified unless you actually ran the corresponding check.

## Build and verification

Use a local Android SDK and JDK 17 when available. Build with:

```bash
gradle assembleDebug
```

The existing GitHub Actions workflow also runs this command. The output should be at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The repository currently has **no Gradle wrapper**. Do not instruct users to run `./gradlew` unless you first add and verify the wrapper.

Before delivering a change:
1. Review its impact on lap/break transitions and persisted history.
2. Run available builds/tests and report the actual result; if tools are unavailable, say so.
3. Summarize changed files, user-visible behavior, and any migration or known limitations.

## Scope and priorities

Prioritize **correct time accounting**, **no data loss**, and **simple UX**. Ask for clarification only when a proposed feature materially changes stopwatch semantics; otherwise make the smallest compatible improvement and document the choice.
