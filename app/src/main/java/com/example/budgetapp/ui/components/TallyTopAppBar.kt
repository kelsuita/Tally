package com.example.budgetapp.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 统一顶栏封装（对齐星愿 StarwishTopAppBar）：
 * - glass == true 且 backdrop 非空：使用 Miuix 0.9.5 OS4 GlassTopAppBar。
 * - 否则使用标准 TopAppBar（启用模糊时叠加 textureBlur，关闭时纯色 surface，始终延伸至状态栏下方）。
 */
@Composable
fun TallyTopAppBar(
    title: String,
    subtitle: String = "",
    expandable: Boolean = true,
    glass: Boolean,
    blurEnabled: Boolean,
    pageBackground: Color = MiuixTheme.colorScheme.surface,
    backdrop: LayerBackdrop? = null,
    scrollBehavior: ScrollBehavior? = null,
    isContentScrolled: Boolean? = null,
    titleAlpha: () -> Float = { 1f },
    centerObstructionStart: Dp = 0.dp,
    contentModifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val effectiveExpandable = expandable && !isMiuixWideWindow()
    val activeGlass = glass && backdrop != null && blurEnabled
    val headerScrolled by remember(scrollBehavior, isContentScrolled) {
        derivedStateOf {
            if (isContentScrolled != null) {
                isContentScrolled || (scrollBehavior?.state?.overscrollOffset ?: 0f) < -1f
            } else {
                val state = scrollBehavior?.state
                state != null && (state.contentOffset < -1f || state.overscrollOffset < -1f)
            }
        }
    }
    val headerSurfaceAlpha by animateFloatAsState(
        targetValue = if (headerScrolled) 1f else 0f,
        animationSpec = GlassMotion.topBarButtonFloat(),
        label = "tallyTopBarHeaderSurfaceAlpha",
    )
    val wrappedBottomContent: @Composable () -> Unit = {
        CompositionLocalProvider(LocalTallyTopBarSurfaceAlpha provides headerSurfaceAlpha) {
            bottomContent()
        }
    }
    if (activeGlass && scrollBehavior != null) {
        if (isContentScrolled != null) {
            GlassTopAppBar(
                title = title,
                subtitle = subtitle,
                expandable = effectiveExpandable,
                backdrop = backdrop as Backdrop,
                isContentScrolled = isContentScrolled,
                progressiveBlur = true,
                bandBrush = GlassTopAppBarDefaults.bandBrush(pageBackground),
                scrollBehavior = scrollBehavior,
                titleAlpha = titleAlpha,
                centerObstructionStart = centerObstructionStart,
                contentModifier = contentModifier,
                navigationIcon = navigationIcon,
                actions = actions,
                bottomContent = wrappedBottomContent,
            )
        } else {
            GlassTopAppBar(
                title = title,
                subtitle = subtitle,
                expandable = effectiveExpandable,
                backdrop = backdrop as Backdrop,
                progressiveBlur = true,
                bandBrush = GlassTopAppBarDefaults.bandBrush(pageBackground),
                scrollBehavior = scrollBehavior,
                titleAlpha = titleAlpha,
                centerObstructionStart = centerObstructionStart,
                contentModifier = contentModifier,
                navigationIcon = navigationIcon,
                actions = actions,
                bottomContent = wrappedBottomContent,
            )
        }
    } else if (activeGlass) {
        GlassTopAppBar(
            title = title,
            subtitle = subtitle,
            expandable = false,
            backdrop = backdrop as Backdrop,
            isContentScrolled = isContentScrolled ?: false,
            progressiveBlur = true,
            bandBrush = GlassTopAppBarDefaults.bandBrush(pageBackground),
            titleAlpha = titleAlpha,
            centerObstructionStart = centerObstructionStart,
            contentModifier = contentModifier,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = wrappedBottomContent,
        )
    } else {
        val barBackdrop = if (blurEnabled) backdrop else null
        val bgModifier = if (barBackdrop != null) {
            Modifier.textureBlur(
                backdrop = barBackdrop,
                shape = RectangleShape,
                blurRadius = BlurDefaults.BlurRadius,
                colors = BlurDefaults.blurColors(
                    blendColors = listOf(BlendColorEntry(pageBackground.copy(alpha = 0.8f))),
                ),
            )
        } else {
            Modifier.background(pageBackground)
        }
        val titleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = titleAlpha())
        Box(modifier = Modifier.fillMaxWidth()) {
            // 独立背景层采样页面 Backdrop，前台 TopAppBar 保持透明，避免把前景控件纳入模糊层。
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(bgModifier),
            )
            TopAppBar(
                title = title,
                subtitle = subtitle,
                modifier = contentModifier,
                expandable = effectiveExpandable,
                color = Color.Transparent,
                titleColor = titleColor,
                largeTitleColor = titleColor,
                scrollBehavior = scrollBehavior,
                centerObstructionStart = centerObstructionStart,
                navigationIcon = navigationIcon,
                actions = actions,
                bottomContent = bottomContent,
            )
        }
    }
}
