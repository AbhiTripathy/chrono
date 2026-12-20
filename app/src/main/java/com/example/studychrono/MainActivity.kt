package com.example.studychrono

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmt(ms: Long, hundredths: Boolean = false): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    val base = if (seconds >= 3600) "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
               else "%02d:%02d".format(seconds / 60, seconds % 60)
    return if (hundredths) "$base.%02d".format(ms / 10 % 100) else base
}
private fun date(ms: Long) = SimpleDateFormat("d MMM yyyy · h:mm a", Locale.getDefault()).format(Date(ms))

private class Store(context: Context) {
    private val prefs = context.getSharedPreferences("studychrono", Context.MODE_PRIVATE)
    fun load(): List<Session> = try {
        val arr = JSONArray(prefs.getString("sessions", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val segs = o.getJSONArray("segments")
            Session(o.getString("id"), o.getString("title"), o.getLong("start"), o.optNullableLong("end"),
                (0 until segs.length()).map { j ->
                    val p = segs.getJSONObject(j)
                    Segment(p.getString("id"), p.getString("lapId"), p.getString("label"), p.getBoolean("break"), p.getLong("start"), p.optNullableLong("end"))
                })
        }
    } catch (_: Exception) { emptyList() }
    fun save(sessions: List<Session>) {
        val arr = JSONArray()
        sessions.forEach { s ->
            val o = JSONObject().put("id", s.id).put("title", s.title).put("start", s.start).put("end", s.end ?: JSONObject.NULL)
            val segs = JSONArray()
            s.segments.forEach { p ->
                segs.put(JSONObject().put("id", p.id).put("lapId", p.lapId).put("label", p.label).put("break", p.isBreak).put("start", p.start).put("end", p.end ?: JSONObject.NULL))
            }
            arr.put(o.put("segments", segs))
        }
        prefs.edit().putString("sessions", arr.toString()).apply()
    }
}
private fun JSONObject.optNullableLong(key: String): Long? = if (isNull(key) || !has(key)) null else getLong(key)

private data class EditTarget(val sessionId: String, val lapId: String?, val heading: String, val value: String)
private fun Session.segmentColor(seg: Segment): Color = if (seg.isBreak) D.breakColor else {
    val index = segments.filterNot { it.isBreak }.map { it.lapId }.distinct().indexOf(seg.lapId).coerceAtLeast(0)
    D.laps[index % D.laps.size]
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { ChronoTheme { ChronoApp(store) } }
    }
}

