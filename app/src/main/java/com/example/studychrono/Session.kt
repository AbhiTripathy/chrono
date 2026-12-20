package com.example.studychrono

import java.util.UUID

// A segment is a contiguous interval. A break splits a lap into multiple segments
// that retain the same lap ID, so that the interrupted lap resumes rather than restarts.
data class Segment(val id: String, val lapId: String, val label: String, val isBreak: Boolean, val start: Long, val end: Long?)
data class Session(val id: String, val title: String, val start: Long, val end: Long?, val segments: List<Segment>, val note: String = "", val starred: Boolean = false)

internal fun id() = UUID.randomUUID().toString()
internal fun Session.active() = end == null
internal fun Session.current() = segments.lastOrNull()
internal fun elapsed(s: Segment, now: Long) = ((s.end ?: now) - s.start).coerceAtLeast(0L)
internal fun elapsed(s: Session, now: Long) = ((s.end ?: now) - s.start).coerceAtLeast(0L)
internal fun Session.focus(now: Long) = segments.filterNot { it.isBreak }.sumOf { elapsed(it, now) }
internal fun Session.breakTime(now: Long) = segments.filter { it.isBreak }.sumOf { elapsed(it, now) }
internal fun Session.lapCount() = segments.filterNot { it.isBreak }.map { it.lapId }.distinct().size

internal fun beginSession(t: Long): Session = Session(id(), "Study session", t, null,
    listOf(Segment(id(), id(), "Lap 1", false, t, null)))

internal fun Session.nextLap(t: Long): Session {
    val prev = current() ?: return this
    if (!active() || prev.isBreak) return this
    val at = t.coerceAtLeast(prev.start)
    return copy(segments = segments.dropLast(1) + prev.copy(end = at) +
        Segment(id(), id(), "Lap ${lapCount() + 1}", false, at, null))
}
internal fun Session.toggleBreakAt(t: Long): Session {
    val prev = current() ?: return this
    if (!active()) return this
    val at = t.coerceAtLeast(prev.start)
    val next = if (prev.isBreak) {
        val previousLap = segments.dropLast(1).lastOrNull { !it.isBreak } ?: return this
        Segment(id(), previousLap.lapId, previousLap.label, false, at, null)
    } else Segment(id(), id(), "Break", true, at, null)
    return copy(segments = segments.dropLast(1) + prev.copy(end = at) + next)
}
internal fun Session.finishAt(t: Long): Session {
    val prev = current() ?: return this
    if (!active()) return this
    val at = t.coerceAtLeast(prev.start)
    return copy(end = at, segments = segments.dropLast(1) + prev.copy(end = at))
}
internal fun Session.renameLap(lapId: String, label: String): Session =
    copy(segments = segments.map { if (it.lapId == lapId && !it.isBreak) it.copy(label = label) else it })
