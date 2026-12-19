package com.example.budgetapp.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog

/**
 * 统一弹窗封装：保持始终处于组合树内，通过 show 驱动退场动画。
 * 会话内锁定 Glass/Overlay 家族，防止主题切换或 backdrop 重建导致弹窗中途重建丢草稿。
 */
@Composable
fun TallyDialog(
    show: Boolean,
    title: String? = null,
    summary: String? = null,
    backdropOverride: LayerBackdrop? = null,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val targetBackdrop = backdropOverride ?: LocalPageBackdrop.current
    val wantGlass = LocalGlassActive.current && targetBackdrop != null
    var latchedGlass by remember { mutableStateOf(wantGlass) }
    var latchedBackdrop by remember { mutableStateOf(targetBackdrop) }
    LaunchedEffect(show, wantGlass, targetBackdrop) {
        if (!show) {
            latchedGlass = wantGlass
            latchedBackdrop = targetBackdrop
        }
    }
    val useGlass = latchedGlass && latchedBackdrop != null
    if (useGlass) {
        GlassDialog(
            show = show,
            title = title,
            summary = summary,
            backdrop = latchedBackdrop!!,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            content = content,
        )
    } else {
        OverlayDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            content = content,
        )
    }
}

/**
 * 统一底部抽屉封装：
 * - 始终保持处于组合树内，通过 show 驱动退场动画；
 * - Glass 与非 Glass 统一采用 12.dp 外边距，避免非 Glass 模式三重水平内边距；
 * - 仅在传入 scrollOffset 时启用 progressiveBlur，确保顶栏模糊随滚动实时触发。
 */
@Composable
fun TallyBottomSheet(
    show: Boolean,
    title: String? = null,
    backdropOverride: LayerBackdrop? = null,
    scrollOffset: (() -> Float)? = null,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val targetBackdrop = backdropOverride ?: LocalPageBackdrop.current
    val wantGlass = LocalGlassActive.current && targetBackdrop != null
    var latchedGlass by remember { mutableStateOf(wantGlass) }
    var latchedBackdrop by remember { mutableStateOf(targetBackdrop) }
    LaunchedEffect(show, wantGlass, targetBackdrop) {
        if (!show) {
            latchedGlass = wantGlass
            latchedBackdrop = targetBackdrop
        }
    }
    val useGlass = latchedGlass && latchedBackdrop != null
    if (useGlass) {
        GlassBottomSheet(
            show = show,
            title = title,
            backdrop = latchedBackdrop!!,
            progressiveBlur = scrollOffset != null,
            scrollOffset = scrollOffset,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            content = content,
        )
    } else {
        OverlayBottomSheet(
            show = show,
            title = title,
            insideMargin = DpSize(12.dp, 0.dp),
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
        ) {
            content(PaddingValues(0.dp))
        }
    }
}
