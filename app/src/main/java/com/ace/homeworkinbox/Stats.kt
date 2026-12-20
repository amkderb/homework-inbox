package com.ace.homeworkinbox

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun dayCountMap(context: Context): Map<String, Int> {
    val raw = Prefs.doneCounts(context)
    val out = HashMap<String, Int>()
    if (raw.isBlank()) return out
    try {
        val o = JSONObject(raw)
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = o.optInt(k, 0)
            if (v > 0) out[k] = v
        }
    } catch (e: Exception) {
    }
    return out
}

fun bumpDayCount(context: Context, millis: Long, count: Int = 1) {
    val map = dayCountMap(context).toMutableMap()
    val key = dayStamp(millis)
    map[key] = (map[key] ?: 0) + count
    if (map.size > 400) {
        val keep = map.keys.sorted().takeLast(400)
        val trimmed = HashMap<String, Int>()
        for (k in keep) trimmed[k] = map[k] ?: 0
        map.clear()
        map.putAll(trimmed)
    }
    val o = JSONObject()
    for ((k, v) in map) o.put(k, v)
    Prefs.setDoneCounts(context, o.toString())
}

fun recordDoneNow(context: Context, millis: Long, count: Int = 1) {
    recordDoneDay(context, millis)
    bumpDayCount(context, millis, count)
    Prefs.setTotalDone(context, Prefs.totalDone(context) + count)
    val best = longestStreak(Prefs.doneDays(context))
    if (best > Prefs.bestStreak(context)) Prefs.setBestStreak(context, best)
}

fun longestStreak(days: Set<String>): Int {
    if (days.isEmpty()) return 0
    val sorted = days.sorted()
    var best = 1
    var run = 1
    for (i in 1 until sorted.size) {
        if (nextDayStamp(sorted[i - 1]) == sorted[i]) {
            run++
            if (run > best) best = run
        } else {
            run = 1
        }
    }
    return best
}

private fun nextDayStamp(stamp: String): String {
    val parts = stamp.split("-")
    if (parts.size != 3) return ""
    val y = parts[0].toIntOrNull() ?: return ""
    val m = parts[1].toIntOrNull() ?: return ""
    val d = parts[2].toIntOrNull() ?: return ""
    val c = Calendar.getInstance()
    c.set(y, m - 1, d, 12, 0, 0)
    c.add(Calendar.DAY_OF_YEAR, 1)
    return dayStamp(c.timeInMillis)
}

fun focusDayMap(context: Context): Map<String, Int> {
    val raw = Prefs.focusByDay(context)
    val out = HashMap<String, Int>()
    if (raw.isBlank()) return out
    try {
        val o = JSONObject(raw)
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = o.optInt(k, 0)
            if (v > 0) out[k] = v
        }
    } catch (e: Exception) {
    }
    return out
}

fun bumpFocusDay(context: Context, millis: Long, minutes: Int) {
    if (minutes <= 0) return
    val map = focusDayMap(context).toMutableMap()
    val key = dayStamp(millis)
    map[key] = (map[key] ?: 0) + minutes
    if (map.size > 400) {
        val keep = map.keys.sorted().takeLast(400)
        val trimmed = HashMap<String, Int>()
        for (k in keep) trimmed[k] = map[k] ?: 0
        map.clear()
        map.putAll(trimmed)
    }
    val o = JSONObject()
    for ((k, v) in map) o.put(k, v)
    Prefs.setFocusByDay(context, o.toString())
}

