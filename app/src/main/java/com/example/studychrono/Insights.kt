package com.example.studychrono

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable internal fun InsightsScreen(sessions:List<Session>,clock:LongState,prefs:Preferences,onSettings:()->Unit,onHistory:()->Unit) {
    val now by remember(clock){derivedStateOf{clock.longValue/1000*1000}}
    val today=dayOf(now)
    var selectedDay by rememberSaveable{mutableStateOf<String?>(null)}
    val days=remember(sessions,now){(6 downTo 0).map{dayTotal(sessions,today.minusDays(it.toLong()),now)}}
    val selected=days.firstOrNull{it.day.toString()==selectedDay} ?: days.last()
    val weekFocus=days.sumOf{it.focus};val weekBreak=days.sumOf{it.breaks}
    val subjects=remember(sessions,now,selected.day){sessions.groupBy{it.title}.map{(title,records)->title to dayTotal(records,selected.day,now).focus}.filter{it.second>0}.sortedByDescending{it.second}}
    Column(Modifier.fillMaxSize()) {
        TopBar("Insights","Your time, made visible",onSettings)
        LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(D.s24),verticalArrangement=Arrangement.spacedBy(D.s16)) {
            item { Panel { GoalBar(sessions,clock,prefs) } }
            item { Panel {
                Section("Last 7 days", "Local time")
                Spacer(Modifier.height(D.s8));Text(duration(weekFocus),color=D.text,fontSize=D.title,fontWeight=FontWeight.SemiBold,style=D.digits);Text("Focused across ${days.count{it.focus>0}} days",color=D.muted,fontSize=D.caption)
                Spacer(Modifier.height(D.s16))
                val ceiling=maxOf(days.maxOf{it.focus+it.breaks},prefs.goal*60000L,1L)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(D.s4)) {
                    days.forEach { day ->
                        val chosen=day.day==selected.day
                        val tone by animateColorAsState(if(chosen) D.accentSoft else D.bg,D.quick(),label="Day selection")
                        PressSurface({selectedDay=day.day.toString()},Modifier.weight(1f).semantics{contentDescription="${day.day}: ${duration(day.focus)} focus, ${duration(day.breaks)} break"},quiet=true) {
                            Column(Modifier.fillMaxWidth().clip(D.r12).background(tone).padding(vertical=D.s8),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(D.s8)) {
                                Box(Modifier.height(D.chart).width(D.s16),contentAlignment=Alignment.BottomCenter) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth().clip(D.r8).background(D.raised))
                                    Column(Modifier.fillMaxWidth().fillMaxHeight(((day.focus+day.breaks).toFloat()/ceiling).coerceIn(0f,1f)).clip(D.r8)) {
                                        val total=day.focus+day.breaks
                                        if(day.breaks>0) Box(Modifier.fillMaxWidth().weight(day.breaks.toFloat()/total).background(D.breakColor))
                                        if(day.focus>0) Box(Modifier.fillMaxWidth().weight(day.focus.toFloat()/total).background(D.accent))
                                    }
                                }
                                Text(day.day.format(DateTimeFormatter.ofPattern("EEE")).take(2),color=if(chosen)D.accent else D.muted,fontSize=D.caption)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(D.s16));Row(horizontalArrangement=Arrangement.spacedBy(D.s12)) {Metric("Focus",duration(weekFocus),Modifier.weight(1f),D.accent);Metric("Breaks",duration(weekBreak),Modifier.weight(1f));Metric("Daily avg",duration(weekFocus/7),Modifier.weight(1f))}
            } }
            item { Panel {
                Section(if(selected.day==today)"Today" else selected.day.format(DateTimeFormatter.ofPattern("EEEE, d MMM")),if(selected.focus>=prefs.goal*60000L)"Goal met" else "")
                Spacer(Modifier.height(D.s12));Row(horizontalArrangement=Arrangement.spacedBy(D.s12)) {Metric("Focus",duration(selected.focus),Modifier.weight(1f),D.accent);Metric("Breaks",duration(selected.breaks),Modifier.weight(1f));Metric("Focus share",percent(selected.focus,selected.focus+selected.breaks),Modifier.weight(1f))}
            } }
            item { Section("By subject","Selected day") }
            if(subjects.isEmpty()) item {Text("No focused time on this day yet.",color=D.muted,fontSize=D.small)}
            items(subjects,key={it.first}) { (label,ms) ->
                Panel(Modifier.animateItem()) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(D.s8)){Text(label,color=D.text,fontSize=D.body,modifier=Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis);Text(duration(ms),color=D.text,style=D.digits)}
                    Spacer(Modifier.height(D.s8));Box(Modifier.fillMaxWidth().height(D.s8).clip(D.r8).background(D.raised)){Box(Modifier.fillMaxHeight().fillMaxWidth((ms.toDouble()/selected.focus.coerceAtLeast(1)).toFloat().coerceIn(0f,1f)).background(D.accent))}
                }
            }
            item {Action("Browse sessions",onHistory,Modifier.fillMaxWidth())}
        }
    }
}
@Composable internal fun SettingsContent(prefs:Preferences,onChange:(Preferences)->Unit,onDone:()->Unit) {
    var slider by remember(prefs.goal){mutableFloatStateOf(prefs.goal.toFloat())}
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(D.s24),verticalArrangement=Arrangement.spacedBy(D.s16)) {
        Text("Preferences",color=D.text,fontSize=D.heading,fontWeight=FontWeight.SemiBold)
        Column {Section("Daily focus goal",duration(slider.toLong()*60000L));Slider(slider,{slider=it},valueRange=15f..720f,steps=46,onValueChangeFinished={onChange(prefs.copy(goal=(slider.toInt()/15*15).coerceIn(15,720)))})
            Row(horizontalArrangement=Arrangement.spacedBy(D.s8)){listOf(60,120,240).forEach{minutes->Action("${minutes/60}h",{onChange(prefs.copy(goal=minutes))},Modifier.weight(1f),primary=prefs.goal==minutes)}} }
        HorizontalDivider(color=D.outline)
        SettingRow("Keep screen awake","While a stopwatch is running",prefs.awake){onChange(prefs.copy(awake=it))}
        SettingRow("Haptic feedback","On key session actions",prefs.haptics){onChange(prefs.copy(haptics=it))}
        Text("Your records are stored locally. Export from History to keep a portable copy.",color=D.muted,fontSize=D.caption)
        Action("Done",onDone,Modifier.fillMaxWidth(),primary=true)
    }
}
@Composable private fun SettingRow(title:String,sub:String,checked:Boolean,onToggle:(Boolean)->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(D.s12)) {
        Column(Modifier.weight(1f)){Text(title,color=D.text,fontSize=D.body);Text(sub,color=D.muted,fontSize=D.small)};Switch(checked,onToggle)
    }
}
