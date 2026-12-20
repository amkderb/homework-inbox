package com.ace.homeworkinbox

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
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

object ExamReminders {
    const val ACTION = "com.ace.homeworkinbox.ACTION_EXAM"
    private const val EVE_HOUR = 20
    private const val MORN_HOUR = 7

    private fun code(examId: String, kind: String): Int =
        ((examId.hashCode() * 2 + if (kind == "eve") 0 else 1) and 0x3FFFFFFF) + 500000

    private fun pending(context: Context, examId: String, kind: String, flags: Int): PendingIntent? {
        val i = Intent(context, ExamReceiver::class.java)
        i.action = ACTION
        i.data = Uri.parse("hw://exam/" + examId + "/" + kind)
        i.putExtra("exam_id", examId)
        i.putExtra("kind", kind)
        return PendingIntent.getBroadcast(context, code(examId, kind), i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun cancel(context: Context, am: AlarmManager, examId: String, kind: String) {
        val pi = pending(context, examId, kind, PendingIntent.FLAG_NO_CREATE)
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    private fun setAlarm(am: AlarmManager, at: Long, pi: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun scheduleAll(context: Context, exams: List<Exam>) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (e in exams) {
            cancel(app, am, e.id, "eve")
            cancel(app, am, e.id, "morn")
        }
        if (!Prefs.examReminders(app)) return
        val now = System.currentTimeMillis()
        for (e in exams) {
            val day = startOfDay(e.at)
            val eveAt = setTimeOfDay(addDays(day, -1), EVE_HOUR, 0)
            val evePi = pending(app, e.id, "eve", PendingIntent.FLAG_UPDATE_CURRENT)
            if (evePi != null && eveAt > now + 5000L) setAlarm(am, eveAt, evePi)
            val mornAt = setTimeOfDay(day, MORN_HOUR, 0)
            val mornPi = pending(app, e.id, "morn", PendingIntent.FLAG_UPDATE_CURRENT)
            if (mornPi != null && mornAt > now + 5000L) setAlarm(am, mornAt, mornPi)
        }
    }

    fun show(context: Context, exam: Exam, kind: String) {
        val app = context.applicationContext
        Notifications.ensureChannels(app)
        SubjectStore.ensureLoaded(app)
        if (Build.VERSION.SDK_INT >= 33) {
            val ok = ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!ok) return
        }
        val channel = if (Prefs.sound(app)) Notifications.CHANNEL_ON else Notifications.CHANNEL_SILENT
        val title = if (kind == "eve") "Exam tomorrow: " + exam.name else "Exam today: " + exam.name
        val time = timeLabel(exam.at)
        val body = exam.subject + " \u00b7 " + dateLong(exam.at) + (if (time.isNotEmpty()) " \u00b7 " + time else "")
        val open = Intent(app, MainActivity::class.java)
        open.putExtra("shortcut", "today")
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pi = PendingIntent.getActivity(app, 993, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_stat_homework)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (Prefs.sound(app)) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(app).notify(code(exam.id, kind), n)
            ReminderLog.add(app, ReminderEntry(System.currentTimeMillis(), title, exam.subject, "exam", false))
        } catch (e: SecurityException) {
        }
    }
}

class ExamReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("exam_id") ?: return
        val kind = intent.getStringExtra("kind") ?: "morn"
        val app = context.applicationContext
        val exam = ExamStore.all(app).firstOrNull { it.id == id } ?: return
        ExamReminders.show(app, exam, kind)
    }
}
