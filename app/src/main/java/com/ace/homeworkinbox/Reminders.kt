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
    const val ACTION_DONE = "com.ace.homeworkinbox.ACTION_DONE"
    const val ACTION_SNOOZE = "com.ace.homeworkinbox.ACTION_SNOOZE"
    const val ACTION_TOMORROW = "com.ace.homeworkinbox.ACTION_TOMORROW"

    fun scheduleAll(context: Context, tasks: List<Task>) {
        val app = context.applicationContext
        SubjectStore.ensureLoaded(app)
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val eve = Prefs.eveMinutes(app)
        val morn = Prefs.mornMinutes(app)
        val now = System.currentTimeMillis()
        for (t in tasks) {
            cancel(app, am, t.id, "eve", 0)
            cancel(app, am, t.id, "due", 1)
            cancel(app, am, t.id, "soon", 2)
            cancel(app, am, t.id, "now", 3)
            cancel(app, am, t.id, "snooze", 4)
            cancel(app, am, t.id, "custom", 5)
            if (t.deleted || t.done || t.dueAt == null) continue
            val due = t.dueAt
            if (due < now - 60000L && t.updatedAt < due - 60000L) {
                ReminderLog.logMissedOnce(app, t, now)
            }
            val mode = t.remindMode
            if (mode == "off") continue
            val cal = Calendar.getInstance()
            cal.timeInMillis = due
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

            var scheduled = 0
            when (mode) {
                "custom" -> {
                    val ra = t.remindAt
                    if (ra != null && ra > now + 5000L) {
                        setAlarm(app, am, ra, pending(app, t.id, "custom", 5))
                        scheduled++
                    }
                }
                "eve" -> {
                    if (eveAt > now + 5000L) {
                        setAlarm(app, am, eveAt, pending(app, t.id, "eve", 0))
                        scheduled++
                    }
                }
                "morning" -> {
                    if (mornAt > now + 5000L) {
                        setAlarm(app, am, mornAt, pending(app, t.id, "due", 1))
                        scheduled++
                    }
                }
                "before30" -> scheduled += scheduleBefore(app, am, t, due - 30 * 60000L, now)
                "before60" -> scheduled += scheduleBefore(app, am, t, due - 60 * 60000L, now)
                "before180" -> scheduled += scheduleBefore(app, am, t, due - 180 * 60000L, now)
                else -> {
                    if (eveAt > now + 5000) {
                        setAlarm(app, am, eveAt, pending(app, t.id, "eve", 0))
                        scheduled++
                    }
                    if (mornAt > now + 5000) {
                        setAlarm(app, am, mornAt, pending(app, t.id, "due", 1))
                        scheduled++
                    }
                    if (!isAllDay(due)) {
                        val soonAt = due - 3600000L
                        val nearOther = Math.abs(soonAt - eveAt) < 1200000L || Math.abs(soonAt - mornAt) < 1200000L
                        if (soonAt > now + 5000 && !nearOther) {
                            setAlarm(app, am, soonAt, pending(app, t.id, "soon", 2))
                            scheduled++
                        }
                    }
                }
            }
            if (scheduled == 0 && due > now + 5000) {
                setAlarm(app, am, due, pending(app, t.id, "now", 3))
            }
        }
    }

    private fun scheduleBefore(context: Context, am: AlarmManager, t: Task, at: Long, now: Long): Int {
        if (at > now + 5000L) {
            setAlarm(context, am, at, pending(context, t.id, "soon", 2))
            return 1
        }
        return 0
    }

    fun snooze(context: Context, t: Task, minutes: Int) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancel(app, am, t.id, "snooze", 4)
        setAlarm(app, am, System.currentTimeMillis() + minutes * 60000L, pending(app, t.id, "snooze", 4))
    }

    private fun pending(context: Context, taskId: String, kind: String, req: Int): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java)
        i.action = ACTION_REMIND
        i.data = Uri.parse("hw://task/" + taskId + "/" + kind)
        i.putExtra("task_id", taskId)
        i.putExtra("kind", kind)
        return PendingIntent.getBroadcast(context, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun actionPending(context: Context, taskId: String, kind: String, action: String, req: Int): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java)
        i.action = action
        i.data = Uri.parse("hw://task/" + taskId + "/" + kind + "/" + req)
        i.putExtra("task_id", taskId)
        i.putExtra("kind", kind)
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
        val act = intent.action
        if (act == Reminders.ACTION_DONE) {
            if (!t.deleted) {
                val now = System.currentTimeMillis()
                repo.upsert(t.copy(done = true, updatedAt = now, dirty = true))
                if (Prefs.profileKey(app) == "ace" || Prefs.isLocalKey(t.syncKey)) spawnNextCopy(repo, t, now)
            }
            Notifications.cancel(app, t.id)
            Reminders.scheduleAll(app, repo.all())
            HomeWidget.updateAll(app)
            return
        }
        if (act == Reminders.ACTION_SNOOZE) {
            if (!t.deleted && !t.done) Reminders.snooze(app, t, 60)
            Notifications.cancel(app, t.id)
            return
        }
        if (act == Reminders.ACTION_TOMORROW) {
            if (!t.deleted && !t.done) {
                if (Prefs.profileKey(app) != "ace" && t.syncKey == Prefs.syncCode(app)) {
                    Notifications.cancel(app, t.id)
                    return
                }
                val now = System.currentTimeMillis()
                val oldDue = t.dueAt
                val tomorrow = addDays(startOfDay(now), 1)
                val at = if (oldDue != null && !isAllDay(oldDue)) {
                    val c = Calendar.getInstance()
                    c.timeInMillis = oldDue
                    setTimeOfDay(tomorrow, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
                } else {
                    setTimeOfDay(tomorrow, 23, 59)
                }
                repo.upsert(t.copy(dueAt = at, updatedAt = now, dirty = true))
                Reminders.scheduleAll(app, repo.all())
                HomeWidget.updateAll(app)
            }
            Notifications.cancel(app, t.id)
            return
        }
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
                SubjectStore.ensureLoaded(app)
                val repo = TaskRepository(app)
                Reminders.scheduleAll(app, repo.all())
                DailyDigest.schedule(app)
                EveningCheck.schedule(app)
                WeeklyRecap.schedule(app)
                ExamReminders.scheduleAll(app, ExamStore.all(app))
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
        on.description = "Evening-before, morning-of, custom and due-soon homework reminders"
        val off = NotificationChannel(CHANNEL_SILENT, "Task reminders (silent)", NotificationManager.IMPORTANCE_LOW)
        off.description = "Silent homework reminders"
        nm.createNotificationChannel(on)
        nm.createNotificationChannel(off)
    }

    fun cancel(context: Context, taskId: String) {
        try {
            NotificationManagerCompat.from(context).cancel(taskId.hashCode())
        } catch (e: Exception) {
        }
    }

    fun showTask(context: Context, t: Task, kind: String) {
        ensureChannels(context)
        SubjectStore.ensureLoaded(context)
        if (Build.VERSION.SDK_INT >= 33) {
            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!ok) return
        }
        val channel = if (Prefs.sound(context)) CHANNEL_ON else CHANNEL_SILENT
        val title = when (kind) {
            "eve" -> "Due tomorrow: " + t.title
            "due" -> "Due today: " + t.title
            "soon" -> "Due soon: " + t.title
            "snooze" -> "Still due: " + t.title
            "now" -> "Due now: " + t.title
            "custom" -> "Reminder: " + t.title
            else -> "Due: " + t.title
        }
        val time = timeLabel(t.dueAt ?: System.currentTimeMillis())
        val sub = if (time.isEmpty()) "Subject: " + t.subject else t.subject + " \u00b7 " + time
        val body = if (t.note.isNotBlank()) sub + "\n" + t.note else sub
        val open = Intent(context, MainActivity::class.java)
        open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val pi = PendingIntent.getActivity(context, t.id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val donePi = Reminders.actionPending(context, t.id, kind, Reminders.ACTION_DONE, 1001)
        val snoozePi = Reminders.actionPending(context, t.id, kind, Reminders.ACTION_SNOOZE, 1002)
        val tomorrowPi = Reminders.actionPending(context, t.id, kind, Reminders.ACTION_TOMORROW, 1003)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_homework)
            .setContentTitle(title)
            .setContentText(sub)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (Prefs.sound(context)) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(0, "Mark done", donePi)
            .addAction(0, "Snooze 1h", snoozePi)
            .addAction(0, "Tomorrow", tomorrowPi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(t.id.hashCode(), n)
            ReminderLog.add(context, ReminderEntry(System.currentTimeMillis(), t.title, t.subject, kind, false))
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
