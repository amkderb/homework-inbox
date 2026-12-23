import io, os, sys

def read(p):
    with io.open(p, "r", encoding="utf-8") as f:
        return f.read()

def write(p, s):
    with io.open(p, "w", encoding="utf-8", newline="\n") as f:
        f.write(s)

def rep(p, old, new):
    s = read(p)
    n = s.count(old)
    if n != 1:
        print("PATCH FAIL", p, "found", n, "for:", old[:80])
        sys.exit(1)
    s = s.replace(old, new, 1)
    write(p, s)
    print("patched", p)

J = "app/src/main/java/com/ace/homeworkinbox/"
G = ".github/scripts/gauntlet.sh"

# 1 version bump
rep("app/build.gradle.kts", '        versionCode = 12\n        versionName = "2.1"', '        versionCode = 13\n        versionName = "2.2"')
rep(J + "Theme.kt", 'const val APP_VERSION = "2.1"', 'const val APP_VERSION = "2.2"')

# 2 Prefs: profile key
rep(J + "Prefs.kt", 'import android.content.Context\n', 'import android.content.Context\nimport java.util.UUID\n')
rep(J + "Prefs.kt", r'''    fun setSyncCode(c: Context, v: String) {
        sp(c).edit().putString("sync_code", v.trim()).apply()
    }
''', r'''    fun setSyncCode(c: Context, v: String) {
        sp(c).edit().putString("sync_code", v.trim()).apply()
    }

    // The shared list is one sync code; every phone keeps its own ticked list
    // under a profile key. Ace's phone keeps "ace" (owner: the shared
    // homework_tasks.done column); a fresh install gets its own private key
    // stored in homework_done, so it can never change Ace's ticks.
    fun profileKey(c: Context): String {
        val s = sp(c)
        val raw = s.getString("profile_key", null)
        if (raw != null) {
            val n = normalizeProfileKey(raw)
            if (n.isNotEmpty()) return n
        }
        val existing = s.contains("last_sync") || s.contains("sync_code")
        val key = if (existing) "ace" else "user-" + UUID.randomUUID().toString().replace("-", "").take(5)
        s.edit().putString("profile_key", key).apply()
        return key
    }

    fun setProfileKey(c: Context, v: String) {
        val n = normalizeProfileKey(v)
        if (n.isNotEmpty()) sp(c).edit().putString("profile_key", n).apply()
    }

    fun normalizeProfileKey(raw: String): String {
        val s = raw.trim().lowercase()
        val out = StringBuilder()
        for (ch in s) {
            if (ch in 'a'..'z' || ch in '0'..'9' || ch == '_' || ch == '-') out.append(ch)
        }
        if (out.length < 2 || out.length > 24) return ""
        return out.toString()
    }

    fun newTaskKey(c: Context): String {
        val p = profileKey(c)
        return if (p == "ace") syncCode(c) else "local-" + p
    }

    fun isLocalKey(k: String?): Boolean = k != null && k.startsWith("local-")
''')

# 3 Db: markAllClean
rep(J + "Db.kt", r'''    fun markAllDirty() {
        helper.writableDatabase.execSQL("UPDATE tasks SET dirty = 1")
    }
''', r'''    fun markAllDirty() {
        helper.writableDatabase.execSQL("UPDATE tasks SET dirty = 1")
    }

    fun markAllClean() {
        helper.writableDatabase.execSQL("UPDATE tasks SET dirty = 0")
    }
''')

# 4 Backup: new tasks use the local key when not Ace
rep(J + "Backup.kt", '        val code = Prefs.syncCode(context)', '        val code = Prefs.newTaskKey(context)')

# 5 Widget toggle: viewer does not spawn repeat copies
rep(J + "HomeWidget.kt", '                            spawnNextCopy(repo, t, now)', '                            if (Prefs.profileKey(app) == "ace" || Prefs.isLocalKey(t.syncKey)) spawnNextCopy(repo, t, now)')

