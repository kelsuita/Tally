package com.example.budgetapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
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
                bottomContent = bottomContent,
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
                bottomContent = bottomContent,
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
            bottomContent = bottomContent,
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
        TopAppBar(
            title = title,
            subtitle = subtitle,
            modifier = bgModifier.then(contentModifier),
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
