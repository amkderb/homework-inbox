package com.ace.homeworkinbox

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

fun startOfDay(millis: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun addDays(millis: Long, days: Int): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    c.add(Calendar.DAY_OF_YEAR, days)
    return c.timeInMillis
}

fun dayLabel(dueAt: Long, now: Long): String {
    val d = startOfDay(dueAt)
    val t = startOfDay(now)
    return when (d) {
        t -> "Today"
        addDays(t, 1) -> "Tomorrow"
        addDays(t, -1) -> "Yesterday"
        else -> SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(dueAt))
    }
}

fun timeLabel(dueAt: Long): String {
    val c = Calendar.getInstance()
    c.timeInMillis = dueAt
    if (c.get(Calendar.HOUR_OF_DAY) == 23 && c.get(Calendar.MINUTE) == 59) return ""
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(dueAt))
}

fun dueText(dueAt: Long?, now: Long): String {
    if (dueAt == null) return "No due date"
    val label = dayLabel(dueAt, now)
    val time = timeLabel(dueAt)
    return if (time.isEmpty()) label else label + " \u00b7 " + time
}

fun dateLong(millis: Long): String =
    SimpleDateFormat("d MMMM", Locale.getDefault()).format(Date(millis))

fun formatClock(millis: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

fun formatDateTime(millis: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(millis))

fun setTimeOfDay(millis: Long, hour: Int, minute: Int): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    c.set(Calendar.HOUR_OF_DAY, hour)
    c.set(Calendar.MINUTE, minute)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun isAllDay(millis: Long): Boolean {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    return c.get(Calendar.HOUR_OF_DAY) == 23 && c.get(Calendar.MINUTE) == 59
}

fun isAt(millis: Long, hour: Int, minute: Int): Boolean {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    return c.get(Calendar.HOUR_OF_DAY) == hour && c.get(Calendar.MINUTE) == minute
}

fun withTime(dayStart: Long, previous: Long?): Long {
    if (previous != null) {
        val c = Calendar.getInstance()
        c.timeInMillis = previous
        val h = c.get(Calendar.HOUR_OF_DAY)
        val m = c.get(Calendar.MINUTE)
        return setTimeOfDay(dayStart, h, m)
    }
    return setTimeOfDay(dayStart, 23, 59)
}

fun shiftMinutes(millis: Long, mins: Int): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    c.add(Calendar.MINUTE, mins)
    return c.timeInMillis
}

fun hexOf(argb: Int): String = String.format("#%06X", 0xFFFFFF and argb)

fun parseHex(text: String): Int? {
    val clean = text.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    val v = clean.toLongOrNull(16) ?: return null
    return if (clean.length == 6) (0xFF000000L or v).toInt() else v.toInt()
}