# 6 Notification actions: viewer does not spawn copies or move shared tasks
rep(J + "Reminders.kt", r'''                repo.upsert(t.copy(done = true, updatedAt = now, dirty = true))
                spawnNextCopy(repo, t, now)''', r'''                repo.upsert(t.copy(done = true, updatedAt = now, dirty = true))
                if (Prefs.profileKey(app) == "ace" || Prefs.isLocalKey(t.syncKey)) spawnNextCopy(repo, t, now)''')
rep(J + "Reminders.kt", r'''        if (act == Reminders.ACTION_TOMORROW) {
            if (!t.deleted && !t.done) {
                val now = System.currentTimeMillis()''', r'''        if (act == Reminders.ACTION_TOMORROW) {
            if (!t.deleted && !t.done) {
                if (Prefs.profileKey(app) != "ace" && t.syncKey == Prefs.syncCode(app)) {
                    Notifications.cancel(app, t.id)
                    return
                }
                val now = System.currentTimeMillis()''')

# 7 Sync.kt full rewrite
write(J + "Sync.kt", r'''package com.ace.homeworkinbox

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
''')
print("wrote Sync.kt")

# 8 State.kt
rep(J + "State.kt", '    var searchCode by mutableStateOf(Prefs.syncCode(appContext))', '    var searchCode by mutableStateOf(Prefs.syncCode(appContext))\n    var profileKey by mutableStateOf(Prefs.profileKey(appContext))')
rep(J + "State.kt", r'''    private var undoItems: List<Task> = emptyList()
    private var undoSpawnIds: List<String> = emptyList()''', r'''    private var undoItems: List<Task> = emptyList()
    private var undoSpawnIds: List<String> = emptyList()

    fun viewingShared(): Boolean = Prefs.profileKey(appContext) != "ace"

    fun isSharedTask(t: Task): Boolean = t.syncKey == Prefs.syncCode(appContext) && !Prefs.isLocalKey(t.syncKey)

    private fun canEditTask(t: Task): Boolean = !viewingShared() || !isSharedTask(t)''')
rep(J + "State.kt", r'''            photo = photo,
            dirty = true,
            syncKey = Prefs.syncCode(appContext),
            repeat = repeat,''', r'''            photo = photo,
            dirty = true,
            syncKey = Prefs.newTaskKey(appContext),
            repeat = repeat,''')
rep(J + "State.kt", r'''    fun updateTask(t: Task) {
        val old = tasks.firstOrNull { it.id == t.id }''', r'''    fun updateTask(t: Task) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared task: only your ticks are yours", false)
            return
        }
        val old = tasks.firstOrNull { it.id == t.id }''')
rep(J + "State.kt", r'''                    if (updated.repeat != "none" && updated.dueAt != null) {
                        spawnedId = spawnNextCopy(repo, updated, now)?.id
                    }''', r'''                    if (updated.repeat != "none" && updated.dueAt != null && canEditTask(updated)) {
                        spawnedId = spawnNextCopy(repo, updated, now)?.id
                    }''')
rep(J + "State.kt", r'''                    if (u.repeat != "none" && u.dueAt != null) {
                        val next = spawnNextCopy(repo, u, now)''', r'''                    if (u.repeat != "none" && u.dueAt != null && canEditTask(u)) {
                        val next = spawnNextCopy(repo, u, now)''')
rep(J + "State.kt", r'''        val targets = tasks.filter { ids.contains(it.id) && !it.deleted }
        if (targets.isEmpty()) return
        undoItems = targets.map { it.copy(photo = null) }''', r'''        val targets = tasks.filter { ids.contains(it.id) && !it.deleted && canEditTask(it) }
        if (targets.isEmpty()) {
            if (viewingShared() && ids.isNotEmpty()) event = UiEvent("Shared tasks stay on the list", false)
            return
        }
        undoItems = targets.map { it.copy(photo = null) }''')
