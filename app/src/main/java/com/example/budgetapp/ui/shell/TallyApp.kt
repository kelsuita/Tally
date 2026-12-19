package com.example.budgetapp.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.lerp
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.budgetapp.ui.components.LocalSnackbarHostState
import com.example.budgetapp.ui.components.TallyNavItem
import com.example.budgetapp.ui.components.TallyNavigationBar
import com.example.budgetapp.ui.components.TallyTopAppBar
import com.example.budgetapp.ui.components.combineScrollPadding
import com.example.budgetapp.ui.components.isMiuixWideWindow
import com.example.budgetapp.ui.components.lockBarGestures
import com.example.budgetapp.ui.components.rememberSelectionCoordinator
import com.example.budgetapp.ui.editors.AssetEditorSheet
import com.example.budgetapp.ui.editors.AssetTransferSheet
import com.example.budgetapp.ui.editors.BigItemEditorSheet
import com.example.budgetapp.ui.editors.BudgetSettingSheet
import com.example.budgetapp.ui.editors.GoalEditorSheet
import com.example.budgetapp.ui.editors.QuickReimburseDialog
import com.example.budgetapp.ui.editors.RecordEditorSheet
import com.example.budgetapp.ui.features.AiChatScreen
import com.example.budgetapp.ui.features.FinancialReportScreen
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.navigation.TallyRoute
import com.example.budgetapp.ui.pages.AssetsPage
import com.example.budgetapp.ui.pages.BudgetPage
import com.example.budgetapp.ui.pages.DetailsPage
import com.example.budgetapp.ui.pages.RecordPage
import com.example.budgetapp.ui.pages.StatsPage
import com.example.budgetapp.ui.pages.TopBarActionButton
import com.example.budgetapp.ui.settings.AaLedgerScreen
import com.example.budgetapp.ui.settings.AboutScreen
import com.example.budgetapp.ui.settings.AiSettingsScreen
import com.example.budgetapp.ui.settings.AutomationSettingsScreen
import com.example.budgetapp.ui.settings.BackupSyncScreen
import com.example.budgetapp.ui.settings.CategorySettingsScreen
import com.example.budgetapp.ui.settings.LedgerManagerScreen
import com.example.budgetapp.ui.settings.SecuritySettingsScreen
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalIsDarkTheme
import com.example.budgetapp.ui.theme.LocalLiquidBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.LocalShellBackdrop
import com.example.budgetapp.ui.theme.isWallpaperPaletteAvailable
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.viewmodel.FinanceViewModel
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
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

/**
 * Shell 级唯一弹窗状态，保证同时仅有一个编辑抽屉/弹窗处于打开态，且始终保持组合完成退场动画。
 */
private sealed interface ActiveModal {
    data class RecordEditor(val editingTx: Transaction? = null, val initialDate: LocalDate = LocalDate.now()) : ActiveModal
    data class AssetEditor(val editingAsset: AssetAccount? = null) : ActiveModal
    data object AssetTransfer : ActiveModal
    data class BigItemEditor(val editingItem: BigItem? = null) : ActiveModal
    data class BudgetSetting(val month: YearMonth = YearMonth.now()) : ActiveModal
    data class GoalEditor(val editingGoal: Goal? = null) : ActiveModal
    data class QuickReimburse(val tx: Transaction) : ActiveModal
}

