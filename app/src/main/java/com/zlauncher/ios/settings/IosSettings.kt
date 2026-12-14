@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.zlauncher.ios.settings

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.BadgeService
import com.zlauncher.ios.EdgeService
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.centers.LockWallpaper
import com.zlauncher.ios.centers.Sys
import com.zlauncher.ios.update.UpdateStatus
import com.zlauncher.ios.update.Updater
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.zlauncher.ios.ui.IOS
import com.zlauncher.ios.ui.IosStatusBar
import com.zlauncher.ios.ui.IosSwitch
import com.zlauncher.ios.ui.Palette
import com.zlauncher.ios.ui.PtBr
import com.zlauncher.ios.ui.noRippleClickable
import com.zlauncher.ios.ui.palette
import com.zlauncher.ios.ui.rememberNow
import java.text.SimpleDateFormat
import java.util.Date

private val Indigo = Color(0xFF5856D6)
private val Pink = Color(0xFFFF2D55)
private val Cyan = Color(0xFF32ADE6)
private val Teal = Color(0xFF30B0C7)

private data class Entry(
    val title: String,
    val icon: ImageVector,
    val color: Color,
    val value: String? = null,
    val action: () -> Unit,
)

/** Full-screen "Ajustes" app in the iOS 18 style, with page navigation. */
@Composable
fun IosSettings(state: LauncherState) {
    val pal = palette()
    val stack = state.settingsStack.toList()
    Box(Modifier.fillMaxSize().background(pal.groupedBg).noRippleClickable { }) {
        AnimatedContent(
            targetState = stack,
            transitionSpec = {
                if (targetState.size >= initialState.size) {
                    (slideInHorizontally(tween(320)) { it } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(320)) { -it / 3 } + fadeOut(tween(250)))
                } else {
                    (slideInHorizontally(tween(320)) { -it / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(320)) { it } + fadeOut(tween(250)))
                }
            },
            label = "settings",
        ) { s ->
            val route = s.last()
            val back = if (s.size > 1) titleOf(s[s.size - 2]) else null
            when (route) {
                "main" -> MainPage(state)
                else -> SubPage(state, route, back)
            }
        }
    }
}

private fun titleOf(route: String) = when (route) {
    "main" -> "Ajustes"
    "launcher" -> "Z Launcher"
    "general" -> "Geral"
    "about" -> "Sobre"
    "control" -> "Central de Controle"
    "display" -> "Tela e Brilho"
    "home" -> "Tela de Início e Biblioteca de Apps"
    "wallpaper" -> "Fundo de Tela"
    "notifications" -> "Notificações"
    "focus" -> "Foco"
    "update" -> "Atualização de Software"
    else -> ""
}

// ------------------------------------------------------------------ building blocks

@Composable
private fun StatusArea(pal: Palette) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val h = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(this).toDp() }
    IosStatusBar(h, color = pal.text)
}

@Composable
private fun NavBar(title: String, back: String?, pal: Palette, showTitle: Boolean, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 8.dp)) {
        if (back != null) {
            Row(
                Modifier.align(Alignment.CenterStart).noRippleClickable(onBack).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, null, tint = pal.blue, modifier = Modifier.size(22.dp))
                Text(back, color = pal.blue, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(110.dp))
            }
        }
        if (showTitle) {
            Text(
                title, color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 110.dp),
            )
        }
    }
}

@Composable
private fun Group(pal: Palette, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.cell),
        content = content,
    )
}

@Composable
private fun IconSquare(icon: ImageVector, color: Color, size: Dp = 29.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.24f)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.66f))
    }
}

