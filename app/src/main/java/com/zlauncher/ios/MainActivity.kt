package com.zlauncher.ios

import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.zlauncher.ios.ui.LauncherRoot
import com.zlauncher.ios.ui.LauncherTheme

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_SETTINGS = "open_settings"
    }

    lateinit var state: LauncherState
        private set

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) state.saveLockWallpaper(uri)
    }

    fun pickLockWallpaper() {
        pickPhoto.launch(
            androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    private fun wantsSettings(i: Intent?) =
        i?.getBooleanExtra(EXTRA_SETTINGS, false) == true || i?.component?.className?.endsWith("SettingsAlias") == true

    private val roleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        state.refreshStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        state = LauncherState(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                state.onBack()
            }
        })
        if (wantsSettings(intent)) state.openSettings()
        setContent {
            LauncherTheme {
                LauncherRoot(state)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (wantsSettings(intent)) {
            state.openSettings()
            return
        }
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            val onTop = hasWindowFocus() && (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0
            state.onHomePressed(onTop)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemStatusBar()
    }

    /** The Home Screen draws its own iPhone-style status bar. */
    private fun hideSystemStatusBar() {
        val ctl = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        ctl.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
    }

    override fun onResume() {
        super.onResume()
        hideSystemStatusBar()
        state.refreshStatus()
    }

    override fun onStop() {
        super.onStop()
        state.contextMenu = null
        state.pressedId = null
    }

    override fun onDestroy() {
        state.dispose()
        super.onDestroy()
    }

    fun requestDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                try {
                    roleRequest.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    return
                } catch (_: Exception) {
                }
            }
        }
        state.startSafe(Intent(Settings.ACTION_HOME_SETTINGS))
    }
}
