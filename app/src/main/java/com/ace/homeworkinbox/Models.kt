package com.ace.homeworkinbox

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject

data class CheckItem(val text: String, val done: Boolean = false)

data class Task(
    val id: String,
    val title: String,
    val subject: String,
    val dueAt: Long?,
    val note: String,
    val done: Boolean,
    val priority: Int,
    val updatedAt: Long,
    val deleted: Boolean,
    val source: String?,
    val photo: String?,
    val dirty: Boolean,
    val syncKey: String,
    val repeat: String = "none",
    val remindMode: String = "default",
    val remindAt: Long? = null,
    val checklist: List<CheckItem> = emptyList()
)

fun encodeChecklist(list: List<CheckItem>): String {
    if (list.isEmpty()) return ""
    val arr = JSONArray()
    for (c in list) {
        val o = JSONObject()
        o.put("t", c.text)
        o.put("d", c.done)
        arr.put(o)
    }
    return arr.toString()
}

fun decodeChecklist(raw: String?): List<CheckItem> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<CheckItem>()
    try {
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("t", "").trim()
            if (text.isNotEmpty()) out.add(CheckItem(text, o.optBoolean("d", false)))
        }
    } catch (e: Exception) {
    }
    return out
}

data class SubjectInfo(val name: String, val color: Color)

val SUBJECTS: List<SubjectInfo> = listOf(
    SubjectInfo("Arabic", Color(0xFFF6A96B)),
    SubjectInfo("English", Color(0xFF6C8CFF)),
    SubjectInfo("Maths", Color(0xFF4FC3F7)),
    SubjectInfo("Physics", Color(0xFFFF8A5B)),
    SubjectInfo("Biology", Color(0xFF3DDC97)),
    SubjectInfo("Chemistry", Color(0xFFB388FF)),
    SubjectInfo("Social studies", Color(0xFFFFB454)),
    SubjectInfo("Religion", Color(0xFF5ED6C0)),
    SubjectInfo("French", Color(0xFFFF6B9A)),
    SubjectInfo("Other", Color(0xFF9AA4BC))
)

val SUBJECT_COLORS: List<Long> = listOf(
    0xFFF6A96BL, 0xFF6C8CFFL, 0xFF4FC3F7L, 0xFFFF8A5BL, 0xFF3DDC97L,
    0xFFB388FFL, 0xFFFFB454L, 0xFF5ED6C0L, 0xFFFF6B9AL, 0xFF9AA4BCL,
    0xFFFFD166L, 0xFF64D2FFL, 0xFFFF7A7AL, 0xFFA0E57CL
)

object SubjectStore {
    private var loaded = false
    private var custom by mutableStateOf<List<SubjectInfo>>(emptyList())

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        custom = read(context)
    }

    fun all(): List<SubjectInfo> = SUBJECTS + custom

    fun customList(): List<SubjectInfo> = custom

    fun isCustom(name: String): Boolean = custom.any { it.name.equals(name, ignoreCase = true) }

    fun color(name: String): Color {
        for (s in all()) {
            if (s.name.equals(name, ignoreCase = true)) return s.color
        }
        return Color(0xFF9AA4BC)
    }

    fun add(context: Context, rawName: String, argb: Int): String? {
        ensureLoaded(context)
        val name = rawName.trim()
        if (name.isEmpty()) return "Give the subject a name"
        if (name.length > 24) return "Keep the name under 24 characters"
        if (all().any { it.name.equals(name, ignoreCase = true) }) return "That subject already exists"
        val updated = custom + SubjectInfo(name, Color(argb))
        custom = updated
        write(context, updated)
        return null
    }

    fun remove(context: Context, name: String): Boolean {
        ensureLoaded(context)
        val updated = custom.filter { !it.name.equals(name, ignoreCase = true) }
        if (updated.size == custom.size) return false
        custom = updated
        write(context, updated)
        return true
    }

    private fun read(context: Context): List<SubjectInfo> {
        val raw = Prefs.customSubjects(context)
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<SubjectInfo>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val n = o.optString("n", "").trim()
                val c = o.optLong("c", 0xFF9AA4BCL)
                if (n.isNotEmpty()) out.add(SubjectInfo(n, Color(c.toInt())))
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun write(context: Context, list: List<SubjectInfo>) {
        val arr = JSONArray()
        for (s in list) {
            val o = JSONObject()
            o.put("n", s.name)
            o.put("c", s.color.toArgb().toLong() and 0xFFFFFFFFL)
            arr.put(o)
        }
        Prefs.setCustomSubjects(context, arr.toString())
    }
}

fun subjectColor(name: String): Color = SubjectStore.color(name)

fun guessSubject(title: String): String {
    val t = title.lowercase()
    for (s in SubjectStore.all()) {
        val n = s.name.lowercase()
        if (n != "other" && n.length >= 3 && t.contains(n)) return s.name
    }
    return when {
        t.contains("math") || t.contains("algebra") || t.contains("geometry") -> "Maths"
        t.contains("phys") -> "Physics"
        t.contains("bio") -> "Biology"
        t.contains("chem") -> "Chemistry"
        t.contains("arab") || t.contains("\u0639\u0631\u0628") -> "Arabic"
        t.contains("english") || t.contains("eng ") || t.endsWith(" eng") -> "English"
        t.contains("french") || t.contains("fran") -> "French"
        t.contains("social") || t.contains("history") || (t.contains("geo") && !t.contains("geometry")) -> "Social studies"
        t.contains("relig") || t.contains("islam") -> "Religion"
        else -> "Other"
    }
}
