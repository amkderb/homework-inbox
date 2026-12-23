package com.ace.homeworkinbox

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource

@Composable
fun Card2(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(HWColors.Card)
            .border(1.dp, HWColors.Border, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        content()
    }
}

@Composable
fun StepBtn(text: String, onClick: () -> Unit, accent: Color) {
    val inter = remember { MutableInteractionSource() }
    val sc = pressScale(inter)
    Box(
        modifier = Modifier
            .size(34.dp)
            .scaled(sc)
            .clip(RoundedCornerShape(10.dp))
            .background(HWColors.Chip)
            .border(1.dp, HWColors.Border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = inter, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TimeRow(label: String, minutes: Int, accent: Color, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = HWColors.Text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        StepBtn("\u2212", onMinus, accent)
        Text(
            String.format("%02d:%02d", minutes / 60, minutes % 60),
            color = HWColors.Text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        StepBtn("+", onPlus, accent)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(state: AppState, accent: Color) {
    val ctx = state.appContext
    var code by remember { mutableStateOf(state.searchCode) }
    var pkey by remember { mutableStateOf(Prefs.profileKey(ctx)) }
    var hex by remember { mutableStateOf(hexOf(state.accent)) }
    var eve by remember { mutableStateOf(Prefs.eveMinutes(state.appContext)) }
    var morn by remember { mutableStateOf(Prefs.mornMinutes(state.appContext)) }
    var digestMin by remember { mutableStateOf(state.digestMinutes) }
    var eveningMin by remember { mutableStateOf(state.eveningMinutes) }
    var weeklyMin by remember { mutableStateOf(state.weeklyMinutes) }
    var examName by remember { mutableStateOf("") }
    var examSubject by remember { mutableStateOf("Other") }
    var examAt by remember { mutableStateOf<Long?>(null) }
    var examPicker by remember { mutableStateOf(false) }
    var examErr by remember { mutableStateOf<String?>(null) }
    val nowMs = System.currentTimeMillis()
    var newSubjectName by remember { mutableStateOf("") }
    var newSubjectColor by remember { mutableStateOf(SUBJECT_COLORS.first()) }
    var subjectError by remember { mutableStateOf<String?>(null) }
    var log by remember { mutableStateOf(ReminderLog.all(state.appContext)) }
    val btnColors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0A0C12))
    LaunchedEffect(Unit) { state.refreshDeleted() }

    fun fish(counter: String, vararg t: Pair<Int, String>) {
        EggHub.tap(ctx, counter, t.toList())
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            Thread {
                try {
                    val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (!text.isNullOrBlank()) state.importBackup(text)
                } catch (e: Exception) {
                }
            }.start()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            "Settings",
            color = HWColors.Text,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif
        )
        Spacer(Modifier.height(14.dp))

        Card2 {
            Text(
                "Sync",
                color = HWColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.combinedClickable(
                    onClick = { fish("set_sync", 5 to "set_sync_5") },
                    onLongClick = null
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                state.syncStatus,
                color = if (state.syncOk == false) HWColors.Red else HWColors.Muted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Shared list code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(accent)
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    val raw = code.trim().lowercase()
                    val cid = when (raw) {
                        "egg" -> "code_egg"
                        "secret" -> "code_secret"
                        "konami" -> "code_konami"
                        "42" -> "code_42"
                        "pineapple" -> "code_pineapple"
                        else -> null
                    }
                    if (cid != null) {
                        EggHub.collect(ctx, cid)
                        state.event = UiEvent("Nice code. The shared list stays as it is.", false)
                    } else {
                        state.setSyncCode(code)
                    }
                }, colors = btnColors, shape = RoundedCornerShape(12.dp)) {
                    Text("Save code", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { state.syncNow(false) }, enabled = !state.syncing) {
                    Text(if (state.syncing) "Syncing\u2026" else "Sync now", color = accent)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Shared list code. Leave it ace-homework: it is the homework everyone sees.",
                color = HWColors.Muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pkey,
                onValueChange = { pkey = it },
                label = { Text("Checklist key") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Checklist key field" },
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(accent)
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        val raw = pkey.trim().lowercase()
                        val kid = when (raw) {
                            "pally" -> "key_pally"
                            "egg" -> "key_egg"
                            else -> null
                        }
                        if (kid != null) {
                            EggHub.collect(ctx, kid)
                            state.event = UiEvent("Nice key. The checklist key stays as it is.", false)
                        } else {
                            state.useProfileKey(pkey)
                            pkey = Prefs.profileKey(ctx)
                        }
                    },
                    colors = btnColors,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save checklist key", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Text("Now: " + state.profileKey, color = HWColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
            ) {
                for (pk in listOf("ace", "yumna", "talya", "hala")) {
                    Chip(pk, state.profileKey == pk, accent) {
                        pkey = pk
                        state.useProfileKey(pk)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Your own ticked and not-ticked list. Ace's phone uses ace; each other phone uses her own key: yumna, talya or hala (or any name, letters and numbers).",
                color = HWColors.Muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Auto sync",
                        color = HWColors.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { fish("auto_sync", 7 to "auto_sync_7") }
                    )
                    Text("Push changes a few seconds after each edit", color = HWColors.Muted, fontSize = 11.sp)
                }
                Switch(
                    checked = state.autoSyncOn,
                    onCheckedChange = { state.setAutoSync(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF0A0C12),
                        checkedTrackColor = accent,
                        uncheckedTrackColor = HWColors.Chip,
                        uncheckedThumbColor = HWColors.Muted
                    )
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Text(
                "Reminders",
                color = HWColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.combinedClickable(
                    onClick = { fish("set_reminders", 5 to "set_reminders_5") },
                    onLongClick = null
                )
            )
            Spacer(Modifier.height(8.dp))
            TimeRow(
                label = "Evening before",
                minutes = eve,
                accent = accent,
                onMinus = {
                    eve = ((eve - 30) % 1440 + 1440) % 1440
                    if (eve == 0) EggHub.collect(ctx, "eve_zero")
                    if (eve == 720) EggHub.collect(ctx, "eve_noon")
                },
                onPlus = {
                    eve = (eve + 30) % 1440
                    if (eve == 0) EggHub.collect(ctx, "eve_zero")
                    if (eve == 720) EggHub.collect(ctx, "eve_noon")
                }
            )
            TimeRow(
                label = "Morning of",
                minutes = morn,
                accent = accent,
                onMinus = {
                    morn = ((morn - 30) % 1440 + 1440) % 1440
                    if (morn == 0) EggHub.collect(ctx, "morn_zero")
                },
                onPlus = {
                    morn = (morn + 30) % 1440
                    if (morn == 0) EggHub.collect(ctx, "morn_zero")
                }
            )
            Spacer(Modifier.height(6.dp))
            Button(onClick = { state.setReminderTimes(eve, morn) }, colors = btnColors, shape = RoundedCornerShape(12.dp)) {
                Text("Save reminder times", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Notification sound",
                        color = HWColors.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { fish("sound_label", 5 to "sound_5") }
                    )
                    Text("Off makes reminders silent", color = HWColors.Muted, fontSize = 11.sp)
                }
                Switch(
                    checked = state.soundOn,
                    onCheckedChange = { state.setSound(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF0A0C12),
                        checkedTrackColor = accent,
                        uncheckedTrackColor = HWColors.Chip,
                        uncheckedThumbColor = HWColors.Muted
                    )
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Daily summary",
                        color = HWColors.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { fish("digest_label", 5 to "digest_5") }
                    )
                    Text("One morning notification listing what is due today and overdue", color = HWColors.Muted, fontSize = 11.sp)
                }
                Switch(
                    checked = state.digestOn,
                    onCheckedChange = { state.setDigest(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF0A0C12),
                        checkedTrackColor = accent,
                        uncheckedTrackColor = HWColors.Chip,
                        uncheckedThumbColor = HWColors.Muted
                    )
                )
            }
            if (state.digestOn) {
                TimeRow(
                    label = "Summary time",
                    minutes = digestMin,
                    accent = accent,
                    onMinus = {
                        digestMin = ((digestMin - 30) % 1440 + 1440) % 1440
                        state.setDigestTime(digestMin)
                    },
                    onPlus = {
                        digestMin = (digestMin + 30) % 1440
                        state.setDigestTime(digestMin)
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Evening check",
                        color = HWColors.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { fish("evening_label", 5 to "evening_5") }
                    )
                    Text("One look at what is still open today", color = HWColors.Muted, fontSize = 11.sp)
                }
                Switch(
                    checked = state.eveningOn,
                    onCheckedChange = { state.setEvening(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF0A0C12),
                        checkedTrackColor = accent,
                        uncheckedTrackColor = HWColors.Chip,
                        uncheckedThumbColor = HWColors.Muted
                    )
                )
            }
            if (state.eveningOn) {
                TimeRow(
                    label = "Evening time",
                    minutes = eveningMin,
                    accent = accent,
                    onMinus = {
                        eveningMin = ((eveningMin - 30) % 1440 + 1440) % 1440
                        state.setEveningTime(eveningMin)
                    },
                    onPlus = {
                        eveningMin = (eveningMin + 30) % 1440
                        state.setEveningTime(eveningMin)
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Exam reminders",
                        color = HWColors.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { fish("examrem_label", 5 to "examrem_5") }
                    )
                    Text("Evening before at 20:00 and morning of at 07:00", color = HWColors.Muted, fontSize = 11.sp)
                }
                Switch(
                    checked = state.examRemindersOn,
                    onCheckedChange = { state.setExamReminders(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF0A0C12),
                        checkedTrackColor = accent,
                        uncheckedTrackColor = HWColors.Chip,
                        uncheckedThumbColor = HWColors.Muted
                    )
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Weekly recap",
                        color = HWColors.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { fish("weekly_label", 5 to "weekly_5") }
                    )
                    Text("Sunday summary: done, focus, the week ahead and exams", color = HWColors.Muted, fontSize = 11.sp)
                }
                Switch(
                    checked = state.weeklyOn,
                    onCheckedChange = { state.setWeekly(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF0A0C12),
                        checkedTrackColor = accent,
                        uncheckedTrackColor = HWColors.Chip,
                        uncheckedThumbColor = HWColors.Muted
                    )
                )
            }
            if (state.weeklyOn) {
                TimeRow(
                    label = "Sunday time",
                    minutes = weeklyMin,
                    accent = accent,
                    onMinus = {
                        weeklyMin = ((weeklyMin - 30) % 1440 + 1440) % 1440
                        state.setWeeklyTime(weeklyMin)
                    },
                    onPlus = {
                        weeklyMin = (weeklyMin + 30) % 1440
                        state.setWeeklyTime(weeklyMin)
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    fish("test_notif", 5 to "test_notif_5")
                    Notifications.showTest(state.appContext)
                }) {
                    Text("Send test reminder", color = accent, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    try {
                        val i = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, state.appContext.packageName)
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        state.appContext.startActivity(i)
                    } catch (e: Exception) {
                    }
                }) {
                    Text("Notification settings", color = HWColors.Muted)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Reminder log",
                        color = HWColors.Text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.combinedClickable(
                            onClick = { fish("set_log", 5 to "set_log_5") },
                            onLongClick = null
                        )
                    )
                    Text("The last reminders sent and any missed", color = HWColors.Muted, fontSize = 11.sp)
                }
                TextButton(onClick = {
                    fish("log_clear", 3 to "log_clear_3")
                    ReminderLog.clear(state.appContext)
                    log = ReminderLog.all(state.appContext)
                }) {
                    Text("Clear", color = HWColors.Muted)
                }
                TextButton(onClick = {
                    fish("log_refresh", 5 to "log_refresh_5")
                    log = ReminderLog.all(state.appContext)
                }) {
                    Text("Refresh", color = accent)
                }
            }
            if (log.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("No reminders sent yet", color = HWColors.Muted, fontSize = 12.sp)
            } else {
                Spacer(Modifier.height(6.dp))
                for (e in log.take(10)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (e.missed) HWColors.Red else accent)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                e.title,
                                color = if (e.missed) HWColors.Red else HWColors.Text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                formatDateTime(e.at) + " \u00b7 " + ReminderLog.kindLabel(e.kind),
                                color = HWColors.Muted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Text(
                "Look",
                color = HWColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.combinedClickable(
                    onClick = { fish("set_look", 5 to "set_look_5") },
                    onLongClick = null
                )
            )
            Spacer(Modifier.height(8.dp))
            Text("Theme", color = HWColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                Chip("Dark", !state.amoled, accent) {
                    fish("dark_chip", 5 to "dark_5")
                    state.pickAmoled(false)
                }
                Chip("AMOLED", state.amoled, accent) {
                    fish("amoled_chip", 5 to "amoled_5")
                    state.pickAmoled(true)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("AMOLED uses pure black backgrounds", color = HWColors.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            Text("Text size", color = HWColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                Chip("Normal", state.textScale == 1f, accent) {
                    fish("text_normal", 5 to "text_normal_5")
                    state.pickTextScale(1f)
                }
                Chip("Large", state.textScale == 1.15f, accent) {
                    fish("text_large", 5 to "text_large_5")
                    state.pickTextScale(1.15f)
                }
                Chip("Extra large", state.textScale == 1.3f, accent) {
                    fish("text_xl", 5 to "text_xl_5")
                    state.pickTextScale(1.3f)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Accent colour", color = HWColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row {
                for (c in ACCENT_CHOICES) {
                    val ci = c.toInt()
                    val sel = state.accent == ci
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(2.dp, if (sel) HWColors.Text else Color.Transparent, CircleShape)
                            .clickable {
                                state.pickAccent(ci)
                                hex = hexOf(ci)
                            }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hex,
                    onValueChange = { hex = it },
                    label = { Text("Hex") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(accent)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        parseHex(hex)?.let { v ->
                            val lc = hex.trim().lowercase().removePrefix("#")
                            when (lc) {
                                "000000" -> EggHub.collect(ctx, "hex_black")
                                "ff0000" -> EggHub.collect(ctx, "hex_red")
                                "00ff00" -> EggHub.collect(ctx, "hex_green")
                                "7c8cff" -> EggHub.collect(ctx, "hex_default")
                            }
                            state.pickAccent(v)
                        }
                    },
                    colors = btnColors,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Text(
                "Exams",
                color = HWColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.combinedClickable(
                    onClick = { fish("set_exams", 5 to "set_exams_5") },
                    onLongClick = null
                )
            )
            Text("Countdowns on the Today screen", color = HWColors.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            if (state.exams.isEmpty()) {
                Text("No exams added yet", color = HWColors.Muted, fontSize = 12.sp)
            } else {
                for (e in state.exams) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.name, color = HWColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                e.subject + " \u00b7 " + dateLong(e.at) + " \u00b7 " + daysLeftLabel(e.at, nowMs),
                                color = HWColors.Muted,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            "\u2715",
                            color = HWColors.Muted,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clickable { state.removeExam(e.id) }
                                .padding(6.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = examName,
                onValueChange = { examName = it },
                label = { Text("Exam name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(accent)
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
            ) {
                for (s in state.subjects) {
                    Chip(s.name, examSubject == s.name, accent) { examSubject = s.name }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    examPicker = !examPicker
                    if (examAt == null) examAt = setTimeOfDay(addDays(startOfDay(nowMs), 7), 23, 59)
                }) {
                    Text(if (examPicker) "Hide calendar" else "Pick date", color = accent, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    if (examAt == null) "No date" else dateLong(examAt!!),
                    color = HWColors.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (examPicker) {
                MiniDatePicker(accent) { picked ->
                    examAt = picked
                    examPicker = false
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (examName.trim().isEmpty()) {
                        examErr = "Give the exam a name"
                    } else if (examAt == null) {
                        examErr = "Pick a date"
                    } else {
                        examErr = null
                        val nm = examName.trim().lowercase()
                        if (nm == "egg") EggHub.collect(ctx, "exam_egg")
                        if (nm == "lunch") EggHub.collect(ctx, "exam_lunch")
                        state.addExam(examName, examSubject, examAt!!)
                        examName = ""
                        examAt = null
                        examPicker = false
                    }
                },
                colors = btnColors,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Add exam", fontWeight = FontWeight.Bold)
            }
            if (examErr != null) {
                Text(examErr!!, color = HWColors.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Text(
                "Subjects",
                color = HWColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.combinedClickable(
                    onClick = { fish("set_subjects", 5 to "set_subjects_5") },
                    onLongClick = null
                )
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
            ) {
                for (s in state.subjects) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(HWColors.Chip)
                            .border(1.dp, HWColors.Border, RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(s.color)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(s.name, color = HWColors.Text, fontSize = 12.sp)
                        if (SubjectStore.isCustom(s.name)) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "\u2715",
                                color = HWColors.Muted,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clickable {
                                        state.removeSubject(s.name)
                                    }
                                    .padding(2.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Add your own subject", color = HWColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = newSubjectName,
                onValueChange = { newSubjectName = it },
                label = { Text("New subject") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(accent)
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (c in SUBJECT_COLORS) {
                    val ci = c.toInt()
                    val sel = newSubjectColor == c
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(ci))
                            .border(2.dp, if (sel) HWColors.Text else Color.Transparent, CircleShape)
                            .clickable { newSubjectColor = c }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        val err = state.addSubject(newSubjectName, newSubjectColor.toInt())
                        if (err != null) {
                            subjectError = err
                        } else {
                            subjectError = null
                            val sn = newSubjectName.trim().lowercase()
                            if (sn == "sleep") EggHub.collect(ctx, "subject_sleep")
                            if (sn == "meme") EggHub.collect(ctx, "subject_meme")
                            if (sn == "recess") EggHub.collect(ctx, "subject_recess")
                            newSubjectName = ""
                        }
                    },
                    colors = btnColors,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Add subject", fontWeight = FontWeight.Bold)
                }
            }
            if (subjectError != null) {
                Text(subjectError!!, color = HWColors.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Text(
                "Data",
                color = HWColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.combinedClickable(
                    onClick = { fish("set_data", 5 to "set_data_5") },
                    onLongClick = null
                )
            )
            Spacer(Modifier.height(6.dp))
            Text("Send the open task list to anyone (WhatsApp, notes, mail)", color = HWColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    fish("share_btn", 3 to "share_3")
                    val now = System.currentTimeMillis()
                    val list = state.tasks.filter { !it.deleted && !it.done }.sortedWith(
                        compareBy<Task> { it.dueAt == null }.thenBy { it.dueAt ?: Long.MAX_VALUE }.thenByDescending { it.priority }
                    )
                    val sb = StringBuilder()
                    sb.append("Homework Inbox - ").append(list.size).append(" open").append("\n")
                    for (t in list) {
                        sb.append("\u2022 ").append(t.title).append(" (").append(t.subject).append(") - ").append(dueText(t.dueAt, now)).append("\n")
                    }
                    try {
                        val i = android.content.Intent(android.content.Intent.ACTION_SEND)
                        i.type = "text/plain"
                        i.putExtra(android.content.Intent.EXTRA_SUBJECT, "Homework Inbox")
                        i.putExtra(android.content.Intent.EXTRA_TEXT, sb.toString())
                        val chooser = android.content.Intent.createChooser(i, "Share tasks")
                        chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        state.appContext.startActivity(chooser)
                    } catch (e: Exception) {
                    }
                }) {
                    Text("Share open tasks", color = accent, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    fish("backup_btn", 5 to "backup_5")
                    state.syncNow(false)
                }, enabled = !state.syncing) {
                    Text("Back up to Supabase", color = HWColors.Muted)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Backup (JSON file: every task, exams, custom subjects and stats)", color = HWColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    fish("export_btn", 3 to "export_3")
                    try {
                        val json = Backup.toJson(ctx, state.tasks)
                        val file = Backup.writeFile(ctx, json)
                        Backup.share(ctx, file)
                    } catch (e: Exception) {
                    }
                }) {
                    Text("Export backup", color = accent, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    fish("import_btn", 3 to "import_3")
                    importLauncher.launch("*/*")
                }) {
                    Text("Import backup", color = accent, fontWeight = FontWeight.Bold)
                }
            }
            if (state.deletedTasks.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Recently deleted", color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                for (t in state.deletedTasks.take(5)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                t.title,
                                color = HWColors.Text,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(t.subject, color = HWColors.Muted, fontSize = 11.sp)
                        }
                        TextButton(onClick = { state.restoreTask(t) }) {
                            Text("Restore", color = accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Card2 {
            Text(
                "About",
                color = HWColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.combinedClickable(
                    onClick = {
                        fish(
                            "set_about",
                            3 to "about_3",
                            5 to "set_about_5",
                            7 to "about_7",
                            13 to "about_13",
                            28 to "about_28"
                        )
                    },
                    onLongClick = { EggHub.collect(ctx, "about_long", "About has a secret handshake") }
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Homework Inbox " + APP_VERSION + " \u00b7 Kotlin + Compose",
                color = HWColors.Muted,
                fontSize = 12.sp,
                modifier = Modifier.combinedClickable(
                    onClick = { fish("version_tap", 5 to "version_5") },
                    onLongClick = {
                        EggFx.dialog = EggDialog("DEV JOKE", "There are 10 kinds of people:\nthose who understand binary\nand those who don't.")
                        EggHub.collect(ctx, "about_long", "You found the dev joke")
                    }
                )
            )
            Text("Syncs with Supabase project wwomsattpwhyddvweutj", color = HWColors.Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))

        EggLogCard(state, accent)
        Spacer(Modifier.height(24.dp))
    }
}
