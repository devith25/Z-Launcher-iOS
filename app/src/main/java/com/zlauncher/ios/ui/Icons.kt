@file:OptIn(ExperimentalFoundationApi::class)

package com.zlauncher.ios.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlauncher.ios.ContextMenuState
import com.zlauncher.ios.Geometry
import com.zlauncher.ios.LauncherState
import com.zlauncher.ios.MenuSource
import com.zlauncher.ios.model.AppInfo
import com.zlauncher.ios.model.AppItem
import com.zlauncher.ios.model.FolderItem
import com.zlauncher.ios.model.HomeItem
import com.zlauncher.ios.model.Placeholder
import com.zlauncher.ios.model.WidgetItem
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AppIconImage(state: LauncherState, appKey: String, size: Dp, modifier: Modifier = Modifier, pressed: Boolean = false) {
    val app = state.apps[appKey]
    val bmp by produceState(initialValue = state.repo.cachedIcon(appKey), appKey, app, state.iconVersion) {
        value = state.repo.cachedIcon(appKey)
        if (app != null && value == null) value = state.repo.icon(app)
    }
    val dyn = dynamicIconFor(app?.packageName)
    val sysDark = androidx.compose.foundation.isSystemInDarkTheme()
    Box(
        modifier
            .size(size)
            .clip(SquircleShape)
            .background(Color.White.copy(alpha = 0.25f)),
    ) {
        if (dyn != null && state.iconStyle != com.zlauncher.ios.model.IconStyle.TINTED) {
            val dark = state.iconStyle == com.zlauncher.ios.model.IconStyle.DARK ||
                (state.iconStyle == com.zlauncher.ios.model.IconStyle.AUTO && sysDark)
            DynamicAppIcon(dyn, size, dark)
        } else bmp?.let {
            Image(
                it, contentDescription = app?.label,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.High,
            )
        }
        if (pressed) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
    }
}

@Composable
fun FolderIcon(state: LauncherState, folder: FolderItem, size: Dp, pressed: Boolean = false) {
    val pal = palette()
    Box(Modifier.size(size).clip(SquircleShape).background(pal.folderIcon)) {
        val pad = size * 0.13f
        val gap = size * 0.055f
        val mini = (size - pad * 2 - gap * 2) / 3
        folder.apps.take(9).forEachIndexed { i, k ->
            AppIconImage(
                state, k, mini,
                Modifier.offset(x = pad + (mini + gap) * (i % 3), y = pad + (mini + gap) * (i / 3)),
            )
        }
        if (pressed) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
    }
}

@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier
            .defaultMinSize(minWidth = 22.dp)
            .height(22.dp)
            .clip(CircleShape)
            .background(IOS.Red)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > 999) "999+" else count.toString(),
            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
        )
    }
}

@Composable
fun RemoveBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(22.dp)
            .shadow(2.dp, CircleShape)
            .clip(CircleShape)
            .background(Color(0xFFE4E4E6)),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(10.dp).height(2.dp).clip(CircleShape).background(Color.Black))
    }
}

@Composable
fun jiggleRotation(seed: Int): Float {
    val t = rememberInfiniteTransition(label = "jiggle")
    val dur = 115 + abs(seed) % 40
    val r by t.animateFloat(
        initialValue = -1.7f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(
            tween(dur, easing = LinearEasing),
            RepeatMode.Reverse,
            initialStartOffset = StartOffset(abs(seed) % dur),
        ),
        label = "rot",
    )
    return r
}

fun badgeFor(state: LauncherState, item: HomeItem, badges: Map<String, Int>): Int = when (item) {
    is AppItem -> state.apps[item.appKey]?.let { badges[it.packageName] } ?: 0
    is FolderItem -> item.apps.sumOf { k -> state.apps[k]?.let { badges[it.packageName] } ?: 0 }
    else -> 0
}

fun labelFor(state: LauncherState, item: HomeItem): String = when (item) {
    is AppItem -> state.apps[item.appKey]?.label ?: ""
    is FolderItem -> item.name
    is WidgetItem -> item.kind.title
    is Placeholder -> ""
}

