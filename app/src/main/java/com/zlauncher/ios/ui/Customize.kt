package com.zlauncher.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.model.IconStyle

/** Dropdown under the "Editar" button (iOS 18). */
@Composable
fun EditMenu(state: LauncherState) {
    val pal = palette()
    val density = LocalDensity.current
    val top = with(density) { state.topBarRect.bottom.toDp() } + 8.dp
    Box(Modifier.fillMaxSize().noRippleClickable { state.editMenuOpen = false }) {
        Column(
            Modifier
                .padding(start = 16.dp, top = top)
                .width(250.dp)
                .shadow(20.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(pal.menu)
                .noRippleClickable { },
        ) {
            MenuRow("Adicionar Widget", Icons.Rounded.AddCircleOutline, pal) {
                state.editMenuOpen = false
                state.showWidgetGallery = true
            }
            HorizontalDivider(thickness = 0.5.dp, color = pal.separator)
            MenuRow("Personalizar", Icons.Rounded.Palette, pal) {
                state.editMenuOpen = false
                state.customizeOpen = true
            }
            HorizontalDivider(thickness = 0.5.dp, color = pal.separator)
            MenuRow("Ajustes da Tela de Início", Icons.Rounded.Settings, pal) {
                state.editMenuOpen = false
                state.openSettings("home")
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: ImageVector, pal: Palette, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().noRippleClickable(onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = pal.text, fontSize = 17.sp)
        Icon(icon, null, tint = pal.text, modifier = Modifier.size(20.dp))
    }
}

/** iOS 18 "Customize" panel: icon size (small/large) and appearance (auto/dark/light/tinted). */
@Composable
fun CustomizePanel(state: LauncherState) {
    Box(Modifier.fillMaxSize().noRippleClickable { state.customizeOpen = false }) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(10.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(38.dp))
                .background(Color(0xE61C1C1E))
                .noRippleClickable { }
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(36.dp, 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SizeOption("Pequeno", large = false, selected = !state.largeIcons) { state.updateLargeIcons(false) }
                SizeOption("Grande", large = true, selected = state.largeIcons) { state.updateLargeIcons(true) }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconStyle.entries.forEach { s ->
                    StyleOption(s, state.iconStyle == s, state.tintColor) { state.updateIconStyle(s) }
                }
            }
            if (state.iconStyle == IconStyle.TINTED) {
                Spacer(Modifier.height(20.dp))
                HueSlider(state.tintHue) { state.updateTintHue(it) }
            }
        }
    }
}

@Composable
private fun SizeOption(label: String, large: Boolean, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(130.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
            .noRippleClickable(onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val cell = if (large) 22.dp else 16.dp
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(3) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(cell).clip(SquircleShape).background(Color.White.copy(alpha = 0.85f)))
                            if (!large) Box(Modifier.padding(top = 2.dp).size(12.dp, 2.dp).background(Color.White.copy(alpha = 0.5f)))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StyleOption(style: IconStyle, selected: Boolean, tint: Int, onClick: () -> Unit) {
    val brush = when (style) {
        IconStyle.AUTO -> Brush.horizontalGradient(0.5f to Color.White, 0.5f to Color(0xFF1C1C1E))
        IconStyle.DARK -> Brush.verticalGradient(listOf(Color(0xFF3A3A3C), Color(0xFF0E0E0F)))
        IconStyle.LIGHT -> Brush.verticalGradient(listOf(Color.White, Color(0xFFE5E5EA)))
        IconStyle.TINTED -> Brush.verticalGradient(listOf(Color(tint), Color(tint).copy(alpha = 0.5f)))
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.noRippleClickable(onClick)) {
        Box(
            Modifier
                .size(56.dp)
                .border(2.5.dp, if (selected) Color.White else Color.Transparent, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .background(brush),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            style.title, color = if (selected) Color.White else Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp, fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun HueSlider(hue: Float, onChange: (Float) -> Unit) {
    val colors = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 0.6f, 1f))) }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(colors))
            .pointerInput(Unit) {
                detectTapGestures { onChange((it.x / size.width).coerceIn(0f, 1f) * 360f) }
            }
            .pointerInput(Unit) {
                detectDragGestures { ch, _ -> onChange((ch.position.x / size.width).coerceIn(0f, 1f) * 360f) }
            },
    ) {
        val x = (maxWidth - 26.dp) * (hue / 360f)
        Box(
            Modifier.offset(x = x, y = 2.dp).size(26.dp).shadow(3.dp, CircleShape)
                .background(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.6f, 1f))), CircleShape)
                .border(3.dp, Color.White, CircleShape),
        )
    }
}
