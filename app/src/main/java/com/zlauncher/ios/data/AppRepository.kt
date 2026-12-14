package com.zlauncher.ios.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Telephony
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.zlauncher.ios.model.AppCategory
import com.zlauncher.ios.model.AppInfo
import com.zlauncher.ios.model.IconStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class AppRepository(private val ctx: Context) {
    val launcherApps: LauncherApps = ctx.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = ctx.getSystemService(UserManager::class.java)
    private val pm: PackageManager = ctx.packageManager
    private val icons = ConcurrentHashMap<String, ImageBitmap>()
    private val density = ctx.resources.displayMetrics.densityDpi
    val ownPackage: String = ctx.packageName

    fun loadApps(): List<AppInfo> {
        val result = ArrayList<AppInfo>()
        val me = Process.myUserHandle()
        for (user in userManager.userProfiles) {
            val serial = userManager.getSerialNumberForUser(user)
            val list = try {
                launcherApps.getActivityList(null, user)
            } catch (e: Exception) {
                emptyList()
            }
            for (a in list) {
                val ai = a.applicationInfo
                if (ai.packageName == ctx.packageName && !a.componentName.className.endsWith("SettingsAlias")) continue
                val label = a.label?.toString()?.trim().orEmpty().ifEmpty { ai.packageName }
                val key = "${ai.packageName}/${a.componentName.className}" + if (user == me) "" else "#$serial"
                result += AppInfo(
                    key = key,
                    packageName = ai.packageName,
                    className = a.componentName.className,
                    label = label,
                    user = user,
                    category = categorize(ai, label),
                    installTime = a.firstInstallTime,
                    isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0,
                )
            }
        }
        return result.sortedBy { it.label.lowercase() }
    }

    private fun categorize(ai: ApplicationInfo, label: String): AppCategory {
        val p = ai.packageName.lowercase()
        val l = label.lowercase()
        fun has(vararg k: String) = k.any { p.contains(it) || l.contains(it) }
        return when {
            has("whatsapp", "telegram", "instagram", "facebook", "messenger", "twitter", "tiktok", "musically",
                "snapchat", "discord", "threads", "linkedin", "reddit", "pinterest", "kwai", "signal", "zhiliaoapp",
                "tinder", "bumble") -> AppCategory.SOCIAL
            ai.category == ApplicationInfo.CATEGORY_GAME ||
                has("game", "supercell", "roblox", "mojang", "minecraft", "garena", "pubg", "rovio",
                    "epicgames", "activision", "miniclip") -> AppCategory.GAMES
            has("youtube", "netflix", "spotify", "deezer", "primevideo", "avod", "disney", "hbo", "twitch",
                "globoplay", "podcast", "music", "música", "musica", "soundcloud", "crunchyroll", "vlc",
                "pluto") -> AppCategory.ENTERTAINMENT
            has("bank", "banco", "nubank", "itau", "bradesco", "caixa", "santander", "bancointer", "picpay",
                "mercadopago", "docs", "sheets", "slides", "office", "outlook",
                "gmail", ".gm", "mail", "drive", "dropbox", "notion", "trello", "slack", "teams", "zoom",
                "meet", "keep", "notes", "notas", "calendar", "calendário", "agenda") -> AppCategory.PRODUCTIVITY
            has("maps", "waze", "uber", "taxis", "airbnb", "booking", "latam", "voeazul", "voegol", "decolar",
                "trip", "moovit") -> AppCategory.TRAVEL
            has("ifood", "rappi", "mercadolivre", "mercadolibre", "amazon.mshop", "shopee", "aliexpress",
                "shein", "magalu", "americanas", "temu", "olx", "mcdonald", "burger") -> AppCategory.SHOPPING
            has("health", "fitness", "saude", "saúde", "strava", "samsung.android.app.shealth", "calm",
                "headspace") -> AppCategory.HEALTH
            has("camera", "câmera", "photo", "foto", "gallery", "galeria", "canva", "capcut", "lightroom",
                "snapseed", "picsart", "inshot", "editor") -> AppCategory.CREATIVITY
            has("news", "notícias", "noticias", "kindle", "reader", "globo", "uol", "medium", "wikipedia",
                "books", "livros", "bible", "biblia") -> AppCategory.INFO
            else -> when (ai.category) {
                ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> AppCategory.ENTERTAINMENT
                ApplicationInfo.CATEGORY_IMAGE -> AppCategory.CREATIVITY
                ApplicationInfo.CATEGORY_NEWS -> AppCategory.INFO
                ApplicationInfo.CATEGORY_MAPS -> AppCategory.TRAVEL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> AppCategory.UTILITIES
                else -> if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    has("settings", "clock", "calculator", "files", "contacts", "dialer", "phone", "messag",
                        "browser", "chrome", "vpn", "wifi", "scanner", "qr", "launcher", "keyboard", "teclado")
                ) AppCategory.UTILITIES else AppCategory.OTHER
            }
        }
    }

    // ---------- Icons ----------

    fun cachedIcon(key: String): ImageBitmap? = icons[key]

    fun clearIcons(packageName: String) {
        icons.keys.filter { it.startsWith("$packageName/") }.forEach { icons.remove(it) }
    }

    suspend fun icon(app: AppInfo): ImageBitmap {
        icons[app.key]?.let { return it }
        return withContext(Dispatchers.IO) {
            val drawable: Drawable = try {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component)
                launcherApps.resolveActivity(intent, app.user)?.getBadgedIcon(density)
            } catch (e: Exception) {
                null
            } ?: pm.defaultActivityIcon
            val bmp = renderIcon(drawable, ICON_PX).asImageBitmap()
            icons[app.key] = bmp
            bmp
        }
    }

    /** Renders any Android icon as a full-bleed square, ready to be clipped to the iOS squircle. */
    private fun renderLight(d: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (d is AdaptiveIconDrawable) {
            val inset = size / 4
            val bg = d.background
            if (bg != null) {
                bg.setBounds(-inset, -inset, size + inset, size + inset)
                bg.draw(c)
            } else {
                c.drawColor(Color.WHITE)
            }
            d.foreground?.let {
                it.setBounds(-inset, -inset, size + inset, size + inset)
                it.draw(c)
            }
            return bmp
        }
        val test = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, size, size)
        d.draw(Canvas(test))
        val m = size / 10
        val corners = listOf(
            test.getPixel(m, m), test.getPixel(size - 1 - m, m),
            test.getPixel(m, size - 1 - m), test.getPixel(size - 1 - m, size - 1 - m),
        )
        if (corners.all { Color.alpha(it) > 245 }) {
            c.drawBitmap(test, 0f, 0f, null)
        } else {
            c.drawColor(Color.WHITE)
            val i = (size * 0.17f).toInt()
            d.setBounds(i, i, size - i, size - i)
            d.draw(c)
        }
        test.recycle()
        return bmp
    }

    // ---------- iOS 18 icon appearance ----------

    @Volatile private var effective = IconStyle.LIGHT
    @Volatile private var tintColor = 0xFF5AC8FA.toInt()

    /** Returns true when the look changed (icons must be redrawn). */
    fun setIconStyle(style: IconStyle, tint: Int, systemDark: Boolean): Boolean {
        val eff = if (style == IconStyle.AUTO) (if (systemDark) IconStyle.DARK else IconStyle.LIGHT) else style
        if (eff == effective && (eff != IconStyle.TINTED || tint == tintColor)) return false
        effective = eff
        tintColor = tint
        icons.clear()
        return true
    }

    private fun renderIcon(d: Drawable, size: Int): Bitmap = when (effective) {
        IconStyle.DARK -> renderDark(d, size)
        IconStyle.TINTED -> renderTinted(d, size)
        else -> renderLight(d, size)
    }

    private fun layer(l: Drawable?, size: Int): Bitmap? {
        l ?: return null
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val inset = size / 4
        l.setBounds(-inset, -inset, size + inset, size + inset)
        l.draw(Canvas(b))
        return b
    }

    private fun darkBackground(c: Canvas, size: Int, tint: Int? = null) {
        val p = android.graphics.Paint()
        p.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, size.toFloat(), 0xFF2E2E30.toInt(), 0xFF0E0E0F.toInt(), android.graphics.Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        if (tint != null) c.drawColor((tint and 0x00FFFFFF) or 0x1E000000)
    }

    private fun mostlyDark(b: Bitmap): Boolean {
        var sum = 0.0
        var n = 0
        val step = (b.width / 24).coerceAtLeast(1)
        var y = 0
        while (y < b.height) {
            var x = 0
            while (x < b.width) {
                val px = b.getPixel(x, y)
                if (Color.alpha(px) > 128) {
                    sum += (0.299 * Color.red(px) + 0.587 * Color.green(px) + 0.114 * Color.blue(px)) / 255.0
                    n++
                }
                x += step
            }
            y += step
        }
        return n > 0 && sum / n < 0.22
    }

    private val invert = android.graphics.Paint().apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(
            floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f),
        )
    }

    private fun renderDark(d: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (d is AdaptiveIconDrawable) {
            darkBackground(c, size)
            layer(d.foreground, size)?.let { fg -> c.drawBitmap(fg, 0f, 0f, if (mostlyDark(fg)) invert else null) }
        } else {
            c.drawBitmap(renderLight(d, size), 0f, 0f, null)
            c.drawColor(0x59000000)
        }
        return bmp
    }

    private fun renderTinted(d: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        darkBackground(c, size, tintColor)
        val glyph: Bitmap = if (d is AdaptiveIconDrawable) {
            val mono = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) d.monochrome else null
            if (mono != null) {
                val m = mono.mutate()
                m.setTint(Color.WHITE)
                layer(m, size)!!
            } else {
                layer(d.foreground, size) ?: renderLight(d, size)
            }
        } else {
            renderLight(d, size)
        }
        val k = 1.25f
        val tr = Color.red(tintColor) / 255f * k
        val tg = Color.green(tintColor) / 255f * k
        val tb = Color.blue(tintColor) / 255f * k
        val p = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = android.graphics.ColorMatrixColorFilter(
                floatArrayOf(
                    0.299f * tr, 0.587f * tr, 0.114f * tr, 0f, 0f,
                    0.299f * tg, 0.587f * tg, 0.114f * tg, 0f, 0f,
                    0.299f * tb, 0.587f * tb, 0.114f * tb, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }
        c.drawBitmap(glyph, 0f, 0f, p)
        return bmp
    }

    /** Icon of any package (used by notification cards). */
    suspend fun iconForPackage(pkg: String): ImageBitmap? {
        icons["pkg:$pkg"]?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching { renderIcon(pm.getApplicationIcon(pkg), 128).asImageBitmap() }.getOrNull()
                ?.also { icons["pkg:$pkg"] = it }
        }
    }

    // ---------- Shortcuts (quick actions) ----------

    fun shortcuts(app: AppInfo): List<ShortcutInfo> = try {
        if (!launcherApps.hasShortcutHostPermission()) emptyList() else {
            val q = LauncherApps.ShortcutQuery()
                .setPackage(app.packageName)
                .setActivity(app.component)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
            launcherApps.getShortcuts(q, app.user).orEmpty()
                .filter { it.isEnabled }
                .sortedWith(compareBy<ShortcutInfo>({ if (it.isDeclaredInManifest) 0 else 1 }, { it.rank }))
                .distinctBy { it.id }
                .take(4)
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun shortcutIcon(s: ShortcutInfo): ImageBitmap? = try {
        launcherApps.getShortcutIconDrawable(s, density)?.toBitmap(96, 96)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }

    fun startShortcut(s: ShortcutInfo) {
        try {
            launcherApps.startShortcut(s, null, null)
        } catch (_: Exception) {
        }
    }

    fun launch(app: AppInfo, source: android.graphics.Rect?, opts: Bundle?) {
        launcherApps.startMainActivity(app.component, app.user, source, opts)
    }

    fun openAppInfo(app: AppInfo) {
        try {
            launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
        } catch (_: Exception) {
        }
    }

    // ---------- Default apps for the dock ----------

    private fun resolvePkg(intent: Intent): String? = try {
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            ?.takeIf { it != "android" }
    } catch (e: Exception) {
        null
    }

    fun dockDefaults(apps: List<AppInfo>): List<String> {
        val me = Process.myUserHandle()
        val mine = apps.filter { it.user == me }
        fun byPkg(p: String?) = p?.let { pk -> mine.firstOrNull { it.packageName == pk }?.key }
        fun byKeyword(vararg k: String) = mine.firstOrNull { a -> k.any { a.packageName.contains(it) } }?.key
        val phone = byPkg(resolvePkg(Intent(Intent.ACTION_DIAL))) ?: byKeyword("dialer", ".phone", "contacts")
        val sms = byPkg(runCatching { Telephony.Sms.getDefaultSmsPackage(ctx) }.getOrNull())
            ?: byKeyword("messaging", ".mms", "messages")
        val browser = byPkg(resolvePkg(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))))
            ?: byKeyword("chrome", "browser", "firefox", "sbrowser")
        val camera = byPkg(resolvePkg(Intent(MediaStore.ACTION_IMAGE_CAPTURE))) ?: byKeyword("camera")
        return listOfNotNull(phone, sms, browser, camera).distinct()
    }

    companion object {
        const val ICON_PX = 192
    }
}
