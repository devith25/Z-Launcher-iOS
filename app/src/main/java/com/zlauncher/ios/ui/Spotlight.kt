package com.zlauncher.ios.ui

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.Calc
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.MenuSource
import com.zlauncher.ios.model.AppInfo
import kotlinx.coroutines.delay
import java.text.Normalizer

fun String.fold(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace("\\p{M}".toRegex(), "").lowercase()

fun searchApps(apps: Collection<AppInfo>, q: String): List<AppInfo> {
    val f = q.trim().fold()
    if (f.isEmpty()) return emptyList()
    return apps.filter { a -> a.label.fold().contains(f) }
        .sortedWith(
            compareBy<AppInfo>(
                { if (it.label.fold().startsWith(f)) 0 else if (it.label.fold().split(' ').any { w -> w.startsWith(f) }) 1 else 2 },
                { it.label.length },
            ),
        )
}

@Composable
fun SpotlightOverlay(state: LauncherState) {
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val cfg = LocalConfiguration.current
    val icon = (cfg.screenWidthDp * 0.155f).dp

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { if (it) { keyboard?.hide(); focusManager.clearFocus() } }
    }
    val close = {
        keyboard?.hide()
        state.spotlightOpen = false
    }
    val webSearch = {
        val i = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q)
        try {
            state.startSafe(i)
        } catch (_: Exception) {
            state.startSafe(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))))
        }
        close()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.15f))
            .statusBarsPadding()
            .imePadding()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (total < -120f) close() }) { _, dy ->
                    total += dy
                }
            },
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchField(q, { q = it }, "Buscar", Modifier.weight(1f), focus, onSearch = { if (q.isNotBlank()) webSearch() })
            Spacer(Modifier.width(12.dp))
            Text("Cancelar", color = Color.White, fontSize = 17.sp, modifier = Modifier.noRippleClickable { close() })
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
            if (q.isBlank()) {
                item {
                    SectionTitle("Sugestões de Apps")
                    val sugg = (state.recents.mapNotNull { state.apps[it] } + state.apps.values)
                        .distinctBy { it.key }.take(8)
                    Column(
                        Modifier.padding(horizontal = 12.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.15f))
                            .padding(vertical = 14.dp),
                    ) {
                        sugg.chunked(4).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                row.forEach { app ->
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        TappableAppIcon(state, app, icon, MenuSource.Library, onLaunched = { state.spotlightOpen = false })
                                    }
                                }
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            } else {
                val calc = Calc.evaluate(q)
                if (calc != null) {
                    item {
                        SectionTitle("Calculadora")
                        Card {
                            Column(Modifier.padding(16.dp)) {
                                Text(q.trim(), color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp)
                                Text("= ${Calc.format(calc)}", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                            }
                        }
                    }
                }
                val results = searchApps(state.apps.values, q)
                if (results.isNotEmpty()) {
                    item {
                        SectionTitle("Melhor Resultado")
                        Card {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                TappableAppIcon(state, results[0], icon, MenuSource.Library, label = false, onLaunched = { state.spotlightOpen = false })
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(results[0].label, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Aplicativo", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                                }
                            }
                        }
                    }
                    if (results.size > 1) {
                        item { SectionTitle("Apps") }
                        item {
                            Card {
                                results.drop(1).take(10).forEachIndexed { i, app ->
                                    if (i > 0) HorizontalDivider(Modifier.padding(start = 66.dp), 0.5.dp, Color.White.copy(alpha = 0.15f))
                                    Row(
                                        Modifier.fillMaxWidth().clickable {
                                            state.launchApp(app.key, null)
                                            state.spotlightOpen = false
                                        }.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AppIconImage(state, app.key, 40.dp)
                                        Spacer(Modifier.width(14.dp))
                                        Text(app.label, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    SectionTitle("Buscar")
                    Card {
                        ActionRow(Icons.Default.Search, "Buscar na Web por “${q.trim()}”") { webSearch() }
                        HorizontalDivider(Modifier.padding(start = 52.dp), 0.5.dp, Color.White.copy(alpha = 0.15f))
                        ActionRow(Icons.Default.ShoppingCart, "Buscar na Play Store") {
                            state.startSafe(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(q))))
                            close()
                        }
                        HorizontalDivider(Modifier.padding(start = 52.dp), 0.5.dp, Color.White.copy(alpha = 0.15f))
                        ActionRow(Icons.Default.Settings, "Buscar em Ajustes") {
                            state.startSafe(Intent(Settings.ACTION_SETTINGS))
                            close()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.15f)),
        verticalArrangement = Arrangement.Top,
    ) { content() }
}

@Composable
private fun ActionRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
