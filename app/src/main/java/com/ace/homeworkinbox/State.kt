package com.ace.homeworkinbox

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
    var profileKey by mutableStateOf(Prefs.profileKey(appContext))
    var justTicked by mutableStateOf<Set<String>>(emptySet())
    var textScale by mutableStateOf(Prefs.textScale(appContext))
    var digestOn by mutableStateOf(Prefs.digestOn(appContext))
    var digestMinutes by mutableStateOf(Prefs.digestMinutes(appContext))
    var eveningOn by mutableStateOf(Prefs.eveningOn(appContext))
    var eveningMinutes by mutableStateOf(Prefs.eveningMinutes(appContext))
    var exams by mutableStateOf(ExamStore.all(appContext))
    var focusTaskId by mutableStateOf(Prefs.focusTaskId(appContext))
    var focusTitle by mutableStateOf(Prefs.focusTitle(appContext))
    var focusEndsAt by mutableStateOf(Prefs.focusEndsAt(appContext))
    var focusPausedMs by mutableStateOf(Prefs.focusPausedMs(appContext))
    var focusPlannedMs by mutableStateOf(Prefs.focusPlannedMs(appContext))
    var focusMinutes by mutableStateOf(decodeFocusMinutes(Prefs.focusMinutes(appContext)))
    var deletedTasks by mutableStateOf<List<Task>>(emptyList())
    var statsKey by mutableStateOf(0)
    var examRemindersOn by mutableStateOf(Prefs.examReminders(appContext))
    var autoSyncOn by mutableStateOf(Prefs.autoSync(appContext))
    var weeklyOn by mutableStateOf(Prefs.weeklyOn(appContext))
    var weeklyMinutes by mutableStateOf(Prefs.weeklyMinutes(appContext))
    private var autoSyncJob: Job? = null
    private var undoItems: List<Task> = emptyList()
    private var undoSpawnIds: List<String> = emptyList()

    fun viewingShared(): Boolean = Prefs.profileKey(appContext) != "ace"

    fun isSharedTask(t: Task): Boolean = t.syncKey == Prefs.syncCode(appContext) && !Prefs.isLocalKey(t.syncKey)

    private fun canEditTask(t: Task): Boolean = !viewingShared() || !isSharedTask(t)

    private fun initialSyncStatus(): String {
        val last = Prefs.lastSync(appContext)
        return if (last > 0) "Last sync " + formatDateTime(last) else "Not synced yet"
    }

    private fun scheduleAutoSync() {
        if (!autoSyncOn) return
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            delay(3500)
            if (!syncing) syncNow(true)
        }
    }

    fun load() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { repo.all() }
            val del = withContext(Dispatchers.IO) { repo.deleted() }
            tasks = list
            deletedTasks = del
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
        }
    }

    fun refreshDeleted() {
        scope.launch {
            deletedTasks = withContext(Dispatchers.IO) { repo.deleted() }
        }
    }

    fun open() {
        load()
        syncNow(true)
        DailyDigest.schedule(appContext)
        EveningCheck.schedule(appContext)
        WeeklyRecap.schedule(appContext)
        ExamReminders.scheduleAll(appContext, exams)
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
            syncKey = Prefs.newTaskKey(appContext),
            repeat = repeat,
            remindMode = remindMode,
            remindAt = remindAt,
            checklist = checklist
        )
        persist(t, "Task added")
    }

    fun updateTask(t: Task) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared task: only your ticks are yours", false)
            return
        }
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
        undoItems = emptyList()
        undoSpawnIds = emptyList()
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
            scheduleAutoSync()
        }
    }

    fun toggleDone(t: Task) {
        val now = System.currentTimeMillis()
        undoItems = listOf(t)
        undoSpawnIds = emptyList()
        if (!t.done) {
            recordDoneNow(appContext, now)
            statsKey++
            justTicked = justTicked + t.id
            val updated = t.copy(done = true, updatedAt = now, dirty = true)
            scope.launch {
                var spawnedId: String? = null
                withContext(Dispatchers.IO) {
                    repo.upsert(updated)
                    if (updated.repeat != "none" && updated.dueAt != null && canEditTask(updated)) {
                        spawnedId = spawnNextCopy(repo, updated, now)?.id
                    }
                }
                undoSpawnIds = listOfNotNull(spawnedId)
                delay(900)
                justTicked = justTicked - t.id
                val list = withContext(Dispatchers.IO) { repo.all() }
                tasks = list
                withContext(Dispatchers.IO) {
                    Reminders.scheduleAll(appContext, list)
                    HomeWidget.updateAll(appContext)
                }
            scheduleAutoSync()
                event = UiEvent("Marked done", true)
            }
        } else {
            undoItems = listOf(t)
            undoSpawnIds = emptyList()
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
            scheduleAutoSync()
                event = UiEvent("Marked not done", true)
            }
        }
    }

    fun completeMany(ids: Set<String>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        justTicked = emptySet()
        val targets = tasks.filter { ids.contains(it.id) && !it.done && !it.deleted }
        if (targets.isEmpty()) return
        recordDoneNow(appContext, now, targets.size)
        statsKey++
        undoItems = targets
        undoSpawnIds = emptyList()
        tasks = tasks.map { cur ->
            if (ids.contains(cur.id) && !cur.done) cur.copy(done = true, updatedAt = now, dirty = true) else cur
        }
        scope.launch {
            val spawned = ArrayList<String>()
            withContext(Dispatchers.IO) {
                for (t in targets) {
                    val u = t.copy(done = true, updatedAt = now, dirty = true)
                    repo.upsert(u)
                    if (u.repeat != "none" && u.dueAt != null && canEditTask(u)) {
                        val next = spawnNextCopy(repo, u, now)
                        if (next != null) spawned.add(next.id)
                    }
                }
            }
            undoSpawnIds = spawned
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
            event = UiEvent(targets.size.toString() + " marked done", true)
        }
    }

    fun deleteMany(ids: Set<String>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        justTicked = emptySet()
        val targets = tasks.filter { ids.contains(it.id) && !it.deleted && canEditTask(it) }
        if (targets.isEmpty()) {
            if (viewingShared() && ids.isNotEmpty()) event = UiEvent("Shared tasks stay on the list", false)
            return
        }
        undoItems = targets.map { it.copy(photo = null) }
        undoSpawnIds = emptyList()
        tasks = tasks.filter { !ids.contains(it.id) }
        scope.launch {
            withContext(Dispatchers.IO) {
                for (t in targets) {
                    repo.upsert(t.copy(deleted = true, updatedAt = now, dirty = true, photo = null))
                    deletePhotoFile(t.photo)
                }
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            val del = withContext(Dispatchers.IO) { repo.deleted() }
            tasks = list
            deletedTasks = del
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
            event = UiEvent(targets.size.toString() + " deleted", true)
        }
    }

    fun moveManyToToday(ids: Set<String>) {
        moveManyToDay(ids, startOfDay(System.currentTimeMillis()), "today")
    }

    fun moveManyToTomorrow(ids: Set<String>) {
        moveManyToDay(ids, addDays(startOfDay(System.currentTimeMillis()), 1), "tomorrow")
    }

    fun moveManyToNextWeek(ids: Set<String>) {
        moveManyToDay(ids, addDays(startOfDay(System.currentTimeMillis()), 7), "next week")
    }

    fun duplicateTask(t: Task) {
        val now = System.currentTimeMillis()
        val copy = t.copy(
            id = UUID.randomUUID().toString(),
            done = false,
            updatedAt = now,
            deleted = false,
            photo = null,
            dirty = true,
            syncKey = Prefs.newTaskKey(appContext),
            checklist = t.checklist.map { it.copy(done = false) }
        )
        persist(copy, "Task duplicated")
    }

    private fun moveManyToDay(ids: Set<String>, dayStart: Long, label: String) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        justTicked = emptySet()
        val targets = tasks.filter { ids.contains(it.id) && !it.deleted && !it.done && canEditTask(it) }
        if (targets.isEmpty()) {
            if (viewingShared() && ids.isNotEmpty()) event = UiEvent("Shared tasks stay as they are", false)
            return
        }
        undoItems = targets
        undoSpawnIds = emptyList()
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
            scheduleAutoSync()
            event = UiEvent(updated.size.toString() + " moved to " + label, true)
        }
    }

    fun toggleChecklist(t: Task, index: Int) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared checklist is read-only", false)
            return
        }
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
            scheduleAutoSync()
        }
    }

    fun skipTask(t: Task) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared tasks stay as they are", false)
            return
        }
        if (t.repeat == "none" || t.dueAt == null) return
        val next = advanceRepeat(t.dueAt, t.repeat) ?: return
        val updated = t.copy(dueAt = next, updatedAt = System.currentTimeMillis(), dirty = true)
        persist(updated, "Skipped to " + dayLabel(next, System.currentTimeMillis()))
    }

    fun deleteTask(t: Task) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared tasks stay on the list", false)
            return
        }
        undoItems = listOf(if (t.photo != null) t.copy(photo = null) else t)
        undoSpawnIds = emptyList()
        val tomb = t.copy(deleted = true, updatedAt = System.currentTimeMillis(), dirty = true, photo = null)
        tasks = tasks.filter { it.id != t.id }
        scope.launch {
            withContext(Dispatchers.IO) {
                repo.upsert(tomb)
                deletePhotoFile(t.photo)
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            val del = withContext(Dispatchers.IO) { repo.deleted() }
            tasks = list
            deletedTasks = del
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
            event = UiEvent("Task deleted", true)
        }
    }

    fun undoLast() {
        val prev = undoItems
        if (prev.isEmpty()) return
        val spawned = undoSpawnIds
        undoItems = emptyList()
        undoSpawnIds = emptyList()
        justTicked = emptySet()
        val now = System.currentTimeMillis()
        tasks = tasks.filter { it.id !in spawned }
        scope.launch {
            withContext(Dispatchers.IO) {
                for (id in spawned) repo.deleteHard(id)
                for (t in prev) repo.upsert(t.copy(updatedAt = now, dirty = true))
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
            event = UiEvent("Undone", false)
        }
    }

    fun rescheduleOverdue() {
        val now = System.currentTimeMillis()
        val todayStart = startOfDay(now)
        val overdue = tasks.filter { !it.deleted && !it.done && it.dueAt != null && it.dueAt < now && canEditTask(it) }
        if (overdue.isEmpty()) {
            event = UiEvent(if (viewingShared() && tasks.any { !it.deleted && !it.done && it.dueAt != null && it.dueAt < now }) "Shared tasks stay as they are" else "Nothing overdue", false)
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
        undoItems = overdue
        undoSpawnIds = emptyList()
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
            scheduleAutoSync()
            event = UiEvent(updated.size.toString() + " moved to today", true)
        }
    }

    fun clearArchive() {
        val now = System.currentTimeMillis()
        val doneTasks = tasks.filter { !it.deleted && it.done && canEditTask(it) }
        if (doneTasks.isEmpty()) {
            if (viewingShared()) event = UiEvent("Shared tasks stay on the list", false)
            return
        }
        undoItems = doneTasks.map { it.copy(photo = null) }
        undoSpawnIds = emptyList()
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
            val del = withContext(Dispatchers.IO) { repo.deleted() }
            tasks = list
            deletedTasks = del
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
            event = UiEvent("Archive cleared", true)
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
            subjects = SubjectStore.all()
            exams = ExamStore.all(appContext)
            statsKey++
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                ExamReminders.scheduleAll(appContext, exams)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
            event = UiEvent("Imported " + n + " tasks", false)
            syncNow(true)
        }
    }

    fun setSyncCode(code: String) {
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
    }

    fun setSound(on: Boolean) {
        soundOn = on
        Prefs.setSound(appContext, on)
    }

    fun setAutoSync(on: Boolean) {
        autoSyncOn = on
        Prefs.setAutoSync(appContext, on)
        event = UiEvent(if (on) "Auto sync on" else "Auto sync off", false)
        if (on) scheduleAutoSync()
    }

    fun setWeekly(on: Boolean) {
        weeklyOn = on
        Prefs.setWeeklyOn(appContext, on)
        WeeklyRecap.schedule(appContext)
        event = UiEvent(if (on) "Weekly recap on" else "Weekly recap off", false)
    }

    fun setWeeklyTime(minutes: Int) {
        val m = ((minutes % 1440) + 1440) % 1440
        weeklyMinutes = m
        Prefs.setWeeklyMinutes(appContext, m)
        WeeklyRecap.schedule(appContext)
    }

    fun setDigest(on: Boolean) {
        digestOn = on
        Prefs.setDigestOn(appContext, on)
        DailyDigest.schedule(appContext)
        event = UiEvent(if (on) "Daily summary on" else "Daily summary off", false)
    }

    fun setDigestTime(minutes: Int) {
        val m = ((minutes % 1440) + 1440) % 1440
        digestMinutes = m
        Prefs.setDigestMinutes(appContext, m)
        DailyDigest.schedule(appContext)
    }

    fun pickTextScale(v: Float) {
        textScale = v
        Prefs.setTextScale(appContext, v)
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

    fun addMany(drafts: List<TaskDraft>) {
        if (drafts.isEmpty()) return
        val now = System.currentTimeMillis()
        undoItems = emptyList()
        undoSpawnIds = emptyList()
        justTicked = emptySet()
        val code = Prefs.newTaskKey(appContext)
        val created = ArrayList<Task>()
        for ((i, d) in drafts.withIndex()) {
            created.add(
                Task(
                    id = UUID.randomUUID().toString(),
                    title = d.title.trim(),
                    subject = d.subject,
                    dueAt = d.dueAt,
                    note = "",
                    done = false,
                    priority = 1,
                    updatedAt = now + i,
                    deleted = false,
                    source = null,
                    photo = null,
                    dirty = true,
                    syncKey = code
                )
            )
        }
        tasks = tasks + created
        event = UiEvent("Added " + created.size + (if (created.size == 1) " task" else " tasks"), false)
        scope.launch {
            withContext(Dispatchers.IO) {
                for (t in created) repo.upsert(t)
            }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
        }
    }

    fun addExam(name: String, subject: String, at: Long) {
        exams = ExamStore.add(appContext, name, subject, at)
        ExamReminders.scheduleAll(appContext, exams)
        event = UiEvent("Exam added", false)
    }

    fun removeExam(id: String) {
        exams = ExamStore.remove(appContext, id)
        ExamReminders.scheduleAll(appContext, exams)
        event = UiEvent("Exam removed", false)
    }

    fun setExamReminders(on: Boolean) {
        examRemindersOn = on
        Prefs.setExamReminders(appContext, on)
        ExamReminders.scheduleAll(appContext, exams)
        event = UiEvent(if (on) "Exam reminders on" else "Exam reminders off", false)
    }

    fun setEvening(on: Boolean) {
        eveningOn = on
        Prefs.setEveningOn(appContext, on)
        EveningCheck.schedule(appContext)
        event = UiEvent(if (on) "Evening check on" else "Evening check off", false)
    }

    fun setEveningTime(minutes: Int) {
        val m = ((minutes % 1440) + 1440) % 1440
        eveningMinutes = m
        Prefs.setEveningMinutes(appContext, m)
        EveningCheck.schedule(appContext)
    }

    fun quickAdd(raw: String) {
        val s = raw.trim()
        if (s.isEmpty()) return
        val p = parseQuickText(s)
        val title = p.title.trim().ifEmpty { s }
        val due = p.dueAt
        addTask(title, p.subject, due, "", p.priority, null)
        val extra = (if (due != null) " \u00b7 " + dueText(due, System.currentTimeMillis()) else "") + (if (p.priority >= 2) " \u00b7 high" else "")
        event = UiEvent("Added " + title.take(24) + extra, false)
    }

    fun moveTaskToDay(t: Task, dayStart: Long) {
        if (!canEditTask(t)) {
            event = UiEvent("Shared tasks stay as they are", false)
            return
        }
        val now = System.currentTimeMillis()
        val oldDue = t.dueAt
        val base = startOfDay(dayStart)
        val at = if (oldDue != null && !isAllDay(oldDue)) {
            val c = Calendar.getInstance()
            c.timeInMillis = oldDue
            val same = setTimeOfDay(base, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
            if (same <= now) setTimeOfDay(base, 23, 59) else same
        } else {
            setTimeOfDay(base, 23, 59)
        }
        undoItems = listOf(t)
        undoSpawnIds = emptyList()
        justTicked = emptySet()
        val updated = t.copy(dueAt = at, updatedAt = now, dirty = true)
        tasks = tasks.map { if (it.id == updated.id) updated else it }
        scope.launch {
            withContext(Dispatchers.IO) { repo.upsert(updated) }
            val list = withContext(Dispatchers.IO) { repo.all() }
            tasks = list
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
            event = UiEvent("Moved to " + dayLabel(at, now), true)
        }
    }

    fun startFocus(t: Task, minutes: Int = 25) {
        val now = System.currentTimeMillis()
        val planned = minutes * 60000L
        focusTaskId = t.id
        focusTitle = t.title
        focusPlannedMs = planned
        focusEndsAt = now + planned
        focusPausedMs = 0L
        Prefs.setFocusTaskId(appContext, focusTaskId)
        Prefs.setFocusTitle(appContext, focusTitle)
        Prefs.setFocusPlannedMs(appContext, planned)
        Prefs.setFocusEndsAt(appContext, focusEndsAt)
        Prefs.setFocusPausedMs(appContext, 0L)
        event = UiEvent("Focus " + minutes + " min \u00b7 " + t.title.take(22), false)
    }

    fun pauseFocus() {
        if (focusEndsAt <= 0L) return
        val rem = (focusEndsAt - System.currentTimeMillis()).coerceAtLeast(0L)
        focusEndsAt = 0L
        focusPausedMs = rem
        Prefs.setFocusEndsAt(appContext, 0L)
        Prefs.setFocusPausedMs(appContext, rem)
    }

    fun resumeFocus() {
        if (focusTaskId.isEmpty() || focusEndsAt > 0L) return
        val rem = if (focusPausedMs > 0L) focusPausedMs else focusPlannedMs
        focusEndsAt = System.currentTimeMillis() + rem
        focusPausedMs = 0L
        Prefs.setFocusEndsAt(appContext, focusEndsAt)
        Prefs.setFocusPausedMs(appContext, 0L)
    }

    fun finishFocus(completed: Boolean) {
        val id = focusTaskId
        if (id.isEmpty()) return
        val now = System.currentTimeMillis()
        val remaining = if (focusEndsAt > 0L) (focusEndsAt - now).coerceAtLeast(0L) else focusPausedMs
        val elapsed = (focusPlannedMs - remaining).coerceAtLeast(0L)
        val credited = if (completed) Math.round(focusPlannedMs / 60000.0).toInt() else Math.floor(elapsed / 60000.0).toInt()
        val title = focusTitle
        if (credited > 0) {
            val updatedMap = focusMinutes + (id to ((focusMinutes[id] ?: 0) + credited))
            Prefs.setFocusMinutes(appContext, encodeFocusMinutes(updatedMap))
            bumpFocusDay(appContext, now, credited)
            focusMinutes = updatedMap
        }
        statsKey++
        focusTaskId = ""
        focusTitle = ""
        focusEndsAt = 0L
        focusPausedMs = 0L
        focusPlannedMs = 0L
        Prefs.setFocusTaskId(appContext, "")
        Prefs.setFocusTitle(appContext, "")
        Prefs.setFocusEndsAt(appContext, 0L)
        Prefs.setFocusPausedMs(appContext, 0L)
        Prefs.setFocusPlannedMs(appContext, 0L)
        if (completed) {
            showFocusDone(appContext, title, credited)
            event = UiEvent("Focus done \u00b7 " + credited + " min", false)
        } else if (credited > 0) {
            event = UiEvent("Focus stopped \u00b7 " + credited + " min logged", false)
        } else {
            event = UiEvent("Focus stopped", false)
        }
    }

    fun restoreTask(t: Task) {
        if (viewingShared() && isSharedTask(t)) {
            event = UiEvent("That task was removed from the shared list", false)
            return
        }
        val now = System.currentTimeMillis()
        val restored = t.copy(deleted = false, updatedAt = now, dirty = true, syncKey = Prefs.newTaskKey(appContext))
        undoItems = emptyList()
        undoSpawnIds = emptyList()
        justTicked = emptySet()
        tasks = tasks.filter { it.id != t.id } + restored
        deletedTasks = deletedTasks.filter { it.id != t.id }
        scope.launch {
            withContext(Dispatchers.IO) { repo.upsert(restored) }
            val list = withContext(Dispatchers.IO) { repo.all() }
            val del = withContext(Dispatchers.IO) { repo.deleted() }
            tasks = list
            deletedTasks = del
            withContext(Dispatchers.IO) {
                Reminders.scheduleAll(appContext, list)
                HomeWidget.updateAll(appContext)
            }
            scheduleAutoSync()
            event = UiEvent("Task restored", false)
        }
    }
}
