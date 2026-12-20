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

object WeeklyRecap {
    const val ACTION = "com.ace.homeworkinbox.ACTION_WEEKLY"
    private const val REQ = 4400
    private const val NOTE_ID = 4444

    private fun pending(context: Context, flags: Int): PendingIntent? {
        val i = Intent(context, WeeklyReceiver::class.java)
        i.action = ACTION
        i.data = Uri.parse("hw://digest/weekly")
        return PendingIntent.getBroadcast(context, REQ, i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(context: Context) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!Prefs.weeklyOn(app)) {
            val existing = pending(app, PendingIntent.FLAG_NO_CREATE)
            if (existing != null) {
                am.cancel(existing)
                existing.cancel()
            }
            return
        }
        val mins = Prefs.weeklyMinutes(app)
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
        cal.set(Calendar.HOUR_OF_DAY, mins / 60)
        cal.set(Calendar.MINUTE, mins % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis() + 5000L) cal.add(Calendar.DAY_OF_YEAR, 7)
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
        val today = startOfDay(now)
        val counts = dayCountMap(app)
        val active = repo.all().filter { !it.deleted }
        var doneWeek = 0
        for (i in 0..6) {
            val k = dayStamp(addDays(today, -i))
            val hist = active.count { it.done && dayStamp(it.updatedAt) == k }
            doneWeek += maxOf(counts[k] ?: 0, hist)
        }
        val focusMap = focusDayMap(app)
        var focusWeek = 0
        for (i in 0..6) focusWeek += focusMap[dayStamp(addDays(today, -i))] ?: 0
        val open = active.filter { !it.done }
        val weekEnd = addDays(today, 7)
        val nextWeek = open.filter { it.dueAt != null && it.dueAt >= now && it.dueAt <= weekEnd }.sortedBy { it.dueAt }
        val overdue = open.filter { it.dueAt != null && it.dueAt < now }.sortedBy { it.dueAt }
        val exams = ExamStore.all(app).filter { val d = daysUntil(it.at, now); d in 0..7 }
        val lines = ArrayList<String>()
        lines.add(doneWeek.toString() + " homework done \u00b7 " + focusWeek + " min focus")
        if (overdue.isNotEmpty()) lines.add(overdue.size.toString() + " overdue from before")
        for (t in nextWeek.take(4)) lines.add("\u2022 " + t.title + " (" + t.subject + ") \u00b7 " + dueText(t.dueAt ?: now, now))
        if (nextWeek.size > 4) lines.add("+" + (nextWeek.size - 4) + " more due this week")
        for (e in exams.take(3)) lines.add("Exam " + daysLeftLabel(e.at, now) + ": " + e.name + " (" + e.subject + ")")
        if (nextWeek.isEmpty()) lines.add("Nothing due in the week ahead")
        val title = "Your week: " + doneWeek + " done \u00b7 " + focusWeek + "m focus"
        val channel = if (Prefs.sound(app)) Notifications.CHANNEL_ON else Notifications.CHANNEL_SILENT
        val openIntent = Intent(app, MainActivity::class.java)
        openIntent.putExtra("shortcut", "stats")
        openIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pi = PendingIntent.getActivity(app, 994, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_stat_homework)
            .setContentTitle(title)
            .setContentText(lines.firstOrNull() ?: "")
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setPriority(if (Prefs.sound(app)) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(app).notify(NOTE_ID, n)
            ReminderLog.add(app, ReminderEntry(now, title, "Week", "weekly", false))
        } catch (e: SecurityException) {
        }
    }
}

class WeeklyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                WeeklyRecap.show(app)
                WeeklyRecap.schedule(app)
            } catch (e: Exception) {
            } finally {
                result.finish()
            }
        }.start()
    }
}
