package com.zlauncher.ios.ui

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/** iPhone-style status bar: bold time on the left, signal / Wi-Fi / battery on the right. */
@Composable
fun IosStatusBar(height: Dp, modifier: Modifier = Modifier, color: Color = Color.White) {
    val ctx = LocalContext.current
    val now = rememberNow(1000)
    val (level, charging) = rememberBattery()
    val wifi = remember(now / 5000) {
        runCatching {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(false)
    }
    Row(modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Text(
                SimpleDateFormat("H:mm", PtBr).format(Date(now)),
                color = color, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.weight(0.9f))
        Row(Modifier.weight(1f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            SignalBars(color)
            Spacer(Modifier.width(5.dp))
            if (wifi) {
                Icon(Icons.Rounded.Wifi, null, tint = color, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
            }
            BatteryGlyph(level.coerceIn(0, 100), charging, color)
        }
    }
}

@Composable
private fun SignalBars(color: Color) {
    Canvas(Modifier.size(18.dp, 11.dp)) {
        val bw = size.width / 4.6f
        val gap = (size.width - bw * 4) / 3
        for (i in 0 until 4) {
            val h = size.height * (0.4f + 0.2f * i)
            drawRoundRect(
                color, topLeft = Offset(i * (bw + gap), size.height - h), size = Size(bw, h),
                cornerRadius = CornerRadius(bw / 3),
            )
        }
    }
}

@Composable
private fun BatteryGlyph(level: Int, charging: Boolean, color: Color) {
    val fill = when {
        charging -> IOS.Green
        level <= 20 -> IOS.Red
        else -> color
    }
    Canvas(Modifier.size(27.dp, 13.dp)) {
        val body = Size(size.width * 0.9f, size.height)
        val r = CornerRadius(size.height * 0.3f)
        drawRoundRect(color.copy(alpha = 0.4f), size = body, cornerRadius = r, style = Stroke(size.height * 0.09f))
        val inset = size.height * 0.16f
        drawRoundRect(
            fill, topLeft = Offset(inset, inset),
            size = Size((body.width - inset * 2) * level / 100f, body.height - inset * 2),
            cornerRadius = CornerRadius(size.height * 0.18f),
        )
        drawRoundRect(
            color.copy(alpha = 0.4f), topLeft = Offset(body.width + size.width * 0.03f, size.height * 0.33f),
            size = Size(size.width * 0.06f, size.height * 0.34f), cornerRadius = CornerRadius(size.height * 0.1f),
        )
    }
}

enum class DynamicIcon { CALENDAR, CLOCK }

fun dynamicIconFor(pkg: String?): DynamicIcon? = when {
    pkg == null -> null
    pkg.contains("calendar") -> DynamicIcon.CALENDAR
    pkg.contains("deskclock") || pkg.endsWith(".clock") -> DynamicIcon.CLOCK
    else -> null
}

/** Live icons: the calendar shows today's date and the clock shows the time, like on the iPhone. */
@Composable
fun DynamicAppIcon(kind: DynamicIcon, size: Dp, dark: Boolean) {
    val density = LocalDensity.current
    when (kind) {
        DynamicIcon.CALENDAR -> {
            val now = rememberNow(60_000)
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val wd = SimpleDateFormat("EEE", PtBr).format(Date(now)).replace(".", "").uppercase(PtBr).take(3) + "."
            Column(
                Modifier.fillMaxSize().background(if (dark) Color(0xFF1C1C1E) else Color.White),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                with(density) {
                    Spacer(Modifier.height(size * 0.1f))
                    Text(wd, color = IOS.Red, fontSize = (size * 0.15f).toSp(), fontWeight = FontWeight.SemiBold, lineHeight = (size * 0.17f).toSp())
                    Text(
                        cal.get(Calendar.DAY_OF_MONTH).toString(),
                        color = if (dark) Color.White else Color.Black,
                        fontSize = (size * 0.5f).toSp(), fontWeight = FontWeight.Light, lineHeight = (size * 0.55f).toSp(),
                    )
                }
            }
        }
        DynamicIcon.CLOCK -> {
            val now = rememberNow(1000)
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                AnalogClock(
                    Modifier.fillMaxSize().padding(size * 0.07f).clip(androidx.compose.foundation.shape.CircleShape),
                    now, TimeZone.getDefault(), dark = dark, numbers = true,
                )
            }
        }
    }
}
