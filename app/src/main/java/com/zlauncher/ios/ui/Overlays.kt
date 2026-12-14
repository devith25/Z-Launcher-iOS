package com.zlauncher.ios.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.MenuSource
import com.zlauncher.ios.RemoveRequest
import com.zlauncher.ios.model.AppItem
import com.zlauncher.ios.model.FolderItem
import com.zlauncher.ios.model.Placeholder
import com.zlauncher.ios.model.WidgetItem
import com.zlauncher.ios.model.WidgetKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ------------------------------------------------------------------ helpers

/** AnimatedVisibility that keeps showing the last value while animating out. */
@Composable
fun <T : Any> AnimatedOverlay(
    value: T?,
    enter: EnterTransition = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
    exit: ExitTransition = fadeOut(tween(160)) + scaleOut(targetScale = 0.92f),
    content: @Composable (T) -> Unit,
) {
    val holder = remember { arrayOfNulls<Any>(1) }
    if (value != null) holder[0] = value
    AnimatedVisibility(visible = value != null, enter = enter, exit = exit) {
        @Suppress("UNCHECKED_CAST")
        (holder[0] as T?)?.let { content(it) }
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onSearch: () -> Unit = {},
) {
    Row(
        modifier
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color.White.copy(alpha = 0.22f))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, color = Color.White.copy(alpha = 0.6f), fontSize = 17.sp, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
                cursorBrush = SolidColor(IOS.Blue),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            )
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(18.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.5f))
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Clear, null, tint = Color.Black.copy(alpha = 0.6f), modifier = Modifier.size(13.dp))
            }
        }
    }
}

/** Static search-like bar (opens something when tapped). */
@Composable
fun FakeSearchBar(text: String, modifier: Modifier = Modifier, centered: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color.White.copy(alpha = 0.22f))
            .noRippleClickable(onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
    ) {
        Icon(Icons.Default.Search, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = Color.White.copy(alpha = 0.7f), fontSize = 17.sp)
    }
}

@Composable
fun IosSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (checked) 20.dp else 0.dp, label = "sw")
    Box(
        Modifier
            .size(51.dp, 31.dp)
            .clip(CircleShape)
            .background(if (checked) IOS.Green else Color(0x29787880))
            .noRippleClickable { onChange(!checked) },
    ) {
        Box(
            Modifier
                .padding(2.dp)
                .offset(x = x)
                .size(27.dp)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

// ------------------------------------------------------------------ Folder

@Composable
fun FolderOverlay(state: LauncherState, folder: FolderItem) {
    val pal = palette()
    val cfg = LocalConfiguration.current
    val boxW = (cfg.screenWidthDp * 0.82f).dp
    val icon = (cfg.screenWidthDp * 0.155f).dp
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    val focus = remember { FocusRequester() }
    Box(
        Modifier
            .fillMaxSize()
            .noRippleClickable {
                if (state.renameFolder) state.renameFolder(folder.id, name)
                state.renameFolder = false
                state.openFolderId = null
            },
    ) {
        Column(
            Modifier.align(Alignment.Center).padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.renameFolder) {
                LaunchedEffect(Unit) { focus.requestFocus() }
                Box(
                    Modifier.width(boxW).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.3f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            state.renameFolder(folder.id, name)
                            state.renameFolder = false
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
            } else {
                Text(
                    folder.name,
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(boxW).noRippleClickable {
                        name = folder.name
                        state.renameFolder = true
                    },
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(22.dp))
            val chunks = folder.apps.chunked(9)
            val pager = rememberPagerState { chunks.size }
            Box(
                Modifier
                    .width(boxW)
                    .clip(RoundedCornerShape(38.dp))
                    .background(pal.folderPanel)
                    .noRippleClickable { },
            ) {
                HorizontalPager(pager, Modifier.fillMaxWidth()) { p ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 10.dp)) {
                        chunks[p].chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                row.forEach { key ->
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        state.apps[key]?.let { app ->
                                            TappableAppIcon(
                                                state, app, icon, MenuSource.Folder(folder.id),
                                                labelColor = pal.text, labelShadow = false,
                                                onLaunched = { state.openFolderId = null },
                                            )
                                        }
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        if (chunks[p].size <= 6) Spacer(Modifier.height((icon.value + 34).dp * ((9 - chunks[p].size.coerceAtLeast(1)) / 3)))
                    }
                }
            }
            if (chunks.size > 1) {
                Spacer(Modifier.height(12.dp))
                PageDots(chunks.size, pager.currentPage)
            }
        }
    }
}

@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { i ->
            Box(
                Modifier.size(7.dp).clip(CircleShape)
                    .background(if (i == current) Color.White else Color.White.copy(alpha = 0.35f)),
            )
        }
    }
}

