@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.zlauncher.ios.ui

import android.app.WallpaperManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.BadgeService
import com.zlauncher.ios.EdgeService
import com.zlauncher.ios.centers.CenterHost
import com.zlauncher.ios.centers.ControlCenter
import com.zlauncher.ios.centers.NotificationCenter
import androidx.compose.foundation.isSystemInDarkTheme
import com.zlauncher.ios.Container
import com.zlauncher.ios.ContextMenuState
import com.zlauncher.ios.Geometry
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.MenuSource
import com.zlauncher.ios.model.Placeholder
import com.zlauncher.ios.model.ROWS
import com.zlauncher.ios.model.pack
import kotlinx.coroutines.delay
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private enum class Outcome { UP, CANCEL, DRAG, PULL, LONG }

@Composable
fun LauncherRoot(state: LauncherState) {
    val rawBadges by BadgeService.counts.collectAsState()
    val update by com.zlauncher.ios.update.Updater.status.collectAsState()
    LaunchedEffect(Unit) { com.zlauncher.ios.update.Updater.check() }
    val badges = if (update is com.zlauncher.ios.update.UpdateStatus.Available) rawBadges + (state.repo.ownPackage to 1) else rawBadges
    CompositionLocalProvider(LocalBadges provides badges) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val statusBar = WindowInsets.statusBarsIgnoringVisibility.getTop(density).toFloat()
            val navBar = WindowInsets.navigationBars.getBottom(density).toFloat()
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val large = state.largeIcons
            val g = remember(w, h, statusBar, navBar, density.density, large) {
                buildGeometry(w, h, statusBar, navBar, density.density, large)
            }
            SideEffect { state.geometry = g }
            HomeScreen(state, g)
        }
    }
}

private fun buildGeometry(w: Float, h: Float, statusBar: Float, navBar: Float, dp: Float, large: Boolean): Geometry {
    val hPad = 14 * dp
    val cellW = (w - 2 * hPad) / 4
    var icon = if (large) min(cellW * 0.78f, 84 * dp) else min(cellW * 0.665f, 72 * dp)
    val dockPad = 15 * dp
    val dockBottom = h - maxOf(navBar, 10 * dp) - 6 * dp
    val dockH = icon + 2 * dockPad
    val dockRect = Rect(10 * dp, dockBottom - dockH, w - 10 * dp, dockBottom)
    val gridTop = statusBar + 14 * dp
    val gridBottom = dockRect.top - 40 * dp
    val cellH = (gridBottom - gridTop) / ROWS
    val labelH = if (large) 0f else 16 * dp
    icon = min(icon, cellH - labelH - 10 * dp)
    val iconTopPad = ((cellH - icon - labelH - (if (large) 0f else 5 * dp)) / 2).coerceAtLeast(0f)
    return Geometry(w, h, statusBar, navBar, hPad, gridTop, cellW, cellH, icon, iconTopPad, labelH, dockRect, dp)
}

