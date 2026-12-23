package com.ace.homeworkinbox

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object Backup {
    fun toJson(context: Context, tasks: List<Task>): String {
        SubjectStore.ensureLoaded(context)
        val root = JSONObject()
        root.put("app", "Homework Inbox")
        root.put("version", APP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        val arr = JSONArray()
        for (t in tasks) {
            if (t.deleted) continue
            val o = JSONObject()
            o.put("id", t.id)
            o.put("title", t.title)
            o.put("subject", t.subject)
            if (t.dueAt == null) o.put("dueAt", JSONObject.NULL) else o.put("dueAt", t.dueAt)
            o.put("note", t.note)
            o.put("done", t.done)
            o.put("priority", t.priority)
            o.put("updatedAt", t.updatedAt)
            o.put("repeat", t.repeat)
            o.put("remindMode", t.remindMode)
            if (t.remindAt == null) o.put("remindAt", JSONObject.NULL) else o.put("remindAt", t.remindAt)
            o.put("checklist", encodeChecklist(t.checklist))
            if (t.source == null) o.put("source", JSONObject.NULL) else o.put("source", t.source)
            arr.put(o)
        }
        root.put("tasks", arr)
        val ex = JSONArray()
        for (e in ExamStore.all(context)) {
            val o = JSONObject()
            o.put("id", e.id)
            o.put("name", e.name)
            o.put("subject", e.subject)
            o.put("at", e.at)
            ex.put(o)
        }
        root.put("exams", ex)
        val subs = JSONArray()
        for (sm in SubjectStore.customList()) {
            val o = JSONObject()
            o.put("name", sm.name)
            o.put("color", sm.color.toArgb())
            subs.put(o)
        }
        root.put("subjects", subs)
        val st = JSONObject()
        st.put("doneCounts", Prefs.doneCounts(context))
        st.put("focusByDay", Prefs.focusByDay(context))
        st.put("totalDone", Prefs.totalDone(context))
        st.put("bestStreak", Prefs.bestStreak(context))
        val dd = JSONArray()
        for (d in Prefs.doneDays(context)) dd.put(d)
        st.put("doneDays", dd)
        root.put("stats", st)
        return root.toString(1)
    }

    private fun mergeCounts(existingRaw: String, incomingRaw: String): String? {
        if (incomingRaw.isBlank()) return null
        val out = HashMap<String, Int>()
        fun addAll(raw: String) {
            try {
                val o = JSONObject(raw)
                val it = o.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    val v = o.optInt(k, 0)
                    val cur = out[k] ?: 0
                    if (v > cur) out[k] = v
                }
            } catch (e: Exception) {
            }
        }
        addAll(existingRaw)
        addAll(incomingRaw)
        if (out.isEmpty()) return null
        val o = JSONObject()
        for ((k, v) in out) o.put(k, v)
        return o.toString()
    }

    fun writeFile(context: Context, json: String): File {
        val dir = File(context.filesDir, "backups")
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val f = File(dir, "homework-backup-" + stamp + ".json")
        f.writeText(json)
        return f
    }

    fun share(context: Context, file: File) {
        try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val i = Intent(Intent.ACTION_SEND)
            i.type = "application/json"
            i.putExtra(Intent.EXTRA_STREAM, uri)
            i.putExtra(Intent.EXTRA_SUBJECT, "Homework Inbox backup")
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            val chooser = Intent.createChooser(i, "Share backup")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
        }
    }

    fun importJson(context: Context, repo: TaskRepository, raw: String): Int {
        val trimmed = raw.trim()
        val root = JSONObject(trimmed)
        val arr = root.optJSONArray("tasks") ?: JSONArray(trimmed)
        val code = Prefs.newTaskKey(context)
        val now = System.currentTimeMillis()
        var count = 0
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("title", "").trim()
            if (title.isEmpty()) continue
            val id = o.optString("id", "").ifBlank { UUID.randomUUID().toString() }
            val existing = repo.findById(id)
            val dueRaw = if (o.isNull("dueAt")) null else o.optLong("dueAt", 0L).takeIf { it > 0 }
            val remindRaw = if (o.isNull("remindAt")) null else o.optLong("remindAt", 0L).takeIf { it > 0 }
            val t = Task(
                id = id,
                title = title,
                subject = o.optString("subject", "Other").ifBlank { "Other" },
                dueAt = dueRaw,
                note = o.optString("note", ""),
                done = o.optBoolean("done", false),
                priority = o.optInt("priority", 1),
                updatedAt = now,
                deleted = false,
                source = if (o.isNull("source")) null else o.optString("source", ""),
                photo = existing?.photo,
                dirty = true,
                syncKey = code,
                repeat = o.optString("repeat", "none").ifBlank { "none" },
                remindMode = o.optString("remindMode", "default").ifBlank { "default" },
                remindAt = remindRaw,
                checklist = decodeChecklist(o.optString("checklist", ""))
            )
            repo.upsert(t)
            count++
        }
        SubjectStore.ensureLoaded(context)
        val subs = root.optJSONArray("subjects")
        if (subs != null) {
            for (i in 0 until subs.length()) {
                val o = subs.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                if (name.isNotEmpty()) SubjectStore.add(context, name, o.optInt("color", 0xFF9AA4BC.toInt()))
            }
        }
        val ex = root.optJSONArray("exams")
        if (ex != null) {
            val list = ExamStore.all(context).toMutableList()
            for (i in 0 until ex.length()) {
                val o = ex.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                val at = o.optLong("at", 0L)
                val eid = o.optString("id", "")
                if (name.isEmpty() || at <= 0L) continue
                if (list.any { (eid.isNotEmpty() && it.id == eid) || (it.name == name && it.at == at) }) continue
                list.add(Exam(eid.ifBlank { UUID.randomUUID().toString() }, name, o.optString("subject", "Other").ifBlank { "Other" }, at))
            }
            ExamStore.save(context, list)
        }
        val st = root.optJSONObject("stats")
        if (st != null) {
            val dc = mergeCounts(Prefs.doneCounts(context), st.optString("doneCounts", ""))
            if (dc != null) Prefs.setDoneCounts(context, dc)
            val fb = mergeCounts(Prefs.focusByDay(context), st.optString("focusByDay", ""))
            if (fb != null) Prefs.setFocusByDay(context, fb)
            val td = st.optInt("totalDone", 0)
            if (td > Prefs.totalDone(context)) Prefs.setTotalDone(context, td)
            val bs = st.optInt("bestStreak", 0)
            if (bs > Prefs.bestStreak(context)) Prefs.setBestStreak(context, bs)
            val dd = st.optJSONArray("doneDays")
            if (dd != null) {
                val days = Prefs.doneDays(context).toMutableSet()
                for (i in 0 until dd.length()) {
                    val d = dd.optString(i, "")
                    if (d.isNotBlank()) days.add(d)
                }
                Prefs.setDoneDays(context, days)
            }
        }
        return count
    }
}