// ------------------------------------------------------------------ Context menu (Haptic Touch)

private data class MenuEntry(
    val label: String,
    val icon: ImageVector? = null,
    val bitmap: ImageBitmap? = null,
    val destructive: Boolean = false,
    val groupEnd: Boolean = false,
    val action: () -> Unit,
)

@Composable
fun ContextMenuOverlay(state: LauncherState, cm: com.zlauncher.ios.ContextMenuState) {
    val pal = palette()
    val density = LocalDensity.current
    val item = cm.item
    val app = (item as? AppItem)?.let { state.apps[it.appKey] }
    val shortcuts by produceState(emptyList<Pair<android.content.pm.ShortcutInfo, ImageBitmap?>>(), app?.key) {
        if (app != null) value = withContext(Dispatchers.IO) {
            state.repo.shortcuts(app).map { it to state.repo.shortcutIcon(it) }
        }
    }
    fun close() {
        state.contextMenu = null
    }

    val entries = buildList {
        when (item) {
            is AppItem -> {
                shortcuts.forEachIndexed { i, (s, bmp) ->
                    add(
                        MenuEntry(
                            (s.shortLabel ?: s.longLabel ?: "").toString(), bitmap = bmp,
                            groupEnd = i == shortcuts.lastIndex,
                        ) { close(); state.repo.startShortcut(s) },
                    )
                }
                if (app != null) {
                    val src = cm.source
                    if (src is MenuSource.Folder) {
                        add(MenuEntry("Remover da Pasta", Icons.Default.ExitToApp) { close(); state.removeFromFolder(src.folderId, app.key) })
                    }
                    if (src == MenuSource.Library && !state.isOnHome(app.key)) {
                        add(MenuEntry("Adicionar à Tela de Início", Icons.Default.Add) { close(); state.addToHome(app.key) })
                    }
                    add(MenuEntry("Compartilhar App", Icons.Default.Share) { close(); state.shareApp(app) })
                    if (src != MenuSource.Library) {
                        add(MenuEntry("Editar Tela de Início", Icons.Default.Edit) {
                            close(); state.openFolderId = null; state.enterEdit()
                        })
                    }
                    add(MenuEntry("Informações do App", Icons.Default.Info) { close(); state.repo.openAppInfo(app) })
                    add(MenuEntry("Remover App", Icons.Default.Delete, destructive = true) {
                        close()
                        state.removeRequest = RemoveRequest(item, fromLibrary = src != MenuSource.Home || !state.isOnHome(app.key))
                    })
                }
            }
            is FolderItem -> {
                add(MenuEntry("Renomear", Icons.Default.Edit) { close(); state.openFolderId = item.id; state.renameFolder = true })
                add(MenuEntry("Editar Tela de Início", Icons.Default.Edit) { close(); state.enterEdit() })
                add(MenuEntry("Remover Pasta", Icons.Default.Delete, destructive = true) {
                    close(); state.removeRequest = RemoveRequest(item, false)
                })
            }
            is WidgetItem -> {
                add(MenuEntry("Editar Tela de Início", Icons.Default.Edit) { close(); state.enterEdit() })
                add(MenuEntry("Remover Widget", Icons.Default.Delete, destructive = true) {
                    close(); state.removeRequest = RemoveRequest(item, false)
                })
            }
            is Placeholder -> Unit
        }
    }

    Box(Modifier.fillMaxSize().pointerTapToDismiss { close() }) {
        // lifted item
        with(density) {
            Box(
                Modifier
                    .offset { IntOffset(cm.rect.left.roundToInt(), cm.rect.top.roundToInt()) }
                    .size(cm.rect.width.toDp(), cm.rect.height.toDp())
                    .graphicsLayer { scaleX = 1.06f; scaleY = 1.06f },
            ) {
                ItemVisual(state, item, cm.rect.width.toDp(), cm.rect.height.toDp(), interactive = false)
            }
        }
        val menuW = 250.dp
        MenuPlacement(anchor = cm.rect, gap = with(density) { 14.dp.toPx() }) {
            Column(
                Modifier
                    .width(menuW)
                    .shadow(24.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black.copy(alpha = 0.3f))
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.menu)
                    .noRippleClickable { },
            ) {
                entries.forEachIndexed { i, e ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(onClick = e.action)
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            e.label, Modifier.weight(1f),
                            color = if (e.destructive) IOS.Red else pal.text,
                            fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        when {
                            e.bitmap != null -> Image(e.bitmap, null, Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)))
                            e.icon != null -> Icon(e.icon, null, tint = if (e.destructive) IOS.Red else pal.text, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (i < entries.lastIndex) {
                        if (e.groupEnd) {
                            Box(Modifier.fillMaxWidth().height(8.dp).background(pal.separator.copy(alpha = 0.12f)))
                        } else {
                            HorizontalDivider(thickness = 0.5.dp, color = pal.separator)
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.pointerTapToDismiss(onTap: () -> Unit): Modifier =
    this.then(Modifier.noRippleClickable(onTap))

/** Places the menu below the anchor (or above, when there's no room), aligned to its side of the screen. */
@Composable
private fun MenuPlacement(anchor: Rect, gap: Float, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val p = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val margin = 16.dp.roundToPx()
        val x = (if (anchor.center.x < w / 2) anchor.left else anchor.right - p.width)
            .roundToInt().coerceIn(margin, (w - p.width - margin).coerceAtLeast(margin))
        val below = anchor.bottom + gap
        val y = if (below + p.height < h - margin * 3) below.roundToInt()
        else (anchor.top - gap - p.height).roundToInt().coerceAtLeast(margin * 3)
        layout(w, h) { p.place(x, y) }
    }
}

// ------------------------------------------------------------------ iOS Alert

data class AlertButton(val label: String, val destructive: Boolean = false, val bold: Boolean = false, val onClick: () -> Unit)

@Composable
fun IosAlert(title: String, message: String?, buttons: List<AlertButton>, onDismiss: () -> Unit) {
    val pal = palette()
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)).noRippleClickable(onDismiss)) {
        Column(
            Modifier
                .align(Alignment.Center)
                .width(270.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(pal.alert)
                .noRippleClickable { },
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                if (message != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(message, color = pal.text, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }
            buttons.forEach { b ->
                HorizontalDivider(thickness = 0.5.dp, color = pal.separator)
                Text(
                    b.label,
                    color = if (b.destructive) IOS.Red else pal.blue,
                    fontSize = 17.sp,
                    fontWeight = if (b.bold) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = b.onClick).padding(vertical = 11.dp),
                )
            }
        }
    }
}

@Composable
fun RemoveAlert(state: LauncherState, req: RemoveRequest) {
    val dismiss = { state.removeRequest = null }
    when (val item = req.item) {
        is AppItem -> {
            val app = state.apps[item.appKey] ?: return
            val buttons = buildList {
                if (!app.isSystem) add(AlertButton("Apagar App", destructive = true) { dismiss(); state.uninstall(app) })
                if (!req.fromLibrary) {
                    add(AlertButton("Remover da Tela de Início") { dismiss(); state.removeFromHome(item) })
                }
                add(AlertButton("Cancelar", bold = true) { dismiss() })
            }
            IosAlert(
                "Remover “${app.label}”?",
                if (req.fromLibrary) "Apagar este app também apagará seus dados."
                else "Remover da Tela de Início manterá o app na Biblioteca de Apps.",
                buttons, dismiss,
            )
        }
        is FolderItem -> IosAlert(
            "Remover Pasta “${item.name}”?",
            "Os apps desta pasta serão movidos para a Biblioteca de Apps.",
            listOf(
                AlertButton("Remover da Tela de Início", destructive = true) { dismiss(); state.removeFromHome(item) },
                AlertButton("Cancelar", bold = true) { dismiss() },
            ),
            dismiss,
        )
        is WidgetItem -> IosAlert(
            "Remover “${item.kind.title}”?",
            "Remover este widget não apagará nenhum dado.",
            listOf(
                AlertButton("Remover", destructive = true) { dismiss(); state.removeFromHome(item) },
                AlertButton("Cancelar", bold = true) { dismiss() },
            ),
            dismiss,
        )
        is Placeholder -> Unit
    }
}

// ------------------------------------------------------------------ Sheets

@Composable
fun IosSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val pal = palette()
    Box(Modifier.fillMaxSize().noRippleClickable(onDismiss)) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(pal.groupedBg)
                .noRippleClickable { }
                .navigationBarsPadding(),
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(36.dp, 5.dp).clip(CircleShape).background(pal.separator))
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(title, Modifier.align(Alignment.Center), color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "OK", Modifier.align(Alignment.CenterEnd).noRippleClickable(onDismiss),
                    color = pal.blue, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            content()
        }
    }
}

