import os

BASE = "app/src/main/java/com/ace/homeworkinbox/"


def edit(path, fn):
    full = os.path.join(BASE, path) if not path.startswith(".") and not path.startswith("app/") and not path.startswith("README") else path
    s = open(full, encoding="utf-8").read()
    s2 = fn(s)
    if s2 == s:
        raise SystemExit("NO CHANGE for " + full)
    open(full, "w", encoding="utf-8").write(s2)
    print("patched", full)


def rep(old, new, count=None):
    def inner(s):
        if old not in s:
            raise SystemExit("NOT FOUND: " + old[:80])
        if count is None:
            return s.replace(old, new)
        return s.replace(old, new, count)
    return inner


WKEY = "sb_publishable_MyAImVTKcCJxN6d0EsT3w3g_A9vxtc-V"
RKEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"
edit(BASE + "Sync.kt", lambda s: s.replace(WKEY, RKEY) if WKEY in s else (_ for _ in ()).throw(SystemExit("key not found")))
edit("README-PALLY.md", lambda s: s.replace(WKEY, RKEY) if WKEY in s else (_ for _ in ()).throw(SystemExit("key not found in readme")))

edit("app/build.gradle.kts", lambda s: s.replace("versionCode = 1", "versionCode = 2").replace('versionName = "1.0"', 'versionName = "1.1"'))

edit(BASE + "Theme.kt", lambda s: s + '\nconst val APP_VERSION = "1.1"\n')

edit(BASE + "Util.kt", rep("fun hexOf(argb: Int): String", "fun shiftMinutes(millis: Long, mins: Int): Long {\n    val c = Calendar.getInstance()\n    c.timeInMillis = millis\n    c.add(Calendar.MINUTE, mins)\n    return c.timeInMillis\n}\n\nfun hexOf(argb: Int): String"))

edit(BASE + "Reminders.kt", rep(
    "        try {\n            NotificationManagerCompat.from(context).notify(t.id.hashCode(), n)\n        } catch (e: SecurityException) {\n        }\n    }\n}",
    "        try {\n            NotificationManagerCompat.from(context).notify(t.id.hashCode(), n)\n        } catch (e: SecurityException) {\n        }\n    }\n\n    fun showTest(context: Context) {\n        ensureChannels(context)\n        if (Build.VERSION.SDK_INT >= 33) {\n            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED\n            if (!ok) return\n        }\n        val channel = if (Prefs.sound(context)) CHANNEL_ON else CHANNEL_SILENT\n        val open = Intent(context, MainActivity::class.java)\n        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP\n        val pi = PendingIntent.getActivity(context, 777, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)\n        val n = NotificationCompat.Builder(context, channel)\n            .setSmallIcon(R.drawable.ic_stat_homework)\n            .setContentTitle(\"Homework Inbox test reminder\")\n            .setContentText(\"Reminders are working\")\n            .setAutoCancel(true)\n            .setContentIntent(pi)\n            .build()\n        try {\n            NotificationManagerCompat.from(context).notify(777, n)\n        } catch (e: SecurityException) {\n        }\n    }\n}"
))


def state_patch(s):
    s = s.replace(
        "    var searchCode by mutableStateOf(Prefs.syncCode(appContext))",
        "    var searchCode by mutableStateOf(Prefs.syncCode(appContext))\n    var justTicked by mutableStateOf<Set<String>>(emptySet())",
    )
    s = s.replace(
        "        undoTask = null\n        tasks = tasks.filter { it.id != t.id } + t",
        "        undoTask = null\n        justTicked = emptySet()\n        tasks = tasks.filter { it.id != t.id } + t",
    )
    start = s.index("    fun toggleDone(t: Task) {")
    end = s.index("    fun deleteTask(t: Task) {")
    new = '''    fun toggleDone(t: Task) {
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

'''
    s = s[:start] + new + s[end:]
    s = s.replace(
        "        val prev = undoTask ?: return\n        undoTask = null",
        "        val prev = undoTask ?: return\n        undoTask = null\n        justTicked = emptySet()",
    )
    return s


edit(BASE + "State.kt", state_patch)


