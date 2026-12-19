package com.ace.homeworkinbox

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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

@Composable
fun TaskCard(t: Task, accent: Color, now: Long, onClick: () -> Unit, onToggle: () -> Unit) {
    val overdue = t.dueAt != null && !t.done && t.dueAt < now
    val tick = remember { Animatable(if (t.done) 1f else 0f) }
    LaunchedEffect(t.done) {
        tick.animateTo(
            if (t.done) 1f else 0f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        )
    }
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
            .background(HWColors.Card)
            .border(1.dp, HWColors.Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable { onToggle() }
                .semantics { contentDescription = if (t.done) "Mark not done" else "Mark done" },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(24.dp)) {
                val sw = 2.dp.toPx()
                val r = size.minDimension / 2f - sw / 2f
                if (t.done) {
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
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = t.title,
                color = if (t.done) HWColors.Muted else HWColors.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None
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
                if (t.priority >= 2) {
                    Spacer(Modifier.width(8.dp))
                    Text("HIGH", color = HWColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                } else if (t.priority <= 0) {
                    Spacer(Modifier.width(8.dp))
                    Text("LOW", color = HWColors.Muted, fontSize = 11.sp)
                }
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
            )
        }
    }
}
