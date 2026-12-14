package com.zlauncher.ios.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

object IOS {
    val Blue = Color(0xFF0A84FF)
    val BlueLight = Color(0xFF007AFF)
    val Red = Color(0xFFFF3B30)
    val Green = Color(0xFF34C759)
    val Orange = Color(0xFFFF9500)
    val Gray = Color(0xFF8E8E93)
    val Yellow = Color(0xFFFFCC00)
}

val LocalBadges = compositionLocalOf<Map<String, Int>> { emptyMap() }

/** Forces dark widgets when the iOS 18 icon style is Dark or Tinted. */
val LocalForceDark = compositionLocalOf { false }

/** iOS app icon shape: a superellipse ("squircle") with continuous corners. */
object SquircleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val n = 5.0
        val a = size.width / 2f
        val b = size.height / 2f
        val steps = 120
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            val c = cos(t)
            val s = sin(t)
            val x = a + a * (sign(c) * abs(c).pow(2.0 / n)).toFloat()
            val y = b + b * (sign(s) * abs(s).pow(2.0 / n)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

val HomeLabelStyle = TextStyle(
    color = Color.White,
    fontSize = 12.sp,
    textAlign = TextAlign.Center,
    shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), 4f),
)

data class Palette(
    val dark: Boolean,
    val text: Color,
    val secondaryText: Color,
    val menu: Color,
    val separator: Color,
    val groupedBg: Color,
    val cell: Color,
    val folderPanel: Color,
    val folderIcon: Color,
    val blue: Color,
    val alert: Color,
)

@Composable
fun palette(): Palette {
    val dark = isSystemInDarkTheme() || LocalForceDark.current
    return if (dark) Palette(
        dark = true,
        text = Color.White,
        secondaryText = Color(0x99EBEBF5),
        menu = Color(0xF0252525),
        separator = Color(0x33FFFFFF),
        groupedBg = Color(0xFF000000),
        cell = Color(0xFF1C1C1E),
        folderPanel = Color(0x8C1C1C1E),
        folderIcon = Color(0x66262626),
        blue = IOS.Blue,
        alert = Color(0xF2303030),
    ) else Palette(
        dark = false,
        text = Color.Black,
        secondaryText = Color(0x993C3C43),
        menu = Color(0xF2F2F2F2),
        separator = Color(0x333C3C43),
        groupedBg = Color(0xFFF2F2F7),
        cell = Color.White,
        folderPanel = Color(0x8CF2F2F7),
        folderIcon = Color(0x52FFFFFF),
        blue = IOS.BlueLight,
        alert = Color(0xF2F2F2F2),
    )
}

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(primary = IOS.Blue) else lightColorScheme(primary = IOS.BlueLight),
        content = content,
    )
}

fun Modifier.noRippleClickable(onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
}