fun loadThumb(path: String, req: Int = 220): ImageBitmap? {
    return try {
        val opts = BitmapFactory.Options()
        opts.inJustDecodeBounds = true
        BitmapFactory.decodeFile(path, opts)
        var sample = 1
        var w = opts.outWidth
        var h = opts.outHeight
        while (w / sample > req && h / sample > req) sample *= 2
        val o2 = BitmapFactory.Options()
        o2.inSampleSize = sample
        BitmapFactory.decodeFile(path, o2)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}

fun saveImageToFiles(context: Context, uri: Uri): String? {
    return try {
        val dir = File(context.filesDir, "photos")
        if (!dir.exists()) dir.mkdirs()
        val out = File(dir, "gal_" + System.currentTimeMillis() + ".jpg")
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { inp ->
            FileOutputStream(out).use { o -> inp.copyTo(o) }
        }
        out.absolutePath
    } catch (e: Exception) {
        null
    }
}

fun dayShort(dow: Int): String = when (dow) {
    Calendar.SUNDAY -> "Sun"
    Calendar.MONDAY -> "Mon"
    Calendar.TUESDAY -> "Tue"
    Calendar.WEDNESDAY -> "Wed"
    Calendar.THURSDAY -> "Thu"
    Calendar.FRIDAY -> "Fri"
    Calendar.SATURDAY -> "Sat"
    else -> "?"
}

fun parseRepeatDays(rule: String): List<Int> {
    if (!rule.startsWith("days:")) return emptyList()
    return rule.removePrefix("days:").split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.distinct().sorted()
}

fun repeatDaysRule(days: Collection<Int>): String = "days:" + days.filter { it in 1..7 }.distinct().sorted().joinToString(",")

fun repeatLabel(rule: String): String {
    if (rule.startsWith("days:")) {
        val days = parseRepeatDays(rule)
        if (days.isEmpty()) return "Weekly"
        return days.joinToString(", ") { dayShort(it) }
    }
    return when (rule) {
        "daily" -> "Daily"
        "weekdays" -> "Weekdays"
        "weekly" -> "Weekly"
        "biweekly" -> "Every 2 weeks"
        "monthly" -> "Monthly"
        else -> "Once"
    }
}

fun shareTaskText(context: Context, t: Task) {
    val lines = ArrayList<String>()
    lines.add(t.title + " (" + t.subject + ")")
    if (t.dueAt != null) lines.add("Due " + dueText(t.dueAt, System.currentTimeMillis()))
    if (t.note.isNotBlank()) lines.add(t.note)
    for (c in t.checklist) lines.add((if (c.done) "[x] " else "[ ] ") + c.text)
    val send = Intent(Intent.ACTION_SEND)
    send.type = "text/plain"
    send.putExtra(Intent.EXTRA_SUBJECT, t.title)
    send.putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
    try {
        context.startActivity(Intent.createChooser(send, "Share task"))
    } catch (e: Exception) {
    }
}

data class QuickParse(val title: String, val subject: String, val dueAt: Long?, val priority: Int)

fun parseQuickText(raw: String, now: Long = System.currentTimeMillis()): QuickParse {
    var text = raw.trim()
    var tagged: String? = null
    val tag = Regex("#([\\p{L}][\\p{L}\\p{N}_-]*)").find(text)
    if (tag != null) {
        val key = tag.groupValues[1].lowercase(Locale.getDefault()).replace("_", "").replace("-", "")
        val hit = SubjectStore.all().firstOrNull {
            val n = it.name.lowercase(Locale.getDefault()).replace(" ", "")
            n == key || (key.length >= 3 && n.startsWith(key))
        }
        if (hit != null) {
            tagged = hit.name
            text = text.removeRange(tag.range)
        }
    }
    var priority = 1
    val bang = Regex("(^|\\s)!!(?=\\s|$)")
    if (bang.containsMatchIn(text)) {
        priority = 2
        text = bang.replace(text, " ")
    }
    val urgent = Regex("\\b(urgent|important)\\b", RegexOption.IGNORE_CASE)
    if (urgent.containsMatchIn(text)) {
        priority = 2
        text = urgent.replace(text, " ")
    }
    val p = DateParser.parse(text.trim(), now)
    val title = p.title.trim().ifEmpty { raw.trim() }
    return QuickParse(title, tagged ?: guessSubject(title), p.dueAt, priority)
}

fun reminderSummary(mode: String, at: Long?): String = when (mode) {
    "off" -> "No reminder for this task"
    "before30" -> "Reminds 30 minutes before"
    "before60" -> "Reminds 1 hour before"
    "before180" -> "Reminds 3 hours before"
    "eve" -> "Reminds the evening before"
    "morning" -> "Reminds the morning of"
    "custom" -> if (at != null) "Reminds " + formatDateTime(at) else "Pick a reminder time"
    else -> "Uses the reminder times in Settings"
}

fun advanceRepeat(dueAt: Long, rule: String): Long? {
    val now = System.currentTimeMillis()
    val cal = Calendar.getInstance()
    cal.timeInMillis = dueAt
    if (rule.startsWith("days:")) {
        val days = parseRepeatDays(rule).toSet()
        if (days.isEmpty()) return advanceRepeat(dueAt, "weekly")
        var guard = 0
        while (guard < 500) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            guard++
            if (days.contains(cal.get(Calendar.DAY_OF_WEEK)) && cal.timeInMillis > now) break
        }
        return cal.timeInMillis
    }
    if (rule == "weekdays") {
        var guard = 0
        while (guard < 500) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            guard++
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val weekend = dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
            if (!weekend && cal.timeInMillis > now) break
        }
        return cal.timeInMillis
    }
    var unit = Calendar.DAY_OF_YEAR
    var step = 1
    when (rule) {
        "daily" -> { unit = Calendar.DAY_OF_YEAR; step = 1 }
        "weekly" -> { unit = Calendar.DAY_OF_YEAR; step = 7 }
        "biweekly" -> { unit = Calendar.DAY_OF_YEAR; step = 14 }
        "monthly" -> { unit = Calendar.MONTH; step = 1 }
        else -> return null
    }
    cal.add(unit, step)
    var guard = 0
    while (cal.timeInMillis <= now && guard < 500) {
        cal.add(unit, step)
        guard++
    }
    return cal.timeInMillis
}