@Composable private fun ChronoApp(store: Store) {
    var sessions by remember { mutableStateOf(store.load()) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var editor by remember { mutableStateOf<EditTarget?>(null) }
    var confirmStop by remember { mutableStateOf(false) }
    val active = sessions.firstOrNull { it.active() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active?.id) {
        now = System.currentTimeMillis()
        if (active != null) while (true) { now = System.currentTimeMillis(); delay(50) }
    }
    val historyState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    fun feedback() = haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    fun update(session: Session) {
        sessions = sessions.map { if (it.id == session.id) session else it }
        store.save(sessions)
    }
    fun rename(s: Session, lapId: String? = null, label: String = s.title) {
        editor = EditTarget(s.id, lapId, if (lapId == null) "Session name" else "Lap name", label)
    }
    fun newSession() {
        if (sessions.any { it.active() }) { tab = 0; detail = null; return }
        feedback()
        val t = System.currentTimeMillis()
        now = t
        val s = beginSession(t)
        sessions = listOf(s) + sessions
        store.save(sessions)
        tab = 0; detail = null
        rename(s)
    }
    fun lap() {
        val s = sessions.firstOrNull { it.active() } ?: return
        val prev = s.current() ?: return
        if (prev.isBreak) return
        feedback()
        val t = System.currentTimeMillis(); now = t
        update(s.nextLap(t))
    }
    fun toggleBreak() {
        val s = sessions.firstOrNull { it.active() } ?: return
        if (s.current() == null) return
        feedback()
        val t = System.currentTimeMillis(); now = t
        update(s.toggleBreakAt(t))
    }
    val screen = if (detail != null && sessions.any { it.id == detail }) 2 else tab
    BackHandler(enabled = screen != 0) { if (screen == 2) detail = null else tab = 0 }
    Column(Modifier.fillMaxSize().background(D.bg).systemBarsPadding()) {
        AnimatedContent(targetState = screen, modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val forward = targetState > initialState
                (fadeIn(tween(D.navigation, easing = D.easing)) + slideInHorizontally(tween(D.navigation, easing = D.easing)) { if (forward) it / D.enterDivisor else -it / D.enterDivisor }) togetherWith
                    (fadeOut(tween(D.content)) + slideOutHorizontally(tween(D.content)) { if (forward) -it / D.exitDivisor else it / D.exitDivisor })
            }, label = "screen navigation") { page ->
            when (page) {
                0 -> Column(Modifier.fillMaxSize()) {
                    Header(active != null, onNew = { newSession() })
                    AnimatedContent(targetState = active != null, modifier = Modifier.weight(1f),
                        transitionSpec = { fadeIn(tween(D.content)) togetherWith fadeOut(tween(D.feedback)) }, label = "session state") { running ->
                        val lastActiveId = remember { active?.id }
                        val shown = active ?: sessions.firstOrNull { it.id == lastActiveId }
                        if (running && shown != null) ActiveSession(shown, now, onRename = { rename(shown) },
                            onRenameLap = { lapId, label -> rename(shown, lapId, label) }, onLap = { lap() },
                            onBreak = { toggleBreak() }, onStop = { if (active != null) confirmStop = true })
                        else Idle(onNew = { newSession() })
                    }
                }
                1 -> History(sessions.filterNot { it.active() }, now, historyState, onOpen = { detail = it }, onNew = { tab = 0 })
                else -> {
                    // Keep the outgoing detail available while its exit animation plays.
                    val lastId = remember { detail }
                    val s = sessions.firstOrNull { it.id == (detail ?: lastId) }
                    if (s != null) SessionDetail(s, now, onBack = { detail = null }, onRename = { rename(s) },
                        onRenameLap = { lapId, label -> rename(s, lapId, label) })
                }
            }
        }
        AnimatedVisibility(visible = screen != 2, enter = fadeIn(tween(D.content)) + expandVertically(tween(D.content)),
            exit = fadeOut(tween(D.feedback)) + shrinkVertically(tween(D.content))) {
            Navigation(tab, onSelect = { tab = it; detail = null })
        }
    }
    editor?.let { target ->
        var value by remember(target) { mutableStateOf(target.value) }
        AlertDialog(onDismissRequest = { editor = null }, title = { Text(target.heading) },
            text = { OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Label") }, shape = D.r12) },
            confirmButton = { TextButton(enabled = value.isNotBlank(), onClick = {
                sessions.firstOrNull { it.id == target.sessionId }?.let { s ->
                    val label = value.trim()
                    if (target.lapId == null) update(s.copy(title = label))
                    else update(s.renameLap(target.lapId, label))
                }
                editor = null
            }) { Text("Save") } }, dismissButton = { TextButton(onClick = { editor = null }) { Text("Cancel") } },
            shape = D.r24, containerColor = D.surface, tonalElevation = D.zero)
    }
    if (confirmStop && active != null) AlertDialog(onDismissRequest = { confirmStop = false },
        title = { Text("Finish session?") }, text = { Text("Your stopwatch and timeline will be saved in History.") },
        confirmButton = { TextButton(onClick = {
            val s = sessions.firstOrNull { it.active() }
            if (s != null && s.current() != null) {
                feedback()
                val t = System.currentTimeMillis(); now = t
                update(s.finishAt(t))
            }
            confirmStop = false
        }) { Text("Finish") } }, dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep studying") } },
        shape = D.r24, containerColor = D.surface, tonalElevation = D.zero)
}

@Composable private fun Glyph(kind: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(D.s24)) {
        val w = size.width; val h = size.height; val stroke = D.hairline.toPx() * 2
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(w*x1,h*y1), Offset(w*x2,h*y2), stroke, StrokeCap.Round)
        when (kind) {
            "clock" -> {
                drawCircle(color, w*.32f, Offset(w*.5f,h*.57f), style = Stroke(stroke))
                line(.40f,.12f,.60f,.12f); line(.50f,.12f,.50f,.24f)
                line(.50f,.57f,.66f,.42f)
            }
            "history" -> {
                drawArc(color, -90f, 305f, false, Offset(w*.17f,h*.17f), Size(w*.66f,h*.66f), style = Stroke(stroke, cap = StrokeCap.Round))
                line(.12f,.22f,.12f,.48f); line(.12f,.48f,.38f,.48f); line(.50f,.31f,.50f,.53f); line(.50f,.53f,.66f,.64f)
            }
            "plus" -> { line(.50f,.23f,.50f,.77f); line(.23f,.50f,.77f,.50f) }
            "back" -> { line(.62f,.23f,.35f,.50f); line(.35f,.50f,.62f,.77f) }
            "next" -> { line(.38f,.23f,.65f,.50f); line(.65f,.50f,.38f,.77f) }
            "edit" -> { line(.25f,.75f,.72f,.28f); line(.25f,.75f,.43f,.72f); line(.25f,.75f,.28f,.57f) }
        }
    }
}

