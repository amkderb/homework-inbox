package com.ace.homeworkinbox

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskCard(
    t: Task,
    accent: Color,
    now: Long,
    ticked: Boolean = false,
    focusMin: Int = 0,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onSelectToggle: (() -> Unit)? = null,
    onToggle: () -> Unit,
    onCheckToggle: ((Int) -> Unit)? = null,
    onLongPress: (() -> Unit)? = null
) {
    val showDone = t.done || ticked
    val overdue = t.dueAt != null && !showDone && t.dueAt < now
    val tick = remember { Animatable(if (showDone) 1f else 0f) }
    LaunchedEffect(showDone) {
        tick.animateTo(
            if (showDone) 1f else 0f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        )
    }
    var showPhoto by remember { mutableStateOf(false) }
    var thumb by remember(t.photo) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(t.photo) {
        val p = t.photo
        if (p != null) thumb = withContext(Dispatchers.IO) { loadThumb(p) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.12f) else HWColors.Card)
            .border(1.dp, if (selected) accent else HWColors.Border, RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = { if (selectionMode) onSelectToggle?.invoke() else onClick() },
                onLongClick = { if (!selectionMode) onLongPress?.invoke() }
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onSelectToggle?.invoke() }
                    .semantics { contentDescription = if (selected) "Deselect task" else "Select task" },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(24.dp)) {
                    val sw = 2.dp.toPx()
                    val r = size.minDimension / 2f - sw / 2f
                    if (selected) {
                        drawCircle(color = accent, radius = size.minDimension / 2f)
                    } else {
                        drawCircle(color = HWColors.Muted, radius = r, style = Stroke(width = sw))
                    }
                }
                Text(
                    text = "\u2713",
                    color = Color(0xFF0A0C12),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.scale(if (selected) 1f else 0f)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onToggle() }
                    .semantics { contentDescription = if (showDone) "Mark not done" else "Mark done" },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(24.dp)) {
                    val sw = 2.dp.toPx()
                    val r = size.minDimension / 2f - sw / 2f
                    if (showDone) {
                        drawCircle(color = accent, radius = size.minDimension / 2f)
                    } else {
                        drawCircle(color = HWColors.Muted, radius = r, style = Stroke(width = sw))
                    }
                }
                Text(
                    text = "\u2713",
                    color = Color(0xFF0A0C12),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.scale(tick.value)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = t.title,
                color = if (showDone) HWColors.Muted else HWColors.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (showDone) TextDecoration.LineThrough else TextDecoration.None
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(subjectColor(t.subject))
                )
                Spacer(Modifier.width(5.dp))
                Text(t.subject, color = HWColors.Muted, fontSize = 12.sp)
                if (t.dueAt != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = dueText(t.dueAt, now),
                        color = if (overdue) HWColors.Red else HWColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = if (overdue) FontWeight.Bold else FontWeight.Normal
                    )
                }
                if (focusMin > 0) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = focusMin.toString() + "m focus",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (t.repeat != "none") {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "\u21bb " + repeatLabel(t.repeat),
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (t.remindMode != "default") {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (t.remindMode == "off") "no reminder" else "reminder set",
                        color = if (t.remindMode == "off") HWColors.Muted else accent,
                        fontSize = 11.sp
                    )
                }
                if (t.priority >= 2) {
                    Spacer(Modifier.width(8.dp))
                    Text("HIGH", color = HWColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                } else if (t.priority <= 0) {
                    Spacer(Modifier.width(8.dp))
                    Text("LOW", color = HWColors.Muted, fontSize = 11.sp)
                }
            }
            if (t.done) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Done " + dayLabel(t.updatedAt, now),
                    color = HWColors.Muted,
                    fontSize = 11.sp
                )
            }
            if (t.note.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = t.note,
                    color = HWColors.Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (t.checklist.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                val doneCount = t.checklist.count { it.done }
                Text(
                    text = doneCount.toString() + " of " + t.checklist.size + " steps done",
                    color = if (doneCount == t.checklist.size) HWColors.Green else accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                val shown = t.checklist.take(4)
                for ((i, c) in shown.withIndex()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = onCheckToggle != null && !selectionMode && !showDone) { onCheckToggle?.invoke(i) }
                            .padding(top = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (c.done) accent else Color.Transparent)
                                .border(1.dp, if (c.done) accent else HWColors.Muted, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (c.done) Text("\u2713", color = Color(0xFF0A0C12), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = c.text,
                            color = if (c.done) HWColors.Muted else HWColors.Text,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (c.done) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
                if (t.checklist.size > 4) {
                    Text(
                        text = "+" + (t.checklist.size - 4) + " more steps",
                        color = HWColors.Muted,
                        fontSize = 11.sp
                    )
                }
            }
        }
        val bmp = thumb
        if (bmp != null) {
            Spacer(Modifier.width(8.dp))
            Image(
                bitmap = bmp,
                contentDescription = "Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showPhoto = true }
            )
        }
    }
    if (showPhoto) {
        Dialog(onDismissRequest = { showPhoto = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE6000000))
                    .clickable { showPhoto = false },
                contentAlignment = Alignment.Center
            ) {
                var big by remember { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(t.photo) {
                    val p = t.photo
                    if (p != null) big = withContext(Dispatchers.IO) { loadThumb(p, 1400) }
                }
                val b2 = big
                if (b2 != null) {
                    Image(
                        bitmap = b2,
                        contentDescription = "Full photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }
        }
    }
}
