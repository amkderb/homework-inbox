package com.ace.homeworkinbox

import android.content.Context
import java.util.UUID

object Prefs {
    private const val NAME = "homework_prefs"

    private fun sp(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun accent(c: Context): Int = sp(c).getInt("accent", 0xFF7C8CFF.toInt())
    fun setAccent(c: Context, v: Int) {
        sp(c).edit().putInt("accent", v).apply()
    }

    fun amoled(c: Context): Boolean = sp(c).getBoolean("amoled", false)
    fun setAmoled(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("amoled", v).apply()
    }

    fun syncCode(c: Context): String {
        val v = sp(c).getString("sync_code", "ace-homework")
        return if (v.isNullOrBlank()) "ace-homework" else v
    }

    fun setSyncCode(c: Context, v: String) {
        sp(c).edit().putString("sync_code", v.trim()).apply()
    }

    // The shared list is one sync code; every phone keeps its own ticked list
    // under a profile key. Ace's phone keeps "ace" (owner: the shared
    // homework_tasks.done column); a fresh install gets its own private key
    // stored in homework_done, so it can never change Ace's ticks.
    fun profileKey(c: Context): String {
        val s = sp(c)
        val raw = s.getString("profile_key", null)
        if (raw != null) {
            val n = normalizeProfileKey(raw)
            if (n.isNotEmpty()) return n
        }
        val existing = s.contains("last_sync") || s.contains("sync_code")
        val key = if (existing) "ace" else "user-" + UUID.randomUUID().toString().replace("-", "").take(5)
        s.edit().putString("profile_key", key).apply()
        return key
    }

    fun setProfileKey(c: Context, v: String) {
        val n = normalizeProfileKey(v)
        if (n.isNotEmpty()) sp(c).edit().putString("profile_key", n).apply()
    }

    fun normalizeProfileKey(raw: String): String {
        val s = raw.trim().lowercase()
        val out = StringBuilder()
        for (ch in s) {
            if (ch in 'a'..'z' || ch in '0'..'9' || ch == '_' || ch == '-') out.append(ch)
        }
        if (out.length < 2 || out.length > 24) return ""
        return out.toString()
    }

    fun newTaskKey(c: Context): String {
        val p = profileKey(c)
        return if (p == "ace") syncCode(c) else "local-" + p
    }

    fun isLocalKey(k: String?): Boolean = k != null && k.startsWith("local-")

    fun eveMinutes(c: Context): Int = sp(c).getInt("eve_minutes", 1200)
    fun setEveMinutes(c: Context, v: Int) {
        sp(c).edit().putInt("eve_minutes", v).apply()
    }

    fun mornMinutes(c: Context): Int = sp(c).getInt("morn_minutes", 450)
    fun setMornMinutes(c: Context, v: Int) {
        sp(c).edit().putInt("morn_minutes", v).apply()
    }

    fun sound(c: Context): Boolean = sp(c).getBoolean("sound", true)
    fun setSound(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("sound", v).apply()
    }

    fun sortMode(c: Context): String {
        val v = sp(c).getString("sort_mode", "due")
        return if (v == "priority" || v == "subject") v else "due"
    }

    fun setSortMode(c: Context, v: String) {
        sp(c).edit().putString("sort_mode", v).apply()
    }

    fun lastSync(c: Context): Long = sp(c).getLong("last_sync", 0L)
    fun setLastSync(c: Context, v: Long) {
        sp(c).edit().putLong("last_sync", v).apply()
    }

    fun customSubjects(c: Context): String = sp(c).getString("custom_subjects", "") ?: ""
    fun setCustomSubjects(c: Context, v: String) {
        sp(c).edit().putString("custom_subjects", v).apply()
    }

    fun reminderLog(c: Context): String = sp(c).getString("reminder_log", "") ?: ""
    fun setReminderLog(c: Context, v: String) {
        sp(c).edit().putString("reminder_log", v).apply()
    }

    fun missedKeys(c: Context): Set<String> = sp(c).getStringSet("missed_keys", emptySet()) ?: emptySet()
    fun setMissedKeys(c: Context, v: Set<String>) {
        sp(c).edit().putStringSet("missed_keys", v.toSet()).apply()
    }

    fun digestOn(c: Context): Boolean = sp(c).getBoolean("digest_on", false)
    fun setDigestOn(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("digest_on", v).apply()
    }

    fun digestMinutes(c: Context): Int = sp(c).getInt("digest_minutes", 450)
    fun setDigestMinutes(c: Context, v: Int) {
        sp(c).edit().putInt("digest_minutes", v).apply()
    }

    fun textScale(c: Context): Float {
        val v = sp(c).getFloat("text_scale", 1f)
        return if (v in 0.9f..1.35f) v else 1f
    }

    fun setTextScale(c: Context, v: Float) {
        sp(c).edit().putFloat("text_scale", v).apply()
    }

    fun eveningOn(c: Context): Boolean = sp(c).getBoolean("evening_on", false)
    fun setEveningOn(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("evening_on", v).apply()
    }

    fun eveningMinutes(c: Context): Int = sp(c).getInt("evening_minutes", 1080)
    fun setEveningMinutes(c: Context, v: Int) {
        sp(c).edit().putInt("evening_minutes", v).apply()
    }

    fun exams(c: Context): String = sp(c).getString("exams", "") ?: ""
    fun setExams(c: Context, v: String) {
        sp(c).edit().putString("exams", v).apply()
    }

    fun doneDays(c: Context): Set<String> = sp(c).getStringSet("done_days", emptySet()) ?: emptySet()
    fun setDoneDays(c: Context, v: Set<String>) {
        sp(c).edit().putStringSet("done_days", v.toSet()).apply()
    }

    fun focusTaskId(c: Context): String = sp(c).getString("focus_task_id", "") ?: ""
    fun setFocusTaskId(c: Context, v: String) {
        sp(c).edit().putString("focus_task_id", v).apply()
    }

    fun focusTitle(c: Context): String = sp(c).getString("focus_title", "") ?: ""
    fun setFocusTitle(c: Context, v: String) {
        sp(c).edit().putString("focus_title", v).apply()
    }

    fun focusEndsAt(c: Context): Long = sp(c).getLong("focus_ends_at", 0L)
    fun setFocusEndsAt(c: Context, v: Long) {
        sp(c).edit().putLong("focus_ends_at", v).apply()
    }

    fun focusPausedMs(c: Context): Long = sp(c).getLong("focus_paused_ms", 0L)
    fun setFocusPausedMs(c: Context, v: Long) {
        sp(c).edit().putLong("focus_paused_ms", v).apply()
    }

    fun focusPlannedMs(c: Context): Long = sp(c).getLong("focus_planned_ms", 0L)
    fun setFocusPlannedMs(c: Context, v: Long) {
        sp(c).edit().putLong("focus_planned_ms", v).apply()
    }

    fun focusMinutes(c: Context): String = sp(c).getString("focus_minutes", "") ?: ""
    fun setFocusMinutes(c: Context, v: String) {
        sp(c).edit().putString("focus_minutes", v).apply()
    }

    fun doneCounts(c: Context): String = sp(c).getString("done_counts", "") ?: ""
    fun setDoneCounts(c: Context, v: String) {
        sp(c).edit().putString("done_counts", v).apply()
    }

    fun totalDone(c: Context): Int = sp(c).getInt("total_done", 0)
    fun setTotalDone(c: Context, v: Int) {
        sp(c).edit().putInt("total_done", v).apply()
    }

    fun bestStreak(c: Context): Int = sp(c).getInt("best_streak", 0)
    fun setBestStreak(c: Context, v: Int) {
        sp(c).edit().putInt("best_streak", v).apply()
    }

    fun focusByDay(c: Context): String = sp(c).getString("focus_by_day", "") ?: ""
    fun setFocusByDay(c: Context, v: String) {
        sp(c).edit().putString("focus_by_day", v).apply()
    }

    fun examReminders(c: Context): Boolean = sp(c).getBoolean("exam_reminders", true)
    fun setExamReminders(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("exam_reminders", v).apply()
    }

    fun autoSync(c: Context): Boolean = sp(c).getBoolean("auto_sync", true)
    fun setAutoSync(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("auto_sync", v).apply()
    }

    fun weeklyOn(c: Context): Boolean = sp(c).getBoolean("weekly_on", false)
    fun setWeeklyOn(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("weekly_on", v).apply()
    }

    fun weeklyMinutes(c: Context): Int = sp(c).getInt("weekly_minutes", 1140)
    fun setWeeklyMinutes(c: Context, v: Int) {
        sp(c).edit().putInt("weekly_minutes", v).apply()
    }
}
