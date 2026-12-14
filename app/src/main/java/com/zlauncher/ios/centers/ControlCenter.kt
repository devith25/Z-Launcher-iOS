package com.zlauncher.ios.centers

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.BadgeService
import com.zlauncher.ios.ui.IOS
import com.zlauncher.ios.ui.noRippleClickable
import com.zlauncher.ios.ui.rememberNow

private val Glass = Color.Black.copy(alpha = 0.26f)
private val Indigo = Color(0xFF5E5CE6)

fun Modifier.swipeUpToClose(onClose: () -> Unit): Modifier = composed {
    val close by rememberUpdatedState(onClose)
    val density = LocalDensity.current
    val threshold = with(density) { 70.dp.toPx() }
    val conn = remember {
        object : NestedScrollConnection {
            var acc = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f) {
                    acc += -available.y
                    if (acc > threshold) {
                        acc = 0f
                        close()
                    }
                } else if (available.y > 0f) {
                    acc = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                acc = 0f
                return Velocity.Zero
            }
        }
    }
    this.nestedScroll(conn).pointerInput(Unit) {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { if (total < -threshold) close() },
        ) { _, dy -> total += dy }
    }
}

/** Control Center in the iOS 18 layout: modules on a 4-column grid over the blurred screen. */
@Composable
fun ControlCenter(host: CenterHost) {
    val ctx = LocalContext.current
    val tick = rememberNow(1000)
    val cfg = LocalConfiguration.current
    val margin = 30.dp
    val gap = 16.dp
    val u = (cfg.screenWidthDp.dp - margin * 2 - gap * 3) / 4
    val big = u * 2 + gap

    val wifi = remember(tick) { Sys.wifiOn(ctx) }
    val bt = remember(tick) { Sys.btOn(ctx) }
    val airplane = remember(tick) { Sys.airplaneOn(ctx) }
    val data = remember(tick) { Sys.mobileDataOn(ctx) }
    val battery = remember(tick) { Sys.battery(ctx) }
    val saver = remember(tick) { Sys.powerSave(ctx) }
    val (torch, setTorch) = rememberTorch()
    val media = rememberMedia()
    val dnd by BadgeService.dnd.collectAsState()
    var rot by remember { mutableStateOf(Sys.rotationLocked(ctx)) }
    var silent by remember { mutableStateOf(Sys.silent(ctx)) }
    val needWrite = {
        Toast.makeText(ctx, "Permita \"Modificar ajustes do sistema\" para o Z Launcher", Toast.LENGTH_LONG).show()
        host.start(Sys.writeSettingsIntent(ctx))
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f))
            .noRippleClickable(host.close)
            .swipeUpToClose(host.close),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = host.topInset, bottom = host.bottomInset + 20.dp)
                .padding(horizontal = margin),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Add, "Editar", tint = Color.White,
                    modifier = Modifier.size(26.dp).noRippleClickable { host.openLauncherSettings() },
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Rounded.PowerSettingsNew, "Desligar", tint = Color.White,
                    modifier = Modifier.size(24.dp).noRippleClickable {
                        if (!host.global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)) {
                            Toast.makeText(ctx, "Ative a Central nos Ajustes da launcher", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SignalCellularAlt, null, tint = Color.White, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                if (wifi) Icon(Icons.Rounded.Wifi, null, tint = Color.White, modifier = Modifier.size(17.dp))
                Spacer(Modifier.weight(1f))
                Text("$battery%", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Rounded.BatteryFull, null,
                    tint = if (saver) IOS.Yellow else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(16.dp))

            // Connectivity + Now Playing
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                ConnectivityModule(big, airplane, data, wifi, bt, host)
                MediaModule(big, media)
            }
            Spacer(Modifier.height(gap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        CircleControl(u, Icons.Rounded.ScreenLockRotation, rot, activeTint = IOS.Red) {
                            if (!Sys.canWrite(ctx)) needWrite() else if (Sys.setRotationLocked(ctx, !rot)) rot = !rot
                        }
                        CircleControl(u, Icons.Rounded.Alarm, false) { host.start(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
                    }
                    PillControl(big, u, Icons.Rounded.DarkMode, if (dnd) "Não Perturbe" else "Foco  ⌃", dnd, Indigo) {
                        if (!BadgeService.setDnd(!dnd)) host.start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                }
                VerticalSlider(u, big, Sys.brightness(ctx), Icons.Rounded.LightMode, Color(0xFFFFB800)) { v ->
                    if (!Sys.canWrite(ctx)) {
                        needWrite()
                        false
                    } else {
                        Sys.setBrightness(ctx, v)
                        true
                    }
                }
                VerticalSlider(u, big, Sys.volume(ctx), Icons.AutoMirrored.Rounded.VolumeUp, IOS.Blue) { v ->
                    Sys.setVolume(ctx, v)
                    true
                }
            }
            Spacer(Modifier.height(gap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                CircleControl(u, Icons.Rounded.FlashlightOn, torch, activeTint = Color(0xFF1C1C1E)) { setTorch(!torch) }
                CircleControl(u, Icons.Rounded.Timer, false) { host.start(Intent(AlarmClock.ACTION_SHOW_TIMERS)) }
                CircleControl(u, Icons.Rounded.Calculate, false) { host.start(Sys.calculator()) }
                CircleControl(u, Icons.Rounded.PhotoCamera, false) { host.start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
            }
            Spacer(Modifier.height(gap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                CircleControl(u, Icons.Rounded.Screenshot, false) {
                    if (!host.global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)) {
                        Toast.makeText(ctx, "Ative a Central nos Ajustes da launcher", Toast.LENGTH_SHORT).show()
                    }
                }
                CircleControl(u, Icons.Rounded.QrCodeScanner, false) { host.start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
                CircleControl(u, Icons.Rounded.Cast, false) { host.start(Intent(Settings.ACTION_CAST_SETTINGS)) }
                CircleControl(u, Icons.Rounded.BatterySaver, saver, activeTint = Color(0xFFE5A800)) {
                    host.start(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
                }
            }
            Spacer(Modifier.height(gap))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                PillControl(
                    big, u, if (silent) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
                    if (silent) "Silencioso" else "Toque", silent, IOS.Red,
                ) {
                    if (Sys.setSilent(ctx, !silent)) silent = !silent
                }
                PillControl(big, u, Icons.Rounded.Settings, "Ajustes", false, IOS.Gray) {
                    host.start(Intent(Settings.ACTION_SETTINGS))
                }
            }
        }
        // Page indicators on the right edge (iOS 18)
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 7.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(15.dp))
            Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(15.dp))
            Icon(Icons.Rounded.Home, null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(15.dp))
            Icon(Icons.Rounded.CellTower, null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun ConnectivityModule(size: Dp, airplane: Boolean, data: Boolean, wifi: Boolean, bt: Boolean, host: CenterHost) {
    val p = size * 0.1f
    val c = (size - p * 3) / 2
    Column(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.2f)).background(Glass).noRippleClickable { }.padding(p),
        verticalArrangement = Arrangement.spacedBy(p),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(p)) {
            CircleControl(c, Icons.Rounded.AirplanemodeActive, airplane, activeBg = IOS.Orange, activeTint = Color.White) {
                host.start(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
            }
            CircleControl(c, Icons.Rounded.SignalCellularAlt, data, activeBg = IOS.Green, activeTint = Color.White) {
                host.start(Sys.internetPanel())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(p)) {
            CircleControl(c, Icons.Rounded.Wifi, wifi, activeBg = IOS.Blue, activeTint = Color.White) { host.start(Sys.wifiPanel()) }
            CircleControl(c, Icons.Rounded.Bluetooth, bt, activeBg = IOS.Blue, activeTint = Color.White) {
                host.start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
        }
    }
}

@Composable
private fun MediaModule(size: Dp, media: MediaInfo?) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.2f)).background(Glass).noRippleClickable { }.padding(14.dp),
    ) {
        if (media == null) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(8.dp))
                Text("Não Reproduzindo", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.2f))) {
                        media.art?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.Cast, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(media.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(media.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                val tc = media.controller.transportControls
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FastRewind, "Anterior", tint = Color.White, modifier = Modifier.size(30.dp).noRippleClickable { tc.skipToPrevious() })
                    Icon(
                        if (media.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproduzir", tint = Color.White,
                        modifier = Modifier.size(36.dp).noRippleClickable { if (media.playing) tc.pause() else tc.play() },
                    )
                    Icon(Icons.Rounded.FastForward, "Próxima", tint = Color.White, modifier = Modifier.size(30.dp).noRippleClickable { tc.skipToNext() })
                }
            }
        }
    }
}

