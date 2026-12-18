package com.example.studychrono

fun main() {
    var s = beginSession(1000L)
    val first = s.current()!!.lapId
    s = s.renameLap(first, "Reading")
    s = s.toggleBreakAt(6000L)
    check(s.current()!!.isBreak)
    check(s.nextLap(7000L) == s)
    check(s.focus(9000L) == 5000L && s.breakTime(9000L) == 3000L)
    s = s.toggleBreakAt(9000L)
    check(s.current()!!.lapId == first && s.current()!!.label == "Reading")
    check(s.focus(11000L) == 7000L && s.breakTime(11000L) == 3000L)
    s = s.renameLap(first, "Revision")
    check(s.segments.filter { it.lapId == first }.all { it.label == "Revision" })
    s = s.nextLap(12000L)
    check(s.lapCount() == 2 && s.current()!!.lapId != first)
    val second = s.current()!!.lapId
    s = s.toggleBreakAt(14000L).toggleBreakAt(15000L)
    check(s.current()!!.lapId == second)
    s = s.toggleBreakAt(16000L).finishAt(18000L)
    check(!s.active() && s.segments.all { it.end != null })
    check(s.focus(99999L) == 11000L && s.breakTime(99999L) == 6000L)
    check(elapsed(s, 99999L) == 17000L)
    check(s.focus(99999L) + s.breakTime(99999L) == elapsed(s, 99999L))
    check(s.segments.zipWithNext().all { (a,b) -> a.end == b.start })
    check(s.nextLap(20000L) == s && s.toggleBreakAt(20000L) == s)
    println("Session checks passed: lap identity, rename, break/resume, stop during break, accounting, chronology, closed-session guards.")
}
