package com.example.budgetapp.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.BarPoint
import com.example.budgetapp.ui.components.ChartSlice
import com.example.budgetapp.ui.components.PeriodStepperRow
import com.example.budgetapp.ui.components.LocalTallyContentBackdrop
import com.example.budgetapp.ui.components.TallyBarChart
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyDonutChart
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTopAppBar
import com.example.budgetapp.ui.components.TallyTrendLineChart
import com.example.budgetapp.ui.components.TallyYearHeatmap
import com.example.budgetapp.ui.components.TransactionItemRow
import com.example.budgetapp.ui.components.TrendPoint
import com.example.budgetapp.ui.components.combineScrollPadding
import com.example.budgetapp.ui.components.formatCompactMoney
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.components.formatMonthYear
import com.example.budgetapp.ui.components.isCountableExpense
import com.example.budgetapp.ui.components.isCountableIncome
import com.example.budgetapp.ui.components.rememberSingleLineRemark
import com.example.budgetapp.ui.components.tallyChartPalette
import com.example.budgetapp.ui.components.txAssetName
import com.example.budgetapp.ui.components.txLocalDate
import com.example.budgetapp.ui.components.txYearMonth
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.LocalShellBackdrop
import com.example.budgetapp.util.AmortizationHelper
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 统计页（100% 纯 Compose 原生 Canvas 图表）：
 * 月度/年度 + 支出/收入/结余 + 按月摊销视图 + 圆环图 + 折线/柱状图 + 年度热力图 + 分类排行下钻。
 */