@Composable private fun Header(running: Boolean, onNew: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = D.s24, vertical = D.s8), verticalAlignment = Alignment.CenterVertically) {
        Glyph("clock", D.accent)
        Spacer(Modifier.width(D.s8))
        Text("Chrono", color = D.text, fontSize = D.heading, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (running) Text("Session active", color = D.muted, fontSize = D.caption)
        else PressSurface(onNew, modifier = Modifier.size(D.touch), quiet = true) {
            Glyph("plus", D.accent, Modifier.align(Alignment.Center).semantics { contentDescription = "New stopwatch" })
        }
    }
}

@Composable private fun Navigation(tab: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(D.bg)) {
        HorizontalDivider(color = D.outline)
        Row(Modifier.padding(horizontal = D.s24, vertical = D.s8), horizontalArrangement = Arrangement.spacedBy(D.s12)) {
            listOf("Stopwatch" to "clock", "History" to "history").forEachIndexed { i, (label, symbol) ->
                val chosen = tab == i
                val color by animateColorAsState(if (chosen) D.accent else D.muted, tween(D.feedback), label = "tab color")
                PressSurface({ onSelect(i) }, Modifier.weight(1f).semantics { selected = chosen }, selected = chosen,
                    quiet = true, role = Role.Tab) {
                    Row(Modifier.align(Alignment.Center).padding(D.s12), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(D.s8)) {
                        Glyph(symbol, color); Text(label, color = color, fontSize = D.small, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable private fun Idle(onNew: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(D.s24), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(D.s48).clip(D.r16).background(D.accentSoft), contentAlignment = Alignment.Center) { Glyph("clock", D.accent) }
        Spacer(Modifier.height(D.s24))
        TimerReadout(0L)
        Spacer(Modifier.height(D.s16))
        Text("Ready to focus?", color = D.text, fontSize = D.heading, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(D.s8))
        Text("One session at a time.", color = D.muted, fontSize = D.body)
        Spacer(Modifier.weight(1f))
        Action("New stopwatch", onNew, Modifier.fillMaxWidth(), primary = true)
        Spacer(Modifier.height(D.s12))
    }
}

@Composable private fun TimerReadout(ms: Long, modifier: Modifier = Modifier, showHundredths: Boolean = true) {
    val value = fmt(ms, showHundredths)
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val maxFont = if (value.length > 8) D.timeSmall else D.time
        val fit = (maxWidth.value / (value.length * D.digitWidthFactor)).coerceAtMost(maxFont.value)
        Text(value, style = D.digits.copy(fontSize = fit.sp),
            color = D.text, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
    }
}

@Composable private fun EditableLabel(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, large: Boolean = false) {
    PressSurface(onClick, modifier, quiet = true) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = D.s12, vertical = D.s8), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(D.s8)) {
            Text(label, color = D.text, fontSize = if (large) D.heading else D.body,
                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Glyph("edit", D.muted, Modifier.semantics { contentDescription = "Edit label" })
        }
    }
}

@Composable private fun ActiveSession(s: Session, now: Long, onRename: () -> Unit, onRenameLap: (String, String) -> Unit,
    onLap: () -> Unit, onBreak: () -> Unit, onStop: () -> Unit) {
    val current = s.current() ?: return
    val isBreak = current.isBreak
    val lapTime = s.segments.filter { !it.isBreak && it.lapId == current.lapId }.sumOf { elapsed(it, now) }
    Column(Modifier.fillMaxSize().padding(horizontal = D.s24)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(D.s8), contentPadding = PaddingValues(bottom = D.s16)) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EditableLabel(s.title, onRename, large = true)
                    Spacer(Modifier.height(D.s12))
                    Column(Modifier.fillMaxWidth().clip(D.r24).background(D.surface).padding(D.s16), horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedContent(targetState = isBreak, transitionSpec = {
                            (fadeIn(tween(D.content)) + slideInVertically(tween(D.content)) { it / D.stateDivisor }) togetherWith fadeOut(tween(D.feedback))
                        }, label = "lap or break") { resting ->
                            if (resting) Row(Modifier.heightIn(min = D.touch), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(D.s8)) {
                                Box(Modifier.size(D.marker).clip(D.r8).background(D.breakColor)); Text("On a break", color = D.muted, fontSize = D.body)
                            } else EditableLabel(current.label, { if (!current.isBreak) onRenameLap(current.lapId, current.label) })
                        }
                        TimerReadout(if (isBreak) elapsed(current, now) else lapTime)
                        Spacer(Modifier.height(D.s8))
                        Text("Total  ${fmt(elapsed(s, now))}", color = D.muted, fontSize = D.body)
                        Spacer(Modifier.height(D.s24))
                        Timeline(s, now)
                        Spacer(Modifier.height(D.s16))
                        Stats(s, now, includeTotal = false)
                    }
                    Spacer(Modifier.height(D.s16))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Activity", color = D.text, fontSize = D.label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${s.lapCount()} laps", color = D.muted, fontSize = D.caption)
                    }
                }
            }
            items(s.segments.reversed(), key = { it.id }) { seg ->
                SegmentRow(s, seg, now, onRenameLap, showTime = false)
            }
        }
        HorizontalDivider(color = D.outline)
        Row(Modifier.fillMaxWidth().padding(vertical = D.s12), horizontalArrangement = Arrangement.spacedBy(D.s8)) {
            Action("Stop", onStop, Modifier.weight(1f))
            Action(if (isBreak) "Stop break" else "Break", onBreak, Modifier.weight(1.4f), primary = isBreak)
            Action("Lap", onLap, Modifier.weight(1f), primary = !isBreak, enabled = !isBreak)
        }
    }
}