@Composable
private fun HomeScreen(state: LauncherState, g: Geometry) {
    val pagerState = rememberPagerState(initialPage = 1) { state.pages.size + 2 }
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect {
            state.currentPage = it
            if (it != pagerState.pageCount - 1) state.librarySearch = false
        }
    }
    LaunchedEffect(pagerState) {
        state.pageRequests.collect { pagerState.animateScrollToPage(it.coerceIn(0, pagerState.pageCount - 1)) }
    }
    val dragging = state.drag != null
    LaunchedEffect(dragging) {
        while (state.drag != null) {
            state.tickDrag(SystemClock.uptimeMillis())
            delay(40)
        }
    }
    // Wallpaper parallax across home pages
    LaunchedEffect(pagerState) {
        val wm = WallpaperManager.getInstance(ctx)
        snapshotFlow { (pagerState.currentPage + pagerState.currentPageOffsetFraction) to pagerState.pageCount }
            .collect { (pos, count) ->
                val token = view.windowToken ?: return@collect
                val homes = count - 2
                val step = if (homes <= 1) 1f else 1f / (homes - 1)
                val x = if (homes <= 1) 0.5f else ((pos - 1f) / (homes - 1)).coerceIn(0f, 1f)
                runCatching {
                    wm.setWallpaperOffsetSteps(step, 1f)
                    wm.setWallpaperOffsets(token, x, 0.5f)
                }
            }
    }

    // The Android status bar is replaced by an iPhone-style one on the Home Screen.
    LaunchedEffect(Unit) {
        val window = (ctx as? android.app.Activity)?.window ?: return@LaunchedEffect
        val ctl = WindowCompat.getInsetsController(window, view)
        ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl.hide(WindowInsetsCompat.Type.statusBars())
    }

    val dark = isSystemInDarkTheme()
    LaunchedEffect(dark, state.iconStyle, state.tintHue) { state.applyIconStyle(dark) }
    LaunchedEffect(state.editMode) { EdgeService.instance?.setStripVisible(!state.editMode) }
    val running by EdgeService.running.collectAsState()
    LaunchedEffect(running) { EdgeService.instance?.setStripVisible(!state.editMode) }

    val overlay = state.blurOverlay
    val blur by animateDpAsState(if (overlay) 22.dp else 0.dp, tween(220), label = "blur")
    val dim by animateFloatAsState(
        when {
            state.spotlightOpen || state.controlCenterOpen -> 0.35f
            state.customizeOpen -> 0.3f
            overlay -> 0.22f
            else -> 0f
        },
        tween(220), label = "dim",
    )
    // Blur the wallpaper itself (Android 12+), like iOS does behind folders/menus.
    LaunchedEffect(overlay) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val window = (ctx as? android.app.Activity)?.window ?: return@LaunchedEffect
            val target = if (overlay) 60f else 0f
            val from = if (overlay) 0f else 60f
            animate(from, target, animationSpec = tween(220)) { v, _ ->
                runCatching { window.setBackgroundBlurRadius(v.roundToInt()) }
            }
        }
    }

    val pos = pagerState.currentPage + pagerState.currentPageOffsetFraction
    val homes = state.pages.size
    val chromeAlpha = when {
        pos < 1f -> pos.coerceIn(0f, 1f)
        pos > homes -> (1f - (pos - homes)).coerceIn(0f, 1f)
        else -> 1f
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(state, g) { homeGestures(state, g, pagerState, haptic) },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (blur > 0.dp) Modifier.blur(blur) else Modifier),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                key = { idx ->
                    when (idx) {
                        0 -> "today"
                        state.pages.size + 1 -> "library"
                        else -> "home${idx - 1}"
                    }
                },
            ) { page ->
                when {
                    page == 0 -> TodayView(state)
                    page == state.pages.size + 1 -> AppLibraryPage(state)
                    else -> HomePage(state, page - 1, g)
                }
            }
            Dock(state, g, chromeAlpha)
            PageIndicator(state, g, pagerState, chromeAlpha)
            if (state.editMode && chromeAlpha > 0.5f) EditTopBar(state, g)
        }
        if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        if (!state.editMode && !state.controlCenterOpen && !state.spotlightOpen && !state.showSettings &&
            !state.showWidgetGallery
        ) {
            IosStatusBar(with(density) { g.statusBar.toDp() })
        }

        DragLayer(state)

        AnimatedOverlay(state.findFolder(state.openFolderId)) { FolderOverlay(state, it) }
        AnimatedOverlay(state.libraryGroup) { LibraryGroupOverlay(state, it) }
        AnimatedOverlay(
            if (state.spotlightOpen) Unit else null,
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { -it / 6 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it / 6 },
        ) { SpotlightOverlay(state) }
        AnimatedOverlay(state.contextMenu, enter = fadeIn(tween(150)), exit = fadeOut(tween(120))) {
            ContextMenuOverlay(state, it)
        }
        val centerHost = remember(g) {
            CenterHost(
                topInset = with(density) { g.statusBar.toDp() },
                bottomInset = with(density) { g.navBar.toDp() },
                repo = state.repo,
                close = { state.notificationCenterOpen = false; state.controlCenterOpen = false },
                start = { i ->
                    state.notificationCenterOpen = false
                    state.controlCenterOpen = false
                    state.startSafe(i)
                },
                global = { a ->
                    val svc = EdgeService.instance
                    if (svc == null) false else {
                        state.notificationCenterOpen = false
                        state.controlCenterOpen = false
                        view.postDelayed({ svc.performGlobalAction(a) }, 450)
                        true
                    }
                },
                openLauncherSettings = {
                    state.controlCenterOpen = false
                    state.notificationCenterOpen = false
                    state.openSettings("control")
                },
            )
        }
        AnimatedOverlay(
            if (state.notificationCenterOpen) Unit else null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(280)) { -it / 3 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 3 },
        ) { NotificationCenter(centerHost) }
        AnimatedOverlay(
            if (state.controlCenterOpen) Unit else null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(280)) { -it / 3 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 3 },
        ) { ControlCenter(centerHost) }
        if (state.editMenuOpen) EditMenu(state)
        AnimatedVisibility(state.customizeOpen, enter = SheetEnter, exit = SheetExit) { CustomizePanel(state) }
        AnimatedVisibility(state.showSettings, enter = SheetEnter, exit = SheetExit) { com.zlauncher.ios.settings.IosSettings(state) }
        AnimatedVisibility(state.showWidgetGallery, enter = SheetEnter, exit = SheetExit) { WidgetGallery(state) }
        AnimatedOverlay(state.removeRequest, enter = fadeIn(tween(120)), exit = fadeOut(tween(120))) { RemoveAlert(state, it) }
        if (state.resetConfirm) {
            IosAlert(
                "Redefinir Tela de Início?",
                "A Tela de Início voltará ao layout padrão. Pastas e widgets serão removidos.",
                listOf(
                    AlertButton("Redefinir", destructive = true) { state.resetLayout() },
                    AlertButton("Cancelar", bold = true) { state.resetConfirm = false },
                ),
            ) { state.resetConfirm = false }
        }
    }
}

