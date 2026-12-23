package com.ace.homeworkinbox

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun EggFxLayer(accent: Color) {
    val banner = EggFx.banner
    var shown by remember { mutableStateOf<EggBanner?>(null) }
    LaunchedEffect(banner?.id) {
        val b = banner
        if (b != null) {
            shown = b
            delay(2400)
            if (EggFx.banner?.id == b.id) EggFx.banner = null
        }
    }
    val fx = EggFx.fx
    val dlg = EggFx.dialog
    Box(modifier = Modifier.fillMaxSize()) {
        if (fx != null) {
            key(fx.id) {
                val p = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    p.animateTo(1f, tween(1500, easing = LinearEasing))
                    if (EggFx.fx?.id == fx.id) EggFx.fx = null
                }
                FxContent(fx, p.value, accent)
            }
        }
        Box(
            modifier = Modifier.fillMaxSize().padding(top = 46.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedVisibility(
                visible = banner != null,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(HWColors.Card)
                        .border(1.dp, accent, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        shown?.text ?: "",
                        color = HWColors.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (dlg != null) EggDialogView(dlg, accent) { EggFx.dialog = null }
    }
}

@Composable
private fun FxContent(fx: FxEvent, p: Float, accent: Color) {
    val fade = if (p > 0.82f) ((1f - p) / 0.18f).coerceIn(0f, 1f) else 1f
    Box(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fade }) {
        when (fx.kind) {
            "arise" -> AriseFx(fx, p)
            "levelup" -> LevelUpFx(fx, p, accent)
            "goal" -> GoalFx(fx, p)
            "play" -> RallyFx(fx, p, accent)
            "wish" -> WishFx(fx, p)
            "birthday" -> BirthdayFx(fx, p, accent)
            "confetti" -> ConfettiFx(fx, p, accent)
            "spin" -> SpinFx(fx, p, accent)
            "glitch" -> GlitchFx(fx, p)
            else -> PopFx(fx, p, accent)
        }
    }
}

@Composable
private fun AriseFx(fx: FxEvent, p: Float) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xD90A0714)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val n = 7
            val baseY = size.height * 0.94f
            for (i in 0 until n) {
                val local = ((p * 1.6f) - i * 0.05f).coerceIn(0f, 1f)
                val lane = size.width * (i + 1) / (n + 1f)
                val rise = (1f - local) * 340f + 30f
                val alpha = 0.25f + 0.75f * local
                val bodyW = size.width / 9f
                val bodyH = size.height * 0.30f
                val top = baseY - bodyH - rise
                drawRoundRect(
                    color = Color(0xFF2A1B52).copy(alpha = alpha),
                    topLeft = Offset(lane - bodyW / 2f, top),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(bodyW / 2.5f)
                )
                drawCircle(
                    color = Color(0xFF3A246B).copy(alpha = alpha),
                    radius = bodyW * 0.42f,
                    center = Offset(lane, top - bodyW * 0.30f)
                )
                drawCircle(
                    color = Color(0xFFB388FF).copy(alpha = alpha * 0.95f),
                    radius = 3.5f,
                    center = Offset(lane - bodyW * 0.14f, top - bodyW * 0.34f)
                )
                drawCircle(
                    color = Color(0xFFB388FF).copy(alpha = alpha * 0.95f),
                    radius = 3.5f,
                    center = Offset(lane + bodyW * 0.14f, top - bodyW * 0.34f)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fx.title,
                color = Color(0xFFB388FF),
                fontSize = 54.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif,
                letterSpacing = 8.sp,
                modifier = Modifier.graphicsLayer {
                    val s = 0.75f + 0.25f * p
                    scaleX = s
                    scaleY = s
                }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                fx.sub,
                color = Color(0xFFE8DEFF),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

@Composable
private fun LevelUpFx(fx: FxEvent, p: Float, accent: Color) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xC205131A)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(110.dp)
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, accent.copy(alpha = 0.35f), Color.Transparent)
                    )
                )
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fx.title,
                color = accent,
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif,
                letterSpacing = 3.sp,
                modifier = Modifier.graphicsLayer {
                    val s = 1.35f - 0.35f * p
                    scaleX = s
                    scaleY = s
                }
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(170.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(HWColors.Chip)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(p.coerceIn(0.03f, 1f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                fx.sub,
                color = HWColors.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

@Composable
private fun GoalFx(fx: FxEvent, p: Float) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xC2101F17)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val x = size.width * (0.12f + 0.76f * p)
            val bounce = abs(sin(p * PI * 2.6f)).toFloat()
            val y = size.height * 0.63f - bounce * 130f
            drawCircle(color = Color.White, radius = 15f, center = Offset(x, y))
            drawCircle(color = Color(0xFF1A1A1A), radius = 4.5f, center = Offset(x - 3f, y - 3f))
            drawCircle(color = Color(0xFF1A1A1A), radius = 4.5f, center = Offset(x + 4f, y + 3f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fx.title,
                color = Color(0xFF3DDC97),
                fontSize = 58.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.graphicsLayer {
                    val s = 1f + 0.10f * sin(p * PI * 4).toFloat()
                    scaleX = s
                    scaleY = s
                }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                fx.sub,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

@Composable
private fun RallyFx(fx: FxEvent, p: Float, accent: Color) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xC20A1220)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val x = size.width * (0.10f + 0.80f * p)
            val bounce = abs(sin(p * PI * 3f)).toFloat()
            val y = size.height * 0.60f - bounce * 150f
            drawRoundRect(
                color = accent.copy(alpha = 0.85f),
                topLeft = Offset(size.width * 0.04f, size.height * 0.57f),
                size = Size(16f, 46f),
                cornerRadius = CornerRadius(8f)
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.85f),
                topLeft = Offset(size.width * 0.93f, size.height * 0.57f),
                size = Size(16f, 46f),
                cornerRadius = CornerRadius(8f)
            )
            drawCircle(color = Color.White, radius = 9f, center = Offset(x, y))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fx.title,
                color = accent,
                fontSize = 48.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif
            )
            Spacer(Modifier.height(6.dp))
            Text(
                fx.sub,
                color = HWColors.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

@Composable
private fun WishFx(fx: FxEvent, p: Float) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xD9060818)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (i in 0 until 34) {
                val sx = ((i * 7919) % 997) / 997f * size.width
                val sy = ((i * 104729) % 991) / 991f * size.height * 0.7f
                val tw = 0.35f + 0.65f * abs(sin((p * 5f + i * 0.7f))).toFloat()
                drawCircle(color = Color.White.copy(alpha = tw * 0.8f), radius = 2.5f, center = Offset(sx, sy))
            }
            if (p < 0.65f) {
                val t = p / 0.65f
                val startX = size.width * 0.12f + size.width * 0.55f * t
                val startY = size.height * 0.12f + size.height * 0.32f * t
                drawLine(
                    color = Color(0xFFFFE7A3),
                    start = Offset(startX, startY),
                    end = Offset(startX + 80f, startY + 46f),
                    strokeWidth = 4f
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("11:11", color = Color(0xFFFFE7A3), fontSize = 54.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
            Spacer(Modifier.height(4.dp))
            Text(fx.sub, color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        }
    }
}

@Composable
private fun BirthdayFx(fx: FxEvent, p: Float, accent: Color) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xC2100A18)),
        contentAlignment = Alignment.Center
    ) {
        ConfettiCanvas(p, accent)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fx.title,
                color = Color(0xFFFFD166),
                fontSize = 38.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text("28 AUGUST", color = HWColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
            Spacer(Modifier.height(8.dp))
            Text(fx.sub, color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        }
    }
}