@Composable
private fun Cell(
    pal: Palette,
    title: String,
    icon: ImageVector? = null,
    color: Color = IOS.Gray,
    value: String? = null,
    subtitle: String? = null,
    titleColor: Color? = null,
    chevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 46.dp)
            .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconSquare(icon, color)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor ?: pal.text, fontSize = 17.sp)
            if (subtitle != null) Text(subtitle, color = pal.secondaryText, fontSize = 13.sp)
        }
        if (value != null) {
            Text(value, color = pal.secondaryText, fontSize = 17.sp, maxLines = 1)
            Spacer(Modifier.width(4.dp))
        }
        when {
            trailing != null -> trailing()
            chevron && onClick != null -> Icon(Icons.Rounded.ChevronRight, null, tint = pal.secondaryText.copy(alpha = 0.5f), modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun Sep(pal: Palette, icon: Boolean = true) {
    HorizontalDivider(Modifier.padding(start = if (icon) 59.dp else 16.dp), 0.5.dp, pal.separator)
}

@Composable
private fun Header(pal: Palette, text: String) {
    Text(
        text.uppercase(PtBr), color = pal.secondaryText, fontSize = 13.sp,
        modifier = Modifier.padding(start = 32.dp, top = 22.dp, bottom = 7.dp),
    )
}

@Composable
private fun Footer(pal: Palette, text: String) {
    Text(text, color = pal.secondaryText, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 7.dp))
}

@Composable
private fun HeroCard(pal: Palette, icon: ImageVector, color: Color, title: String, text: String) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.cell).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconSquare(icon, color, 60.dp)
        Spacer(Modifier.height(12.dp))
        Text(title, color = pal.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(text, color = pal.text, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
    }
}

@Composable
private fun Check(pal: Palette, title: String, selected: Boolean, onClick: () -> Unit) {
    Cell(pal, title, chevron = false, trailing = {
        if (selected) Icon(Icons.Rounded.Check, null, tint = pal.blue, modifier = Modifier.size(22.dp))
    }, onClick = onClick)
}

// ------------------------------------------------------------------ main page

