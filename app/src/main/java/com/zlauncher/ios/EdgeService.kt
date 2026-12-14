package com.zlauncher.ios

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.zlauncher.ios.centers.CenterHost
import com.zlauncher.ios.centers.ControlCenter
import com.zlauncher.ios.centers.NotificationCenter
import com.zlauncher.ios.data.AppRepository
import com.zlauncher.ios.ui.LauncherTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class CenterMode { NOTIFICATIONS, CONTROL }

/** Lifecycle for Compose views living in a service window. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val ssrc = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = ssrc.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    fun start() {
        ssrc.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }

    fun attach(v: View) {
        v.setViewTreeLifecycleOwner(this)
        v.setViewTreeSavedStateRegistryOwner(this)
        v.setViewTreeViewModelStoreOwner(this)
    }
}

/**
 * Swipe down from the top-left = Notification Center, top-right = Control Center, over any app,
 * like on the iPhone. Uses accessibility overlays (the user enables it once in Settings).
 */
class EdgeService : AccessibilityService() {
    companion object {
        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running

        @Volatile
        var instance: EdgeService? = null
            private set
    }

    private lateinit var wm: WindowManager
    private lateinit var repo: AppRepository
    private val main = Handler(Looper.getMainLooper())
    private var strip: View? = null
    private var panel: View? = null
    private var owner: OverlayOwner? = null
    private var openedAt = 0L
    private var mode by mutableStateOf(CenterMode.NOTIFICATIONS)
    private var visible by mutableStateOf(false)

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            closePanel(immediate = true)
            // Prepare the iOS Lock Screen while the screen is off so it's there instantly on wake.
            if (getSharedPreferences("layout", MODE_PRIVATE).getBoolean("ios_lock", false)) showLock()
        }
    }

    private val screenOn = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            lockShownAt = SystemClock.uptimeMillis()
        }
    }

    // ---------------------------------------------------------------- iOS Lock Screen

    private var lockView: View? = null
    private var lockOwner: OverlayOwner? = null
    private var lockVisible by mutableStateOf(false)
    private var lockShownAt = 0L
    private val callPackages = listOf("dialer", "incallui", "telecom", "deskclock", "clock", "phone")

    fun showLock() {
        if (lockView != null) return
        lockShownAt = SystemClock.uptimeMillis()
        val o = OverlayOwner().also { it.start() }
        val density = resources.displayMetrics.density
        val top = (dimen("status_bar_height", 28) / density).dp
        val bottom = (dimen("navigation_bar_height", 24) / density).dp
        val wallpaper = com.zlauncher.ios.centers.LockWallpaper.load(this)
        val host = CenterHost(
            topInset = top,
            bottomInset = bottom,
            repo = repo,
            close = { hideLock() },
            start = { i ->
                hideLock(immediate = true)
                runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            },
            global = { a -> hideLock(immediate = true); main.postDelayed({ performGlobalAction(a) }, 400); true },
            openLauncherSettings = { hideLock(immediate = true) },
        )
        val root = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean =
                if (event.keyCode == KeyEvent.KEYCODE_BACK) true else super.dispatchKeyEvent(event)
        }
        lockVisible = true
        val cv = ComposeView(this).apply {
            setContent {
                LauncherTheme {
                    AnimatedVisibility(
                        lockVisible,
                        enter = fadeIn(tween(1)),
                        exit = fadeOut(tween(220)) + slideOutVertically(tween(280)) { -it },
                    ) {
                        NotificationCenter(host, lock = true, wallpaper = wallpaper)
                    }
                }
            }
        }
        root.addView(cv)
        o.attach(root)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching { wm.addView(root, lp) }
            .onSuccess { lockView = root; lockOwner = o }
            .onFailure { o.stop() }
    }

    fun hideLock(immediate: Boolean = false) {
        val v = lockView ?: return
        lockVisible = false
        val remove = {
            if (lockView === v) {
                runCatching { wm.removeView(v) }
                lockOwner?.stop()
                lockOwner = null
                lockView = null
            }
        }
        if (immediate) remove() else main.postDelayed(remove, 300)
    }

    override fun onServiceConnected() {
        instance = this
        _running.value = true
        wm = getSystemService(WindowManager::class.java)
        repo = AppRepository(this)
        addStrip()
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        registerReceiver(screenOn, IntentFilter(Intent.ACTION_SCREEN_ON))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Incoming calls, alarms or any app opening must never be hidden behind the Lock Screen.
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && lockView != null) {
            val pkg = event.packageName?.toString().orEmpty()
            val urgent = callPackages.any { pkg.contains(it) }
            val other = pkg != packageName && pkg != "com.android.systemui" && pkg.isNotEmpty()
            if (urgent || (other && SystemClock.uptimeMillis() - lockShownAt > 2500)) hideLock(immediate = true)
        }
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && panel != null &&
            SystemClock.uptimeMillis() - openedAt > 900 && event.packageName != packageName
        ) {
            closePanel(immediate = true)
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        if (instance == null) return
        runCatching { unregisterReceiver(screenOff) }
        runCatching { unregisterReceiver(screenOn) }
        closePanel(immediate = true)
        hideLock(immediate = true)
        strip?.let { runCatching { wm.removeView(it) } }
        strip = null
        instance = null
        _running.value = false
    }

    private fun dimen(name: String, fallbackDp: Int): Int {
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (fallbackDp * resources.displayMetrics.density).toInt()
    }

    /** Hides the edge while the launcher is in jiggle mode (its buttons sit up there). */
    fun setStripVisible(show: Boolean) {
        strip?.visibility = if (show) View.VISIBLE else View.GONE
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addStrip() {
        val v = View(this)
        val density = resources.displayMetrics.density
        var sx = 0f
        var sy = 0f
        var fired = false
        v.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = ev.rawX
                    sy = ev.rawY
                    fired = false
                }
                MotionEvent.ACTION_MOVE -> if (!fired && ev.rawY - sy > 18 * density) {
                    fired = true
                    val w = resources.displayMetrics.widthPixels
                    openPanel(if (sx > w * 0.5f) CenterMode.CONTROL else CenterMode.NOTIFICATIONS)
                }
            }
            true
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            dimen("status_bar_height", 28) + (14 * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching { wm.addView(v, lp) }.onSuccess { strip = v }
    }

    fun openPanel(m: CenterMode) {
        mode = m
        if (panel != null) return
        openedAt = SystemClock.uptimeMillis()
        val o = OverlayOwner().also { it.start() }
        owner = o
        val density = resources.displayMetrics.density
        val top = (dimen("status_bar_height", 28) / density).dp
        val bottom = (dimen("navigation_bar_height", 24) / density).dp
        val host = CenterHost(
            topInset = top,
            bottomInset = bottom,
            repo = repo,
            close = { closePanel() },
            start = { i ->
                closePanel(immediate = true)
                runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { Toast.makeText(this, "Nenhum app disponível", Toast.LENGTH_SHORT).show() }
            },
            global = { action ->
                closePanel(immediate = true)
                main.postDelayed({ performGlobalAction(action) }, 450)
                true
            },
            openLauncherSettings = {
                closePanel(immediate = true)
                startActivity(
                    Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_SETTINGS, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        )
        val root = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) closePanel()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        val cv = ComposeView(this).apply {
            setContent {
                LauncherTheme {
                    LaunchedEffect(Unit) { visible = true }
                    AnimatedVisibility(
                        visible,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(280)) { -it / 3 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 3 },
                    ) {
                        when (mode) {
                            CenterMode.CONTROL -> ControlCenter(host)
                            CenterMode.NOTIFICATIONS -> NotificationCenter(host)
                        }
                    }
                }
            }
        }
        root.addView(cv)
        o.attach(root)
        var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blurBehindRadius = 90
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching { wm.addView(root, lp) }
            .onSuccess { panel = root; root.requestFocus() }
            .onFailure { o.stop(); owner = null }
    }

    fun closePanel(immediate: Boolean = false) {
        val p = panel ?: return
        visible = false
        val remove = {
            if (panel === p) {
                runCatching { wm.removeView(p) }
                owner?.stop()
                owner = null
                panel = null
            }
        }
        if (immediate) remove() else main.postDelayed(remove, 230)
    }
}
