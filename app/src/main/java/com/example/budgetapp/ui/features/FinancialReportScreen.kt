package com.example.budgetapp.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.components.PeriodStepperRow
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.formatCompactMoney
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.ui.theme.progressAccent
import com.example.budgetapp.util.FinancialReportGenerator
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 月度 / 年度财务体检报告页（离线秒算 + 可选 AI 点评）。
 */
@Composable
fun FinancialReportScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    var isYearly by remember { mutableStateOf(false) }
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var year by remember { mutableIntStateOf(LocalDate.now().year) }
    var report by remember { mutableStateOf<FinancialReportGenerator.ReportData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }
    var aiComment by remember { mutableStateOf<String?>(null) }
    var requestingAi by remember { mutableStateOf(false) }

    LaunchedEffect(isYearly, ym, year, retryTick) {
        isLoading = true
        loadError = null
        val res = withContext(Dispatchers.IO) {
            runCatching {
                FinancialReportGenerator.generate(
                    context,
                    isYearly,
                    if (isYearly) year else ym.year,
                    if (isYearly) 1 else ym.monthValue,
                )
            }
        }
        isLoading = false
        res.onSuccess { data ->
            report = data
            aiComment = FinancialReportGenerator.getCachedAiComment(context, data.periodKey)
        }.onFailure { err ->
            report = null
            aiComment = null
            loadError = err.message ?: "生成报告失败"
        }
    }

    TallySecondaryScaffold(
        title = "财务报告",
        subtitle = report?.periodTitle.orEmpty(),
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            TallySegmentedTabs(
                tabs = listOf("月度报告", "年度报告"),
                selectedIndex = if (isYearly) 1 else 0,
                onSelect = { isYearly = it == 1 },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(4.dp))
        PeriodStepperRow(
            label = if (isYearly) "${year}年" else "${ym.year}年${ym.monthValue}月",
            onPrevious = { if (isYearly) year-- else ym = ym.minusMonths(1) },
            onNext = { if (isYearly) year++ else ym = ym.plusMonths(1) },
        )

        val r = report
        if (isLoading) {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = "正在生成财务体检报告...",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else if (loadError != null || r == null) {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "报告加载失败：${loadError.orEmpty()}",
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.error,
                    )
                    Button(
                        onClick = { retryTick++ },
                        colors = primaryButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("重试", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        } else if (!r.hasData) {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = "该周期暂无账单数据",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            SmallTitle(text = "收支总览")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReportMetric("总支出", formatMoney(r.totalExpense), FinanceColors.expense, Modifier.weight(1f))
                        ReportMetric("总收入", formatMoney(r.totalIncome), FinanceColors.income, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReportMetric("净结余", formatMoney(r.netBalance, signed = true), MiuixTheme.colorScheme.onSurface, Modifier.weight(1f))
                        ReportMetric(
                            "储蓄率",
                            r.savingsRate?.let { String.format(Locale.CHINA, "%.1f%%", it) } ?: "--",
                            progressAccent(),
                            Modifier.weight(1f),
                        )
                    }
                    if (r.personaTags.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            r.personaTags.forEach { tag ->
                                TallyTagChip(text = tag, selected = true)
                            }
                        }
                    }
                }
            }

            if (r.topCategories.isNotEmpty()) {
                SmallTitle(text = "支出结构")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        r.topCategories.take(6).forEachIndexed { idx, stat ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stat.category, style = MiuixTheme.textStyles.body2)
                                Text(
                                    "${formatMoney(stat.amount)} · ${(stat.ratio * 100f).roundToInt()}%",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = stat.ratio.coerceIn(0f, 1f),
                                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                    foregroundColor = progressAccent(),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (idx < r.topCategories.take(6).lastIndex) {
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }

            SmallTitle(text = "消费习惯与亮点")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    r.maxSingleExpense?.let { max ->
                        Text(
                            text = "最大单笔支出：${max.category} ${formatMoney(max.amount)}（${max.dateLabel}）",
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                    r.highestSpendDay?.let { peak ->
                        Text(
                            text = "支出峰值日：${peak.dateLabel} ${formatMoney(peak.amount)}",
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                    Text(
                        text = "零支出天数：${r.zeroSpendDays} / ${r.totalDaysInScope} 天",
                        style = MiuixTheme.textStyles.body2,
                    )
                    Text(
                        text = "活跃时段：${r.peakTimeSlot} · 活跃星期：${r.peakDayOfWeek}",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "净资产：${formatCompactMoney(r.netWorth)} · 大件日均：${String.format(Locale.CHINA, "¥%.2f", r.activeBigItemDailyCost)}",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            SmallTitle(text = "AI 财务点评")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (!aiComment.isNullOrBlank()) {
                        Text(
                            text = aiComment.orEmpty(),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Button(
                        onClick = {
                            val targetReport = r
                            val requestedKey = targetReport.periodKey
                            scope.launch {
                                requestingAi = true
                                val res = withContext(Dispatchers.IO) {
                                    FinancialReportGenerator.requestAiComment(context, targetReport)
                                }
                                requestingAi = false
                                res.onSuccess { text ->
                                    if (report?.periodKey == requestedKey) {
                                        aiComment = text
                                    }
                                    notify("已生成 AI 点评")
                                }.onFailure { err ->
                                    notify("生成失败：${err.message}")
                                }
                            }
                        },
                        enabled = !requestingAi,
                        colors = primaryButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (requestingAi) "生成中..." else if (aiComment.isNullOrBlank()) "生成 AI 点评" else "重新生成点评",
                            style = MiuixTheme.textStyles.button,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetric(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.SemiBold),
            color = color,
        )
    }
}