@Composable
private fun MainPage(state: LauncherState) {
    val pal = palette()
    val ctx = LocalContext.current
    val tick = rememberNow(2000)
    val wifi = remember(tick) { Sys.wifiOn(ctx) }
    val bt = remember(tick) { Sys.btOn(ctx) }
    val airplane = remember(tick) { Sys.airplaneOn(ctx) }
    val dnd by BadgeService.dnd.collectAsState()
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 120 } }
    val open: (String) -> Unit = { state.settingsPush(it) }
    val sys: (Intent) -> Unit = { state.startSafe(it) }

    val groups: List<List<Entry>> = listOf(
        listOf(
            Entry("Modo Avião", Icons.Rounded.AirplanemodeActive, IOS.Orange, if (airplane) "Sim" else "Não") { sys(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) },
            Entry("Wi‑Fi", Icons.Rounded.Wifi, IOS.Blue, if (wifi) "Conectado" else "Desligado") { sys(Intent(Settings.ACTION_WIFI_SETTINGS)) },
            Entry("Bluetooth", Icons.Rounded.Bluetooth, IOS.Blue, if (bt) "Ativado" else "Desativado") { sys(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
            Entry("Celular", Icons.Rounded.SignalCellularAlt, IOS.Green) { sys(Intent(Settings.ACTION_WIRELESS_SETTINGS)) },
            Entry("Ponto de Acesso Pessoal", Icons.Rounded.WifiTethering, IOS.Green) { sys(Intent(Settings.ACTION_WIRELESS_SETTINGS)) },
            Entry("Bateria", Icons.Rounded.BatteryFull, IOS.Green) { sys(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) },
        ),
        listOf(
            Entry("Geral", Icons.Rounded.Settings, IOS.Gray, if (Updater.status.value is UpdateStatus.Available) "1" else null) { open("general") },
            Entry("Acessibilidade", Icons.Rounded.AccessibilityNew, IOS.Blue) { sys(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            Entry("Central de Controle", Icons.Rounded.ToggleOn, IOS.Gray) { open("control") },
            Entry("Tela e Brilho", Icons.Rounded.LightMode, IOS.Blue) { open("display") },
            Entry("Tela de Início e Biblioteca de Apps", Icons.Rounded.Dashboard, Indigo) { open("home") },
            Entry("Busca", Icons.Rounded.Search, IOS.Gray) { state.showSettings = false; state.spotlightOpen = true },
            Entry("Fundo de Tela", Icons.Rounded.Wallpaper, Cyan) { open("wallpaper") },
        ),
        listOf(
            Entry("Notificações", Icons.Rounded.Notifications, IOS.Red) { open("notifications") },
            Entry("Sons e Vibração", Icons.AutoMirrored.Rounded.VolumeUp, Pink) { sys(Intent(Settings.ACTION_SOUND_SETTINGS)) },
            Entry("Foco", Icons.Rounded.DarkMode, Indigo, if (dnd) "Ativado" else null) { open("focus") },
            Entry("Tempo de Uso", Icons.Rounded.Schedule, Indigo) { sys(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
        ),
        listOf(
            Entry("Código e Biometria", Icons.Rounded.Fingerprint, IOS.Red) { sys(Intent(Settings.ACTION_SECURITY_SETTINGS)) },
            Entry("Privacidade e Segurança", Icons.Rounded.PanTool, IOS.Blue) { sys(Intent(Settings.ACTION_PRIVACY_SETTINGS)) },
        ),
        listOf(
            Entry("Apps", Icons.Rounded.Apps, Indigo) { sys(Intent(Settings.ACTION_APPLICATION_SETTINGS)) },
            Entry("Apps Padrão", Icons.Rounded.Apps, IOS.Gray) { sys(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) },
            Entry("Contas e Senhas", Icons.Rounded.ManageAccounts, IOS.Gray) { sys(Intent(Settings.ACTION_SYNC_SETTINGS)) },
        ),
    )

    Column(Modifier.fillMaxSize()) {
        StatusArea(pal)
        Box(Modifier.fillMaxWidth().height(44.dp)) {
            if (scrolled) Text("Ajustes", color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center))
            Text(
                "OK", color = pal.blue, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).noRippleClickable { state.showSettings = false },
            )
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                Text("Ajustes", color = pal.text, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
                SearchBar(pal, query) { query = it }
                Spacer(Modifier.height(18.dp))
            }
            if (query.isNotBlank()) {
                val q = query.trim().lowercase(PtBr)
                val hits = groups.flatten().filter { it.title.lowercase(PtBr).contains(q) }
                item {
                    if (hits.isEmpty()) {
                        Text("Nenhum Resultado", color = pal.secondaryText, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().padding(top = 40.dp), textAlign = TextAlign.Center)
                    } else Group(pal) {
                        hits.forEachIndexed { i, e ->
                            if (i > 0) Sep(pal)
                            Cell(pal, e.title, e.icon, e.color, e.value, onClick = e.action)
                        }
                    }
                }
            } else {
                item {
                    Group(pal) {
                        Row(
                            Modifier.fillMaxWidth().clickable { open("launcher") }.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(60.dp).clip(CircleShape)
                                    .background(Brush.verticalGradient(listOf(Color(0xFFA2A7B0), Color(0xFF7D828C)))),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(40.dp)) }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Z Launcher", color = pal.text, fontSize = 22.sp)
                                Text("Launcher padrão, Acessibilidade, Notificações e mais", color = pal.text, fontSize = 13.sp)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = pal.secondaryText.copy(alpha = 0.5f))
                        }
                    }
                    val upd by Updater.status.collectAsState()
                    val av = upd as? UpdateStatus.Available
                    if (av != null) {
                        Spacer(Modifier.height(18.dp))
                        Group(pal) {
                            Cell(pal, "Atualização de Software Disponível", subtitle = "Z Launcher iOS ${av.release.version}", trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(22.dp).clip(CircleShape).background(IOS.Red), contentAlignment = Alignment.Center) {
                                        Text("1", color = Color.White, fontSize = 13.sp)
                                    }
                                    Icon(Icons.Rounded.ChevronRight, null, tint = pal.secondaryText.copy(alpha = 0.5f), modifier = Modifier.size(24.dp))
                                }
                            }) { open("update") }
                        }
                    }
                    if (!state.isDefaultLauncher || (!state.isLite && !state.badgeAccess)) {
                        Spacer(Modifier.height(18.dp))
                        Group(pal) {
                            Cell(pal, "Concluir a Configuração do Z Launcher", value = null, titleColor = pal.text, trailing = {
                                Box(Modifier.size(22.dp).clip(CircleShape).background(IOS.Red), contentAlignment = Alignment.Center) {
                                    Text("1", color = Color.White, fontSize = 13.sp)
                                }
                            }) { open("launcher") }
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                }
                groups.forEach { g ->
                    item {
                        Group(pal) {
                            g.forEachIndexed { i, e ->
                                if (i > 0) Sep(pal)
                                Cell(pal, e.title, e.icon, e.color, e.value, onClick = e.action)
                            }
                        }
                        Spacer(Modifier.height(26.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchBar(pal: Palette, value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp))
            .background(if (pal.dark) Color(0xFF1C1C1E) else Color(0x1F767680)).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = pal.secondaryText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Buscar", color = pal.secondaryText, fontSize = 17.sp)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(color = pal.text, fontSize = 17.sp), cursorBrush = SolidColor(pal.blue),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isEmpty()) Icon(Icons.Rounded.Mic, null, tint = pal.secondaryText, modifier = Modifier.size(20.dp))
        else Icon(Icons.Rounded.Close, null, tint = pal.secondaryText, modifier = Modifier.size(18.dp).noRippleClickable { onChange("") })
    }
}

// ------------------------------------------------------------------ sub pages

@Composable
private fun SubPage(state: LauncherState, route: String, back: String?) {
    val pal = palette()
    val listState = rememberLazyListState()
    val title = titleOf(route)
    Column(Modifier.fillMaxSize()) {
        StatusArea(pal)
        NavBar(title, back, pal, showTitle = true) { state.settingsBack() }
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)) {
            when (route) {
                "launcher" -> launcherPage(state, pal)
                "general" -> generalPage(state, pal)
                "about" -> aboutPage(pal)
                "control" -> controlPage(state, pal)
                "display" -> displayPage(state, pal)
                "home" -> homePage(state, pal)
                "wallpaper" -> wallpaperPage(state, pal)
                "notifications" -> notificationsPage(state, pal)
                "focus" -> focusPage(state, pal)
                "update" -> updatePage(pal)
            }
        }
    }
}

private fun LazyListScope.launcherPage(state: LauncherState, pal: Palette) {
    item {
        HeroCard(pal, Icons.Rounded.Home, IOS.Blue, "Z Launcher", "Permissões para a Tela de Início, a Central de Controle, as notificações e a tela bloqueada funcionarem como no iPhone.")
        Spacer(Modifier.height(26.dp))
    }
    item {
        val cc by EdgeService.running.collectAsState()
        Group(pal) {
            Cell(pal, "Edição", value = if (state.isLite) "Lite" else "Completa", chevron = false)
        }
        if (state.isLite) {
            Footer(pal, "A edição Lite não usa Acessibilidade nem Acesso às Notificações, por isso instala direto pelo celular. A Central de Notificações, a Tela Bloqueada e as centrais em outros apps são da edição Completa, que deve ser instalada pelo computador.")
        }
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Launcher Padrão", Icons.Rounded.Home, IOS.Blue, if (state.isDefaultLauncher) "Ativo" else "Desativado") { state.requestDefaultLauncher() }
            Sep(pal)
            Cell(pal, "Deslizar do Topo (Acessibilidade)", Icons.Rounded.ToggleOn, IOS.Gray, if (state.isLite) "Edição Completa" else if (cc) "Ativo" else "Desativado") { state.openAccessibilitySettings() }
            Sep(pal)
            Cell(pal, "Acesso às Notificações", Icons.Rounded.Notifications, IOS.Red, if (state.isLite) "Edição Completa" else if (state.badgeAccess) "Ativo" else "Desativado") { state.openBadgeSettings() }
            Sep(pal)
            Cell(pal, "Modificar Ajustes do Sistema", Icons.Rounded.LightMode, IOS.Blue, if (state.canWriteSettings) "Permitido" else "Não") { state.openWriteSettings() }
        }
        Footer(pal, "A Acessibilidade permite abrir a Central de Notificações (canto superior esquerdo) e a Central de Controle (canto superior direito) em qualquer app, e mostrar a Tela Bloqueada estilo iOS. Se o Android disser \"configuração restrita\", abra Informações do App › ⋮ › Permitir configurações restritas.")
    }
}

private fun LazyListScope.generalPage(state: LauncherState, pal: Palette) {
    item {
        HeroCard(pal, Icons.Rounded.Settings, IOS.Gray, "Geral", "Gerencie o aparelho: atualizações de software, armazenamento, idioma, data e hora e mais.")
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Sobre", Icons.Rounded.Info, IOS.Gray) { state.settingsPush("about") }
            Sep(pal)
            Cell(pal, "Atualização de Software", Icons.Rounded.SystemUpdate, IOS.Gray) { state.settingsPush("update") }
            Sep(pal)
            Cell(pal, "Atualização do Android", Icons.Rounded.SystemUpdate, IOS.Gray) { state.startSafe(Intent("android.settings.SYSTEM_UPDATE_SETTINGS")) }
        }
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Armazenamento", Icons.Rounded.Storage, IOS.Gray) { state.startSafe(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
            Sep(pal)
            Cell(pal, "Data e Hora", Icons.Rounded.Schedule, IOS.Blue) { state.startSafe(Intent(Settings.ACTION_DATE_SETTINGS)) }
            Sep(pal)
            Cell(pal, "Teclado", Icons.Rounded.Keyboard, IOS.Gray) { state.startSafe(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            Sep(pal)
            Cell(pal, "Idioma e Região", Icons.Rounded.Language, IOS.Blue) { state.startSafe(Intent(Settings.ACTION_LOCALE_SETTINGS)) }
        }
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Transferir ou Redefinir", chevron = true) { state.startSafe(Intent(Settings.ACTION_SETTINGS)) }
            Sep(pal, icon = false)
            Cell(pal, "Desligar", titleColor = pal.blue, chevron = false, icon = null, onClick = {
                val s = EdgeService.instance
                if (s != null) s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
                else state.openAccessibilitySettings()
            })
        }
    }
}

