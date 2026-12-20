package com.example.studychrono

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var screenVisible by mutableStateOf(false)
    override fun onStart() { super.onStart(); screenVisible = true }
    override fun onStop() { screenVisible = false; super.onStop() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { ChronoTheme { ChronoApp(store, screenVisible, onAwake = { awake ->
            if (awake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }, writeExport = { uri, data -> withContext(Dispatchers.IO) {
            contentResolver.openOutputStream(uri)?.use { it.write(data.toByteArray(Charsets.UTF_8)) }
                ?: error("Cannot open document")
        } }) } }
    }
}
private data class Route(val tab: Int, val detail: String?)
private data class Editor(val session: String, val lap: String?, val note: Boolean, val title: String, val value: String)

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable private fun ChronoApp(store: Store, screenVisible: Boolean, onAwake: (Boolean) -> Unit,
    writeExport: suspend (android.net.Uri, String) -> Unit) {
    val loaded = remember { store.load() }
    if (loaded.isFailure) {
        Column(Modifier.fillMaxSize().background(D.bg).systemBarsPadding().padding(D.s24), verticalArrangement = Arrangement.Center) {
            Text("History could not be read", color = D.text, fontSize = D.heading)
            Spacer(Modifier.height(D.s12)); Text("Chrono has not changed your stored records. Restart the app or restore a backup before continuing.", color = D.muted)
        }
        return
    }
    var sessions by remember { mutableStateOf(loaded.getOrThrow()) }
    var prefs by remember { mutableStateOf(store.preferences()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var editor by remember { mutableStateOf<Editor?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var focusMode by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var starredOnly by rememberSaveable { mutableStateOf(false) }
    var stopConfirm by remember { mutableStateOf(false) }
    var deleteConfirm by remember { mutableStateOf<String?>(null) }
    val active = sessions.firstOrNull { it.active() }
    val clock = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active?.id, screenVisible) {
        if (!screenVisible) return@LaunchedEffect
        while (true) { clock.longValue = System.currentTimeMillis(); delay(if (active != null) 100L else 1000L) }
    }
    val historyState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    fun feedback() { if (prefs.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    fun save(next: List<Session>) { store.save(next); sessions = next }
    fun update(s: Session) { save(sessions.map { if (it.id == s.id) s else it }) }
    fun changePrefs(p: Preferences) { prefs = p; store.savePreferences(p) }
    fun edit(s: Session, lap: String? = null, label: String = s.title, note: Boolean = false) {
        editor = Editor(s.id, lap, note, if (note) "Session notes" else if (lap == null) "Session name" else "Lap name", label)
    }
    fun start(title: String? = null) {
        if (sessions.any { it.active() }) { detail = null; tab = 0; return }
        feedback(); val t = System.currentTimeMillis(); clock.longValue = t
        val s = beginSession(t).let { if (title != null) it.copy(title = title) else it }
        save(listOf(s) + sessions); detail = null; tab = 0; focusMode = false
    }
    fun transition(transform: (Session, Long) -> Session) {
        val s = sessions.firstOrNull { it.active() } ?: return
        val t = System.currentTimeMillis(); clock.longValue = t
        val next = transform(s, t)
        if (next != s) { feedback(); update(next) }
    }
    fun finish() {
        transition { s, t -> s.finishAt(t) }; focusMode = false; stopConfirm = false
        scope.launch { snackbar.currentSnackbarData?.dismiss(); if (snackbar.showSnackbar("Session saved", "View history") == SnackbarResult.ActionPerformed) { tab = 1; detail = null } }
    }
    fun remove(s: Session) {
        if (s.active()) return
        detail = null; deleteConfirm = null; save(sessions.filterNot { it.id == s.id })
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar("Session deleted", "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed && sessions.none { it.id == s.id }) save(sessions + s)
        }
    }
    var exportData by rememberSaveable { mutableStateOf<String?>(null) }
    // Keep the pending export small: save IDs rather than the CSV in the Activity state bundle.
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val selection = exportData; exportData = null
        if (uri != null && selection != null) {
            val snapshot = sessions.filter { !it.active() && (selection == "all" || it.id == selection) }
            scope.launch {
                val result = runCatching { writeExport(uri, csv(snapshot, System.currentTimeMillis())) }
                snackbar.showSnackbar(if (result.isSuccess) "CSV exported" else "Export failed. Try another location.")
            }
        }
    }
    fun exportSessions(id: String = "all") { exportData = id; export.launch("Chrono-${java.time.LocalDate.now()}.csv") }
    DisposableEffect(prefs.awake, active?.id) { onAwake(prefs.awake && active != null); onDispose { onAwake(false) } }
    val route = Route(tab, detail?.takeIf { id -> sessions.any { it.id == id } })
    BackHandler(enabled = route.detail != null || tab != 0 || focusMode) {
        when { detail != null -> detail = null; tab != 0 -> tab = 0; else -> focusMode = false }
    }
    Column(Modifier.fillMaxSize().background(D.bg).systemBarsPadding().imePadding()) {
        SharedTransitionLayout(Modifier.weight(1f).fillMaxWidth()) {
            val sharedScope = this
            AnimatedContent(targetState = route, modifier = Modifier.fillMaxSize(), transitionSpec = {
                if (initialState.detail != null || targetState.detail != null) {
                    fadeIn(tween(D.content)) togetherWith fadeOut(tween(D.feedback))
                } else {
                    val forward = targetState.tab > initialState.tab
                    (fadeIn(tween(D.content)) + slideInHorizontally(D.settle()) { if (forward) it / D.enterDivisor else -it / D.enterDivisor }) togetherWith
                        (fadeOut(tween(D.feedback)) + slideOutHorizontally(D.settle()) { if (forward) -it / D.exitDivisor else it / D.exitDivisor })
                }
            }, label = "workspace") { page ->
                val visibility = this
                val shared: @Composable (String) -> Modifier = { id ->
                    with(sharedScope) { Modifier.sharedBounds(rememberSharedContentState("session:$id"), visibility,
                        boundsTransform = { _, _ -> D.settle() }, enter = fadeIn(tween(D.content)), exit = fadeOut(tween(D.content))) }
                }
                val selected = sessions.firstOrNull { it.id == page.detail }
                when {
                    selected != null -> DetailScreen(selected, shared(selected.id), onBack = { detail = null },
                        onRename = { edit(selected) }, onLap = { id, name -> edit(selected, id, name) },
                        onNote = { edit(selected, label = selected.note, note = true) }, onStar = { update(selected.copy(starred = !selected.starred)); feedback() },
                        onRepeat = { start(selected.title) }, onExport = { exportSessions(selected.id) }, onDelete = { deleteConfirm = selected.id }, canRepeat = active == null)
                    page.detail != null -> Box(Modifier.fillMaxSize().background(D.bg))
                    page.tab == 0 -> StopwatchScreen(active, sessions, clock, prefs, focusMode, onFocusMode = { focusMode = !focusMode },
                        onSettings = { settings = true }, onStart = { start(it) }, onRename = { active?.let { edit(it) } },
                        onRenameLap = { id, name -> active?.let { edit(it, id, name) } }, onNote = { active?.let { edit(it, label = it.note, note = true) } },
                        onLap = { transition { s, t -> s.nextLap(t) } }, onBreak = { transition { s, t -> s.toggleBreakAt(t) } }, onStop = { stopConfirm = true })
                    page.tab == 1 -> HistoryScreen(sessions, query, { query = it }, starredOnly, { starredOnly = it }, historyState, shared,
                        onOpen = { detail = it }, onNew = { tab = 0 }, onSettings = { settings = true }, onExport = { exportSessions() })
                    else -> InsightsScreen(sessions, clock, prefs, onSettings = { settings = true }, onHistory = { tab = 1 })
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.padding(horizontal = D.s12))
        AnimatedVisibility(route.detail == null && !(focusMode && tab == 0 && active != null),
            enter = expandVertically(D.settle()) + fadeIn(), exit = shrinkVertically(D.settle()) + fadeOut()) {
            Dock(tab, onSelect = { if (tab != it) { feedback(); tab = it; detail = null } })
        }
    }
    editor?.let { target ->
        var text by remember(target) { mutableStateOf(target.value) }
        ModalBottomSheet(onDismissRequest = { editor = null }, containerColor = D.surface, tonalElevation = D.zero) {
            Column(Modifier.fillMaxWidth().imePadding().padding(D.s24), verticalArrangement = Arrangement.spacedBy(D.s16)) {
                Text(target.title, color = D.text, fontSize = D.heading, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(text, { text = it.take(if (target.note) 4000 else 120) }, modifier = Modifier.fillMaxWidth(),
                    singleLine = !target.note, minLines = if (target.note) 4 else 1, maxLines = if (target.note) 8 else 1,
                    label = { Text(if (target.note) "Notes" else "Label") }, shape = D.r16)
                Row(horizontalArrangement = Arrangement.spacedBy(D.s8)) {
                    Action("Cancel", { editor = null }, Modifier.weight(1f))
                    Action("Save", {
                        sessions.firstOrNull { it.id == target.session }?.let { s ->
                            val value = text.trim(); update(when { target.note -> s.copy(note = value); target.lap != null -> s.renameLap(target.lap, value); else -> s.copy(title = value) })
                        }; editor = null
                    }, Modifier.weight(1f), primary = true, enabled = target.note || text.isNotBlank())
                }
            }
        }
    }
    if (settings) ModalBottomSheet(onDismissRequest = { settings = false }, containerColor = D.surface, tonalElevation = D.zero) {
        SettingsContent(prefs, ::changePrefs) { settings = false }
    }
    if (stopConfirm && active != null) AlertDialog(onDismissRequest = { stopConfirm = false }, title = { Text("Finish session?") },
        text = { Text("Your focus time, breaks and activity will be saved.") }, confirmButton = { TextButton(onClick = ::finish) { Text("Finish") } },
        dismissButton = { TextButton(onClick = { stopConfirm = false }) { Text("Keep studying") } }, containerColor = D.surface)
    deleteConfirm?.let { id -> AlertDialog(onDismissRequest = { deleteConfirm = null }, title = { Text("Delete session?") },
        text = { Text("This removes the session from history and insights. You can undo immediately afterward.") },
        confirmButton = { TextButton(onClick = { sessions.firstOrNull { it.id == id }?.let(::remove); deleteConfirm = null }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleteConfirm = null }) { Text("Cancel") } }, containerColor = D.surface) }
}
