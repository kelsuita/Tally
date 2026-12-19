package com.kelsuita.tally.ui.pages

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kelsuita.tally.database.AssetAccount
import com.kelsuita.tally.database.LedgerEntity
import com.kelsuita.tally.database.Transaction
import com.kelsuita.tally.ui.components.PeriodStepperRow
import com.kelsuita.tally.ui.components.TallyDialog
import com.kelsuita.tally.ui.components.TallyDialogActionButton
import com.kelsuita.tally.ui.components.TallyDialogActionRow
import com.kelsuita.tally.ui.components.TallyFab
import com.kelsuita.tally.ui.components.TallyOverlayCard
import com.kelsuita.tally.ui.components.TallyOverlayTextField
import com.kelsuita.tally.ui.components.TallyTagChip
import com.kelsuita.tally.ui.components.TallyTopAppBar
import com.kelsuita.tally.ui.components.TransactionItemRow
import com.kelsuita.tally.ui.components.combineScrollPadding
import com.kelsuita.tally.ui.components.formatCompactMoney
import com.kelsuita.tally.ui.components.formatDateHeader
import com.kelsuita.tally.ui.components.formatMoney
import com.kelsuita.tally.ui.components.formatMonthYear
import com.kelsuita.tally.ui.components.isCountableExpense
import com.kelsuita.tally.ui.components.isCountableIncome
import com.kelsuita.tally.ui.components.isExpenseRecord
import com.kelsuita.tally.ui.components.isIncomeRecord
import com.kelsuita.tally.ui.components.rememberSingleLineRemark
import com.kelsuita.tally.ui.components.txAssetName
import com.kelsuita.tally.ui.components.txLocalDate
import com.kelsuita.tally.ui.components.txYearMonth
import com.kelsuita.tally.ui.icons.TallyIcons
import com.kelsuita.tally.ui.theme.FinanceColors
import com.kelsuita.tally.ui.theme.LocalBlurActive
import com.kelsuita.tally.ui.theme.LocalGlassActive
import com.kelsuita.tally.ui.theme.LocalPageBackdrop
import com.kelsuita.tally.ui.theme.LocalPageBackground
import com.kelsuita.tally.ui.theme.LocalShellBackdrop
import com.kelsuita.tally.ui.theme.progressAccent
import com.kelsuita.tally.util.AssistantConfig
import com.kelsuita.tally.util.CreditCardBillingHelper
import com.kelsuita.tally.util.LedgerManager
import com.kelsuita.tally.util.MonthlyBudget
import com.kelsuita.tally.util.ThemeConfig
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val WEEK_HEADERS = arrayOf("一", "二", "三", "四", "五", "六", "日")

/**
 * 记账主页：多账本切换 + 月度概览/预算进度 + 可折叠月/周交互日历 + 选中日账单列表 + FAB 记一笔。
 */
