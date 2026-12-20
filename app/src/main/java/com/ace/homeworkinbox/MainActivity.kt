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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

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

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }
    LaunchedEffect(Unit) {
        state.open()
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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

    val accent = Color(state.accent)
    HomeworkTheme(accent, state.textScale) {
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
                if (tab != 3) {
                    FloatingActionButton(
                        onClick = {
                            editing = null
                            prefill = null
                            adding = true
                        },
                        containerColor = accent,
                        contentColor = Color(0xFF0A0C12),
                        modifier = Modifier.semantics { contentDescription = "Add task" }
                    ) {
                        Text("+", fontSize = 28.sp, fontWeight = FontWeight.Bold)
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
                    if (tab == 0) {
                        InboxScreen(state, accent, onBulk = {
                            bulkPrefill = null
                            bulkAdding = true
                        }) { t -> editing = t }
                    } else if (tab == 1) {
                        TodayScreen(state, accent) { t -> editing = t }
                    } else if (tab == 2) {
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
}

@Composable
fun BottomBar(tab: Int, accent: Color, todayBadge: Int, onTab: (Int) -> Unit) {
    val labels = listOf("Inbox", "Today", "Stats", "Settings")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(HWColors.Surface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in labels.indices) {
            val sel = tab == i
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) accent.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onTab(i) }
                    .padding(vertical = 10.dp)
                    .semantics { contentDescription = labels[i] + " tab" },
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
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