@Composable
fun StatsPage(
    transactions: List<Transaction>,
    assets: List<AssetAccount>,
    bottomClearance: Dp,
    onEditRecord: (Transaction) -> Unit,
    onOpenReport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val shellBackdrop = LocalShellBackdrop.current ?: LocalPageBackdrop.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val effectiveBackdrop = if (blurActive) pageBackdrop else null
    val singleLineRemark = rememberSingleLineRemark()

    var periodMode by rememberSaveable { mutableIntStateOf(0) } // 0=月度, 1=年度
    var typeMode by rememberSaveable { mutableIntStateOf(0) } // 0=支出, 1=收入, 2=结余
    var amortizeEnabled by rememberSaveable { mutableStateOf(false) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var currentYear by rememberSaveable { mutableIntStateOf(LocalDate.now().year) }
    var selectedSlice by remember { mutableStateOf<Int?>(null) }
    var selectedBar by remember { mutableStateOf<Int?>(null) }
    var drilldownCategory by remember { mutableStateOf<String?>(null) }
    var retainedDrilldownCategory by remember { mutableStateOf<String?>(null) }
    var pendingEditTx by remember { mutableStateOf<Transaction?>(null) }
    if (drilldownCategory != null) {
        retainedDrilldownCategory = drilldownCategory
    }

    val assetsById = remember(assets) { assets.associateBy { it.id } }
    val originalTxById = remember(transactions) { transactions.associateBy { it.id } }
    val palette = tallyChartPalette()

    val allAmortized = remember(transactions) {
        transactions.filter { it.isCountableExpense() && it.isAmortized() }
    }

    val rawPeriodTransactions = remember(transactions, periodMode, currentMonth, currentYear) {
        transactions.filter { tx ->
            if (!tx.isSettled) return@filter false
            if (periodMode == 0) txYearMonth(tx) == currentMonth else txLocalDate(tx).year == currentYear
        }
    }

    val effectiveTransactions = remember(rawPeriodTransactions, allAmortized, amortizeEnabled, periodMode, currentMonth, currentYear) {
        if (!amortizeEnabled) {
            rawPeriodTransactions
        } else {
            val helperMode = if (periodMode == 0) 1 else 0
            val anchorDate = if (periodMode == 0) currentMonth.atDay(1) else LocalDate.of(currentYear, 1, 1)
            AmortizationHelper.applyAmortizationView(rawPeriodTransactions, allAmortized, helperMode, anchorDate)
        }
    }

    val totalExpense = remember(effectiveTransactions) {
        effectiveTransactions.filter { it.isCountableExpense() }.sumOf { it.effectiveAmount }
    }
    val totalIncome = remember(effectiveTransactions) {
        effectiveTransactions.filter { it.isCountableIncome() }.sumOf { it.amount }
    }
    val heroTotal = when (typeMode) {
        1 -> totalIncome
        2 -> totalIncome - totalExpense
        else -> totalExpense
    }
    val today = remember { LocalDate.now() }
    val daysCount = if (periodMode == 0) {
        if (currentMonth == YearMonth.from(today)) today.dayOfMonth.coerceAtLeast(1) else currentMonth.lengthOfMonth()
    } else {
        if (currentYear == today.year) today.dayOfYear.coerceAtLeast(1)
        else if (LocalDate.of(currentYear, 1, 1).isLeapYear) 366 else 365
    }
    val activeTypeTransactions = remember(effectiveTransactions, typeMode) {
        when (typeMode) {
            1 -> effectiveTransactions.filter { it.isCountableIncome() }
            2 -> effectiveTransactions.filter { it.isCountableExpense() || it.isCountableIncome() }
            else -> effectiveTransactions.filter { it.isCountableExpense() }
        }
    }

    val categoryStats = remember(activeTypeTransactions, typeMode) {
        if (typeMode == 2) {
            emptyList()
        } else {
            activeTypeTransactions
                .groupBy { it.category?.takeIf { c -> c.isNotBlank() } ?: "其他" }
                .map { (cat, list) ->
                    val sum = if (typeMode == 0) list.sumOf { it.effectiveAmount } else list.sumOf { it.amount }
                    Triple(cat, sum, list.size)
                }
                .filter { it.second > 0.004 }
                .sortedByDescending { it.second }
        }
    }

    val slices = remember(categoryStats, palette) {
        if (categoryStats.size <= 8) {
            categoryStats.mapIndexed { idx, (cat, sum, _) ->
                ChartSlice(cat, sum, palette[idx % palette.size])
            }
        } else {
            val top7 = categoryStats.take(7).mapIndexed { idx, (cat, sum, _) ->
                ChartSlice(cat, sum, palette[idx % palette.size])
            }
            val otherSum = categoryStats.drop(7).sumOf { it.second }
            top7 + ChartSlice("其他", otherSum, palette[7 % palette.size])
        }
    }

    val dailySeries = remember(effectiveTransactions, periodMode, currentMonth, typeMode) {
        if (periodMode != 0) emptyList()
        else {
            val map = HashMap<Int, Double>()
            effectiveTransactions.forEach { tx ->
                val day = txLocalDate(tx).dayOfMonth
                val delta = when (typeMode) {
                    1 -> if (tx.isCountableIncome()) tx.amount else 0.0
                    2 -> if (tx.isCountableIncome()) tx.amount else if (tx.isCountableExpense()) -tx.effectiveAmount else 0.0
                    else -> if (tx.isCountableExpense()) tx.effectiveAmount else 0.0
                }
                map[day] = (map[day] ?: 0.0) + delta
            }
            (1..currentMonth.lengthOfMonth()).map { d ->
                TrendPoint("${d}日", map[d] ?: 0.0)
            }
        }
    }

    val monthlyBars = remember(effectiveTransactions, periodMode, typeMode) {
        if (periodMode != 1) emptyList()
        else {
            val map = HashMap<Int, Double>()
            effectiveTransactions.forEach { tx ->
                val m = txLocalDate(tx).monthValue
                val delta = when (typeMode) {
                    1 -> if (tx.isCountableIncome()) tx.amount else 0.0
                    2 -> if (tx.isCountableIncome()) tx.amount else if (tx.isCountableExpense()) -tx.effectiveAmount else 0.0
                    else -> if (tx.isCountableExpense()) tx.effectiveAmount else 0.0
                }
                map[m] = (map[m] ?: 0.0) + delta
            }
            (1..12).map { m ->
                BarPoint("${m}月", map[m] ?: 0.0)
            }
        }
    }

    LaunchedEffect(slices, selectedSlice) {
        if (selectedSlice != null && selectedSlice !in slices.indices) {
            selectedSlice = null
        }
    }
    LaunchedEffect(monthlyBars, selectedBar) {
        if (selectedBar != null && selectedBar !in monthlyBars.indices) {
            selectedBar = null
        }
    }

    val yearHeatmapData = remember(effectiveTransactions, periodMode, typeMode) {
        if (periodMode != 1) emptyMap()
        else {
            val map = HashMap<LocalDate, Double>()
            effectiveTransactions.forEach { tx ->
                val d = txLocalDate(tx)
                val v = when (typeMode) {
                    1 -> if (tx.isCountableIncome()) tx.amount else 0.0
                    else -> if (tx.isCountableExpense()) tx.effectiveAmount else 0.0
                }
                if (v > 0.0) map[d] = (map[d] ?: 0.0) + v
            }
            map
        }
    }

    val accentColor = when (typeMode) {
        1 -> FinanceColors.income
        2 -> MiuixTheme.colorScheme.primary
        else -> FinanceColors.expense
    }

    CompositionLocalProvider(
        LocalPageBackdrop provides effectiveBackdrop,
        LocalTallyContentBackdrop provides if (glassActive && blurActive) contentBackdrop else null,
    ) {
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
                title = "统计",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = effectiveBackdrop,
                scrollBehavior = scrollBehavior,
                actions = {
                    TopBarActionButton(
                        icon = TallyIcons.Notes,
                        contentDescription = "财务报告",
                        onClick = onOpenReport,
                    )
                    TopBarActionButton(
                        icon = TallyIcons.Settings,
                        contentDescription = "设置",
                        onClick = onOpenSettings,
                    )
                },
            )
        },
    ) { innerPadding ->
        val contentPadding = combineScrollPadding(innerPadding, extraBottom = bottomClearance + 16.dp)
        Box(modifier = Modifier.fillMaxSize()) {
        if (glassActive && effectiveBackdrop != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(contentBackdrop),
            )
        }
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
            item(key = "controls") {
                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                    TallySegmentedTabs(
                        tabs = listOf("月度", "年度"),
                        selectedIndex = periodMode,
                        onSelect = {
                            periodMode = it
                            selectedSlice = null
                            selectedBar = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    TallySegmentedTabs(
                        tabs = listOf("支出", "收入", "结余"),
                        selectedIndex = typeMode,
                        onSelect = {
                            typeMode = it
                            selectedSlice = null
                            selectedBar = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(4.dp))
                PeriodStepperRow(
                    label = if (periodMode == 0) formatMonthYear(currentMonth) else "${currentYear}年",
                    onPrevious = {
                        if (periodMode == 0) currentMonth = currentMonth.minusMonths(1) else currentYear--
                        selectedSlice = null
                        selectedBar = null
                    },
                    onNext = {
                        if (periodMode == 0) currentMonth = currentMonth.plusMonths(1) else currentYear++
                        selectedSlice = null
                        selectedBar = null
                    },
                )
            }

            item(key = "summary") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = when (typeMode) {
                                1 -> "本期总收入"
                                2 -> "本期净结余"
                                else -> "本期总支出"
                            },
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatMoney(heroTotal, signed = typeMode == 2),
                            style = MiuixTheme.textStyles.title1,
                            color = accentColor,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "日均 ${formatCompactMoney(heroTotal / daysCount)}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                text = "共 ${activeTypeTransactions.size} 笔",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    if (allAmortized.isNotEmpty()) {
                        HorizontalDivider()
                        SwitchPreference(
                            title = "按月摊销视图",
                            summary = "将大额分期/摊销账单均摊至各月",
                            checked = amortizeEnabled,
                            onCheckedChange = { amortizeEnabled = it },
                        )
                    }
                }
            }

            if (typeMode != 2) {
                item(key = "donut") {
                    SmallTitle(text = "分类占比")
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        val activeSlice = selectedSlice?.let { slices.getOrNull(it) }
                        TallyDonutChart(
                            slices = slices,
                            centerLabel = activeSlice?.label ?: if (typeMode == 1) "总收入" else "总支出",
                            centerValue = formatCompactMoney(activeSlice?.value ?: heroTotal),
                            selectedIndex = selectedSlice,
                            onSelect = { selectedSlice = it },
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
            } else {
                item(key = "balance_compare") {
                    SmallTitle(text = "收支对比")
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val maxIE = maxOf(totalIncome, totalExpense, 1.0)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("收入", style = MiuixTheme.textStyles.body2)
                                Text(formatMoney(totalIncome), style = MiuixTheme.textStyles.body2, color = FinanceColors.income)
                            }
                            LinearProgressIndicator(
                                progress = (totalIncome / maxIE).toFloat().coerceIn(0f, 1f),
                                colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = FinanceColors.income),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("支出", style = MiuixTheme.textStyles.body2)
                                Text(formatMoney(totalExpense), style = MiuixTheme.textStyles.body2, color = FinanceColors.expense)
                            }
                            LinearProgressIndicator(
                                progress = (totalExpense / maxIE).toFloat().coerceIn(0f, 1f),
                                colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = FinanceColors.expense),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item(key = "trend") {
                SmallTitle(text = if (periodMode == 0) "每日趋势" else "月度趋势")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (periodMode == 0) {
                            TallyTrendLineChart(
                                points = dailySeries,
                                lineColor = accentColor,
                            )
                        } else {
                            TallyBarChart(
                                bars = monthlyBars,
                                barColor = accentColor,
                                selectedIndex = selectedBar,
                                onSelect = { selectedBar = it },
                            )
                        }
                    }
                }
            }

            if (periodMode == 1 && yearHeatmapData.isNotEmpty()) {
                item(key = "heatmap") {
                    SmallTitle(text = if (typeMode == 1) "年度收入热力图" else "年度支出热力图")
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            TallyYearHeatmap(
                                year = currentYear,
                                dailyAmounts = yearHeatmapData,
                                onDayClick = { date ->
                                    selectedSlice = null
                                    selectedBar = null
                                    currentMonth = YearMonth.from(date)
                                    periodMode = 0
                                },
                            )
                        }
                    }
                }
            }

            if (categoryStats.isNotEmpty()) {
                item(key = "ranking") {
                    SmallTitle(text = "分类排行（点击查看明细）")
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        val totalSum = categoryStats.sumOf { it.second }.coerceAtLeast(0.01)
                        categoryStats.forEachIndexed { idx, (cat, amount, count) ->
                            val ratio = (amount / totalSum).toFloat().coerceIn(0f, 1f)
                            val dotColor = palette[idx % palette.size]
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pendingEditTx = null
                                        drilldownCategory = cat
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = cat,
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${count}笔 · ${(ratio * 100f).roundToInt()}%",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = formatMoney(amount),
                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = ratio,
                                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                        foregroundColor = dotColor,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (idx < categoryStats.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }
        }
    // 分类明细下钻抽屉（位于 Scaffold 内、采样全窗 shellBackdrop、传递原始 DB 记录避免摊销视图损坏原账单）
    val drillTransactions = remember(retainedDrilldownCategory, activeTypeTransactions) {
        val cat = retainedDrilldownCategory ?: return@remember emptyList()
        activeTypeTransactions.filter {
            (it.category?.takeIf { c -> c.isNotBlank() } ?: "其他") == cat
        }.sortedByDescending { it.date }
    }
    TallyBottomSheet(
        show = drilldownCategory != null,
        title = retainedDrilldownCategory,
        backdropOverride = shellBackdrop,
        onDismissRequest = { drilldownCategory = null },
        onDismissFinished = {
            if (drilldownCategory == null) {
                retainedDrilldownCategory = null
            }
            pendingEditTx?.let { tx ->
                pendingEditTx = null
                onEditRecord(tx)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            items(
                items = drillTransactions,
                key = { "${it.id}_${it.date}" },
            ) { tx ->
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    TransactionItemRow(
                        tx = tx,
                        assetName = txAssetName(tx, assetsById),
                        singleLineRemark = singleLineRemark,
                        onClick = {
                            pendingEditTx = originalTxById[tx.id] ?: tx
                            drilldownCategory = null
                        },
                    )
                }
            }
            item(key = "sheet_bottom") { Spacer(Modifier.height(16.dp)) }
        }
    }
        }
    }
    }
}
