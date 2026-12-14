package com.zlauncher.ios.centers

import android.app.ActivityOptions
import android.app.AlarmManager
import android.app.KeyguardManager
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import com.zlauncher.ios.ui.IosStatusBar
import com.zlauncher.ios.ui.rememberBattery
import android.app.Notification
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.service.notification.StatusBarNotification
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.BadgeService
import com.zlauncher.ios.ui.PtBr
import com.zlauncher.ios.ui.SquircleShape
import com.zlauncher.ios.ui.noRippleClickable
import com.zlauncher.ios.ui.rememberNow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

private data class CardColors(val bg: Color, val title: Color, val text: Color, val sub: Color)

@Composable
private fun cardColors(): CardColors = if (isSystemInDarkTheme()) {
    CardColors(Color(0xD92C2C2E), Color.White, Color(0xFFE5E5EA), Color(0x99EBEBF5))
} else {
    CardColors(Color(0xD9F5F5F7), Color.Black, Color(0xFF1C1C1E), Color(0x993C3C43))
}

private fun relTime(now: Long, t: Long): String {
    val d = (now - t) / 1000
    return when {
        d < 60 -> "agora"
        d < 3600 -> "há ${d / 60} min"
        d < 86_400 -> SimpleDateFormat("HH:mm", PtBr).format(Date(t))
        else -> SimpleDateFormat("dd/MM", PtBr).format(Date(t))
    }
}

/**
 * Notification Center and iOS-style Lock Screen (same look): date, big clock, round widgets,
 * notifications stacked at the bottom, flashlight & camera buttons.
 */
@Composable
fun NotificationCenter(host: CenterHost, lock: Boolean = false, wallpaper: ImageBitmap? = null) {
    val notes by BadgeService.notifications.collectAsState()
    val connected by BadgeService.connected.collectAsState()
    val now = rememberNow(1000)
    val ctx = LocalContext.current
    val (torch, setTorch) = rememberTorch()
    val groups = remember(notes) { notes.groupBy { it.packageName }.toList() }
    val previews = remember { ctx.getSharedPreferences("layout", 0).getString("previews", "UNLOCKED") ?: "UNLOCKED" }
    val km = remember { ctx.getSystemService(KeyguardManager::class.java) }
    val locked = remember(now / 2000) { lock || km.isKeyguardLocked }
    val hide = previews == "NEVER" || (previews == "UNLOCKED" && locked && km.isDeviceSecure)

    Box(Modifier.fillMaxSize().then(if (lock) Modifier.background(LockWallpaper.DefaultBrush) else Modifier)) {
        if (lock && wallpaper != null) Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (lock) 0.12f else 0.25f)))
        Column(Modifier.fillMaxSize().swipeUpToClose(host.close)) {
            IosStatusBar(host.topInset)
            Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (lock) Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(20.dp).padding(bottom = 2.dp))
                Text(
                    SimpleDateFormat("EEEE, d 'de' MMMM", PtBr).format(Date(now)),
                    color = Color.White.copy(alpha = 0.92f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                )
                Text(
                    SimpleDateFormat("H:mm", PtBr).format(Date(now)),
                    color = Color.White.copy(alpha = 0.94f), fontSize = 100.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-3).sp, lineHeight = 104.sp,
                )
                LockWidgets()
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 16.dp, bottom = host.bottomInset + 110.dp, start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
            ) {
                when {
                    !connected -> item {
                        val c = cardColors()
                        val lite = com.zlauncher.ios.BuildConfig.EDITION == "lite"
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.bg)
                                .noRippleClickable { if (!lite) host.start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                                .padding(16.dp),
                        ) {
                            Text(if (lite) "Disponível na edição Completa" else "Ative o acesso às notificações", color = c.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (lite) "A edição Lite não lê notificações. Instale a edição Completa pelo computador para vê-las aqui."
                                else "Toque aqui e permita o Z Launcher para ver suas notificações nesta tela.",
                                color = c.text, fontSize = 15.sp,
                            )
                        }
                    }
                    groups.isEmpty() -> item {
                        Text(
                            if (lock) "" else "Sem Notificações Antigas", color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp,
                            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> {
                        item {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (lock) "Notificações" else "Central de Notificações",
                                    color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.weight(1f))
                                if (!locked || !km.isDeviceSecure) {
                                    Box(
                                        Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))
                                            .noRippleClickable { BadgeService.dismissAll() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Close, "Limpar tudo", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        items(groups, key = { it.first }) { (pkg, list) ->
                            NotificationGroup(pkg, list, now, host, hide)
                        }
                    }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(start = 46.dp, end = 46.dp, bottom = host.bottomInset + 28.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            QuickRound(Icons.Rounded.FlashlightOn, torch) { setTorch(!torch) }
            Spacer(Modifier.weight(1f))
            QuickRound(Icons.Rounded.PhotoCamera, false) {
                val secure = lock && km.isKeyguardLocked
                host.start(
                    Intent(if (secure) MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                )
            }
        }
        if (lock) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = host.bottomInset.coerceAtLeast(10.dp) + 6.dp)
                    .size(136.dp, 5.dp).clip(CircleShape).background(Color.White),
            )
        }
    }
}