rep(J + "State.kt", r'''        val targets = tasks.filter { ids.contains(it.id) && !it.deleted && !it.done }
        if (targets.isEmpty()) return
        undoItems = targets''', r'''        val targets = tasks.filter { ids.contains(it.id) && !it.deleted && !it.done && canEditTask(it) }
        if (targets.isEmpty()) {
            if (viewingShared() && ids.isNotEmpty()) event = UiEvent("Shared tasks stay as they are", false)
            return
        }
        undoItems = targets''')
rep(J + "State.kt", r'''            dirty = true,
            syncKey = Prefs.syncCode(appContext),
            checklist = t.checklist.map { it.copy(done = false) }''', r'''            dirty = true,
            syncKey = Prefs.newTaskKey(appContext),
            checklist = t.checklist.map { it.copy(done = false) }''')
rep(J + "State.kt", r'''    fun toggleChecklist(t: Task, index: Int) {
        if (index < 0 || index >= t.checklist.size) return''', r'''    fun toggleChecklist(t: Task, index: Int) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared checklist is read-only", false)
            return
        }
        if (index < 0 || index >= t.checklist.size) return''')
rep(J + "State.kt", r'''    fun skipTask(t: Task) {
        if (t.repeat == "none" || t.dueAt == null) return''', r'''    fun skipTask(t: Task) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared tasks stay as they are", false)
            return
        }
        if (t.repeat == "none" || t.dueAt == null) return''')
rep(J + "State.kt", r'''    fun deleteTask(t: Task) {
        undoItems = listOf(if (t.photo != null) t.copy(photo = null) else t)''', r'''    fun deleteTask(t: Task) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared tasks stay on the list", false)
            return
        }
        undoItems = listOf(if (t.photo != null) t.copy(photo = null) else t)''')
rep(J + "State.kt", r'''        val doneTasks = tasks.filter { !it.deleted && it.done }
        if (doneTasks.isEmpty()) return''', r'''        val doneTasks = tasks.filter { !it.deleted && it.done && canEditTask(it) }
        if (doneTasks.isEmpty()) {
            if (viewingShared()) event = UiEvent("Shared tasks stay on the list", false)
            return
        }''')
rep(J + "State.kt", r'''        val overdue = tasks.filter { !it.deleted && !it.done && it.dueAt != null && it.dueAt < now }
        if (overdue.isEmpty()) {
            event = UiEvent("Nothing overdue", false)
            return
        }''', r'''        val overdue = tasks.filter { !it.deleted && !it.done && it.dueAt != null && it.dueAt < now && canEditTask(it) }
        if (overdue.isEmpty()) {
            event = UiEvent(if (viewingShared() && tasks.any { !it.deleted && !it.done && it.dueAt != null && it.dueAt < now }) "Shared tasks stay as they are" else "Nothing overdue", false)
            return
        }''')
rep(J + "State.kt", r'''    fun moveTaskToDay(t: Task, dayStart: Long) {
        val now = System.currentTimeMillis()''', r'''    fun moveTaskToDay(t: Task, dayStart: Long) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared tasks stay as they are", false)
            return
        }
        val now = System.currentTimeMillis()''')
rep(J + "State.kt", r'''    fun restoreTask(t: Task) {
        val now = System.currentTimeMillis()
        val restored = t.copy(deleted = false, updatedAt = now, dirty = true, syncKey = Prefs.syncCode(appContext))''', r'''    fun restoreTask(t: Task) {
        if (viewingShared() && isSharedTask(t)) {
            event = UiEvent("That task was removed from the shared list", false)
            return
        }
        val now = System.currentTimeMillis()
        val restored = t.copy(deleted = false, updatedAt = now, dirty = true, syncKey = Prefs.newTaskKey(appContext))''')