@Composable private fun Stats(s: Session, now: Long, includeTotal: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(D.s8)) {
        if (includeTotal) Stat("Total", fmt(elapsed(s, now)), Modifier.weight(1f), D.text)
        Stat("Focused", fmt(s.focus(now)), Modifier.weight(1f), D.accent)
        Stat("Breaks", fmt(s.breakTime(now)), Modifier.weight(1f), D.muted)
    }
}
@Composable private fun Stat(label: String, value: String, modifier: Modifier, color: Color) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = D.muted, fontSize = D.caption)
        Spacer(Modifier.height(D.s4))
        Text(value, color = color, fontSize = D.label, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable private fun Timeline(s: Session, now: Long, large: Boolean = false) {
    val durations = s.segments.map { elapsed(it, now) }
    val total = durations.sum()
    val description = "Timeline: ${s.lapCount()} laps, ${fmt(s.focus(now))} focused, ${fmt(s.breakTime(now))} break"
    Canvas(Modifier.fillMaxWidth().height(if (large) D.timelineLarge else D.timeline).clip(D.r8).background(D.outline)
        .semantics { contentDescription = description }) {
        if (total > 0) {
            var left = 0f
            s.segments.forEachIndexed { i, seg ->
                val width = (durations[i].toDouble() / total.toDouble() * size.width).toFloat()
                if (width > 0) drawRect(s.segmentColor(seg), Offset(left, 0f), Size(width, size.height))
                left += width
            }
        }
    }
}

@Composable private fun SegmentRow(s: Session, seg: Segment, now: Long, onRenameLap: (String, String) -> Unit, showTime: Boolean) {
    val content: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = D.s12, vertical = D.s12), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(D.s12)) {
            Box(Modifier.size(D.marker).clip(D.r8).background(s.segmentColor(seg)))
            Column(Modifier.weight(1f)) {
                Text(seg.label, color = D.text, fontSize = D.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val subtitle = when {
                    seg.end == null -> if (seg.isBreak) "Break in progress" else "In progress"
                    showTime -> "${clockTime(seg.start)} – ${clockTime(seg.end ?: now)}"
                    seg.isBreak -> "Break"
                    else -> "Focus"
                }
                Text(subtitle, color = D.muted, fontSize = D.caption)
            }
            Text(fmt(elapsed(seg, now)), color = D.text, fontSize = D.body, style = D.digits)
            if (!seg.isBreak) Glyph("edit", D.muted, Modifier.semantics { contentDescription = "Edit lap label" })
        }
    }
    if (seg.isBreak) Box(Modifier.fillMaxWidth().clip(D.r16).background(D.surface)) { content() }
    else PressSurface({ onRenameLap(seg.lapId, seg.label) }, Modifier.fillMaxWidth()) { content() }
}
private fun clockTime(ms: Long) = SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date(ms))

