package com.ace.homeworkinbox

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Locale

fun decodeFocusMinutes(raw: String?): Map<String, Int> {
    if (raw.isNullOrBlank()) return emptyMap()
    val out = HashMap<String, Int>()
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

fun encodeFocusMinutes(map: Map<String, Int>): String {
    val o = JSONObject()
    for ((k, v) in map) {
        if (v > 0) o.put(k, v)
    }
    return o.toString()
}

fun formatFocusRemaining(ms: Long): String {
    val total = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", total / 60L, total % 60L)
}

@Composable
fun FocusBar(state: AppState, accent: Color) {
    val id = state.focusTaskId
    if (id.isEmpty()) return
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.focusTaskId, state.focusEndsAt, state.focusPausedMs) {
        while (state.focusTaskId.isNotEmpty()) {
            now = System.currentTimeMillis()
            if (state.focusEndsAt > 0L && now >= state.focusEndsAt) {
                state.finishFocus(true)
                break
            }
            delay(500)
        }
    }
    val running = state.focusEndsAt > 0L
    val remaining = if (running) (state.focusEndsAt - now).coerceAtLeast(0L) else state.focusPausedMs
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { contentDescription = "Focus timer" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Focus", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(
            state.focusTitle,
            color = HWColors.Text,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            formatFocusRemaining(remaining),
            color = HWColors.Text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(4.dp))
        Text(
            if (running) "Pause" else "Resume",
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { if (running) state.pauseFocus() else state.resumeFocus() }
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .semantics { contentDescription = if (running) "Pause focus" else "Resume focus" }
        )
        Text(
            "Stop",
            color = HWColors.Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { state.finishFocus(false) }
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .semantics { contentDescription = "Stop focus" }
        )
    }
}

fun showFocusDone(context: Context, title: String, minutes: Int) {
    val app = context.applicationContext
    Notifications.ensureChannels(app)
    if (Build.VERSION.SDK_INT >= 33) {
        val ok = ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!ok) return
    }
    val channel = if (Prefs.sound(app)) Notifications.CHANNEL_ON else Notifications.CHANNEL_SILENT
    val open = Intent(app, MainActivity::class.java)
    open.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    val pi = PendingIntent.getActivity(app, 888, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val n = NotificationCompat.Builder(app, channel)
        .setSmallIcon(R.drawable.ic_stat_homework)
        .setContentTitle("Focus session done")
        .setContentText(title + " \u00b7 " + minutes + " min")
        .setPriority(if (Prefs.sound(app)) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
        .setAutoCancel(true)
        .setContentIntent(pi)
        .build()
    try {
        NotificationManagerCompat.from(app).notify(888, n)
    } catch (e: SecurityException) {
    }
}