def taskcard_patch(s):
    s = s.replace(
        "fun TaskCard(t: Task, accent: Color, now: Long, onClick: () -> Unit, onToggle: () -> Unit) {",
        "fun TaskCard(t: Task, accent: Color, now: Long, ticked: Boolean = false, onClick: () -> Unit, onToggle: () -> Unit) {",
    )
    s = s.replace("t.done", "showDone")
    s = s.replace(
        "    val overdue = showDone",
        "    val showDone = t.done || ticked\n    val overdue = showDone",
    )
    s = s.replace(
        "    var thumb by remember(t.photo) { mutableStateOf<ImageBitmap?>(null) }",
        "    var showPhoto by remember { mutableStateOf(false) }\n    var thumb by remember(t.photo) { mutableStateOf<ImageBitmap?>(null) }",
    )
    s = s.replace(
        "import androidx.compose.foundation.layout.fillMaxWidth",
        "import androidx.compose.foundation.layout.fillMaxSize\nimport androidx.compose.foundation.layout.fillMaxWidth",
    )
    s = s.replace(
        "import androidx.compose.material3.Text",
        "import androidx.compose.material3.Text\nimport androidx.compose.ui.window.Dialog\nimport androidx.compose.ui.window.DialogProperties",
    )
    old = '''        val bmp = thumb
        if (bmp != null) {
            Spacer(Modifier.width(8.dp))
            Image(
                bitmap = bmp,
                contentDescription = "Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
    }
}
'''
    new = '''        val bmp = thumb
        if (bmp != null) {
            Spacer(Modifier.width(8.dp))
            Image(
                bitmap = bmp,
                contentDescription = "Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showPhoto = true }
            )
        }
    }
    if (showPhoto) {
        Dialog(onDismissRequest = { showPhoto = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE6000000))
                    .clickable { showPhoto = false },
                contentAlignment = Alignment.Center
            ) {
                var big by remember { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(t.photo) {
                    val p = t.photo
                    if (p != null) big = withContext(Dispatchers.IO) { loadThumb(p, 1400) }
                }
                val b2 = big
                if (b2 != null) {
                    Image(
                        bitmap = b2,
                        contentDescription = "Full photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }
        }
    }
}
'''
    if old not in s:
        raise SystemExit("taskcard tail not found")
    return s.replace(old, new)


edit(BASE + "TaskCard.kt", taskcard_patch)

WEEK_NEW = '''@Composable
fun WeekStrip(tasks: List<Task>, now: Long, selectedDay: Long?, accent: Color, onPick: (Long) -> Unit) {
    val days = remember(now) {
        val out = ArrayList<Long>()
        val base = startOfDay(now)
        for (i in 0..6) out.add(addDays(base, i))
        out
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val today = startOfDay(now)
        for (d in days) {
            val cal = Calendar.getInstance()
            cal.timeInMillis = d
            val dow = SimpleDateFormat("EEE", Locale.getDefault()).format(Date(d))
            val dayNum = cal.get(Calendar.DAY_OF_MONTH)
            val has = tasks.any { !it.deleted && !it.done && it.dueAt != null && startOfDay(it.dueAt) == d }
            val sel = selectedDay != null && startOfDay(selectedDay) == d
            val isToday = today == d
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) accent.copy(alpha = 0.22f) else HWColors.Surface)
                    .border(
                        1.dp,
                        if (sel) accent else if (isToday) accent.copy(alpha = 0.5f) else HWColors.Border,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onPick(d) }
                    .padding(vertical = 8.dp)
                    .semantics { contentDescription = "Day " + dayNum },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(dow, color = if (sel || isToday) accent else HWColors.Muted, fontSize = 10.sp)
                Text(dayNum.toString(), color = HWColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (has) accent else Color.Transparent)
                )
            }
        }
    }
}

'''


def screens_patch(s):
    s = s.replace(
        "TaskCard(t, accent, now, onClick = { onOpen(t) }, onToggle = { state.toggleDone(t) })",
        "TaskCard(t, accent, now, ticked = state.justTicked.contains(t.id), onClick = { onOpen(t) }, onToggle = { state.toggleDone(t) })",
    )
    start = s.index("@Composable\nfun WeekStrip(")
    end = s.index("@Composable\nfun SubjectChips(")
    s = s[:start] + WEEK_NEW + s[end:]
    s = s.replace(
        "                    placeholder = { Text(\"Search tasks\", color = HWColors.Muted) },",
        "                    placeholder = { Text(\"Search tasks\", color = HWColors.Muted) },\n                    trailingIcon = { if (search.isNotEmpty()) Text(\"\\u2715\", color = HWColors.Muted, fontSize = 14.sp, modifier = Modifier.clickable { search = \"\" }.padding(8.dp)) },",
    )
    old = '''    val tomorrow = active.filter { it.dueAt != null && startOfDay(it.dueAt) == tomorrowStart }.sortedBy { it.dueAt }
    val sections = ArrayList<Section>()
    if (overdue.isNotEmpty()) sections.add(Section("Overdue", HWColors.Red, overdue))
    if (today.isNotEmpty()) sections.add(Section("Today", accent, today))
    if (tomorrow.isNotEmpty()) sections.add(Section("Tomorrow", HWColors.Text, tomorrow))'''
    new = '''    val tomorrow = active.filter { it.dueAt != null && startOfDay(it.dueAt) == tomorrowStart }.sortedBy { it.dueAt }
    val weekEnd = addDays(todayStart, 7)
    val later = active.filter {
        it.dueAt != null && it.dueAt >= now && startOfDay(it.dueAt) > tomorrowStart && startOfDay(it.dueAt) <= weekEnd
    }.sortedBy { it.dueAt }
    val sections = ArrayList<Section>()
    if (overdue.isNotEmpty()) sections.add(Section("Overdue", HWColors.Red, overdue))
    if (today.isNotEmpty()) sections.add(Section("Today", accent, today))
    if (tomorrow.isNotEmpty()) sections.add(Section("Tomorrow", HWColors.Text, tomorrow))
    if (later.isNotEmpty()) sections.add(Section("Later this week", HWColors.Text, later))'''
    if old not in s:
        raise SystemExit("today block not found")
    return s.replace(old, new)