@Composable
private fun ConfettiFx(fx: FxEvent, p: Float, accent: Color) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
        contentAlignment = Alignment.Center
    ) {
        ConfettiCanvas(p, accent)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fx.title,
                color = accent,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif
            )
            Spacer(Modifier.height(6.dp))
            Text(
                fx.sub,
                color = HWColors.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

@Composable
private fun ConfettiCanvas(progress: Float, accent: Color) {
    val colors = listOf(accent, HWColors.Green, HWColors.Amber, HWColors.Red, Color(0xFFFF6B9A), Color(0xFFB388FF), Color(0xFF4FC3F7))
    Canvas(modifier = Modifier.fillMaxSize()) {
        val n = 74
        for (i in 0 until n) {
            val seed = ((i * 9301 + 49297) % 233280) / 233280f
            val seed2 = ((i * 4177 + 12345) % 233280) / 233280f
            val startX = seed * size.width
            val spread = (seed2 - 0.5f) * 170f
            val t = (progress - seed2 * 0.2f).coerceIn(0f, 1f)
            val x = startX + spread * t
            val y = -40f + (size.height + 80f) * t * t + t * 60f
            val w = 10f + seed * 8f
            val h = 5f + seed2 * 6f
            drawRect(
                color = colors[i % colors.size].copy(alpha = (1f - t * 0.3f)),
                topLeft = Offset(x, y),
                size = Size(w, h)
            )
        }
    }
}

@Composable
private fun SpinFx(fx: FxEvent, p: Float, accent: Color) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(accent)
                    .graphicsLayer {
                        rotationZ = 720f * p
                        val s = 0.6f + 0.4f * p
                        scaleX = s
                        scaleY = s
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("\u2713", color = Color(0xFF0A0C12), fontSize = 40.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(12.dp))
            Text(fx.title, color = accent, fontSize = 28.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
            Spacer(Modifier.height(4.dp))
            Text(fx.sub, color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        }
    }
}

@Composable
private fun GlitchFx(fx: FxEvent, p: Float) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB3000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fx.title,
                color = Color(0xFFFF5B6E),
                fontSize = 64.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.graphicsLayer {
                    val s = 0.7f + 0.3f * (p / 0.3f).coerceIn(0f, 1f)
                    scaleX = s
                    scaleY = s
                }
            )
            Spacer(Modifier.height(4.dp))
            Text(fx.sub, color = HWColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        }
    }
}

