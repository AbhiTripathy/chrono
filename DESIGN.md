# Chrono 2 — design contract

## Intent
A focused instrument, not a collection of widgets. Arc-inspired spatial continuity: a selected object becomes the destination; controls stay put; context remains visible. Matte graphite/navy with electric blue as the only interactive accent. No gradients, blur, glow, gratuitous loops or animated digits.

## Design language
- Palette and geometry live in `ChronoDesign.kt` (`D`). Canvas #090E17; tonal surfaces #111A27 / #192536; ink #E8EFF8; accent #4DA8FF. Neutral break tone; blue-family lap colors. Strong contrast and text labels accompany color.
- 4/8/12/16/20/24/32/48 dp spacing, rounded 8/12/16/24 dp surfaces, 48 dp minimum controls; tabular light timer, sentence case. One dominant action per state. Large type and small screens scroll rather than clipping; bottom controls stay reachable.
- A segmented bottom dock contains a moving selection pill, not three independent animated icons. Top context remains quiet. Focus mode hides activity and secondary actions, not essential timer controls.

## Spatial and motion contract
| Event | Mechanism | Meaning |
|---|---|---|
| Finger down/up | shared spring scale + tone + ripple | acknowledge contact, release with continuous velocity |
| Tab selection | spring-driven pill offset, restrained directional page transition | dock selection physically moves to destination |
| Open/close history session | Compose shared bounds keyed by stable session ID | same summary card grows into a detail header and contracts on return, where card is composed |
| Pull detail handle | direct vertical drag, spring return below threshold | follows finger; dismiss when intent is clear; back button always available |
| Tap/drag timeline | proportional hit testing and immediate cursor | inspect real time segment, highlight matching row and label |
| Add lap, delete, filter | stable lazy keys + item placement/appearance animation | existing records move to make room; no fake page re-entry |
| Enter detail | short bounded stagger for summary/notes/ledger reveal | reading hierarchy after the shared header; no delayed controls |
| Start/end break | animated timer panel tone, focus/break indicator and control weights | reflect actual state; timer digits never tween |
| Edit label/settings | native modal bottom sheet | editing remains local to current object |

Compose springs use centralized stiffness/damping, allowing interruption. No manual infinite animation; timer updates are data, not choreography. Respect platform animation scale for Compose transitions. Direct touch tracking remains responsive. Gesture equivalents provided by buttons/list rows; no destructive swipe. No choreographed delays on primary controls. Detail drag is restricted to handle, never steals vertical ledger scrolling. Shared bounds require both matching objects to be composed; otherwise use normal navigation.

## Screens
- Stopwatch: today goal context, editable session and lap, large elapsed readout, actual focus/break totals, proportional live timeline, lap/interval ledger toggle, focus mode, fixed finish/break/lap actions. Idle: start instantly, recent subject shortcuts, today progress.
- History: search across titles, notes and lap labels; all/starred filter; day headers; one vertically stacked summary per session. Search/filter state survives opening details. Star sessions for retrieval, repeat a subject as a fresh stopwatch.
- Detail: shared summary, focus ratio, scrubbable timeline with selected interval card, grouped laps or chronological intervals, editable notes/title/laps, star, repeat, export, delete with undo.
- Insights: local calendar-day focus and break totals, rolling seven-day bars, goal progress and subject breakdown. Midnight splits use interval overlap, not session start attribution. No misleading productivity score.
- Preferences: daily focus target, keep display awake while actively timing, haptic feedback. No accounts, network, or tracking.

## Data and safety
Retain application ID and `studychrono` preferences; optional note/star fields default safely on old records. Persist state changes and settings locally. Export via system document picker; CSV contains private notes, explicit user action only. Preserve lap identity across breaks. Existing wall-clock format remains; backwards clock adjustments are clamped at transitions, not solved completely. No foreground notification controls in this release. See AGENTS.md for verification.
