package com.example.studychrono

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class Preferences(val goal: Int = 120, val haptics: Boolean = true, val awake: Boolean = false)
internal class Store(context: Context) {
    private val prefs = context.getSharedPreferences("studychrono", Context.MODE_PRIVATE)
    // Fail closed rather than silently overwriting an unreadable history.
    fun load(): Result<List<Session>> = runCatching {
        val arr = JSONArray(prefs.getString("sessions", "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i); val segs = o.getJSONArray("segments")
            Session(o.getString("id"), o.getString("title"), o.getLong("start"), o.nullableLong("end"),
                (0 until segs.length()).map { j ->
                    val p = segs.getJSONObject(j)
                    Segment(p.getString("id"), p.getString("lapId"), p.getString("label"), p.getBoolean("break"), p.getLong("start"), p.nullableLong("end"))
                }, o.optString("note", ""), o.optBoolean("starred", false))
        }
    }
    fun save(sessions: List<Session>) {
        val arr = JSONArray()
        sessions.forEach { s ->
            val o = JSONObject().put("id", s.id).put("title", s.title).put("start", s.start).put("end", s.end ?: JSONObject.NULL)
                .put("note", s.note).put("starred", s.starred)
            val segs = JSONArray()
            s.segments.forEach { p ->
                segs.put(JSONObject().put("id", p.id).put("lapId", p.lapId).put("label", p.label).put("break", p.isBreak).put("start", p.start).put("end", p.end ?: JSONObject.NULL))
            }
            arr.put(o.put("segments", segs))
        }
        prefs.edit().putString("sessions", arr.toString()).apply()
    }
    fun preferences() = Preferences(prefs.getInt("goal", 120).coerceIn(15, 720), prefs.getBoolean("haptics", true), prefs.getBoolean("awake", false))
    fun savePreferences(p: Preferences) { prefs.edit().putInt("goal", p.goal).putBoolean("haptics", p.haptics).putBoolean("awake", p.awake).apply() }
}
private fun JSONObject.nullableLong(key: String): Long? = if (isNull(key) || !has(key)) null else getLong(key)
