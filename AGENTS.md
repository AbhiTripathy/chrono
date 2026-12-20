# AGENTS.md — Chrono

## Intent
Chrono is an offline-first native Android study stopwatch. Preserve fast study tracking, accurate lap identity and separate break accounting. `DESIGN.md` is the visual and motion contract; read it, `README.md`, and `QA.md` before substantial changes. Maintain the clean matte visual language and use the motion system to communicate actual state or spatial changes, not to decorate time.

## Stack and code map
- Kotlin 2.0.21, Jetpack Compose (Material 3, BOM 2024.12.01), AGP 8.7.3, Gradle 8.9, JDK 17; minSdk 26, compile/targetSdk 35. Application ID `com.example.studychrono`.
- `MainActivity.kt`: app state and navigation, persistence coordination, lifecycle, bottom sheets, file export.
- `Workspace.kt`: stopwatch and focus view, common components and scrub timeline. `History.kt`: list and detail views. `Insights.kt`: analytics and settings. `ChronoDesign.kt`: shared tokens, components and spring primitives.
- `Session.kt` + `StudyData.kt`: pure, platform-independent transitions, summaries and reports. Keep domain logic testable without Android.
- `Store.kt`: JSON in `studychrono` SharedPreferences. Room not implemented. Existing workflow `.github/workflows/build.yml` builds an APK; don't overwrite a known-working local workflow just because a stock archive differs.

## Nonnegotiable product semantics
1. At most one active session. Sessions and focus laps have editable names. All intervals are contiguous, chronological and nonoverlapping; the only open interval is the last of an active session.
2. Lap closes the active focus interval and creates a new unique `lapId`. Break closes that interval and starts a separate break interval. Stop break resumes the original lap ID and label; breaks never increment lap count. Lap disabled during a break. Finish closes the current interval, including during break.
3. A logical lap may span multiple intervals. Rename all non-break intervals with its ID together; sum their durations for its lap total. Never count breaks as focus. History shows true chronological proportions, not visually inflated minimum segment widths.
4. Persist every committed state change. Keep `Session` and `Segment` JSON keys compatible with older versions; `note` and `starred` are optional additions. Do not silently discard corrupt storage or overwrite unreadable history. Validate migrations and signed-update compatibility before claiming preservation.
5. Epoch milliseconds are retained on disk; backward-clock transition clamping is a guard, not full monotonic clock recovery. Keep time computed from timestamps, not ticks. UI ticks stop when the Activity is stopped.
6. Study insights aggregate interval overlap in each local calendar day, including midnight and DST; don't attribute full sessions to their start day. Keep focus and breaks separate. No misleading scores. CSV export is an explicit local document action, and user labels/notes must be escaped against spreadsheet formula injection. Don't add accounts, tracking, permissions or cloud sync without user request.
7. Keep history vertical, searchable, and expandable. Focus view must retain finish/break/lap controls. Star, repeat, notes and deletion must not alter time accounting. Deletion requires confirmation and offers transient undo; don't advertise durable restore unless implemented.

## Motion and UI engineering
- Reuse `D` palette/spacing/type/motion tokens. Keep primary action hierarchy, accessible touch targets, readable contrast and explicit labels. Preserve the Chrono identity.
- Use stable IDs and native shared bounds, spring animation specs and keyed item placement. Timer ticks and data widths must reflect time directly; no decorative perpetual animations. Gesture drag should follow the finger; allow interruption and a non-gesture alternative. Stagger only bounded content entry; never delay primary controls. No animation that makes state inaccurate.
- Prefer meaningful visual changes that originate where interaction occurred, not blanket slides on every update. Check landscape, compact phones, large text, keyboard, screen reader, animation scale 0, interrupted gestures, long histories and clock boundaries.
- Keep composition reads scoped: clock updates should not rerun navigation or whole history; optimize measured bottlenecks, not hypothetical ones. Avoid unnecessary dependencies and global side effects. Update design and agent docs when introducing a new interaction pattern.

## Verification
Run `bash tests/run-session-checks.sh` (Kotlin/JDK) and `gradle assembleDebug --no-daemon --stacktrace` with the Android SDK when available. Check `QA.md`, exercise all states on a device and capture any build/runtime failures. APK path `app/build/outputs/apk/debug/app-debug.apk`. No Gradle wrapper is currently included. Never claim build, render, profiling or install success without running the check. Keep README/QA current, and report scope, changed files, decisions, migrations and blockers when delivering changes.
