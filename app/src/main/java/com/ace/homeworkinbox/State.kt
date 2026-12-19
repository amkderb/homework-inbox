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
import java.util.Calendar
import java.util.UUID

data class UiEvent(val text: String, val canUndo: Boolean, val stamp: Long = System.nanoTime())

class AppState(context: Context) {
    val appContext: Context = context.applicationContext
    private val repo = TaskRepository(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var tasks by mutableStateOf<List<Task>>(emptyList())
    var syncing by mutableStateOf(false)
    var accent by mutableStateOf(Prefs.accent(appContext))
    var amoled by mutableStateOf(Prefs.amoled(appContext))
    var subjects by mutableStateOf(SubjectStore.all())
    var event by mutableStateOf<UiEvent?>(null)
    var syncStatus by mutableStateOf(initialSyncStatus())
    var syncOk by mutableStateOf<Boolean?>(null)
    var syncLine by mutableStateOf(if (Prefs.lastSync(appContext) > 0) "Synced " + formatClock(Prefs.lastSync(appContext)) else "")
    var soundOn by mutableStateOf(Prefs.sound(appContext))
    var searchCode by mutableStateOf(Prefs.syncCode(appContext))
    var justTicked by mutableStateOf<Set<String>>(emptySet())
    private var undoTask: Task? = null
    private var undoSpawnId: String? = null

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

    fun addTask(
        title: String,
        subject: String,
        dueAt: Long?,
        note: String,
        priority: Int,
        photo: String?,
        repeat: String = "none",
        remindMode: String = "default",
        remindAt: Long? = null,
        checklist: List<CheckItem> = emptyList()
    ) {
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
            syncKey = Prefs.syncCode(appContext),
            repeat = repeat,
            remindMode = remindMode,
            remindAt = remindAt,
            checklist = checklist
        )
        persist(t, "Task added")
    }

    fun updateTask(t: Task) {
        val old = tasks.firstOrNull { it.id == t.id }
        val oldPhoto = old?.photo
        if (oldPhoto != null && oldPhoto != t.photo) {
            scope.launch {
                withContext(Dispatchers.IO) { deletePhotoFile(oldPhoto) }
            }
        }
        persist(t.copy(updatedAt = System.currentTimeMillis(), dirty = true), "Task saved")
    }

