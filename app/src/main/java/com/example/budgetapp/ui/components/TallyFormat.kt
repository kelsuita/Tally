package com.example.budgetapp.ui.components

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.util.TagManager
import com.example.budgetapp.util.ThemeConfig
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
private val DATE_TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA)
private val MONTH_YEAR_FMT = DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)
private val WEEKDAY_CN = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun formatMoney(amount: Double, symbol: String = "¥", signed: Boolean = false): String {
    val safe = if (amount.isFinite()) amount else 0.0
    val cleanSymbol = symbol.ifBlank { "¥" }
    val formatted = String.format(Locale.CHINA, "%.2f", abs(safe))
    val sign = when {
        safe < -0.0001 -> "-"
        signed && safe > 0.0001 -> "+"
        else -> ""
    }
    return "$sign$cleanSymbol$formatted"
}

fun formatCompactMoney(amount: Double, symbol: String = "¥"): String {
    val safe = if (amount.isFinite()) amount else 0.0
    val absVal = abs(safe)
    val prefix = if (safe < -0.0001) "-" else ""
    return when {
        absVal >= 100000.0 -> String.format(Locale.CHINA, "%s%s%.1fw", prefix, symbol, absVal / 10000.0)
        absVal >= 10000.0 -> String.format(Locale.CHINA, "%s%s%.2fw", prefix, symbol, absVal / 10000.0)
        abs(absVal - round(absVal)) < 0.005 -> String.format(Locale.CHINA, "%s%s%.0f", prefix, symbol, absVal)
        else -> String.format(Locale.CHINA, "%s%s%.1f", prefix, symbol, absVal)
    }
}

fun Transaction.isExpenseRecord(): Boolean = isSettled && type == 0 && category != "资产互转"

fun Transaction.isIncomeRecord(): Boolean = isSettled && type == 1 && category != "资产互转"

fun Transaction.isCountableExpense(): Boolean = isExpenseRecord() && !excludeFromStats

fun Transaction.isCountableIncome(): Boolean = isIncomeRecord() && !excludeFromStats

@Composable
fun rememberSingleLineRemark(): Boolean {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE) }
    var value by remember(prefs) { mutableStateOf(prefs.getBoolean(ThemeConfig.KEY_SINGLE_LINE_REMARK, false)) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == ThemeConfig.KEY_SINGLE_LINE_REMARK) {
                value = sp.getBoolean(ThemeConfig.KEY_SINGLE_LINE_REMARK, false)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value
}

fun formatMonthYear(month: YearMonth): String = month.format(MONTH_YEAR_FMT)

fun formatDateHeader(date: LocalDate): String {
    val today = LocalDate.now()
    val weekday = WEEKDAY_CN[(date.dayOfWeek.value - 1).coerceIn(0, 6)]
    val suffix = when (date) {
        today -> " · 今天"
        today.minusDays(1) -> " · 昨天"
        today.minusDays(2) -> " · 前天"
        else -> ""
    }
    return "${date.monthValue}月${date.dayOfMonth}日 $weekday$suffix"
}

fun formatTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalTime().format(TIME_FMT)

fun formatDateTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(DATE_TIME_FMT)

fun txLocalDate(tx: Transaction): LocalDate =
    Instant.ofEpochMilli(tx.date).atZone(ZoneId.systemDefault()).toLocalDate()

fun txLocalTime(tx: Transaction): LocalTime =
    Instant.ofEpochMilli(tx.date).atZone(ZoneId.systemDefault()).toLocalTime()

fun txYearMonth(tx: Transaction): YearMonth = YearMonth.from(txLocalDate(tx))

fun txDisplayRemark(tx: Transaction): String =
    ThemeConfig.extractEditableRemark(tx.note, tx.remark)

fun txAssetName(tx: Transaction, assetsById: Map<Int, AssetAccount>): String? =
    if (tx.assetId > 0) assetsById[tx.assetId]?.name else null

fun txTypeLabel(type: Int): String = when (type) {
    1 -> "收入"
    2 -> "转账"
    3 -> "负债"
    4 -> "借出"
    else -> "支出"
}

/**
 * 全应用统一的交易记录行组件（无嵌套 clickable，兼容 Miuix Indication）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionItemRow(
    tx: Transaction,
    assetName: String?,
    singleLineRemark: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isIncome = tx.type == 1
    val isExpense = tx.type == 0
    val amountColor = when {
        isIncome -> FinanceColors.income
        isExpense -> FinanceColors.expense
        else -> MiuixTheme.colorScheme.onSurface
    }
    val displayAmount = if (isExpense && tx.hasReimbursement()) tx.effectiveAmount else tx.amount
    val prefix = when {
        isIncome -> "+"
        isExpense -> "-"
        else -> ""
    }
    val titleText = buildString {
        append(tx.category?.takeIf { it.isNotBlank() } ?: "未分类")
        if (!tx.subCategory.isNullOrBlank()) {
            append(" · ")
            append(tx.subCategory)
        }
    }
    val remark = txDisplayRemark(tx)
    val tags = TagManager.parseTags(tx.tags)
    val badgeColor = MiuixTheme.colorScheme.primary
    val initialChar = (tx.category?.trim()?.firstOrNull() ?: '账').toString()

    val clickMod = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickMod)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        isIncome -> FinanceColors.income.copy(alpha = 0.14f)
                        isExpense -> badgeColor.copy(alpha = 0.12f)
                        else -> MiuixTheme.colorScheme.secondaryContainer
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initialChar,
                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                color = when {
                    isIncome -> FinanceColors.income
                    isExpense -> badgeColor
                    else -> MiuixTheme.colorScheme.onSecondaryContainer
                },
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleText,
                style = MiuixTheme.textStyles.headline2,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (remark.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = remark,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = if (singleLineRemark) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val metaParts = buildList {
                add(formatTime(tx.date))
                if (!assetName.isNullOrBlank()) add(assetName)
                if (!tx.isSettled) add("待生效")
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = metaParts.joinToString(" · "),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val hasBadges = tx.reimburseStatus != Transaction.REIMBURSE_NONE ||
                tx.isAmortized() ||
                tx.excludeFromStats ||
                tx.excludeFromBudget ||
                tags.isNotEmpty()
            if (hasBadges) {
                Spacer(Modifier.height(5.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (tx.reimburseStatus == Transaction.REIMBURSE_PENDING) {
                        InlineMetaBadge("待报销", FinanceColors.warning)
                    } else if (tx.reimburseStatus == Transaction.REIMBURSE_DONE) {
                        InlineMetaBadge("已报销", FinanceColors.income)
                    }
                    if (tx.isAmortized()) {
                        InlineMetaBadge("摊销${tx.amortizeMonths}期", MiuixTheme.colorScheme.primary)
                    }
                    if (tx.excludeFromStats) {
                        InlineMetaBadge("不计收支", MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    if (tx.excludeFromBudget) {
                        InlineMetaBadge("不计预算", MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    tags.take(3).forEach { tag ->
                        InlineMetaBadge("#$tag", MiuixTheme.colorScheme.primary)
                    }
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (prefix.isNotEmpty()) {
                    "$prefix${formatMoney(abs(displayAmount), tx.currencySymbol ?: "¥")}"
                } else {
                    formatMoney(displayAmount, tx.currencySymbol ?: "¥")
                },
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                color = amountColor,
                maxLines = 1,
            )
            if (isExpense && tx.hasReimbursement()) {
                Text(
                    text = "原 ${formatCompactMoney(tx.amount, tx.currencySymbol ?: "¥")}",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun InlineMetaBadge(
    text: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2,
            color = accent,
            maxLines = 1,
        )
    }
}
