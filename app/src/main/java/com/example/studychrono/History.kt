package com.example.studychrono

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable internal fun HistoryScreen(sessions:List<Session>,query:String,onQuery:(String)->Unit,starredOnly:Boolean,onFilter:(Boolean)->Unit,
    listState:LazyListState,shared:@Composable (String)->Modifier,onOpen:(String)->Unit,onNew:()->Unit,onSettings:()->Unit,onExport:()->Unit) {
    val filtered=remember(sessions,query,starredOnly){filterHistory(sessions,query,starredOnly)}
    val completed=remember(sessions){sessions.filterNot{it.active()}}
    val groups=remember(filtered){filtered.groupBy{dayOf(it.start)}}
    Column(Modifier.fillMaxSize()) {
        TopBar("History","${completed.size} saved sessions",onSettings)
        Column(Modifier.fillMaxWidth().padding(horizontal=D.s24),verticalArrangement=Arrangement.spacedBy(D.s12)) {
            OutlinedTextField(query,onQuery,Modifier.fillMaxWidth(),singleLine=true,shape=D.r16,placeholder={Text("Search sessions or laps")},
                trailingIcon=if(query.isNotEmpty()) {{IconAction("close","Clear search",{onQuery("")})}} else null)
            Segmented(listOf("All sessions","Starred"),if(starredOnly) 1 else 0){onFilter(it==1)}
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("${filtered.size} results",color=D.muted,fontSize=D.caption,modifier=Modifier.weight(1f))
                TextButton(onClick=onExport,enabled=completed.isNotEmpty()){Text("Export all")}
            }
        }
        if(filtered.isEmpty()) Column(Modifier.weight(1f).fillMaxWidth().padding(D.s24),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
            Glyph("history",D.accent); Spacer(Modifier.height(D.s16))
            Text(if(completed.isEmpty()) "Your time starts here" else "No matching sessions",color=D.text,fontSize=D.heading,fontWeight=FontWeight.Medium)
            Spacer(Modifier.height(D.s8)); Text(if(completed.isEmpty()) "Finish a stopwatch to see its timeline here." else "Try a different search or filter.",color=D.muted,fontSize=D.small)
            Spacer(Modifier.height(D.s24)); Action(if(completed.isEmpty()) "Go to stopwatch" else "Clear filters",if(completed.isEmpty()) onNew else {{onQuery("");onFilter(false)}})
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=listState,contentPadding=PaddingValues(start=D.s24,end=D.s24,bottom=D.s24),verticalArrangement=Arrangement.spacedBy(D.s12)) {
            groups.forEach { (day,records) ->
                item(key="day:$day") { Section(dayTitle(day),"${duration(records.sumOf{it.focus(it.end ?: it.start)})} focus") }
                items(records,key={it.id}) { s ->
                    PressSurface({onOpen(s.id)},Modifier.fillMaxWidth().animateItem(placementSpec=D.settle()).then(shared(s.id))) { SummaryContent(s) }
                }
            }
        }
    }
}
private fun dayTitle(day:LocalDate):String=when(day){LocalDate.now()->"Today";LocalDate.now().minusDays(1)->"Yesterday";else->day.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))}
@Composable private fun SummaryContent(s:Session) {
    val now=s.end ?: s.start
    Column(Modifier.fillMaxWidth().padding(D.s16),verticalArrangement=Arrangement.spacedBy(D.s12)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(D.s8)) {
            Column(Modifier.weight(1f)) {
                Text(s.title,color=D.text,fontSize=D.label,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(clockLabel(s.start),color=D.muted,fontSize=D.caption)
            }
            if(s.starred) Text("★",color=D.accent,fontSize=D.label,modifier=Modifier.semantics{contentDescription="Starred"})
            Text(fmt(s.focus(now)),color=D.accent,fontSize=D.heading,style=D.digits); Glyph("next")
        }
        Timeline(s,now)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Text("${s.lapCount()} laps · ${duration(elapsed(s,now))} total",color=D.muted,fontSize=D.caption)
            Text("${duration(s.breakTime(now))} break",color=D.muted,fontSize=D.caption)
        }
        if(s.note.isNotBlank()) Text(s.note,color=D.muted,fontSize=D.small,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
@Composable internal fun DetailScreen(s:Session,shared:Modifier,onBack:()->Unit,onRename:()->Unit,onLap:(String,String)->Unit,
    onNote:()->Unit,onStar:()->Unit,onRepeat:()->Unit,onExport:()->Unit,onDelete:()->Unit,canRepeat:Boolean) {
    val now=s.end ?: s.start
    var selection by rememberSaveable(s.id){mutableStateOf<String?>(null)}
    var group by rememberSaveable(s.id){mutableIntStateOf(1)}
    val chosen=s.segments.firstOrNull{it.id==selection}
    val threshold=with(LocalDensity.current){D.dragThreshold.dp.toPx()}
    val back by rememberUpdatedState(onBack)
    var pull by remember{mutableFloatStateOf(0f)}
    val gestureScope=rememberCoroutineScope()
    var returnJob by remember{mutableStateOf<Job?>(null)}
    fun springBack() {
        returnJob?.cancel()
        returnJob=gestureScope.launch { animate(initialValue=pull,targetValue=0f,animationSpec=D.settle()) { value,_ -> pull=value } }
    }
    var revealStage by remember(s.id){mutableIntStateOf(-1)}
    LaunchedEffect(s.id){revealStage=0;delay(D.stagger);revealStage=1}
    // The animation starts from the exact last finger position; touching it again cancels the spring.
    Column(Modifier.fillMaxSize().offset{IntOffset(0,pull.roundToInt())}.padding(horizontal=D.s24)) {
        Box(Modifier.fillMaxWidth().height(D.detailHandle).pointerInput(s.id,threshold){detectVerticalDragGestures(
            onDragStart={returnJob?.cancel()},onDragCancel={springBack()},onDragEnd={if(pull>=threshold)back() else springBack()}
        ){change,delta->change.consume();pull=(pull+delta).coerceIn(0f,threshold*2)}}.semantics{contentDescription="Pull down to close session; or use History button"},contentAlignment=Alignment.Center) {
            Box(Modifier.width(D.s32).height(D.s4).clip(D.r8).background(D.outline))
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            PressSurface(onBack,quiet=true,modifier=Modifier.weight(1f)) { Row(verticalAlignment=Alignment.CenterVertically) {Glyph("back",D.accent);Text("History",color=D.accent,fontSize=D.body)} }
            TextButton(onClick=onStar){Text(if(s.starred) "★ Starred" else "☆ Star",color=if(s.starred)D.accent else D.muted)}
            var menu by remember{mutableStateOf(false)}
            Box { TextButton(onClick={menu=true}){Text("More")}; DropdownMenu(menu,{menu=false}) {
                DropdownMenuItem(text={Text("Export CSV")},onClick={menu=false;onExport()})
                DropdownMenuItem(text={Text("Delete session")},onClick={menu=false;onDelete()})
            } }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(D.s12),contentPadding=PaddingValues(bottom=D.s24)) {
            item(key="shared-header") {
                Panel(shared) {
                    Editable(s.title,onRename,true,Modifier.fillMaxWidth()); Text(dateLabel(s.start),color=D.muted,fontSize=D.caption)
                    Spacer(Modifier.height(D.s16)); Text("Focused time",color=D.muted,fontSize=D.small,modifier=Modifier.align(Alignment.CenterHorizontally));Readout(s.focus(now))
                    Spacer(Modifier.height(D.s16)); Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(D.s8)) {
                        Metric("Total",fmt(elapsed(s,now)),Modifier.weight(1f));Metric("Breaks",fmt(s.breakTime(now)),Modifier.weight(1f));Metric("Focus share",percent(s.focus(now),elapsed(s,now)),Modifier.weight(1f),D.accent)
                    }
                    Spacer(Modifier.height(D.s16));Timeline(s,now,selection,{selection=it;group=1},large=true)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(clockLabel(s.start),color=D.muted,fontSize=D.caption);Text(clockLabel(now),color=D.muted,fontSize=D.caption)}
                }
            }
            item(key="inspect") {
                // Stable height is not forced: the inspection card pushes the ledger down naturally.
                Column(Modifier.animateContentSize(D.settle())) {
                    AnimatedContent(chosen?.id,transitionSpec={fadeIn(tween(D.feedback)) togetherWith fadeOut(tween(D.feedback))},label="Selected interval") { id ->
                        val p=s.segments.firstOrNull{it.id==id}
                        if(p==null) Text("Tap or scrub the timeline to inspect an interval.",color=D.muted,fontSize=D.small)
                        else Panel { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(D.s12)) {
                            Box(Modifier.size(D.marker).clip(D.r8).background(s.color(p)))
                            Column(Modifier.weight(1f)){Text(p.label,color=D.text,fontSize=D.label);Text("${clockLabel(p.start)} – ${clockLabel(p.end ?: now)}",color=D.muted,fontSize=D.caption)}
                            Text(fmt(elapsed(p,now)),color=D.accent,style=D.digits);IconAction("close","Clear selection",{selection=null})
                        } }
                    }
                }
            }
            item(key="notes") { DetailReveal(revealStage>=0) { PressSurface(onNote,Modifier.fillMaxWidth()) { Column(Modifier.padding(D.s16)) {
                Text("Session notes",color=D.muted,fontSize=D.caption);Spacer(Modifier.height(D.s4));Text(s.note.ifBlank{"Add notes about this session"},color=D.text,fontSize=D.body)
            } } } }
            item(key="section") { DetailReveal(revealStage>=1) { Column(verticalArrangement=Arrangement.spacedBy(D.s8)) {
                Section("Breakdown","${s.lapCount()} laps · ${s.segments.count{it.isBreak}} breaks");Segmented(listOf("Laps","Intervals"),group){group=it;if(it==0)selection=null}
            } } }
            if(group==1) items(s.segments,key={"interval:${it.id}"}) { p ->
                Box(Modifier.animateItem(placementSpec=D.settle())) { LedgerRow(p.label,"${clockLabel(p.start)} – ${clockLabel(p.end ?: now)} · ${if(p.isBreak) "Break" else "Focus"}",fmt(elapsed(p,now)),s.color(p),
                    onClick={selection=if(selection==p.id)null else p.id},selected=selection==p.id,onEdit=if(p.isBreak)null else {{onLap(p.lapId,p.label)}}) }
            } else items(s.laps(now),key={"lap:${it.id}"}) { lap ->
                val p=s.segments.first{it.lapId==lap.id && !it.isBreak}
                Box(Modifier.animateItem(placementSpec=D.settle())) {LedgerRow(lap.label,"${lap.parts} focus ${if(lap.parts==1)"interval" else "intervals"}",fmt(lap.millis),s.color(p),onClick={onLap(lap.id,lap.label)})}
            }
        }
        Action(if(canRepeat) "Start another session" else "Stopwatch already running",onRepeat,Modifier.fillMaxWidth().padding(vertical=D.s8),primary=true,enabled=canRepeat)
    }
}
@Composable private fun DetailReveal(shown:Boolean,content:@Composable ()->Unit) {
    // A bounded, one-time hierarchy reveal. No interaction is disabled during it.
    val opacity by animateFloatAsState(if(shown)1f else .55f,D.quick(),label="Section reveal")
    val shift by animateDpAsState(if(shown)D.zero else D.s8,D.quick(),label="Section settle")
    Box(Modifier.graphicsLayer{alpha=opacity;translationY=shift.toPx()}){content()}
}
