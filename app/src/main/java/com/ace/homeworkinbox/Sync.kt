package com.ace.homeworkinbox

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime

object Supabase {
    const val URL_BASE = "https://wwomsattpwhyddvweutj.supabase.co"
    const val KEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"
    const val TABLE = "homework_tasks"
    const val DONE_TABLE = "homework_done"
}

class SyncEngine(context: Context) {
    private val app = context.applicationContext
    private val repo = TaskRepository(app)

    fun sync(): String {
        val code = Prefs.syncCode(app)
        val profile = Prefs.profileKey(app)
        if (profile == "ace") return syncOwner(code)
        return syncChecklist(code, profile)
    }

    private fun differs(a: Task, b: Task): Boolean =
        a.title != b.title || a.subject != b.subject || a.dueAt != b.dueAt || a.note != b.note ||
            a.done != b.done || a.priority != b.priority || a.updatedAt != b.updatedAt ||
            a.deleted != b.deleted || a.source != b.source || a.repeat != b.repeat ||
            a.remindMode != b.remindMode || a.remindAt != b.remindAt || a.checklist != b.checklist

    private fun adoptRemote(t: Task, r: Task): Task = r.copy(
        photo = t.photo,
        repeat = t.repeat,
        remindMode = t.remindMode,
        remindAt = t.remindAt,
        checklist = if (r.checklist.isNotEmpty()) r.checklist else t.checklist,
        dirty = false
    )

    private fun syncOwner(code: String): String {
        val remoteRows = pull(code)
        val remoteById = HashMap<String, Task>()
        for (r in remoteRows) remoteById[r.id] = r

        val localRows = repo.allRaw()
        val locals = LinkedHashMap<String, Task>()
        for (t in localRows) {
            if (Prefs.isLocalKey(t.syncKey)) {
                locals[t.id] = t
                continue
            }
            if (t.syncKey != code) {
                val moved = t.copy(syncKey = code, dirty = true)
                repo.upsert(moved)
                locals[moved.id] = moved
            } else {
                locals[t.id] = t
            }
        }

        var up = 0
        var down = 0
        for (t in locals.values) {
            if (Prefs.isLocalKey(t.syncKey)) continue
            val r = remoteById[t.id]
            if (t.dirty) {
                if (r != null && r.updatedAt > t.updatedAt) {
                    val merged = adoptRemote(t, r)
                    if (differs(merged, t)) {
                        repo.upsert(merged)
                        down++
                    }
                } else {
                    push(t, code)
                    repo.markClean(t.id)
                    up++
                }
            } else if (r == null) {
                push(t, code)
                repo.markClean(t.id)
                up++
            } else {
                val merged = adoptRemote(t, r)
                if (differs(merged, t)) {
                    repo.upsert(merged)
                    down++
                }
            }
        }
        for (r in remoteRows) {
            val local = locals[r.id]
            if (local == null) {
                repo.upsert(r.copy(photo = null, dirty = false))
                down++
            }
        }
        Prefs.setLastSync(app, System.currentTimeMillis())
        return "Synced: " + up + " up, " + down + " down"
    }

    private fun syncChecklist(code: String, profile: String): String {
        val remoteRows = pull(code)
        val doneMap = pullDone(profile)
        val remoteById = HashMap<String, Task>()
        for (r in remoteRows) remoteById[r.id] = r

        val localRows = repo.allRaw()
        val locals = LinkedHashMap<String, Task>()
        for (t in localRows) {
            if (t.syncKey == code) locals[t.id] = t
        }

        var up = 0
        var down = 0

        // Her ticks go only to homework_done; homework_tasks is never written here.
        for (t in locals.values) {
            if (t.dirty) {
                pushDone(t.id, profile, t.done)
                doneMap[t.id] = t.done
                repo.markClean(t.id)
                up++
            }
        }

        for (r in remoteRows) {
            if (r.deleted) continue
            val local = locals[r.id]
            val merged = r.copy(
                done = doneMap[r.id] ?: false,
                photo = local?.photo,
                repeat = local?.repeat ?: r.repeat,
                remindMode = local?.remindMode ?: r.remindMode,
                remindAt = local?.remindAt,
                checklist = if (r.checklist.isNotEmpty()) r.checklist else (local?.checklist ?: emptyList()),
                dirty = false
            )
            if (local == null || differs(merged, local)) {
                repo.upsert(merged)
                down++
            } else if (local.dirty) {
                repo.markClean(local.id)
            }
        }
        for (t in locals.values) {
            val r = remoteById[t.id]
            if (r == null || r.deleted) repo.deleteHard(t.id)
        }
        Prefs.setLastSync(app, System.currentTimeMillis())
        return "Synced: " + up + " up, " + down + " down"
    }

