@file:OptIn(ExperimentalScrollBarApi::class)

package com.example.budgetapp.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.settings.LocalSettingsScrollState
import com.example.budgetapp.ui.settings.LocalSettingsViewportHeight
import com.example.budgetapp.ui.settings.LocalSettingsViewportTop
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 二级页面统一 Scaffold 宿主：
 * - 自带独立 LayerBackdrop（确保顶栏实时模糊且不自采样）
 * - 自动提供 LocalPageBackdrop、LocalSnackbarHostState 与 LocalSettingsScrollState（搜索跳转闪烁高亮）
 * - 统一处理状态栏延伸、滚动回弹、触感、右侧滚动条与返回按钮
 */
@Composable
fun TallySecondaryScaffold(
    title: String,
    subtitle: String = "",
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    actions: @Composable RowScope.() -> Unit = {},
    scrollable: Boolean = true,
    scrollState: ScrollState = rememberScrollState(),
    scrollEnabled: Boolean = true,
    horizontalPadding: Dp = 0.dp,
    bottomBar: @Composable () -> Unit = {},
    overlays: @Composable () -> Unit = {},
    content: @Composable ColumnScope.(PaddingValues) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val effectiveBackdrop = if (blurActive) backdrop else null
    val effectiveContentBackdrop = if (glassActive && blurActive) contentBackdrop else null
    var viewportTop by remember { mutableFloatStateOf(0f) }
    var viewportHeight by remember { mutableFloatStateOf(0f) }

    CompositionLocalProvider(
        LocalPageBackdrop provides effectiveBackdrop,
        LocalTallyContentBackdrop provides effectiveContentBackdrop,
        LocalSnackbarHostState provides snackbarHostState,
        LocalSettingsScrollState provides (if (scrollable) scrollState else null),
        LocalSettingsViewportTop provides viewportTop,
        LocalSettingsViewportHeight provides viewportHeight,
    ) {
        Scaffold(
            containerColor = pageBackground,
            snackbarHost = { SnackbarHost(state = snackbarHostState) },
            bottomBar = bottomBar,
            topBar = {
                TallyTopAppBar(
                    title = title,
                    subtitle = subtitle,
                    glass = glassActive,
                    blurEnabled = blurActive,
                    pageBackground = pageBackground,
                    backdrop = effectiveBackdrop,
                    scrollBehavior = if (scrollable) scrollBehavior else null,
                    expandable = scrollable && showBackButton,
                    navigationIcon = {
                        if (showBackButton) {
                            SecondaryTopBarIcon(
                                icon = TallyIcons.Back,
                                contentDescription = "返回",
                                onClick = onBack,
                            )
                        }
                    },
                    actions = actions,
                )
            },
        ) { innerPadding ->
            val dir = LocalLayoutDirection.current
            val basePadding = combineScrollPadding(innerPadding, extraBottom = 24.dp)
            val contentPadding = if (horizontalPadding > 0.dp) {
                PaddingValues(
                    start = basePadding.calculateStartPadding(dir) + horizontalPadding,
                    end = basePadding.calculateEndPadding(dir) + horizontalPadding,
                    top = basePadding.calculateTopPadding(),
                    bottom = basePadding.calculateBottomPadding(),
                )
            } else {
                basePadding
            }
            val backdropMod = if (effectiveBackdrop != null) {
                Modifier.layerBackdrop(backdrop)
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned {
                        viewportTop = it.positionInWindow().y
                        viewportHeight = it.size.height.toFloat()
                    },
            ) {
                if (effectiveContentBackdrop != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(contentBackdrop),
                    )
                }
                if (scrollable) {
                    val scrollAdapter = rememberScrollBarAdapter(scrollState)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(pageBackground)
                            .then(backdropMod)
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .verticalScroll(scrollState, enabled = scrollEnabled, overscrollEffect = null)
                            .padding(contentPadding),
                        content = { content(innerPadding) },
                    )
                    VerticalScrollBar(
                        adapter = scrollAdapter,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                        trackPadding = basePadding,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(pageBackground)
                            .then(backdropMod)
                            .padding(innerPadding),
                        content = { content(innerPadding) },
                    )
                }
                overlays()
            }
        }
    }
}

@Composable
fun SecondaryTopBarIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val glassActive = LocalGlassActive.current
    val backdrop = LocalPageBackdrop.current
    if (glassActive && backdrop != null) {
        GlassIconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(28.dp),
            )
        }
    } else {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * 供需要自己管理 LazyColumn / 自定义滚动行为的二级页面使用的轻量 Scaffold 包装。
 */
@Composable
fun TallySecondaryRawScaffold(
    title: String,
    subtitle: String = "",
    onBack: () -> Unit,
    scrollBehavior: ScrollBehavior,
    showBackButton: Boolean = true,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    overlays: @Composable () -> Unit = {},
    content: @Composable (PaddingValues, Modifier) -> Unit,
) {
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val effectiveBackdrop = if (blurActive) backdrop else null
    val effectiveContentBackdrop = if (glassActive && blurActive) contentBackdrop else null

    CompositionLocalProvider(
        LocalPageBackdrop provides effectiveBackdrop,
        LocalTallyContentBackdrop provides effectiveContentBackdrop,
        LocalSnackbarHostState provides snackbarHostState,
    ) {
        Scaffold(
            containerColor = pageBackground,
            snackbarHost = { SnackbarHost(state = snackbarHostState) },
            bottomBar = bottomBar,
            topBar = {
                TallyTopAppBar(
                    title = title,
                    subtitle = subtitle,
                    glass = glassActive,
                    blurEnabled = blurActive,
                    pageBackground = pageBackground,
                    backdrop = effectiveBackdrop,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        if (showBackButton) {
                            SecondaryTopBarIcon(
                                icon = TallyIcons.Back,
                                contentDescription = "返回",
                                onClick = onBack,
                            )
                        }
                    },
                    actions = actions,
                    bottomContent = bottomContent,
                )
            },
        ) { innerPadding ->
            val backdropMod = Modifier
                .background(pageBackground)
                .then(if (effectiveBackdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
            Box(modifier = Modifier.fillMaxSize()) {
                if (effectiveContentBackdrop != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(contentBackdrop),
                    )
                }
                content(innerPadding, backdropMod)
                overlays()
            }
        }
    }
}
