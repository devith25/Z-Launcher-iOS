package com.zlauncher.ios

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.core.app.NotificationManagerCompat
import com.zlauncher.ios.data.AppRepository
import com.zlauncher.ios.data.LayoutStore
import com.zlauncher.ios.model.AppCategory
import com.zlauncher.ios.model.AppInfo
import com.zlauncher.ios.model.AppItem
import com.zlauncher.ios.model.COLS
import com.zlauncher.ios.model.FolderItem
import com.zlauncher.ios.model.HomeItem
import com.zlauncher.ios.model.IconStyle
import com.zlauncher.ios.model.Placeholder
import com.zlauncher.ios.model.ROWS
import com.zlauncher.ios.model.WidgetItem
import com.zlauncher.ios.model.WidgetKind
import com.zlauncher.ios.model.pack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.floor

const val MAX_DOCK = 4

sealed interface Container {
    data class Page(val index: Int) : Container
    data object Dock : Container
}

sealed interface MenuSource {
    data object Home : MenuSource
    data object Library : MenuSource
    data class Folder(val folderId: String) : MenuSource
}

data class Hit(val item: HomeItem, val container: Container, val index: Int, val rect: Rect)

data class DragState(
    val item: HomeItem,
    val grabOffset: Offset,
    val size: Size,
    val target: Container,
    val targetIndex: Int,
    val folderTarget: String?,
)

data class ContextMenuState(val item: HomeItem, val rect: Rect, val source: MenuSource)
data class RemoveRequest(val item: HomeItem, val fromLibrary: Boolean)
data class LibraryGroup(val title: String, val apps: List<AppInfo>, val expandable: Boolean = true)

private data class Cand(val container: Container, val index: Int, val folderId: String?)

/** Pixel geometry of the home screen, shared by drawing and touch handling. */
class Geometry(
    val screenW: Float,
    val screenH: Float,
    val statusBar: Float,
    val navBar: Float,
    val gridLeft: Float,
    val gridTop: Float,
    val cellW: Float,
    val cellH: Float,
    val icon: Float,
    val iconTopPad: Float,
    val labelH: Float,
    val dockRect: Rect,
    val dp: Float,
) {
    val gridRect: Rect get() = Rect(gridLeft, gridTop, gridLeft + cellW * COLS, gridTop + cellH * ROWS)

    fun itemRect(c: Int, r: Int, sx: Int, sy: Int): Rect {
        val left = gridLeft + c * cellW + (cellW - icon) / 2
        val top = gridTop + r * cellH + iconTopPad
        val right = gridLeft + (c + sx - 1) * cellW + (cellW + icon) / 2
        val bottom = gridTop + (r + sy - 1) * cellH + iconTopPad + icon
        return Rect(left, top, right, bottom)
    }

    fun dockIconRect(i: Int, n: Int): Rect {
        val cx = screenW / 2 + (i - (n - 1) / 2f) * cellW
        val cy = dockRect.center.y
        return Rect(cx - icon / 2, cy - icon / 2, cx + icon / 2, cy + icon / 2)
    }
}

class LauncherState(private val activity: MainActivity) {
    val repo = AppRepository(activity)
    private val store = LayoutStore(activity)
    private val scope = MainScope()

    var apps by mutableStateOf<Map<String, AppInfo>>(emptyMap())
        private set
    var loaded by mutableStateOf(false)
        private set
    var pages by mutableStateOf<List<List<HomeItem>>>(listOf(emptyList()))
        private set
    var dock by mutableStateOf<List<HomeItem>>(emptyList())
        private set
    val recents = mutableStateListOf<String>()
    private var known: Set<String> = emptySet()

    var addNewApps by mutableStateOf(store.flag(LayoutStore.F_ADD_NEW, true))
        private set
    var showSearchPill by mutableStateOf(store.flag(LayoutStore.F_SEARCH_PILL, true))
        private set
    var isDefaultLauncher by mutableStateOf(false)
        private set
    var badgeAccess by mutableStateOf(false)
        private set
    var canWriteSettings by mutableStateOf(false)
        private set