    private fun pull(code: String): List<Task> {
        val enc = URLEncoder.encode(code, "UTF-8")
        val url = URL(Supabase.URL_BASE + "/rest/v1/" + Supabase.TABLE + "?sync_key=eq." + enc + "&select=*")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("apikey", Supabase.KEY)
            conn.setRequestProperty("Authorization", "Bearer " + Supabase.KEY)
            conn.setRequestProperty("Accept", "application/json")
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (status !in 200..299) throw IOException("HTTP " + status + ": " + body.take(200))
            val arr = JSONArray(body)
            val out = ArrayList<Task>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Task(
                        id = o.optString("id", ""),
                        title = if (o.isNull("title")) "" else o.optString("title", ""),
                        subject = if (o.isNull("subject")) "Other" else o.optString("subject", "Other"),
                        dueAt = if (o.isNull("due_at")) null else parseIso(o.optString("due_at", "")),
                        note = if (o.isNull("note")) "" else o.optString("note", ""),
                        done = o.optBoolean("done", false),
                        priority = o.optInt("priority", 1),
                        updatedAt = if (o.isNull("updated_at")) 0L else (parseIso(o.optString("updated_at", "")) ?: 0L),
                        deleted = o.optBoolean("deleted", false),
                        source = if (o.isNull("source")) null else o.optString("source", ""),
                        photo = null,
                        dirty = false,
                        syncKey = if (o.isNull("sync_key")) code else o.optString("sync_key", code).ifBlank { code },
                        repeat = if (o.has("repeat_mode") && !o.isNull("repeat_mode")) o.optString("repeat_mode", "none").ifBlank { "none" } else "none",
                        remindMode = if (o.has("remind_mode") && !o.isNull("remind_mode")) o.optString("remind_mode", "default").ifBlank { "default" } else "default",
                        remindAt = if (o.has("remind_at") && !o.isNull("remind_at")) parseIso(o.optString("remind_at", "")) else null,
                        checklist = if (o.has("checklist") && !o.isNull("checklist")) decodeChecklist(o.optString("checklist", "")) else emptyList()
                    )
                )
            }
            return out
        } finally {
            conn.disconnect()
        }
    }

    private fun pullDone(profile: String): HashMap<String, Boolean> {
        val out = HashMap<String, Boolean>()
        val enc = URLEncoder.encode(profile, "UTF-8")
        val url = URL(Supabase.URL_BASE + "/rest/v1/" + Supabase.DONE_TABLE + "?user_key=eq." + enc + "&select=task_id,done")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("apikey", Supabase.KEY)
            conn.setRequestProperty("Authorization", "Bearer " + Supabase.KEY)
            conn.setRequestProperty("Accept", "application/json")
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (status !in 200..299) throw IOException("HTTP " + status + ": " + body.take(200))
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("task_id", "")
                if (id.isNotEmpty()) out[id] = o.optBoolean("done", false)
            }
            return out
        } finally {
            conn.disconnect()
        }
    }

    private fun push(t: Task, code: String) {
        val extended = rowJson(t, code, true)
        try {
            post(Supabase.TABLE + "?on_conflict=id", extended)
        } catch (e: IOException) {
            val m = e.message ?: ""
            if (m.startsWith("HTTP 400") || m.startsWith("HTTP 404")) {
                post(Supabase.TABLE + "?on_conflict=id", rowJson(t, code, false))
            } else {
                throw e
            }
        }
    }

    private fun pushDone(taskId: String, profile: String, done: Boolean) {
        val o = JSONObject()
        o.put("task_id", taskId)
        o.put("user_key", profile)
        o.put("done", done)
        o.put("updated_at", Instant.now().toString())
        post(Supabase.DONE_TABLE + "?on_conflict=task_id,user_key", o)
    }

    private fun rowJson(t: Task, code: String, extended: Boolean): JSONObject {
        val o = JSONObject()
        o.put("id", t.id)
        o.put("title", t.title)
        o.put("subject", t.subject)
        if (t.dueAt == null) o.put("due_at", JSONObject.NULL) else o.put("due_at", Instant.ofEpochMilli(t.dueAt).toString())
        o.put("note", t.note)
        o.put("done", t.done)
        o.put("priority", t.priority)
        o.put("updated_at", Instant.ofEpochMilli(t.updatedAt).toString())
        o.put("deleted", t.deleted)
        if (t.source == null) o.put("source", JSONObject.NULL) else o.put("source", t.source)
        o.put("sync_key", code)
        if (extended) {
            o.put("repeat_mode", t.repeat)
            o.put("remind_mode", t.remindMode)
            if (t.remindAt == null) o.put("remind_at", JSONObject.NULL) else o.put("remind_at", Instant.ofEpochMilli(t.remindAt).toString())
            o.put("checklist", encodeChecklist(t.checklist))
        }
        return o
    }

    private fun post(pathAndQuery: String, o: JSONObject) {
        val url = URL(Supabase.URL_BASE + "/rest/v1/" + pathAndQuery)
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("apikey", Supabase.KEY)
            conn.setRequestProperty("Authorization", "Bearer " + Supabase.KEY)
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
            val bytes = o.toString().toByteArray(Charsets.UTF_8)
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }
            val status = conn.responseCode
            if (status !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                throw IOException("HTTP " + status + ": " + err.take(200))
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseIso(s: String?): Long? {
        if (s.isNullOrBlank()) return null
        return try {
            OffsetDateTime.parse(s).toInstant().toEpochMilli()
        } catch (e: Exception) {
            try {
                Instant.parse(s).toEpochMilli()
            } catch (e2: Exception) {
                null
            }
        }
    }
}