val SheetEnter = slideInVertically { it } + fadeIn()
val SheetExit = slideOutVertically { it } + fadeOut()

@Composable
private fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    val pal = palette()
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.cell),
        content = content,
    )
}

@Composable
private fun SettingRow(title: String, value: String? = null, color: Color? = null, icon: ImageVector? = null, iconBg: Color = IOS.Gray, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val pal = palette()
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(29.dp).clip(RoundedCornerShape(7.dp)).background(iconBg), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(14.dp))
        }
        Text(title, Modifier.weight(1f), color = color ?: pal.text, fontSize = 17.sp)
        if (value != null) Text(value, color = pal.secondaryText, fontSize = 17.sp)
        if (trailing != null) trailing()
        else if (onClick != null && color == null) Text("  ›", color = pal.secondaryText, fontSize = 20.sp)
    }
}

@Composable
private fun SectionHeader(text: String) {
    val pal = palette()
    Text(
        text.uppercase(), color = pal.secondaryText, fontSize = 13.sp,
        modifier = Modifier.padding(start = 32.dp, top = 22.dp, bottom = 6.dp),
    )
}

@Composable
private fun Footer(text: String) {
    val pal = palette()
    Text(text, color = pal.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 6.dp))
}

@Composable
private fun Sep() {
    val pal = palette()
    HorizontalDivider(Modifier.padding(start = 59.dp), 0.5.dp, pal.separator)
}