fun spawnNextCopy(repo: TaskRepository, t: Task, now: Long): Task? {
    if (t.repeat == "none" || t.dueAt == null) return null
    val nextDue = advanceRepeat(t.dueAt, t.repeat) ?: return null
    val next = Task(
        id = UUID.randomUUID().toString(),
        title = t.title,
        subject = t.subject,
        dueAt = nextDue,
        note = t.note,
        done = false,
        priority = t.priority,
        updatedAt = now,
        deleted = false,
        source = t.source,
        photo = null,
        dirty = true,
        syncKey = t.syncKey,
        repeat = t.repeat,
        remindMode = t.remindMode,
        remindAt = null,
        checklist = t.checklist
    )
    repo.upsert(next)
    return next
}

fun deletePhotoFile(path: String?) {
    if (path.isNullOrBlank()) return
    try {
        val f = File(path)
        if (f.exists()) f.delete()
    } catch (e: Exception) {
    }
}

fun dayStamp(millis: Long): String {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

fun recordDoneDay(context: Context, millis: Long) {
    val days = Prefs.doneDays(context).toMutableSet()
    days.add(dayStamp(millis))
    if (days.size > 400) {
        val keep = days.sorted().takeLast(400).toSet()
        days.clear()
        days.addAll(keep)
    }
    Prefs.setDoneDays(context, days)
}

fun streakDays(context: Context, now: Long): Int {
    val days = Prefs.doneDays(context)
    if (days.isEmpty()) return 0
    var cursor = startOfDay(now)
    if (!days.contains(dayStamp(cursor))) {
        cursor = addDays(cursor, -1)
        if (!days.contains(dayStamp(cursor))) return 0
    }
    var n = 0
    while (n < 400 && days.contains(dayStamp(cursor))) {
        n++
        cursor = addDays(cursor, -1)
    }
    return n
}

fun examsJson(list: List<Exam>): String {
    val arr = org.json.JSONArray()
    for (e in list) {
        val o = org.json.JSONObject()
        o.put("id", e.id)
        o.put("name", e.name)
        o.put("subject", e.subject)
        o.put("at", e.at)
        arr.put(o)
    }
    return arr.toString()
}

fun examsFromJson(raw: String?): List<Exam> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<Exam>()
    try {
        val arr = org.json.JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "")
            val name = o.optString("name", "").trim()
            val at = o.optLong("at", 0L)
            if (id.isNotEmpty() && name.isNotEmpty() && at > 0L) {
                out.add(Exam(id, name, o.optString("subject", "Other"), at))
            }
        }
    } catch (e: Exception) {
    }
    return out.sortedBy { it.at }
}
