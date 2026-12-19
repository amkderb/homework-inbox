package com.ace.homeworkinbox

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object Backup {
    fun toJson(tasks: List<Task>): String {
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
        return root.toString(1)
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
        val code = Prefs.syncCode(context)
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
        return count
    }
}