private fun LazyListScope.aboutPage(pal: Palette) {
    item {
        val ctx = LocalContext.current
        val name = remember { Settings.Global.getString(ctx.contentResolver, "device_name") ?: Build.MODEL }
        val stat = remember { StatFs(Environment.getDataDirectory().path) }
        fun gb(b: Long) = String.format(PtBr, "%.0f GB", b / 1_000_000_000.0)
        Group(pal) {
            Cell(pal, "Nome", value = name, chevron = false)
            Sep(pal, false)
            Cell(pal, "Versão do Android", value = Build.VERSION.RELEASE, chevron = false)
            Sep(pal, false)
            Cell(pal, "Nome do Modelo", value = Build.MODEL, chevron = false)
            Sep(pal, false)
            Cell(pal, "Fabricante", value = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }, chevron = false)
        }
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Capacidade", value = gb(stat.totalBytes), chevron = false)
            Sep(pal, false)
            Cell(pal, "Disponível", value = gb(stat.availableBytes), chevron = false)
            Sep(pal, false)
            Cell(pal, "Z Launcher", value = "iOS 18 • 3.0", chevron = false)
        }
    }
}

private fun LazyListScope.controlPage(state: LauncherState, pal: Palette) {
    item {
        val cc by EdgeService.running.collectAsState()
        HeroCard(pal, Icons.Rounded.ToggleOn, IOS.Gray, "Central de Controle", "Deslize para baixo a partir do canto superior direito para abrir a Central de Controle. Do canto superior esquerdo, abra a Central de Notificações.")
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Acesso em Apps", chevron = false, trailing = {
                IosSwitch(cc) { state.openAccessibilitySettings() }
            })
        }
        Footer(pal, "Permite abrir as centrais em qualquer app. Desativado, elas abrem apenas na Tela de Início.")
        Spacer(Modifier.height(8.dp))
        Group(pal) {
            Cell(pal, "Brilho e Rotação", Icons.Rounded.LightMode, IOS.Blue, if (state.canWriteSettings) "Permitido" else "Não Permitido") { state.openWriteSettings() }
            Sep(pal)
            Cell(pal, "Mídia, Foco e Notificações", Icons.Rounded.Notifications, IOS.Red, if (state.badgeAccess) "Permitido" else "Não Permitido") { state.openBadgeSettings() }
        }
    }
}

