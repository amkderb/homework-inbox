package com.ace.homeworkinbox

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val sharedText = mutableStateOf<String?>(null)
    private val shortcut = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SubjectStore.ensureLoaded(this)
        HWColors.setAmoled(Prefs.amoled(this))
        Notifications.ensureChannels(this)
        readShare(intent)
        readShortcut(intent)
        val appContext = applicationContext
        setContent {
            val state = remember { AppState(appContext) }
            HomeworkApp(
                state = state,
                initialShared = sharedText.value,
                onSharedConsumed = { sharedText.value = null },
                initialShortcut = shortcut.value,
                onShortcutConsumed = { shortcut.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readShare(intent)
        readShortcut(intent)
    }

    private fun readShare(intent: Intent?) {
        if (intent == null) return
        val type = intent.type
        if (intent.action == Intent.ACTION_SEND && type != null && type.startsWith("text/")) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!text.isNullOrBlank()) sharedText.value = text
        }
    }

    private fun readShortcut(intent: Intent?) {
        if (intent == null) return
        val s = intent.getStringExtra("shortcut")
        if (!s.isNullOrBlank()) {
            shortcut.value = s
            intent.removeExtra("shortcut")
        } else if (intent.getBooleanExtra("open_add", false)) {
            shortcut.value = "new_task"
            intent.removeExtra("open_add")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeworkApp(
    state: AppState,
    initialShared: String?,
    onSharedConsumed: () -> Unit,
    initialShortcut: String? = null,
    onShortcutConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val snack = remember { SnackbarHostState() }
    var tab by remember { mutableStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var prefill by remember { mutableStateOf<String?>(null) }
    var bulkAdding by remember { mutableStateOf(false) }
    var bulkPrefill by remember { mutableStateOf<String?>(null) }
    var splash by remember { mutableStateOf(true) }
    var wasOpen by remember { mutableStateOf(0) }
    var knownIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var firstLoad by remember { mutableStateOf(true) }
    val splashScale by rememberInfiniteTransition(label = "splash").animateFloat(
        initialValue = 0.9f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "splashScale"
    )

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }
    LaunchedEffect(Unit) {
        state.open()
        EggHub.timeEggs(context, state.exams)
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) {
        delay(1500)
        splash = false
    }
    LaunchedEffect(initialShared) {
        if (!initialShared.isNullOrBlank()) {
            val lines = initialShared.lines().count { it.trim().isNotEmpty() }
            if (lines >= 2) {
                bulkPrefill = initialShared
                bulkAdding = true
            } else {
                prefill = initialShared
                editing = null
                adding = true
            }
            onSharedConsumed()
        }
    }
    LaunchedEffect(initialShortcut) {
        val s = initialShortcut
        if (!s.isNullOrBlank()) {
            if (s == "today") {
                tab = 1
            } else if (s == "stats") {
                tab = 2
            } else if (s == "new_task") {
                editing = null
                prefill = null
                adding = true
            }
            onShortcutConsumed()
        }
    }
    LaunchedEffect(adding) {
        if (adding) EggHub.tap(context, "add_sheet", listOf(3 to "add_sheet_3", 10 to "add_sheet_10"))
    }
    LaunchedEffect(bulkAdding) {
        if (bulkAdding) EggHub.tap(context, "bulk_open", listOf(3 to "bulk_3"))
    }
    LaunchedEffect(state.event?.stamp) {
        val ev = state.event
        if (ev != null) {
            val res = snack.showSnackbar(
                message = ev.text,
                actionLabel = if (ev.canUndo) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                state.undoLast()
            }
        }
    }

    val activeTasks = state.tasks.filter { !it.deleted }
    val openCount = activeTasks.count { !it.done }
    LaunchedEffect(openCount, activeTasks.size, state.statsKey) {
        EggHub.taskCount(context, activeTasks.size)
        if (activeTasks.isNotEmpty() && openCount == 0) {
            EggHub.collect(context, "all_done")
            if (wasOpen > 0) EggHub.play(context, "goal", "GOAL!", "Every task done - top bins!")
        }
        wasOpen = openCount
    }
    LaunchedEffect(state.statsKey) {
        EggHub.doneMilestones(context)
    }
    LaunchedEffect(state.tasks) {
        if (state.tasks.any { !it.deleted && it.checklist.isNotEmpty() && it.checklist.all { c -> c.done } }) {
            EggHub.collect(context, "checklist_all")
        }
        val ids = activeTasks.map { it.id }.toSet()
        if (!firstLoad) {
            for (t in activeTasks) {
                if (t.id !in knownIds) EggHub.taskTitle(context, t.title)
            }
        }
        knownIds = ids
        firstLoad = false
    }

    val accent = Color(state.accent)
    HomeworkTheme(accent, state.textScale) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = HWColors.Bg,
                snackbarHost = {
                    SnackbarHost(snack) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = HWColors.Card,
                            contentColor = HWColors.Text,
                            actionColor = accent,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                },
                bottomBar = {
                    val nowMs = System.currentTimeMillis()
                    val todayBadge = state.tasks.count {
                        !it.deleted && !it.done && it.dueAt != null && it.dueAt < addDays(startOfDay(nowMs), 1)
                    }
                    BottomBar(tab, accent, todayBadge) { tab = it }
                },
                floatingActionButton = {
                    AnimatedVisibility(visible = tab != 3, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                        val fabInter = remember { MutableInteractionSource() }
                        val fabScale = pressScale(fabInter)
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .scaled(fabScale)
                                .clip(CircleShape)
                                .background(accent)
                                .combinedClickable(
                                    interactionSource = fabInter,
                                    indication = null,
                                    onClick = {
                                        editing = null
                                        prefill = null
                                        adding = true
                                    },
                                    onLongClick = {
                                        EggHub.collect(context, "fab_long", "The + has a secret: long-press works here")
                                    }
                                )
                                .semantics { contentDescription = "Add task" },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A0C12))
                        }
                    }
                }
            ) { pad ->
                Column(
                    modifier = Modifier
                        .padding(pad)
                        .fillMaxSize()
                ) {
                    FocusBar(state, accent)
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        Crossfade(targetState = tab, animationSpec = tween(200), label = "tab") { t ->
                            if (t == 0) {
                                InboxScreen(state, accent, onBulk = {
                                    bulkPrefill = null
                                    bulkAdding = true
                                }) { task -> editing = task }
                            } else if (t == 1) {
                                TodayScreen(state, accent) { task -> editing = task }
                            } else if (t == 2) {
                                StatsScreen(state, accent)
                            } else {
                                SettingsScreen(state, accent)
                            }
                        }
                    }
                }
            }

            if (bulkAdding) {
                BulkAddDialog(state, accent, initial = bulkPrefill) {
                    bulkAdding = false
                    bulkPrefill = null
                }
            }

            if (adding || editing != null) {
                AddTaskDialog(
                    state = state,
                    accent = accent,
                    task = editing,
                    prefill = prefill,
                    onDismiss = {
                        adding = false
                        editing = null
                        prefill = null
                    }
                )
            }

            EggFxLayer(accent)

            if (splash) {
                val inter = remember { MutableInteractionSource() }
                var lastTap by remember { mutableStateOf(0L) }
                var taps by remember { mutableStateOf(0) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(HWColors.Bg)
                        .clickable(interactionSource = inter, indication = null) {
                            val nowT = System.currentTimeMillis()
                            if (nowT - lastTap > 800L) taps = 0
                            taps++
                            lastTap = nowT
                            if (taps >= 3) {
                                EggHub.collect(context, "splash_3", "You tapped the splash. Built different.")
                                splash = false
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .scaled(splashScale)
                                .clip(RoundedCornerShape(24.dp))
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("\u2713", color = Color(0xFF0A0C12), fontSize = 40.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.size(14.dp))
                        Text("Homework Inbox", color = HWColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                        Text("Every task, one place", color = HWColors.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomBar(tab: Int, accent: Color, todayBadge: Int, onTab: (Int) -> Unit) {
    val ctx = LocalContext.current
    val labels = listOf("Inbox", "Today", "Stats", "Settings")
    val recent = remember { mutableStateListOf<Pair<Int, Long>>() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(HWColors.Surface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in labels.indices) {
            val sel = tab == i
            val inter = remember { MutableInteractionSource() }
            val sc = pressScale(inter)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .scaled(sc)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) accent.copy(alpha = 0.16f) else Color.Transparent)
                    .combinedClickable(
                        interactionSource = inter,
                        indication = null,
                        onClick = {
                            val nowT = System.currentTimeMillis()
                            recent.add(i to nowT)
                            while (recent.size > 14) recent.removeAt(0)
                            val seq = recent.map { it.first }
                            if (seq.size >= 7 && seq.subList(seq.size - 7, seq.size) == listOf(0, 1, 2, 3, 2, 1, 0)) {
                                EggHub.collect(ctx, "tab_konami", "Up, up, down, down... tab edition")
                            }
                            val cutoff = nowT - 4000L
                            if (recent.filter { it.second >= cutoff }.map { it.first }.toSet().size == 4) {
                                EggHub.collect(ctx, "tab_all_fast")
                            }
                            EggHub.tabTap(ctx, i)
                            onTab(i)
                        },
                        onLongClick = {
                            EggHub.tabLong(ctx, i)
                            onTab(i)
                        }
                    )
                    .padding(vertical = 10.dp)
                    .semantics { contentDescription = labels[i] + " tab" },
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    labels[i],
                    color = if (sel) accent else HWColors.Muted,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 14.sp
                )
                if (i == 1 && todayBadge > 0) {
                    Text(
                        " " + todayBadge.toString(),
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
