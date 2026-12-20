package com.ace.homeworkinbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
fun TaskQuickMenu(state: AppState, task: Task, accent: Color, onEdit: (Task) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var pickDate by remember { mutableStateOf(false) }
    if (pickDate) {
        CalendarDialog(accent, task.dueAt ?: System.currentTimeMillis(), onDismiss = { pickDate = false }) { picked ->
            state.moveTaskToDay(task, picked)
            pickDate = false
            onDismiss()
        }
        return
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(HWColors.Surface)
                .border(1.dp, HWColors.Border, RoundedCornerShape(18.dp))
                .padding(14.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("Quick actions", color = HWColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                task.title,
                color = HWColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            MenuRow(if (task.done) "Mark not done" else "Mark done", if (task.done) HWColors.Muted else accent) {
                state.toggleDone(task)
                onDismiss()
            }
            MenuRow("Edit task", accent) {
                onEdit(task)
                onDismiss()
            }
            MenuRow("Duplicate", accent) {
                state.duplicateTask(task)
                onDismiss()
            }
            MenuRow("Share", accent) {
                shareTaskText(context, task)
                onDismiss()
            }
            if (!task.done) {
                MenuRow("Focus 25 min", accent) {
                    state.startFocus(task)
                    onDismiss()
                }
                MenuRow("Focus 15 min", accent) {
                    state.startFocus(task, 15)
                    onDismiss()
                }
                MenuRow("Focus 45 min", accent) {
                    state.startFocus(task, 45)
                    onDismiss()
                }
                MenuRow("Focus 60 min", accent) {
                    state.startFocus(task, 60)
                    onDismiss()
                }
                MenuRow("Move to date\u2026", accent) {
                    pickDate = true
                }
                MenuRow("Move to today", accent) {
                    state.moveManyToToday(setOf(task.id))
                    onDismiss()
                }
                MenuRow("Move to tomorrow", accent) {
                    state.moveManyToTomorrow(setOf(task.id))
                    onDismiss()
                }
                MenuRow("Move to next week", accent) {
                    state.moveManyToNextWeek(setOf(task.id))
                    onDismiss()
                }
            }
            if (task.repeat != "none" && task.dueAt != null) {
                MenuRow("Skip to next", accent) {
                    state.skipTask(task)
                    onDismiss()
                }
            }
            MenuRow("Delete task", HWColors.Red) {
                state.deleteTask(task)
                onDismiss()
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Cancel",
                color = HWColors.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onDismiss() }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
fun MenuRow(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label,
        color = color,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 11.dp)
    )
}