@Composable
fun RecordPage(
    transactions: List<Transaction>,
    assets: List<AssetAccount>,
    ledgers: List<LedgerEntity>,
    multiLedgerEnabled: Boolean,
    activeLedgerId: Long,
    budgetRevision: Int,
    bottomClearance: Dp,
    onSelectLedger: (Long) -> Unit,
    onAddRecord: (LocalDate) -> Unit,
    onEditRecord: (Transaction) -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetails: () -> Unit = {},
    onRecordOvertime: (rate: Double, hours: Double, date: LocalDate) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var prefRevision by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) prefRevision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val hideOvertime = remember(prefRevision) { ThemeConfig.isHideOvertimeEnabled(context) }
    val showBudgetCard = remember(prefRevision) { prefs.getBoolean(MonthlyBudget.KEY_RECORD_CARD, true) }
    val showDateBudgetTint = remember(prefRevision) { prefs.getBoolean(MonthlyBudget.KEY_RECORD_DATE_BACKGROUND, true) }
    val quickMode = remember(prefRevision) { prefs.getInt("quick_record_mode", 0) }
    val minimalistMode = remember(prefRevision) { prefs.getBoolean("minimalist_mode", false) }
    val defaultDisplayMode = remember(prefRevision) {
        val raw = prefs.getInt("default_record_mode", 0)
        if (hideOvertime && raw >= 3) 0 else raw.coerceIn(0, 4)
    }
    var displayMode by remember(prefRevision) { mutableIntStateOf(defaultDisplayMode) }
    var showOvertimeDialog by remember { mutableStateOf(false) }
    val overtimeRateState = rememberTextFieldState()
    val overtimeHoursState = rememberTextFieldState("1")
    val assistantConfig = remember { AssistantConfig(context) }
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val shellBackdrop = LocalShellBackdrop.current ?: LocalPageBackdrop.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val effectiveBackdrop = if (blurActive) pageBackdrop else null
    val singleLineRemark = rememberSingleLineRemark()

    val today = remember { LocalDate.now() }
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var weekMode by remember { mutableStateOf(false) }
    var showLedgerPicker by remember { mutableStateOf(false) }
    fun openOvertimeDialog() {
        val holiday = selectedDate.dayOfWeek == DayOfWeek.SATURDAY || selectedDate.dayOfWeek == DayOfWeek.SUNDAY
        val rate = if (holiday) assistantConfig.holidayOvertimeRate else assistantConfig.weekdayOvertimeRate
        overtimeRateState.edit { replace(0, length, if (rate > 0f) java.lang.String.format(java.util.Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.') else "") }
        overtimeHoursState.edit { replace(0, length, "1") }
        showOvertimeDialog = true
    }

    val assetsById = remember(assets) { assets.associateBy { it.id } }

    val monthTransactions = remember(transactions, currentMonth) {
        transactions.filter { txYearMonth(it) == currentMonth }
    }
    val monthIncome = remember(monthTransactions) {
        monthTransactions.filter { it.isCountableIncome() }.sumOf { it.amount }
    }
    val monthExpense = remember(monthTransactions) {
        monthTransactions.filter { it.isCountableExpense() }.sumOf { it.effectiveAmount }
    }
    val monthBudget = remember(context, currentMonth, budgetRevision) {
        MonthlyBudget.resolve(context, currentMonth).toDouble()
    }
    val budgetSpent = remember(monthTransactions) {
        monthTransactions
            .filter { it.isCountableExpense() && !it.excludeFromBudget }
            .sumOf { it.effectiveAmount }
    }
    val dailyBudget = remember(context, today, budgetRevision) {
        MonthlyBudget.resolveDaily(context, today).toDouble()
    }
    val weeklyBudget = remember(context, today, budgetRevision) {
        MonthlyBudget.resolveWeekly(context, today).toDouble()
    }
    val weekStart = remember(today) { MonthlyBudget.weekStart(today) }
    val weekEnd = remember(today) { MonthlyBudget.weekEnd(today) }
    val weeklySpent = remember(transactions, weekStart, weekEnd) {
        transactions
            .filter {
                it.isCountableExpense() && !it.excludeFromBudget &&
                    txLocalDate(it) in weekStart..weekEnd
            }
            .sumOf { it.effectiveAmount }
    }
    val dailySpent = remember(transactions, today) {
        transactions
            .filter {
                it.isCountableExpense() && !it.excludeFromBudget && txLocalDate(it) == today
            }
            .sumOf { it.effectiveAmount }
    }
    val budgetRows = remember(monthBudget, budgetSpent, weeklyBudget, weeklySpent, dailyBudget, dailySpent) {
        buildList {
            if (monthBudget > 0.0) add(Triple("本月预算", monthBudget, budgetSpent))
            if (weeklyBudget > 0.0) add(Triple("本周预算", weeklyBudget, weeklySpent))
            if (dailyBudget > 0.0) add(Triple("今日预算", dailyBudget, dailySpent))
        }
    }

    val weeks = remember(currentMonth, selectedDate, weekMode) {
        buildCalendarWeeks(currentMonth, selectedDate, weekMode)
    }
    val visibleMonths = remember(weeks) {
        weeks.flatten().filterNotNull().map { YearMonth.from(it) }.toSet()
    }

    val dailyExpenseMap = remember(transactions, visibleMonths) {
        val map = HashMap<LocalDate, Double>()
        transactions.forEach { tx ->
            if (tx.isCountableExpense()) {
                val d = txLocalDate(tx)
                if (YearMonth.from(d) in visibleMonths) {
                    map[d] = (map[d] ?: 0.0) + tx.effectiveAmount
                }
            }
        }
        map
    }
    val dailyIncomeMap = remember(transactions, visibleMonths) {
        val map = HashMap<LocalDate, Double>()
        transactions.forEach { tx ->
            if (tx.isCountableIncome()) {
                val d = txLocalDate(tx)
                if (YearMonth.from(d) in visibleMonths) {
                    map[d] = (map[d] ?: 0.0) + tx.amount
                }
            }
        }
        map
    }
    val repayDates = remember(visibleMonths, assets) {
        buildSet {
            visibleMonths.forEach { ym ->
                CreditCardBillingHelper.getRepaymentMapForMonth(ym.year, ym.monthValue, assets).keys.forEach { day ->
                    if (day in 1..ym.lengthOfMonth()) add(ym.atDay(day))
                }
            }
        }
    }
    val billDates = remember(visibleMonths, assets) {
        buildSet {
            visibleMonths.forEach { ym ->
                CreditCardBillingHelper.getBillingMapForMonth(ym.year, ym.monthValue, assets).keys.forEach { day ->
                    if (day in 1..ym.lengthOfMonth()) add(ym.atDay(day))
                }
            }
        }
    }

    val selectedDayTransactions = remember(transactions, selectedDate, displayMode) {
        val all = transactions.filter { txLocalDate(it) == selectedDate }.sortedByDescending { it.date }
        when (displayMode) {
            1 -> all.filter { it.isIncomeRecord() }
            2 -> all.filter { it.isExpenseRecord() }
            3 -> all.filter { it.type == 1 && it.category.orEmpty().contains("加班") }
            4 -> all.filter { it.category.orEmpty().contains("加班") }
            else -> all
        }
    }
    val dayExpense = remember(selectedDayTransactions) {
        selectedDayTransactions.filter { it.isCountableExpense() }.sumOf { it.effectiveAmount }
    }
    val dayIncome = remember(selectedDayTransactions) {
        selectedDayTransactions.filter { it.isCountableIncome() }.sumOf { it.amount }
    }

    val activeLedgerLabel = remember(multiLedgerEnabled, activeLedgerId, ledgers) {
        if (!multiLedgerEnabled) {
            "记账"
        } else if (activeLedgerId == LedgerManager.TOTAL_LEDGER_ID) {
            "全部账本"
        } else {
            ledgers.firstOrNull { it.id == activeLedgerId }?.name ?: "记账"
        }
    }

    CompositionLocalProvider(LocalPageBackdrop provides effectiveBackdrop) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = if (bottomClearance > 0.dp) {
            WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        } else {
            WindowInsets.systemBars.union(WindowInsets.displayCutout)
        },
        topBar = {
            TallyTopAppBar(
                title = activeLedgerLabel,
                subtitle = if (multiLedgerEnabled) "点击右上角切换账本" else "",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = effectiveBackdrop,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (multiLedgerEnabled) {
                        TopBarActionButton(
                            icon = TallyIcons.Book,
                            contentDescription = "切换账本",
                            onClick = { showLedgerPicker = true },
                        )
                    }
                    TopBarActionButton(
                        icon = when (quickMode) {
                            1 -> TallyIcons.Add
                            2 -> TallyIcons.Notes
                            else -> TallyIcons.TabDetails
                        },
                        contentDescription = "快捷操作",
                        onClick = {
                            when (quickMode) {
                                1 -> onAddRecord(selectedDate)
                                2 -> onOpenAiChat()
                                else -> onOpenDetails()
                            }
                        },
                    )
                    if (!hideOvertime) {
                        TopBarActionButton(
                            icon = TallyIcons.Timer,
                            contentDescription = "记加班",
                            onClick = { openOvertimeDialog() },
                        )
                    }
                    TopBarActionButton(
                        icon = TallyIcons.Notes,
                        contentDescription = "AI 记账助手",
                        onClick = onOpenAiChat,
                    )
                    if (!minimalistMode) {
                        TopBarActionButton(
                            icon = TallyIcons.Settings,
                            contentDescription = "设置",
                            onClick = onOpenSettings,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            TallyFab(
                icon = TallyIcons.Add,
                contentDescription = "记一笔",
                onClick = { onAddRecord(selectedDate) },
                modifier = Modifier.padding(bottom = bottomClearance),
            )
        },
    ) { innerPadding ->
        val contentPadding = combineScrollPadding(innerPadding, extraBottom = bottomClearance + 80.dp)
        Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
                .then(if (effectiveBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .scrollEndHaptic()
                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            overscrollEffect = null,
            contentPadding = contentPadding,
        ) {
            item(key = "stepper") {
                PeriodStepperRow(
                    label = formatMonthYear(currentMonth),
                    onPrevious = {
                        currentMonth = currentMonth.minusMonths(1)
                        selectedDate = currentMonth.atDay(1)
                    },
                    onNext = {
                        currentMonth = currentMonth.plusMonths(1)
                        selectedDate = currentMonth.atDay(1)
                    },
                    trailingAction = if (currentMonth != YearMonth.from(today) || selectedDate != today) {
                        {
                            TallyTagChip(
                                text = "今天",
                                selected = true,
                                onClick = {
                                    currentMonth = YearMonth.from(today)
                                    selectedDate = today
                                },
                            )
                        }
                    } else null,
                )
            }

            item(key = "mode_filter") {
                val modeLabels = if (hideOvertime) listOf("结余", "收入", "支出") else listOf("结余", "收入", "支出", "加班工资", "加班工时")
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    modeLabels.forEachIndexed { idx, label ->
                        TallyTagChip(
                            text = label,
                            selected = displayMode.coerceAtMost(modeLabels.lastIndex) == idx,
                            onClick = { displayMode = idx },
                        )
                    }
                }
            }

            item(key = "hero") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp)
                        .pointerInput(minimalistMode) {
                            detectTapGestures(onLongPress = {
                                if (minimalistMode) onOpenSettings()
                            })
                        },
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "本月结余",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatMoney(monthIncome - monthExpense, signed = true),
                            style = MiuixTheme.textStyles.title1,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SummaryMetric(
                                label = "本月支出",
                                value = formatMoney(monthExpense),
                                color = FinanceColors.expense,
                                modifier = Modifier.weight(1f),
                            )
                            SummaryMetric(
                                label = "本月收入",
                                value = formatMoney(monthIncome),
                                color = FinanceColors.income,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (showBudgetCard && budgetRows.isNotEmpty()) {
                            budgetRows.forEachIndexed { idx, (label, limit, used) ->
                                if (idx == 0) Spacer(Modifier.height(14.dp)) else Spacer(Modifier.height(12.dp))
                                val ratio = (used / limit).toFloat().coerceIn(0f, 1f)
                                val indicatorColor = when {
                                    used > limit -> FinanceColors.destructive
                                    ratio >= 0.8f -> FinanceColors.warning
                                    else -> progressAccent()
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "$label ${formatCompactMoney(limit)}",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Text(
                                        text = if (used > limit) {
                                            "超支 ${formatCompactMoney(used - limit)}"
                                        } else {
                                            "剩 ${formatCompactMoney(limit - used)}"
                                        },
                                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                        color = indicatorColor,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = ratio,
                                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                        foregroundColor = indicatorColor,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "calendar") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "收支日历",
                                style = MiuixTheme.textStyles.subtitle,
                                color = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            TallyTagChip(
                                text = if (weekMode) "展开月历" else "收起为周",
                                selected = !weekMode,
                                onClick = { weekMode = !weekMode },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            WEEK_HEADERS.forEach { w ->
                                Text(
                                    text = w,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))

                        weeks.forEach { week ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                            ) {
                                week.forEach { date ->
                                    if (date == null) {
                                        Spacer(modifier = Modifier.weight(1f).height(46.dp))
                                    } else {
                                        val isSelected = date == selectedDate
                                        val isToday = date == today
                                        val exp = dailyExpenseMap[date] ?: 0.0
                                        val inc = dailyIncomeMap[date] ?: 0.0
                                        val hasRepay = repayDates.contains(date)
                                        val hasBill = billDates.contains(date)
                                        val dayBudget = when {
                                            dailyBudget > 0.0 -> dailyBudget
                                            weeklyBudget > 0.0 -> weeklyBudget / 7.0
                                            monthBudget > 0.0 -> monthBudget / YearMonth.from(date).lengthOfMonth()
                                            else -> 0.0
                                        }
                                        val budgetTint = if (showDateBudgetTint && dayBudget > 0.0 && exp > 0.0) {
                                            val ratio = exp / dayBudget
                                            when {
                                                ratio > 1.5 -> FinanceColors.destructive.copy(alpha = 0.18f)
                                                ratio > 1.0 -> FinanceColors.warning.copy(alpha = 0.16f)
                                                else -> MiuixTheme.colorScheme.primary.copy(alpha = 0.08f)
                                            }
                                        } else null
                                        CalendarDayCell(
                                            date = date,
                                            isSelected = isSelected,
                                            isToday = isToday,
                                            expense = exp,
                                            income = inc,
                                            hasRepay = hasRepay,
                                            hasBill = hasBill,
                                            budgetTint = budgetTint,
                                            onClick = {
                                                selectedDate = date
                                                if (YearMonth.from(date) != currentMonth) {
                                                    currentMonth = YearMonth.from(date)
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "day_header") {
                val summary = buildString {
                    append(formatDateHeader(selectedDate))
                    if (dayExpense > 0.0 || dayIncome > 0.0) {
                        append(" · ")
                        if (dayExpense > 0.0) append("支 ${formatCompactMoney(dayExpense)}")
                        if (dayExpense > 0.0 && dayIncome > 0.0) append(" ")
                        if (dayIncome > 0.0) append("收 ${formatCompactMoney(dayIncome)}")
                    }
                }
                SmallTitle(text = summary)
            }

            item(key = "day_list") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    if (selectedDayTransactions.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "当日暂无账单",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(10.dp))
                            TextButton(
                                text = "记一笔",
                                onClick = { onAddRecord(selectedDate) },
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                            )
                        }
                    } else {
                        selectedDayTransactions.forEachIndexed { idx, tx ->
                            TransactionItemRow(
                                tx = tx,
                                assetName = txAssetName(tx, assetsById),
                                singleLineRemark = singleLineRemark,
                                onClick = { onEditRecord(tx) },
                            )
                            if (idx < selectedDayTransactions.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }
        }
    // 账本切换弹窗（位于 Scaffold 内，采样全窗 shellBackdrop）
    TallyDialog(
        show = showLedgerPicker,
        title = "切换账本",
        backdropOverride = shellBackdrop,
        onDismissRequest = { showLedgerPicker = false },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                LedgerOptionRow(
                    title = "全部账本（汇总视图）",
                    selected = activeLedgerId == LedgerManager.TOTAL_LEDGER_ID,
                    onClick = {
                        onSelectLedger(LedgerManager.TOTAL_LEDGER_ID)
                        showLedgerPicker = false
                    },
                )
                ledgers.filter { !it.isArchived && it.isNormalMode() }.forEach { ledger ->
                    HorizontalDivider()
                    LedgerOptionRow(
                        title = ledger.name + if (ledger.isDefault) "（默认）" else "",
                        selected = activeLedgerId == ledger.id,
                        onClick = {
                            onSelectLedger(ledger.id)
                            showLedgerPicker = false
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            TallyDialogActionButton(
                text = "取消",
                onClick = { showLedgerPicker = false },
                role = GlassDialogButtonRole.Normal,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    TallyDialog(
        show = showOvertimeDialog,
        title = "记录加班",
        summary = "${selectedDate} · ${if (selectedDate.dayOfWeek == DayOfWeek.SATURDAY || selectedDate.dayOfWeek == DayOfWeek.SUNDAY) "节假日/周末时薪" else "工作日时薪"}",
        backdropOverride = shellBackdrop,
        onDismissRequest = { showOvertimeDialog = false },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val rate = overtimeRateState.text.toString().toDoubleOrNull() ?: 0.0
            val hours = overtimeHoursState.text.toString().toDoubleOrNull() ?: 0.0
            TallyOverlayTextField(
                state = overtimeRateState,
                label = "时薪（元/小时）",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            TallyOverlayTextField(
                state = overtimeHoursState,
                label = "加班时长（小时）",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "加班工资：${formatMoney(rate * hours)}",
                style = MiuixTheme.textStyles.body1,
                color = FinanceColors.income,
            )
            Spacer(Modifier.height(16.dp))
            TallyDialogActionRow {
                TallyDialogActionButton(
                    text = "取消",
                    onClick = { showOvertimeDialog = false },
                    role = GlassDialogButtonRole.Normal,
                    modifier = Modifier.weight(1f),
                )
                TallyDialogActionButton(
                    text = "记录",
                    onClick = {
                        if (rate <= 0.0 || !rate.isFinite()) return@TallyDialogActionButton
                        if (hours <= 0.0 || !hours.isFinite()) return@TallyDialogActionButton
                        onRecordOvertime(rate, hours, selectedDate)
                        showOvertimeDialog = false
                    },
                    role = GlassDialogButtonRole.Primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
        }
    }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    expense: Double,
    income: Double,
    hasRepay: Boolean,
    hasBill: Boolean,
    budgetTint: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MiuixTheme.colorScheme.primary
    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected -> primary
            budgetTint != null -> budgetTint
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "CalendarDayBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = if (!isSelected && isToday) primary else Color.Transparent,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "CalendarDayBorder",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isSelected -> MiuixTheme.colorScheme.onPrimary
            isToday -> primary
            else -> MiuixTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "CalendarDayText",
    )
    val amountText = when {
        expense > 0.0 -> "-${formatCompactMoney(expense, "")}"
        income > 0.0 -> "+${formatCompactMoney(income, "")}"
        else -> ""
    }
    val amountColor by animateColorAsState(
        targetValue = when {
            isSelected -> MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
            expense > 0.0 -> FinanceColors.expense
            else -> FinanceColors.income
        },
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "CalendarDayAmount",
    )
    val repayDotColor by animateColorAsState(
        targetValue = if (isSelected) MiuixTheme.colorScheme.onPrimary else FinanceColors.warning,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "CalendarDayRepayDot",
    )
    val billDotColor by animateColorAsState(
        targetValue = if (isSelected) MiuixTheme.colorScheme.onPrimary else primary,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "CalendarDayBillDot",
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        if (hasRepay || hasBill) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (hasRepay) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(repayDotColor),
                    )
                }
                if (hasBill) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(billDotColor),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 5.dp, bottom = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MiuixTheme.textStyles.body2.copy(
                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = textColor,
                maxLines = 1,
                softWrap = false,
            )
            if (amountText.isNotEmpty()) {
                Text(
                    text = amountText,
                    style = MiuixTheme.textStyles.footnote2,
                    color = amountColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun LedgerOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val titleColor by animateColorAsState(
        targetValue = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "LedgerOptionTitle",
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "LedgerOptionCheck",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = titleColor,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = TallyIcons.Ok,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.primary,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    alpha = checkProgress
                    val scale = 0.75f + 0.25f * checkProgress
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    color: Color,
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
            style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TopBarActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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

private fun buildCalendarWeeks(
    month: YearMonth,
    selectedDate: LocalDate,
    weekMode: Boolean,
): List<List<LocalDate?>> {
    if (weekMode) {
        val start = selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong())
        return listOf((0L..6L).map { start.plusDays(it) })
    }
    val firstDay = month.atDay(1)
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val cells = ArrayList<LocalDate?>(42)
    repeat(leadingBlanks) { cells.add(null) }
    for (d in 1..daysInMonth) {
        cells.add(month.atDay(d))
    }
    while (cells.size % 7 != 0) {
        cells.add(null)
    }
    return cells.chunked(7)
}