rep(J + "State.kt", r'''    fun setSyncCode(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        Prefs.setSyncCode(appContext, clean)
        searchCode = clean
        scope.launch {
            withContext(Dispatchers.IO) { repo.markAllDirty() }
            syncNow(false)
        }
    }''', r'''    fun setSyncCode(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        if (viewingShared()) {
            event = UiEvent("Leave the shared list code as it is", false)
            return
        }
        Prefs.setSyncCode(appContext, clean)
        searchCode = clean
        scope.launch {
            withContext(Dispatchers.IO) { repo.markAllDirty() }
            syncNow(false)
        }
    }

    fun setProfileKey(raw: String) {
        val clean = Prefs.normalizeProfileKey(raw)
        if (clean.isEmpty()) {
            event = UiEvent("Key needs 2 to 24 letters or numbers", false)
            return
        }
        if (clean == Prefs.profileKey(appContext)) {
            syncNow(false)
            return
        }
        Prefs.setProfileKey(appContext, clean)
        profileKey = clean
        scope.launch {
            while (syncing) delay(250)
            withContext(Dispatchers.IO) { repo.markAllClean() }
            syncNow(false)
        }
    }''')
rep(J + "State.kt", '        val code = Prefs.syncCode(appContext)', '        val code = Prefs.newTaskKey(appContext)')
print("patched State.kt")

# 9 SettingsScreen.kt
rep(J + "SettingsScreen.kt", 'import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.text.font.FontFamily', 'import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.semantics.contentDescription\nimport androidx.compose.ui.semantics.semantics\nimport androidx.compose.ui.text.font.FontFamily')
rep(J + "SettingsScreen.kt", '    var code by remember { mutableStateOf(state.searchCode) }', '    var code by remember { mutableStateOf(state.searchCode) }\n    var pkey by remember { mutableStateOf(Prefs.profileKey(ctx)) }')
rep(J + "SettingsScreen.kt", '                label = { Text("Sync code") },', '                label = { Text("Shared list code") },')
rep(J + "SettingsScreen.kt", r'''            Spacer(Modifier.height(4.dp))
            Text(
                "The app and Pally share tasks on this code. Default: ace-homework",
                color = HWColors.Muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))''', r'''            Spacer(Modifier.height(4.dp))
            Text(
                "Shared list code. Leave it ace-homework: it is the homework everyone sees.",
                color = HWColors.Muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pkey,
                onValueChange = { pkey = it },
                label = { Text("Checklist key") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Checklist key field" },
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(accent)
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        state.setProfileKey(pkey)
                        pkey = Prefs.profileKey(ctx)
                    },
                    colors = btnColors,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save checklist key", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Text("Now: " + state.profileKey, color = HWColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
            ) {
                for (pk in listOf("ace", "yumna", "talya", "hala")) {
                    Chip(pk, state.profileKey == pk, accent) {
                        pkey = pk
                        state.setProfileKey(pk)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Your own ticked and not-ticked list. Ace's phone uses ace; each other phone uses her own key: yumna, talya or hala (or any name, letters and numbers).",
                color = HWColors.Muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))''')
print("patched SettingsScreen.kt")