@Composable
fun TallyApp(
    viewModel: FinanceViewModel,
    appearance: TallyAppearance,
    onUpdateAppearance: (TallyAppearance) -> Unit,
    requestedTabId: String?,
    onConsumeRequestedTab: () -> Unit,
    requestedRoute: TallyRoute?,
    onConsumeRequestedRoute: () -> Unit,
    quickRecordRequested: Boolean,
    onConsumeQuickRecord: () -> Unit,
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
        if (requestedRoute != null) {
            backStack.removeAll { it == requestedRoute }
            backStack.add(requestedRoute)
            onConsumeRequestedRoute()
        }
    }

    val pushRoute: (TallyRoute) -> Unit = { route ->
        backStack.removeAll { it == route }
        backStack.add(route)
    }
    val popRoute: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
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
                    quickRecordRequested = quickRecordRequested,
                    onConsumeQuickRecord = onConsumeQuickRecord,
                    onOpenSettings = { pushRoute(TallyRoute.Settings) },
                    onNavigate = pushRoute,
                )
            }
            entry<TallyRoute.Settings>(swipeDismiss = swipeDismiss) {
                SettingsScreen(
                    onBack = popRoute,
                    onNavigate = pushRoute,
                )
            }
            entry<TallyRoute.AppearanceSettings>(swipeDismiss = swipeDismiss) {
                AppearanceSettingsScreen(
                    appearance = appearance,
                    onUpdateAppearance = onUpdateAppearance,
                    onBack = popRoute,
                )
            }
            entry<TallyRoute.CategorySettings>(swipeDismiss = swipeDismiss) {
                CategorySettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.LedgerManager>(swipeDismiss = swipeDismiss) {
                LedgerManagerScreen(
                    viewModel = viewModel,
                    onBack = popRoute,
                    onOpenAaLedger = { id -> pushRoute(TallyRoute.AaLedger(id)) },
                )
            }
            entry<TallyRoute.AaLedger>(swipeDismiss = swipeDismiss) { route ->
                AaLedgerScreen(
                    ledgerId = route.ledgerId,
                    viewModel = viewModel,
                    onBack = popRoute,
                )
            }
            entry<TallyRoute.BackupSync>(swipeDismiss = swipeDismiss) {
                BackupSyncScreen(
                    viewModel = viewModel,
                    onBack = popRoute,
                )
            }
            entry<TallyRoute.AutomationSettings>(swipeDismiss = swipeDismiss) {
                AutomationSettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.AiChat>(swipeDismiss = swipeDismiss) { route ->
                AiChatScreen(
                    viewModel = viewModel,
                    screenshotPath = route.screenshotPath,
                    onBack = popRoute,
                    onOpenAiSettings = { pushRoute(TallyRoute.AiSettings) },
                )
            }
            entry<TallyRoute.AiSettings>(swipeDismiss = swipeDismiss) {
                AiSettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.FinancialReport>(swipeDismiss = swipeDismiss) {
                FinancialReportScreen(onBack = popRoute)
            }
            entry<TallyRoute.SecuritySettings>(swipeDismiss = swipeDismiss) {
                SecuritySettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.About>(swipeDismiss = swipeDismiss) {
                AboutScreen(onBack = popRoute)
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
    quickRecordRequested: Boolean,
    onConsumeQuickRecord: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigate: (TallyRoute) -> Unit,
) {
    val pageBackground = LocalPageBackground.current
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val isDark = LocalIsDarkTheme.current
    val wideWindow = isMiuixWideWindow()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val showMessage: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg ->
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = msg,
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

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
    var budgetRevision by remember { mutableIntStateOf(0) }

    var activeModal by remember { mutableStateOf<ActiveModal?>(null) }
    var lastRecordModal by remember { mutableStateOf(ActiveModal.RecordEditor()) }
    var lastAssetModal by remember { mutableStateOf(ActiveModal.AssetEditor()) }
    var lastBigItemModal by remember { mutableStateOf(ActiveModal.BigItemEditor()) }
    var lastBudgetModal by remember { mutableStateOf(ActiveModal.BudgetSetting()) }
    var lastGoalModal by remember { mutableStateOf(ActiveModal.GoalEditor()) }
    var lastReimburseTx by remember { mutableStateOf<Transaction?>(null) }

    LaunchedEffect(requestedTabId, navItems) {
        if (!requestedTabId.isNullOrBlank()) {
            val targetIdx = navItems.indexOfFirst { it.id == requestedTabId }
            if (targetIdx >= 0) {
                selection.select(targetIdx)
            }
            onConsumeRequestedTab()
        }
    }

    LaunchedEffect(quickRecordRequested) {
        if (quickRecordRequested) {
            val modal = ActiveModal.RecordEditor(editingTx = null, initialDate = LocalDate.now())
            lastRecordModal = modal
            activeModal = modal
            onConsumeQuickRecord()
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
    val ledgers by viewModel.allLedgers.observeAsStateCompat(emptyList())
    val multiLedgerEnabled by viewModel.multiLedgerEnabled.observeAsStateCompat(false)
    val activeLedgerId by viewModel.activeLedgerId.observeAsStateCompat(1L)
    val pendingReimburse by viewModel.pendingReimburseTransactionsLive.observeAsStateCompat(emptyList())

    val crossAxis = appearance.pagerInterceptionMode == 1
    val flingBehavior = PagerDefaults.flingBehavior(state = pagerState)
    val railState = rememberGlassNavigationRailState(initialExpanded = true)

    CompositionLocalProvider(
        LocalShellBackdrop provides effectiveBackdrop,
        LocalPageBackdrop provides effectiveBackdrop,
        LocalLiquidBackdrop provides effectiveLiquidBackdrop,
        LocalSnackbarHostState provides snackbarHostState,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            snackbarHost = {
                SnackbarHost(
                    state = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (wideWindow) 12.dp else 4.dp),
                )
            },
            bottomBar = {
                if (!wideWindow) {
                    val useLiquidBarLock = appearance.floatingNavBar && appearance.floatingNavBarStyle == 2
                    TallyNavigationBar(
                        items = navItems,
                        selectedIndex = selection.selectedIndex.coerceIn(0, (navItems.size - 1).coerceAtLeast(0)),
                        onSelect = { selection.select(it) },
                        floating = appearance.floatingNavBar,
                        style = appearance.floatingNavBarStyle,
                        selectedColor = MiuixTheme.colorScheme.primary,
                        background = pageBackground,
                        backdrop = effectiveBackdrop,
                        liquidBackdrop = effectiveLiquidBackdrop,
                        isDark = isDark,
                        liquidBarBlurRadiusPx = liquidBlurPx,
                        modifier = if (useLiquidBarLock) {
                            Modifier.lockBarGestures { barInteracting = it }
                        } else {
                            Modifier
                        },
                    )
                }
            },
        ) { innerPadding ->
            val railInset = when {
                !wideWindow -> 0.dp
                glassActive && effectiveBackdrop != null -> lerp(0.dp, 262.dp, railState.progress)
                else -> 88.dp
            }
            val pagerRecordModifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
                .then(if (effectiveBackdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .then(
                    if (effectiveLiquidBackdrop != null && appearance.floatingNavBar && appearance.floatingNavBarStyle == 2) {
                        Modifier.liquidLayerBackdrop(liquidBackdrop)
                    } else {
                        Modifier
                    },
                )
            Box(modifier = Modifier.fillMaxSize()) {
                Box(modifier = pagerRecordModifier) {
                    HorizontalPager(
                        state = pagerState,
                        key = { idx -> navItems.getOrNull(idx)?.id ?: idx },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = railInset)
                            .then(
                                if (crossAxis) {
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
                            PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal)
                        },
                    ) { index ->
                        val item = navItems.getOrNull(index) ?: return@HorizontalPager
                        val bottomBarClearance = innerPadding.calculateBottomPadding()
                        when (item.id) {
                            TAB_RECORD -> RecordPage(
                                transactions = transactions,
                                assets = assets,
                                ledgers = ledgers,
                                multiLedgerEnabled = multiLedgerEnabled,
                                activeLedgerId = activeLedgerId,
                                budgetRevision = budgetRevision,
                                bottomClearance = bottomBarClearance,
                                onSelectLedger = { viewModel.selectLedger(it) },
                                onAddRecord = { date ->
                                    val m = ActiveModal.RecordEditor(editingTx = null, initialDate = date)
                                    lastRecordModal = m
                                    activeModal = m
                                },
                                onEditRecord = { tx ->
                                    val m = ActiveModal.RecordEditor(editingTx = tx)
                                    lastRecordModal = m
                                    activeModal = m
                                },
                                onOpenAiChat = { onNavigate(TallyRoute.AiChat()) },
                                onOpenSettings = onOpenSettings,
                            )

                            TAB_DETAILS -> DetailsPage(
                                transactions = transactions,
                                assets = assets,
                                bottomClearance = bottomBarClearance,
                                onEditRecord = { tx ->
                                    val m = ActiveModal.RecordEditor(editingTx = tx)
                                    lastRecordModal = m
                                    activeModal = m
                                },
                                onOpenSettings = onOpenSettings,
                            )

                            TAB_BUDGET -> BudgetPage(
                                transactions = transactions,
                                goals = goals,
                                pendingReimburse = pendingReimburse,
                                budgetRevision = budgetRevision,
                                bottomClearance = bottomBarClearance,
                                onOpenBudgetSettings = { month ->
                                    val m = ActiveModal.BudgetSetting(month)
                                    lastBudgetModal = m
                                    activeModal = m
                                },
                                onAddGoal = {
                                    val m = ActiveModal.GoalEditor(null)
                                    lastGoalModal = m
                                    activeModal = m
                                },
                                onEditGoal = { goal ->
                                    val m = ActiveModal.GoalEditor(goal)
                                    lastGoalModal = m
                                    activeModal = m
                                },
                                onQuickReimburse = { tx ->
                                    lastReimburseTx = tx
                                    activeModal = ActiveModal.QuickReimburse(tx)
                                },
                                onOpenSettings = onOpenSettings,
                            )

                            TAB_ASSETS -> AssetsPage(
                                assets = assets,
                                bigItems = bigItems,
                                transactions = transactions,
                                bottomClearance = bottomBarClearance,
                                onAddAsset = {
                                    val m = ActiveModal.AssetEditor(null)
                                    lastAssetModal = m
                                    activeModal = m
                                },
                                onEditAsset = { asset ->
                                    val m = ActiveModal.AssetEditor(asset)
                                    lastAssetModal = m
                                    activeModal = m
                                },
                                onOpenTransfer = { activeModal = ActiveModal.AssetTransfer },
                                onAddBigItem = {
                                    val m = ActiveModal.BigItemEditor(null)
                                    lastBigItemModal = m
                                    activeModal = m
                                },
                                onEditBigItem = { bigItem ->
                                    val m = ActiveModal.BigItemEditor(bigItem)
                                    lastBigItemModal = m
                                    activeModal = m
                                },
                                onOpenSettings = onOpenSettings,
                            )

                            TAB_STATS -> StatsPage(
                                transactions = transactions,
                                assets = assets,
                                bottomClearance = bottomBarClearance,
                                onEditRecord = { tx ->
                                    val m = ActiveModal.RecordEditor(editingTx = tx)
                                    lastRecordModal = m
                                    activeModal = m
                                },
                                onOpenReport = { onNavigate(TallyRoute.FinancialReport) },
                                onOpenSettings = onOpenSettings,
                            )
                        }
                    }
                }

                // 宽屏侧栏放在 Scaffold 内部（在 backdrop 外且在 MiuixPopupHost 之下）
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
                            selectedIndex = selection.selectedIndex.coerceIn(0, (navItems.size - 1).coerceAtLeast(0)),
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

            // 全部弹窗/抽屉保持在 Scaffold 宿主下常驻组合，确保退场动画完整且位于侧栏上方
            RecordEditorSheet(
                show = activeModal is ActiveModal.RecordEditor,
                editingTx = lastRecordModal.editingTx,
                initialDate = lastRecordModal.initialDate,
                assets = assets,
                ledgers = ledgers,
                multiLedgerEnabled = multiLedgerEnabled,
                activeLedgerId = activeLedgerId,
                viewModel = viewModel,
                onDismiss = { activeModal = null },
                onMessage = showMessage,
            )
            AssetEditorSheet(
                show = activeModal is ActiveModal.AssetEditor,
                editingAsset = lastAssetModal.editingAsset,
                viewModel = viewModel,
                onDismiss = { activeModal = null },
                onMessage = showMessage,
            )
            AssetTransferSheet(
                show = activeModal is ActiveModal.AssetTransfer,
                assets = assets,
                viewModel = viewModel,
                onDismiss = { activeModal = null },
                onMessage = showMessage,
            )
            BigItemEditorSheet(
                show = activeModal is ActiveModal.BigItemEditor,
                editingItem = lastBigItemModal.editingItem,
                viewModel = viewModel,
                onDismiss = { activeModal = null },
                onMessage = showMessage,
            )
            BudgetSettingSheet(
                show = activeModal is ActiveModal.BudgetSetting,
                month = lastBudgetModal.month,
                onDismiss = { activeModal = null },
                onSaved = { budgetRevision++ },
                onMessage = showMessage,
            )
            GoalEditorSheet(
                show = activeModal is ActiveModal.GoalEditor,
                editingGoal = lastGoalModal.editingGoal,
                viewModel = viewModel,
                onDismiss = { activeModal = null },
                onMessage = showMessage,
            )
            QuickReimburseDialog(
                show = activeModal is ActiveModal.QuickReimburse,
                tx = lastReimburseTx,
                assets = assets,
                viewModel = viewModel,
                onDismiss = { activeModal = null },
                onMessage = showMessage,
            )
        }
    }
}

@Composable
private fun SettingsScreen(
    onBack: () -> Unit,
    onNavigate: (TallyRoute) -> Unit,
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
                    navigationIcon = {
                        TopBarActionButton(
                            icon = TallyIcons.Back,
                            contentDescription = "返回",
                            onClick = onBack,
                        )
                    },
                )
            },
        ) { innerPadding ->
            val contentPadding = combineScrollPadding(innerPadding, extraBottom = 24.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(pageBackground)
                    .then(if (blurActive) Modifier.layerBackdrop(backdrop) else Modifier)
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(rememberScrollState(), overscrollEffect = null)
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
                        onClick = { onNavigate(TallyRoute.AppearanceSettings) },
                    )
                }

                SmallTitle(text = "账本与数据")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = "分类预设管理",
                        summary = "收支分类增删排序与二级分类管理",
                        startAction = { Icon(TallyIcons.Tags, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.CategorySettings) },
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "多账本与 AA 记账",
                        summary = "个人/旅行独立账本、多人 AA 分账与结算",
                        startAction = { Icon(TallyIcons.Book, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.LedgerManager) },
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "财务月报与年报",
                        summary = "收支画像、消费习惯亮点与 AI 点评",
                        startAction = { Icon(TallyIcons.TabStats, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.FinancialReport) },
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "备份与 WebDAV 同步",
                        summary = "ZIP/Excel 导出恢复、第三方账单导入、重复清理",
                        startAction = { Icon(TallyIcons.Cloud, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.BackupSync) },
                    )
                }

                SmallTitle(text = "智能与自动化")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = "AI 记账助手",
                        summary = "自然语言记账、识别草稿确认与账单问答",
                        startAction = { Icon(TallyIcons.Notes, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.AiChat()) },
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "AI 模型与提示词",
                        summary = "OpenAI 兼容接口配置、模型预设与自定义 Prompt",
                        startAction = { Icon(TallyIcons.Tune, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.AiSettings) },
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "无障碍、小爱与向量分类",
                        summary = "自动记账监听、HyperOS 4 小爱劫持与离线 BGE",
                        startAction = { Icon(TallyIcons.Notifications, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.AutomationSettings) },
                    )
                }

                SmallTitle(text = "安全与关于")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = "安全锁与通用偏好",
                        summary = "应用密码锁、生物识别、备注显示与支持币种",
                        startAction = { Icon(TallyIcons.Security, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.SecuritySettings) },
                    )
                    HorizontalDivider()
                    ArrowPreference(
                        title = "关于柏芸记账",
                        summary = "版本信息、包名与开源组件许可",
                        startAction = { Icon(TallyIcons.Info, contentDescription = null, modifier = Modifier.size(22.dp)) },
                        onClick = { onNavigate(TallyRoute.About) },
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
    val previewMiuixBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val previewLiquidBackdrop = rememberLiquidLayerBackdrop {
        drawRect(pageBackground)
        drawContent()
    }
    var previewIndex by remember { mutableIntStateOf(0) }
    var previewInteracting by remember { mutableStateOf(false) }
    var draftBlur by remember(appearance.liquidBarBlurRadius) { mutableStateOf(appearance.liquidBarBlurRadius) }
    var draftScale by remember(appearance.uiScale) { mutableStateOf(appearance.uiScale) }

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
                    navigationIcon = {
                        TopBarActionButton(
                            icon = TallyIcons.Back,
                            contentDescription = "返回",
                            onClick = onBack,
                        )
                    },
                )
            },
        ) { innerPadding ->
            val contentPadding = combineScrollPadding(innerPadding, extraBottom = 24.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(pageBackground)
                    .then(if (blurActive) Modifier.layerBackdrop(backdrop) else Modifier)
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(rememberScrollState(), enabled = !previewInteracting, overscrollEffect = null)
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
                                .height(108.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val useLiquidPreview = appearance.floatingNavBar && appearance.floatingNavBarStyle == 2
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .then(if (blurActive) Modifier.layerBackdrop(previewMiuixBackdrop) else Modifier)
                                    .then(
                                        if (blurActive && useLiquidPreview) {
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
                                backdrop = if (blurActive) previewMiuixBackdrop else null,
                                liquidBackdrop = if (blurActive && useLiquidPreview) previewLiquidBackdrop else null,
                                isDark = isDark,
                                liquidBarBlurRadiusPx = with(density) {
                                    normalizeLiquidBlur(draftBlur).dp.toPx()
                                },
                                defaultWindowInsetsPadding = false,
                                modifier = if (useLiquidPreview) {
                                    Modifier.lockBarGestures { previewInteracting = it }
                                } else {
                                    Modifier
                                },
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
                                value = draftBlur,
                                valueRange = LIQUID_BLUR_MIN..LIQUID_BLUR_MAX,
                                onValueChange = { draftBlur = normalizeLiquidBlur(it) },
                                onValueChangeFinished = {
                                    onUpdateAppearance(appearance.copy(liquidBarBlurRadius = normalizeLiquidBlur(draftBlur)))
                                },
                                summary = "${draftBlur.roundToInt()} dp",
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
                        value = draftScale,
                        valueRange = UI_SCALE_MIN..UI_SCALE_MAX,
                        onValueChange = { draftScale = normalizeUiScale((it * 20f).roundToInt() / 20f) },
                        onValueChangeFinished = {
                            onUpdateAppearance(appearance.copy(uiScale = normalizeUiScale(draftScale)))
                        },
                        summary = "${(draftScale * 100f).roundToInt()}%",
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
    val pinState = rememberTextFieldState()
    var errorMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) { /* 锁定期间拦截系统返回 */ }
    LaunchedEffect(Unit) {
        onRequestBiometric?.invoke()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalPageBackground.current)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
            .imePadding()
            .padding(
                WindowInsets.systemBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Vertical + WindowInsetsSides.Horizontal)
                    .asPaddingValues(),
            ),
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
                    state = pinState,
                    label = "解锁密码",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    outputTransformation = OutputTransformation {
                        if (length > 0) {
                            replace(0, length, "•".repeat(length))
                        }
                    },
                    onKeyboardAction = {
                        val ok = onVerifyPassword(pinState.text.toString())
                        errorMessage = if (ok) null else "密码不正确，请重试"
                    },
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
                        val ok = onVerifyPassword(pinState.text.toString())
                        errorMessage = if (ok) null else "密码不正确，请重试"
                    },
                    colors = primaryButtonColors(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "解锁", style = MiuixTheme.textStyles.button)
                }
                if (onRequestBiometric != null) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRequestBiometric,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = "使用生物识别解锁", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}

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
