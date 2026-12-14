package com.zlauncher.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.LibraryGroup
import com.zlauncher.ios.MenuSource
import com.zlauncher.ios.model.AppInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppLibraryPage(state: LauncherState) {
    if (state.librarySearch) LibrarySearch(state) else LibraryGrid(state)
}

@Composable
private fun LibraryGrid(state: LauncherState) {
    val cfg = LocalConfiguration.current
    val margin = 22.dp
    val gap = 20.dp
    val box = ((cfg.screenWidthDp.dp - margin * 2 - gap) / 2)
    val recentsSnapshot = state.recents.toList()
    val groups = remember(state.apps, recentsSnapshot) {
        val all = state.apps.values.toList()
        val out = ArrayList<LibraryGroup>()
        val sugg = (recentsSnapshot.mapNotNull { state.apps[it] } + all).distinctBy { it.key }.take(4)
        if (sugg.isNotEmpty()) out += LibraryGroup("Sugestões", sugg, expandable = false)
        val recent = all.filter { !it.isSystem }.sortedByDescending { it.installTime }.take(12)
        if (recent.isNotEmpty()) out += LibraryGroup("Adicionados Recentemente", recent)
        all.groupBy { it.category }.toList()
            .sortedByDescending { it.second.size }
            .forEach { (cat, apps) -> out += LibraryGroup(cat.title, apps.sortedBy { it.label.lowercase() }) }
        out
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 40.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(horizontal = margin).padding(top = 10.dp, bottom = 18.dp)) {
                FakeSearchBar("Biblioteca de Apps", Modifier.fillMaxWidth(), centered = true) { state.librarySearch = true }
            }
        }
        items(groups.chunked(2)) { row ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = margin).padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                row.forEach { LibraryBox(state, it, box) }
            }
        }
    }
}

@Composable
private fun LibraryBox(state: LauncherState, group: LibraryGroup, box: Dp) {
    val pad = box * 0.1f
    val big = (box - pad * 3) / 2
    val showCluster = group.expandable && group.apps.size > 4
    val bigApps = if (showCluster) group.apps.take(3) else group.apps.take(4)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(box)
                .clip(RoundedCornerShape(box * 0.2f))
                .background(Color.White.copy(alpha = 0.2f)),
        ) {
            bigApps.forEachIndexed { i, app ->
                TappableAppIcon(
                    state, app, big, MenuSource.Library, label = false,
                    modifier = Modifier.offset(x = pad + (big + pad) * (i % 2), y = pad + (big + pad) * (i / 2)),
                )
            }
            if (showCluster) {
                val miniGap = big * 0.1f
                val mini = (big - miniGap) / 2
                Box(
                    Modifier
                        .offset(x = pad * 2 + big, y = pad * 2 + big)
                        .size(big)
                        .clickable { state.libraryGroup = group },
                ) {
                    group.apps.drop(3).take(4).forEachIndexed { i, app ->
                        AppIconImage(
                            state, app.key, mini,
                            Modifier.offset(x = (mini + miniGap) * (i % 2), y = (mini + miniGap) * (i / 2)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            group.title, style = HomeLabelStyle.copy(fontSize = 12.sp),
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(box),
        )
    }
}

@Composable
private fun LibrarySearch(state: LauncherState) {
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        delay(100)
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    val apps = remember(state.apps, q) {
        if (q.isBlank()) state.apps.values.sortedBy { it.label.fold() } else searchApps(state.apps.values, q)
    }
    val sections: List<Pair<String, List<AppInfo>>> = remember(apps, q) {
        if (q.isNotBlank()) listOf("" to apps)
        else apps.groupBy { a ->
            val c = a.label.fold().firstOrNull()?.uppercaseChar() ?: '#'
            if (c.isLetter()) c.toString() else "#"
        }.toList()
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                SearchField(q, { q = it }, "Biblioteca de Apps", Modifier.weight(1f), focus)
                Spacer(Modifier.width(12.dp))
                Text("Cancelar", color = Color.White, fontSize = 17.sp, modifier = Modifier.noRippleClickable {
                    keyboard?.hide()
                    state.librarySearch = false
                })
            }
            Row(Modifier.fillMaxSize()) {
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = listState, contentPadding = PaddingValues(bottom = 40.dp)) {
                    sections.forEach { (letter, list) ->
                        if (letter.isNotEmpty()) {
                            item(key = "h_$letter") {
                                Text(
                                    letter, color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
                                )
                            }
                        }
                        items(list, key = { it.key }) { app ->
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TappableAppIcon(state, app, 42.dp, MenuSource.Library, label = false)
                                    Spacer(Modifier.width(14.dp))
                                    Text(
                                        app.label, color = Color.White, fontSize = 17.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).clickable { state.launchApp(app.key, null) },
                                    )
                                }
                                HorizontalDivider(Modifier.padding(start = 76.dp), 0.5.dp, Color.White.copy(alpha = 0.12f))
                            }
                        }
                    }
                }
                if (q.isBlank()) {
                    // A–Z index scrubber
                    Column(
                        Modifier.fillMaxHeight().padding(end = 4.dp, top = 8.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        sections.forEach { (letter, _) ->
                            Text(
                                letter, color = IOS.Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp).noRippleClickable {
                                    var idx = 0
                                    for ((l, list) in sections) {
                                        if (l == letter) break
                                        idx += 1 + list.size
                                    }
                                    scope.launch { listState.scrollToItem(idx) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