@Composable
private fun PopFx(fx: FxEvent, p: Float, accent: Color) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x88000000)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = accent.copy(alpha = (1f - p).coerceIn(0f, 1f) * 0.8f),
                radius = 30f + p * 150f,
                center = c,
                style = Stroke(width = 5f)
            )
            for (i in 0 until 10) {
                val ang = i * (2f * PI.toFloat() / 10f)
                val r = 60f + p * 180f
                drawCircle(
                    color = accent.copy(alpha = (1f - p).coerceIn(0f, 1f)),
                    radius = 4f,
                    center = Offset(c.x + kotlin.math.cos(ang) * r, c.y + sin(ang) * r)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                fx.title,
                color = accent,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.graphicsLayer {
                    val s = 0.7f + 0.3f * (p / 0.3f).coerceIn(0f, 1f)
                    scaleX = s
                    scaleY = s
                }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                fx.sub,
                color = HWColors.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

@Composable
private fun EggDialogView(dlg: EggDialog, accent: Color, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .padding(8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(HWColors.Surface)
                .border(1.dp, accent, RoundedCornerShape(20.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(dlg.title, color = accent, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            Spacer(Modifier.height(10.dp))
            Text(dlg.body, color = HWColors.Text, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 22.dp, vertical = 10.dp)
            ) {
                Text("Nice", color = Color(0xFF0A0C12), fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun foundDate(stamp: String): String {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val d = sdf.parse(stamp)
        if (d != null) SimpleDateFormat("d MMM", Locale.getDefault()).format(d) else stamp
    } catch (e: Exception) {
        stamp
    }
}

@Composable
fun EggLogCard(state: AppState, accent: Color) {
    val ctx = state.appContext
    val rev = EggFx.rev
    val now = System.currentTimeMillis()
    val day = dayStamp(now)
    val found = remember(rev) { EggStore.foundMap(ctx) }
    val hint = remember(rev, day) { EggStore.todayHint(ctx, now) }
    val foundCount = found.keys.count { EggCatalog.byId(it) != null }
    val foundEggs = EggCatalog.ALL.filter { found.containsKey(it.id) }
    val hidden = EggCatalog.ALL.filter { !found.containsKey(it.id) }
    Card2 {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Egg log",
                    color = HWColors.Text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { EggHub.tap(ctx, "set_misc", listOf(5 to "set_misc_5")) }
                )
                Text("Misc \u00b7 hidden eggs", color = HWColors.Muted, fontSize = 11.sp)
            }
            Text(
                foundCount.toString() + "/" + EggCatalog.TOTAL,
                color = accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { EggHub.tap(ctx, "egglog_count", listOf(3 to "egglog_count_3")) }
                    .padding(6.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(HWColors.Chip)
                .clickable { EggHub.tap(ctx, "egglog_hint", listOf(5 to "egglog_hint_5")) }
                .padding(10.dp)
        ) {
            Text("Today's hint", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                if (hint == null) "Every egg is found. You are the Egg Monarch." else hint.hint,
                color = HWColors.Text,
                fontSize = 13.sp
            )
        }
        if (foundEggs.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Found", color = HWColors.Muted, fontSize = 11.sp)
            for (e in foundEggs) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { EggHub.tap(ctx, "egglog_found", listOf(10 to "egglog_found_10")) }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "\uD83E\uDD5A " + e.name,
                        color = HWColors.Text,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(foundDate(found[e.id] ?: ""), color = HWColors.Muted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Still hidden: " + hidden.size.toString(), color = HWColors.Muted, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        for (row in hidden.chunked(3)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (ignored in row) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(HWColors.Chip)
                            .border(1.dp, HWColors.Border, RoundedCornerShape(8.dp))
                            .clickable { EggHub.tap(ctx, "egglog_hidden", listOf(7 to "egglog_hidden_7")) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("???", color = HWColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (row.size < 3) {
                    for (i in 0 until (3 - row.size)) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
