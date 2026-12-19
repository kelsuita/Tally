@file:OptIn(ExperimentalScrollBarApi::class)

package com.example.budgetapp.ui.settings

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.budgetapp.BuildConfig
import com.example.budgetapp.ai.AiConfig
import com.example.budgetapp.ui.appearance.TallyAppearance
import com.example.budgetapp.ui.components.SecondaryTopBarIcon
import com.example.budgetapp.ui.components.TallyTopAppBar
import com.example.budgetapp.ui.components.combineScrollPadding
import com.example.budgetapp.ui.components.isMiuixWideWindow
import com.example.budgetapp.ui.features.AiChatScreen
import com.example.budgetapp.ui.features.FinancialReportScreen
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.navigation.TallyRoute
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.isWallpaperPaletteAvailable
import com.example.budgetapp.util.LedgerManager
import com.example.budgetapp.util.ShizukuManager
import com.example.budgetapp.util.ThemeConfig
import com.example.budgetapp.viewmodel.FinanceViewModel
import com.example.budgetapp.xiaoai.XiaoAiHookConfig
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private data class SettingsLiveStatus(
    val hasAppLock: Boolean = false,
    val multiLedgerEnabled: Boolean = false,
    val aiEnabled: Boolean = false,
    val webDavConfigured: Boolean = false,
    val autoRecordActive: Boolean = false,
)

private fun readSettingsLiveStatus(context: Context): SettingsLiveStatus {
    val hasAppLock = com.example.budgetapp.util.AppPassword.isEnabled(context)
    val multiLedgerEnabled = runCatching { LedgerManager.isMultiLedgerEnabled(context) }.getOrDefault(false)
    val aiEnabled = runCatching { AiConfig.load(context).enabled }.getOrDefault(false)
    val webDavConfigured = context.getSharedPreferences("webdav_prefs", Context.MODE_PRIVATE)
        .getString("webdav_url", "").orEmpty().isNotBlank()
    val autoRecordActive = runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false) ||
        runCatching { XiaoAiHookConfig.isEnabled(context) }.getOrDefault(false)
    return SettingsLiveStatus(
        hasAppLock = hasAppLock,
        multiLedgerEnabled = multiLedgerEnabled,
        aiEnabled = aiEnabled,
        webDavConfigured = webDavConfigured,
        autoRecordActive = autoRecordActive,
    )
}

private fun settingsRootFor(route: TallyRoute): TallyRoute = when (route) {
    TallyRoute.FontSettings -> TallyRoute.AppearanceSettings
    TallyRoute.NavigationSettings -> TallyRoute.AppearanceSettings
    TallyRoute.WallpaperSettings -> TallyRoute.AppearanceSettings
    TallyRoute.RecordInteractionSettings -> TallyRoute.AppearanceSettings
    TallyRoute.DefaultPageSettings -> TallyRoute.RecordInteractionSettings
    TallyRoute.HapticSettings -> TallyRoute.RecordInteractionSettings
    TallyRoute.OvertimeSettings -> TallyRoute.RecordInteractionSettings
    TallyRoute.AssistantSettings -> TallyRoute.AutomationSettings
    TallyRoute.A11yRuleManager -> TallyRoute.AutomationSettings
    TallyRoute.AutoAssetRules -> TallyRoute.AutomationSettings
    TallyRoute.AutoTrackLog -> TallyRoute.AutomationSettings
    TallyRoute.VectorLearning -> TallyRoute.AutomationSettings
    TallyRoute.AiCategoryRules -> TallyRoute.AiSettings
    TallyRoute.AiGuide -> TallyRoute.AiSettings
    TallyRoute.AssetCategorySettings -> TallyRoute.CategorySettings
    TallyRoute.UserNotice, TallyRoute.PrivacyPolicy, TallyRoute.Donate, TallyRoute.Onboarding -> TallyRoute.About
    is TallyRoute.AaLedger -> TallyRoute.LedgerManager
    else -> route
}

