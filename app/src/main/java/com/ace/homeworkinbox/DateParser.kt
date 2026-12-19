package com.ace.homeworkinbox

import java.util.Calendar
import java.util.Locale

object DateParser {
    data class Parsed(val title: String, val dueAt: Long?)

    private val weekdayMap = mapOf(
        "monday" to Calendar.MONDAY, "mon" to Calendar.MONDAY,
        "tuesday" to Calendar.TUESDAY, "tue" to Calendar.TUESDAY, "tues" to Calendar.TUESDAY,
        "wednesday" to Calendar.WEDNESDAY, "wed" to Calendar.WEDNESDAY,
        "thursday" to Calendar.THURSDAY, "thu" to Calendar.THURSDAY, "thur" to Calendar.THURSDAY, "thurs" to Calendar.THURSDAY,
        "friday" to Calendar.FRIDAY, "fri" to Calendar.FRIDAY,
        "saturday" to Calendar.SATURDAY, "sat" to Calendar.SATURDAY,
        "sunday" to Calendar.SUNDAY, "sun" to Calendar.SUNDAY
    )

    private val monthMap = mapOf(
        "jan" to 0, "january" to 0, "feb" to 1, "february" to 1, "mar" to 2, "march" to 2,
        "apr" to 3, "april" to 3, "may" to 4, "jun" to 5, "june" to 5, "jul" to 6, "july" to 6,
        "aug" to 7, "august" to 7, "sep" to 8, "sept" to 8, "september" to 8,
        "oct" to 9, "october" to 9, "nov" to 10, "november" to 10, "dec" to 11, "december" to 11
    )

    private const val DATE_TOKEN =
        "(?:today|tonight|tomorrow|(?:next|this)\\s+[a-z]+|[a-z]+day|\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?|\\d{1,2}(?:st|nd|rd|th)?\\s+[a-z]{3,9}|[a-z]{3,9}\\s+\\d{1,2}(?:st|nd|rd|th)?)"
    private const val TIME_TOKEN =
        "(?:\\s*(?:at|@)\\s*\\d{1,2}(?::\\d{2})?(?:\\s*(?:am|pm))?|\\s+\\d{1,2}:\\d{2}(?:\\s*(?:am|pm))?|\\s+\\d{1,2}\\s*(?:am|pm))"

    private const val WEEKDAY_WORDS =
        "monday|mon|tuesday|tues|tue|wednesday|wed|thursday|thurs|thur|thu|friday|fri|saturday|sat|sunday|sun"

    private val dueRegex = Regex("\\b(?:due|by)\\s+($DATE_TOKEN)($TIME_TOKEN)?", setOf(RegexOption.IGNORE_CASE))
    private val bareRegex = Regex("\\b(today|tomorrow|tonight)\\b(?!['\\u2019]s)($TIME_TOKEN)?", setOf(RegexOption.IGNORE_CASE))
    private val weekRegex = Regex("\\b(next week|this weekend|weekend)($TIME_TOKEN)?", setOf(RegexOption.IGNORE_CASE))
    private val inDaysRegex = Regex("\\bin\\s+(\\d{1,3})\\s+days?\\b", setOf(RegexOption.IGNORE_CASE))
    private val weekdayRegex = Regex("\\b(?:(on|next|this)\\s+)?($WEEKDAY_WORDS)($TIME_TOKEN)?\\b", setOf(RegexOption.IGNORE_CASE))

    fun parse(raw: String, now: Long = System.currentTimeMillis()): Parsed {
        val text = raw.trim()
        if (text.isEmpty()) return Parsed(text, null)
        val m = dueRegex.find(text)
        if (m != null) {
            val due = parseDate(m.groupValues[1], m.groupValues[2], now)
            if (due != null) {
                return Parsed(clean(text.removeRange(m.range)), due)
            }
        }
        val b = bareRegex.find(text)
        if (b != null) {
            val due = parseDate(b.groupValues[1], b.groupValues[2], now)
            if (due != null) {
                return Parsed(clean(text.removeRange(b.range)), due)
            }
        }
        val w = weekRegex.find(text)
        if (w != null) {
            val key = w.groupValues[1].lowercase(Locale.US)
            val todayStart = startOfDay(now)
            val day = if (key == "next week") {
                addDays(todayStart, 7)
            } else {
                val cur = Calendar.getInstance().apply { timeInMillis = todayStart }.get(Calendar.DAY_OF_WEEK)
                val diff = (Calendar.SATURDAY - cur + 7) % 7
                addDays(todayStart, diff)
            }
            val tt = parseTime(w.groupValues[2])
            val due = if (tt != null) setTimeOfDay(day, tt.first, tt.second) else setTimeOfDay(day, 23, 59)
            return Parsed(clean(text.removeRange(w.range)), due)
        }
        val d = inDaysRegex.find(text)
        if (d != null) {
            val n = d.groupValues[1].toIntOrNull()
            if (n != null && n in 0..366) {
                val due = setTimeOfDay(addDays(startOfDay(now), n), 23, 59)
                return Parsed(clean(text.removeRange(d.range)), due)
            }
        }
        val wd = weekdayRegex.find(text)
        if (wd != null) {
            val prefix = wd.groupValues[1].lowercase(Locale.US)
            val weekday = wd.groupValues[2].lowercase(Locale.US)
            val dateRaw = (if (prefix == "next" || prefix == "this") prefix + " " + weekday else weekday)
            val due = parseDate(dateRaw, wd.groupValues[3], now)
            if (due != null) {
                return Parsed(clean(text.removeRange(wd.range)), due)
            }
        }
        return Parsed(text, null)
    }

