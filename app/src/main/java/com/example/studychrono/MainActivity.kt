package com.example.studychrono

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val BG = Color(0xFF171410)
private val FG = Color(0xFFF1E7D2)
private val MUTED = Color(0xFFA69D8C)
private val ACCENT = Color(0xFFE8AA27)
private val GREEN = Color(0xFF32412B)
private val LINE = Color(0xFF403B32)
private val LAP_COLORS = listOf(Color(0xFF78A9C4), Color(0xFF87A879), Color(0xFFC38BBD), Color(0xFFD28C6D), Color(0xFF8F9FD2))
private val BREAK_COLOR = Color(0xFFE8AA27)

// A segment is a contiguous interval. A break splits a lap into multiple segments
// that retain the same lap ID, so that the interrupted lap resumes rather than restarts.
data class Segment(val id: String, val lapId: String, val label: String, val isBreak: Boolean, val start: Long, val end: Long?)
data class Session(val id: String, val title: String, val start: Long, val end: Long?, val segments: List<Segment>)

private fun id() = UUID.randomUUID().toString()
private fun Session.active() = end == null
private fun Session.current() = segments.lastOrNull()
private fun elapsed(s: Segment, now: Long) = ((s.end ?: now) - s.start).coerceAtLeast(0L)
private fun elapsed(s: Session, now: Long) = ((s.end ?: now) - s.start).coerceAtLeast(0L)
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        setContent {
            var sessions by remember { mutableStateOf(store.load()) }
            var tab by remember { mutableStateOf(0) }
            var detail by remember { mutableStateOf<String?>(null) }
            var editor by remember { mutableStateOf<EditTarget?>(null) }
            var confirmStop by remember { mutableStateOf(false) }
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(50) } }
            fun update(session: Session) {
                sessions = sessions.map { if (it.id == session.id) session else it }
                store.save(sessions)
            }
            fun newSession() {
                if (sessions.any { it.active() }) { tab = 0; return }
                val t = System.currentTimeMillis()
                val lapId = id()
                val s = Session(id(), "Study session", t, null, listOf(Segment(id(), lapId, "Lap 1", false, t, null)))
                sessions = listOf(s) + sessions
                store.save(sessions)
                tab = 0
                editor = EditTarget(s.id, null, "Session name", s.title)
            }
            val active = sessions.firstOrNull { it.active() }
            MaterialTheme(colorScheme = darkColorScheme(background = BG, surface = BG, onBackground = FG, onSurface = FG, primary = ACCENT)) {
                Column(Modifier.fillMaxSize().background(BG).systemBarsPadding()) {
                    if (detail != null) {
                        val s = sessions.firstOrNull { it.id == detail }
                        if (s != null) {
                            SessionDetail(s, now, onBack = { detail = null }, onRename = { editor = EditTarget(s.id, null, "Session name", s.title) }, onRenameLap = { lapId, name -> editor = EditTarget(s.id, lapId, "Lap name", name) })
                        } else detail = null
                    } else {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("STUDYCHRONO", color = MUTED, fontSize = 13.sp, letterSpacing = 3.sp)
                            Text(if (tab == 0) "+" else "◷", color = FG, fontSize = 32.sp, modifier = Modifier.clickable { if (tab == 0) newSession() else tab = 0 })
                        }
                        if (tab == 0) {
                            if (active == null) {
                                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text("Ready to focus?", fontSize = 29.sp, color = FG)
                                    Spacer(Modifier.height(12.dp))
                                    Text("Create a stopwatch to begin.", color = MUTED)
                                    Spacer(Modifier.height(28.dp))
                                    Button(onClick = { newSession() }, colors = ButtonDefaults.buttonColors(containerColor = ACCENT, contentColor = BG)) { Text("+ New stopwatch") }
                                }
                            } else {
                                ActiveSession(active, now, Modifier.weight(1f), onRename = { editor = EditTarget(active.id, null, "Session name", active.title) }, onRenameLap = { lapId, name -> editor = EditTarget(active.id, lapId, "Lap name", name) }, onLap = {
                                    val t = System.currentTimeMillis()
                                    val previous = active.current()!!
                                    if (!previous.isBreak) {
                                        val count = active.segments.filter { !it.isBreak }.map { it.lapId }.distinct().size + 1
                                        update(active.copy(segments = active.segments.dropLast(1) + previous.copy(end = t) + Segment(id(), id(), "Lap $count", false, t, null)))
                                    }
                                }, onBreak = {
                                    val t = System.currentTimeMillis()
                                    val prev = active.current()!!
                                    val next = if (prev.isBreak) {
                                        val previousLap = active.segments.dropLast(1).lastOrNull { !it.isBreak }
                                        Segment(id(), previousLap?.lapId ?: id(), previousLap?.label ?: "Lap", false, t, null)
                                    } else Segment(id(), id(), "Break", true, t, null)
                                    update(active.copy(segments = active.segments.dropLast(1) + prev.copy(end = t) + next))
                                }, onStop = { confirmStop = true })
                            }
                        } else {
                            History(sessions.filter { !it.active() }, now, Modifier.weight(1f), onOpen = { detail = it })
                        }
                        Row(Modifier.fillMaxWidth().border(width = 0.5.dp, color = LINE).padding(10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            NavItem("◷", "Stopwatch", tab == 0) { tab = 0 }
                            NavItem("▤", "History", tab == 1) { tab = 1 }
                        }
                    }
                }
                if (editor != null) {
                    val target = editor!!
                    var value by remember(target) { mutableStateOf(target.value) }
                    AlertDialog(onDismissRequest = { editor = null }, title = { Text(target.heading) }, text = {
                        OutlinedTextField(value = value, onValueChange = { value = it }, singleLine = true, label = { Text("Label") })
                    }, confirmButton = {
                        TextButton(onClick = {
                            val s = sessions.firstOrNull { it.id == target.sessionId }
                            if (s != null && value.isNotBlank()) {
                                if (target.lapId == null) update(s.copy(title = value.trim()))
                                else update(s.copy(segments = s.segments.map { if (it.lapId == target.lapId) it.copy(label = value.trim()) else it }))
                            }
                            editor = null
                        }) { Text("Save") }
                    }, dismissButton = { TextButton(onClick = { editor = null }) { Text("Cancel") } })
                }
                if (confirmStop && active != null) {
                    AlertDialog(onDismissRequest = { confirmStop = false }, title = { Text("Finish session?") }, text = { Text("Your stopwatch and timeline will be saved in History.") }, confirmButton = {
                        TextButton(onClick = {
                            val t = System.currentTimeMillis()
                            update(active.copy(end = t, segments = active.segments.dropLast(1) + active.current()!!.copy(end = t)))
                            confirmStop = false
                        }) { Text("Finish") }
                    }, dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep studying") } })
                }
            }
            BackHandler(detail != null) { detail = null }
        }
    }
}
private data class EditTarget(val sessionId: String, val lapId: String?, val heading: String, val value: String)

