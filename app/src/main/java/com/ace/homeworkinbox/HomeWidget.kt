package com.ace.homeworkinbox

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb

class HomeworkWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) HomeWidget.updateWidget(context, appWidgetManager, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == HomeWidget.ACTION_TOGGLE) {
            val taskId = intent.getStringExtra("task_id")
            val appId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            if (taskId != null) {
                val pendingResult = goAsync()
                val app = context.applicationContext
                Thread {
                    try {
                        val repo = TaskRepository(app)
                        val t = repo.findById(taskId)
                        if (t != null) {
                            val now = System.currentTimeMillis()
                            recordDoneNow(app, now)
                            repo.upsert(t.copy(done = true, updatedAt = now, dirty = true))
                            if (Prefs.profileKey(app) == "ace" || Prefs.isLocalKey(t.syncKey)) spawnNextCopy(repo, t, now)
                            Notifications.cancel(app, t.id)
                            Reminders.scheduleAll(app, repo.all())
                        }
                        HomeWidget.updateAll(app)
                        if (appId >= 0) {
                            val mgr = AppWidgetManager.getInstance(app)
                            HomeWidget.updateWidget(app, mgr, appId)
                        }
                    } catch (e: Exception) {
                    } finally {
                        pendingResult.finish()
                    }
                }.start()
            }
        }
    }
}

object HomeWidget {
    const val ACTION_TOGGLE = "com.ace.homeworkinbox.WIDGET_TOGGLE"

    private val rowIds = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5)
    private val glyphIds = intArrayOf(R.id.w_glyph1, R.id.w_glyph2, R.id.w_glyph3, R.id.w_glyph4, R.id.w_glyph5)
    private val titleIds = intArrayOf(R.id.w_title1, R.id.w_title2, R.id.w_title3, R.id.w_title4, R.id.w_title5)
    private val subIds = intArrayOf(R.id.w_sub1, R.id.w_sub2, R.id.w_sub3, R.id.w_sub4, R.id.w_sub5)

    fun updateAll(context: Context) {
        val app = context.applicationContext
        val mgr = AppWidgetManager.getInstance(app)
        val ids = mgr.getAppWidgetIds(ComponentName(app, HomeworkWidgetProvider::class.java))
        for (id in ids) updateWidget(app, mgr, id)
    }

    fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
        val repo = TaskRepository(context)
        val now = System.currentTimeMillis()
        val all = repo.all().filter { !it.done && !it.deleted }
        val opts = mgr.getAppWidgetOptions(widgetId)
        val minH = if (opts != null) opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) else 0
        val maxRows = when {
            minH <= 140 -> 2
            minH in 141..220 -> 3
            minH in 221..300 -> 4
            else -> 5
        }
        val tasks = all.sortedWith(
            compareBy<Task> { it.dueAt == null }
                .thenBy { it.dueAt ?: Long.MAX_VALUE }
                .thenByDescending { it.priority }
        ).take(maxRows)
        val rv = RemoteViews(context.packageName, R.layout.widget_homework)
        val todayCount = all.count { it.dueAt != null && startOfDay(it.dueAt) == startOfDay(now) }
        val overdueCount = all.count { it.dueAt != null && it.dueAt < now }
        val header = when {
            overdueCount > 0 && todayCount > 0 -> overdueCount.toString() + " overdue \u00b7 " + todayCount + " today"
            overdueCount > 0 -> overdueCount.toString() + " overdue"
            todayCount > 0 -> todayCount.toString() + " due today"
            else -> all.size.toString() + " open"
        }
        rv.setTextViewText(R.id.w_count, header)

        val open = Intent(context, MainActivity::class.java)
        val openPi = PendingIntent.getActivity(context, widgetId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        rv.setOnClickPendingIntent(R.id.w_header, openPi)
        rv.setOnClickPendingIntent(R.id.w_empty, openPi)
        val addIntent = Intent(context, MainActivity::class.java)
        addIntent.putExtra("open_add", true)
        addIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val addPi = PendingIntent.getActivity(context, widgetId * 100 + 7, addIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        rv.setOnClickPendingIntent(R.id.w_add, addPi)
        rv.setTextColor(R.id.w_add, Prefs.accent(context))

        if (tasks.isEmpty()) {
            rv.setViewVisibility(R.id.w_empty, View.VISIBLE)
        } else {
            rv.setViewVisibility(R.id.w_empty, View.GONE)
        }
        for (i in 0 until 5) {
            if (i < tasks.size) {
                val t = tasks[i]
                rv.setViewVisibility(rowIds[i], View.VISIBLE)
                rv.setTextViewText(glyphIds[i], "\u25cb")
                rv.setTextColor(glyphIds[i], subjectColor(t.subject).toArgb())
                rv.setTextViewText(titleIds[i], t.title)
                val overdue = t.dueAt != null && t.dueAt < now
                val dueLabel = if (t.dueAt == null) "No date" else dayLabel(t.dueAt, now) + timeSuffix(t.dueAt)
                val stepsDone = t.checklist.count { it.done }
                val stepsLabel = if (t.checklist.isEmpty()) "" else " \u00b7 " + stepsDone + "/" + t.checklist.size + " steps"
                rv.setTextViewText(subIds[i], t.subject + " \u00b7 " + dueLabel + stepsLabel)
                val allStepsDone = t.checklist.isNotEmpty() && stepsDone == t.checklist.size
                rv.setTextColor(
                    subIds[i],
                    when {
                        overdue -> 0xFFFF5B6E.toInt()
                        allStepsDone -> 0xFF3DDC97.toInt()
                        else -> 0xFF8C96AD.toInt()
                    }
                )
                rv.setViewVisibility(subIds[i], if (maxRows <= 2) View.GONE else View.VISIBLE)
                val i2 = Intent(context, HomeworkWidgetProvider::class.java)
                i2.action = ACTION_TOGGLE
                i2.putExtra("task_id", t.id)
                i2.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                val pi = PendingIntent.getBroadcast(
                    context,
                    widgetId * 10 + i,
                    i2,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                rv.setOnClickPendingIntent(rowIds[i], pi)
            } else {
                rv.setViewVisibility(rowIds[i], View.GONE)
                rv.setViewVisibility(subIds[i], View.VISIBLE)
            }
        }
        mgr.updateAppWidget(widgetId, rv)
    }

    private fun timeSuffix(dueAt: Long): String {
        val t = timeLabel(dueAt)
        return if (t.isEmpty()) "" else " " + t
    }
}
