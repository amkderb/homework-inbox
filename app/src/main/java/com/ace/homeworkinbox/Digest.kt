package com.ace.homeworkinbox

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

object DailyDigest {
    const val ACTION = "com.ace.homeworkinbox.ACTION_DIGEST"
    private const val REQ = 4200
    private const val NOTE_ID = 4242

    private fun pending(context: Context, flags: Int): PendingIntent? {
        val i = Intent(context, DigestReceiver::class.java)
        i.action = ACTION
        i.data = Uri.parse("hw://digest/daily")
        return PendingIntent.getBroadcast(context, REQ, i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(context: Context) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!Prefs.digestOn(app)) {
            val existing = pending(app, PendingIntent.FLAG_NO_CREATE)
            if (existing != null) {
                am.cancel(existing)
                existing.cancel()
            }
            return
        }
        val mins = Prefs.digestMinutes(app)
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, mins / 60)
        cal.set(Calendar.MINUTE, mins % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis() + 5000L) cal.add(Calendar.DAY_OF_YEAR, 1)
        val pi = pending(app, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    fun show(context: Context) {
        val app = context.applicationContext
        Notifications.ensureChannels(app)
        SubjectStore.ensureLoaded(app)
        if (Build.VERSION.SDK_INT >= 33) {
            val ok = ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!ok) return
        }
        val repo = TaskRepository(app)
        val now = System.currentTimeMillis()
        val todayStart = startOfDay(now)
        val tomorrowStart = addDays(todayStart, 1)
        val open = repo.all().filter { !it.done && !it.deleted }
        val overdue = open.filter { it.dueAt != null && it.dueAt < now }.sortedBy { it.dueAt }
        val today = open.filter { it.dueAt != null && it.dueAt >= now && startOfDay(it.dueAt) == todayStart }.sortedBy { it.dueAt }
        val tomorrow = open.filter { it.dueAt != null && startOfDay(it.dueAt) == tomorrowStart }.sortedBy { it.dueAt }
        val exams = ExamStore.all(app)
        val exToday = exams.filter { daysUntil(it.at, now) == 0 }
        val exTomorrow = exams.filter { daysUntil(it.at, now) == 1 }
        val exSoon = exams.filter { val d = daysUntil(it.at, now); d == 2 || d == 3 }
        if (overdue.isEmpty() && today.isEmpty() && exToday.isEmpty() && exTomorrow.isEmpty() && exSoon.isEmpty()) return
        val parts = ArrayList<String>()
        if (exToday.isNotEmpty()) parts.add("exam today")
        if (overdue.isNotEmpty()) parts.add(overdue.size.toString() + " overdue")
        if (today.isNotEmpty()) parts.add(today.size.toString() + " due today")
        val title = when {
            exToday.isNotEmpty() -> "Exam today: " + exToday[0].name
            exTomorrow.isNotEmpty() && overdue.isEmpty() && today.isEmpty() -> "Exam tomorrow: " + exTomorrow[0].name
            exSoon.isNotEmpty() && overdue.isEmpty() && today.isEmpty() -> "Exam " + daysLeftLabel(exSoon[0].at, now) + ": " + exSoon[0].name
            overdue.isNotEmpty() && today.isEmpty() -> "Overdue homework: " + overdue.size
            today.isNotEmpty() && overdue.isEmpty() -> "Due today: " + today.size
            else -> "Due today: " + today.size + " \u00b7 " + overdue.size + " overdue"
        }
        val lines = ArrayList<String>()
        for (e in exToday) lines.add("Exam today: " + e.name + " (" + e.subject + ")")
        for (e in exTomorrow) lines.add("Exam tomorrow: " + e.name + " (" + e.subject + ")")
        for (e in exSoon) lines.add("Exam " + daysLeftLabel(e.at, now) + ": " + e.name + " (" + e.subject + ")")
        for (t in (overdue + today).take(4)) lines.add("\u2022 " + t.title + " (" + t.subject + ")")
        val extra = overdue.size + today.size - 4
        if (extra > 0) lines.add("+" + extra + " more")
        if (tomorrow.isNotEmpty()) lines.add("Tomorrow: " + tomorrow.size + (if (tomorrow.size == 1) " task" else " tasks"))
        val channel = if (Prefs.sound(app)) Notifications.CHANNEL_ON else Notifications.CHANNEL_SILENT
        val openIntent = Intent(app, MainActivity::class.java)
        openIntent.putExtra("shortcut", "today")
        openIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pi = PendingIntent.getActivity(app, 991, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_stat_homework)
            .setContentTitle(title)
            .setContentText(parts.joinToString(" \u00b7 "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setPriority(if (Prefs.sound(app)) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(app).notify(NOTE_ID, n)
            ReminderLog.add(app, ReminderEntry(now, title, "Today", "digest", false))
        } catch (e: SecurityException) {
        }
    }
}

class DigestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                DailyDigest.show(app)
                DailyDigest.schedule(app)
            } catch (e: Exception) {
            } finally {
                result.finish()
            }
        }.start()
    }
}
