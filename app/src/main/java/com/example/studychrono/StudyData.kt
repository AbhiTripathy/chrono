package com.example.studychrono

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class LapSummary(val id: String, val label: String, val millis: Long, val parts: Int)
internal fun Session.laps(now: Long): List<LapSummary> = segments.filterNot { it.isBreak }.groupBy { it.lapId }.map { (id, parts) ->
    LapSummary(id, parts.first().label, parts.sumOf { elapsed(it, now) }, parts.size)
}
internal data class DayTotal(val day: LocalDate, val focus: Long, val breaks: Long)
internal fun dayOf(ms: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
internal fun dayTotal(sessions: List<Session>, day: LocalDate, now: Long, zone: ZoneId = ZoneId.systemDefault()): DayTotal {
    val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
    val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    var focus = 0L; var breaks = 0L
    for (s in sessions) {
        if (s.start >= end || (s.end ?: now) <= start) continue
        for (p in s.segments) {
        val duration = (minOf(p.end ?: now, end) - maxOf(p.start, start)).coerceAtLeast(0L)
        if (p.isBreak) breaks += duration else focus += duration
        }
    }
    return DayTotal(day, focus, breaks)
}
internal fun filterHistory(sessions: List<Session>, query: String, starred: Boolean): List<Session> {
    val q = query.trim()
    return sessions.filter { !it.active() && (!starred || it.starred) && (q.isEmpty() ||
        it.title.contains(q, true) || it.note.contains(q, true) || it.segments.any { p -> p.label.contains(q, true) }) }.sortedByDescending { it.start }
}
internal fun segmentAt(session: Session, now: Long, fraction: Float): Segment? {
    val parts = session.segments.filter { elapsed(it, now) > 0L }
    val total = parts.sumOf { elapsed(it, now) }
    if (total <= 0) return null
    val point = (fraction.coerceIn(0f, 1f).toDouble() * total).toLong().coerceAtMost(total - 1)
    var offset = 0L
    return parts.firstOrNull { offset += elapsed(it, now); point < offset }
}
internal fun csv(sessions: List<Session>, now: Long): String = buildString {
    fun cell(value: Any?): String {
        val raw = value?.toString().orEmpty()
        // Avoid spreadsheet formula execution from user-provided labels/notes.
        val safe = if (raw.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$raw" else raw
        return "\"${safe.replace("\"", "\"\"")}\""
    }
    appendLine("session_id,session,notes,starred,lap_id,label,type,start_epoch_ms,end_epoch_ms,duration_ms")
    for (s in sessions) for (p in s.segments) {
        appendLine(listOf(s.id, s.title, s.note, s.starred, p.lapId, p.label, if (p.isBreak) "break" else "focus",
            p.start, p.end ?: now, elapsed(p, now)).joinToString(",") { cell(it) })
    }
}