private fun LazyListScope.displayPage(state: LauncherState, pal: Palette) {
    item {
        val ctx = LocalContext.current
        val dark = pal.dark
        Header(pal, "Aparência")
        Group(pal) {
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                AppearanceOption(pal, "Claro", false, !dark) { state.startSafe(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
                AppearanceOption(pal, "Escuro", true, dark) { state.startSafe(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
            }
        }
        Header(pal, "Brilho")
        Group(pal) {
            var v by remember { mutableFloatStateOf(Sys.brightness(ctx)) }
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LightMode, null, tint = pal.secondaryText, modifier = Modifier.size(16.dp))
                androidx.compose.material3.Slider(
                    value = v,
                    onValueChange = {
                        if (Sys.canWrite(ctx)) {
                            v = it
                            Sys.setBrightness(ctx, it)
                        } else {
                            Toast.makeText(ctx, "Permita \"Modificar ajustes do sistema\"", Toast.LENGTH_SHORT).show()
                            state.openWriteSettings()
                        }
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = Color.White, activeTrackColor = pal.blue, inactiveTrackColor = pal.separator,
                    ),
                )
                Icon(Icons.Rounded.LightMode, null, tint = pal.secondaryText, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Bloqueio Automático") { state.startSafe(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
            Sep(pal, false)
            Cell(pal, "Tamanho do Texto") { state.startSafe(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
        }
    }
}

@Composable
private fun AppearanceOption(pal: Palette, label: String, dark: Boolean, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.noRippleClickable(onClick)) {
        Box(
            Modifier.size(78.dp, 150.dp).clip(RoundedCornerShape(14.dp))
                .background(if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7))
                .border(1.dp, pal.separator, RoundedCornerShape(14.dp)),
        ) {
            Text("9:41", color = if (dark) Color.White else Color.Black, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp))
            Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(if (dark) Color(0xFF3A3A3C) else Color(0xFFD1D1D6))) }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = pal.text, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(if (selected) pal.blue else Color.Transparent)
                .border(1.5.dp, if (selected) pal.blue else pal.separator, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
    }
}

private fun LazyListScope.homePage(state: LauncherState, pal: Palette) {
    item {
        Header(pal, "Apps Recém-Baixados")
        Group(pal) {
            Check(pal, "Adicionar à Tela de Início", state.addNewApps) { state.updateAddNewApps(true) }
            Sep(pal, false)
            Check(pal, "Somente na Biblioteca de Apps", !state.addNewApps) { state.updateAddNewApps(false) }
        }
        Footer(pal, "Os apps que você baixar podem ser mostrados na Tela de Início ou só na Biblioteca de Apps.")
        Header(pal, "Tela de Início")
        Group(pal) {
            Cell(pal, "Mostrar na Tela de Início: Buscar", chevron = false, trailing = {
                IosSwitch(state.showSearchPill) { state.updateShowSearchPill(it) }
            })
            Sep(pal, false)
            Cell(pal, "Ícones Grandes", chevron = false, trailing = {
                IosSwitch(state.largeIcons) { state.updateLargeIcons(it) }
            })
            Sep(pal, false)
            Cell(pal, "Aparência dos Ícones", value = state.iconStyle.title) {
                state.showSettings = false
                state.editMode = true
                state.customizeOpen = true
            }
        }
        Footer(pal, "Toque e mantenha pressionada a Tela de Início e escolha Editar › Personalizar para mudar os ícones para Escuro, Claro ou Colorido.")
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Redefinir Layout da Tela de Início", titleColor = IOS.Red, chevron = false) {
                state.showSettings = false
                state.resetConfirm = true
            }
        }
    }
}

