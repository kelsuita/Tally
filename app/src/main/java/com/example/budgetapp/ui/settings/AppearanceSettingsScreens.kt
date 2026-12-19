package com.example.budgetapp.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.budgetapp.PredictiveBack
import com.example.budgetapp.findComponentActivity
import com.example.budgetapp.ui.appearance.KEY_COLOR_LABELS
import com.example.budgetapp.ui.appearance.TallyAppearance
import com.example.budgetapp.ui.appearance.normalizeLiquidBlur
import com.example.budgetapp.ui.components.TallyNavItem
import com.example.budgetapp.ui.components.TallyNavigationBar
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.isMiuixWideWindow
import com.example.budgetapp.ui.components.lockBarGestures
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalIsDarkTheme
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.isWallpaperPaletteAvailable
import com.example.budgetapp.util.ThemeConfig
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

private val Spec2025SupportedPaletteStyles = setOf(
    ThemePaletteStyle.TonalSpot,
    ThemePaletteStyle.Neutral,
    ThemePaletteStyle.Vibrant,
    ThemePaletteStyle.Expressive,
)

/**
 * 外观与主题设置页（对齐星愿 ThemeSettingsPage）：
 * - 浅色/深色双卡预览选择器 + 跟随系统开关
 * - Monet 动态取色、种子色、调色板风格、色彩规范（随父开关展开）
 * - 纯黑深色背景、实时背景模糊、OS4 Glass 材质
 * - 独立「底部导航栏」子页入口、侧滑返回、Pager 手势拦截、全局界面缩放
 */
