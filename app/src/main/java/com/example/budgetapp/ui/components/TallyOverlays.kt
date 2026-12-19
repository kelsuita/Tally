package com.example.budgetapp.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog

/**
 * 统一弹窗封装：保持始终处于组合树内，通过 show 驱动退场动画。
 * 当 Glass 材质激活且存在录制 backdrop 时自动使用 GlassDialog，否则回退标准 OverlayDialog。
 */
@Composable
fun TallyDialog(
    show: Boolean,
    title: String? = null,
    summary: String? = null,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val glass = LocalGlassActive.current
    val backdrop = LocalPageBackdrop.current
    if (glass && backdrop != null) {
        GlassDialog(
            show = show,
            title = title,
            summary = summary,
            backdrop = backdrop,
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
 * 统一底部抽屉封装：保持始终处于组合树内，通过 show 驱动退场动画。
 */
@Composable
fun TallyBottomSheet(
    show: Boolean,
    title: String? = null,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val glass = LocalGlassActive.current
    val backdrop = LocalPageBackdrop.current
    if (glass && backdrop != null) {
        GlassBottomSheet(
            show = show,
            title = title,
            backdrop = backdrop,
            progressiveBlur = true,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            content = content,
        )
    } else {
        OverlayBottomSheet(
            show = show,
            title = title,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
        ) {
            content(PaddingValues(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}
