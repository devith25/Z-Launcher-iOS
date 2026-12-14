package com.zlauncher.ios.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Paint
import android.graphics.Typeface
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.model.WidgetKind
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

val PtBr: Locale = Locale("pt", "BR")
val WidgetShape = RoundedCornerShape(22.dp)

@Composable
fun rememberNow(periodMs: Long = 1000L): Long {
    val now by produceState(System.currentTimeMillis(), periodMs) {
        while (true) {
            value = System.currentTimeMillis()
            delay(periodMs - value % periodMs)
        }
    }
    return now
}

@Composable
fun rememberBattery(): Pair<Int, Boolean> {
    val ctx = LocalContext.current
    var level by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                level = if (l < 0) -1 else l * 100 / sc
                val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        val sticky = ContextCompat.registerReceiver(
            ctx, r, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        sticky?.let { r.onReceive(ctx, it) }
        onDispose { runCatching { ctx.unregisterReceiver(r) } }
    }
    return level to charging
}

@Composable
fun WidgetView(state: LauncherState?, kind: WidgetKind, modifier: Modifier = Modifier) {
    Box(modifier.clip(WidgetShape)) {
        when (kind) {
            WidgetKind.CLOCK_SMALL -> ClockSmall()
            WidgetKind.CALENDAR_SMALL -> CalendarSmall()
            WidgetKind.BATTERY_SMALL -> BatterySmall()
            WidgetKind.CLOCK_MEDIUM -> WorldClockMedium()
            WidgetKind.CALENDAR_MEDIUM -> CalendarMedium()
        }
    }
}

// ------------------------------------------------------------------ Clock

private fun polar(deg: Float, len: Float): Offset {
    val rad = Math.toRadians(deg.toDouble())
    return Offset((sin(rad) * len).toFloat(), (-cos(rad) * len).toFloat())
}

@Composable
fun AnalogClock(modifier: Modifier, timeMillis: Long, zone: TimeZone, dark: Boolean, numbers: Boolean = true) {
    val cal = Calendar.getInstance(zone).apply { timeInMillis = timeMillis }
    val h = cal.get(Calendar.HOUR)
    val m = cal.get(Calendar.MINUTE)
    val s = cal.get(Calendar.SECOND)
    val face = if (dark) Color(0xFF1C1C1E) else Color.White
    val ink = if (dark) Color.White else Color.Black
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = center
        drawCircle(face, r, c)
        for (i in 0 until 60) {
            val major = i % 5 == 0
            val a = i * 6f
            drawLine(
                color = if (major) ink else ink.copy(alpha = 0.35f),
                start = c + polar(a, if (major) r * 0.86f else r * 0.9f),
                end = c + polar(a, r * 0.95f),
                strokeWidth = if (major) r * 0.025f else r * 0.012f,
            )
        }
        if (numbers) {
            drawIntoCanvas { canvas ->
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink.toArgb()
                    textSize = r * 0.2f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                for (n in 1..12) {
                    val pos = c + polar(n * 30f, r * 0.7f)
                    canvas.nativeCanvas.drawText(n.toString(), pos.x, pos.y + p.textSize * 0.36f, p)
                }
            }
        }
        val hourA = (h + m / 60f) * 30f
        val minA = (m + s / 60f) * 6f
        val secA = s * 6f
        drawLine(ink, c, c + polar(hourA, r * 0.5f), strokeWidth = r * 0.07f, cap = StrokeCap.Round)
        drawLine(ink, c, c + polar(minA, r * 0.78f), strokeWidth = r * 0.05f, cap = StrokeCap.Round)
        drawLine(IOS.Orange, c - polar(secA, r * 0.15f), c + polar(secA, r * 0.86f), strokeWidth = r * 0.018f, cap = StrokeCap.Round)
        drawCircle(ink, r * 0.055f, c)
        drawCircle(IOS.Orange, r * 0.035f, c)
        drawCircle(face, r * 0.015f, c)
    }
}

@Composable
private fun ClockSmall() {
    val pal = palette()
    val now = rememberNow()
    Box(
        Modifier.fillMaxSize().background(if (pal.dark) Color(0xFF1C1C1E) else Color.White).padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnalogClock(Modifier.fillMaxSize(), now, TimeZone.getDefault(), pal.dark)
    }
}

private data class City(val name: String, val zone: String)

private val Cities = listOf(
    City("São Paulo", "America/Sao_Paulo"),
    City("Lisboa", "Europe/Lisbon"),
    City("Nova York", "America/New_York"),
    City("Tóquio", "Asia/Tokyo"),
)