@Composable
fun AppearanceSettingsScreen(
    appearance: TallyAppearance,
    onUpdateAppearance: (TallyAppearance) -> Unit,
    onOpenFont: () -> Unit,
    onOpenNavigation: () -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    onOpenWallpaper: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { findComponentActivity(context) }
    val predictiveBackAvailable = Build.VERSION.SDK_INT >= 34
    val blurActive = LocalBlurActive.current
    val isDark = LocalIsDarkTheme.current
    val wide = isMiuixWideWindow()
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val wallpaperAvailable = remember(context) { isWallpaperPaletteAvailable(context) }

    val keyColorOptions = remember(wallpaperAvailable) {
        buildList {
            if (wallpaperAvailable) add("系统壁纸")
            addAll(KEY_COLOR_LABELS)
        }
    }
    val effectiveKeyColor = if (!wallpaperAvailable && appearance.keyColorIndex == 0) {
        1
    } else {
        appearance.keyColorIndex
    }
    val pagerModeLabels = remember { listOf("原生滑动", "交叉轴拦截（推荐）") }
    val navSummary = when {
        !appearance.floatingNavBar -> "标准贴底 Miuix 导航栏"
        appearance.floatingNavBarStyle == 0 -> "Miuix 原生悬浮导航栏"
        appearance.floatingNavBarStyle == 1 -> "OS4 Glass 悬浮导航栏"
        else -> "Liquid Glass 液态玻璃导航栏"
    }

    TallySecondaryScaffold(
        title = "外观与主题",
        onBack = onBack,
        showBackButton = showBackButton,
        horizontalPadding = 12.dp,
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThemeModePicker(
                dark = isDark,
                followSystem = appearance.themeMode == 0,
                wide = wide,
                onSelectMode = { mode -> onUpdateAppearance(appearance.copy(themeMode = mode)) },
            )

            CardSection(title = "主题与色彩") {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    SwitchPreference(
                        title = "Monet 动态取色",
                        modifier = Modifier.preferenceFlashTarget("Monet 动态取色"),
                        summary = if (wallpaperAvailable) {
                            "基于系统壁纸或预置种子色生成 Miuix 调色板"
                        } else {
                            "当前设备不支持壁纸取色，可选择预置种子色"
                        },
                        checked = appearance.monetEnabled,
                        onCheckedChange = { enabled ->
                            val nextKey = if (enabled && !wallpaperAvailable && appearance.keyColorIndex == 0) {
                                1
                            } else {
                                appearance.keyColorIndex
                            }
                            onUpdateAppearance(appearance.copy(monetEnabled = enabled, keyColorIndex = nextKey))
                        },
                    )
                    AnimatedVisibility(
                        visible = appearance.monetEnabled,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        Column {
                            SettingsDropdownRow(
                                title = "种子颜色",
                                modifier = Modifier.preferenceFlashTarget("种子颜色"),
                                items = keyColorOptions,
                                selectedIndex = (effectiveKeyColor - if (wallpaperAvailable) 0 else 1)
                                    .coerceIn(0, keyColorOptions.lastIndex),
                                onSelectedIndexChange = { idx ->
                                    val nextKey = if (wallpaperAvailable) idx else idx + 1
                                    onUpdateAppearance(appearance.copy(keyColorIndex = nextKey))
                                },
                            )
                            SwitchPreference(
                                title = "深色模式纯黑背景",
                                modifier = Modifier.preferenceFlashTarget("深色模式纯黑背景"),
                                summary = "OLED 屏幕下使用 #000000 纯黑画布",
                                checked = appearance.pureBlackDark,
                                onCheckedChange = { onUpdateAppearance(appearance.copy(pureBlackDark = it)) },
                            )
                            AnimatedVisibility(
                                visible = effectiveKeyColor != 0,
                                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                            ) {
                                Column {
                                    val paletteStyles = remember { ThemePaletteStyle.entries.map { it.name } }
                                    val styleIdx = appearance.paletteStyle.coerceIn(0, ThemePaletteStyle.entries.lastIndex)
                                    SettingsDropdownRow(
                                        title = "调色板风格",
                                        modifier = Modifier.preferenceFlashTarget("调色板风格"),
                                        summary = "控制 Monet 派生色相与饱和度分布",
                                        items = paletteStyles,
                                        selectedIndex = styleIdx,
                                        onSelectedIndexChange = { onUpdateAppearance(appearance.copy(paletteStyle = it)) },
                                    )
                                    val currentStyle = ThemePaletteStyle.entries.getOrNull(styleIdx)
                                        ?: ThemePaletteStyle.TonalSpot
                                    val isCmf = currentStyle == ThemePaletteStyle.Cmf
                                    val isSpec2025Supported = currentStyle in Spec2025SupportedPaletteStyles
                                    val (specItems, specIdx, specEnabled) = when {
                                        isCmf -> Triple(listOf("Spec2026"), 0, false)
                                        !isSpec2025Supported -> Triple(listOf(ThemeColorSpec.Spec2021.name), 0, false)
                                        else -> Triple(
                                            ThemeColorSpec.entries.map { it.name },
                                            appearance.colorSpec.coerceIn(0, ThemeColorSpec.entries.lastIndex),
                                            true,
                                        )
                                    }
                                    SettingsDropdownRow(
                                        title = "色彩规范",
                                        modifier = Modifier.preferenceFlashTarget("色彩规范"),
                                        summary = "遵循 Material 3 / Miuix 动态调色规范",
                                        enabled = specEnabled,
                                        items = specItems,
                                        selectedIndex = specIdx,
                                        onSelectedIndexChange = { onUpdateAppearance(appearance.copy(colorSpec = it)) },
                                    )
                                }
                            }
                        }
                    }
                    SwitchPreference(
                        title = "实时背景模糊",
                        modifier = Modifier.preferenceFlashTarget("实时背景模糊"),
                        summary = if (shaderSupported) "启用顶栏/底栏与弹窗实时模糊" else "当前系统不支持 RuntimeShader（需 Android 13+）",
                        checked = appearance.blurEnabled && shaderSupported,
                        enabled = shaderSupported,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(blurEnabled = it)) },
                    )
                    ArrowPreference(
                        title = "自定义字体",
                        modifier = Modifier.preferenceFlashTarget("自定义字体"),
                        summary = "当前：${fontChoiceName(appearance.fontChoice)}",
                        onClick = onOpenFont,
                    )
                    ArrowPreference(
                        title = "自定义背景壁纸与顶栏",
                        modifier = Modifier.preferenceFlashTarget("自定义背景壁纸"),
                        summary = if (ThemeConfig.isMiuixCustomBgEnabled(context) && ThemeConfig.isMiuixCustomBgActive(context)) {
                            "已启用自定义壁纸"
                        } else {
                            "设置日/夜壁纸、裸露文字颜色与标题栏样式"
                        },
                        onClick = onOpenWallpaper,
                    )
                    AnimatedVisibility(
                        visible = blurActive,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        SwitchPreference(
                            title = "OS4 Glass 材质",
                            modifier = Modifier.preferenceFlashTarget("OS4 Glass 材质"),
                            summary = "顶栏、对话框与抽屉采用 Miuix 0.9.5 Glass 风格",
                            checked = appearance.useGlassStyle,
                            onCheckedChange = { onUpdateAppearance(appearance.copy(useGlassStyle = it)) },
                        )
                    }
                }
            }

            CardSection(title = "交互与显示") {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    ArrowPreference(
                        title = "底部导航栏",
                        modifier = Modifier.preferenceFlashTarget("底部导航栏"),
                        summary = navSummary,
                        onClick = onOpenNavigation,
                    )
                    SwitchPreference(
                        title = "预测性返回",
                        modifier = Modifier.preferenceFlashTarget("预测性返回"),
                        summary = if (predictiveBackAvailable) "使用系统预测性返回手势动画" else "需要 Android 14 及以上系统",
                        enabled = predictiveBackAvailable,
                        checked = predictiveBackAvailable && appearance.predictiveBackEnabled,
                        onCheckedChange = { value ->
                            onUpdateAppearance(appearance.copy(predictiveBackEnabled = value))
                            if (Build.VERSION.SDK_INT >= 34 && activity != null) {
                                if (PredictiveBack.apply(activity.applicationInfo, value)) {
                                    activity.recreate()
                                }
                            }
                        },
                    )
                    AnimatedVisibility(
                        visible = appearance.predictiveBackEnabled && Build.VERSION.SDK_INT >= 34,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        SwitchPreference(
                            title = "预测性返回修复",
                            modifier = Modifier.preferenceFlashTarget("预测性返回修复"),
                            summary = "部分设备未上报逐帧返回进度时提供前置预览补偿",
                            checked = appearance.predictiveBackFix,
                            onCheckedChange = { onUpdateAppearance(appearance.copy(predictiveBackFix = it)) },
                        )
                    }
                    SwitchPreference(
                        title = "边缘侧滑返回",
                        modifier = Modifier.preferenceFlashTarget("边缘侧滑返回"),
                        summary = "在二级页面支持从左侧滑返回",
                        checked = appearance.swipeBackEnabled,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(swipeBackEnabled = it)) },
                    )
                    SettingsDropdownRow(
                        title = "Pager 手势拦截",
                        modifier = Modifier.preferenceFlashTarget("Pager 手势拦截"),
                        summary = "减少横向翻页与纵向滑动冲突",
                        items = pagerModeLabels,
                        selectedIndex = appearance.pagerInterceptionMode.coerceIn(0, 1),
                        onSelectedIndexChange = { onUpdateAppearance(appearance.copy(pagerInterceptionMode = it)) },
                    )
                    PageScalePreference(
                        scale = appearance.uiScale,
                        onScaleChange = { onUpdateAppearance(appearance.copy(uiScale = it)) },
                    )
                }
            }
        }
    }
}