# 10 gauntlet.sh
rep(G, r'''cleanup_test_rows() {
  curl -s -o /dev/null -X DELETE \
    "$SB_URL/rest/v1/homework_tasks?sync_key=eq.$SYNC_KEY" \
    -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY" || true
}''', r'''HER_KEY=gher
cleanup_test_rows() {
  curl -s -o /dev/null -X DELETE \
    "$SB_URL/rest/v1/homework_tasks?sync_key=eq.$SYNC_KEY" \
    -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY" || true
  curl -s -o /dev/null -X DELETE \
    "$SB_URL/rest/v1/homework_done?user_key=eq.$HER_KEY" \
    -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY" || true
  curl -s -o /dev/null -X DELETE \
    "$SB_URL/rest/v1/homework_done?user_key=eq.$SYNC_KEY" \
    -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY" || true
}''')
rep(G, r'''<map>
    <string name="sync_code">gauntlet-test</string>
</map>''', r'''<map>
    <string name="sync_code">gauntlet-test</string>
    <string name="profile_key">ace</string>
</map>''')
rep(G, r'''# True when some visible text on screen still contains the date phrase.''', r'''# Exact text of the EditText carrying the given content-desc
field_text_desc() {
  python3 - "$1" "$2" <<'PY'
import sys, xml.etree.ElementTree as ET
txt = ""
want = sys.argv[2]
try:
    root = ET.parse(sys.argv[1]).getroot()
    for n in root.iter("node"):
        if n.attrib.get("class") == "android.widget.EditText" and want in n.attrib.get("content-desc", ""):
            txt = n.attrib.get("text", "")
            break
except Exception:
    pass
print(txt)
PY
}

# Tap the last node whose exact text is the target (menu rows, not card descs)
tap_exact_text() {
  python3 - "$1" <<'PY'
import re, subprocess, sys, time, xml.etree.ElementTree as ET
target = sys.argv[1]
for attempt in range(3):
    subprocess.run(["adb", "shell", "rm", "-f", "/sdcard/ui.xml"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    xml = subprocess.run(["adb", "exec-out", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout
    try:
        root = ET.fromstring(xml)
    except Exception:
        time.sleep(1)
        continue
    hit = None
    for n in root.iter("node"):
        if n.attrib.get("text", "") == target and n.attrib.get("content-desc", "") == "":
            hit = n
    if hit is not None:
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", hit.attrib.get("bounds", ""))
        if m:
            x = (int(m.group(1)) + int(m.group(3))) // 2
            y = (int(m.group(2)) + int(m.group(4))) // 2
            subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            print("TAPPED EXACT", target, "at", x, y)
            sys.exit(0)
    time.sleep(1)
print("NOT FOUND EXACT", target)
sys.exit(1)
PY
}

# True when some visible text on screen still contains the date phrase.''')