private fun LazyListScope.wallpaperPage(state: LauncherState, pal: Palette) {
    item {
        val ctx = LocalContext.current
        val wp = remember(state.lockWallpaperVersion) { LockWallpaper.load(ctx) }
        val now = rememberNow(60_000)
        Header(pal, "Fundo de Tela Atual")
        Group(pal) {
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(120.dp, 250.dp).clip(RoundedCornerShape(18.dp)).background(LockWallpaper.DefaultBrush)) {
                        if (wp != null) Image(wp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Column(Modifier.align(Alignment.TopCenter).padding(top = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(SimpleDateFormat("EEE, d 'de' MMM", PtBr).format(Date(now)), color = Color.White, fontSize = 8.sp)
                            Text(SimpleDateFormat("H:mm", PtBr).format(Date(now)), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Personalizar", color = pal.blue, fontSize = 15.sp, modifier = Modifier.noRippleClickable { state.pickLockWallpaper() })
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(120.dp, 250.dp).clip(RoundedCornerShape(18.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF26324F), Color(0xFF101522)))),
                    ) {
                        Column(Modifier.align(Alignment.TopCenter).padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            repeat(5) {
                                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    repeat(4) { Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.75f))) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Personalizar", color = pal.blue, fontSize = 15.sp, modifier = Modifier.noRippleClickable { state.changeWallpaper() })
                }
            }
            Sep(pal, false)
            Cell(pal, "+  Adicionar Novo Fundo", titleColor = pal.blue, chevron = false) { state.pickLockWallpaper() }
        }
        Header(pal, "Tela Bloqueada")
        Group(pal) {
            Cell(pal, "Tela Bloqueada estilo iOS", Icons.Rounded.Lock, IOS.Gray, chevron = false, trailing = {
                IosSwitch(state.iosLock) {
                    state.updateIosLock(it)
                    if (it && EdgeService.instance == null) state.openAccessibilitySettings()
                }
            })
        }
        Footer(pal, "Ao ligar a tela, mostra a Tela Bloqueada estilo iOS com relógio, widgets, notificações, lanterna e câmera. Deslize para cima para abrir. Se o aparelho tiver senha, o Android ainda pedirá a senha. Requer a Acessibilidade do Z Launcher.")
    }
}

