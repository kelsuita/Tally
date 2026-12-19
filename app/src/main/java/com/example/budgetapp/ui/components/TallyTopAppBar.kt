package com.example.budgetapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.theme.LocalBareContentColor
import com.example.budgetapp.ui.theme.LocalCustomWallpaperActive
import com.example.budgetapp.ui.theme.LocalIsDarkTheme
import com.example.budgetapp.util.ThemeConfig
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
    val context = LocalContext.current
    val wallpaperActive = LocalCustomWallpaperActive.current
    val activeGlass = glass && backdrop != null && blurEnabled && !wallpaperActive
    val topBarStyle = if (wallpaperActive) ThemeConfig.getMiuixTopBarStyle(context) else ThemeConfig.MIUIX_TOPBAR_NONE
    val dark = LocalIsDarkTheme.current
    val scrimColor = if (dark) Color.Black.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.55f)
    val effectiveBarBackground = when {
        !wallpaperActive -> pageBackground
        topBarStyle == ThemeConfig.MIUIX_TOPBAR_NONE -> Color.Transparent
        else -> scrimColor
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
                bandBrush = GlassTopAppBarDefaults.bandBrush(effectiveBarBackground),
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
                bandBrush = GlassTopAppBarDefaults.bandBrush(effectiveBarBackground),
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
            bandBrush = GlassTopAppBarDefaults.bandBrush(effectiveBarBackground),
            titleAlpha = titleAlpha,
            centerObstructionStart = centerObstructionStart,
            contentModifier = contentModifier,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        val barBackdrop = if (blurEnabled) backdrop else null
        val bgModifier = when {
            wallpaperActive && topBarStyle == ThemeConfig.MIUIX_TOPBAR_NONE -> Modifier.background(Color.Transparent)
            barBackdrop != null -> Modifier.textureBlur(
                backdrop = barBackdrop,
                shape = RectangleShape,
                blurRadius = BlurDefaults.BlurRadius,
                colors = BlurDefaults.blurColors(
                    blendColors = listOf(BlendColorEntry(
                        if (wallpaperActive) scrimColor else pageBackground.copy(alpha = 0.8f),
                    )),
                ),
            )
            else -> Modifier.background(effectiveBarBackground)
        }
        val titleColor = (LocalBareContentColor.current ?: MiuixTheme.colorScheme.onSurface).copy(alpha = titleAlpha())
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
