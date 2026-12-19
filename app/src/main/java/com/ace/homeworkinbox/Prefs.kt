package com.ace.homeworkinbox

import android.content.Context

object Prefs {
    private const val NAME = "homework_prefs"

    private fun sp(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun accent(c: Context): Int = sp(c).getInt("accent", 0xFF7C8CFF.toInt())
    fun setAccent(c: Context, v: Int) {
        sp(c).edit().putInt("accent", v).apply()
    }

    fun syncCode(c: Context): String {
        val v = sp(c).getString("sync_code", "ace-homework")
        return if (v.isNullOrBlank()) "ace-homework" else v
    }

    fun setSyncCode(c: Context, v: String) {
        sp(c).edit().putString("sync_code", v.trim()).apply()
    }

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

    fun lastSync(c: Context): Long = sp(c).getLong("last_sync", 0L)
    fun setLastSync(c: Context, v: Long) {
        sp(c).edit().putLong("last_sync", v).apply()
    }
}