    // iOS 18 "Customize"
    var iconStyle by mutableStateOf(runCatching { IconStyle.valueOf(store.str(LayoutStore.S_ICON_STYLE, "AUTO")) }.getOrDefault(IconStyle.AUTO))
        private set
    var tintHue by mutableStateOf(store.num(LayoutStore.N_TINT_HUE, 200f))
        private set
    var largeIcons by mutableStateOf(store.flag(LayoutStore.F_LARGE, false))
        private set
    var iconVersion by mutableIntStateOf(0)
        private set
    private var systemDark = false

    // UI state
    var editMode by mutableStateOf(false)
    var currentPage by mutableIntStateOf(1)
    var openFolderId by mutableStateOf<String?>(null)
    var renameFolder by mutableStateOf(false)
    var contextMenu by mutableStateOf<ContextMenuState?>(null)
    var spotlightOpen by mutableStateOf(false)
    var removeRequest by mutableStateOf<RemoveRequest?>(null)
    var showSettings by mutableStateOf(false)
    val settingsStack = mutableStateListOf("main")
    var iosLock by mutableStateOf(store.flag(LayoutStore.F_IOS_LOCK, false))
        private set
    var previews by mutableStateOf(store.str(LayoutStore.S_PREVIEWS, "UNLOCKED"))
        private set
    var lockWallpaperVersion by mutableIntStateOf(0)
        private set
    var showWidgetGallery by mutableStateOf(false)
    var libraryGroup by mutableStateOf<LibraryGroup?>(null)
    var librarySearch by mutableStateOf(false)
    var resetConfirm by mutableStateOf(false)
    var notificationCenterOpen by mutableStateOf(false)
    var controlCenterOpen by mutableStateOf(false)
    var editMenuOpen by mutableStateOf(false)
    var customizeOpen by mutableStateOf(false)
    var pressedId by mutableStateOf<String?>(null)
    var drag by mutableStateOf<DragState?>(null)
        private set
    var dragPos by mutableStateOf(Offset.Zero)
        private set

    var geometry: Geometry? = null
    var topBarRect: Rect = Rect.Zero
    val pageRequests = MutableSharedFlow<Int>(extraBufferCapacity = 8)

    private var cand: Cand? = null
    private var candSince = 0L
    private var edgeDir = 0
    private var edgeSince = 0L

    val anyOverlay: Boolean
        get() = openFolderId != null || contextMenu != null || spotlightOpen || removeRequest != null ||
            showSettings || showWidgetGallery || libraryGroup != null || resetConfirm ||
            notificationCenterOpen || controlCenterOpen || editMenuOpen || customizeOpen

