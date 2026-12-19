package com.example.budgetapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.example.budgetapp.ui.liquidglass.LiquidGlassNavigationBar
import com.kyant.backdrop.Backdrop as LiquidBackdrop
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

data class TallyNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * 底部导航栏封装（对齐星愿 StarwishNavigationBar）：
 * - !floating: 贴底标准 NavigationBar（可选 textureBlur 模糊）
 * - floating + style == 0: 标准 Miuix FloatingNavigationBar
 * - floating + style == 1: OS4 Glass GlassNavigationBar
 * - floating + style == 2: Liquid Glass 液态玻璃导航栏
 * 外层容器保持完全透明且不裁剪，确保背景完整延伸至悬浮栏后方。
 */
@Composable
fun TallyNavigationBar(
    items: List<TallyNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    floating: Boolean,
    style: Int,
    selectedColor: Color,
    background: Color,
    backdrop: LayerBackdrop?,
    liquidBackdrop: LiquidBackdrop? = null,
    isDark: Boolean,
    liquidBarBlurRadiusPx: Float,
    modifier: Modifier = Modifier,
    defaultWindowInsetsPadding: Boolean = true,
) {
    val barColor = if (backdrop != null) Color.Transparent else background
    when {
        !floating -> Box(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (backdrop != null) {
                        Modifier.textureBlur(
                            backdrop = backdrop,
                            shape = RectangleShape,
                            blurRadius = BlurDefaults.BlurRadius,
                            colors = BlurDefaults.blurColors(
                                blendColors = listOf(BlendColorEntry(background.copy(alpha = 0.8f))),
                            ),
                        )
                    } else {
                        Modifier
                    },
                )
                .background(barColor),
        ) {
            NavigationBar(
                color = barColor,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            ) {
                items.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        icon = item.icon,
                        label = item.label,
                        colors = NavigationBarDefaults.navigationBarItemColors(
                            selectedContentColor = selectedColor,
                        ),
                    )
                }
            }
        }

        style == 0 -> Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            FloatingNavigationBar(defaultWindowInsetsPadding = defaultWindowInsetsPadding) {
                items.forEachIndexed { index, item ->
                    FloatingNavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        icon = item.icon,
                        label = item.label,
                        colors = NavigationBarDefaults.navigationBarItemColors(
                            selectedContentColor = selectedColor,
                        ),
                    )
                }
            }
        }

        style == 2 -> LiquidGlassNavigationBar(
            items = items.map { it.label to it.icon },
            badges = List(items.size) { null },
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            selectedColor = selectedColor,
            backdrop = liquidBackdrop,
            isDark = isDark,
            blurRadiusPx = liquidBarBlurRadiusPx,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            modifier = modifier.fillMaxWidth(),
        )

        else -> BoxWithConstraints(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            GlassNavigationBar(
                items = items.map {
                    GlassNavigationItem(
                        icon = it.icon,
                        label = it.label,
                        contentDescription = it.label,
                    )
                },
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = backdrop,
                selectedColor = selectedColor,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                modifier = Modifier.width(floatingGlassBarWidth(maxWidth)),
            )
        }
    }
}

/**
 * 在用户拖动液态玻璃导航栏指示器期间临时屏蔽外层垂直滚动与侧滑返回手势（对齐星愿 Starwish）。
 */
@Composable
fun Modifier.lockBarGestures(
    onInteractingChange: (Boolean) -> Unit,
): Modifier {
    val onInteractingUpdated by rememberUpdatedState(onInteractingChange)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onInteractingUpdated(true)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (change.position != change.previousPosition) {
                        change.consume()
                    }
                }
            } finally {
                onInteractingUpdated(false)
            }
        }
    }
}
