package com.ace.homeworkinbox

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class UiEvent(val text: String, val canUndo: Boolean, val stamp: Long = System.nanoTime())

class AppState(context: Context) {
    val appContext: Context = context.applicationContext
    private val repo = TaskRepository(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var tasks by mutableStateOf<List<Task>>(emptyList())
    var syncing by mutableStateOf(false)
    var accent by mutableStateOf(Prefs.accent(appContext))
    var event by mutableStateOf<UiEvent?>(null)
    var syncStatus by mutableStateOf(initialSyncStatus())
    var syncOk by mutableStateOf<Boolean?>(null)
    var syncLine by mutableStateOf(if (Prefs.lastSync(appContext) > 0) "Synced " + formatClock(Prefs.lastSync(appContext)) else "")
    var soundOn by mutableStateOf(Prefs.sound(appContext))
    var searchCode by mutableStateOf(Prefs.syncCode(appContext))
    var justTicked by mutableStateOf<Set<String>>(emptySet())
    private var undoTask: Task? = null

    private fun initialSyncStatus(): String {
        val last = Prefs.lastSync(appContext)
        return if (last > 0) "Last sync " + formatDateTime(last) else "Not synced yet"
    }

    fun load() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
        }
    }

    fun open() {
        load()
        syncNow(true)
    }

    fun syncNow(silent: Boolean) {
        if (syncing) return
        syncing = true
        scope.launch {
            try {
                val msg = withContext(Dispatchers.IO) { SyncEngine(appContext).sync() }
                syncStatus = msg + " \u00b7 " + formatDateTime(Prefs.lastSync(appContext))
                syncOk = true
                syncLine = "Synced " + formatClock(Prefs.lastSync(appContext))
                if (!silent) event = UiEvent(msg, false)
            } catch (e: Exception) {
                val msg = "Sync failed: " + (e.message ?: "network error")
                syncStatus = msg
                syncOk = false
                syncLine = msg.replace("Sync failed: ", "Sync error: ").take(64)
                if (!silent) event = UiEvent(msg, false)
            } finally {
                syncing = false
                val list = withContext(Dispatchers.IO) { repo.all() }
                tasks = list
                withContext(Dispatchers.IO) {
                    Reminders.scheduleAll(appContext, list)
                    HomeWidget.updateAll(appContext)
                }
            }
        }
    }

    fun addTask(title: String, subject: String, dueAt: Long?, note: String, priority: Int, photo: String?) {
        val now = System.currentTimeMillis()
        val t = Task(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            subject = subject,
            dueAt = dueAt,
            note = note.trim(),
            done = false,
            priority = priority,
            updatedAt = now,
            deleted = false,
            source = null,
            photo = photo,
            dirty = true,
            syncKey = Prefs.syncCode(appContext)
        )
        persist(t, "Task added")
    }

    fun updateTask(t: Task) {
        persist(t.copy(updatedAt = System.currentTimeMillis(), dirty = true), "Task saved")
    }

    private fun persist(t: Task, msg: String) {
        undoTask = null
        justTicked = emptySet()
        tasks = tasks.filter { it.id != t.id } + t
        event = UiEvent(msg, false)
        scope.launch {
            withContext(Dispatchers.IO) { repo.upsert(t) }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
        }
    }

    fun toggleDone(t: Task) {
        val now = System.currentTimeMillis()
        undoTask = t
        if (!t.done) {
            justTicked = justTicked + t.id
            val updated = t.copy(done = true, updatedAt = now, dirty = true)
            scope.launch {
                withContext(Dispatchers.IO) { repo.upsert(updated) }
                delay(900)
                justTicked = justTicked - t.id
                val list = withContext(Dispatchers.IO) { repo.all() }
                tasks = list
                withContext(Dispatchers.IO) {
                    Reminders.scheduleAll(appContext, list)
                    HomeWidget.updateAll(appContext)
                }
                event = UiEvent("Marked done", true)
            }
        } else {
            val updated = t.copy(done = false, updatedAt = now, dirty = true)
            tasks = tasks.map { if (it.id == t.id) updated else it }
            scope.launch {
                withContext(Dispatchers.IO) { repo.upsert(updated) }
                val list = withContext(Dispatchers.IO) { repo.all() }
                tasks = list
                withContext(Dispatchers.IO) {
                    Reminders.scheduleAll(appContext, list)
                    HomeWidget.updateAll(appContext)
                }
                event = UiEvent("Marked not done", true)
            }
        }
    }

    fun deleteTask(t: Task) {
        undoTask = t
        val tomb = t.copy(deleted = true, updatedAt = System.currentTimeMillis(), dirty = true)
        tasks = tasks.filter { it.id != t.id }
        scope.launch {
            withContext(Dispatchers.IO) { repo.upsert(tomb) }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            event = UiEvent("Task deleted", true)
        }
    }

    fun undoLast() {
        val prev = undoTask ?: return
        undoTask = null
        justTicked = emptySet()
        persist(prev.copy(updatedAt = System.currentTimeMillis(), dirty = true), "Undone")
    }

    fun pickAccent(argb: Int) {
        accent = argb
        Prefs.setAccent(appContext, argb)
    }

    fun setSyncCode(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        Prefs.setSyncCode(appContext, clean)
        searchCode = clean
        scope.launch {
            withContext(Dispatchers.IO) { repo.markAllDirty() }
            syncNow(false)
        }
    }

    fun setSound(on: Boolean) {
        soundOn = on
        Prefs.setSound(appContext, on)
    }

    fun setReminderTimes(eveMinutes: Int, mornMinutes: Int) {
        Prefs.setEveMinutes(appContext, eveMinutes)
        Prefs.setMornMinutes(appContext, mornMinutes)
        scope.launch {
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, repo.all())
            }
            event = UiEvent("Reminder times saved", false)
        }
    }
}