private fun LazyListScope.notificationsPage(state: LauncherState, pal: Palette) {
    item {
        HeroCard(pal, Icons.Rounded.Notifications, IOS.Red, "Notificações", "Veja as notificações na Central de Notificações e na Tela Bloqueada, e os indicadores vermelhos nos ícones.")
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Acesso às Notificações", value = if (state.badgeAccess) "Ativo" else "Desativado") { state.openBadgeSettings() }
        }
        Header(pal, "Mostrar Pré-visualizações")
        Group(pal) {
            Check(pal, "Sempre", state.previews == "ALWAYS") { state.updatePreviews("ALWAYS") }
            Sep(pal, false)
            Check(pal, "Se Desbloqueado", state.previews == "UNLOCKED") { state.updatePreviews("UNLOCKED") }
            Sep(pal, false)
            Check(pal, "Nunca", state.previews == "NEVER") { state.updatePreviews("NEVER") }
        }
        Footer(pal, "Escolha quando o conteúdo das notificações aparece na Tela Bloqueada.")
        Spacer(Modifier.height(18.dp))
        Group(pal) {
            Cell(pal, "Ajustes de Notificações do Android") { state.startSafe(Intent("android.settings.NOTIFICATION_SETTINGS")) }
        }
    }
}

private fun LazyListScope.focusPage(state: LauncherState, pal: Palette) {
    item {
        val dnd by BadgeService.dnd.collectAsState()
        HeroCard(pal, Icons.Rounded.DarkMode, Indigo, "Foco", "O Foco silencia chamadas, alertas e notificações para você se concentrar.")
        Spacer(Modifier.height(26.dp))
        Group(pal) {
            Cell(pal, "Não Perturbe", Icons.Rounded.DarkMode, Indigo, chevron = false, trailing = {
                IosSwitch(dnd) { if (!BadgeService.setDnd(it)) state.openBadgeSettings() }
            })
            Sep(pal)
            Cell(pal, "Ajustes de Foco do Android", Icons.Rounded.Settings, IOS.Gray) { state.startSafe(Intent("android.settings.ZEN_MODE_SETTINGS")) }
        }
    }
}


