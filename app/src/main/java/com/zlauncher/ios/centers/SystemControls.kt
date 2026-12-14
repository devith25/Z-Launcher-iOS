package com.zlauncher.ios.centers

import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.zlauncher.ios.BadgeService
import com.zlauncher.ios.data.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Where a center (Control / Notification) is shown: inside the launcher or over any app. */
class CenterHost(
    val topInset: Dp,
    val bottomInset: Dp,
    val repo: AppRepository,
    val close: () -> Unit,
    val start: (Intent) -> Unit,
    /** Runs an AccessibilityService global action (screenshot, power menu...). */
    val global: (Int) -> Boolean,
    val openLauncherSettings: () -> Unit,
)

object Sys {
    private fun am(c: Context) = c.getSystemService(AudioManager::class.java)

    fun wifiOn(c: Context) =
        runCatching { c.applicationContext.getSystemService(WifiManager::class.java)?.isWifiEnabled == true }.getOrDefault(false)

    fun btOn(c: Context) =
        runCatching { c.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false)

    fun airplaneOn(c: Context) = Settings.Global.getInt(c.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1

    fun mobileDataOn(c: Context) =
        runCatching { Settings.Global.getInt(c.contentResolver, "mobile_data", 1) == 1 }.getOrDefault(true) && !airplaneOn(c)

    fun canWrite(c: Context) = Settings.System.canWrite(c)

    fun writeSettingsIntent(c: Context) =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}"))

    fun rotationLocked(c: Context) =
        Settings.System.getInt(c.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0

    fun setRotationLocked(c: Context, locked: Boolean) = runCatching {
        Settings.System.putInt(c.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (locked) 0 else 1)
    }.isSuccess

    fun brightness(c: Context): Float =
        Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f

    fun setBrightness(c: Context, v: Float) {
        runCatching {
            Settings.System.putInt(
                c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (v * 255).roundToInt().coerceIn(1, 255))
        }
    }

    fun volume(c: Context): Float = runCatching {
        val a = am(c)
        a.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }.getOrDefault(0.5f)

    fun setVolume(c: Context, v: Float) {
        runCatching {
            val a = am(c)
            a.setStreamVolume(AudioManager.STREAM_MUSIC, (v * a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt(), 0)
        }
    }

    fun silent(c: Context) = runCatching { am(c).ringerMode != AudioManager.RINGER_MODE_NORMAL }.getOrDefault(false)

    fun setSilent(c: Context, on: Boolean) = runCatching {
        am(c).ringerMode = if (on) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
    }.isSuccess

    fun battery(c: Context): Int =
        runCatching { c.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) }
            .getOrDefault(100)

    fun powerSave(c: Context) = runCatching { c.getSystemService(PowerManager::class.java).isPowerSaveMode }.getOrDefault(false)

    fun wifiPanel(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI) else Intent(Settings.ACTION_WIFI_SETTINGS)

    fun internetPanel(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        else Intent(Settings.ACTION_WIRELESS_SETTINGS)

    fun calculator(): Intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
}

@Composable
fun rememberTorch(): Pair<Boolean, (Boolean) -> Unit> {
    val ctx = LocalContext.current
    val cm = remember { ctx.getSystemService(CameraManager::class.java) }
    val id = remember {
        runCatching {
            cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
    }
    var on by remember { mutableStateOf(false) }
    DisposableEffect(id) {
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == id) on = enabled
            }
        }
        runCatching { cm.registerTorchCallback(cb, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { cm.unregisterTorchCallback(cb) } }
    }
    return on to { v: Boolean -> if (id != null) runCatching { cm.setTorchMode(id, v) } }
}

data class MediaInfo(
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val playing: Boolean,
    val controller: MediaController,
)

private var lastArtKey: String? = null
private var lastArt: ImageBitmap? = null

private fun readMedia(ctx: Context): MediaInfo? = try {
    val msm = ctx.getSystemService(MediaSessionManager::class.java)
    val list = msm.getActiveSessions(ComponentName(ctx, BadgeService::class.java))
    val c = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        ?: list.firstOrNull { it.metadata != null }
    val md = c?.metadata
    val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
    if (c == null || title == null) null else {
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        val key = c.packageName + title
        if (key != lastArtKey) {
            lastArtKey = key
            lastArt = (md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART))
                ?.let { Bitmap.createScaledBitmap(it, 160, 160, true).asImageBitmap() }
        }
        MediaInfo(title, artist, lastArt, c.playbackState?.state == PlaybackState.STATE_PLAYING, c)
    }
} catch (e: Exception) {
    null
}

@Composable
fun rememberMedia(): MediaInfo? {
    val ctx = LocalContext.current
    val info by produceState<MediaInfo?>(null) {
        while (true) {
            value = withContext(Dispatchers.IO) { readMedia(ctx) }
            delay(1000)
        }
    }
    return info
}