@Composable private fun History(sessions: List<Session>, now: Long, listState: androidx.compose.foundation.lazy.LazyListState,
    onOpen: (String) -> Unit, onNew: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = D.s24)) {
        Spacer(Modifier.height(D.s20))
        Text("History", fontSize = D.title, color = D.text, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(D.s4))
        Text("${sessions.size} completed sessions", color = D.muted, fontSize = D.small)
        Spacer(Modifier.height(D.s24))
        if (sessions.isEmpty()) Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Glyph("history", D.muted)
            Spacer(Modifier.height(D.s16))
            Text("No sessions yet", color = D.text, fontSize = D.heading)
            Spacer(Modifier.height(D.s8))
            Text("Finished stopwatches appear here.", color = D.muted, fontSize = D.small, textAlign = TextAlign.Center)
            Spacer(Modifier.height(D.s24))
            Action("Go to stopwatch", onNew)
        } else LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(D.s12), contentPadding = PaddingValues(bottom = D.s24)) {
            items(sessions, key = { it.id }) { s ->
                PressSurface({ onOpen(s.id) }, Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(D.s16)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(D.s8)) {
                            Text(s.title, color = D.text, fontSize = D.label, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f),
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(fmt(elapsed(s, now)), color = D.text, fontSize = D.label, style = D.digits)
                            Glyph("next", D.muted)
                        }
                        Spacer(Modifier.height(D.s4))
                        Text(date(s.start), color = D.muted, fontSize = D.caption)
                        Spacer(Modifier.height(D.s16)); Timeline(s, now); Spacer(Modifier.height(D.s12))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${s.lapCount()} laps · ${fmt(s.focus(now))} focus", color = D.muted, fontSize = D.caption)
                            Text("${fmt(s.breakTime(now))} break", color = D.muted, fontSize = D.caption)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun SessionDetail(s: Session, now: Long, onBack: () -> Unit, onRename: () -> Unit,
    onRenameLap: (String, String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = D.s24)) {
        PressSurface(onBack, quiet = true) {
            Row(Modifier.padding(end = D.s12), verticalAlignment = Alignment.CenterVertically) {
                Glyph("back", D.accent); Text("History", color = D.accent, fontSize = D.body)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(D.s8), contentPadding = PaddingValues(bottom = D.s24)) {
            item {
                EditableLabel(s.title, onRename, large = true)
                Text(date(s.start), color = D.muted, fontSize = D.small)
                Spacer(Modifier.height(D.s24))
                Column(Modifier.fillMaxWidth().clip(D.r24).background(D.surface).padding(D.s16), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total elapsed", color = D.muted, fontSize = D.small)
                    Spacer(Modifier.height(D.s8))
                    TimerReadout(elapsed(s, now), showHundredths = false)
                    Spacer(Modifier.height(D.s16)); Timeline(s, now, large = true); Spacer(Modifier.height(D.s20))
                    Stats(s, now, includeTotal = false)
                }
                Spacer(Modifier.height(D.s24))
                Text("Timeline", fontSize = D.heading, color = D.text, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(D.s4))
                Text("${s.lapCount()} laps · ${s.segments.count { it.isBreak }} breaks", color = D.muted, fontSize = D.small)
                Spacer(Modifier.height(D.s8))
            }
            items(s.segments, key = { it.id }) { seg -> SegmentRow(s, seg, now, onRenameLap, showTime = true) }
        }
    }
}
