package com.ace.homeworkinbox

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class Exam(val id: String, val name: String, val subject: String, val at: Long)

object ExamStore {
    fun all(context: Context): List<Exam> = examsFromJson(Prefs.exams(context)).sortedBy { it.at }

    fun save(context: Context, list: List<Exam>) {
        Prefs.setExams(context, examsJson(list))
    }

    fun add(context: Context, name: String, subject: String, at: Long): List<Exam> {
        val list = all(context) + Exam(UUID.randomUUID().toString(), name.trim(), subject, at)
        Prefs.setExams(context, examsJson(list))
        return list.sortedBy { it.at }
    }

    fun remove(context: Context, id: String): List<Exam> {
        val list = all(context).filter { it.id != id }
        Prefs.setExams(context, examsJson(list))
        return list.sortedBy { it.at }
    }
}

fun daysUntil(at: Long, now: Long): Int {
    val a = startOfDay(at)
    val b = startOfDay(now)
    return Math.round((a - b).toDouble() / 86400000.0).toInt()
}

fun daysLeftLabel(at: Long, now: Long): String {
    val d = daysUntil(at, now)
    return when {
        d < 0 -> "passed"
        d == 0 -> "today"
        d == 1 -> "tomorrow"
        else -> "in " + d + " days"
    }
}

@Composable
fun ExamsCard(exams: List<Exam>, accent: Color, now: Long) {
    val todayStart = startOfDay(now)
    val upcoming = exams.filter { startOfDay(it.at) >= todayStart }.sortedBy { it.at }
    if (upcoming.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(HWColors.Card)
            .border(1.dp, HWColors.Border, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text("Exams", color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        for (e in upcoming.take(4)) {
            val d = daysUntil(e.at, now)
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
                        .background(subjectColor(e.subject))
                )
                Spacer(Modifier.width(7.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        e.name,
                        color = HWColors.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        e.subject + " \u00b7 " + dateLong(e.at),
                        color = HWColors.Muted,
                        fontSize = 11.sp
                    )
                }
                Text(
                    daysLeftLabel(e.at, now),
                    color = when {
                        d <= 3 -> HWColors.Red
                        d <= 7 -> HWColors.Amber
                        else -> accent
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (upcoming.size > 4) {
            Text("+" + (upcoming.size - 4) + " more", color = HWColors.Muted, fontSize = 11.sp)
        }
    }
}

private fun shiftMonth(anchor: Long, delta: Int): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = anchor
    c.set(Calendar.DAY_OF_MONTH, 1)
    c.add(Calendar.MONTH, delta)
    c.set(Calendar.HOUR_OF_DAY, 12)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

@Composable
fun MiniDatePicker(accent: Color, onPick: (Long) -> Unit) {
    var anchor by remember { mutableStateOf(startOfDay(System.currentTimeMillis())) }
    val cal = Calendar.getInstance()
    cal.timeInMillis = anchor
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val first = Calendar.getInstance()
    first.set(year, month, 1, 12, 0, 0)
    first.set(Calendar.MILLISECOND, 0)
    val firstDow = first.get(Calendar.DAY_OF_WEEK)
    val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    val lead = firstDow - Calendar.SUNDAY
    val totalCells = lead + daysInMonth
    val rows = (totalCells + 6) / 7
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(HWColors.Surface)
            .border(1.dp, HWColors.Border, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StepBtn("\u2039", { anchor = shiftMonth(anchor, -1) }, accent)
            Text(
                SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(first.time),
                color = HWColors.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            StepBtn("\u203a", { anchor = shiftMonth(anchor, 1) }, accent)
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            for (d in listOf("S", "M", "T", "W", "T", "F", "S")) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(d, color = HWColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0..6) {
                    val idx = r * 7 + c
                    val day = idx - lead + 1
                    if (day in 1..daysInMonth) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(2.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(HWColors.Chip)
                                .clickable {
                                    val picked = Calendar.getInstance()
                                    picked.set(year, month, day, 23, 59, 0)
                                    picked.set(Calendar.MILLISECOND, 0)
                                    onPick(picked.timeInMillis)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(day.toString(), color = HWColors.Text, fontSize = 12.sp)
                        }
                    } else {
                        Spacer(Modifier.weight(1f).height(32.dp))
                    }
                }
            }
        }
    }
}
