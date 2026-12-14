package com.zlauncher.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.MenuSource
import com.zlauncher.ios.model.WidgetKind
import java.text.SimpleDateFormat
import java.util.Date

/** "Today View": the widgets page to the left of the first home page. */
@Composable
fun TodayView(state: LauncherState) {
    val cfg = LocalConfiguration.current
    val margin = 18.dp
    val gap = 18.dp
    val small = (cfg.screenWidthDp.dp - margin * 2 - gap) / 2
    val full = cfg.screenWidthDp.dp - margin * 2
    val now = rememberNow(60_000)
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.18f))
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = margin)
            .padding(top = 10.dp, bottom = 30.dp),
    ) {
        FakeSearchBar("Buscar", Modifier.fillMaxWidth()) { state.spotlightOpen = true }
        Spacer(Modifier.height(18.dp))
        Text(
            SimpleDateFormat("EEEE, d 'de' MMMM", PtBr).format(Date(now)).replaceFirstChar { it.uppercase() },
            color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            style = HomeLabelStyle.copy(fontSize = 22.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Start),
        )
        Spacer(Modifier.height(14.dp))
        TodayWidget(state, WidgetKind.CLOCK_MEDIUM, full, small)
        Spacer(Modifier.height(gap))
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            TodayWidget(state, WidgetKind.CALENDAR_SMALL, small, small)
            TodayWidget(state, WidgetKind.BATTERY_SMALL, small, small)
        }
        Spacer(Modifier.height(gap))
        SuggestionsCard(state, full)
        Spacer(Modifier.height(gap))
        TodayWidget(state, WidgetKind.CALENDAR_MEDIUM, full, small)
        Spacer(Modifier.height(gap))
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            TodayWidget(state, WidgetKind.CLOCK_SMALL, small, small)
            Box(Modifier.size(small))
        }
        Spacer(Modifier.height(22.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                "Editar",
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.22f))
                    .noRippleClickable { state.pageRequests.tryEmit(1); state.showWidgetGallery = true }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun TodayWidget(state: LauncherState, kind: WidgetKind, w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp) {
    WidgetView(state, kind, Modifier.size(w, h).noRippleClickable { state.widgetAction(kind) })
}

@Composable
private fun SuggestionsCard(state: LauncherState, width: androidx.compose.ui.unit.Dp) {
    val apps = (state.recents.mapNotNull { state.apps[it] } + state.apps.values).distinctBy { it.key }.take(4)
    val icon = (width - 32.dp) / 4 * 0.68f
    Column(
        Modifier.size(width, width / 2.15f).clip(WidgetShape).background(Color.White.copy(alpha = 0.2f)).padding(14.dp),
    ) {
        Text("SUGESTÕES DE APPS", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth()) {
            apps.forEach { app ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    TappableAppIcon(state, app, icon, MenuSource.Library)
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }
}