profile_block = r'''echo "SYNC OK: $(grep -o 'text="Synced:[^"]*"' "$OUT/ui-10-settings-synced.xml" | head -n 1)"

# ---- Shared list with a personal checklist key (2.2) ----
# Tick a shared task under a different key and prove the tick lands in
# homework_done only, never in Ace's homework_tasks done column.
kTapped=0
for attempt in 1 2 3; do
  if python3 .github/scripts/tap.py text "Checklist key field"; then kTapped=1; break; fi
  adb shell input swipe 540 1500 540 600 250 || true
  sleep 1
done
if [ "$kTapped" != "1" ]; then
  dump ui-11a-key-top.xml
  echo "KEY FIELD: not found"
  grep -o 'text="[^"]*"' "$OUT/ui-11a-key-top.xml" | head -n 40
  exit 1
fi
for i in $(seq 1 10); do
  if adb shell dumpsys input_method | grep -q "mInputShown=true"; then break; fi
  sleep 1
done
ktyped=0
for attempt in 1 2 3; do
  if [ "$attempt" != "1" ]; then
    python3 .github/scripts/tap.py text "Checklist key field" || true
    sleep 1
  fi
  adb shell input keycombination 113 29 >/dev/null 2>&1 || true
  sleep 0.4
  adb shell input keyevent 67 >/dev/null 2>&1 || true
  sleep 0.4
  if [ "$attempt" != "1" ]; then
    adb shell input keyevent 123 >/dev/null 2>&1 || true
    adb shell "for i in \$(seq 1 24); do input keyevent 67; done" >/dev/null 2>&1 || true
    sleep 0.4
  fi
  adb shell input text "$HER_KEY"
  sleep 1
  dump ui-11c-key-typed.xml
  got=$(field_text_desc "$OUT/ui-11c-key-typed.xml" "Checklist key field")
  if [ "$got" = "$HER_KEY" ] || grep -q "text=\"$HER_KEY\"" "$OUT/ui-11c-key-typed.xml"; then ktyped=1; break; fi
  echo "KEY TYPE got: $got"
done
if [ "$ktyped" != "1" ]; then echo "KEY FIELD: typing failed"; exit 1; fi
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent 4 || true; fi
sleep 1
adb exec-out screencap -p > "$OUT/11d-key-typed.png"
python3 .github/scripts/tap.py text "Save checklist key" || { echo "SAVE KEY: button not found"; exit 1; }
sleep 5
dump ui-11e-key-saved.xml
if ! adb shell "run-as com.ace.homeworkinbox cat shared_prefs/homework_prefs.xml" 2>/dev/null | grep -q ">$HER_KEY<"; then
  echo "KEY SAVE: prefs do not hold $HER_KEY"
  exit 1
fi
echo "CHECKLIST KEY SAVED: $HER_KEY"

# Reopen the app so her key is loaded from a cold start
adb shell am force-stop com.ace.homeworkinbox >/dev/null 2>&1 || true
adb shell am start -W -n com.ace.homeworkinbox/.MainActivity >/dev/null 2>&1 || true
sleep 7
dismiss_anr
adb exec-out screencap -p > "$OUT/11f-her-inbox.png"
dump ui-11f-her-inbox.xml
if ! grep -q 'text="Science poster"' "$OUT/ui-11f-her-inbox.xml"; then
  echo "HER VIEW: Science poster missing from the shared list"
  grep -o 'text="[^"]*"' "$OUT/ui-11f-her-inbox.xml" | head -n 50
  exit 1
fi
echo "HER SHARED LIST OK"

menu_ok2=0
for attempt in 1 2; do
  rescue_app
  python3 .github/scripts/tap.py longpress "Science poster" || echo "longpress Science poster failed"
  sleep 2
  dump ui-11g-her-menu.xml
  if grep -q 'text="Quick actions"' "$OUT/ui-11g-her-menu.xml"; then menu_ok2=1; break; fi
  echo "HER MENU retry $attempt"
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 1
done
if [ "$menu_ok2" != "1" ]; then echo "HER MENU: did not open"; exit 1; fi
if ! tap_exact_text "Mark done"; then echo "HER TICK: Mark done row not found"; exit 1; fi
sleep 1
adb exec-out screencap -p > "$OUT/11h-her-ticks.png"

# Auto sync pushes her tick; check the status in Settings
python3 .github/scripts/tap.py text "Settings tab" || echo "settings tab not found"
sleep 7
dump ui-11i-her-synced.xml
if ! grep -q 'text="Synced:' "$OUT/ui-11i-her-synced.xml"; then
  echo "HER SYNC: no Synced status"
  grep -o 'text="[^"]*"' "$OUT/ui-11i-her-synced.xml" | head -n 40
  exit 1
fi
echo "HER SYNC OK"

SP_JSON=$(curl -s "$SB_URL/rest/v1/homework_tasks?sync_key=eq.$SYNC_KEY&title=eq.Science%20poster&select=id,done" -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY")
SP_ID=$(printf '%s' "$SP_JSON" | python3 -c "import sys,json; r=json.load(sys.stdin); print(r[0]['id'] if r else '')")
SP_DONE=$(printf '%s' "$SP_JSON" | python3 -c "import sys,json; r=json.load(sys.stdin); print(str(r[0]['done']).lower() if r else '')")
if [ -z "$SP_ID" ]; then echo "SHARED DONE CHECK: Science poster not on the shared list"; echo "$SP_JSON"; exit 1; fi
if [ "$SP_DONE" != "false" ]; then
  echo "SHARED DONE CHECK: her tick changed Ace's done state (now $SP_DONE)"
  exit 1
fi
HD_JSON=$(curl -s "$SB_URL/rest/v1/homework_done?user_key=eq.$HER_KEY&task_id=eq.$SP_ID&select=done" -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY")
HD_DONE=$(printf '%s' "$HD_JSON" | python3 -c "import sys,json; r=json.load(sys.stdin); print(str(r[0]['done']).lower() if r else '')")
if [ "$HD_DONE" != "true" ]; then
  echo "HER DONE ROW: missing or not true for $HER_KEY (got: $HD_JSON)"
  exit 1
fi
echo "SEPARATE CHECKLIST OK: $HER_KEY ticked it, Ace state still not done"

# Back to Ace's own key for the rest of the run
kT2=0
for attempt in 1 2 3; do
  if python3 .github/scripts/tap.py text "Checklist key field"; then kT2=1; break; fi
  adb shell input swipe 540 1500 540 600 250 || true
  sleep 1
done
if [ "$kT2" != "1" ]; then echo "ACE KEY: field not found"; exit 1; fi
for i in $(seq 1 8); do
  if adb shell dumpsys input_method | grep -q "mInputShown=true"; then break; fi
  sleep 1
done
acet=0
for attempt in 1 2 3; do
  if [ "$attempt" != "1" ]; then
    python3 .github/scripts/tap.py text "Checklist key field" || true
    sleep 1
  fi
  adb shell input keycombination 113 29 >/dev/null 2>&1 || true
  sleep 0.4
  adb shell input keyevent 67 >/dev/null 2>&1 || true
  sleep 0.4
  if [ "$attempt" != "1" ]; then
    adb shell input keyevent 123 >/dev/null 2>&1 || true
    adb shell "for i in \$(seq 1 24); do input keyevent 67; done" >/dev/null 2>&1 || true
    sleep 0.4
  fi
  adb shell input text "ace"
  sleep 1
  dump ui-11j-key-ace.xml
  got=$(field_text_desc "$OUT/ui-11j-key-ace.xml" "Checklist key field")
  if [ "$got" = "ace" ] || grep -q 'text="ace"' "$OUT/ui-11j-key-ace.xml"; then acet=1; break; fi
  echo "ACE KEY TYPE got: $got"
done
if [ "$acet" != "1" ]; then echo "ACE KEY: typing failed"; exit 1; fi
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent 4 || true; fi
sleep 1
python3 .github/scripts/tap.py text "Save checklist key" || { echo "ACE KEY: save missing"; exit 1; }
sleep 6
dump ui-11k-ace-saved.xml
if ! adb shell "run-as com.ace.homeworkinbox cat shared_prefs/homework_prefs.xml" 2>/dev/null | grep -q ">ace<"; then
  echo "ACE KEY: prefs not back to ace"
  exit 1
fi
if ! grep -q 'text="Synced:' "$OUT/ui-11k-ace-saved.xml"; then
  echo "ACE SYNC: not synced after switching back"
  grep -o 'text="[^"]*"' "$OUT/ui-11k-ace-saved.xml" | head -n 40
  exit 1
fi
echo "ACE KEY RESTORED"

rescue_app
python3 .github/scripts/tap.py text "Today tab" || echo "today tab not found"'''
rep(G, r'''echo "SYNC OK: $(grep -o 'text="Synced:[^"]*"' "$OUT/ui-10-settings-synced.xml" | head -n 1)"

rescue_app
python3 .github/scripts/tap.py text "Today tab" || echo "today tab not found"''', profile_block)
print("patched gauntlet.sh")

