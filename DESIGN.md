# Chrono — design system

Chrono is a quiet, offline study stopwatch. The supplied dark icon reference informs its near-black navy surfaces, restrained slate tones and electric-blue focal point. The earlier stopwatch screenshot informs the large time readout and direct controls. The reference's neon glow is deliberately not reproduced: the user's matte principle takes precedence.

## 1. Foundations

All surfaces are opaque. No gradients, glass, blur, glossy highlights or ambient animation. Use tonal separation, restrained outlines and whitespace instead of elevation effects. Use a single blue accent for action/selection. Timeline colors are data encodings (blue tones for laps, neutral slate for breaks), not additional UI accents.

Source of truth: `ChronoDesign.kt`. Use its tokens rather than one-off colors, corner radii, spacing, font sizes or animation durations. Platform/system typography defaults may be used only via the theme. Icon path geometry, proportional timeline widths and timer-fit calculations are derived values rather than layout tokens. Android system splash and launcher assets mirror the palette.

| Token | Value / purpose |
| --- | --- |
| Background | #090E17, canvas |
| Surface | #111A27, panels |
| Raised | #192536, selected/pressed panel |
| Outline | #29394C, separators and borders |
| Text | #E8EFF8, primary |
| Muted | #9BAEC5, secondary |
| Accent | #4DA8FF, selection and primary action |
| On accent | #071321, primary action text |
| Accent soft | #172D46, selected navigation |
| Break | #8491A3, neutral interval |
| Spacing | 4, 8, 12, 16, 20, 24, 32, 48 dp |
| Radii | 8, 12, 16, 24 dp |
| Touch targets | minimum 48 dp; primary controls 56 dp |
| Type | 11, 12, 14, 16, 18, 24, 32, 52, 64 sp |
| Motion | 120 ms feedback, 220 ms content, 280 ms navigation; short eased entrance and exit |

## 2. Hierarchy

- Stopwatch: compact Chrono wordmark; tappable session name; tappable current lap; large tabular timer; elapsed/focus/break figures; live proportional timeline; scrollable activity ledger; fixed controls. Idle view offers a single new-stopwatch action.
- History: compact vertically stacked session cards with label, date, totals, timeline, and chevron. Empty state is quiet and offers a route back to the stopwatch.
- Details: full-screen chronological ledger, expanded timeline, total/focused/break statistics and tappable labels. Back returns to History, retaining scroll position where possible.
- Break: display neutral break marker, timer and resume action; the lap button becomes disabled. The original lap identity and total are restored when resuming.

## 3. Components

Buttons, editable rows, cards and navigation share token radii and touch targets. Primary controls use blue with dark text; secondary controls use raised surface; quiet controls use surface or transparent background. Use sentence case. Use outlines and a blue focus border for keyboard focus; Material ripple plus a tonal/scale response on custom pressable elements. Use an optional platform haptic on key stopwatch actions; respect device settings. No feedback on mere timer ticks.

Timeline widths represent actual elapsed intervals, in chronological order. Repeated segments belonging to the same lap use the same color across all screens. A neutral break color plus explicit labels distinguishes breaks without depending solely on hue. Timeline semantics provide a text summary for assistive technology. No decorative minimum widths that distort time.

## 4. Motion

State transitions explain change: short crossfade/vertical motion for active/idle and focus/break changes; directional crossfade/slide for tab and detail navigation; selection surface and text colors interpolate. Dialogs use the platform window transition and Material focus/press feedback. Never animate individual timer ticks or every timeline update. Respect system animation duration settings via Compose. No perpetual pulsing or breathing effects.

## 5. Shared state and accessibility

Renames, laps, breaks and completed sessions update the same persisted state; all visible representations derive from it. Returning to history reflects edits. Avoid unnecessary filters, menus and settings. Use readable contrast, meaningful descriptions, keyboard focus, and touch targets. Large labels truncate in summaries but are fully editable. Scale the large timer down for long durations on narrow screens. Keep long histories and activity ledgers scrollable.

## 6. Identity and assets

Display name: Chrono. Symbol: a C-shaped stopwatch with blue hand and slate casing on a near-black navy canvas. Use the supplied reference for visual direction only, not its third-party logos. Generated artwork is stored under `design/`; the Android launcher uses a simplified, opaque matte vector interpretation with adaptive and legacy resources. Preserve the existing application ID and SharedPreferences key so existing data can survive a compatible signed update.

## 7. Change review

Before shipping a UI change, inspect all three screens, idle/running/break states, long labels, narrow screens, and accessibility. Verify that lap/break accounting and local history remain unchanged. Run available builds/tests and identify checks not performed. Update this document if a new token or component pattern is needed.