/** Round Lock Screen widgets: battery, next alarm and date. */
@Composable
private fun LockWidgets() {
    val ctx = LocalContext.current
    val (level, charging) = rememberBattery()
    val now = rememberNow(60_000)
    val alarm = remember(now) {
        runCatching { ctx.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime }.getOrNull()
    }
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RoundWidget {
            Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, style = Stroke(5.dp.toPx()))
                drawArc(Color.White, -90f, 360f * level.coerceIn(0, 100) / 100f, false, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
            }
            Text(if (charging) "⚡" else "${level.coerceIn(0, 100)}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        RoundWidget {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Alarm, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(
                    alarm?.let { SimpleDateFormat("HH:mm", PtBr).format(Date(it)) } ?: "--",
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        RoundWidget {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(SimpleDateFormat("MMM", PtBr).format(Date(now)).replace(".", "").uppercase(PtBr), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Text(SimpleDateFormat("d", PtBr).format(Date(now)), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun RoundWidget(content: @Composable () -> Unit) {
    Box(Modifier.size(58.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        content()
    }
}

@Composable
private fun QuickRound(icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape)
            .background(if (active) Color.White else Color.Black.copy(alpha = 0.35f))
            .noRippleClickable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (active) Color.Black else Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun NotificationGroup(pkg: String, list: List<StatusBarNotification>, now: Long, host: CenterHost, hide: Boolean) {
    var expanded by remember(pkg) { mutableStateOf(false) }
    val ctx = LocalContext.current
    val c = cardColors()
    val appName = remember(pkg) {
        runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
    }
    val icon by produceState<ImageBitmap?>(null, pkg) { value = host.repo.iconForPackage(pkg) }

    Column(Modifier.fillMaxWidth()) {
        if (expanded && list.size > 1) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(appName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(
                    "Mostrar menos", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.25f))
                        .noRippleClickable { expanded = false }.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            list.forEach { sbn ->
                SwipeCard(sbn, icon, appName, now, host, c, Modifier.padding(top = 8.dp), hide = hide)
            }
        } else {
            Box(Modifier.fillMaxWidth()) {
                // stacked cards peeking out underneath
                if (list.size > 2) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).padding(horizontal = 22.dp).offset(y = 16.dp)
                            .fillMaxWidth().height(30.dp).clip(RoundedCornerShape(16.dp)).background(c.bg.copy(alpha = 0.5f)),
                    )
                }
                if (list.size > 1) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).padding(horizontal = 11.dp).offset(y = 8.dp)
                            .fillMaxWidth().height(30.dp).clip(RoundedCornerShape(18.dp)).background(c.bg.copy(alpha = 0.75f)),
                    )
                }
                SwipeCard(
                    list.first(), icon, appName, now, host, c, Modifier,
                    onTapOverride = if (list.size > 1) ({ expanded = true }) else null,
                    more = list.size - 1,
                    hide = hide,
                )
            }
            if (list.size > 1) Spacer(Modifier.height(if (list.size > 2) 16.dp else 8.dp))
        }
    }
}

@Composable
private fun SwipeCard(
    sbn: StatusBarNotification,
    icon: ImageBitmap?,
    appName: String,
    now: Long,
    host: CenterHost,
    c: CardColors,
    modifier: Modifier,
    onTapOverride: (() -> Unit)? = null,
    more: Int = 0,
    hide: Boolean = false,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val offset = remember(sbn.key) { Animatable(0f) }
    var gone by remember(sbn.key) { mutableStateOf(false) }
    val ex = sbn.notification.extras
    val title = if (hide) appName else ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: appName
    val text = if (hide) "Notificação" else (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()

    AnimatedVisibility(!gone, exit = shrinkVertically(tween(200)) + fadeOut(tween(150)), modifier = modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .graphicsLayer { alpha = 1f - (abs(offset.value) / (size.width.coerceAtLeast(1f))).coerceIn(0f, 0.8f) }
                .clip(RoundedCornerShape(22.dp))
                .background(c.bg)
                .pointerInput(sbn.key) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (abs(offset.value) > size.width * 0.35f && sbn.isClearable) {
                                    offset.animateTo(if (offset.value > 0) size.width.toFloat() else -size.width.toFloat(), tween(160))
                                    gone = true
                                    BadgeService.dismiss(sbn.key)
                                } else {
                                    offset.animateTo(0f, spring())
                                }
                            }
                        },
                    ) { ch, dx ->
                        ch.consume()
                        scope.launch { offset.snapTo(offset.value + dx) }
                    }
                }
                .noRippleClickable {
                    if (onTapOverride != null) onTapOverride() else openNotification(ctx, sbn, host)
                }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(38.dp).clip(SquircleShape).background(Color.White.copy(alpha = 0.3f))) {
                icon?.let { Image(it, null, Modifier.fillMaxSize()) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = c.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(relTime(now, sbn.postTime), color = c.sub, fontSize = 13.sp)
                }
                if (text.isNotEmpty()) {
                    Text(text, color = c.text, fontSize = 15.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
                }
                if (more > 0) {
                    Text(
                        if (more == 1) "Mais 1 notificação" else "Mais $more notificações",
                        color = c.sub, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

private fun openNotification(ctx: android.content.Context, sbn: StatusBarNotification, host: CenterHost) {
    val pi = sbn.notification.contentIntent
    if (pi == null) {
        ctx.packageManager.getLaunchIntentForPackage(sbn.packageName)?.let { host.start(it) }
        return
    }
    host.close()
    runCatching {
        if (Build.VERSION.SDK_INT >= 34) {
            val opts = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            pi.send(ctx, 0, null, null, null, null, opts.toBundle())
        } else {
            pi.send()
        }
    }
    if ((sbn.notification.flags and Notification.FLAG_AUTO_CANCEL) != 0) BadgeService.dismiss(sbn.key)
}