private fun settingsStackForTarget(target: TallyRoute): List<TallyRoute> = when (target) {
    TallyRoute.FontSettings -> listOf(TallyRoute.AppearanceSettings, TallyRoute.FontSettings)
    TallyRoute.NavigationSettings -> listOf(TallyRoute.AppearanceSettings, TallyRoute.NavigationSettings)
    TallyRoute.WallpaperSettings -> listOf(TallyRoute.AppearanceSettings, TallyRoute.WallpaperSettings)
    TallyRoute.RecordInteractionSettings -> listOf(TallyRoute.AppearanceSettings, TallyRoute.RecordInteractionSettings)
    TallyRoute.DefaultPageSettings -> listOf(TallyRoute.AppearanceSettings, TallyRoute.RecordInteractionSettings, TallyRoute.DefaultPageSettings)
    TallyRoute.HapticSettings -> listOf(TallyRoute.AppearanceSettings, TallyRoute.RecordInteractionSettings, TallyRoute.HapticSettings)
    TallyRoute.OvertimeSettings -> listOf(TallyRoute.AppearanceSettings, TallyRoute.RecordInteractionSettings, TallyRoute.OvertimeSettings)
    TallyRoute.AssistantSettings -> listOf(TallyRoute.AutomationSettings, TallyRoute.AssistantSettings)
    TallyRoute.A11yRuleManager -> listOf(TallyRoute.AutomationSettings, TallyRoute.A11yRuleManager)
    TallyRoute.AutoAssetRules -> listOf(TallyRoute.AutomationSettings, TallyRoute.AutoAssetRules)
    TallyRoute.AutoTrackLog -> listOf(TallyRoute.AutomationSettings, TallyRoute.AutoTrackLog)
    TallyRoute.VectorLearning -> listOf(TallyRoute.AutomationSettings, TallyRoute.VectorLearning)
    TallyRoute.AiCategoryRules -> listOf(TallyRoute.AiSettings, TallyRoute.AiCategoryRules)
    TallyRoute.AiGuide -> listOf(TallyRoute.AiSettings, TallyRoute.AiGuide)
    TallyRoute.AssetCategorySettings -> listOf(TallyRoute.CategorySettings, TallyRoute.AssetCategorySettings)
    TallyRoute.UserNotice -> listOf(TallyRoute.About, TallyRoute.UserNotice)
    TallyRoute.PrivacyPolicy -> listOf(TallyRoute.About, TallyRoute.PrivacyPolicy)
    TallyRoute.Donate -> listOf(TallyRoute.About, TallyRoute.Donate)
    TallyRoute.Onboarding -> listOf(TallyRoute.About, TallyRoute.Onboarding)
    is TallyRoute.AaLedger -> listOf(TallyRoute.LedgerManager, target)
    else -> listOf(target)
}

/**
 * 星愿风格设置目录：4 组 20dp 圆角卡片、28dp 彩色 squircle 图标块、右侧简短状态值，无分组标题与行间分割线。
 */