@Composable
fun CircleControl(
    size: Dp,
    icon: ImageVector,
    active: Boolean,
    activeBg: Color = Color.White,
    activeTint: Color = Color.Black,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(size).clip(CircleShape).background(if (active) activeBg else Glass).noRippleClickable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (active) activeTint else Color.White, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
private fun PillControl(w: Dp, h: Dp, icon: ImageVector, label: String, active: Boolean, activeColor: Color, onClick: () -> Unit) {
    Row(
        Modifier.size(w, h).clip(RoundedCornerShape(h / 2)).background(if (active) Color.White else Glass)
            .noRippleClickable(onClick).padding(start = h * 0.14f, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(h * 0.72f).clip(CircleShape).background(if (active) activeColor else Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(h * 0.36f))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            label, color = if (active) Color.Black else Color.White, fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Tall iOS slider (brightness / volume): white fill rises from the bottom. */
@Composable
private fun VerticalSlider(w: Dp, h: Dp, initial: Float, icon: ImageVector, iconColor: Color, onChange: (Float) -> Boolean) {
    var v by remember { mutableFloatStateOf(initial.coerceIn(0f, 1f)) }
    LaunchedEffect(initial) { v = initial.coerceIn(0f, 1f) }
    val change by rememberUpdatedState(onChange)
    Box(
        Modifier
            .size(w, h)
            .clip(RoundedCornerShape(w * 0.42f))
            .background(Glass)
            .pointerInput(Unit) {
                var allowed = true
                detectVerticalDragGestures(onDragStart = { allowed = true }) { ch, dy ->
                    ch.consume()
                    if (!allowed) return@detectVerticalDragGestures
                    val nv = (v - dy / size.height).coerceIn(0f, 1f)
                    if (change(nv)) v = nv else allowed = false
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    val nv = (1f - off.y / size.height).coerceIn(0f, 1f)
                    if (change(nv)) v = nv
                }
            },
    ) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(v).background(Color.White))
        Icon(
            icon, null,
            tint = if (v > 0.16f) iconColor else Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).size(26.dp),
        )
    }
}
