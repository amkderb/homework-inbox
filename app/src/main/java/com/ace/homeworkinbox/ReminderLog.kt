package com.ace.homeworkinbox

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ReminderEntry(
    val at: Long,
    val title: String,
    val subject: String,
    val kind: String,
    val missed: Boolean
)

object ReminderLog {
    fun add(context: Context, entry: ReminderEntry) {
        val list = all(context).toMutableList()
        list.add(0, entry)
        while (list.size > 40) list.removeAt(list.size - 1)
        save(context, list)
    }

    fun all(context: Context): List<ReminderEntry> {
        val raw = Prefs.reminderLog(context)
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<ReminderEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    ReminderEntry(
                        at = o.optLong("at", 0L),
                        title = o.optString("title", ""),
                        subject = o.optString("subject", ""),
                        kind = o.optString("kind", "due"),
                        missed = o.optBoolean("missed", false)
                    )
                )
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun clear(context: Context) {
        Prefs.setReminderLog(context, "")
        Prefs.setMissedKeys(context, emptySet())
    }

    fun logMissedOnce(context: Context, t: Task, now: Long) {
        val due = t.dueAt ?: return
        val key = t.id + ":" + due
        val keys = Prefs.missedKeys(context)
        if (keys.contains(key)) return
        Prefs.setMissedKeys(context, keys + key)
        add(context, ReminderEntry(now, t.title, t.subject, "missed", true))
    }

    fun kindLabel(kind: String): String = when (kind) {
        "eve" -> "Evening before"
        "due" -> "Morning of"
        "soon" -> "Before due"
        "now" -> "Due now"
        "snooze" -> "Snooze"
        "custom" -> "Custom reminder"
        "digest" -> "Daily summary"
        "evening" -> "Evening check"
        "exam" -> "Exam reminder"
        "missed" -> "Missed reminder"
        else -> "Reminder"
    }

    private fun save(context: Context, list: List<ReminderEntry>) {
        val arr = JSONArray()
        for (e in list) {
            val o = JSONObject()
            o.put("at", e.at)
            o.put("title", e.title)
            o.put("subject", e.subject)
            o.put("kind", e.kind)
            o.put("missed", e.missed)
            arr.put(o)
        }
        Prefs.setReminderLog(context, arr.toString())
    }
}
