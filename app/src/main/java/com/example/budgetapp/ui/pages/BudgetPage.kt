package com.example.budgetapp.ui.pages

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.Goal
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.TallyTopAppBar
import com.example.budgetapp.ui.components.combineScrollPadding
import com.example.budgetapp.ui.components.formatCompactMoney
import com.example.budgetapp.ui.components.formatDateTime
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.components.isCountableExpense
import com.example.budgetapp.ui.components.txDisplayRemark
import com.example.budgetapp.ui.components.txLocalDate
import com.example.budgetapp.ui.components.txYearMonth
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.ui.theme.progressAccent
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.util.MonthlyBudget
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 预算与储蓄目标页：月度预算进度 + 分类预算明细 + 待报销核销 + 储蓄目标列表。
 */
@Composable
fun BudgetPage(
    transactions: List<Transaction>,
    goals: List<Goal>,
    pendingReimburse: List<Transaction>,
    budgetRevision: Int,
    bottomClearance: Dp,
    onOpenBudgetSettings: (YearMonth, MonthlyBudget.Period) -> Unit,
    onAddGoal: () -> Unit,
    onEditGoal: (Goal) -> Unit,
    onQuickReimburse: (Transaction) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBudgetHistory: () -> Unit = {},
    onOpenReimburseHistory: () -> Unit = {},
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val effectiveBackdrop = if (blurActive) pageBackdrop else null

    val today = remember { LocalDate.now() }
    val currentMonth = remember(today) { YearMonth.from(today) }
    val prefs = remember(context) { context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    val initialPeriod = remember {
        if (MonthlyBudget.isEnabled(context, MonthlyBudget.Period.MONTH)) {
            MonthlyBudget.Period.MONTH
        } else {
            MonthlyBudget.Period.values().firstOrNull { MonthlyBudget.isEnabled(context, it) }
                ?: MonthlyBudget.Period.MONTH
        }
    }
    var selectedPeriod by remember { mutableStateOf(initialPeriod) }
    val periodStart = remember(selectedPeriod, today) { MonthlyBudget.periodStart(selectedPeriod, today) }
    val periodEnd = remember(selectedPeriod, today) { MonthlyBudget.periodEnd(selectedPeriod, today) }

    val totalBudget = remember(context, selectedPeriod, today, budgetRevision) {
        MonthlyBudget.resolve(context, selectedPeriod, today).toDouble()
    }
    val detailedEnabled = remember(prefs, budgetRevision) {
        prefs.getBoolean(MonthlyBudget.KEY_DETAILED_ENABLED, false)
    }
    val periodExpenses = remember(transactions, selectedPeriod, today, periodStart, periodEnd) {
        transactions.filter {
            it.isCountableExpense() && !it.excludeFromBudget &&
                txLocalDate(it) in periodStart..periodEnd
        }
    }
    val spent = remember(periodExpenses) { periodExpenses.sumOf { it.effectiveAmount } }
    val remaining = totalBudget - spent
    val remainingDays = remember(selectedPeriod, today, periodEnd) {
        (ChronoUnit.DAYS.between(today, periodEnd) + 1).toInt().coerceAtLeast(1)
    }

    val categoryBreakdown = remember(selectedPeriod, detailedEnabled, totalBudget, prefs, periodExpenses, budgetRevision) {
        if (selectedPeriod != MonthlyBudget.Period.MONTH || !detailedEnabled || totalBudget <= 0.0) {
            emptyList()
        } else {
            val spentByCat = periodExpenses.groupBy { it.category?.takeIf { c -> c.isNotBlank() } ?: "其他" }
                .mapValues { (_, list) -> list.sumOf { it.effectiveAmount } }
            CategoryManager.getExpenseCategories(context).mapNotNull { cat ->
                val limit = prefs.getFloat("budget_cat_$cat", 0f).toDouble()
                if (limit <= 0.0) null else Triple(cat, spentByCat[cat] ?: 0.0, limit)
            }
        }
    }

    val sortedGoals = remember(goals) {
        goals.sortedWith(compareBy<Goal>({ it.isFinished }, { !it.isPriority }, { -it.createdAt }))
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
                title = "预算",
                subtitle = when (selectedPeriod) {
                    MonthlyBudget.Period.DAY -> "${today.monthValue}月${today.dayOfMonth}日"
                    MonthlyBudget.Period.WEEK -> "本周 ${periodStart.monthValue}月${periodStart.dayOfMonth}日 - ${periodEnd.monthValue}月${periodEnd.dayOfMonth}日"
                    MonthlyBudget.Period.MONTH -> "${currentMonth.year}年${currentMonth.monthValue}月"
                    MonthlyBudget.Period.YEAR -> "${today.year}年"
                },
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = effectiveBackdrop,
                scrollBehavior = scrollBehavior,
                actions = {
                    TopBarActionButton(
                        icon = TallyIcons.Months,
                        contentDescription = "预算历史",
                        onClick = onOpenBudgetHistory,
                    )
                    TopBarActionButton(
                        icon = TallyIcons.Tune,
                        contentDescription = "调整预算",
                        onClick = { onOpenBudgetSettings(currentMonth, selectedPeriod) },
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
            item(key = "budget_period_tabs") {
                TallySegmentedTabs(
                    tabs = MonthlyBudget.Period.values().map { it.tabLabel },
                    selectedIndex = selectedPeriod.ordinal,
                    onSelect = { selectedPeriod = MonthlyBudget.Period.fromOrdinal(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp),
                )
            }
            item(key = "hero_title") { SmallTitle(text = "${selectedPeriod.todayLabel}预算") }
            item(key = "hero_card") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (totalBudget <= 0.0) {
                            Text(
                                text = "尚未设置${selectedPeriod.todayLabel}预算",
                                style = MiuixTheme.textStyles.headline2,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${selectedPeriod.todayLabel}已支出 ${formatMoney(spent)}，设置预算后可自动计算每日可用额度。",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(12.dp))
                            TextButton(
                                text = "设置${selectedPeriod.todayLabel}预算",
                                onClick = { onOpenBudgetSettings(currentMonth, selectedPeriod) },
                                colors = primaryTextButtonColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            val ratio = (spent / totalBudget).toFloat().coerceIn(0f, 1f)
                            val accent = when {
                                spent > totalBudget -> FinanceColors.destructive
                                ratio >= 0.8f -> FinanceColors.warning
                                else -> progressAccent()
                            }
                            Text(
                                text = if (remaining >= 0) "${selectedPeriod.todayLabel}剩余可用" else "${selectedPeriod.todayLabel}已超支",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatMoney(kotlin.math.abs(remaining)),
                                style = MiuixTheme.textStyles.title1,
                                color = if (remaining >= 0) MiuixTheme.colorScheme.onSurface else FinanceColors.destructive,
                            )
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = ratio,
                                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                    foregroundColor = accent,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "已用 ${formatCompactMoney(spent)} / ${formatCompactMoney(totalBudget)}",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = if (remaining >= 0) {
                                        if (selectedPeriod == MonthlyBudget.Period.DAY) {
                                            "可用 ${formatCompactMoney(remaining)}"
                                        } else {
                                            "日均可用 ${formatCompactMoney(remaining / remainingDays)}"
                                        }
                                    } else {
                                        "进度 ${((spent / totalBudget) * 100).roundToInt()}%"
                                    },
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = accent,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            TextButton(
                                text = "调整预算",
                                onClick = { onOpenBudgetSettings(currentMonth, selectedPeriod) },
                                colors = primaryTextButtonColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item(key = "finance_history_links") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TallyTagChip(
                        text = "预算历史",
                        selected = false,
                        leadingIcon = TallyIcons.Months,
                        onClick = onOpenBudgetHistory,
                    )
                    TallyTagChip(
                        text = "报销历史",
                        selected = false,
                        leadingIcon = TallyIcons.Notes,
                        onClick = onOpenReimburseHistory,
                    )
                }
            }

            if (categoryBreakdown.isNotEmpty()) {
                item(key = "cat_title") { SmallTitle(text = "分类预算") }
                item(key = "cat_card") {
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            categoryBreakdown.forEachIndexed { idx, (cat, catSpent, limit) ->
                                val r = (catSpent / limit).toFloat().coerceIn(0f, 1f)
                                val color = when {
                                    catSpent > limit -> FinanceColors.destructive
                                    r >= 0.8f -> FinanceColors.warning
                                    else -> progressAccent()
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = cat,
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${formatCompactMoney(catSpent)} / ${formatCompactMoney(limit)}",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = color,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = r,
                                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                        foregroundColor = color,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (idx < categoryBreakdown.lastIndex) {
                                    Spacer(Modifier.height(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (pendingReimburse.isNotEmpty()) {
                item(key = "reimburse_title") {
                    val totalPending = pendingReimburse.sumOf { it.remainingReimbursableAmount }
                    SmallTitle(text = "待报销 · ${formatMoney(totalPending)}")
                }
                item(key = "reimburse_card") {
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        pendingReimburse.forEachIndexed { idx, tx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.category ?: "待报销账单",
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    val meta = txDisplayRemark(tx).let { r ->
                                        if (r.isNotBlank()) "${formatDateTime(tx.date)} · $r" else formatDateTime(tx.date)
                                    }
                                    Text(
                                        text = meta,
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "待核销 ${formatMoney(tx.remainingReimbursableAmount, tx.currencySymbol ?: "¥")}",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = FinanceColors.warning,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                TallyTagChip(
                                    text = "核销",
                                    selected = true,
                                    accentColor = FinanceColors.warning,
                                    onClick = { onQuickReimburse(tx) },
                                )
                            }
                            if (idx < pendingReimburse.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }

            item(key = "goals_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallTitle(
                        text = "储蓄目标",
                        modifier = Modifier.weight(1f),
                    )
                    TallyTagChip(
                        text = "新建目标",
                        selected = true,
                        leadingIcon = TallyIcons.Add,
                        onClick = onAddGoal,
                    )
                }
            }

            if (sortedGoals.isEmpty()) {
                item(key = "goals_empty") {
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "还没有储蓄目标",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = sortedGoals,
                    key = { "goal_${it.id}" },
                ) { goal ->
                    val ratio = if (goal.targetAmount > 0.0) {
                        (goal.savedAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f)
                    } else 0f
                    val pct = (ratio * 100f).roundToInt()
                    TallyOverlayCard(
                        onClick = { onEditGoal(goal) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = goal.name ?: "未命名目标",
                                    style = MiuixTheme.textStyles.headline2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                if (goal.isFinished) {
                                    TallyTagChip(text = "已完成", accentColor = FinanceColors.income, selected = true)
                                } else if (goal.isPriority) {
                                    TallyTagChip(text = "优先", leadingIcon = TallyIcons.Starred, selected = true)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = ratio,
                                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                    foregroundColor = if (goal.isFinished) FinanceColors.income else progressAccent(),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${formatMoney(goal.savedAmount)} / ${formatMoney(goal.targetAmount)}",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = "$pct%",
                                    style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (goal.isFinished) FinanceColors.income else progressAccent(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}
