package com.example.budgetapp.ui.shell

import android.content.Context
import android.os.Build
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
import androidx.compose.foundation.layout.ime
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.budgetapp.TallyBackPreview
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.findComponentActivity
import com.example.budgetapp.database.BigItem
import com.example.budgetapp.database.Goal
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.appearance.TallyAppearance
import com.example.budgetapp.ui.appearance.normalizeLiquidBlur
import com.example.budgetapp.ui.components.LocalSnackbarHostState
import com.example.budgetapp.ui.components.TallyNavItem
import com.example.budgetapp.ui.components.TallyNavigationBar
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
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
import com.example.budgetapp.ui.settings.AaLedgerScreen
import com.example.budgetapp.ui.settings.A11yRuleManagerScreen
import com.example.budgetapp.ui.settings.AboutScreen
import com.example.budgetapp.ui.settings.AiCategoryRulesScreen
import com.example.budgetapp.ui.settings.AiGuideScreen
import com.example.budgetapp.ui.settings.AiSettingsScreen
import com.example.budgetapp.ui.settings.AppearanceSettingsScreen
import com.example.budgetapp.ui.settings.AssetCategorySettingsScreen
import com.example.budgetapp.ui.settings.AssistantSettingsScreen
import com.example.budgetapp.ui.settings.AutoAssetRulesScreen
import com.example.budgetapp.ui.settings.AutoRenewalScreen
import com.example.budgetapp.ui.settings.AutoTrackLogScreen
import com.example.budgetapp.ui.settings.AutomationSettingsScreen
import com.example.budgetapp.ui.settings.BackupSyncScreen
import com.example.budgetapp.ui.settings.BudgetHistoryScreen
import com.example.budgetapp.ui.settings.CategorySettingsScreen
import com.example.budgetapp.ui.settings.CurrencySettingsScreen
import com.example.budgetapp.ui.settings.DefaultPageSettingsScreen
import com.example.budgetapp.ui.settings.DonateScreen
import com.example.budgetapp.ui.settings.FontSettingsScreen
import com.example.budgetapp.ui.settings.HapticSettingsScreen
import com.example.budgetapp.ui.settings.LedgerManagerScreen
import com.example.budgetapp.ui.settings.NavigationSettingsScreen
import com.example.budgetapp.ui.settings.OnboardingScreen
import com.example.budgetapp.ui.settings.OvertimeSettingsScreen
import com.example.budgetapp.ui.settings.PhotoBackupSettingsScreen
import com.example.budgetapp.ui.settings.PrivacyPolicyScreen
import com.example.budgetapp.ui.settings.RecordInteractionSettingsScreen
import com.example.budgetapp.ui.settings.RecurringRulesScreen
import com.example.budgetapp.ui.settings.ReimburseHistoryScreen
import com.example.budgetapp.ui.settings.SecuritySettingsScreen
import com.example.budgetapp.ui.settings.SettingsHubScreen
import com.example.budgetapp.ui.settings.UserNoticeScreen
import com.example.budgetapp.ui.settings.VectorLearningScreen
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalIsDarkTheme
import com.example.budgetapp.ui.theme.LocalLiquidBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.LocalShellBackdrop
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.util.LedgerManager
import com.example.budgetapp.viewmodel.FinanceViewModel
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride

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
    data class BudgetSetting(val month: YearMonth = YearMonth.now(), val period: com.example.budgetapp.util.MonthlyBudget.Period = com.example.budgetapp.util.MonthlyBudget.Period.MONTH) : ActiveModal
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
    val scope = rememberCoroutineScope()
    val popLock = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val pageBackground = LocalPageBackground.current
    val swipeDismiss = if (appearance.swipeBackEnabled) {
        NavSwipeDirection.LeftToRight
    } else {
        NavSwipeDirection.None
    }

    LaunchedEffect(requestedRoute) {
        if (requestedRoute != null) {
            if (backStack.lastOrNull() != requestedRoute) {
                backStack.removeAll { it == requestedRoute }
                backStack.add(requestedRoute)
            }
            onConsumeRequestedRoute()
        }
    }

    LaunchedEffect(requestedTabId, quickRecordRequested) {
        if ((!requestedTabId.isNullOrBlank() || quickRecordRequested) && backStack.size > 1) {
            // 小组件/快捷入口请求切 Tab 或快速记账时先回到 Shell 顶层
            backStack.removeAll { it != TallyRoute.Shell }
        }
    }

    val pushRoute: (TallyRoute) -> Unit = { route ->
        backStack.removeAll { it == route }
        backStack.add(route)
    }
    val popRoute: () -> Unit = {
        if (backStack.size > 1 && popLock.compareAndSet(false, true)) {
            backStack.removeLastOrNull()
            scope.launch {
                delay(220)
                popLock.set(false)
            }
        }
    }

    val context = LocalContext.current
    val activity = remember(context) { findComponentActivity(context) }
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val imeOpen by remember(density, imeInsets) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    if (Build.VERSION.SDK_INT >= 34 &&
        appearance.predictiveBackEnabled &&
        appearance.predictiveBackFix &&
        activity != null &&
        backStack.size > 1 &&
        !imeOpen &&
        !isLocked
    ) {
        TallyBackPreview(activity)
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
                popRoute()
            },
        ) {
            entry<TallyRoute.Shell> {
                val shellOnTop = backStack.lastOrNull() == TallyRoute.Shell
                TallyShell(
                    viewModel = viewModel,
                    appearance = appearance,
                    requestedTabId = if (shellOnTop) requestedTabId else null,
                    onConsumeRequestedTab = onConsumeRequestedTab,
                    quickRecordRequested = shellOnTop && quickRecordRequested,
                    onConsumeQuickRecord = onConsumeQuickRecord,
                    onOpenSettings = { pushRoute(TallyRoute.Settings) },
                    onNavigate = pushRoute,
                )
            }
            entry<TallyRoute.Settings>(swipeDismiss = swipeDismiss) {
                SettingsHubScreen(
                    viewModel = viewModel,
                    appearance = appearance,
                    onUpdateAppearance = onUpdateAppearance,
                    onBack = popRoute,
                    onNavigate = pushRoute,
                )
            }
            entry<TallyRoute.AppearanceSettings>(swipeDismiss = swipeDismiss) {
                AppearanceSettingsScreen(
                    appearance = appearance,
                    onUpdateAppearance = onUpdateAppearance,
                    onOpenFont = { pushRoute(TallyRoute.FontSettings) },
                    onOpenNavigation = { pushRoute(TallyRoute.NavigationSettings) },
                    onBack = popRoute,
                )
            }
            entry<TallyRoute.FontSettings>(swipeDismiss = swipeDismiss) {
                FontSettingsScreen(
                    appearance = appearance,
                    onUpdateAppearance = onUpdateAppearance,
                    onBack = popRoute,
                )
            }
            entry<TallyRoute.NavigationSettings>(swipeDismiss = swipeDismiss) {
                NavigationSettingsScreen(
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
                AutomationSettingsScreen(
                    onBack = popRoute,
                    onNavigate = pushRoute,
                )
            }
            entry<TallyRoute.AssistantSettings>(swipeDismiss = swipeDismiss) {
                AssistantSettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.A11yRuleManager>(swipeDismiss = swipeDismiss) {
                A11yRuleManagerScreen(onBack = popRoute)
            }
            entry<TallyRoute.AutoAssetRules>(swipeDismiss = swipeDismiss) {
                AutoAssetRulesScreen(onBack = popRoute)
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
                AiSettingsScreen(
                    onBack = popRoute,
                    onOpenAiGuide = { pushRoute(TallyRoute.AiGuide) },
                    onOpenAiCategoryRules = { pushRoute(TallyRoute.AiCategoryRules) },
                )
            }
            entry<TallyRoute.FinancialReport>(swipeDismiss = swipeDismiss) {
                FinancialReportScreen(onBack = popRoute)
            }
            entry<TallyRoute.SecuritySettings>(swipeDismiss = swipeDismiss) {
                SecuritySettingsScreen(
                    onBack = popRoute,
                    onOpenCurrency = { pushRoute(TallyRoute.CurrencySettings) },
                )
            }
            entry<TallyRoute.About>(swipeDismiss = swipeDismiss) {
                AboutScreen(onBack = popRoute, onNavigate = pushRoute)
            }
            entry<TallyRoute.DefaultPageSettings>(swipeDismiss = swipeDismiss) {
                DefaultPageSettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.RecordInteractionSettings>(swipeDismiss = swipeDismiss) {
                RecordInteractionSettingsScreen(
                    onBack = popRoute,
                    onOpenDefaultPage = { pushRoute(TallyRoute.DefaultPageSettings) },
                    onOpenHaptic = { pushRoute(TallyRoute.HapticSettings) },
                    onOpenOvertime = { pushRoute(TallyRoute.OvertimeSettings) },
                )
            }
            entry<TallyRoute.HapticSettings>(swipeDismiss = swipeDismiss) {
                HapticSettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.RecurringRules>(swipeDismiss = swipeDismiss) {
                RecurringRulesScreen(viewModel = viewModel, onBack = popRoute)
            }
            entry<TallyRoute.AutoRenewal>(swipeDismiss = swipeDismiss) {
                AutoRenewalScreen(onBack = popRoute)
            }
            entry<TallyRoute.OvertimeSettings>(swipeDismiss = swipeDismiss) {
                OvertimeSettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.CurrencySettings>(swipeDismiss = swipeDismiss) {
                CurrencySettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.BudgetHistory>(swipeDismiss = swipeDismiss) {
                BudgetHistoryScreen(viewModel = viewModel, onBack = popRoute)
            }
            entry<TallyRoute.ReimburseHistory>(swipeDismiss = swipeDismiss) {
                ReimburseHistoryScreen(viewModel = viewModel, onBack = popRoute)
            }
            entry<TallyRoute.PhotoBackupSettings>(swipeDismiss = swipeDismiss) {
                PhotoBackupSettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.AssetCategorySettings>(swipeDismiss = swipeDismiss) {
                AssetCategorySettingsScreen(onBack = popRoute)
            }
            entry<TallyRoute.VectorLearning>(swipeDismiss = swipeDismiss) {
                VectorLearningScreen(onBack = popRoute)
            }
            entry<TallyRoute.AiCategoryRules>(swipeDismiss = swipeDismiss) {
                AiCategoryRulesScreen(onBack = popRoute)
            }
            entry<TallyRoute.AutoTrackLog>(swipeDismiss = swipeDismiss) {
                AutoTrackLogScreen(onBack = popRoute)
            }
            entry<TallyRoute.AiGuide>(swipeDismiss = swipeDismiss) {
                AiGuideScreen(
                    onBack = popRoute,
                    onOpenAiSettings = { pushRoute(TallyRoute.AiSettings) },
                )
            }
            entry<TallyRoute.UserNotice>(swipeDismiss = swipeDismiss) {
                UserNoticeScreen(onBack = popRoute)
            }
            entry<TallyRoute.PrivacyPolicy>(swipeDismiss = swipeDismiss) {
                PrivacyPolicyScreen(onBack = popRoute)
            }
            entry<TallyRoute.Donate>(swipeDismiss = swipeDismiss) {
                DonateScreen(onBack = popRoute)
            }
            entry<TallyRoute.Onboarding>(swipeDismiss = swipeDismiss) {
                OnboardingScreen(onFinish = popRoute, onBack = popRoute, showBackButton = true)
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
    val barBackground = pageBackground
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val isDark = LocalIsDarkTheme.current
    val wideWindow = isMiuixWideWindow()
    val density = LocalDensity.current
    val appContext = LocalContext.current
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

    val initialPage = remember(navItems) {
        val pref = appContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).getInt("default_page", 0)
        val tabId = listOf(TAB_RECORD, TAB_DETAILS, TAB_BUDGET, TAB_ASSETS, TAB_STATS)
            .getOrElse(pref) { TAB_RECORD }
        navItems.indexOfFirst { it.id == tabId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { navItems.size })
    val selection = rememberSelectionCoordinator(pagerState, navItems.size)
    var barInteracting by remember { mutableStateOf(false) }
    var budgetRevision by remember { mutableIntStateOf(0) }
    val budgetPrefs = remember(appContext) { appContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    DisposableEffect(budgetPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null && (
                    key.startsWith("budget_") || key == "monthly_budget" || key == "daily_budget" ||
                        key == "weekly_budget" || key == "yearly_budget" ||
                        key == "is_budget_enabled" || key == "is_detailed_budget_enabled" ||
                        key == "is_daily_budget_enabled" || key == "is_weekly_budget_enabled" ||
                        key == "is_yearly_budget_enabled"
                    )
            ) {
                budgetRevision++
            }
        }
        budgetPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { budgetPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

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
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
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
                        background = barBackground,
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
                                onOpenDetails = {
                                    val detailsIdx = navItems.indexOfFirst { it.id == TAB_DETAILS }
                                    if (detailsIdx >= 0) selection.select(detailsIdx)
                                },
                                onRecordOvertime = { rate, hours, date ->
                                    val amount = rate * hours
                                    val millis = date.atTime(LocalTime.now())
                                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                    val rateText = String.format(java.util.Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
                                    val hoursText = String.format(java.util.Locale.US, "%.2f", hours).trimEnd('0').trimEnd('.')
                                    val tx = Transaction(
                                        millis,
                                        1,
                                        "加班",
                                        amount,
                                        "时长: ${hoursText}小时, 时薪: $rateText",
                                        "加班",
                                    )
                                    val activeLedger = ledgers.firstOrNull { it.id == activeLedgerId }
                                    tx.ledgerId = if (multiLedgerEnabled && activeLedger != null &&
                                        !activeLedger.isArchived && activeLedger.isNormalMode()
                                    ) {
                                        activeLedger.id
                                    } else {
                                        LedgerManager.getDefaultLedgerIdSync(appContext)
                                    }
                                    viewModel.addTransactionWithAssetSync(tx)
                                    showMessage("已记录加班工资")
                                },
                            )

                            TAB_DETAILS -> DetailsPage(
                                transactions = transactions,
                                assets = assets,
                                bottomClearance = bottomBarClearance,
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
                                onOpenSettings = onOpenSettings,
                            )

                            TAB_BUDGET -> BudgetPage(
                                transactions = transactions,
                                goals = goals,
                                pendingReimburse = pendingReimburse,
                                budgetRevision = budgetRevision,
                                bottomClearance = bottomBarClearance,
                                onOpenBudgetSettings = { month, period ->
                                    val m = ActiveModal.BudgetSetting(month, period)
                                    lastBudgetModal = m
                                    activeModal = m
                                },
                                onOpenBudgetHistory = { onNavigate(TallyRoute.BudgetHistory) },
                                onOpenReimburseHistory = { onNavigate(TallyRoute.ReimburseHistory) },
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
                initialPeriod = lastBudgetModal.period,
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
        TallyOverlayCard(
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
                TallyOverlayTextField(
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