@Composable
private fun SettingsDirectoryContent(
    appearance: TallyAppearance,
    status: SettingsLiveStatus,
    selectedRoute: TallyRoute?,
    onSelectRoute: (TallyRoute) -> Unit,
) {
    val themeModeText = when (appearance.themeMode) {
        1 -> "浅色"
        2 -> "深色"
        else -> "跟随系统"
    }

    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SettingsEntryRow(
            title = "外观与主题",
            icon = { SettingsEntryIcon(SettingsAccents.Purple, TallyIcons.Appearance) },
            endText = themeModeText,
            selected = selectedRoute == TallyRoute.AppearanceSettings,
            onClick = { onSelectRoute(TallyRoute.AppearanceSettings) },
        )
        SettingsEntryRow(
            title = "分类预设管理",
            icon = { SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Tags) },
            selected = selectedRoute == TallyRoute.CategorySettings,
            onClick = { onSelectRoute(TallyRoute.CategorySettings) },
        )
        SettingsEntryRow(
            title = "自定义背景壁纸",
            icon = { SettingsEntryIcon(SettingsAccents.Purple, TallyIcons.Appearance) },
            selected = selectedRoute == TallyRoute.WallpaperSettings,
            onClick = { onSelectRoute(TallyRoute.WallpaperSettings) },
        )
        SettingsEntryRow(
            title = "记账与交互",
            icon = { SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Tune) },
            selected = selectedRoute == TallyRoute.RecordInteractionSettings,
            onClick = { onSelectRoute(TallyRoute.RecordInteractionSettings) },
        )
        SettingsEntryRow(
            title = "资产分类设置",
            icon = { SettingsEntryIcon(SettingsAccents.Green, TallyIcons.Tags) },
            selected = selectedRoute == TallyRoute.AssetCategorySettings,
            onClick = { onSelectRoute(TallyRoute.AssetCategorySettings) },
        )
    }

    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SettingsEntryRow(
            title = "多账本与 AA 记账",
            icon = { SettingsEntryIcon(SettingsAccents.Blue, TallyIcons.Book) },
            endText = if (status.multiLedgerEnabled) "多账本" else null,
            selected = selectedRoute == TallyRoute.LedgerManager,
            onClick = { onSelectRoute(TallyRoute.LedgerManager) },
        )
        SettingsEntryRow(
            title = "财务月报与年报",
            icon = { SettingsEntryIcon(SettingsAccents.Green, TallyIcons.TabStats) },
            selected = selectedRoute == TallyRoute.FinancialReport,
            onClick = { onSelectRoute(TallyRoute.FinancialReport) },
        )
        SettingsEntryRow(
            title = "预算历史",
            icon = { SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Months) },
            selected = selectedRoute == TallyRoute.BudgetHistory,
            onClick = { onSelectRoute(TallyRoute.BudgetHistory) },
        )
        SettingsEntryRow(
            title = "周期记账规则",
            icon = { SettingsEntryIcon(SettingsAccents.Blue, TallyIcons.Timer) },
            selected = selectedRoute == TallyRoute.RecurringRules,
            onClick = { onSelectRoute(TallyRoute.RecurringRules) },
        )
        SettingsEntryRow(
            title = "自动续费管理",
            icon = { SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Refresh) },
            selected = selectedRoute == TallyRoute.AutoRenewal,
            onClick = { onSelectRoute(TallyRoute.AutoRenewal) },
        )
        SettingsEntryRow(
            title = "报销历史",
            icon = { SettingsEntryIcon(SettingsAccents.Green, TallyIcons.Notes) },
            selected = selectedRoute == TallyRoute.ReimburseHistory,
            onClick = { onSelectRoute(TallyRoute.ReimburseHistory) },
        )
        SettingsEntryRow(
            title = "加班薪资标准",
            icon = { SettingsEntryIcon(SettingsAccents.Red, TallyIcons.Timer) },
            selected = selectedRoute == TallyRoute.OvertimeSettings,
            onClick = { onSelectRoute(TallyRoute.OvertimeSettings) },
        )
        SettingsEntryRow(
            title = "备份与 WebDAV 同步",
            icon = { SettingsEntryIcon(SettingsAccents.Blue, TallyIcons.Cloud) },
            endText = if (status.webDavConfigured) "已配置" else null,
            selected = selectedRoute == TallyRoute.BackupSync,
            onClick = { onSelectRoute(TallyRoute.BackupSync) },
        )
    }

    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SettingsEntryRow(
            title = "AI 记账助手",
            icon = { SettingsEntryIcon(SettingsAccents.Purple, TallyIcons.Notes) },
            selected = selectedRoute is TallyRoute.AiChat,
            onClick = { onSelectRoute(TallyRoute.AiChat()) },
        )
        SettingsEntryRow(
            title = "AI 模型与提示词",
            icon = { SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Tune) },
            endText = if (status.aiEnabled) "已开启" else "未开启",
            selected = selectedRoute == TallyRoute.AiSettings,
            onClick = { onSelectRoute(TallyRoute.AiSettings) },
        )
        SettingsEntryRow(
            title = "自动记账与无障碍",
            icon = { SettingsEntryIcon(SettingsAccents.Red, TallyIcons.Notifications) },
            endText = if (status.autoRecordActive) "已开启" else "未开启",
            selected = selectedRoute == TallyRoute.AutomationSettings,
            onClick = { onSelectRoute(TallyRoute.AutomationSettings) },
        )
        SettingsEntryRow(
            title = "AI 分类关键字规则",
            icon = { SettingsEntryIcon(SettingsAccents.Purple, TallyIcons.Tags) },
            selected = selectedRoute == TallyRoute.AiCategoryRules,
            onClick = { onSelectRoute(TallyRoute.AiCategoryRules) },
        )
        SettingsEntryRow(
            title = "AI 记账使用指南",
            icon = { SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Info) },
            selected = selectedRoute == TallyRoute.AiGuide,
            onClick = { onSelectRoute(TallyRoute.AiGuide) },
        )
        SettingsEntryRow(
            title = "运行日志与节点快照",
            icon = { SettingsEntryIcon(SettingsAccents.Red, TallyIcons.Notes) },
            selected = selectedRoute == TallyRoute.AutoTrackLog,
            onClick = { onSelectRoute(TallyRoute.AutoTrackLog) },
        )
        SettingsEntryRow(
            title = "本地向量模型",
            icon = { SettingsEntryIcon(SettingsAccents.Blue, TallyIcons.Tune) },
            selected = selectedRoute == TallyRoute.VectorLearning,
            onClick = { onSelectRoute(TallyRoute.VectorLearning) },
        )
    }

    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SettingsEntryRow(
            title = "安全与通用",
            icon = { SettingsEntryIcon(SettingsAccents.Green, TallyIcons.Security) },
            endText = if (status.hasAppLock) "已开启" else "未开启",
            selected = selectedRoute == TallyRoute.SecuritySettings,
            onClick = { onSelectRoute(TallyRoute.SecuritySettings) },
        )
        SettingsEntryRow(
            title = "默认启动页面",
            icon = { SettingsEntryIcon(SettingsAccents.Blue, TallyIcons.Book) },
            selected = selectedRoute == TallyRoute.DefaultPageSettings,
            onClick = { onSelectRoute(TallyRoute.DefaultPageSettings) },
        )
        SettingsEntryRow(
            title = "货币单位设置",
            icon = { SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Transfer) },
            selected = selectedRoute == TallyRoute.CurrencySettings,
            onClick = { onSelectRoute(TallyRoute.CurrencySettings) },
        )
        SettingsEntryRow(
            title = "振动反馈",
            icon = { SettingsEntryIcon(SettingsAccents.Red, TallyIcons.Timer) },
            selected = selectedRoute == TallyRoute.HapticSettings,
            onClick = { onSelectRoute(TallyRoute.HapticSettings) },
        )
        SettingsEntryRow(
            title = "照片备注与备份",
            icon = { SettingsEntryIcon(SettingsAccents.Purple, TallyIcons.Show) },
            selected = selectedRoute == TallyRoute.PhotoBackupSettings,
            onClick = { onSelectRoute(TallyRoute.PhotoBackupSettings) },
        )
        SettingsEntryRow(
            title = "关于柏芸记账",
            icon = { SettingsEntryIcon(SettingsAccents.Gray, TallyIcons.Info) },
            endText = "v${BuildConfig.VERSION_NAME}",
            selected = selectedRoute == TallyRoute.About,
            onClick = { onSelectRoute(TallyRoute.About) },
        )
    }
}