@Composable
fun SettingsSheet(state: LauncherState) {
    val pal = palette()
    val ccOn by com.zlauncher.ios.EdgeService.running.collectAsState()
    IosSheet("Ajustes", onDismiss = { state.showSettings = false }) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Spacer(Modifier.height(8.dp))
                GroupCard {
                    SettingRow("Launcher Padrão", if (state.isDefaultLauncher) "Ativo" else "Desativado", icon = Icons.Rounded.Home, iconBg = IOS.Blue) {
                        state.requestDefaultLauncher()
                    }
                }
                Footer("Defina o Z Launcher como padrão para que o botão de início traga você de volta para cá.")
            }
            item {
                SectionHeader("Central de Controle e Notificações")
                GroupCard {
                    SettingRow("Deslizar do Topo em Qualquer App", if (ccOn) "Ativo" else "Desativado", icon = Icons.Rounded.ToggleOn, iconBg = IOS.Gray) {
                        state.openAccessibilitySettings()
                    }
                    Sep()
                    SettingRow("Acesso às Notificações", if (state.badgeAccess) "Ativo" else "Desativado", icon = Icons.Rounded.Notifications, iconBg = IOS.Red) {
                        state.openBadgeSettings()
                    }
                    Sep()
                    SettingRow("Brilho e Rotação", if (state.canWriteSettings) "Permitido" else "Não Permitido", icon = Icons.Rounded.LightMode, iconBg = IOS.Blue) {
                        state.openWriteSettings()
                    }
                }
                Footer("Deslize do canto superior esquerdo para a Central de Notificações e do canto superior direito para a Central de Controle. Ative \"Z Launcher\" em Acessibilidade › Apps instalados. Se o Android bloquear (\"configuração restrita\"), abra Informações do App › ⋮ › Permitir configurações restritas.")
            }
            item {
                SectionHeader("Tela de Início")
                GroupCard {
                    SettingRow("Personalizar Ícones", state.iconStyle.title, icon = Icons.Rounded.Palette, iconBg = IOS.Orange) {
                        state.showSettings = false
                        state.editMode = true
                        state.customizeOpen = true
                    }
                    Sep()
                    SettingRow("Ícones Grandes", icon = Icons.Rounded.ZoomIn, iconBg = Color(0xFF5856D6), trailing = {
                        IosSwitch(state.largeIcons) { state.updateLargeIcons(it) }
                    })
                    Sep()
                    SettingRow("Papel de Parede", icon = Icons.Rounded.Wallpaper, iconBg = Color(0xFF32ADE6)) { state.changeWallpaper() }
                    Sep()
                    SettingRow("Mostrar Botão Buscar", icon = Icons.Rounded.Search, iconBg = IOS.Gray, trailing = {
                        IosSwitch(state.showSearchPill) { state.updateShowSearchPill(it) }
                    })
                }
            }
            item {
                SectionHeader("Apps Baixados Recentemente")
                GroupCard {
                    SettingRow("Adicionar à Tela de Início", icon = Icons.Rounded.AddToHomeScreen, iconBg = IOS.Green, trailing = {
                        IosSwitch(state.addNewApps) { state.updateAddNewApps(it) }
                    })
                    Sep()
                    SettingRow("Somente Biblioteca de Apps", icon = Icons.Rounded.Apps, iconBg = IOS.Blue, trailing = {
                        IosSwitch(!state.addNewApps) { state.updateAddNewApps(!it) }
                    })
                }
            }
            item {
                SectionHeader("Redefinir")
                GroupCard {
                    SettingRow("Redefinir Layout da Tela de Início", color = IOS.Red) { state.resetConfirm = true }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    "Z Launcher iOS 2.0", color = pal.secondaryText, fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp), textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun WidgetGallery(state: LauncherState) {
    val pal = palette()
    IosSheet("Widgets", onDismiss = { state.showWidgetGallery = false }) {
        val cfg = LocalConfiguration.current
        val small: Dp = ((cfg.screenWidthDp - 64) / 2).coerceAtMost(170).dp
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            items(WidgetKind.entries.toList()) { kind ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(16.dp)).background(pal.cell).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(kind.title, color = pal.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(kind.description, color = pal.secondaryText, fontSize = 15.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    val w = if (kind.spanX == 4) small * 2 + 16.dp else small
                    WidgetView(
                        state, kind,
                        Modifier.size(w, small).shadow(10.dp, WidgetShape).border(0.5.dp, pal.separator, WidgetShape),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.clip(CircleShape).background(pal.blue).clickable { state.addWidget(kind) }
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Adicionar Widget", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ App Library category

@Composable
fun LibraryGroupOverlay(state: LauncherState, group: com.zlauncher.ios.LibraryGroup) {
    val pal = palette()
    val cfg = LocalConfiguration.current
    val icon = (cfg.screenWidthDp * 0.155f).dp
    Box(Modifier.fillMaxSize().noRippleClickable { state.libraryGroup = null }.statusBarsPadding()) {
        Column(
            Modifier.align(Alignment.Center).padding(bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(group.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(18.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .width((cfg.screenWidthDp * 0.86f).dp)
                    .heightIn(max = (cfg.screenHeightDp * 0.62f).dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(pal.folderPanel)
                    .noRippleClickable { },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            ) {
                items(group.apps, key = { it.key }) { app ->
                    Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        TappableAppIcon(
                            state, app, icon, MenuSource.Library,
                            labelColor = pal.text, labelShadow = false,
                            onLaunched = { state.libraryGroup = null },
                        )
                    }
                }
            }
        }
    }
}
