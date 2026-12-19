package com.example.budgetapp.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.BigItem
import com.example.budgetapp.database.Goal
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.appearance.COLOR_SPEC_LABELS
import com.example.budgetapp.ui.appearance.KEY_COLOR_LABELS
import com.example.budgetapp.ui.appearance.LIQUID_BLUR_MAX
import com.example.budgetapp.ui.appearance.LIQUID_BLUR_MIN
import com.example.budgetapp.ui.appearance.PALETTE_STYLE_LABELS
import com.example.budgetapp.ui.appearance.TallyAppearance
import com.example.budgetapp.ui.appearance.UI_SCALE_MAX
import com.example.budgetapp.ui.appearance.UI_SCALE_MIN
import com.example.budgetapp.ui.appearance.normalizeLiquidBlur
import com.example.budgetapp.ui.appearance.normalizeUiScale
import com.example.budgetapp.ui.components.TallyNavItem
import com.example.budgetapp.ui.components.TallyNavigationBar
import com.example.budgetapp.ui.components.TallyTopAppBar
import com.example.budgetapp.ui.components.combineScrollPadding
import com.example.budgetapp.ui.components.isMiuixWideWindow
import com.example.budgetapp.ui.components.lockBarGestures
import com.example.budgetapp.ui.components.rememberSelectionCoordinator
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.navigation.TallyRoute
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalIsDarkTheme
import com.example.budgetapp.ui.theme.LocalLiquidBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.isWallpaperPaletteAvailable
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.viewmodel.FinanceViewModel
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private const val TAB_RECORD = "record"
private const val TAB_DETAILS = "details"
private const val TAB_BUDGET = "budget"
private const val TAB_ASSETS = "assets"
private const val TAB_STATS = "stats"

@Composable
fun TallyApp(
    viewModel: FinanceViewModel,
    appearance: TallyAppearance,
    onUpdateAppearance: (TallyAppearance) -> Unit,
    requestedTabId: String?,
    onConsumeRequestedTab: () -> Unit,
    requestedRoute: TallyRoute?,
    onConsumeRequestedRoute: () -> Unit,
    isLocked: Boolean,
    onVerifyPassword: (String) -> Boolean,
    onRequestBiometric: (() -> Unit)?,
) {
    val backStack = rememberNavBackStack<TallyRoute>(TallyRoute.Shell)
    val pageBackground = LocalPageBackground.current
    val swipeDismiss = if (appearance.swipeBackEnabled) {
        NavSwipeDirection.LeftToRight
    } else {
        NavSwipeDirection.None
    }

    LaunchedEffect(requestedRoute) {
        if (requestedRoute != null && backStack.lastOrNull() != requestedRoute) {
            backStack.add(requestedRoute)
            onConsumeRequestedRoute()
        } else if (requestedRoute != null) {
            onConsumeRequestedRoute()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground),
    ) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
            transition = NavTransitions.MiuixDefault,
            effects = NavDisplayEffects(
                enableCornerClip = true,
                cornerClipRadius = rememberNavSystemCornerRadius(),
            ),
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeLastOrNull()
                }
            },
        ) {
            entry<TallyRoute.Shell> {
                TallyShell(
                    viewModel = viewModel,
                    appearance = appearance,
                    requestedTabId = requestedTabId,
                    onConsumeRequestedTab = onConsumeRequestedTab,
                    onOpenSettings = {
                        if (backStack.lastOrNull() != TallyRoute.Settings) {
                            backStack.add(TallyRoute.Settings)
                        }
                    },
                )
            }
            entry<TallyRoute.Settings>(swipeDismiss = swipeDismiss) {
                SettingsScreen(
                    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                    onOpenAppearance = {
                        if (backStack.lastOrNull() != TallyRoute.AppearanceSettings) {
                            backStack.add(TallyRoute.AppearanceSettings)
                        }
                    },
                )
            }
            entry<TallyRoute.AppearanceSettings>(swipeDismiss = swipeDismiss) {
                AppearanceSettingsScreen(
                    appearance = appearance,
                    onUpdateAppearance = onUpdateAppearance,
                    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                )
            }
        }

        if (isLocked) {
            AppLockOverlay(
                onVerifyPassword = onVerifyPassword,
                onRequestBiometric = onRequestBiometric,
            )
        }
    }
}

