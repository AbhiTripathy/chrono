package com.example.studychrono

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun fmt(ms: Long, tenths: Boolean = false): String {
    val n = ms.coerceAtLeast(0); val s = n / 1000
    val base = if (s >= 3600) "%d:%02d:%02d".format(Locale.ROOT, s/3600, s/60%60, s%60) else "%02d:%02d".format(Locale.ROOT, s/60, s%60)
    return if (tenths) "$base.${n/100%10}" else base
}
internal fun duration(ms: Long): String = if (ms >= 3600000) "${ms/3600000}h ${ms/60000%60}m" else if (ms >= 60000) "${ms/60000}m" else "${ms.coerceAtLeast(0)/1000}s"
internal fun dateLabel(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a"))
internal fun clockLabel(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a"))
internal fun Session.color(p: Segment): Color = if (p.isBreak) D.breakColor else D.laps[segments.filterNot { it.isBreak }.map { it.lapId }.distinct().indexOf(p.lapId).coerceAtLeast(0)%D.laps.size]

@Composable internal fun Glyph(kind: String, color: Color = D.muted, modifier: Modifier = Modifier) {
    Canvas(modifier.size(D.s24)) {
        val w=size.width; val h=size.height; val stroke=D.hairline.toPx()*2
        fun line(x:Float,y:Float,a:Float,b:Float) = drawLine(color,Offset(w*x,h*y),Offset(w*a,h*b),stroke,StrokeCap.Round)
        fun circle(x:Float,y:Float,r:Float) = drawCircle(color,w*r,Offset(w*x,h*y),style=Stroke(stroke))
        when(kind) {
            "clock" -> { circle(.5f,.57f,.32f); line(.4f,.12f,.6f,.12f); line(.5f,.12f,.5f,.25f); line(.5f,.57f,.65f,.42f) }
            "history" -> { drawArc(color,-90f,305f,false,Offset(w*.17f,h*.17f),Size(w*.66f,h*.66f),style=Stroke(stroke,cap=StrokeCap.Round)); line(.13f,.22f,.13f,.48f); line(.13f,.48f,.36f,.48f); line(.5f,.3f,.5f,.52f); line(.5f,.52f,.66f,.64f) }
            "insights" -> { line(.22f,.8f,.22f,.56f); line(.5f,.8f,.5f,.23f); line(.78f,.8f,.78f,.4f) }
            "settings" -> { line(.17f,.3f,.83f,.3f); line(.17f,.7f,.83f,.7f); drawCircle(color,w*.09f,Offset(w*.38f,h*.3f)); drawCircle(color,w*.09f,Offset(w*.65f,h*.7f)) }
            "back" -> { line(.64f,.22f,.35f,.5f); line(.35f,.5f,.64f,.78f) }
            "next" -> { line(.36f,.22f,.65f,.5f); line(.65f,.5f,.36f,.78f) }
            "edit" -> { line(.25f,.75f,.72f,.28f); line(.25f,.75f,.43f,.72f); line(.25f,.75f,.28f,.57f) }
            "plus" -> { line(.5f,.22f,.5f,.78f); line(.22f,.5f,.78f,.5f) }
            "focus" -> { line(.18f,.38f,.18f,.18f); line(.18f,.18f,.38f,.18f); line(.62f,.18f,.82f,.18f); line(.82f,.18f,.82f,.38f); line(.82f,.62f,.82f,.82f); line(.82f,.82f,.62f,.82f); line(.38f,.82f,.18f,.82f); line(.18f,.82f,.18f,.62f) }
            "close" -> { line(.25f,.25f,.75f,.75f); line(.25f,.75f,.75f,.25f) }
        }
    }
}
@Composable internal fun IconAction(kind: String, description: String, onClick: () -> Unit, selected: Boolean = false) {
    PressSurface(onClick, Modifier.size(D.touch).semantics { contentDescription = description }, selected=selected, quiet=true) {
        Glyph(kind, if(selected) D.accent else D.muted, Modifier.align(Alignment.Center))
    }
}
@Composable internal fun TopBar(title: String, sub: String, onSettings: () -> Unit, extra: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal=D.s24,vertical=D.s8),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontSize=D.title, fontWeight=FontWeight.SemiBold, color=D.text); Text(sub,fontSize=D.caption,color=D.muted) }
        extra(); IconAction("settings","Settings",onSettings)
    }
}
@Composable internal fun Dock(tab: Int, onSelect: (Int)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal=D.s16,vertical=D.s8).clip(D.r24).background(D.surface).border(D.hairline,D.outline,D.r24).padding(D.s4)) {
        val width=maxWidth/3
        val offset by animateDpAsState(width*tab,D.settle(),label="Dock selection position")
        Box(Modifier.offset(x=offset).width(width).height(D.dockHeight).clip(D.r24).background(D.accentSoft))
        Row(Modifier.fillMaxWidth()) {
            listOf("Stopwatch" to "clock","History" to "history","Insights" to "insights").forEachIndexed { i,(label,icon) ->
                val tone by animateColorAsState(if(tab==i) D.accent else D.muted,D.quick(),label="Dock selection color")
                PressSurface({onSelect(i)},Modifier.weight(1f).height(D.dockHeight).semantics { selected=tab==i },quiet=true,role=Role.Tab) {
                    Column(Modifier.align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally) { Glyph(icon,tone); Text(label,color=tone,fontSize=D.caption,maxLines=1) }
                }
            }
        }
    }
}
@Composable internal fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.()->Unit) {
    Column(modifier.fillMaxWidth().clip(D.r24).background(D.surface).border(D.hairline,D.outline,D.r24).padding(D.s16),content=content)
}
@Composable internal fun Section(title:String, trailing:String="") {
    Row(Modifier.fillMaxWidth().padding(vertical=D.s4),verticalAlignment=Alignment.CenterVertically) {
        Text(title,color=D.text,fontSize=D.label,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
        if(trailing.isNotEmpty()) Text(trailing,color=D.muted,fontSize=D.caption)
    }
}
@Composable internal fun Editable(label:String, onClick:()->Unit, large:Boolean=false, modifier:Modifier=Modifier) {
    PressSurface(onClick,modifier,quiet=true) {
        Row(Modifier.padding(horizontal=D.s4,vertical=D.s8),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(D.s8)) {
            Text(label,color=D.text,fontSize=if(large) D.heading else D.body,fontWeight=if(large) FontWeight.SemiBold else FontWeight.Medium,modifier=Modifier.weight(1f,fill=false),maxLines=2,overflow=TextOverflow.Ellipsis)
            Glyph("edit",D.muted)
        }
    }
}
@Composable internal fun Readout(value:Long,tenths:Boolean=false) {
    val text=fmt(value,tenths)
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        val size=minOf(D.time.value,maxWidth.value/(text.length*D.digitWidthFactor)).sp
        Text(text,color=D.text,fontSize=size,style=D.digits,maxLines=1,softWrap=false)
    }
}
@Composable internal fun Metric(label:String,value:String,modifier:Modifier=Modifier,tone:Color=D.text) {
    Column(modifier,verticalArrangement=Arrangement.spacedBy(D.s4)) {
        Text(label,color=D.muted,fontSize=D.caption); Text(value,color=tone,fontSize=D.label,fontWeight=FontWeight.Medium,style=D.digits,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
@Composable internal fun GoalBar(sessions:List<Session>,clock:LongState,prefs:Preferences,modifier:Modifier=Modifier) {
    val now by remember(clock) { derivedStateOf { clock.longValue/1000*1000 } }
    val today=dayOf(now)
    val closed=remember(sessions){sessions.filterNot{it.active()}}
    val active=remember(sessions){sessions.filter{it.active()}}
    val past=remember(closed,today){dayTotal(closed,today,now).focus}
    val total=past+remember(active,now){dayTotal(active,today,now).focus}
    val ratio=(total/(prefs.goal*60000f)).coerceIn(0f,1f)
    Column(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(D.s8)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text("Today's focus",color=D.muted,fontSize=D.small); Text("${duration(total)} / ${duration(prefs.goal*60000L)}",color=D.text,fontSize=D.small,style=D.digits)
        }
        // Real progress is continuous, not re-animated on every clock tick.
        Box(Modifier.fillMaxWidth().height(D.s8).clip(D.r8).background(D.raised)) { Box(Modifier.fillMaxWidth(ratio).fillMaxHeight().background(D.accent)) }
    }
}
@Composable internal fun Timeline(s:Session,now:Long,selectedId:String?=null,onSelect:((String)->Unit)?=null,large:Boolean=false) {
    val durations=s.segments.map { elapsed(it,now) }; val total=durations.sum()
    val currentSession by rememberUpdatedState(s); val currentNow by rememberUpdatedState(now); val callback by rememberUpdatedState(onSelect)
    val interactive=if(onSelect!=null) Modifier.pointerInput(s.id) { detectTapGestures { p -> segmentAt(currentSession,currentNow,p.x/size.width.coerceAtLeast(1))?.let { callback?.invoke(it.id) } } }
        .pointerInput(s.id) { detectHorizontalDragGestures(onDragStart={ p -> segmentAt(currentSession,currentNow,p.x/size.width.coerceAtLeast(1))?.let { callback?.invoke(it.id) } }) { change,_ ->
            change.consume(); segmentAt(currentSession,currentNow,change.position.x/size.width.coerceAtLeast(1))?.let { callback?.invoke(it.id) }
        } } else Modifier
    Canvas(Modifier.fillMaxWidth().height(if(large) D.touch else D.timeline).then(interactive).semantics {
        contentDescription="Timeline: ${s.lapCount()} laps, ${duration(s.focus(now))} focus and ${duration(s.breakTime(now))} breaks. ${if(onSelect!=null) "Select an activity below to inspect it." else ""}"
    }) {
        val barHeight=if(large) D.timelineLarge.toPx() else size.height
        val top=(size.height-barHeight)/2
        drawRoundRect(D.raised,Offset(0f,top),Size(size.width,barHeight),androidx.compose.ui.geometry.CornerRadius(D.s4.toPx()))
        if(total>0) {
            var left=0f; var cursor:Float?=null
            val mask=Path().apply { addRoundRect(RoundRect(Rect(0f,top,size.width,top+barHeight),CornerRadius(D.s4.toPx()))) }
            clipPath(mask) {
                s.segments.forEachIndexed { i,p ->
                    val w=(durations[i].toDouble()/total*size.width).toFloat()
                    if(w>0) {
                        drawRect(s.color(p),Offset(left,top),Size(w,barHeight),alpha=if(selectedId==null||selectedId==p.id) 1f else .45f)
                        if(p.id==selectedId) cursor=left+w/2
                    }; left+=w
                }
            }
            cursor?.let { x ->
                drawLine(D.text,Offset(x,0f),Offset(x,size.height),D.hairline.toPx()*2,StrokeCap.Round)
                drawCircle(D.text,D.s4.toPx(),Offset(x,top))
            }
        }
    }
}
@Composable internal fun Segmented(options:List<String>,selected:Int,onSelect:(Int)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().clip(D.r16).background(D.bg).border(D.hairline,D.outline,D.r16).padding(D.s4)) {
        val w=maxWidth/options.size; val x by animateDpAsState(w*selected,D.settle(),label="Selection indicator")
        Box(Modifier.offset(x=x).width(w).height(D.touch).clip(D.r12).background(D.raised))
        Row { options.forEachIndexed { i,label -> PressSurface({onSelect(i)},Modifier.weight(1f).semantics { this.selected=selected==i },quiet=true,role=Role.Tab) {
            Text(label,Modifier.align(Alignment.Center),color=if(selected==i) D.accent else D.muted,fontSize=D.small,fontWeight=FontWeight.Medium)
        } } }
    }
}
@Composable internal fun StopwatchScreen(active:Session?,sessions:List<Session>,clock:LongState,prefs:Preferences,focusMode:Boolean,onFocusMode:()->Unit,
    onSettings:()->Unit,onStart:(String?)->Unit,onRename:()->Unit,onRenameLap:(String,String)->Unit,onNote:()->Unit,onLap:()->Unit,onBreak:()->Unit,onStop:()->Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Chrono",if(active==null) "A little time, well spent." else if(active.current()?.isBreak==true) "Taking a break" else "Session in progress",onSettings) {
            if(active!=null) IconAction(if(focusMode) "close" else "focus",if(focusMode) "Exit focus view" else "Enter focus view",onFocusMode,focusMode)
        }
        AnimatedContent(active, modifier=Modifier.weight(1f),contentKey={ it?.id },transitionSpec={ fadeIn(tween(D.content)) togetherWith fadeOut(tween(D.feedback)) },label="Session workspace") { shown ->
            if(shown==null) IdleScreen(sessions,clock,prefs,onStart)
            else ActiveScreen(shown,sessions,clock,prefs,focusMode,onRename,onRenameLap,onNote,onLap,onBreak,onStop)
        }
    }
}
@Composable private fun IdleScreen(sessions:List<Session>,clock:LongState,prefs:Preferences,onStart:(String?)->Unit) {
    val recent=remember(sessions) { sessions.filterNot { it.active() }.sortedByDescending { it.start }.map { it.title }.distinct().take(4) }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(D.s24),verticalArrangement=Arrangement.spacedBy(D.s16)) {
        item { Panel { GoalBar(sessions,clock,prefs) } }
        item { Panel {
            Column(Modifier.fillMaxWidth().padding(vertical=D.s16),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(D.s12)) {
                Box(Modifier.size(D.s48).clip(CircleShape).background(D.accentSoft),contentAlignment=Alignment.Center) { Glyph("clock",D.accent) }
                Text("Ready to focus?",color=D.text,fontSize=D.heading,fontWeight=FontWeight.SemiBold)
                Readout(0L); Text("Track your work, not the clock.",color=D.muted,fontSize=D.small)
            }
            Action("Start session",{onStart(null)},Modifier.fillMaxWidth(),primary=true)
        } }
        if(recent.isNotEmpty()) { item { Section("Pick up a subject","New session") }; items(recent,key={it}) { title ->
            PressSurface({onStart(title)},Modifier.fillMaxWidth().animateItem(placementSpec=D.settle())) {
                Row(Modifier.padding(D.s16),verticalAlignment=Alignment.CenterVertically) { Text(title,color=D.text,modifier=Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis); Glyph("plus",D.accent) }
            }
        } } else item { Text("Your sessions stay on this device. Add laps when you change activities; take breaks whenever you need.",color=D.muted,fontSize=D.small) }
    }
}
@Composable private fun ActiveScreen(s:Session,sessions:List<Session>,clock:LongState,prefs:Preferences,focusMode:Boolean,onRename:()->Unit,onRenameLap:(String,String)->Unit,onNote:()->Unit,onLap:()->Unit,onBreak:()->Unit,onStop:()->Unit) {
    val p=s.current() ?: return; val isBreak=p.isBreak
    var group by rememberSaveable(s.id) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(horizontal=D.s24)) {
        if(focusMode) {
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical=D.s16),verticalArrangement=Arrangement.spacedBy(D.s16),horizontalAlignment=Alignment.CenterHorizontally) {
                    Editable(s.title,onRename,true,Modifier.fillMaxWidth())
                    LiveTimer(s,clock,onRenameLap)
                    Text("Focus view · tap the expand icon to return",color=D.muted,fontSize=D.caption)
                }
            }
        } else LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(D.s12),contentPadding=PaddingValues(bottom=D.s16)) {
            item(key="timer") {
                Editable(s.title,onRename,true,Modifier.fillMaxWidth())
                LiveTimer(s,clock,onRenameLap)
            }
            run {
                item(key="goal") { Panel { GoalBar(sessions,clock,prefs) } }
                item(key="ledger") { Section("Activity","${s.lapCount()} laps"); Segmented(listOf("Laps","Intervals"),group){group=it} }
                if(group==0) items(s.laps(s.start).asReversed(),key={"lap:${it.id}"}) { lap ->
                    Box(Modifier.animateItem(placementSpec=D.settle())) { LiveLapRow(s,lap.id,clock,onRenameLap) }
                } else items(s.segments.asReversed(),key={"interval:${it.id}"}) { part ->
                    Box(Modifier.animateItem(placementSpec=D.settle())) { LiveInterval(s,part,clock,onRenameLap) }
                }
                item(key="note") { PressSurface(onNote,Modifier.fillMaxWidth()) { Column(Modifier.padding(D.s16)) { Text("Session notes",color=D.muted,fontSize=D.caption); Text(s.note.ifBlank { "Add a thought or reminder" },color=D.text,maxLines=3,overflow=TextOverflow.Ellipsis) } } }
            }
        }
        val breakWeight by animateFloatAsState(if(isBreak) 1.65f else 1.1f,D.settle(),label="Break action emphasis")
        val lapWeight by animateFloatAsState(if(isBreak) .85f else 1.4f,D.settle(),label="Lap action emphasis")
        Row(Modifier.fillMaxWidth().padding(vertical=D.s8),horizontalArrangement=Arrangement.spacedBy(D.s8)) {
            Action("Finish",onStop,Modifier.weight(1f)); Action(if(isBreak) "Stop break" else "Break",onBreak,Modifier.weight(breakWeight),primary=isBreak); Action("Lap",onLap,Modifier.weight(lapWeight),primary=!isBreak,enabled=!isBreak)
        }
    }
}
@Composable private fun LiveTimer(s:Session,clock:LongState,onRenameLap:(String,String)->Unit) {
    val p=s.current() ?: return; val isBreak=p.isBreak
    val fill by animateColorAsState(if(isBreak) D.raised else D.surface,D.settle(),label="Timer state surface")
    val indicator by animateColorAsState(if(isBreak) D.breakColor else D.accent,D.settle(),label="Timer state indicator")
    Column(Modifier.fillMaxWidth().clip(D.r24).background(fill).border(D.hairline,D.outline,D.r24).padding(D.s16),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(D.s8)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(D.s8)) {
            Box(Modifier.size(D.marker).clip(CircleShape).background(indicator)); Text(if(isBreak) "Break in progress" else "Focusing · lap ${s.lapCount()}",color=indicator,fontSize=D.small)
        }
        if(!isBreak) Editable(p.label,{onRenameLap(p.lapId,p.label)}) else {
            val interrupted=s.segments.lastOrNull { !it.isBreak }; Text("${interrupted?.label.orEmpty()} is paused",color=D.muted,fontSize=D.small,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        LiveReadout(s,p,clock)
        LiveSummary(s,clock)
    }
}
@Composable private fun LiveReadout(s:Session,p:Segment,clock:LongState) {
    val now=clock.longValue
    Readout(if(p.isBreak) elapsed(p,now) else s.segments.filter { !it.isBreak && it.lapId==p.lapId }.sumOf { elapsed(it,now) },true)
}
@Composable private fun LiveSummary(s:Session,clock:LongState) {
    val now by remember(clock) { derivedStateOf { clock.longValue/1000*1000 } }
    Text("Total elapsed · ${fmt(elapsed(s,now))}",color=D.muted,fontSize=D.small,style=D.digits)
    Spacer(Modifier.height(D.s8)); Timeline(s,now)
    Row(Modifier.fillMaxWidth().padding(top=D.s8),horizontalArrangement=Arrangement.spacedBy(D.s12)) {
        Metric("Focus",fmt(s.focus(now)),Modifier.weight(1f),D.accent); Metric("Breaks",fmt(s.breakTime(now)),Modifier.weight(1f))
        Metric("Focus share",percent(s.focus(now),elapsed(s,now)),Modifier.weight(1f))
    }
}
internal fun percent(part:Long,total:Long)=if(total<=0) "—" else "${(part.toDouble()/total*100).toInt().coerceIn(0,100)}%"
@Composable private fun LiveLapRow(s:Session,id:String,clock:LongState,onRename:(String,String)->Unit) {
    val now by remember(clock) { derivedStateOf { clock.longValue/1000*1000 } }; val lap=s.laps(now).firstOrNull { it.id==id } ?: return
    val p=s.segments.first { it.lapId==id && !it.isBreak }
    val current=s.current(); val isCurrent=current?.lapId==id; val paused=current?.isBreak==true && s.segments.lastOrNull{!it.isBreak}?.lapId==id
    LedgerRow(lap.label,if(isCurrent) "In progress" else if(paused) "Paused for break" else if(lap.parts>1) "${lap.parts} focus intervals" else "Focus",fmt(lap.millis),s.color(p),onClick={onRename(id,lap.label)},selected=isCurrent)
}
@Composable private fun LiveInterval(s:Session,p:Segment,clock:LongState,onRename:(String,String)->Unit) {
    val now by remember(clock) { derivedStateOf { clock.longValue/1000*1000 } }
    LedgerRow(p.label,if(p.end==null) "In progress" else if(p.isBreak) "Break" else "Focus",fmt(elapsed(p,now)),s.color(p),onClick=if(p.isBreak) null else {{onRename(p.lapId,p.label)}},selected=p.end==null)
}
@Composable internal fun LedgerRow(label:String,sub:String,time:String,tone:Color,onClick:(()->Unit)?=null,selected:Boolean=false,onEdit:(()->Unit)?=null) {
    val content:@Composable ()->Unit={ Row(Modifier.fillMaxWidth().padding(D.s12),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(D.s12)) {
        Box(Modifier.width(D.s4).height(D.s32).clip(D.r8).background(tone)); Column(Modifier.weight(1f)) { Text(label,color=D.text,fontSize=D.body,maxLines=2,overflow=TextOverflow.Ellipsis); Text(sub,color=D.muted,fontSize=D.caption) }
        Text(time,color=D.text,fontSize=D.body,style=D.digits); if(onEdit!=null) IconAction("edit","Edit $label",onEdit)
    } }
    if(onClick!=null) PressSurface(onClick,Modifier.fillMaxWidth(),selected=selected) { content() } else Box(Modifier.fillMaxWidth().clip(D.r16).background(if(selected) D.accentSoft else D.surface)) { content() }
}