# 11 supabase-homework-v4.sql
write("supabase-homework-v4.sql", r'''-- Homework Inbox 2.2 - shared homework list with a personal checklist per phone.
-- Run once in the Supabase project (westconnect: wwomsattpwhyddvweutj) SQL editor.
-- homework_tasks stays the shared list (sync_key = ace-homework); each phone's
-- ticked / not-ticked state lives in homework_done under its own user_key.
-- Ace's key is 'ace' and keeps using homework_tasks.done; other keys
-- (yumna, talya, hala, ...) start empty and only read and write their own rows.

create table if not exists public.homework_done (
  task_id uuid not null,
  user_key text not null,
  done boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (task_id, user_key)
);

create index if not exists homework_done_user_key_idx on public.homework_done (user_key);

alter table public.homework_done enable row level security;

drop policy if exists homework_done_select on public.homework_done;
create policy homework_done_select on public.homework_done
  for select to anon, authenticated
  using (char_length(user_key) >= 2);

drop policy if exists homework_done_insert on public.homework_done;
create policy homework_done_insert on public.homework_done
  for insert to anon, authenticated
  with check (char_length(user_key) >= 2);

drop policy if exists homework_done_update on public.homework_done;
create policy homework_done_update on public.homework_done
  for update to anon, authenticated
  using (char_length(user_key) >= 2)
  with check (char_length(user_key) >= 2);

drop policy if exists homework_done_delete on public.homework_done;
create policy homework_done_delete on public.homework_done
  for delete to anon, authenticated
  using (char_length(user_key) >= 2);

grant select, insert, update, delete on public.homework_done to anon, authenticated;
''')

