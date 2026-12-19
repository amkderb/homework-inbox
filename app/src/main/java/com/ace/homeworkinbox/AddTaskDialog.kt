package com.ace.homeworkinbox

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.UUID

@Composable
fun QuickChip(text: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else HWColors.Chip)
            .border(1.dp, if (selected) accent else HWColors.Border, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(
            text,
            color = if (selected) accent else HWColors.Text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun AddTaskDialog(state: AppState, accent: Color, task: Task?, prefill: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val existing = task
    val parsedPrefill = remember(prefill) { if (prefill != null) DateParser.parse(prefill) else null }
    var title by remember { mutableStateOf(existing?.title ?: parsedPrefill?.title ?: "") }
    var subject by remember { mutableStateOf(existing?.subject ?: parsedPrefill?.let { guessSubject(it.title) } ?: "Other") }
    var dueAt by remember { mutableStateOf(existing?.dueAt ?: parsedPrefill?.dueAt) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var priority by remember { mutableStateOf(existing?.priority ?: 1) }
    var repeat by remember { mutableStateOf(existing?.repeat ?: "none") }
    var photo by remember { mutableStateOf(existing?.photo) }
    var showCalendar by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var camPath by remember { mutableStateOf<String?>(null) }
    var subjectTouched by remember { mutableStateOf(existing != null) }
    var dueTouched by remember { mutableStateOf(existing != null || parsedPrefill?.dueAt != null) }
    val liveDue = remember(title, dueTouched) {
        if (!dueTouched && title.isNotBlank()) DateParser.parse(title).dueAt else null
    }
    LaunchedEffect(title, dueTouched) {
        if (!dueTouched) {
            val p = DateParser.parse(title)
            if (existing == null) dueAt = p.dueAt
            else if (p.dueAt != null) dueAt = p.dueAt
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val saved = saveImageToFiles(context, uri)
            if (saved != null) photo = saved
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val cp = camPath
        if (res.resultCode == android.app.Activity.RESULT_OK && cp != null) {
            photo = cp
        } else if (cp != null) {
            File(cp).delete()
        }
    }

    fun launchCamera() {
        try {
            val dir = File(context.filesDir, "photos")
            if (!dir.exists()) dir.mkdirs()
            val f = File(dir, "cam_" + UUID.randomUUID().toString() + ".jpg")
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
            val intent = android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
            intent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri)
            intent.addFlags(android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.clipData = android.content.ClipData.newRawUri("photo", uri)
            camPath = f.absolutePath
            cameraLauncher.launch(intent)
        } catch (e: Exception) {
            error = "Camera is not available"
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC000000))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(HWColors.Surface)
                    .border(1.dp, HWColors.Border, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("\u2715", color = HWColors.Muted, fontSize = 18.sp)
                    }
                    Text(
                        if (existing == null) "New task" else "Edit task",
                        color = HWColors.Text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (title.trim().isEmpty()) {
                                error = "Give the task a title"
                            } else {
                                if (existing == null) {
                                    val p = if (!dueTouched) DateParser.parse(title) else null
                                    val clean = p?.title?.trim().orEmpty()
                                    val finalTitle = if (clean.isNotEmpty()) clean else title.trim()
                                    val finalDue = if (!dueTouched) p?.dueAt else dueAt
                                    state.addTask(finalTitle, subject, finalDue, note, priority, photo, repeat)
                                } else {
                                    state.updateTask(
                                        existing.copy(
                                            title = title.trim(),
                                            subject = subject,
                                            dueAt = dueAt,
                                            note = note,
                                            priority = priority,
                                            photo = photo,
                                            repeat = repeat
                                        )
                                    )
                                }
                                onDismiss()
                            }
                        },
                        modifier = Modifier.semantics { contentDescription = "Save task" },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0A0C12)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save task", fontWeight = FontWeight.Bold)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 14.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            if (!subjectTouched) subject = guessSubject(it)
                        },
                        label = { Text("Task title") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "Task title" },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(accent)
                    )
                    if (error != null) {
                        Text(error!!, color = HWColors.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Subject", color = HWColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (s in SUBJECTS) {
                            val sel = subject == s.name
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (sel) s.color.copy(alpha = 0.25f) else HWColors.Chip)
                                    .border(1.dp, if (sel) s.color else HWColors.Border, RoundedCornerShape(20.dp))
                                    .clickable {
                                        subject = s.name
                                        subjectTouched = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(s.color)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(s.name, color = if (sel) s.color else HWColors.Text, fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Due", color = HWColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val todayStart = startOfDay(System.currentTimeMillis())
                        val curDue = dueAt
                        QuickChip("Today", curDue != null && startOfDay(curDue) == todayStart, accent) { dueTouched = true; dueAt = withTime(todayStart, dueAt) }
                        QuickChip("Tomorrow", curDue != null && startOfDay(curDue) == addDays(todayStart, 1), accent) { dueTouched = true; dueAt = withTime(addDays(todayStart, 1), dueAt) }
                        QuickChip("Next week", curDue != null && startOfDay(curDue) == addDays(todayStart, 7), accent) { dueTouched = true; dueAt = withTime(addDays(todayStart, 7), dueAt) }
                        QuickChip("Pick date", showCalendar, accent) { showCalendar = true }
                        QuickChip("No date", dueAt == null, accent) { dueTouched = true; dueAt = null }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (dueAt == null) "No due date" else "Due " + dueText(dueAt, System.currentTimeMillis()),
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { contentDescription = "Due summary" }
                    )
                    if (liveDue != null && existing == null) {
                        Text(
                            "Taken from your text, removed from the title on save",
                            color = HWColors.Muted,
                            fontSize = 11.sp
                        )
                    }
                    val dAt = dueAt
                    if (dAt != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Time", color = HWColors.Muted, fontSize = 12.sp)
                            Spacer(Modifier.width(8.dp))
                            StepBtn("\u2212", { dueTouched = true; dueAt = shiftMinutes(dAt, -15) }, accent)
                            Text(
                                if (isAllDay(dAt)) "All day" else timeLabel(dAt),
                                color = HWColors.Text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                            StepBtn("+", { dueTouched = true; dueAt = shiftMinutes(dAt, 15) }, accent)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickChip("All day", isAllDay(dAt), accent) { dueTouched = true; dueAt = setTimeOfDay(dAt, 23, 59) }
                            QuickChip("8:00", isAt(dAt, 8, 0), accent) { dueTouched = true; dueAt = setTimeOfDay(dAt, 8, 0) }
                            QuickChip("15:00", isAt(dAt, 15, 0), accent) { dueTouched = true; dueAt = setTimeOfDay(dAt, 15, 0) }
                            QuickChip("20:00", isAt(dAt, 20, 0), accent) { dueTouched = true; dueAt = setTimeOfDay(dAt, 20, 0) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Priority", color = HWColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickChip("Low", priority == 0, accent) { priority = 0 }
                        QuickChip("Normal", priority == 1, accent) { priority = 1 }
                        QuickChip("High", priority == 2, accent) { priority = 2 }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Repeat", color = HWColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickChip("Once", repeat == "none", accent) { repeat = "none" }
                        QuickChip("Daily", repeat == "daily", accent) { repeat = "daily" }
                        QuickChip("Weekly", repeat == "weekly", accent) { repeat = "weekly" }
                        QuickChip("Monthly", repeat == "monthly", accent) { repeat = "monthly" }
                    }
                    if (repeat != "none") {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Ticking it done adds the next " + repeatLabel(repeat).lowercase() + " copy",
                            color = HWColors.Muted,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 70.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(accent)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Photo", color = HWColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QuickChip("Camera", false, accent) { launchCamera() }
                        Spacer(Modifier.width(6.dp))
                        QuickChip("Gallery", false, accent) { galleryLauncher.launch("image/*") }
                        val ph = photo
                        if (ph != null) {
                            Spacer(Modifier.width(10.dp))
                            var thumb by remember(ph) { mutableStateOf<ImageBitmap?>(null) }
                            LaunchedEffect(ph) {
                                thumb = withContext(Dispatchers.IO) { loadThumb(ph, 160) }
                            }
                            val bmp = thumb
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Attached photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            QuickChip("Remove", false, HWColors.Red) { photo = null }
                        }
                    }
                    if (existing != null) {
                        Spacer(Modifier.height(16.dp))
                        TextButton(onClick = {
                            state.deleteTask(existing)
                            onDismiss()
                        }) {
                            Text("Delete task", color = HWColors.Red, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    if (showCalendar) {
        CalendarDialog(
            accent = accent,
            initial = dueAt ?: System.currentTimeMillis(),
            onDismiss = { showCalendar = false },
            onPick = { picked ->
                dueTouched = true
                dueAt = setTimeOfDay(picked, 23, 59)
                showCalendar = false
            }
        )
    }
}

@Composable
fun CalendarDialog(accent: Color, initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val initCal = remember { Calendar.getInstance().apply { timeInMillis = initial } }
    var year by remember { mutableStateOf(initCal.get(Calendar.YEAR)) }
    var month by remember { mutableStateOf(initCal.get(Calendar.MONTH)) }
    val today = remember { startOfDay(System.currentTimeMillis()) }
    val selected = startOfDay(initial)
    val monthNames = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC000000))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(HWColors.Surface)
                    .border(1.dp, HWColors.Border, RoundedCornerShape(20.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepBtn("\u2039", {
                        if (month == 0) {
                            month = 11
                            year -= 1
                        } else {
                            month -= 1
                        }
                    }, accent)
                    Text(
                        monthNames[month] + " " + year,
                        color = HWColors.Text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    StepBtn("\u203a", {
                        if (month == 11) {
                            month = 0
                            year += 1
                        } else {
                            month += 1
                        }
                    }, accent)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    for (d in listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")) {
                        Text(
                            d,
                            color = HWColors.Muted,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val cal = Calendar.getInstance()
                cal.set(year, month, 1)
                val firstDow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
                val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val cells = ArrayList<Int?>()
                for (i in 0 until firstDow) cells.add(null)
                for (d in 1..daysInMonth) cells.add(d)
                while (cells.size % 7 != 0) cells.add(null)
                var idx = 0
                while (idx < cells.size) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val day = cells[idx + col]
                            if (day == null) {
                                Spacer(Modifier.weight(1f).height(38.dp))
                            } else {
                                val c2 = Calendar.getInstance()
                                c2.set(year, month, day)
                                val ms = startOfDay(c2.timeInMillis)
                                val isSel = ms == selected
                                val isToday = ms == today
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (isSel) accent else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (isToday && !isSel) accent.copy(alpha = 0.6f) else Color.Transparent,
                                            RoundedCornerShape(9.dp)
                                        )
                                        .clickable { onPick(ms) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        day.toString(),
                                        color = if (isSel) Color(0xFF0A0C12) else HWColors.Text,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                    idx += 7
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Cancel", color = HWColors.Muted)
                }
            }
        }
    }
}