/** The visual for one home screen item (icon, folder or widget), with jiggle & badges. */
@Composable
fun ItemVisual(state: LauncherState, item: HomeItem, w: Dp, h: Dp, interactive: Boolean = true) {
    val editing = state.editMode && interactive
    val rot = if (editing) jiggleRotation(item.id.hashCode()) else 0f
    val folderTarget = interactive && state.drag?.folderTarget == item.id
    val scale by animateFloatAsState(if (folderTarget) 1.12f else 1f, label = "ft")
    val pressed = interactive && state.pressedId == item.id
    val badges = LocalBadges.current
    Box(
        Modifier
            .size(w, h)
            .graphicsLayer {
                rotationZ = rot
                scaleX = scale
                scaleY = scale
            },
    ) {
        if (folderTarget) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { scaleX = 1.25f; scaleY = 1.25f }
                    .clip(SquircleShape)
                    .background(Color.White.copy(alpha = 0.35f)),
            )
        }
        when (item) {
            is AppItem -> AppIconImage(state, item.appKey, w, pressed = pressed)
            is FolderItem -> FolderIcon(state, item, w, pressed = pressed)
            is WidgetItem -> {
                val sysDark = androidx.compose.foundation.isSystemInDarkTheme()
                val forceDark = when (state.iconStyle) {
                    com.zlauncher.ios.model.IconStyle.DARK, com.zlauncher.ios.model.IconStyle.TINTED -> true
                    com.zlauncher.ios.model.IconStyle.AUTO -> sysDark
                    else -> false
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalForceDark provides forceDark) {
                    WidgetView(state, item.kind, Modifier.size(w, h))
                }
            }
            is Placeholder -> Unit
        }
        if (!editing && interactive) {
            CountBadge(badgeFor(state, item, badges), Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp))
        }
        if (editing) RemoveBadge(Modifier.align(Alignment.TopStart).offset(x = (-7).dp, y = (-7).dp))
    }
}

/** A home screen cell placed at absolute coordinates, sliding smoothly when the grid reflows. */
@Composable
fun HomeItemCell(state: LauncherState, item: HomeItem, g: Geometry, rect: Rect, showLabel: Boolean) {
    val density = LocalDensity.current
    val padX = (g.cellW - g.icon) / 2
    val target = IntOffset((rect.left - padX).roundToInt(), rect.top.roundToInt())
    val off by animateIntOffsetAsState(
        target, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow), label = "pos",
    )
    with(density) {
        Box(Modifier.offset { off }.width((rect.width + 2 * padX).toDp())) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ItemVisual(state, item, rect.width.toDp(), rect.height.toDp())
                if (showLabel && !state.largeIcons) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        labelFor(state, item),
                        style = HomeLabelStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}

/** App icon used outside the home grid (App Library, folders, Spotlight): tap to open, hold for menu. */
@Composable
fun TappableAppIcon(
    state: LauncherState,
    app: AppInfo,
    size: Dp,
    source: MenuSource,
    modifier: Modifier = Modifier,
    label: Boolean = true,
    labelColor: Color = Color.White,
    labelShadow: Boolean = true,
    onLaunched: () -> Unit = {},
) {
    var rect by remember { mutableStateOf(Rect.Zero) }
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val badges = LocalBadges.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .onGloballyPositioned { rect = it.boundsInWindow() }
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.contextMenu = ContextMenuState(AppItem(app.key), rect, source)
                    },
                    onClick = {
                        state.launchApp(app.key, rect)
                        onLaunched()
                    },
                ),
        ) {
            AppIconImage(state, app.key, size, pressed = pressed)
            CountBadge(badges[app.packageName] ?: 0, Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp))
        }
        if (label) {
            Spacer(Modifier.height(5.dp))
            Text(
                app.label,
                style = if (labelShadow) HomeLabelStyle.copy(color = labelColor) else HomeLabelStyle.copy(color = labelColor, shadow = null),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(size + 18.dp),
            )
        }
    }
}