@Composable
private fun TallyShell(
    viewModel: FinanceViewModel,
    appearance: TallyAppearance,
    requestedTabId: String?,
    onConsumeRequestedTab: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val pageBackground = LocalPageBackground.current
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val isDark = LocalIsDarkTheme.current
    val wideWindow = isMiuixWideWindow()
    val density = LocalDensity.current

    val navItems = remember(
        appearance.showDetailsTab,
        appearance.showBudgetTab,
        appearance.showAssetsTab,
    ) {
        buildList {
            add(TallyNavItem(TAB_RECORD, "记账", TallyIcons.TabRecord))
            if (appearance.showDetailsTab) {
                add(TallyNavItem(TAB_DETAILS, "明细", TallyIcons.TabDetails))
            }
            if (appearance.showBudgetTab) {
                add(TallyNavItem(TAB_BUDGET, "预算", TallyIcons.TabBudget))
            }
            if (appearance.showAssetsTab) {
                add(TallyNavItem(TAB_ASSETS, "资产", TallyIcons.TabAssets))
            }
            add(TallyNavItem(TAB_STATS, "统计", TallyIcons.TabStats))
        }
    }

    val pagerState = rememberPagerState(pageCount = { navItems.size })
    val selection = rememberSelectionCoordinator(pagerState, navItems.size)
    var barInteracting by remember { mutableStateOf(false) }

    LaunchedEffect(requestedTabId, navItems) {
        if (!requestedTabId.isNullOrBlank()) {
            val targetIdx = navItems.indexOfFirst { it.id == requestedTabId }
            if (targetIdx >= 0) {
                selection.select(targetIdx)
            }
            onConsumeRequestedTab()
        }
    }

    val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val liquidBackdrop = rememberLiquidLayerBackdrop {
        drawRect(pageBackground)
        drawContent()
    }
    val effectiveBackdrop = if (blurActive) backdrop else null
    val effectiveLiquidBackdrop = if (blurActive) liquidBackdrop else null
    val liquidBlurPx = with(density) { normalizeLiquidBlur(appearance.liquidBarBlurRadius).dp.toPx() }

    val transactions by viewModel.allTransactions.observeAsStateCompat(emptyList())
    val assets by viewModel.allAssets.observeAsStateCompat(emptyList())
    val goals by viewModel.allGoals.observeAsStateCompat(emptyList())
    val bigItems by viewModel.allBigItems.observeAsStateCompat(emptyList())

    val crossAxis = appearance.pagerInterceptionMode == 1
    val flingBehavior = PagerDefaults.flingBehavior(state = pagerState)
    val railState = rememberGlassNavigationRailState(initialExpanded = true)

    CompositionLocalProvider(
        LocalPageBackdrop provides effectiveBackdrop,
        LocalLiquidBackdrop provides effectiveLiquidBackdrop,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0),
                bottomBar = {
                    if (!wideWindow) {
                        TallyNavigationBar(
                            items = navItems,
                            selectedIndex = selection.selectedIndex,
                            onSelect = { selection.select(it) },
                            floating = appearance.floatingNavBar,
                            style = appearance.floatingNavBarStyle,
                            selectedColor = MiuixTheme.colorScheme.primary,
                            background = pageBackground,
                            backdrop = effectiveBackdrop,
                            liquidBackdrop = effectiveLiquidBackdrop,
                            isDark = isDark,
                            liquidBarBlurRadiusPx = liquidBlurPx,
                            modifier = Modifier.lockBarGestures { barInteracting = it },
                        )
                    }
                },
            ) { innerPadding ->
                val railInset = if (wideWindow) 88.dp else 0.dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(pageBackground)
                        .layerBackdrop(backdrop)
                        .liquidLayerBackdrop(liquidBackdrop),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = railInset)
                            .then(
                                if (crossAxis && !barInteracting) {
                                    Modifier.pagerGestureOverride(
                                        pagerState = pagerState,
                                        flingBehavior = flingBehavior,
                                        mode = PagerInterceptionMode.CrossAxis,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        userScrollEnabled = !crossAxis && !barInteracting,
                        overscrollEffect = null,
                        flingBehavior = flingBehavior,
                        pageNestedScrollConnection = if (crossAxis) {
                            PagerGestureNestedScrollConnection
                        } else {
                            PagerDefaults.pageNestedScrollConnection(
                                pagerState,
                                androidx.compose.foundation.gestures.Orientation.Horizontal,
                            )
                        },
                    ) { index ->
                        val item = navItems.getOrNull(index) ?: return@HorizontalPager
                        val bottomBarClearance = innerPadding.calculateBottomPadding()
                        when (item.id) {
                            TAB_RECORD -> RecordOverviewPage(
                                transactions = transactions,
                                bottomClearance = bottomBarClearance,
                                onOpenSettings = onOpenSettings,
                            )
                            TAB_DETAILS -> DetailsOverviewPage(
                                transactions = transactions,
                                bottomClearance = bottomBarClearance,
                                onOpenSettings = onOpenSettings,
                            )
                            TAB_BUDGET -> BudgetOverviewPage(
                                transactions = transactions,
                                goals = goals,
                                bottomClearance = bottomBarClearance,
                                onOpenSettings = onOpenSettings,
                            )
                            TAB_ASSETS -> AssetsOverviewPage(
                                assets = assets,
                                bigItems = bigItems,
                                bottomClearance = bottomBarClearance,
                                onOpenSettings = onOpenSettings,
                            )
                            TAB_STATS -> StatsOverviewPage(
                                transactions = transactions,
                                bottomClearance = bottomBarClearance,
                                onOpenSettings = onOpenSettings,
                            )
                        }
                    }
                }
            }

            if (wideWindow) {
                if (glassActive && effectiveBackdrop != null) {
                    GlassNavigationRail(
                        items = navItems.map {
                            GlassNavigationItem(
                                icon = it.icon,
                                label = it.label,
                                contentDescription = it.label,
                            )
                        },
                        selectedIndex = selection.selectedIndex,
                        onSelect = { selection.select(it) },
                        backdrop = effectiveBackdrop,
                        state = railState,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    NavigationRail(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 8.dp),
                    ) {
                        navItems.forEachIndexed { index, item ->
                            NavigationRailItem(
                                selected = selection.selectedIndex == index,
                                onClick = { selection.select(index) },
                                icon = item.icon,
                                label = item.label,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsIconAction(onClick: () -> Unit) {
    val glassActive = LocalGlassActive.current
    val backdrop = LocalPageBackdrop.current
    if (glassActive && backdrop != null) {
        GlassIconButton(onClick = onClick) {
            Icon(
                imageVector = TallyIcons.Settings,
                contentDescription = "设置",
                modifier = Modifier.size(28.dp),
            )
        }
    } else {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = TallyIcons.Settings,
                contentDescription = "设置",
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun BackIconAction(onClick: () -> Unit) {
    val glassActive = LocalGlassActive.current
    val backdrop = LocalPageBackdrop.current
    if (glassActive && backdrop != null) {
        GlassIconButton(onClick = onClick) {
            Icon(
                imageVector = TallyIcons.Back,
                contentDescription = "返回",
                modifier = Modifier.size(28.dp),
            )
        }
    } else {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = TallyIcons.Back,
                contentDescription = "返回",
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun RecordOverviewPage(
    transactions: List<Transaction>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onOpenSettings: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val backdrop = LocalPageBackdrop.current
    val income = remember(transactions) { transactions.filter { it.type == 1 }.sumOf { it.amount } }
    val expense = remember(transactions) { transactions.filter { it.type == 0 }.sumOf { it.amount } }
    val balance = income - expense

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TallyTopAppBar(
                title = "记账",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                actions = { SettingsIconAction(onOpenSettings) },
            )
        },
    ) { innerPadding ->
        val contentPadding = combineScrollPadding(innerPadding, extraBottom = bottomClearance + 16.dp)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            overscrollEffect = null,
            contentPadding = contentPadding,
        ) {
            item(key = "hero") {
                SmallTitle(text = "账本概览")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "累计结余",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(balance),
                            style = MiuixTheme.textStyles.title1,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MetricColumn(
                                label = "总收入",
                                value = formatCurrency(income),
                                valueColor = FinanceColors.income,
                                modifier = Modifier.weight(1f),
                            )
                            MetricColumn(
                                label = "总支出",
                                value = formatCurrency(expense),
                                valueColor = FinanceColors.expense,
                                modifier = Modifier.weight(1f),
                            )
                            MetricColumn(
                                label = "账单数",
                                value = "${transactions.size} 笔",
                                valueColor = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            item(key = "recent_title") {
                SmallTitle(text = "最近账单")
            }
            if (transactions.isEmpty()) {
                item(key = "empty") {
                    EmptyNoticeCard("暂无账单记录", "Phase 2 将接入完整日历记账与快速记一笔编辑器。")
                }
            } else {
                items(
                    items = transactions.take(8),
                    key = { it.id },
                ) { tx ->
                    TransactionPreviewRow(tx)
                }
            }
        }
    }
}

@Composable
private fun DetailsOverviewPage(
    transactions: List<Transaction>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onOpenSettings: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val backdrop = LocalPageBackdrop.current

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TallyTopAppBar(
                title = "明细",
                subtitle = "共 ${transactions.size} 笔",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                actions = { SettingsIconAction(onOpenSettings) },
            )
        },
    ) { innerPadding ->
        val contentPadding = combineScrollPadding(innerPadding, extraBottom = bottomClearance + 16.dp)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            overscrollEffect = null,
            contentPadding = contentPadding,
        ) {
            item(key = "header") { SmallTitle(text = "全部交易") }
            if (transactions.isEmpty()) {
                item(key = "empty") { EmptyNoticeCard("暂无明细", "添加账单后将在此按时间线展示。") }
            } else {
                items(items = transactions.take(50), key = { it.id }) { tx ->
                    TransactionPreviewRow(tx)
                }
            }
        }
    }
}

@Composable
private fun BudgetOverviewPage(
    transactions: List<Transaction>,
    goals: List<Goal>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onOpenSettings: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val backdrop = LocalPageBackdrop.current
    val totalExpense = remember(transactions) { transactions.filter { it.type == 0 }.sumOf { it.amount } }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TallyTopAppBar(
                title = "预算",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                actions = { SettingsIconAction(onOpenSettings) },
            )
        },
    ) { innerPadding ->
        val contentPadding = combineScrollPadding(innerPadding, extraBottom = bottomClearance + 16.dp)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            overscrollEffect = null,
            contentPadding = contentPadding,
        ) {
            item(key = "budget_summary") {
                SmallTitle(text = "预算与目标")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MetricColumn(
                            label = "累计支出",
                            value = formatCurrency(totalExpense),
                            valueColor = FinanceColors.expense,
                            modifier = Modifier.weight(1f),
                        )
                        MetricColumn(
                            label = "储蓄目标",
                            value = "${goals.size} 个",
                            valueColor = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item(key = "goals_title") { SmallTitle(text = "存钱目标") }
            if (goals.isEmpty()) {
                item(key = "empty") { EmptyNoticeCard("暂无储蓄目标", "Phase 2 将迁移完整预算卡片与目标进度管理。") }
            } else {
                items(items = goals, key = { it.id }) { goal ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = goal.name ?: "未命名目标",
                                style = MiuixTheme.textStyles.headline2,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${formatCurrency(goal.savedAmount)} / ${formatCurrency(goal.targetAmount)}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetsOverviewPage(
    assets: List<AssetAccount>,
    bigItems: List<BigItem>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onOpenSettings: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val backdrop = LocalPageBackdrop.current
    val netAssets = remember(assets) { assets.sumOf { it.amount } }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TallyTopAppBar(
                title = "资产",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                actions = { SettingsIconAction(onOpenSettings) },
            )
        },
    ) { innerPadding ->
        val contentPadding = combineScrollPadding(innerPadding, extraBottom = bottomClearance + 16.dp)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            overscrollEffect = null,
            contentPadding = contentPadding,
        ) {
            item(key = "summary") {
                SmallTitle(text = "资产总览")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "净资产",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(netAssets),
                            style = MiuixTheme.textStyles.title1,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${assets.size} 个账户 · ${bigItems.size} 件大件",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
            item(key = "accounts_title") { SmallTitle(text = "资产账户") }
            if (assets.isEmpty()) {
                item(key = "empty") { EmptyNoticeCard("暂无资产账户", "Phase 2 将接入完整账户、转账与大件管理。") }
            } else {
                items(items = assets, key = { it.id }) { asset ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = asset.name ?: "未命名账户",
                                    style = MiuixTheme.textStyles.headline2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = asset.assetCategory?.takeIf { it.isNotBlank() } ?: when (asset.type) {
                                        1 -> "负债"
                                        2 -> "借出"
                                        3 -> "理财"
                                        4 -> "分期"
                                        else -> "资产"
                                    },
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Text(
                                text = formatCurrency(asset.amount),
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                color = if (asset.amount >= 0) MiuixTheme.colorScheme.onSurface else FinanceColors.expense,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsOverviewPage(
    transactions: List<Transaction>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onOpenSettings: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val backdrop = LocalPageBackdrop.current
    val topCategories = remember(transactions) {
        transactions
            .filter { it.type == 0 }
            .groupBy { it.category ?: "其他" }
            .map { (cat, list) -> cat to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
            .take(6)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TallyTopAppBar(
                title = "统计",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                actions = { SettingsIconAction(onOpenSettings) },
            )
        },
    ) { innerPadding ->
        val contentPadding = combineScrollPadding(innerPadding, extraBottom = bottomClearance + 16.dp)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            overscrollEffect = null,
            contentPadding = contentPadding,
        ) {
            item(key = "title") { SmallTitle(text = "支出分类排行") }
            if (topCategories.isEmpty()) {
                item(key = "empty") { EmptyNoticeCard("暂无统计数据", "Phase 2 将接入纯 Compose 原生统计图表。") }
            } else {
                item(key = "rank_card") {
                    val maxValue = topCategories.maxOf { it.second }.coerceAtLeast(0.01)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            topCategories.forEachIndexed { idx, (category, amount) ->
                                val ratio = (amount / maxValue).toFloat().coerceIn(0.04f, 1f)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = category,
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = formatCurrency(amount),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MiuixTheme.colorScheme.secondaryContainer),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(MiuixTheme.colorScheme.primary),
                                    )
                                }
                                if (idx < topCategories.lastIndex) {
                                    Spacer(Modifier.height(12.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)

    CompositionLocalProvider(LocalPageBackdrop provides if (blurActive) backdrop else null) {
        Scaffold(
            containerColor = pageBackground,
            topBar = {
                TallyTopAppBar(
                    title = "设置",
                    glass = glassActive,
                    blurEnabled = blurActive,
                    pageBackground = pageBackground,
                    backdrop = if (blurActive) backdrop else null,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = { BackIconAction(onBack) },
                )
            },
        ) { innerPadding ->
            val contentPadding = combineScrollPadding(innerPadding, extraBottom = 24.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
            ) {
                SmallTitle(text = "个性化")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = "外观与导航",
                        summary = "主题模式、Monet 取色、OS4 Glass、液态玻璃导航栏",
                        startAction = {
                            Icon(
                                imageVector = TallyIcons.Appearance,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = MiuixTheme.colorScheme.primary,
                            )
                        },
                        onClick = onOpenAppearance,
                    )
                }

                SmallTitle(text = "即将迁移（Phase 3）")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = "分类与多账本",
                        summary = "收支分类、二级分类、多账本与 AA 记账",
                        startAction = { Icon(TallyIcons.Tune, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        enabled = false,
                        onClick = {},
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "备份与 WebDAV 同步",
                        summary = "ZIP/CSV 导入导出、云端自动同步",
                        startAction = { Icon(TallyIcons.Cloud, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        enabled = false,
                        onClick = {},
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "自动化与 AI 记账",
                        summary = "无障碍监听、小爱劫持、向量分类与 AI 对话",
                        startAction = { Icon(TallyIcons.Notifications, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        enabled = false,
                        onClick = {},
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "安全与隐私",
                        summary = "应用锁、生物识别、关于与开源许可",
                        startAction = { Icon(TallyIcons.Security, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        enabled = false,
                        onClick = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettingsScreen(
    appearance: TallyAppearance,
    onUpdateAppearance: (TallyAppearance) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val isDark = LocalIsDarkTheme.current
    val pageBackground = LocalPageBackground.current
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val wallpaperAvailable = remember(context) { isWallpaperPaletteAvailable(context) }
    val density = LocalDensity.current
    val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val previewLiquidBackdrop = rememberLiquidLayerBackdrop {
        drawRect(pageBackground)
        drawContent()
    }
    var previewIndex by remember { mutableStateOf(0) }
    var previewInteracting by remember { mutableStateOf(false) }

    val themeModeLabels = remember { listOf("跟随系统", "浅色模式", "深色模式") }
    val keyColorOptions = remember(wallpaperAvailable) {
        buildList {
            add(if (wallpaperAvailable) "系统壁纸" else "系统壁纸（当前设备不支持）")
            addAll(KEY_COLOR_LABELS)
        }
    }
    val navStyleLabels = remember { listOf("Miuix 悬浮", "OS4 Glass", "Liquid Glass 液态玻璃") }
    val pagerModeLabels = remember { listOf("原生滑动", "交叉轴拦截（推荐）") }
    val previewItems = remember {
        listOf(
            TallyNavItem(TAB_RECORD, "记账", TallyIcons.TabRecord),
            TallyNavItem(TAB_DETAILS, "明细", TallyIcons.TabDetails),
            TallyNavItem(TAB_BUDGET, "预算", TallyIcons.TabBudget),
            TallyNavItem(TAB_ASSETS, "资产", TallyIcons.TabAssets),
        )
    }

    CompositionLocalProvider(LocalPageBackdrop provides if (blurActive) backdrop else null) {
        Scaffold(
            containerColor = pageBackground,
            topBar = {
                TallyTopAppBar(
                    title = "外观与导航",
                    glass = glassActive,
                    blurEnabled = blurActive,
                    pageBackground = pageBackground,
                    backdrop = if (blurActive) backdrop else null,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = { BackIconAction(onBack) },
                )
            },
        ) { innerPadding ->
            val contentPadding = combineScrollPadding(innerPadding, extraBottom = 24.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(rememberScrollState(), enabled = !previewInteracting)
                    .padding(contentPadding),
            ) {
                SmallTitle(text = "主题与色彩")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    DropdownSettingRow(
                        title = "主题模式",
                        items = themeModeLabels,
                        selectedIndex = appearance.themeMode.coerceIn(0, 2),
                        onSelectedIndexChange = { onUpdateAppearance(appearance.copy(themeMode = it)) },
                    )
                    HorizontalDivider()
                    SwitchPreference(
                        title = "深色模式纯黑背景",
                        summary = "OLED 屏幕下使用 #000000 纯黑画布",
                        checked = appearance.pureBlackDark,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(pureBlackDark = it)) },
                    )
                    HorizontalDivider()
                    SwitchPreference(
                        title = "Monet 动态取色",
                        summary = "基于壁纸或预置种子色生成 Miuix 调色板",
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
                    HorizontalDivider()
                    DropdownSettingRow(
                        title = "种子颜色",
                        items = keyColorOptions,
                        selectedIndex = appearance.keyColorIndex.coerceIn(0, keyColorOptions.lastIndex),
                        enabled = appearance.monetEnabled,
                        onSelectedIndexChange = { onUpdateAppearance(appearance.copy(keyColorIndex = it)) },
                    )
                    HorizontalDivider()
                    DropdownSettingRow(
                        title = "调色板风格",
                        items = PALETTE_STYLE_LABELS,
                        selectedIndex = appearance.paletteStyle.coerceIn(0, PALETTE_STYLE_LABELS.lastIndex),
                        enabled = appearance.monetEnabled,
                        onSelectedIndexChange = { onUpdateAppearance(appearance.copy(paletteStyle = it)) },
                    )
                    HorizontalDivider()
                    DropdownSettingRow(
                        title = "色彩规范",
                        items = COLOR_SPEC_LABELS,
                        selectedIndex = appearance.colorSpec.coerceIn(0, COLOR_SPEC_LABELS.lastIndex),
                        enabled = appearance.monetEnabled,
                        onSelectedIndexChange = { onUpdateAppearance(appearance.copy(colorSpec = it)) },
                    )
                }

                SmallTitle(text = "模糊与材质")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    SwitchPreference(
                        title = "实时背景模糊",
                        summary = if (shaderSupported) "启用顶栏/底栏与弹窗实时模糊" else "当前系统不支持 RuntimeShader（需 Android 13+）",
                        checked = appearance.blurEnabled && shaderSupported,
                        enabled = shaderSupported,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(blurEnabled = it)) },
                    )
                    HorizontalDivider()
                    SwitchPreference(
                        title = "OS4 Glass 材质",
                        summary = "顶栏、对话框与抽屉采用 Miuix 0.9.5 Glass 风格",
                        checked = appearance.useGlassStyle,
                        enabled = blurActive,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(useGlassStyle = it)) },
                    )
                }

                SmallTitle(text = "导航栏预览与样式")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .height(88.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .liquidLayerBackdrop(previewLiquidBackdrop),
                            contentAlignment = Alignment.Center,
                        ) {
                            TallyNavigationBar(
                                items = previewItems,
                                selectedIndex = previewIndex,
                                onSelect = { previewIndex = it },
                                floating = appearance.floatingNavBar,
                                style = appearance.floatingNavBarStyle,
                                selectedColor = MiuixTheme.colorScheme.primary,
                                background = pageBackground,
                                backdrop = if (blurActive) backdrop else null,
                                liquidBackdrop = if (blurActive) previewLiquidBackdrop else null,
                                isDark = isDark,
                                liquidBarBlurRadiusPx = with(density) {
                                    normalizeLiquidBlur(appearance.liquidBarBlurRadius).dp.toPx()
                                },
                                defaultWindowInsetsPadding = false,
                                modifier = Modifier.lockBarGestures { previewInteracting = it },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        SwitchPreference(
                            title = "悬浮底部导航栏",
                            summary = "关闭则恢复贴底标准 Miuix 导航栏",
                            checked = appearance.floatingNavBar,
                            onCheckedChange = { onUpdateAppearance(appearance.copy(floatingNavBar = it)) },
                        )
                        HorizontalDivider()
                        DropdownSettingRow(
                            title = "悬浮导航栏风格",
                            items = navStyleLabels,
                            selectedIndex = appearance.floatingNavBarStyle.coerceIn(0, navStyleLabels.lastIndex),
                            enabled = appearance.floatingNavBar,
                            onSelectedIndexChange = { onUpdateAppearance(appearance.copy(floatingNavBarStyle = it)) },
                        )
                        if (appearance.floatingNavBar && appearance.floatingNavBarStyle == 2) {
                            HorizontalDivider()
                            SliderPreference(
                                title = "Liquid Glass 模糊强度",
                                value = appearance.liquidBarBlurRadius,
                                valueRange = LIQUID_BLUR_MIN..LIQUID_BLUR_MAX,
                                onValueChange = {
                                    onUpdateAppearance(appearance.copy(liquidBarBlurRadius = normalizeLiquidBlur(it)))
                                },
                                summary = "${appearance.liquidBarBlurRadius.roundToInt()} dp",
                            )
                        }
                    }
                }

                SmallTitle(text = "交互与显示")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    SwitchPreference(
                        title = "边缘侧滑返回",
                        summary = "在二级页面支持从左侧滑返回",
                        checked = appearance.swipeBackEnabled,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(swipeBackEnabled = it)) },
                    )
                    HorizontalDivider()
                    DropdownSettingRow(
                        title = "Pager 手势拦截",
                        items = pagerModeLabels,
                        selectedIndex = appearance.pagerInterceptionMode.coerceIn(0, 1),
                        onSelectedIndexChange = { onUpdateAppearance(appearance.copy(pagerInterceptionMode = it)) },
                    )
                    HorizontalDivider()
                    SliderPreference(
                        title = "全局界面缩放",
                        value = appearance.uiScale,
                        valueRange = UI_SCALE_MIN..UI_SCALE_MAX,
                        onValueChange = {
                            val snapped = (it * 20f).roundToInt() / 20f
                            onUpdateAppearance(appearance.copy(uiScale = normalizeUiScale(snapped)))
                        },
                        summary = "${(appearance.uiScale * 100f).roundToInt()}%",
                    )
                }

                SmallTitle(text = "主导航标签")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    SwitchPreference(
                        title = "显示「明细」标签",
                        checked = appearance.showDetailsTab,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(showDetailsTab = it)) },
                    )
                    HorizontalDivider()
                    SwitchPreference(
                        title = "显示「预算」标签",
                        checked = appearance.showBudgetTab,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(showBudgetTab = it)) },
                    )
                    HorizontalDivider()
                    SwitchPreference(
                        title = "显示「资产」标签",
                        checked = appearance.showAssetsTab,
                        onCheckedChange = { onUpdateAppearance(appearance.copy(showAssetsTab = it)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DropdownSettingRow(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    enabled: Boolean = true,
) {
    val glassActive = LocalGlassActive.current
    val backdrop = LocalPageBackdrop.current
    if (glassActive && backdrop != null) {
        GlassDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            backdrop = backdrop,
            enabled = enabled,
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun AppLockOverlay(
    onVerifyPassword: (String) -> Boolean,
    onRequestBiometric: (() -> Unit)?,
) {
    var pinText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalPageBackground.current)
            .imePadding()
            .padding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Horizontal).asPaddingValues()),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = TallyIcons.Security,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "柏芸记账已锁定",
                    style = MiuixTheme.textStyles.title3,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "请输入密码或使用生物识别解锁",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(16.dp))
                TextField(
                    value = pinText,
                    onValueChange = { pinText = it },
                    label = "解锁密码",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val ok = onVerifyPassword(pinText)
                        errorMessage = if (ok) null else "密码不正确，请重试"
                    },
                    colors = primaryButtonColors(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "解锁",
                        style = MiuixTheme.textStyles.button,
                    )
                }
                if (onRequestBiometric != null) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRequestBiometric,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "使用生物识别解锁",
                            style = MiuixTheme.textStyles.button,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.headline2,
            color = valueColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun TransactionPreviewRow(tx: Transaction) {
    val isIncome = tx.type == 1
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.category ?: "未分类",
                    style = MiuixTheme.textStyles.headline2,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                val subtitle = tx.remark?.takeIf { it.isNotBlank() } ?: tx.note?.takeIf { it.isNotBlank() }
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = (if (isIncome) "+" else "-") + formatCurrency(abs(tx.amount)),
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                color = if (isIncome) FinanceColors.income else FinanceColors.expense,
            )
        }
    }
}

@Composable
private fun EmptyNoticeCard(title: String, subtitle: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.headline2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

private fun formatCurrency(value: Double): String =
    String.format(Locale.CHINA, "¥%.2f", value)

@Composable
private fun <T> LiveData<T>.observeAsStateCompat(initial: T): State<T> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember(this) { mutableStateOf(value ?: initial) }
    DisposableEffect(this, lifecycleOwner) {
        val observer = Observer<T> { next ->
            if (next != null) {
                state.value = next
            }
        }
        observe(lifecycleOwner, observer)
        onDispose { removeObserver(observer) }
    }
    return state
}
