package com.ace.homeworkinbox

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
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
    var customDays by remember { mutableStateOf(parseRepeatDays(existing?.repeat ?: "none").toSet()) }
    var remindMode by remember { mutableStateOf(existing?.remindMode ?: "default") }
    var remindAt by remember { mutableStateOf(existing?.remindAt) }
    var showRemindPicker by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf(existing?.photo) }
    var checklist by remember { mutableStateOf(existing?.checklist ?: emptyList()) }
    var newCheck by remember { mutableStateOf("") }
    var dragIndex by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableStateOf(0f) }
    var showCalendar by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var camPath by remember { mutableStateOf<String?>(null) }
    var subjectTouched by remember { mutableStateOf(existing != null) }
    var dueTouched by remember { mutableStateOf(existing != null || parsedPrefill?.dueAt != null) }
    var addingSubject by remember { mutableStateOf(false) }
    var newSubjectName by remember { mutableStateOf("") }
    var newSubjectColor by remember { mutableStateOf(SUBJECT_COLORS.first()) }
    var subjectError by remember { mutableStateOf<String?>(null) }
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

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == android.app.Activity.RESULT_OK) {
            val list = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val spoken = list?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                title = if (title.isBlank()) spoken.trim() else title.trim() + " " + spoken.trim()
                if (!subjectTouched) subject = guessSubject(title)
            }
        }
    }
    fun launchVoice() {
        try {
            val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toLanguageTag())
            i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say the task")
            if (i.resolveActivity(context.packageManager) == null) {
                error = "Voice input is not available on this phone"
                return
            }
            voiceLauncher.launch(i)
        } catch (e: Exception) {
            error = "Voice input is not available on this phone"
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchVoice() else error = "Microphone permission is needed for voice input"
    }
    fun startVoice() {
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (ok) launchVoice() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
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
                            } else if (remindMode == "custom" && remindAt == null) {
                                error = "Pick a time for the custom reminder"
                            } else {
                                val finalCheck = if (newCheck.trim().isNotEmpty()) checklist + CheckItem(newCheck.trim(), false) else checklist
                                val finalRepeat = if (repeat.startsWith("days:") && parseRepeatDays(repeat).isEmpty()) "weekly" else repeat
                                if (existing == null) {
                                    val p = if (!dueTouched) DateParser.parse(title) else null
                                    val clean = p?.title?.trim().orEmpty()
                                    val finalTitle = if (clean.isNotEmpty()) clean else title.trim()
                                    val finalDue = if (!dueTouched) p?.dueAt else dueAt
                                    state.addTask(finalTitle, subject, finalDue, note, priority, photo, finalRepeat, remindMode, if (remindMode == "custom") remindAt else null, finalCheck)
                                } else {
                                    state.updateTask(
                                        existing.copy(
                                            title = title.trim(),
                                            subject = subject,
                                            dueAt = dueAt,
                                            note = note,
                                            priority = priority,
                                            photo = photo,
                                            repeat = finalRepeat,
                                            remindMode = remindMode,
                                            remindAt = if (remindMode == "custom") remindAt else null,
                                            checklist = finalCheck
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
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QuickChip("Voice input", false, accent) {
                            error = null
                            startVoice()
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Speaks into the title", color = HWColors.Muted, fontSize = 11.sp)
                    }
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
                        for (s in SubjectStore.all()) {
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
                        QuickChip("+ New", addingSubject, accent) {
                            addingSubject = !addingSubject
                            subjectError = null
                        }
                    }
                    if (addingSubject) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newSubjectName,
                            onValueChange = { newSubjectName = it },
                            label = { Text("New subject name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors(accent)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                    val err = SubjectStore.add(context, newSubjectName, newSubjectColor.toInt())
                                    if (err != null) {
                                        subjectError = err
                                    } else {
                                        subject = newSubjectName.trim()
                                        subjectTouched = true
                                        newSubjectName = ""
                                        addingSubject = false
                                        subjectError = null
                                        state.refreshSubjects()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0A0C12)),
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
                        QuickChip("Weekdays", repeat == "weekdays", accent) { repeat = "weekdays" }
                        QuickChip("Weekly", repeat == "weekly", accent) { repeat = "weekly" }
                        QuickChip("Every 2 weeks", repeat == "biweekly", accent) { repeat = "biweekly" }
                        QuickChip("Monthly", repeat == "monthly", accent) { repeat = "monthly" }
                        QuickChip("Pick days", repeat.startsWith("days:"), accent) {
                            repeat = if (repeat.startsWith("days:")) "none" else if (customDays.isNotEmpty()) repeatDaysRule(customDays) else "days:"
                        }
                    }
                    if (repeat.startsWith("days:")) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val week = listOf(
                                Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
                                Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
                            )
                            for (d in week) {
                                val on = customDays.contains(d)
                                QuickChip(dayShort(d), on, accent) {
                                    val next = if (on) customDays - d else customDays + d
                                    customDays = next
                                    repeat = if (next.isEmpty()) "days:" else repeatDaysRule(next)
                                }
                            }
                        }
                    }
                    if (repeat != "none") {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (repeat.startsWith("days:")) {
                                if (parseRepeatDays(repeat).isEmpty()) "Pick at least one day"
                                else "Ticking it done adds the next copy on " + repeatLabel(repeat)
                            } else {
                                "Ticking it done adds the next " + repeatLabel(repeat).lowercase() + " copy"
                            },
                            color = HWColors.Muted,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Reminder", color = HWColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickChip("Default", remindMode == "default", accent) { remindMode = "default"; remindAt = null }
                        QuickChip("30m before", remindMode == "before30", accent) { remindMode = "before30"; remindAt = null }
                        QuickChip("1h before", remindMode == "before60", accent) { remindMode = "before60"; remindAt = null }
                        QuickChip("3h before", remindMode == "before180", accent) { remindMode = "before180"; remindAt = null }
                        QuickChip("Evening before", remindMode == "eve", accent) { remindMode = "eve"; remindAt = null }
                        QuickChip("Morning of", remindMode == "morning", accent) { remindMode = "morning"; remindAt = null }
                        QuickChip("Custom", remindMode == "custom", accent) { showRemindPicker = true }
                        QuickChip("Off", remindMode == "off", accent) { remindMode = "off"; remindAt = null }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(reminderSummary(remindMode, remindAt), color = HWColors.Muted, fontSize = 11.sp)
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
                    Text("Checklist", color = HWColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newCheck,
                            onValueChange = { newCheck = it },
                            label = { Text("Add a step") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = "Checklist step" },
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors(accent)
                        )
                        Spacer(Modifier.width(6.dp))
                        QuickChip("Add step", false, accent) {
                            val txt = newCheck.trim()
                            if (txt.isNotEmpty()) {
                                checklist = checklist + CheckItem(txt, false)
                                newCheck = ""
                            }
                        }
                    }
                    if (checklist.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        for ((i, c) in checklist.withIndex()) {
                            val dragging = i == dragIndex
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .graphicsLayer { translationY = if (dragging) dragOffset else 0f }
                                    .zIndex(if (dragging) 1f else 0f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (dragging) HWColors.Card else Color.Transparent)
                            ) {
                                Text(
                                    "\u2261",
                                    color = if (dragging) accent else HWColors.Muted,
                                    fontSize = 17.sp,
                                    modifier = Modifier
                                        .width(32.dp)
                                        .padding(vertical = 6.dp)
                                        .semantics { contentDescription = "Reorder step" }
                                        .pointerInput(checklist.size) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    dragIndex = i
                                                    dragOffset = 0f
                                                },
                                                onDragEnd = {
                                                    dragIndex = -1
                                                    dragOffset = 0f
                                                },
                                                onDragCancel = {
                                                    dragIndex = -1
                                                    dragOffset = 0f
                                                },
                                                onDrag = { change, amount ->
                                                    change.consume()
                                                    if (dragIndex >= 0) {
                                                        dragOffset += amount.y
                                                        val rowPx = 40.dp.toPx()
                                                        while (dragOffset > rowPx && dragIndex < checklist.size - 1) {
                                                            val from = dragIndex
                                                            val list = checklist.toMutableList()
                                                            val moved = list.removeAt(from)
                                                            list.add(from + 1, moved)
                                                            checklist = list
                                                            dragIndex = from + 1
                                                            dragOffset -= rowPx
                                                        }
                                                        while (dragOffset < -rowPx && dragIndex > 0) {
                                                            val from = dragIndex
                                                            val list = checklist.toMutableList()
                                                            val moved = list.removeAt(from)
                                                            list.add(from - 1, moved)
                                                            checklist = list
                                                            dragIndex = from - 1
                                                            dragOffset += rowPx
                                                        }
                                                        if (dragIndex == 0) dragOffset = dragOffset.coerceAtLeast(0f)
                                                        if (dragIndex == checklist.size - 1) dragOffset = dragOffset.coerceAtMost(0f)
                                                    }
                                                }
                                            )
                                        }
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            checklist = checklist.mapIndexed { idx, item -> if (idx == i) item.copy(done = !item.done) else item }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(if (c.done) accent else Color.Transparent)
                                            .border(1.dp, if (c.done) accent else HWColors.Muted, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (c.done) Text("\u2713", color = Color(0xFF0A0C12), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    c.text,
                                    color = if (c.done) HWColors.Muted else HWColors.Text,
                                    fontSize = 13.sp,
                                    textDecoration = if (c.done) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "\u2715",
                                    color = HWColors.Muted,
                                    fontSize = 15.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { checklist = checklist.filterIndexed { idx, _ -> idx != i } }
                                        .padding(6.dp)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                checklist.count { it.done }.toString() + " of " + checklist.size + " done",
                                color = HWColors.Muted,
                                fontSize = 11.sp
                            )
                            if (checklist.any { it.done }) {
                                Spacer(Modifier.width(8.dp))
                                QuickChip("Clear done", false, accent) {
                                    checklist = checklist.filter { !it.done }
                                }
                            }
                        }
                    }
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                state.addTask(title.trim(), subject, dueAt, note, priority, photo, repeat, remindMode, if (remindMode == "custom") remindAt else null, checklist.map { it.copy(done = false) })
                                onDismiss()
                            }) {
                                Text("Duplicate", color = accent, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(4.dp))
                            TextButton(onClick = {
                                val lines = ArrayList<String>()
                                lines.add(title.trim() + " (" + subject + ")")
                                if (dueAt != null) lines.add("Due " + dueText(dueAt, System.currentTimeMillis()))
                                if (note.isNotBlank()) lines.add(note)
                                for (c in checklist) lines.add((if (c.done) "[x] " else "[ ] ") + c.text)
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                                send.type = "text/plain"
                                send.putExtra(android.content.Intent.EXTRA_SUBJECT, title.trim())
                                send.putExtra(android.content.Intent.EXTRA_TEXT, lines.joinToString("\n"))
                                try {
                                    context.startActivity(android.content.Intent.createChooser(send, "Share task"))
                                } catch (e: Exception) {
                                }
                            }) {
                                Text("Share", color = accent, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (existing.repeat != "none" && existing.dueAt != null) {
                                TextButton(onClick = {
                                    state.skipTask(existing)
                                    onDismiss()
                                }) {
                                    Text("Skip to next", color = accent, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(8.dp))
                            }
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
    if (showRemindPicker) {
        ReminderTimeDialog(
            accent = accent,
            initial = remindAt ?: dueAt ?: System.currentTimeMillis(),
            onDismiss = { showRemindPicker = false },
            onPick = { pickedTime ->
                remindMode = "custom"
                remindAt = pickedTime
                showRemindPicker = false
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

@Composable
fun ReminderTimeDialog(accent: Color, initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val initCal = remember { Calendar.getInstance().apply { timeInMillis = initial } }
    var year by remember { mutableStateOf(initCal.get(Calendar.YEAR)) }
    var month by remember { mutableStateOf(initCal.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableStateOf(startOfDay(initial)) }
    var hour by remember { mutableStateOf(initCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableStateOf((initCal.get(Calendar.MINUTE) / 5) * 5) }
    val today = remember { startOfDay(System.currentTimeMillis()) }
    val monthNames = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    val btnColors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0A0C12))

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
                Text("Custom reminder", color = HWColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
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
                        fontSize = 16.sp,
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
                Spacer(Modifier.height(6.dp))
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
                Spacer(Modifier.height(2.dp))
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
                                Spacer(Modifier.weight(1f).height(36.dp))
                            } else {
                                val c2 = Calendar.getInstance()
                                c2.set(year, month, day)
                                val ms = startOfDay(c2.timeInMillis)
                                val isSel = ms == selectedDay
                                val isToday = ms == today
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (isSel) accent else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (isToday && !isSel) accent.copy(alpha = 0.6f) else Color.Transparent,
                                            RoundedCornerShape(9.dp)
                                        )
                                        .clickable { selectedDay = ms },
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
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hour", color = HWColors.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    StepBtn("\u2212", { hour = (hour + 23) % 24 }, accent)
                    Text(
                        String.format("%02d", hour),
                        color = HWColors.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    StepBtn("+", { hour = (hour + 1) % 24 }, accent)
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Minutes", color = HWColors.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    StepBtn("\u2212", { minute = ((minute - 5) % 60 + 60) % 60 }, accent)
                    Text(
                        String.format("%02d", minute),
                        color = HWColors.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    StepBtn("+", { minute = (minute + 5) % 60 }, accent)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Reminds " + formatDateTime(setTimeOfDay(selectedDay, hour, minute)),
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = HWColors.Muted)
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { onPick(setTimeOfDay(selectedDay, hour, minute)) },
                        colors = btnColors,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Set reminder", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