// ------------------------------------------------------------------ gestures

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.homeGestures(
    state: LauncherState,
    g: Geometry,
    pagerState: PagerState,
    haptic: HapticFeedback,
) {
    val slop = viewConfiguration.touchSlop
    val longPressMs = 450L
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (state.anyOverlay || state.drag != null) return@awaitEachGesture
        if (!state.isHomePage(state.currentPage)) return@awaitEachGesture
        if (pagerState.isScrollInProgress) return@awaitEachGesture
        val start = down.position
        if (state.editMode && state.topBarRect.contains(start)) return@awaitEachGesture
        val inGrid = g.gridRect.contains(start) || g.dockRect.contains(start)
        val hit = state.hitTest(start)
        if (!state.editMode) state.pressedId = hit?.item?.id
        var last = start
        val outcome = withTimeoutOrNull(longPressMs) {
            var r: Outcome
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val ch = ev.changes.firstOrNull { it.id == down.id }
                if (ch == null) {
                    r = Outcome.CANCEL
                    break
                }
                last = ch.position
                if (!ch.pressed) {
                    r = Outcome.UP
                    break
                }
                val d = ch.position - start
                if (d.getDistance() > slop) {
                    r = when {
                        state.editMode && hit != null -> Outcome.DRAG
                        !state.editMode && d.y > 0 && abs(d.y) > abs(d.x) * 1.2f -> Outcome.PULL
                        else -> Outcome.CANCEL
                    }
                    if (r != Outcome.CANCEL) ch.consume()
                    break
                }
            }
            r
        } ?: Outcome.LONG

        when (outcome) {
            Outcome.UP -> {
                state.pressedId = null
                state.onTap(hit, start)
            }
            Outcome.CANCEL -> state.pressedId = null
            Outcome.PULL -> {
                state.pressedId = null
                pullLoop(state, g, down.id, start)
            }
            Outcome.DRAG -> {
                state.startDrag(hit!!, last)
                dragLoop(state, down.id)
            }
            Outcome.LONG -> {
                state.pressedId = null
                if (hit == null) {
                    if (!state.editMode && inGrid) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.enterEdit()
                    }
                    return@awaitEachGesture
                }
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (state.editMode) {
                    state.startDrag(hit, last)
                    dragLoop(state, down.id)
                } else {
                    state.contextMenu = ContextMenuState(hit.item, hit.rect, MenuSource.Home)
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        ev.changes.forEach { it.consume() }
                        if (!ch.pressed) break
                        if ((ch.position - start).getDistance() > slop * 2.5f) {
                            state.contextMenu = null
                            state.startDrag(hit, ch.position)
                            dragLoop(state, down.id)
                            break
                        }
                    }
                }
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.dragLoop(state: LauncherState, id: PointerId) {
    try {
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            val ch = ev.changes.firstOrNull { it.id == id }
            ev.changes.forEach { it.consume() }
            if (ch == null || !ch.pressed) break
            state.dragMove(ch.position)
        }
    } finally {
        state.drop()
    }
}