@Composable private fun NavItem(symbol: String, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 28.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(symbol, fontSize = 24.sp, color = if (selected) ACCENT else MUTED)
        Text(label, fontSize = 12.sp, color = if (selected) FG else MUTED)
    }
}
@Composable private fun ActiveSession(s: Session, now: Long, modifier: Modifier, onRename: () -> Unit, onRenameLap: (String, String) -> Unit, onLap: () -> Unit, onBreak: () -> Unit, onStop: () -> Unit) {
    val current = s.current()!!
    val isBreak = current.isBreak
    val lapTime = s.segments.filter { it.lapId == current.lapId }.sumOf { elapsed(it, now) }
    Column(modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(36.dp))
        Text(s.title, modifier = Modifier.align(Alignment.CenterHorizontally).clickable(onClick = onRename), color = FG, fontSize = 19.sp)
        Text("tap to edit", modifier = Modifier.align(Alignment.CenterHorizontally), color = MUTED, fontSize = 11.sp)
        Spacer(Modifier.height(48.dp))
        Text(if (isBreak) "BREAK" else current.label.uppercase(), color = MUTED, fontSize = 15.sp, letterSpacing = 2.sp, modifier = Modifier.align(Alignment.CenterHorizontally).clickable { if (!isBreak) onRenameLap(current.lapId, current.label) })
        Spacer(Modifier.height(12.dp))
        Text(fmt(if (isBreak) elapsed(current, now) else lapTime, true), color = FG, fontSize = 63.sp, fontWeight = FontWeight.Light, maxLines = 1, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("Total ${fmt(elapsed(s, now), true)}", color = MUTED, fontSize = 22.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(30.dp))
        HorizontalDivider(color = LINE)
        Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Laps & breaks", color = FG)
            Text("${s.segments.map { it.lapId }.distinct().size} segments", color = MUTED)
        }
        HorizontalDivider(color = LINE)
        LazyColumn(Modifier.weight(1f)) {
            items(s.segments.reversed(), key = { it.id }) { segment ->
                Row(Modifier.fillMaxWidth().clickable(enabled = !segment.isBreak) { onRenameLap(segment.lapId, segment.label) }.padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(if (segment.isBreak) BREAK_COLOR else LAP_COLORS[s.segments.indexOfFirst { it.lapId == segment.lapId } % LAP_COLORS.size], RoundedCornerShape(4.dp)))
                    Spacer(Modifier.width(12.dp))
                    Text(segment.label, color = FG, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(fmt(elapsed(segment, now)), color = MUTED)
                }
                HorizontalDivider(color = LINE, thickness = 0.5.dp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 18.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onStop, modifier = Modifier.weight(0.8f).height(60.dp), border = androidx.compose.foundation.BorderStroke(1.dp, FG)) { Text("Stop", color = FG, fontSize = 17.sp) }
            Button(onClick = onBreak, modifier = Modifier.weight(1.3f).height(60.dp), colors = ButtonDefaults.buttonColors(containerColor = if (isBreak) GREEN else LINE, contentColor = FG)) { Text(if (isBreak) "Stop break" else "Break", fontSize = 16.sp) }
            Button(onClick = onLap, enabled = !isBreak, modifier = Modifier.weight(1f).height(60.dp), colors = ButtonDefaults.buttonColors(containerColor = ACCENT, contentColor = BG)) { Text("Lap", fontSize = 17.sp) }
        }
    }
}
@Composable private fun History(sessions: List<Session>, now: Long, modifier: Modifier, onOpen: (String) -> Unit) {
    Column(modifier.padding(horizontal = 22.dp)) {
        Text("History", fontSize = 30.sp, color = FG, modifier = Modifier.padding(vertical = 18.dp))
        if (sessions.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Your completed sessions will appear here.", color = MUTED) }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(sessions, key = { it.id }) { s ->
                Column(Modifier.fillMaxWidth().border(1.dp, LINE, RoundedCornerShape(14.dp)).clickable { onOpen(s.id) }.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.title, color = FG, fontSize = 18.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(fmt(elapsed(s, now)), color = FG)
                    }
                    Text(date(s.start), color = MUTED, fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))
                    Timeline(s, now, 12)
                    Spacer(Modifier.height(7.dp))
                    Text("${s.segments.filter { !it.isBreak }.map { it.lapId }.distinct().size} laps · ${fmt(s.segments.filter { it.isBreak }.sumOf { elapsed(it, now) })} break", color = MUTED, fontSize = 12.sp)
                }
            }
        }
    }
}
@Composable private fun Timeline(s: Session, now: Long, height: Int) {
    val total = elapsed(s, now).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(height.dp).background(LINE, RoundedCornerShape(4.dp))) {
        s.segments.forEach { seg ->
            val dur = elapsed(seg, now)
            if (dur > 0) {
                val index = s.segments.filter { !it.isBreak }.map { it.lapId }.distinct().indexOf(seg.lapId).coerceAtLeast(0)
                Box(Modifier.fillMaxHeight().weight(dur.toFloat() / total.toFloat()).background(if (seg.isBreak) BREAK_COLOR else LAP_COLORS[index % LAP_COLORS.size]))
            }
        }
    }
}
@Composable private fun SessionDetail(s: Session, now: Long, onBack: () -> Unit, onRename: () -> Unit, onRenameLap: (String, String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Text("‹  Back", color = FG, fontSize = 19.sp, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 18.dp))
        LazyColumn {
            item {
                Text(s.title, fontSize = 30.sp, color = FG, modifier = Modifier.clickable(onClick = onRename))
                Text(date(s.start), color = MUTED)
                Spacer(Modifier.height(28.dp))
                Text(fmt(elapsed(s, now), true), fontSize = 52.sp, color = FG)
                Text("TOTAL ELAPSED", fontSize = 12.sp, color = MUTED, letterSpacing = 2.sp)
                Spacer(Modifier.height(26.dp))
                Timeline(s, now, 28)
                Spacer(Modifier.height(16.dp))
                val breakTime = s.segments.filter { it.isBreak }.sumOf { elapsed(it, now) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Focused ${fmt(elapsed(s, now) - breakTime)}", color = FG)
                    Text("Breaks ${fmt(breakTime)}", color = ACCENT)
                }
                Spacer(Modifier.height(30.dp))
                Text("TIMELINE", color = MUTED, letterSpacing = 2.sp, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
            }
            items(s.segments, key = { it.id }) { seg ->
                val index = s.segments.filter { !it.isBreak }.map { it.lapId }.distinct().indexOf(seg.lapId).coerceAtLeast(0)
                Row(Modifier.fillMaxWidth().clickable(enabled = !seg.isBreak) { onRenameLap(seg.lapId, seg.label) }.padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(if (seg.isBreak) BREAK_COLOR else LAP_COLORS[index % LAP_COLORS.size], RoundedCornerShape(3.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(seg.label, color = FG, fontSize = 17.sp)
                        Text("${SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date(seg.start))} – ${SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date(seg.end ?: now))}", color = MUTED, fontSize = 12.sp)
                    }
                    Text(fmt(elapsed(seg, now)), color = FG)
                }
                HorizontalDivider(color = LINE, thickness = 0.5.dp)
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}