    private fun persist(t: Task, msg: String, removeId: String? = null) {
        undoTask = null
        undoSpawnId = null
        justTicked = emptySet()
        tasks = tasks.filter { it.id != t.id && it.id != removeId } + t
        event = UiEvent(msg, false)
        scope.launch {
            withContext(Dispatchers.IO) {
                if (removeId != null) repo.deleteHard(removeId)
                repo.upsert(t)
            }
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
        undoSpawnId = null
        if (!t.done) {
            justTicked = justTicked + t.id
            val updated = t.copy(done = true, updatedAt = now, dirty = true)
            scope.launch {
                var spawnedId: String? = null
                withContext(Dispatchers.IO) {
                    repo.upsert(updated)
                    if (updated.repeat != "none" && updated.dueAt != null) {
                        spawnedId = spawnNextCopy(repo, updated, now)?.id
                    }
                }
                undoSpawnId = spawnedId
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

    fun completeMany(ids: Set<String>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        undoTask = null
        undoSpawnId = null
        justTicked = emptySet()
        val targets = tasks.filter { ids.contains(it.id) && !it.done && !it.deleted }
        if (targets.isEmpty()) return
        tasks = tasks.map { cur ->
            if (ids.contains(cur.id) && !cur.done) cur.copy(done = true, updatedAt = now, dirty = true) else cur
        }
        scope.launch {
            withContext(Dispatchers.IO) {
                for (t in targets) {
                    val u = t.copy(done = true, updatedAt = now, dirty = true)
                    repo.upsert(u)
                    if (u.repeat != "none" && u.dueAt != null) spawnNextCopy(repo, u, now)
                }
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            event = UiEvent(targets.size.toString() + " marked done", false)
        }
    }

    fun deleteMany(ids: Set<String>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        undoTask = null
        undoSpawnId = null
        justTicked = emptySet()
        val targets = tasks.filter { ids.contains(it.id) && !it.deleted }
        if (targets.isEmpty()) return
        tasks = tasks.filter { !ids.contains(it.id) }
        scope.launch {
            withContext(Dispatchers.IO) {
                for (t in targets) {
                    repo.upsert(t.copy(deleted = true, updatedAt = now, dirty = true, photo = null))
                    deletePhotoFile(t.photo)
                }
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            event = UiEvent(targets.size.toString() + " deleted", false)
        }
    }

    fun moveManyToToday(ids: Set<String>) {
        moveManyToDay(ids, startOfDay(System.currentTimeMillis()), "today")
    }

    fun moveManyToTomorrow(ids: Set<String>) {
        moveManyToDay(ids, addDays(startOfDay(System.currentTimeMillis()), 1), "tomorrow")
    }

    private fun moveManyToDay(ids: Set<String>, dayStart: Long, label: String) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        undoTask = null
        undoSpawnId = null
        justTicked = emptySet()
        val targets = tasks.filter { ids.contains(it.id) && !it.deleted && !it.done }
        if (targets.isEmpty()) return
        val updated = ArrayList<Task>()
        for (t in targets) {
            val d = t.dueAt
            val at = when {
                d == null -> setTimeOfDay(dayStart, 23, 59)
                isAllDay(d) -> setTimeOfDay(dayStart, 23, 59)
                else -> {
                    val c = Calendar.getInstance()
                    c.timeInMillis = d
                    val same = setTimeOfDay(dayStart, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
                    if (same <= now) setTimeOfDay(dayStart, 23, 59) else same
                }
            }
            if (at != d) updated.add(t.copy(dueAt = at, updatedAt = now, dirty = true))
        }
        if (updated.isEmpty()) {
            event = UiEvent("Already " + label, false)
            return
        }
        tasks = tasks.map { cur ->
            val u = updated.firstOrNull { it.id == cur.id }
            u ?: cur
        }
        scope.launch {
            withContext(Dispatchers.IO) {
                for (t in updated) repo.upsert(t)
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            event = UiEvent(updated.size.toString() + " moved to " + label, false)
        }
    }

    fun toggleChecklist(t: Task, index: Int) {
        if (index < 0 || index >= t.checklist.size) return
        val updated = t.copy(
            checklist = t.checklist.mapIndexed { i, c -> if (i == index) c.copy(done = !c.done) else c },
            updatedAt = System.currentTimeMillis(),
            dirty = true
        )
        tasks = tasks.map { if (it.id == updated.id) updated else it }
        if (updated.checklist.isNotEmpty() && updated.checklist.all { it.done }) {
            event = UiEvent("All steps done", false)
        }
        scope.launch {
            withContext(Dispatchers.IO) { repo.upsert(updated) }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
        }
    }

    fun skipTask(t: Task) {
        if (t.repeat == "none" || t.dueAt == null) return
        val next = advanceRepeat(t.dueAt, t.repeat) ?: return
        val updated = t.copy(dueAt = next, updatedAt = System.currentTimeMillis(), dirty = true)
        persist(updated, "Skipped to " + dayLabel(next, System.currentTimeMillis()))
    }

    fun deleteTask(t: Task) {
        undoTask = if (t.photo != null) t.copy(photo = null) else t
        undoSpawnId = null
        val tomb = t.copy(deleted = true, updatedAt = System.currentTimeMillis(), dirty = true, photo = null)
        tasks = tasks.filter { it.id != t.id }
        scope.launch {
            withContext(Dispatchers.IO) {
                repo.upsert(tomb)
                deletePhotoFile(t.photo)
            }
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
        val spawned = undoSpawnId
        undoSpawnId = null
        justTicked = emptySet()
        persist(prev.copy(updatedAt = System.currentTimeMillis(), dirty = true), "Undone", spawned)
    }

    fun rescheduleOverdue() {
        val now = System.currentTimeMillis()
        val todayStart = startOfDay(now)
        val overdue = tasks.filter { !it.deleted && !it.done && it.dueAt != null && it.dueAt < now }
        if (overdue.isEmpty()) {
            event = UiEvent("Nothing overdue", false)
            return
        }
        val updated = ArrayList<Task>()
        for (t in overdue) {
            val d = t.dueAt ?: continue
            val at = if (isAllDay(d)) {
                setTimeOfDay(todayStart, 23, 59)
            } else {
                val c = Calendar.getInstance()
                c.timeInMillis = d
                val same = setTimeOfDay(todayStart, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
                if (same <= now) setTimeOfDay(todayStart, 23, 59) else same
            }
            updated.add(t.copy(dueAt = at, updatedAt = now, dirty = true))
        }
        undoTask = null
        undoSpawnId = null
        justTicked = emptySet()
        tasks = tasks.map { cur ->
            val u = updated.firstOrNull { it.id == cur.id }
            u ?: cur
        }
        scope.launch {
            withContext(Dispatchers.IO) {
                for (t in updated) repo.upsert(t)
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            event = UiEvent(updated.size.toString() + " moved to today", false)
        }
    }

    fun clearArchive() {
        val now = System.currentTimeMillis()
        val doneTasks = tasks.filter { !it.deleted && it.done }
        if (doneTasks.isEmpty()) return
        undoTask = null
        undoSpawnId = null
        justTicked = emptySet()
        tasks = tasks.filter { !(!it.deleted && it.done) }
        scope.launch {
            withContext(Dispatchers.IO) {
                for (t in doneTasks) {
                    repo.upsert(t.copy(deleted = true, updatedAt = now, dirty = true, photo = null))
                    deletePhotoFile(t.photo)
                }
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            event = UiEvent("Archive cleared", false)
        }
    }

    fun pickAccent(argb: Int) {
        accent = argb
        Prefs.setAccent(appContext, argb)
    }

    fun pickAmoled(on: Boolean) {
        amoled = on
        Prefs.setAmoled(appContext, on)
        HWColors.setAmoled(on)
    }

    fun addSubject(name: String, argb: Int): String? {
        val err = SubjectStore.add(appContext, name, argb)
        subjects = SubjectStore.all()
        return err
    }

    fun removeSubject(name: String) {
        if (SubjectStore.remove(appContext, name)) {
            subjects = SubjectStore.all()
            event = UiEvent("Subject removed", false)
        }
    }

    fun refreshSubjects() {
        subjects = SubjectStore.all()
    }

    fun importBackup(text: String) {
        scope.launch {
            val n = withContext(Dispatchers.IO) {
                try {
                    Backup.importJson(appContext, repo, text)
                } catch (e: Exception) {
                    -1
                }
            }
            if (n < 0) {
                event = UiEvent("Backup could not be read", false)
                return@launch
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            event = UiEvent("Imported " + n + " tasks", false)
            syncNow(true)
        }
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