@Composable
fun StatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(HWColors.Card)
            .border(1.dp, HWColors.Border, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        Spacer(Modifier.height(2.dp))
        Text(label, color = HWColors.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun StatsScreen(state: AppState, accent: Color) {
    val ctx = state.appContext
    val now = System.currentTimeMillis()
    val today = startOfDay(now)
    val key = state.statsKey
    val active = state.tasks.filter { !it.deleted }
    val open = active.filter { !it.done }
    val counts = dayCountMap(ctx)
    val hist = HashMap<String, Int>()
    for (t in active) {
        if (t.done) {
            val k = dayStamp(t.updatedAt)
            hist[k] = (hist[k] ?: 0) + 1
        }
    }
    val days7 = ArrayList<Pair<Long, Int>>()
    for (i in 6 downTo 0) {
        val d = addDays(today, -i)
        val k = dayStamp(d)
        val c = maxOf(counts[k] ?: 0, hist[k] ?: 0)
        days7.add(d to c)
    }
    val weekDone = days7.sumOf { it.second }
    val doneToday = days7.lastOrNull()?.second ?: 0
    val maxBar = maxOf(1, days7.maxOf { it.second })
    val focusMap = focusDayMap(ctx)
    val focusToday = focusMap[dayStamp(today)] ?: 0
    val focusWeek = (0..6).sumOf { focusMap[dayStamp(addDays(today, -it))] ?: 0 }
    val streak = streakDays(ctx, now)
    val best = maxOf(streak, Prefs.bestStreak(ctx))
    val doneAll = maxOf(Prefs.totalDone(ctx), active.count { it.done })
    val bestDay = days7.maxOfOrNull { it.second } ?: 0
    val bySubject = open.groupBy { it.subject }.map { it.key to it.value.size }.sortedByDescending { it.second }
    val maxOpen = maxOf(1, bySubject.map { it.second }.maxOrNull() ?: 1)
    val weekAgo = addDays(today, -6)
    val doneBySubject = active.filter { it.done && it.updatedAt >= weekAgo }.groupBy { it.subject }.map { it.key to it.value.size }.sortedByDescending { it.second }
    val maxDone = maxOf(1, doneBySubject.map { it.second }.maxOrNull() ?: 1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Stats", color = HWColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        Text(dateLong(now), color = HWColors.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatBox("Done today", doneToday.toString(), accent, Modifier.weight(1f))
            StatBox("Focus today", focusToday.toString() + "m", accent, Modifier.weight(1f))
            StatBox("Streak", streak.toString() + "d", HWColors.Amber, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Card2 {
            Text("Last 7 days", color = HWColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Homework ticked done each day", color = HWColors.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for ((d, c) in days7) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(if (c > 0) c.toString() else " ", color = HWColors.Muted, fontSize = 10.sp)
                        Spacer(Modifier.height(2.dp))
                        val h = (88 * c / maxBar).coerceAtLeast(if (c > 0) 6 else 2)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(h.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (c > 0) accent else HWColors.Chip)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            SimpleDateFormat("EEE", Locale.getDefault()).format(Date(d)),
                            color = if (startOfDay(d) == today) accent else HWColors.Muted,
                            fontSize = 10.sp,
                            fontWeight = if (startOfDay(d) == today) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card2 {
            Text("Focus", color = HWColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("This week", color = HWColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(focusWeek.toString() + " min", color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Today", color = HWColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(focusToday.toString() + " min", color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Best streak", color = HWColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(best.toString() + if (best == 1) " day" else " days", color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Card2 {
            Text("Open by subject", color = HWColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            if (bySubject.isEmpty()) {
                Text("Nothing open", color = HWColors.Muted, fontSize = 12.sp)
            } else {
                for ((name, n) in bySubject) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(subjectColor(name))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            name,
                            color = HWColors.Text,
                            fontSize = 12.sp,
                            modifier = Modifier.width(110.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(HWColors.Chip)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(n.toFloat() / maxOpen.toFloat())
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(subjectColor(name))
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(n.toString(), color = HWColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card2 {
            Text("Done this week by subject", color = HWColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            if (doneBySubject.isEmpty()) {
                Text("Nothing ticked done yet this week", color = HWColors.Muted, fontSize = 12.sp)
            } else {
                for ((name, n) in doneBySubject) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(subjectColor(name))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            name,
                            color = HWColors.Text,
                            fontSize = 12.sp,
                            modifier = Modifier.width(110.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(HWColors.Chip)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(n.toFloat() / maxDone.toFloat())
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(subjectColor(name))
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(n.toString(), color = HWColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card2 {
            Text("Totals", color = HWColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Open tasks", color = HWColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(open.size.toString(), color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Done this week", color = HWColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(weekDone.toString(), color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Done all time", color = HWColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(doneAll.toString(), color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Best day this week", color = HWColors.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(bestDay.toString(), color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