# 12 README.md
rep("README.md", '## Version notes\n\n### 2.1', r'''## Version notes

### 2.2
- Shared homework list, personal ticks: every phone reads the same homework from sync code ace-homework while each phone keeps its own done / not-done list under a Checklist key. Ticks live in Supabase table homework_done (task_id, user_key, done, updated_at). Key ace is Ace's phone and keeps reading and writing homework_tasks.done as before; any other key (yumna, talya, hala, or a fresh install's own generated user-xxxxx key) starts empty and only ever writes homework_done, so nobody else's ticks can change Ace's.
- Settings > Sync gained a Checklist key field with a Save checklist key button and quick keys ace / yumna / talya / hala (Talya spelled with a y). Tap a name or type any key (2 to 24 letters, numbers, - or _) and save; the app re-syncs and shows that key's ticks. A fresh install starts on its own private key, is read-only on the shared tasks: it can tick its own list and add private local tasks, but cannot edit, move or delete shared tasks or change homework_tasks. The shared list code stays ace-homework.
- supabase-homework-v4.sql creates the homework_done table and its RLS policies.
- Version 2.2 / versionCode 13.

### 2.1''')
rep("README.md", '- `supabase-homework-v3.sql` - optional 1.5 column for synced checklists.', '- `supabase-homework-v3.sql` - optional 1.5 column for synced checklists.\n- `supabase-homework-v4.sql` - homework_done table: a separate done / not-done list per phone (checklist key).')

# 13 README-PALLY.md
s = read("README-PALLY.md")
s += r'''
## Personal checklists (2.2)

The shared homework list still lives in `homework_tasks` under `sync_code = ace-homework`.
Each phone's done / not-done state is kept separately in `homework_done`:

| column | type | notes |
|---|---|---|
| task_id | uuid | the homework_tasks row id |
| user_key | text | the phone's checklist key: `ace` for Ace's phone, `yumna`, `talya` or `hala` (or any key) for another phone |
| done | boolean | that phone's own tick |
| updated_at | timestamptz | ISO 8601 UTC |

- Ace's key `ace` keeps using `homework_tasks.done` as its checklist; no rows are needed in `homework_done` for him.
- Any other key starts empty and only reads / writes its own rows in `homework_done`; it never writes `homework_tasks`.
- Read one phone's ticks: `GET /rest/v1/homework_done?user_key=eq.<key>&select=*`
- Tick for a phone: `POST /rest/v1/homework_done?on_conflict=task_id,user_key` with `{ "task_id": ..., "user_key": ..., "done": true, "updated_at": ... }` and `Prefer: resolution=merge-duplicates,return=minimal`.
- Adding homework stays as before: `POST /rest/v1/homework_tasks` with `sync_key = ace-homework`; every phone picks it up on the next sync.
- Keys in use: `ace` (Ace), `yumna`, `talya` (Talya), `hala`.
'''
write("README-PALLY.md", s)
print("docs done")

# remove the temporary patch workflow and script
for p in ("patch-2-2.py", ".github/workflows/patch-2-2.yml"):
    if os.path.exists(p):
        os.remove(p)
print("PATCH 2.2 DONE")