// ------------------------------------------------------------------ Software Update

private fun LazyListScope.updatePage(pal: Palette) {
    item {
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        val status by Updater.status.collectAsState()
        LaunchedEffect(Unit) { Updater.check(force = true) }
        fun mb(b: Long) = String.format(PtBr, "%.1f MB", b / 1_048_576.0)

        Group(pal) {
            Cell(pal, "Verificar Atualizações", value = when (status) {
                UpdateStatus.Checking -> "Verificando…"
                else -> null
            }, chevron = false) { scope.launch { Updater.check(force = true) } }
        }
        Spacer(Modifier.height(30.dp))

        val release = when (val st = status) {
            is UpdateStatus.Available -> st.release
            is UpdateStatus.Downloading -> st.release
            is UpdateStatus.Installing -> st.release
            is UpdateStatus.Error -> st.release
            else -> null
        }
        when {
            status is UpdateStatus.Checking && release == null -> {
                Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    androidx.compose.material3.CircularProgressIndicator(color = pal.secondaryText, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Verificando Atualizações…", color = pal.secondaryText, fontSize = 15.sp)
                }
            }
            release == null -> {
                Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (status is UpdateStatus.Error) {
                        Text("Não Foi Possível Verificar", color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text((status as UpdateStatus.Error).message, color = pal.secondaryText, fontSize = 15.sp, textAlign = TextAlign.Center)
                    } else {
                        Text("Z Launcher iOS ${Updater.currentVersion}", color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("O Z Launcher iOS está atualizado", color = pal.secondaryText, fontSize = 15.sp)
                    }
                }
            }
            else -> {
                Column(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.cell).padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(58.dp).clip(RoundedCornerShape(14.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF5AC8FA), Color(0xFF0A60FF)))),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Home, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Z Launcher iOS ${release.version}", color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("Z Launcher", color = pal.secondaryText, fontSize = 15.sp)
                            if (release.sizeBytes > 0) Text(mb(release.sizeBytes), color = pal.secondaryText, fontSize = 15.sp)
                        }
                    }
                    if (release.notes.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Text(release.notes, color = pal.text, fontSize = 15.sp, lineHeight = 20.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Group(pal) {
                    when (val st = status) {
                        is UpdateStatus.Downloading -> Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { st.progress }, color = pal.blue, trackColor = pal.separator,
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (release.sizeBytes > 0) "Baixando… ${mb((release.sizeBytes * st.progress).toLong())} de ${mb(release.sizeBytes)}"
                                else "Baixando… ${(st.progress * 100).toInt()}%",
                                color = pal.secondaryText, fontSize = 13.sp,
                            )
                        }
                        is UpdateStatus.Installing -> Cell(pal, "Instalando…", chevron = false, titleColor = pal.secondaryText)
                        else -> Cell(pal, "Atualizar Agora", titleColor = pal.blue, chevron = false) {
                            if (!Updater.canInstall(ctx)) {
                                Toast.makeText(ctx, "Permita \"Instalar apps desconhecidos\" para o Z Launcher e toque de novo", Toast.LENGTH_LONG).show()
                                runCatching { ctx.startActivity(Updater.installPermissionIntent(ctx)) }
                            } else {
                                scope.launch { Updater.downloadAndInstall(ctx, release) }
                            }
                        }
                    }
                }
                if (status is UpdateStatus.Error) Footer(pal, (status as UpdateStatus.Error).message)
                else Footer(pal, "A atualização será baixada do GitHub e instalada por cima da versão atual. Seus ícones, pastas e ajustes são mantidos.")
            }
        }
        Spacer(Modifier.height(26.dp))
        Footer(pal, "Versão instalada: ${Updater.currentVersion}")
    }
}