/**
 * 独立「底部导航栏」设置子页（对齐星愿 NavigationSettingsPage）：
 * - 实时互动预览卡（同级 Backdrop，杜绝递归自采样）
 * - 悬浮导航栏开关、风格、Liquid Glass 模糊强度（支持精确输入）
 * - 主导航标签显隐
 */
@Composable
fun NavigationSettingsScreen(
    appearance: TallyAppearance,
    onUpdateAppearance: (TallyAppearance) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val blurActive = LocalBlurActive.current
    val isDark = LocalIsDarkTheme.current
    val pageBackground = LocalPageBackground.current
    val density = LocalDensity.current

    var previewInteracting by remember { mutableStateOf(false) }
    var draftBlur by remember(appearance.liquidBarBlurRadius) { mutableStateOf(appearance.liquidBarBlurRadius) }
    DisposableEffect(Unit) {
        onDispose { previewInteracting = false }
    }

    val navStyleLabels = remember { listOf("Miuix 悬浮", "OS4 Glass", "Liquid Glass 液态玻璃") }
    val previewItems = remember {
        listOf(
            TallyNavItem("record", "记账", TallyIcons.TabRecord),
            TallyNavItem("details", "明细", TallyIcons.TabDetails),
            TallyNavItem("budget", "预算", TallyIcons.TabBudget),
            TallyNavItem("assets", "资产", TallyIcons.TabAssets),
        )
    }

    TallySecondaryScaffold(
        title = "底部导航栏",
        onBack = onBack,
        showBackButton = showBackButton,
        scrollEnabled = !previewInteracting,
        horizontalPadding = 12.dp,
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NavigationPreviewCard(
                appearance = appearance,
                previewItems = previewItems,
                pageBackground = pageBackground,
                blurActive = blurActive,
                dark = isDark,
                liquidBarBlurRadiusPx = with(density) { normalizeLiquidBlur(draftBlur).dp.toPx() },
                onInteractingChange = { previewInteracting = it },
            )

            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                SwitchPreference(
                    title = "悬浮底部导航栏",
                    modifier = Modifier.preferenceFlashTarget("悬浮底部导航栏"),
                    summary = "关闭则恢复贴底标准 Miuix 导航栏",
                    checked = appearance.floatingNavBar,
                    onCheckedChange = { onUpdateAppearance(appearance.copy(floatingNavBar = it)) },
                )
                AnimatedVisibility(
                    visible = appearance.floatingNavBar,
                    enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                    exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                ) {
                    Column {
                        SettingsDropdownRow(
                            title = "悬浮导航栏风格",
                            modifier = Modifier.preferenceFlashTarget("悬浮导航栏风格"),
                            items = navStyleLabels,
                            selectedIndex = appearance.floatingNavBarStyle.coerceIn(0, navStyleLabels.lastIndex),
                            onSelectedIndexChange = { onUpdateAppearance(appearance.copy(floatingNavBarStyle = it)) },
                        )
                        AnimatedVisibility(
                            visible = appearance.floatingNavBarStyle == 2,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                        ) {
                            LiquidBlurPreference(
                                enabled = blurActive && appearance.floatingNavBar && appearance.floatingNavBarStyle == 2,
                                radiusDp = draftBlur,
                                onRadiusChange = { draftBlur = it },
                                onRadiusChangeFinished = {
                                    onUpdateAppearance(appearance.copy(liquidBarBlurRadius = normalizeLiquidBlur(draftBlur)))
                                },
                            )
                        }
                    }
                }
            }

            CardSection(title = "主导航标签") {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    SwitchPreference(
                        title = "显示「明细」标签",
                        modifier = Modifier.preferenceFlashTarget("显示「明细」标签"),
                        checked = appearance.showDetailsTab,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(showDetailsTab = it)) },
                    )
                    SwitchPreference(
                        title = "显示「预算」标签",
                        modifier = Modifier.preferenceFlashTarget("显示「预算」标签"),
                        checked = appearance.showBudgetTab,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(showBudgetTab = it)) },
                    )
                    SwitchPreference(
                        title = "显示「资产」标签",
                        modifier = Modifier.preferenceFlashTarget("显示「资产」标签"),
                        checked = appearance.showAssetsTab,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(showAssetsTab = it)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NavigationPreviewCard(
    appearance: TallyAppearance,
    previewItems: List<TallyNavItem>,
    pageBackground: androidx.compose.ui.graphics.Color,
    blurActive: Boolean,
    dark: Boolean,
    liquidBarBlurRadiusPx: Float,
    onInteractingChange: (Boolean) -> Unit,
) {
    var previewIndex by remember { mutableIntStateOf(0) }
    val useLiquidPreview = appearance.floatingNavBar && appearance.floatingNavBarStyle == 2
    val previewMiuixBackdrop = if (blurActive && !useLiquidPreview) {
        rememberLayerBackdrop(backgroundColor = pageBackground)
    } else null
    val previewLiquidBackdrop = if (blurActive && useLiquidPreview) {
        rememberLiquidLayerBackdrop {
            drawRect(pageBackground)
            drawContent()
        }
    } else null

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(pageBackground),
            contentAlignment = Alignment.Center,
        ) {
            // 同级背景层仅记录底色，绝不包裹导航栏本身（防止递归自采样）
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (previewMiuixBackdrop != null) Modifier.layerBackdrop(previewMiuixBackdrop) else Modifier)
                    .then(
                        if (previewLiquidBackdrop != null) {
                            Modifier.liquidLayerBackdrop(previewLiquidBackdrop)
                        } else {
                            Modifier
                        },
                    ),
            )
            TallyNavigationBar(
                items = previewItems,
                selectedIndex = previewIndex,
                onSelect = { previewIndex = it },
                floating = appearance.floatingNavBar,
                style = appearance.floatingNavBarStyle,
                selectedColor = MiuixTheme.colorScheme.primary,
                background = pageBackground,
                backdrop = previewMiuixBackdrop,
                liquidBackdrop = previewLiquidBackdrop,
                isDark = dark,
                liquidBarBlurRadiusPx = liquidBarBlurRadiusPx,
                defaultWindowInsetsPadding = false,
                modifier = if (useLiquidPreview) {
                    Modifier.lockBarGestures(onInteractingChange)
                } else {
                    Modifier
                },
            )
        }
    }
}