    private fun clean(s: String): String {
        return s.replace(Regex("\\s+"), " ").trim().trim(',', '-', ':', ';').trim()
    }

    private fun parseDate(dateRaw: String, timeRaw: String, now: Long): Long? {
        val dateStr = dateRaw.lowercase(Locale.US).trim()
        val todayStart = startOfDay(now)
        val cal = Calendar.getInstance()
        cal.timeInMillis = setTimeOfDay(todayStart, 23, 59)
        val weekdayKey = dateStr.replaceFirst("next ", "").replaceFirst("this ", "").trim()
        var matched = true
        when {
            dateStr == "today" || dateStr == "tonight" -> {
                cal.timeInMillis = setTimeOfDay(todayStart, 23, 59)
            }
            dateStr == "tomorrow" -> {
                cal.timeInMillis = setTimeOfDay(addDays(todayStart, 1), 23, 59)
            }
            weekdayMap.containsKey(weekdayKey) -> {
                val target = weekdayMap[weekdayKey]!!
                val cur = Calendar.getInstance().apply { timeInMillis = todayStart }.get(Calendar.DAY_OF_WEEK)
                var diff = (target - cur + 7) % 7
                if (dateStr.startsWith("next") && diff == 0) diff = 7
                cal.timeInMillis = setTimeOfDay(addDays(todayStart, diff), 23, 59)
            }
            Regex("^\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?$").matches(dateStr) -> {
                val parts = dateStr.split("/", "-")
                val d = parts.getOrNull(0)?.toIntOrNull()
                val mo = parts.getOrNull(1)?.toIntOrNull()
                var y = parts.getOrNull(2)?.toIntOrNull()
                if (y != null && y < 100) y += 2000
                if (d != null && mo != null && mo in 1..12 && d in 1..31) {
                    val year = y ?: Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.YEAR)
                    val c2 = Calendar.getInstance()
                    c2.set(year, mo - 1, d, 23, 59, 0)
                    c2.set(Calendar.MILLISECOND, 0)
                    if (y == null && c2.timeInMillis < todayStart) c2.add(Calendar.YEAR, 1)
                    cal.timeInMillis = c2.timeInMillis
                } else {
                    matched = false
                }
            }
            else -> {
                val m1 = Regex("^(\\d{1,2})(?:st|nd|rd|th)?\\s+([a-z]+)$").find(dateStr)
                val m2 = Regex("^([a-z]+)\\s+(\\d{1,2})(?:st|nd|rd|th)?$").find(dateStr)
                var day: Int? = null
                var monthName: String? = null
                if (m1 != null) {
                    day = m1.groupValues[1].toIntOrNull()
                    monthName = m1.groupValues[2]
                } else if (m2 != null) {
                    monthName = m2.groupValues[1]
                    day = m2.groupValues[2].toIntOrNull()
                }
                val mo = if (monthName != null) (monthMap[monthName] ?: monthMap[monthName.take(3)]) else null
                if (day != null && mo != null && day in 1..31) {
                    val year = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.YEAR)
                    val c2 = Calendar.getInstance()
                    c2.set(year, mo, day, 23, 59, 0)
                    c2.set(Calendar.MILLISECOND, 0)
                    if (c2.timeInMillis < todayStart) c2.add(Calendar.YEAR, 1)
                    cal.timeInMillis = c2.timeInMillis
                } else {
                    matched = false
                }
            }
        }
        if (!matched) return null
        val t = parseTime(timeRaw)
        if (t != null) {
            return setTimeOfDay(cal.timeInMillis, t.first, t.second)
        }
        return cal.timeInMillis
    }

    private fun parseTime(raw: String): Pair<Int, Int>? {
        val s = raw.lowercase(Locale.US).trim()
        if (s.isEmpty()) return null
        val m = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(s) ?: return null
        var h = m.groupValues[1].toIntOrNull() ?: return null
        val mi = m.groupValues[2].toIntOrNull() ?: 0
        val ap = m.groupValues[3]
        if (ap == "pm" && h < 12) h += 12
        if (ap == "am" && h == 12) h = 0
        if (h !in 0..23 || mi !in 0..59) return null
        return Pair(h, mi)
    }
}
