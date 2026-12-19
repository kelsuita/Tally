package com.example.budgetapp.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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

/** 锁定一次弹层会话的展示家族与 Backdrop，避免退场/主题切换期间重建宿主。 */
private data class TallyOverlaySession(
    val glass: Boolean,
    val backdrop: LayerBackdrop?,
)

/**
 * 统一弹窗封装：保持始终处于组合树内，通过 show 驱动退场动画。
 * 仅在 show 变为 true 时锁存 Glass/Overlay 家族与 backdrop，退场动画完成后再释放，
 * 避免主题切换或 backdrop 重建导致弹窗中途重建丢草稿。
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
    val targetSession = TallyOverlaySession(
        glass = LocalGlassActive.current && targetBackdrop != null,
        backdrop = targetBackdrop,
    )
    var latched by remember { mutableStateOf<TallyOverlaySession?>(null) }
    val latestTarget by rememberUpdatedState(targetSession)
    LaunchedEffect(show) {
        if (show) latched = latestTarget
    }
    val session = latched ?: targetSession
    val useGlass = session.glass && session.backdrop != null
    val finishSession: () -> Unit = {
        latched = null
        onDismissFinished?.invoke()
    }
    if (useGlass) {
        GlassDialog(
            show = show,
            title = title,
            summary = summary,
            backdrop = session.backdrop,
            onDismissRequest = onDismissRequest,
            onDismissFinished = finishSession,
            content = {
                CompositionLocalProvider(
                    LocalTallyGlassOverlay provides true,
                    LocalTallyOverlayBackdrop provides session.backdrop,
                ) {
                    content()
                }
            },
        )
    } else {
        OverlayDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
            onDismissFinished = finishSession,
            content = {
                CompositionLocalProvider(
                    LocalTallyGlassOverlay provides false,
                    LocalTallyOverlayBackdrop provides null,
                ) {
                    content()
                }
            },
        )
    }
}

/**
 * 统一底部抽屉封装：
 * - 始终保持处于组合树内，通过 show 驱动退场动画；
 * - 会话内锁定 Glass/Overlay 家族与 backdrop；
 * - Glass 与非 Glass 统一采用 12.dp 水平外边距，避免非 Glass 模式三重水平内边距；
 * - 仅在传入 scrollOffset 时启用 progressiveBlur，调用方必须将 innerPadding 应用到滚动容器。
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
    val targetSession = TallyOverlaySession(
        glass = LocalGlassActive.current && targetBackdrop != null,
        backdrop = targetBackdrop,
    )
    var latched by remember { mutableStateOf<TallyOverlaySession?>(null) }
    val latestTarget by rememberUpdatedState(targetSession)
    LaunchedEffect(show) {
        if (show) latched = latestTarget
    }
    val session = latched ?: targetSession
    val useGlass = session.glass && session.backdrop != null
    val finishSession: () -> Unit = {
        latched = null
        onDismissFinished?.invoke()
    }
    if (useGlass) {
        GlassBottomSheet(
            show = show,
            title = title,
            backdrop = session.backdrop,
            progressiveBlur = scrollOffset != null,
            scrollOffset = scrollOffset,
            onDismissRequest = onDismissRequest,
            onDismissFinished = finishSession,
            content = { padding ->
                CompositionLocalProvider(
                    LocalTallyGlassOverlay provides true,
                    LocalTallyOverlayBackdrop provides session.backdrop,
                ) {
                    content(padding)
                }
            },
        )
    } else {
        OverlayBottomSheet(
            show = show,
            title = title,
            insideMargin = DpSize(12.dp, 0.dp),
            onDismissRequest = onDismissRequest,
            onDismissFinished = finishSession,
        ) {
            CompositionLocalProvider(
                LocalTallyGlassOverlay provides false,
                LocalTallyOverlayBackdrop provides null,
            ) {
                content(PaddingValues(0.dp))
            }
        }
    }
}
