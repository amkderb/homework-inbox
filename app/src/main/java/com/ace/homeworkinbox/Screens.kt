package com.ace.homeworkinbox

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Section(val label: String, val color: Color, val tasks: List<Task>)

@Composable
fun fieldColors(accent: Color): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = HWColors.Border,
    focusedTextColor = HWColors.Text,
    unfocusedTextColor = HWColors.Text,
    cursorColor = accent,
    focusedLabelColor = accent,
    unfocusedLabelColor = HWColors.Muted,
    focusedContainerColor = HWColors.Surface,
    unfocusedContainerColor = HWColors.Surface,
    focusedPlaceholderColor = HWColors.Muted,
    unfocusedPlaceholderColor = HWColors.Muted
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HwLogo(accent: Color, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val inter = remember { MutableInteractionSource() }
    val sc = pressScale(inter)
    Box(
        modifier = modifier
            .scaled(sc)
            .clip(RoundedCornerShape(12.dp))
            .background(accent)
            .combinedClickable(
                interactionSource = inter,
                indication = null,
                onClick = { EggHub.logoTap(ctx) },
                onLongClick = { EggHub.logoLong(ctx) }
            )
            .semantics { contentDescription = "Homework Inbox logo" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(9.dp)) {
            val w = size.width
            val h = size.height
            val ink = Color(0xFF0A0C12)
            val cap = StrokeCap.Round
            val lw = 2.4.dp.toPx()
            drawLine(ink, Offset(w * 0.12f, h * 0.22f), Offset(w * 0.88f, h * 0.22f), strokeWidth = lw, cap = cap)
            drawLine(ink, Offset(w * 0.12f, h * 0.46f), Offset(w * 0.70f, h * 0.46f), strokeWidth = lw, cap = cap)
            drawLine(ink, Offset(w * 0.12f, h * 0.70f), Offset(w * 0.46f, h * 0.70f), strokeWidth = lw, cap = cap)
            drawCircle(Color(0xFFEEF1F8), radius = w * 0.20f, center = Offset(w * 0.76f, h * 0.74f))
            drawLine(ink, Offset(w * 0.64f, h * 0.74f), Offset(w * 0.73f, h * 0.84f), strokeWidth = lw, cap = cap)
            drawLine(ink, Offset(w * 0.73f, h * 0.84f), Offset(w * 0.89f, h * 0.63f), strokeWidth = lw, cap = cap)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InboxScreen(state: AppState, accent: Color, onBulk: () -> Unit, onOpen: (Task) -> Unit) {
    val now = System.currentTimeMillis()
    var search by remember { mutableStateOf("") }
    var subjectFilter by remember { mutableStateOf<String?>(null) }
    var archive by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf<Long?>(null) }
    var selectMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    val context = LocalContext.current
    var sortMode by remember { mutableStateOf(Prefs.sortMode(context)) }
    var actionTask by remember { mutableStateOf<Task?>(null) }
    val eggRev = EggFx.rev
    val eggHint = remember(eggRev, dayStamp(now)) { EggStore.todayHint(context, now) }
    val eggFound = remember(eggRev) { EggStore.foundCount(context) }

    val active = state.tasks.filter { !it.deleted }
    val base = if (archive) active.filter { it.done } else active.filter { !it.done }
    val q = search.trim().lowercase(Locale.getDefault())
    val dayFilter = selectedDay
    val filtered = base.filter { t ->
        (subjectFilter == null || t.subject == subjectFilter) &&
            (q.isEmpty() || t.title.lowercase(Locale.getDefault()).contains(q) || t.note.lowercase(Locale.getDefault()).contains(q) || t.subject.lowercase(Locale.getDefault()).contains(q) || t.checklist.any { it.text.lowercase(Locale.getDefault()).contains(q) }) &&
            (dayFilter == null || (t.dueAt != null && startOfDay(t.dueAt) == startOfDay(dayFilter)))
    }

    val sections = ArrayList<Section>()
    if (archive) {
        if (filtered.isNotEmpty()) {
            val doneSorted = when (sortMode) {
                "priority" -> filtered.sortedWith(compareByDescending<Task> { it.priority }.thenByDescending { it.updatedAt })
                "subject" -> filtered.sortedWith(compareBy<Task> { it.subject.lowercase(Locale.getDefault()) }.thenByDescending { it.updatedAt })
                else -> filtered.sortedByDescending { it.updatedAt }
            }
            sections.add(Section("Done \u00b7 " + filtered.size, HWColors.Green, doneSorted))
        }
    } else {
        val overdue = filtered.filter { it.dueAt != null && it.dueAt < now }.sortedBy { it.dueAt }
        if (overdue.isNotEmpty()) sections.add(Section("Overdue", HWColors.Red, overdue))
        val upcoming = filtered.filter { it.dueAt != null && it.dueAt >= now }
        val byDay = HashMap<Long, ArrayList<Task>>()
        for (t in upcoming) {
            val k = startOfDay(t.dueAt!!)
            val list = byDay[k]
            if (list == null) byDay[k] = arrayListOf(t) else list.add(t)
        }
        val days = byDay.keys.sorted()
        for (d in days) {
            val items = byDay[d] ?: continue
            when (sortMode) {
                "priority" -> items.sortWith(compareByDescending<Task> { it.priority }.thenBy { it.dueAt })
                "subject" -> items.sortWith(compareBy<Task> { it.subject.lowercase(Locale.getDefault()) }.thenBy { it.dueAt })
                else -> items.sortWith(compareByDescending<Task> { it.priority }.thenBy { it.dueAt })
            }
            sections.add(Section(dayLabel(d, now), HWColors.Text, items))
        }
        val noDate = filtered.filter { it.dueAt == null }
        if (noDate.isNotEmpty()) {
            val noDateSorted = when (sortMode) {
                "subject" -> noDate.sortedWith(compareBy<Task> { it.subject.lowercase(Locale.getDefault()) })
                else -> noDate.sortedByDescending { it.priority }
            }
            sections.add(Section("No due date", HWColors.Muted, noDateSorted))
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item(key = "top") {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 12.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HwLogo(accent, Modifier.size(42.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Homework Inbox",
                            color = HWColors.Text,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            modifier = Modifier.combinedClickable(
                                onClick = { EggHub.titleTap(context) },
                                onLongClick = { EggHub.titleLong(context) }
                            )
                        )
                        val sub = when {
                            state.syncing -> "Syncing\u2026"
                            state.syncLine.isNotEmpty() -> state.syncLine
                            else -> "Every task, one place"
                        }
                        Text(
                            sub,
                            color = if (state.syncOk == false) HWColors.Red else HWColors.Muted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.combinedClickable(
                                onClick = { EggHub.subtitleTap(context) },
                                onLongClick = null
                            )
                        )
                    }
                    if (state.syncing) {
                        Text("Syncing\u2026", color = accent, fontSize = 12.sp)
                    } else {
                        Text(
                            "Sync",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = {
                                        EggHub.syncTap(context)
                                        state.syncNow(false)
                                    },
                                    onLongClick = { EggHub.syncLong(context) }
                                )
                                .padding(8.dp)
                                .semantics { contentDescription = "Sync now" }
                        )
                    }
                }
                WeekStrip(state.tasks, now, selectedDay, accent) { picked ->
                    EggHub.weekTap(context)
                    selectedDay = if (selectedDay != null && startOfDay(selectedDay!!) == startOfDay(picked)) null else picked
                }
                var quick by remember { mutableStateOf("") }
                val quickParsed = remember(quick) { if (quick.isBlank()) null else parseQuickText(quick) }
                fun submitQuick() {
                    if (quick.isNotBlank()) {
                        if (!EggHub.quickWord(context, quick)) state.quickAdd(quick)
                        quick = ""
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quick,
                        onValueChange = { quick = it },
                        singleLine = true,
                        placeholder = { Text("Quick add: Maths page 42 due tomorrow", color = HWColors.Muted, fontSize = 13.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = "Quick add field" },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitQuick() })
                    )
                    Spacer(Modifier.width(6.dp))
                    val quickOn = quick.isNotBlank()
                    val addInter = remember { MutableInteractionSource() }
                    val addScale = pressScale(addInter)
                    Box(
                        modifier = Modifier
                            .scaled(addScale)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (quickOn) accent else HWColors.Chip)
                            .clickable(interactionSource = addInter, indication = null, enabled = quickOn) {
                                submitQuick()
                            }
                            .padding(horizontal = 12.dp, vertical = 13.dp)
                            .semantics { contentDescription = "Quick add task" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Add",
                            color = if (quickOn) Color(0xFF0A0C12) else HWColors.Muted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (quickParsed != null && quick.isNotBlank()) {
                    val det = quickParsed.subject + (if (quickParsed.dueAt != null) " \u00b7 " + dueText(quickParsed.dueAt, now) else " \u00b7 no date") + (if (quickParsed.priority >= 2) " \u00b7 high" else "")
                    Text(
                        det,
                        color = accent,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 20.dp, top = 1.dp)
                    )
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = {
                        search = it
                        EggHub.searchWord(context, it)
                    },
                    singleLine = true,
                    placeholder = { Text(if (archive) "Search archive" else "Search tasks", color = HWColors.Muted) },
                    trailingIcon = { if (search.isNotEmpty()) Text("\u2715", color = HWColors.Muted, fontSize = 14.sp, modifier = Modifier.clickable { search = "" }.padding(8.dp)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(accent)
                )
                Spacer(Modifier.height(8.dp))
                SubjectChips(subjectFilter, accent) { picked ->
                    subjectFilter = if (picked == null || picked == subjectFilter) null else picked
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Chip("Archive (" + active.count { it.done } + ")", archive, accent) {
                        archive = !archive
                        selectMode = false
                        selected = emptySet()
                    }
                    if (archive && active.any { it.done }) {
                        Spacer(Modifier.width(8.dp))
                        Chip("Clear archive", false, accent) { state.clearArchive() }
                    }
                    if (selectedDay != null) {
                        Spacer(Modifier.width(8.dp))
                        Chip("Clear day", false, accent) { selectedDay = null }
                    }
                    Spacer(Modifier.weight(1f))
                    if (!selectMode) {
                        Chip("Paste list", false, accent) { onBulk() }
                        Spacer(Modifier.width(6.dp))
                    }
                    if (filtered.isNotEmpty() || selectMode) {
                        Chip(if (selectMode) "Cancel" else "Select", selectMode, accent) {
                            selectMode = !selectMode
                            if (!selectMode) selected = emptySet()
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sort", color = HWColors.Muted, fontSize = 12.sp)
                    Chip("Due", sortMode == "due", accent) { sortMode = "due"; Prefs.setSortMode(context, "due") }
                    Chip("Priority", sortMode == "priority", accent) { sortMode = "priority"; Prefs.setSortMode(context, "priority") }
                    Chip("Subject", sortMode == "subject", accent) { sortMode = "subject"; Prefs.setSortMode(context, "subject") }
                }
                if (selectMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(selected.size.toString() + " selected", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Chip("All", false, accent) { selected = filtered.map { it.id }.toSet() }
                        Chip("None", false, accent) { selected = emptySet() }
                        Chip("Mark done", false, accent) {
                            if (selected.isNotEmpty()) {
                                state.completeMany(selected)
                                selected = emptySet()
                                selectMode = false
                            }
                        }
                        Chip("To today", false, accent) {
                            if (selected.isNotEmpty()) {
                                state.moveManyToToday(selected)
                                selected = emptySet()
                                selectMode = false
                            }
                        }
                        Chip("To tomorrow", false, accent) {
                            if (selected.isNotEmpty()) {
                                state.moveManyToTomorrow(selected)
                                selected = emptySet()
                                selectMode = false
                            }
                        }
                        Chip("Next week", false, accent) {
                            if (selected.isNotEmpty()) {
                                state.moveManyToNextWeek(selected)
                                selected = emptySet()
                                selectMode = false
                            }
                        }
                        Chip("Delete", false, accent) {
                            if (selected.isNotEmpty()) {
                                state.deleteMany(selected)
                                selected = emptySet()
                                selectMode = false
                            }
                        }
                    }
                }
            }
        }
        if (sections.isEmpty()) {
            item(key = "empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (archive) "Nothing in the archive yet" else "No tasks here",
                        color = HWColors.Muted,
                        fontSize = 15.sp,
                        modifier = Modifier.combinedClickable(
                            onClick = {
                                if (archive) EggHub.emptyArchive(context) else EggHub.emptyInbox(context)
                            },
                            onLongClick = null
                        )
                    )
                    if (!archive) {
                        if (q.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Chip("Search archive", false, accent) {
                                archive = true
                            }
                        } else {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Tap + to add your first one",
                                color = HWColors.Muted,
                                fontSize = 13.sp,
                                modifier = Modifier.combinedClickable(
                                    onClick = { EggHub.emptyTap(context) },
                                    onLongClick = null
                                )
                            )
                        }
                    }
                }
            }
        }
        for (sec in sections) {
            item(key = "header-" + sec.label) {
                if (sec.label == "Overdue") {
                    SectionHeader(sec.label, sec.color, sec.tasks.size, action = {
                        Chip("Move to today", false, accent) { state.rescheduleOverdue() }
                    })
                } else {
                    SectionHeader(sec.label, sec.color, sec.tasks.size)
                }
            }
            items(sec.tasks, key = { it.id }) { t ->
                Appear {
                    TaskCard(
                        t,
                        accent,
                        now,
                        ticked = state.justTicked.contains(t.id),
                        focusMin = state.focusMinutes[t.id] ?: 0,
                        selectionMode = selectMode,
                        selected = selected.contains(t.id),
                        onClick = { onOpen(t) },
                        onSelectToggle = {
                            selected = if (selected.contains(t.id)) selected - t.id else selected + t.id
                        },
                        onToggle = { state.toggleDone(t) },
                        onCheckToggle = { i -> state.toggleChecklist(t, i) },
                        onLongPress = { actionTask = t }
                    )
                }
            }
        }
        item(key = "hint-row") {
            val h = EggStore.todayHint(context, now)
            val f = EggStore.foundCount(context)
            if (h != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(HWColors.Card)
                        .border(1.dp, HWColors.Border, RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = { EggHub.hintTap(context) },
                            onLongClick = { EggHub.hintLong(context) }
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("?", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Today's hint: " + h.hint,
                        color = HWColors.Text,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "EGGS " + f + "/" + EggCatalog.TOTAL,
                        color = accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { EggHub.counterTap(context) }
                    )
                }
            }
        }
    }
    val at = actionTask
    if (at != null) {
        TaskQuickMenu(state, at, accent, onEdit = { onOpen(it) }, onDismiss = { actionTask = null })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodayScreen(state: AppState, accent: Color, onOpen: (Task) -> Unit) {
    val ctx = LocalContext.current
    val now = System.currentTimeMillis()
    val active = state.tasks.filter { !it.deleted && !it.done }
    val todayStart = startOfDay(now)
    val tomorrowStart = addDays(todayStart, 1)
    val overdue = active.filter { it.dueAt != null && it.dueAt < now }.sortedBy { it.dueAt }
    val today = active.filter { it.dueAt != null && it.dueAt >= now && startOfDay(it.dueAt) == todayStart }.sortedBy { it.dueAt }
    val tomorrow = active.filter { it.dueAt != null && it.dueAt >= now && startOfDay(it.dueAt) == tomorrowStart }.sortedBy { it.dueAt }
    val weekEnd = addDays(todayStart, 7)
    val later = active.filter {
        it.dueAt != null && it.dueAt >= now && startOfDay(it.dueAt) > tomorrowStart && startOfDay(it.dueAt) <= weekEnd
    }.sortedBy { it.dueAt }
    val sections = ArrayList<Section>()
    if (overdue.isNotEmpty()) sections.add(Section("Overdue", HWColors.Red, overdue))
    if (today.isNotEmpty()) sections.add(Section("Today", accent, today))
    if (tomorrow.isNotEmpty()) sections.add(Section("Tomorrow", HWColors.Text, tomorrow))
    if (later.isNotEmpty()) sections.add(Section("Later this week", HWColors.Text, later))
    var actionTask by remember { mutableStateOf<Task?>(null) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item(key = "today-top") {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)) {
                Text(
                    "Today",
                    color = HWColors.Text,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
                Text(dateLong(now), color = HWColors.Muted, fontSize = 13.sp)
                val todayEggRev = EggFx.rev
                val todayEggHint = remember(todayEggRev, dayStamp(now)) { EggStore.todayHint(ctx, now) }
                val todayEggFound = remember(todayEggRev) { EggStore.foundCount(ctx) }
                if (todayEggHint != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(HWColors.Card)
                            .border(1.dp, HWColors.Border, RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = { EggHub.hintTap(ctx) },
                                onLongClick = { EggHub.hintLong(ctx) }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("?", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Today's hint: " + todayEggHint.hint,
                            color = HWColors.Text,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "EGGS " + todayEggFound + "/" + EggCatalog.TOTAL,
                            color = accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { EggHub.counterTap(ctx) }
                        )
                    }
                }
                val streak = streakDays(state.appContext, now)
                val focusStatKey = state.statsKey
                val focusTodayMin = focusDayMap(state.appContext)[dayStamp(now)] ?: 0
                if (streak >= 2 || focusTodayMin > 0) {
                    Spacer(Modifier.height(2.dp))
                    val parts = ArrayList<String>()
                    if (streak >= 2) parts.add(streak.toString() + "-day streak")
                    if (focusTodayMin > 0) parts.add(focusTodayMin.toString() + " min focus today")
                    Text(parts.joinToString(" \u00b7 "), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    StatPill(overdue.size.toString() + " overdue", HWColors.Red)
                    Spacer(Modifier.width(8.dp))
                    StatPill(today.size.toString() + " today", accent)
                    Spacer(Modifier.width(8.dp))
                    StatPill(tomorrow.size.toString() + " tomorrow", HWColors.Muted)
                }
                ExamsCard(state.exams, accent, now)
                val weekItems = state.tasks.filter {
                    !it.deleted && it.dueAt != null &&
                        startOfDay(it.dueAt) >= todayStart && startOfDay(it.dueAt) <= weekEnd
                }
                val doneWeek = weekItems.count { it.done }
                if (weekItems.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("This week", color = HWColors.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Text(
                            doneWeek.toString() + " of " + weekItems.size + " done",
                            color = HWColors.Text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    val weekFraction by animateFloatAsState(
                        targetValue = doneWeek.toFloat() / weekItems.size.toFloat(),
                        animationSpec = tween(600),
                        label = "weekProgress"
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(HWColors.Chip)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(weekFraction.coerceIn(0.02f, 1f))
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(accent)
                        )
                    }
                }
                val bySubject = active.groupBy { it.subject }.map { it.key to it.value.size }.sortedByDescending { it.second }.take(5)
                if (bySubject.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Open by subject", color = HWColors.Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    for ((subName, subCount) in bySubject) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(subjectColor(subName))
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(subName, color = HWColors.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(subCount.toString(), color = HWColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (sections.isEmpty()) {
            item(key = "today-empty") {
                Text(
                    "Nothing due today or tomorrow.",
                    color = HWColors.Muted,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(24.dp)
                        .combinedClickable(
                            onClick = { EggHub.emptyToday(ctx) },
                            onLongClick = null
                        )
                )
            }
        }
        for (sec in sections) {
            item(key = "t-header-" + sec.label) {
                if (sec.label == "Overdue") {
                    SectionHeader(sec.label, sec.color, sec.tasks.size, action = {
                        Chip("Move to today", false, accent) { state.rescheduleOverdue() }
                    })
                } else {
                    SectionHeader(sec.label, sec.color, sec.tasks.size)
                }
            }
            items(sec.tasks, key = { "t-" + it.id }) { t ->
                Appear {
                    TaskCard(t, accent, now, ticked = state.justTicked.contains(t.id), focusMin = state.focusMinutes[t.id] ?: 0, onClick = { onOpen(t) }, onToggle = { state.toggleDone(t) }, onCheckToggle = { i -> state.toggleChecklist(t, i) }, onLongPress = { actionTask = t })
                }
            }
        }
    }
    val at = actionTask
    if (at != null) {
        TaskQuickMenu(state, at, accent, onEdit = { onOpen(it) }, onDismiss = { actionTask = null })
    }
}

@Composable
fun WeekStrip(tasks: List<Task>, now: Long, selectedDay: Long?, accent: Color, onPick: (Long) -> Unit) {
    val days = remember(now) {
        val out = ArrayList<Long>()
        val base = startOfDay(now)
        for (i in 0..6) out.add(addDays(base, i))
        out
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val today = startOfDay(now)
        for (d in days) {
            val cal = Calendar.getInstance()
            cal.timeInMillis = d
            val dow = SimpleDateFormat("EEE", Locale.getDefault()).format(Date(d))
            val dayNum = cal.get(Calendar.DAY_OF_MONTH)
            val has = tasks.any { !it.deleted && !it.done && it.dueAt != null && startOfDay(it.dueAt) == d }
            val sel = selectedDay != null && startOfDay(selectedDay) == d
            val isToday = today == d
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) accent.copy(alpha = 0.22f) else HWColors.Surface)
                    .border(
                        1.dp,
                        if (sel) accent else if (isToday) accent.copy(alpha = 0.5f) else HWColors.Border,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onPick(d) }
                    .padding(vertical = 8.dp)
                    .semantics { contentDescription = "Day " + dayNum },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(dow, color = if (sel || isToday) accent else HWColors.Muted, fontSize = 10.sp)
                Text(dayNum.toString(), color = HWColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (has) accent else Color.Transparent)
                )
            }
        }
    }
}

@Composable
fun SubjectChips(selected: String?, accent: Color, onPick: (String?) -> Unit) {
    val list = SubjectStore.all()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val selAll = selected == null
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (selAll) accent.copy(alpha = 0.2f) else HWColors.Chip)
                .border(1.dp, if (selAll) accent else HWColors.Border, RoundedCornerShape(20.dp))
                .clickable { onPick(null) }
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                "All",
                color = if (selAll) accent else HWColors.Text,
                fontSize = 13.sp,
                fontWeight = if (selAll) FontWeight.Bold else FontWeight.Normal
            )
        }
        for (s in list) {
            val sel = selected == s.name
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (sel) s.color.copy(alpha = 0.22f) else HWColors.Chip)
                    .border(1.dp, if (sel) s.color else HWColors.Border, RoundedCornerShape(20.dp))
                    .clickable { onPick(s.name) }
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
}

@Composable
fun Chip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val inter = remember { MutableInteractionSource() }
    val sc = pressScale(inter)
    Box(
        modifier = Modifier
            .scaled(sc)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else HWColors.Chip)
            .border(1.dp, if (selected) accent else HWColors.Border, RoundedCornerShape(20.dp))
            .clickable(interactionSource = inter, indication = null) { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = if (selected) accent else HWColors.Text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SectionHeader(label: String, color: Color, count: Int, action: (@Composable () -> Unit)? = null) {
    val ctx = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = color,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.combinedClickable(
                onClick = {
                    EggHub.sectionTap(ctx)
                    if (label == "No due date") EggHub.noDateTap(ctx)
                },
                onLongClick = { EggHub.sectionLong(ctx) }
            )
        )
        Spacer(Modifier.width(8.dp))
        Text(count.toString(), color = HWColors.Muted, fontSize = 12.sp)
        if (action != null) {
            Spacer(Modifier.weight(1f))
            action()
        }
    }
}

@Composable
fun StatPill(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(HWColors.Chip)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