/**
 * 设置中心主入口：
 * - 手机窄屏：单栏星愿样式目录页 + 顶部 GlassSearchOverlay 搜索。
 * - 平板/折叠屏宽屏：对齐星愿 TabletSettingsScreen 的双栏分屏（左目录 + 右详情）。
 */
@Composable
fun SettingsHubScreen(
    viewModel: FinanceViewModel,
    appearance: TallyAppearance,
    onUpdateAppearance: (TallyAppearance) -> Unit,
    onBack: () -> Unit,
    onNavigate: (TallyRoute) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val wideWindow = isMiuixWideWindow()
    val shaderSupported = remember { isRuntimeShaderSupported() }

    var searchExpanded by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshNonce++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var paneStack by remember { mutableStateOf<List<TallyRoute>>(listOf(TallyRoute.AppearanceSettings)) }
    val status = remember(refreshNonce, paneStack) { readSettingsLiveStatus(context) }

    val wallpaperAvailable = remember(context) { isWallpaperPaletteAvailable(context) }
    val effectiveKeyColor = if (!wallpaperAvailable && appearance.keyColorIndex == 0) {
        1
    } else {
        appearance.keyColorIndex
    }
    val searchScope = remember(appearance, status, shaderSupported, blurActive, effectiveKeyColor) {
        SettingsSearchScope(
            monetEnabled = appearance.monetEnabled,
            effectiveKeyColor = effectiveKeyColor,
            shaderSupported = shaderSupported,
            blurActive = blurActive,
            floatingNavBar = appearance.floatingNavBar,
            floatingNavBarStyle = appearance.floatingNavBarStyle,
            multiLedgerEnabled = status.multiLedgerEnabled,
            hasAppLock = status.hasAppLock,
            aiEnabled = status.aiEnabled,
            predictiveBackFixVisible = Build.VERSION.SDK_INT >= 34 && appearance.predictiveBackEnabled,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground),
    ) {
        if (!wideWindow) {
            val scrollBehavior = MiuixScrollBehavior()
            val scrollState = rememberScrollState()
            val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
            val effectiveBackdrop = if (blurActive) backdrop else null

            CompositionLocalProvider(LocalPageBackdrop provides effectiveBackdrop) {
                Scaffold(
                    containerColor = pageBackground,
                    topBar = {
                        TallyTopAppBar(
                            title = "设置",
                            glass = glassActive,
                            blurEnabled = blurActive,
                            pageBackground = pageBackground,
                            backdrop = effectiveBackdrop,
                            scrollBehavior = scrollBehavior,
                            navigationIcon = {
                                SecondaryTopBarIcon(
                                    icon = TallyIcons.Back,
                                    contentDescription = "返回",
                                    onClick = onBack,
                                )
                            },
                            actions = {
                                SecondaryTopBarIcon(
                                    icon = TallyIcons.Search,
                                    contentDescription = "搜索设置项",
                                    onClick = { searchExpanded = true },
                                )
                            },
                        )
                    },
                ) { innerPadding ->
                    val dir = LocalLayoutDirection.current
                    val basePadding = combineScrollPadding(innerPadding, extraBottom = 24.dp)
                    val contentPadding = PaddingValues(
                        start = basePadding.calculateStartPadding(dir) + 12.dp,
                        end = basePadding.calculateEndPadding(dir) + 12.dp,
                        top = basePadding.calculateTopPadding() + 4.dp,
                        bottom = basePadding.calculateBottomPadding(),
                    )
                    val scrollAdapter = rememberScrollBarAdapter(scrollState)
                    Box(Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(pageBackground)
                                .then(if (effectiveBackdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                                .scrollEndHaptic()
                                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                                .nestedScroll(scrollBehavior.nestedScrollConnection)
                                .verticalScroll(scrollState, overscrollEffect = null)
                                .padding(contentPadding),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SettingsDirectoryContent(
                                appearance = appearance,
                                status = status,
                                selectedRoute = null,
                                onSelectRoute = onNavigate,
                            )
                        }
                        VerticalScrollBar(
                            adapter = scrollAdapter,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight(),
                            trackPadding = basePadding,
                        )
                    }
                }
            }
        } else {
            // 平板 / 折叠屏双栏分屏模式（对齐星愿 TabletSettingsScreen）
            BackHandler(enabled = paneStack.size > 1 && !searchExpanded) {
                paneStack = paneStack.dropLast(1)
            }
            val selectedRoot = settingsRootFor(paneStack.lastOrNull() ?: TallyRoute.AppearanceSettings)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(pageBackground),
            ) {
                val leftPaneWidth = (maxWidth * 0.36f)
                    .coerceIn(240.dp, 360.dp)
                    .coerceAtMost((maxWidth - 360.dp).coerceAtLeast(240.dp))

                Row(modifier = Modifier.fillMaxSize()) {
                    // 左栏：设置目录
                    val leftScrollBehavior = MiuixScrollBehavior()
                    val leftScrollState = rememberScrollState()
                    val leftBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
                    val leftEffectiveBackdrop = if (blurActive) leftBackdrop else null

                    Box(
                        modifier = Modifier
                            .width(leftPaneWidth)
                            .fillMaxHeight()
                            .clipToBounds()
                            .consumeWindowInsets(WindowInsets.displayCutout.only(WindowInsetsSides.End)),
                    ) {
                        CompositionLocalProvider(LocalPageBackdrop provides leftEffectiveBackdrop) {
                            Scaffold(
                                containerColor = pageBackground,
                                topBar = {
                                    TallyTopAppBar(
                                        title = "设置",
                                        glass = glassActive,
                                        blurEnabled = blurActive,
                                        expandable = false,
                                        pageBackground = pageBackground,
                                        backdrop = leftEffectiveBackdrop,
                                        scrollBehavior = leftScrollBehavior,
                                        navigationIcon = {
                                            SecondaryTopBarIcon(
                                                icon = TallyIcons.Back,
                                                contentDescription = "返回",
                                                onClick = onBack,
                                            )
                                        },
                                        actions = {
                                            SecondaryTopBarIcon(
                                                icon = TallyIcons.Search,
                                                contentDescription = "搜索设置项",
                                                onClick = { searchExpanded = true },
                                            )
                                        },
                                    )
                                },
                            ) { innerPadding ->
                                val dir = LocalLayoutDirection.current
                                val basePadding = combineScrollPadding(innerPadding, extraBottom = 24.dp)
                                val contentPadding = PaddingValues(
                                    start = basePadding.calculateStartPadding(dir) + 12.dp,
                                    end = 12.dp,
                                    top = basePadding.calculateTopPadding() + 4.dp,
                                    bottom = basePadding.calculateBottomPadding(),
                                )
                                val leftAdapter = rememberScrollBarAdapter(leftScrollState)
                                Box(Modifier.fillMaxSize()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(pageBackground)
                                            .then(if (leftEffectiveBackdrop != null) Modifier.layerBackdrop(leftBackdrop) else Modifier)
                                            .scrollEndHaptic()
                                            .overScrollVertical(onOffsetChanged = { leftScrollBehavior.state.overscrollOffset = it })
                                            .nestedScroll(leftScrollBehavior.nestedScrollConnection)
                                            .verticalScroll(leftScrollState, overscrollEffect = null)
                                            .padding(contentPadding),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        SettingsDirectoryContent(
                                            appearance = appearance,
                                            status = status,
                                            selectedRoute = selectedRoot,
                                            onSelectRoute = { route ->
                                                paneStack = listOf(route)
                                            },
                                        )
                                    }
                                    VerticalScrollBar(
                                        adapter = leftAdapter,
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .fillMaxHeight(),
                                        trackPadding = basePadding,
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(MiuixTheme.colorScheme.dividerLine),
                    )

                    // 右栏：详情栈
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clipToBounds()
                            .consumeWindowInsets(WindowInsets.displayCutout.only(WindowInsetsSides.Start)),
                    ) {
                        AnimatedContent(
                            targetState = paneStack,
                            transitionSpec = {
                                val push = targetState.size > initialState.size
                                val pop = targetState.size < initialState.size
                                val spec = when {
                                    push -> (slideInHorizontally(tween(220)) { it / 5 } + fadeIn(tween(220))) togetherWith
                                        (slideOutHorizontally(tween(180)) { -it / 8 } + fadeOut(tween(180)))
                                    pop -> (slideInHorizontally(tween(220)) { -it / 8 } + fadeIn(tween(220))) togetherWith
                                        (slideOutHorizontally(tween(180)) { it / 5 } + fadeOut(tween(180)))
                                    else -> fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                                }
                                spec using SizeTransform(clip = false)
                            },
                            label = "tabletSettingsRightPane",
                        ) { stack ->
                            val current = stack.lastOrNull() ?: TallyRoute.AppearanceSettings
                            val canPopRight = stack.size > 1
                            val popRight: () -> Unit = {
                                if (paneStack.size > 1) paneStack = paneStack.dropLast(1)
                            }
                            val pushRight: (TallyRoute) -> Unit = { target ->
                                paneStack = paneStack + target
                            }

                            when (current) {
                                TallyRoute.AppearanceSettings -> AppearanceSettingsScreen(
                                    appearance = appearance,
                                    onUpdateAppearance = onUpdateAppearance,
                                    onOpenFont = { pushRight(TallyRoute.FontSettings) },
                                    onOpenNavigation = { pushRight(TallyRoute.NavigationSettings) },
                                    onOpenWallpaper = { pushRight(TallyRoute.WallpaperSettings) },
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.FontSettings -> FontSettingsScreen(
                                    appearance = appearance,
                                    onUpdateAppearance = onUpdateAppearance,
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.NavigationSettings -> NavigationSettingsScreen(
                                    appearance = appearance,
                                    onUpdateAppearance = onUpdateAppearance,
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.CategorySettings -> CategorySettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.LedgerManager -> LedgerManagerScreen(
                                    viewModel = viewModel,
                                    onBack = popRight,
                                    onOpenAaLedger = { id -> pushRight(TallyRoute.AaLedger(id)) },
                                    showBackButton = canPopRight,
                                )

                                is TallyRoute.AaLedger -> AaLedgerScreen(
                                    ledgerId = current.ledgerId,
                                    viewModel = viewModel,
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.FinancialReport -> FinancialReportScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.BackupSync -> BackupSyncScreen(
                                    viewModel = viewModel,
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                is TallyRoute.AiChat -> AiChatScreen(
                                    viewModel = viewModel,
                                    screenshotPath = current.screenshotPath,
                                    onBack = popRight,
                                    onOpenAiSettings = { pushRight(TallyRoute.AiSettings) },
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.AiSettings -> AiSettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                    onOpenAiGuide = { pushRight(TallyRoute.AiGuide) },
                                    onOpenAiCategoryRules = { pushRight(TallyRoute.AiCategoryRules) },
                                )

                                TallyRoute.AutomationSettings -> AutomationSettingsScreen(
                                    onBack = popRight,
                                    onNavigate = { pushRight(it) },
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.AssistantSettings -> AssistantSettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.A11yRuleManager -> A11yRuleManagerScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.AutoAssetRules -> AutoAssetRulesScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.SecuritySettings -> SecuritySettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                    onOpenCurrency = { pushRight(TallyRoute.CurrencySettings) },
                                )

                                TallyRoute.About -> AboutScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                    onNavigate = { pushRight(it) },
                                )

                                TallyRoute.WallpaperSettings -> WallpaperSettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.RecordInteractionSettings -> RecordInteractionSettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                    onOpenDefaultPage = { pushRight(TallyRoute.DefaultPageSettings) },
                                    onOpenHaptic = { pushRight(TallyRoute.HapticSettings) },
                                    onOpenOvertime = { pushRight(TallyRoute.OvertimeSettings) },
                                )

                                TallyRoute.DefaultPageSettings -> DefaultPageSettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.HapticSettings -> HapticSettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.RecurringRules -> RecurringRulesScreen(
                                    viewModel = viewModel,
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.AutoRenewal -> AutoRenewalScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.OvertimeSettings -> OvertimeSettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.CurrencySettings -> CurrencySettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.BudgetHistory -> BudgetHistoryScreen(
                                    viewModel = viewModel,
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.ReimburseHistory -> ReimburseHistoryScreen(
                                    viewModel = viewModel,
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.PhotoBackupSettings -> PhotoBackupSettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.AssetCategorySettings -> AssetCategorySettingsScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.VectorLearning -> VectorLearningScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.AiCategoryRules -> AiCategoryRulesScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.AutoTrackLog -> AutoTrackLogScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.AiGuide -> AiGuideScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                    onOpenAiSettings = { pushRight(TallyRoute.AiSettings) },
                                )

                                TallyRoute.UserNotice -> UserNoticeScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.PrivacyPolicy -> PrivacyPolicyScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.Donate -> DonateScreen(
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                TallyRoute.Onboarding -> OnboardingScreen(
                                    onFinish = popRight,
                                    onBack = popRight,
                                    showBackButton = canPopRight,
                                )

                                else -> AppearanceSettingsScreen(
                                    appearance = appearance,
                                    onUpdateAppearance = onUpdateAppearance,
                                    onOpenFont = { pushRight(TallyRoute.FontSettings) },
                                    onOpenNavigation = { pushRight(TallyRoute.NavigationSettings) },
                                    onOpenWallpaper = { pushRight(TallyRoute.WallpaperSettings) },
                                    onBack = popRight,
                                    showBackButton = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 搜索浮层置于最外层（所有被录制 Backdrop 之外）
        SettingsSearchOverlay(
            expanded = searchExpanded,
            onDismissRequest = { searchExpanded = false },
            scope = searchScope,
            blurEnabled = blurActive,
            wideLayout = wideWindow,
            onEntryClick = { entry ->
                searchExpanded = false
                PreferenceFlash.trigger(entry.flashKey)
                if (wideWindow) {
                    paneStack = settingsStackForTarget(entry.targetRoute)
                } else {
                    onNavigate(entry.targetRoute)
                }
            },
        )
    }
}