    /** Overlays that blur the Home Screen behind them. */
    val blurOverlay: Boolean get() = anyOverlay && !editMenuOpen && !customizeOpen

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            reload()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            repo.clearIcons(packageName)
            reload()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            repo.clearIcons(packageName)
            reload()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            reload()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            reload()
        }
    }

    init {
        if (store.hasLayout) {
            pages = store.loadPages().ifEmpty { listOf(emptyList()) }
            dock = store.loadDock()
            known = store.loadKnown()
        }
        recents.addAll(store.loadRecents())
        repo.launcherApps.registerCallback(packageCallback, Handler(Looper.getMainLooper()))
        reload()
        refreshStatus()
    }

    fun dispose() {
        repo.launcherApps.unregisterCallback(packageCallback)
        scope.cancel()
    }

    // ---------------------------------------------------------------- loading

    fun reload() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { repo.loadApps() }
            apps = list.associateBy { it.key }
            reconcile(list)
            loaded = true
        }
    }

    private fun reconcile(list: List<AppInfo>) {
        if (drag != null) return
        val keys = apps.keys
        if (!store.hasLayout) {
            buildDefaultLayout(list)
            known = keys.toSet()
            save()
            pageRequests.tryEmit(1)
            return
        }
        fun clean(items: List<HomeItem>): List<HomeItem> = items.mapNotNull { item ->
            when (item) {
                is AppItem -> item.takeIf { it.appKey in keys }
                is FolderItem -> {
                    val a = item.apps.filter { it in keys }
                    when (a.size) {
                        0 -> null
                        else -> item.copy(apps = a)
                    }
                }
                else -> item
            }
        }
        var newPages = pages.map(::clean)
        val newDock = clean(dock)
        val fresh = list.filter { it.key !in known }
        if (addNewApps && fresh.isNotEmpty() && known.isNotEmpty()) {
            val onHome = homeAppKeys(newPages, newDock)
            val add = fresh.filter { it.key !in onHome }.map { AppItem(it.key) }
            if (add.isNotEmpty()) {
                newPages = if (newPages.isEmpty()) listOf(add) else newPages.dropLast(1) + listOf(newPages.last() + add)
            }
        }
        known = keys.toSet()
        recents.removeAll { it !in keys }
        pages = newPages
        dock = newDock
        normalize()
        save()
    }

    private fun homeAppKeys(p: List<List<HomeItem>>, d: List<HomeItem>): Set<String> {
        val s = HashSet<String>()
        (p.flatten() + d).forEach {
            when (it) {
                is AppItem -> s += it.appKey
                is FolderItem -> s += it.apps
                else -> Unit
            }
        }
        return s
    }

    fun isOnHome(appKey: String) = appKey in homeAppKeys(pages, dock)

    private fun buildDefaultLayout(list: List<AppInfo>) {
        val me = Process.myUserHandle()
        val mine = list.filter { it.user == me }
        val dockKeys = repo.dockDefaults(list)
        val used = dockKeys.toMutableSet()
        val first = mutableListOf<HomeItem>(
            WidgetItem(newId("widget"), WidgetKind.CALENDAR_SMALL),
            WidgetItem(newId("widget"), WidgetKind.CLOCK_SMALL),
        )
        val priority = listOf(
            "photos", "gallery", "deskclock", "calendar", "maps", "gm", "youtube", "vending",
            "settings", "contacts", "calculator", "keep", "notes", "weather", "files", "music",
        )
        for (kw in priority) {
            if (first.size >= 2 + 15) break
            val a = mine.firstOrNull { app ->
                app.key !in used && app.packageName.split('.').any { seg -> seg == kw || seg.startsWith(kw) }
            } ?: continue
            first += AppItem(a.key)
            used += a.key
        }
        val utilities = mine.filter { it.key !in used && it.isSystem }.map { it.key }
        used += utilities
        if (utilities.size >= 2) {
            first += FolderItem(newId("folder"), AppCategory.UTILITIES.title, utilities)
        } else {
            utilities.forEach { first += AppItem(it) }
        }
        val rest = list.filter { it.key !in used }.map { AppItem(it.key) }
        pages = listOf(first + rest)
        dock = dockKeys.map { AppItem(it) }
        normalize()
    }

    fun refreshStatus() {
        isDefaultLauncher = try {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            activity.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName == activity.packageName
        } catch (e: Exception) {
            false
        }
        canWriteSettings = Settings.System.canWrite(activity)
        badgeAccess = NotificationManagerCompat.getEnabledListenerPackages(activity).contains(activity.packageName)
    }

    private fun save() {
        store.save(pages, dock, known)
    }

    // ---------------------------------------------------------------- pages

    val homePageCount get() = pages.size
    fun isHomePage(pagerIndex: Int) = pagerIndex in 1..pages.size

    /** Moves anything that doesn't fit to the next page and removes empty pages. */
    private fun normalize() {
        val out = ArrayList<List<HomeItem>>()
        var carry = emptyList<HomeItem>()
        var i = 0
        while (i < pages.size || carry.isNotEmpty()) {
            val page = carry + (pages.getOrNull(i) ?: emptyList())
            val r = pack(page)
            out += page.take(page.size - r.overflow.size)
            carry = r.overflow
            i++
            if (i > 200) break
        }
        pages = out.filter { it.isNotEmpty() }.ifEmpty { listOf(emptyList()) }
        if (dock.size > MAX_DOCK) {
            val extra = dock.drop(MAX_DOCK)
            dock = dock.take(MAX_DOCK)
            pages = pages.dropLast(1) + listOf(pages.last() + extra)
            normalize()
        }
    }

    fun displayList(c: Container): List<HomeItem> {
        val base = when (c) {
            is Container.Page -> pages.getOrNull(c.index) ?: emptyList()
            Container.Dock -> dock
        }
        val d = drag ?: return base
        if (d.target != c) return base
        return base.toMutableList().apply {
            add(d.targetIndex.coerceIn(0, size), Placeholder(d.item.spanX, d.item.spanY))
        }
    }

    fun hitTest(pos: Offset): Hit? {
        val g = geometry ?: return null
        if (!isHomePage(currentPage)) return null
        if (g.dockRect.contains(pos)) {
            dock.forEachIndexed { i, item ->
                val r = g.dockIconRect(i, dock.size)
                val slack = (g.cellW - g.icon) / 2
                if (Rect(r.left - slack, g.dockRect.top, r.right + slack, g.dockRect.bottom).contains(pos)) {
                    return Hit(item, Container.Dock, i, r)
                }
            }
            return null
        }
        val p = currentPage - 1
        val list = pages.getOrNull(p) ?: return null
        val padX = (g.cellW - g.icon) / 2
        for (pl in pack(list).placed) {
            val r = g.itemRect(pl.col, pl.row, pl.item.spanX, pl.item.spanY)
            val area = Rect(r.left - padX, r.top - 6 * g.dp, r.right + padX, r.bottom + g.labelH + 6 * g.dp)
            if (area.contains(pos)) return Hit(pl.item, Container.Page(p), list.indexOf(pl.item), r)
        }
        return null
    }

    // ---------------------------------------------------------------- taps

    fun onTap(hit: Hit?, pos: Offset) {
        val g = geometry ?: return
        if (editMode) {
            if (hit == null) {
                if (g.gridRect.contains(pos) || g.dockRect.contains(pos)) exitEdit()
                return
            }
            if ((pos - hit.rect.topLeft).getDistance() < 20 * g.dp) {
                removeRequest = RemoveRequest(hit.item, false)
                return
            }
            if (hit.item is FolderItem) openFolderId = hit.item.id
            return
        }
        hit ?: return
        when (val item = hit.item) {
            is AppItem -> launchApp(item.appKey, hit.rect)
            is FolderItem -> openFolderId = item.id
            is WidgetItem -> widgetAction(item.kind)
            is Placeholder -> Unit
        }
    }

    fun launchApp(key: String, rect: Rect?) {
        val app = apps[key] ?: return
        val view = activity.window.decorView
        val opts = rect?.let {
            ActivityOptions.makeScaleUpAnimation(
                view, it.left.toInt(), it.top.toInt(), it.width.toInt().coerceAtLeast(1), it.height.toInt().coerceAtLeast(1),
            ).toBundle()
        }
        val src = rect?.let { android.graphics.Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
        try {
            repo.launch(app, src, opts)
        } catch (e: Exception) {
            Toast.makeText(activity, "Não foi possível abrir ${app.label}", Toast.LENGTH_SHORT).show()
            return
        }
        recents.remove(key)
        recents.add(0, key)
        while (recents.size > 8) recents.removeAt(recents.lastIndex)
        store.saveRecents(recents.toList())
    }

    fun widgetAction(kind: WidgetKind) {
        val intent = when (kind) {
            WidgetKind.CLOCK_SMALL, WidgetKind.CLOCK_MEDIUM -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            WidgetKind.CALENDAR_SMALL, WidgetKind.CALENDAR_MEDIUM ->
                Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build())
            WidgetKind.BATTERY_SMALL -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        }
        startSafe(intent)
    }

    fun startSafe(intent: Intent) {
        try {
            activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(activity, "Nenhum app disponível", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------------------------------------------------------- edit mode & drag

    fun enterEdit() {
        contextMenu = null
        editMode = true
    }

    fun exitEdit() {
        if (drag != null) drop()
        editMode = false
        editMenuOpen = false
        customizeOpen = false
        topBarRect = Rect.Zero
        normalize()
        save()
    }

    fun startDrag(hit: Hit, pos: Offset) {
        if (hit.item is Placeholder) return
        editMode = true
        contextMenu = null
        pressedId = null
        when (val c = hit.container) {
            is Container.Page -> pages = pages.mapIndexed { i, p -> if (i == c.index) p.filterNot { it.id == hit.item.id } else p }
            Container.Dock -> dock = dock.filterNot { it.id == hit.item.id }
        }
        if (pages.last().isNotEmpty()) pages = pages + listOf(emptyList())
        dragPos = pos
        drag = DragState(hit.item, pos - hit.rect.topLeft, hit.rect.size, hit.container, hit.index, null)
        cand = Cand(hit.container, hit.index, null)
        candSince = System.currentTimeMillis()
        edgeDir = 0
    }

    fun dragMove(pos: Offset) {
        dragPos = pos
    }

    private fun canFolder(dragged: HomeItem, target: HomeItem) =
        dragged is AppItem && (target is AppItem || target is FolderItem)

    private fun computeCandidate(pos: Offset): Cand? {
        val g = geometry ?: return null
        val d = drag ?: return null
        if (g.dockRect.contains(pos)) {
            if (d.item is WidgetItem) return null
            val disp = displayList(Container.Dock)
            disp.forEachIndexed { i, it ->
                if (it is Placeholder) return@forEachIndexed
                val r = g.dockIconRect(i, disp.size)
                if (canFolder(d.item, it) && (pos - r.center).getDistance() < g.icon * 0.32f) {
                    return Cand(d.target, d.targetIndex, it.id)
                }
            }
            if (dock.size >= MAX_DOCK) return null
            val n = dock.size + 1
            val startX = g.screenW / 2 - n * g.cellW / 2
            val slot = floor((pos.x - startX) / g.cellW).toInt().coerceIn(0, dock.size)
            return Cand(Container.Dock, slot, null)
        }
        if (!isHomePage(currentPage)) return null
        val p = currentPage - 1
        val base = pages.getOrNull(p) ?: return null
        val col = floor((pos.x - g.gridLeft) / g.cellW).toInt()
        val row = floor((pos.y - g.gridTop) / g.cellH).toInt()
        if (row < 0 || row >= ROWS || col < 0 || col >= COLS) return null
        val placed = pack(displayList(Container.Page(p))).placed
        val hitPl = placed.firstOrNull {
            col in it.col until it.col + it.item.spanX && row in it.row until it.row + it.item.spanY
        } ?: return Cand(Container.Page(p), base.size, null)
        if (hitPl.item is Placeholder) return Cand(d.target, d.targetIndex, null)
        val rect = g.itemRect(hitPl.col, hitPl.row, hitPl.item.spanX, hitPl.item.spanY)
        if (canFolder(d.item, hitPl.item) && (pos - rect.center).getDistance() < g.icon * 0.32f) {
            return Cand(d.target, d.targetIndex, hitPl.item.id)
        }
        val j = base.indexOfFirst { it.id == hitPl.item.id }
        if (j < 0) return null
        val cur = if (d.target == Container.Page(p)) d.targetIndex else Int.MAX_VALUE
        return Cand(Container.Page(p), if (cur <= j) j + 1 else j, null)
    }

    /** Called ~25x per second while dragging: applies reorders after a short dwell, like iOS. */
    fun tickDrag(now: Long) {
        val d = drag ?: return
        val g = geometry ?: return
        val c = computeCandidate(dragPos)
        if (c != cand) {
            cand = c
            candSince = now
        }
        val stable = now - candSince
        if (c != null) {
            if (c.folderId != null) {
                if (stable > 380 && d.folderTarget != c.folderId) drag = d.copy(folderTarget = c.folderId)
            } else {
                var dd = d
                if (dd.folderTarget != null) {
                    dd = dd.copy(folderTarget = null)
                    drag = dd
                }
                if ((dd.target != c.container || dd.targetIndex != c.index) && stable > 140) {
                    drag = dd.copy(target = c.container, targetIndex = c.index)
                }
            }
        } else if (d.folderTarget != null) {
            drag = d.copy(folderTarget = null)
        }
        val edge = 26 * g.dp
        val dir = when {
            dragPos.y > g.dockRect.top -> 0
            dragPos.x < edge -> -1
            dragPos.x > g.screenW - edge -> 1
            else -> 0
        }
        if (dir != edgeDir) {
            edgeDir = dir
            edgeSince = now
        } else if (dir != 0 && now - edgeSince > 650) {
            val target = currentPage + dir
            if (isHomePage(target)) pageRequests.tryEmit(target)
            edgeSince = now + 350
        }
    }

    fun drop() {
        val d = drag ?: return
        drag = null
        cand = null
        val ft = d.folderTarget
        val target = ft?.let { id -> (pages.flatten() + dock).firstOrNull { it.id == id } }
        if (ft != null && d.item is AppItem && target != null) {
            when (target) {
                is AppItem -> {
                    val name = apps[target.appKey]?.category?.title ?: "Pasta"
                    replaceItem(ft, FolderItem(newId("folder"), name, listOf(target.appKey, d.item.appKey)))
                }
                is FolderItem -> replaceItem(ft, target.copy(apps = target.apps + d.item.appKey))
                else -> insertAt(d.target, d.targetIndex, d.item)
            }
        } else {
            insertAt(d.target, d.targetIndex, d.item)
        }
        normalize()
        save()
    }

    private fun insertAt(c: Container, idx: Int, item: HomeItem) {
        when (c) {
            is Container.Page -> {
                if (c.index >= pages.size) {
                    pages = pages + listOf(listOf(item))
                } else {
                    pages = pages.mapIndexed { i, p ->
                        if (i == c.index) p.toMutableList().apply { add(idx.coerceIn(0, size), item) } else p
                    }
                }
            }
            Container.Dock -> dock = dock.toMutableList().apply { add(idx.coerceIn(0, size), item) }
        }
    }

    private fun replaceItem(id: String, newItem: HomeItem?) {
        pages = pages.map { p -> p.mapNotNull { if (it.id == id) newItem else it } }
        dock = dock.mapNotNull { if (it.id == id) newItem else it }
    }

    fun findFolder(id: String?): FolderItem? =
        id?.let { fid -> (pages.flatten() + dock).firstOrNull { it.id == fid } as? FolderItem }

    // ---------------------------------------------------------------- item actions

    fun removeFromHome(item: HomeItem) {
        replaceItem(item.id, null)
        if (openFolderId == item.id) openFolderId = null
        normalize()
        save()
    }

    fun addToHome(appKey: String) {
        if (isOnHome(appKey)) return
        pages = pages.dropLast(1) + listOf(pages.last() + AppItem(appKey))
        normalize()
        save()
        Toast.makeText(activity, "Adicionado à Tela de Início", Toast.LENGTH_SHORT).show()
    }

    fun removeFromFolder(folderId: String, appKey: String) {
        val f = findFolder(folderId) ?: return
        val left = f.apps - appKey
        if (left.size <= 1) {
            replaceItem(folderId, left.firstOrNull()?.let { AppItem(it) })
            openFolderId = null
        } else {
            replaceItem(folderId, f.copy(apps = left))
        }
        val p = (currentPage - 1).coerceIn(0, pages.size - 1)
        pages = pages.mapIndexed { i, list -> if (i == p) list + AppItem(appKey) else list }
        normalize()
        save()
    }

    fun renameFolder(folderId: String, name: String) {
        val f = findFolder(folderId) ?: return
        replaceItem(folderId, f.copy(name = name.trim().ifEmpty { "Pasta" }))
        save()
    }

    fun addWidget(kind: WidgetKind) {
        val p = if (isHomePage(currentPage)) currentPage - 1 else 0
        pages = pages.mapIndexed { i, list -> if (i == p) listOf(WidgetItem(newId("widget"), kind)) + list else list }
        normalize()
        save()
        showWidgetGallery = false
        editMode = true
        if (!isHomePage(currentPage)) pageRequests.tryEmit(1)
    }

    fun shareApp(app: AppInfo) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "https://play.google.com/store/apps/details?id=${app.packageName}")
        startSafe(Intent.createChooser(send, "Compartilhar ${app.label}"))
    }

    fun uninstall(app: AppInfo) {
        startSafe(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")))
    }

    fun updateAddNewApps(v: Boolean) {
        addNewApps = v
        store.setFlag(LayoutStore.F_ADD_NEW, v)
    }

    fun updateShowSearchPill(v: Boolean) {
        showSearchPill = v
        store.setFlag(LayoutStore.F_SEARCH_PILL, v)
    }

    val tintColor: Int get() = android.graphics.Color.HSVToColor(floatArrayOf(tintHue, 0.6f, 1f))

    fun applyIconStyle(dark: Boolean) {
        systemDark = dark
        if (repo.setIconStyle(iconStyle, tintColor, dark)) iconVersion++
    }

    fun updateIconStyle(s: IconStyle) {
        iconStyle = s
        store.setStr(LayoutStore.S_ICON_STYLE, s.name)
        applyIconStyle(systemDark)
    }

    fun updateTintHue(h: Float) {
        tintHue = h
        store.setNum(LayoutStore.N_TINT_HUE, h)
        applyIconStyle(systemDark)
    }

    fun updateLargeIcons(v: Boolean) {
        largeIcons = v
        store.setFlag(LayoutStore.F_LARGE, v)
    }

    fun openWriteSettings() =
        startSafe(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${activity.packageName}")))

    val isLite: Boolean get() = BuildConfig.EDITION == "lite"

    private fun liteNotice() = Toast.makeText(activity, "Recurso da edição Completa do Z Launcher iOS (precisa de Acessibilidade e Acesso às Notificações, que o Android só permite instalar pelo computador).", Toast.LENGTH_LONG).show()

    fun openAccessibilitySettings() {
        if (isLite) liteNotice() else startSafe(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openSettings(route: String = "main") {
        settingsStack.clear()
        settingsStack.add("main")
        if (route != "main") settingsStack.add(route)
        showSettings = true
    }

    fun settingsPush(route: String) {
        settingsStack.add(route)
    }

    fun settingsBack() {
        if (settingsStack.size > 1) settingsStack.removeAt(settingsStack.lastIndex) else showSettings = false
    }

    fun updateIosLock(v: Boolean) {
        iosLock = v
        store.setFlag(LayoutStore.F_IOS_LOCK, v)
    }

    fun updatePreviews(v: String) {
        previews = v
        store.setStr(LayoutStore.S_PREVIEWS, v)
    }

    fun pickLockWallpaper() = activity.pickLockWallpaper()

    fun saveLockWallpaper(uri: Uri) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { com.zlauncher.ios.centers.LockWallpaper.save(activity, uri) }
            if (ok) lockWallpaperVersion++
            else Toast.makeText(activity, "Não foi possível usar esta foto", Toast.LENGTH_SHORT).show()
        }
    }

    fun resetLayout() {
        store.clearLayout()
        buildDefaultLayout(apps.values.sortedBy { it.label.lowercase() })
        known = apps.keys.toSet()
        save()
        resetConfirm = false
        showSettings = false
        editMode = false
        pageRequests.tryEmit(1)
    }

    fun requestDefaultLauncher() = activity.requestDefaultLauncher()

    fun openBadgeSettings() {
        if (isLite) liteNotice() else startSafe(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    fun changeWallpaper() =
        startSafe(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Escolher Papel de Parede"))

    @SuppressLint("WrongConstant")
    fun expandStatusBar(settings: Boolean) {
        try {
            val sbm = activity.getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager")
                .getMethod(if (settings) "expandSettingsPanel" else "expandNotificationsPanel")
                .invoke(sbm)
        } catch (_: Throwable) {
        }
    }

    // ---------------------------------------------------------------- system keys

    private fun closeTopOverlay(): Boolean {
        when {
            editMenuOpen -> editMenuOpen = false
            customizeOpen -> customizeOpen = false
            notificationCenterOpen -> notificationCenterOpen = false
            controlCenterOpen -> controlCenterOpen = false
            resetConfirm -> resetConfirm = false
            removeRequest != null -> removeRequest = null
            contextMenu != null -> contextMenu = null
            showWidgetGallery -> showWidgetGallery = false
            showSettings -> if (settingsStack.size > 1) settingsStack.removeAt(settingsStack.lastIndex) else showSettings = false
            spotlightOpen -> spotlightOpen = false
            libraryGroup != null -> libraryGroup = null
            openFolderId != null -> {
                openFolderId = null
                renameFolder = false
            }
            librarySearch -> librarySearch = false
            editMode -> exitEdit()
            else -> return false
        }
        return true
    }

    fun onBack() {
        if (drag != null) {
            drop()
            return
        }
        if (!closeTopOverlay() && currentPage != 1) pageRequests.tryEmit(1)
    }

    fun onHomePressed(alreadyOnTop: Boolean) {
        if (drag != null) drop()
        if (!alreadyOnTop) {
            closeAll()
            return
        }
        if (!closeTopOverlay() && currentPage != 1) pageRequests.tryEmit(1)
    }

    fun closeAll() {
        if (drag != null) drop()
        contextMenu = null
        removeRequest = null
        spotlightOpen = false
        openFolderId = null
        renameFolder = false
        libraryGroup = null
        librarySearch = false
        showWidgetGallery = false
        showSettings = false
        resetConfirm = false
        notificationCenterOpen = false
        controlCenterOpen = false
        editMenuOpen = false
        customizeOpen = false
        pressedId = null
        if (editMode) exitEdit()
    }

    companion object {
        fun newId(prefix: String) = "$prefix:" + UUID.randomUUID().toString().take(8)
    }
}
