package com.ace.homeworkinbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class TaskDraft(val title: String, val subject: String, val dueAt: Long?)

private val bulletPrefix = Regex("^\\s*(?:[-*\\u2022]|\\d{1,2}[.)])\\s*")

fun parseBulkLines(raw: String, now: Long = System.currentTimeMillis()): List<TaskDraft> {
    val out = ArrayList<TaskDraft>()
    for (line in raw.lines()) {
        var s = line.trim()
        if (s.isEmpty()) continue
        s = s.replace(bulletPrefix, "").trim()
        if (s.isEmpty()) continue
        if (s.length > 200) s = s.take(200)
        val p = DateParser.parse(s, now)
        val title = p.title.trim().ifEmpty { s }
        out.add(TaskDraft(title, guessSubject(title), p.dueAt))
    }
    return out
}

@Composable
fun BulkAddDialog(state: AppState, accent: Color, initial: String?, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial ?: "") }
    val drafts = remember(text) { parseBulkLines(text) }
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Add several", color = HWColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("One task per line; dates like due tomorrow are read", color = HWColors.Muted, fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            if (drafts.isNotEmpty()) {
                                state.addMany(drafts)
                                onDismiss()
                            }
                        },
                        enabled = drafts.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color(0xFF0A0C12),
                            disabledContainerColor = HWColors.Chip,
                            disabledContentColor = HWColors.Muted
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            if (drafts.isEmpty()) "Add tasks" else "Add " + drafts.size + (if (drafts.size == 1) " task" else " tasks"),
                            fontWeight = FontWeight.Bold
                        )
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
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Tasks") },
                        placeholder = { Text("Maths page 42 due tomorrow", color = HWColors.Muted) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 130.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(accent)
                    )
                    Spacer(Modifier.height(10.dp))
                    if (drafts.isNotEmpty()) {
                        Text(drafts.size.toString() + " found", color = HWColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        for (d in drafts.take(12)) {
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
                                        .background(subjectColor(d.subject))
                                )
                                Spacer(Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        d.title,
                                        color = HWColors.Text,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        d.subject + (if (d.dueAt != null) " \u00b7 " + dueText(d.dueAt, System.currentTimeMillis()) else ""),
                                        color = HWColors.Muted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        if (drafts.size > 12) {
                            Text("+" + (drafts.size - 12) + " more", color = HWColors.Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
