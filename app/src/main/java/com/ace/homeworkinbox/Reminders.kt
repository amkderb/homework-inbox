package com.ace.homeworkinbox

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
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
import java.util.Calendar

object Reminders {
    const val ACTION_REMIND = "com.ace.homeworkinbox.ACTION_REMIND"

    fun scheduleAll(context: Context, tasks: List<Task>) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val eve = Prefs.eveMinutes(app)
        val morn = Prefs.mornMinutes(app)
        val now = System.currentTimeMillis()
        for (t in tasks) {
            cancel(app, am, t.id, "eve", 0)
            cancel(app, am, t.id, "due", 1)
            if (t.deleted || t.done || t.dueAt == null) continue
            val cal = Calendar.getInstance()
            cal.timeInMillis = t.dueAt
            val y = cal.get(Calendar.YEAR)
            val mo = cal.get(Calendar.MONTH)
            val d = cal.get(Calendar.DAY_OF_MONTH)

            val eveCal = Calendar.getInstance()
            eveCal.set(y, mo, d, eve / 60, eve % 60, 0)
            eveCal.set(Calendar.MILLISECOND, 0)
            eveCal.add(Calendar.DAY_OF_YEAR, -1)
            val eveAt = eveCal.timeInMillis

            val mornCal = Calendar.getInstance()
            mornCal.set(y, mo, d, morn / 60, morn % 60, 0)
            mornCal.set(Calendar.MILLISECOND, 0)
            val mornAt = mornCal.timeInMillis

            if (eveAt > now + 5000) setAlarm(app, am, eveAt, pending(app, t.id, "eve", 0, t.title, t.subject))
            if (mornAt > now + 5000) setAlarm(app, am, mornAt, pending(app, t.id, "due", 1, t.title, t.subject))
        }
    }

    private fun pending(context: Context, taskId: String, kind: String, req: Int, title: String, subject: String): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java)
        i.action = ACTION_REMIND
        i.data = Uri.parse("hw://task/" + taskId + "/" + kind)
        i.putExtra("task_id", taskId)
        i.putExtra("kind", kind)
        i.putExtra("title", title)
        i.putExtra("subject", subject)
        return PendingIntent.getBroadcast(context, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun cancel(context: Context, am: AlarmManager, taskId: String, kind: String, req: Int) {
        val i = Intent(context, ReminderReceiver::class.java)
        i.action = ACTION_REMIND
        i.data = Uri.parse("hw://task/" + taskId + "/" + kind)
        val pi = PendingIntent.getBroadcast(context, req, i, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    private fun setAlarm(context: Context, am: AlarmManager, at: Long, pi: PendingIntent) {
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
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra("task_id") ?: return
        val kind = intent.getStringExtra("kind") ?: "due"
        val app = context.applicationContext
        val repo = TaskRepository(app)
        val t = repo.findById(taskId) ?: return
        if (t.deleted || t.done) return
        Notifications.showTask(app, t, kind)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                val repo = TaskRepository(app)
                Reminders.scheduleAll(app, repo.all())
                HomeWidget.updateAll(app)
            } catch (e: Exception) {
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}

object Notifications {
    const val CHANNEL_ON = "homework_reminders"
    const val CHANNEL_SILENT = "homework_reminders_silent"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val on = NotificationChannel(CHANNEL_ON, "Task reminders", NotificationManager.IMPORTANCE_HIGH)
        on.description = "Evening-before and morning-of homework reminders"
        val off = NotificationChannel(CHANNEL_SILENT, "Task reminders (silent)", NotificationManager.IMPORTANCE_LOW)
        off.description = "Silent homework reminders"
        nm.createNotificationChannel(on)
        nm.createNotificationChannel(off)
    }

    fun showTask(context: Context, t: Task, kind: String) {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= 33) {
            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!ok) return
        }
        val channel = if (Prefs.sound(context)) CHANNEL_ON else CHANNEL_SILENT
        val title = if (kind == "eve") "Due tomorrow: " + t.title else "Due today: " + t.title
        val time = timeLabel(t.dueAt ?: System.currentTimeMillis())
        val sub = if (time.isEmpty()) "Subject: " + t.subject else t.subject + " \u00b7 " + time
        val open = Intent(context, MainActivity::class.java)
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pi = PendingIntent.getActivity(context, t.id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_homework)
            .setContentTitle(title)
            .setContentText(sub)
            .setPriority(if (Prefs.sound(context)) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(t.id.hashCode(), n)
        } catch (e: SecurityException) {
        }
    }

    fun showTest(context: Context) {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= 33) {
            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!ok) return
        }
        val channel = if (Prefs.sound(context)) CHANNEL_ON else CHANNEL_SILENT
        val open = Intent(context, MainActivity::class.java)
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pi = PendingIntent.getActivity(context, 777, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_homework)
            .setContentTitle("Homework Inbox test reminder")
            .setContentText("Reminders are working")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(777, n)
        } catch (e: SecurityException) {
        }
    }
}