private suspend fun AwaitPointerEventScope.pullLoop(state: LauncherState, g: Geometry, id: PointerId, start: Offset) {
    val topZone = g.statusBar + 34 * g.dp
    var fired = false
    while (true) {
        val ev = awaitPointerEvent(PointerEventPass.Initial)
        val ch = ev.changes.firstOrNull { it.id == id }
        ev.changes.forEach { it.consume() }
        if (ch == null || !ch.pressed) return
        val dy = ch.position.y - start.y
        if (!fired && dy > 56 * g.dp) {
            fired = true
            if (start.y < topZone) {
                if (start.x > g.screenW / 2) state.controlCenterOpen = true else state.notificationCenterOpen = true
            }
            else state.spotlightOpen = true
        }
    }
}

// ------------------------------------------------------------------ pieces

@Composable
private fun HomePage(state: LauncherState, index: Int, g: Geometry) {
    val items = state.displayList(Container.Page(index))
    val placed = remember(items) { pack(items).placed }
    Box(Modifier.fillMaxSize()) {
        for (pl in placed) {
            if (pl.item is Placeholder) continue
            key(pl.item.id) {
                val r = g.itemRect(pl.col, pl.row, pl.item.spanX, pl.item.spanY)
                HomeItemCell(state, pl.item, g, r, showLabel = true)
            }
        }
    }
}

@Composable
private fun Dock(state: LauncherState, g: Geometry, alpha: Float) {
    val density = LocalDensity.current
    val disp = state.displayList(Container.Dock)
    val shift = (1f - alpha) * g.dockRect.height * 0.8f
    with(density) {
        Box(
            Modifier
                .offset { IntOffset(g.dockRect.left.roundToInt(), g.dockRect.top.roundToInt()) }
                .size(g.dockRect.width.toDp(), g.dockRect.height.toDp())
                .graphicsLayer {
                    this.alpha = alpha
                    translationY = shift
                }
                .clip(RoundedCornerShape(32.dp))
                .background(Color.White.copy(alpha = 0.24f)),
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    this.alpha = alpha
                    translationY = shift
                },
        ) {
            disp.forEachIndexed { i, item ->
                if (item is Placeholder) return@forEachIndexed
                key(item.id) {
                    HomeItemCell(state, item, g, g.dockIconRect(i, disp.size), showLabel = false)
                }
            }
        }
    }
}

@Composable
private fun PageIndicator(state: LauncherState, g: Geometry, pagerState: PagerState, alpha: Float) {
    val density = LocalDensity.current
    val showDots = !state.showSearchPill || pagerState.isScrollInProgress || state.editMode
    with(density) {
        Box(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, (g.dockRect.top - 34 * g.dp).roundToInt()) }
                .height(26.dp)
                .graphicsLayer { this.alpha = alpha },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(showDots, label = "pill") { dots ->
                if (dots) {
                    PageDots(state.pages.size, (pagerState.currentPage - 1).coerceIn(0, state.pages.size - 1))
                } else {
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f))
                            .noRippleClickable { state.spotlightOpen = true }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Buscar", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditTopBar(state: LauncherState, g: Geometry) {
    val density = LocalDensity.current
    val pillBg = Color(0xD9E9E9EB)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = with(density) { (g.statusBar - 36 * g.dp).coerceAtLeast(4 * g.dp).toDp() }, start = 16.dp, end = 16.dp)
            .onGloballyPositioned { state.topBarRect = it.boundsInWindow() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Editar",
            color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(CircleShape).background(pillBg).noRippleClickable { state.editMenuOpen = true }
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
        Spacer(Modifier.weight(1f))
        Text(
            "OK",
            color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(CircleShape).background(pillBg).noRippleClickable { state.exitEdit() }
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun DragLayer(state: LauncherState) {
    val d = state.drag ?: return
    val density = LocalDensity.current
    with(density) {
        Box(
            Modifier
                .offset {
                    val p = state.dragPos - d.grabOffset
                    IntOffset(p.x.roundToInt(), p.y.roundToInt())
                }
                .size(d.size.width.toDp(), d.size.height.toDp())
                .graphicsLayer {
                    scaleX = 1.12f
                    scaleY = 1.12f
                    alpha = 0.95f
                },
        ) {
            ItemVisual(state, d.item, d.size.width.toDp(), d.size.height.toDp(), interactive = false)
        }
    }
}