@Composable
private fun WorldClockMedium() {
    val now = rememberNow()
    val local = TimeZone.getDefault()
    Row(
        Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Cities.forEach { city ->
            val tz = TimeZone.getTimeZone(city.zone)
            val hour = Calendar.getInstance(tz).apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
            val diff = (tz.getOffset(now) - local.getOffset(now)) / 3_600_000
            val dayLocal = Calendar.getInstance(local).apply { timeInMillis = now }
            val dayThere = Calendar.getInstance(tz).apply { timeInMillis = now }
            val dayDiff = dayThere.get(Calendar.DAY_OF_YEAR) - dayLocal.get(Calendar.DAY_OF_YEAR)
            val dayText = when {
                dayDiff == 0 -> "Hoje"
                dayDiff == 1 || dayDiff < -300 -> "Amanhã"
                else -> "Ontem"
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                AnalogClock(
                    Modifier.fillMaxWidth(0.86f).aspectRatio(1f), now, tz,
                    dark = hour < 6 || hour >= 18, numbers = false,
                )
                Spacer(Modifier.height(6.dp))
                Text(city.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "$dayText\n${if (diff >= 0) "+" else ""}${diff}H",
                    color = Color(0x99EBEBF5), fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 12.sp,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ Calendar

private fun weekdayName(date: Date): String =
    SimpleDateFormat("EEEE", PtBr).format(date).substringBefore('-').uppercase(PtBr)

@Composable
private fun CalendarSmall() {
    val pal = palette()
    val now = rememberNow(60_000)
    val date = Date(now)
    Column(
        Modifier.fillMaxSize().background(if (pal.dark) Color(0xFF1C1C1E) else Color.White).padding(14.dp),
    ) {
        Text(weekdayName(date), color = IOS.Red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(
            Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.DAY_OF_MONTH).toString(),
            color = pal.text, fontSize = 44.sp, fontWeight = FontWeight.Light, lineHeight = 46.sp,
        )
        Spacer(Modifier.weight(1f))
        Text("Nenhum evento hoje", color = pal.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2)
    }
}

@Composable
private fun CalendarMedium() {
    val pal = palette()
    val now = rememberNow(60_000)
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val month = SimpleDateFormat("MMMM", PtBr).format(Date(now)).uppercase(PtBr)
    val first = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val lead = first.get(Calendar.DAY_OF_WEEK) - 1
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    Row(Modifier.fillMaxSize().background(if (pal.dark) Color(0xFF1C1C1E) else Color.White).padding(14.dp)) {
        Column(Modifier.weight(0.42f).fillMaxHeight()) {
            Text(weekdayName(Date(now)), color = IOS.Red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(today.toString(), color = pal.text, fontSize = 44.sp, fontWeight = FontWeight.Light, lineHeight = 46.sp)
            Spacer(Modifier.weight(1f))
            Text("Nenhum evento hoje", color = pal.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Column(Modifier.weight(0.58f).fillMaxHeight()) {
            Text(month, color = IOS.Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            val headers = listOf("D", "S", "T", "Q", "Q", "S", "S")
            Row(Modifier.fillMaxWidth()) {
                headers.forEach {
                    Text(it, Modifier.weight(1f), color = pal.secondaryText, fontSize = 9.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                }
            }
            val cells = lead + days
            val weeks = (cells + 6) / 7
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
                for (w in 0 until weeks) {
                    Row(Modifier.fillMaxWidth()) {
                        for (d in 0 until 7) {
                            val n = w * 7 + d - lead + 1
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (n in 1..days) {
                                    val isToday = n == today
                                    Box(
                                        Modifier.size(15.dp).clip(CircleShape)
                                            .background(if (isToday) IOS.Red else Color.Transparent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            n.toString(), fontSize = 9.sp, lineHeight = 9.sp,
                                            color = if (isToday) Color.White else pal.text,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Battery

@Composable
private fun BatterySmall() {
    val pal = palette()
    val (level, charging) = rememberBattery()
    val pct = level.coerceIn(0, 100)
    val ring = when {
        charging -> IOS.Green
        pct <= 20 -> IOS.Red
        else -> IOS.Green
    }
    Column(
        Modifier.fillMaxSize().background(if (pal.dark) Color(0xFF1C1C1E) else Color.White).padding(14.dp),
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val d = minOf(maxWidth, maxHeight)
            Canvas(Modifier.size(d)) {
                val stroke = size.minDimension * 0.11f
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = if (pal.dark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA),
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke),
                )
                drawArc(
                    color = ring, startAngle = -90f, sweepAngle = 360f * pct / 100f, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
                // phone glyph
                val pw = size.width * 0.2f
                val ph = size.height * 0.36f
                val tl = Offset(center.x - pw / 2, center.y - ph / 2)
                drawRoundRect(
                    color = if (pal.dark) Color.White else Color.Black,
                    topLeft = tl, size = Size(pw, ph), cornerRadius = CornerRadius(pw * 0.25f),
                    style = Stroke(size.width * 0.025f),
                )
                drawLine(
                    color = if (pal.dark) Color.White else Color.Black,
                    start = Offset(center.x - pw * 0.15f, tl.y + ph * 0.1f),
                    end = Offset(center.x + pw * 0.15f, tl.y + ph * 0.1f),
                    strokeWidth = size.width * 0.02f, cap = StrokeCap.Round,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (level < 0) "--" else "$pct%",
                color = pal.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
            )
            if (charging) {
                Spacer(Modifier.width(4.dp))
                Text("⚡", color = IOS.Green, fontSize = 16.sp)
            }
        }
    }
}