edit(BASE + "Screens.kt", screens_patch)


def add_dialog_patch(s):
    s = s.replace(
        "    var camPath by remember { mutableStateOf<String?>(null) }",
        "    var camPath by remember { mutableStateOf<String?>(null) }\n    var subjectTouched by remember { mutableStateOf(existing != null) }",
    )
    s = s.replace(
        "                        onValueChange = { title = it },\n                        label = { Text(\"Task title\") },",
        "                        onValueChange = {\n                            title = it\n                            if (!subjectTouched) subject = guessSubject(it)\n                        },\n                        label = { Text(\"Task title\") },",
    )
    s = s.replace(
        "                                    .clickable { subject = s.name }",
        "                                    .clickable {\n                                        subject = s.name\n                                        subjectTouched = true\n                                    }",
    )
    old = '''                    val dAt = dueAt
                    if (dAt != null) {
                        Spacer(Modifier.height(6.dp))
                        Row('''
    new = '''                    val dAt = dueAt
                    if (dAt != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Time", color = HWColors.Muted, fontSize = 12.sp)
                            Spacer(Modifier.width(8.dp))
                            StepBtn("\\u2212", { dueAt = shiftMinutes(dAt, -15) }, accent)
                            Text(
                                if (isAllDay(dAt)) "All day" else timeLabel(dAt),
                                color = HWColors.Text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                            StepBtn("+", { dueAt = shiftMinutes(dAt, 15) }, accent)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row('''
    if old not in s:
        raise SystemExit("due block not found")
    return s.replace(old, new)


edit(BASE + "AddTaskDialog.kt", add_dialog_patch)


def main_activity_patch(s):
    s = s.replace(
        "import androidx.compose.material3.SnackbarHost",
        "import androidx.compose.material3.Snackbar\nimport androidx.compose.material3.SnackbarHost",
    )
    old = "            snackbarHost = { SnackbarHost(snack) },"
    new = '''            snackbarHost = {
                SnackbarHost(snack) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = HWColors.Card,
                        contentColor = HWColors.Text,
                        actionColor = accent,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            },'''
    if old not in s:
        raise SystemExit("snackbar host not found")
    return s.replace(old, new)


edit(BASE + "MainActivity.kt", main_activity_patch)


def settings_patch(s):
    old_ver = r'Text("Homework Inbox 1.0 \u00b7 Kotlin + Compose", color = HWColors.Muted, fontSize = 12.sp)'
    new_ver = r'Text("Homework Inbox " + APP_VERSION + " \u00b7 Kotlin + Compose", color = HWColors.Muted, fontSize = 12.sp)'
    if old_ver not in s:
        raise SystemExit("about version not found")
    s = s.replace(old_ver, new_ver)
    anchor = '''        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Text("Look"'''
    add = '''            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { Notifications.showTest(state.appContext) }) {
                    Text("Send test reminder", color = accent, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    try {
                        val i = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, state.appContext.packageName)
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        state.appContext.startActivity(i)
                    } catch (e: Exception) {
                    }
                }) {
                    Text("Notification settings", color = HWColors.Muted)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Text("Look"'''
    if anchor not in s:
        raise SystemExit("settings anchor not found")
    return s.replace(anchor, add, 1)


edit(BASE + "SettingsScreen.kt", settings_patch)

p = ".github/scripts/gauntlet.sh"
s = open(p, encoding="utf-8").read()
old = 'adb shell input text "Maths%sworkbook%spage%s42%sdue%stomorrow"'
new = 'adb shell input text "Maths%sworkbook"\nsleep 0.5\nadb shell input text "%spage%s42"\nsleep 0.5\nadb shell input text "%sdue%stomorrow"'
if old not in s:
    raise SystemExit("gauntlet text not found")
open(p, "w", encoding="utf-8").write(s.replace(old, new))
print("patched", p)

for rm in [".github/workflows/patch-1-1.yml", ".github/scripts/apply_1_1.py"]:
    if os.path.exists(rm):
        os.remove(rm)
print("ALL PATCHES APPLIED")
