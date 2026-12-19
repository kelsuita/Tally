package com.example.budgetapp.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.BigItem
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.TallyTopAppBar
import com.example.budgetapp.ui.components.combineScrollPadding
import com.example.budgetapp.ui.components.formatCompactMoney
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.progressAccent
import com.example.budgetapp.util.CreditCardBillingHelper
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 资产与大件页：净资产概览 + 快捷操作 + 分组账户列表（资产/理财/负债信用/借出/分期）+ 我的大件。
 */
@Composable
fun AssetsPage(
    assets: List<AssetAccount>,
    bigItems: List<BigItem>,
    transactions: List<Transaction>,
    bottomClearance: Dp,
    onAddAsset: () -> Unit,
    onEditAsset: (AssetAccount) -> Unit,
    onOpenTransfer: () -> Unit,
    onAddBigItem: () -> Unit,
    onEditBigItem: (BigItem) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val effectiveBackdrop = if (blurActive) pageBackdrop else null

    val included = remember(assets) { assets.filter { it.isIncludedInTotal } }
    val totalAssets = remember(included) {
        included.filter { it.type == 0 || it.type == 2 || it.type == 3 }.sumOf { it.amount } +
            included.filter { it.type == 1 && it.amount < 0.0 }.sumOf { -it.amount }
    }
    val totalDebt = remember(included) {
        included.filter { it.type == 1 && it.amount > 0.0 }.sumOf { it.amount } +
            included.filter { it.type == 4 }.sumOf { it.remainingAmount.coerceAtLeast(0.0) }
    }
    val netWorth = totalAssets - totalDebt

    val groupedAccounts = remember(assets) {
        listOf(
            "资金账户" to assets.filter { it.type == 0 },
            "理财账户" to assets.filter { it.type == 3 },
            "负债与信用" to assets.filter { it.type == 1 },
            "借出款项" to assets.filter { it.type == 2 },
            "分期计划" to assets.filter { it.type == 4 },
        ).filter { it.second.isNotEmpty() }
    }

    val activeBigItems = remember(bigItems) { bigItems.filter { it.isActive } }
    val totalDailyCost = remember(activeBigItems) { activeBigItems.sumOf { it.dailyCost } }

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
                title = "资产",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = effectiveBackdrop,
                scrollBehavior = scrollBehavior,
                actions = {
                    TopBarActionButton(
                        icon = TallyIcons.Transfer,
                        contentDescription = "资产转账",
                        onClick = onOpenTransfer,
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
            item(key = "hero") {
                SmallTitle(text = "资产总览")
                TallyOverlayCard(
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
                            text = formatMoney(netWorth),
                            style = MiuixTheme.textStyles.title1,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "总资产",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = formatMoney(totalAssets),
                                    style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                                    color = FinanceColors.income,
                                    maxLines = 1,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "总负债",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = formatMoney(totalDebt),
                                    style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                                    color = FinanceColors.expense,
                                    maxLines = 1,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TallyTagChip(
                                text = "新增账户",
                                selected = true,
                                leadingIcon = TallyIcons.Add,
                                onClick = onAddAsset,
                            )
                            TallyTagChip(
                                text = "资产转账",
                                selected = false,
                                leadingIcon = TallyIcons.Transfer,
                                onClick = onOpenTransfer,
                            )
                            TallyTagChip(
                                text = "新增大件",
                                selected = false,
                                leadingIcon = TallyIcons.Add,
                                onClick = onAddBigItem,
                            )
                        }
                    }
                }
            }

            if (groupedAccounts.isEmpty()) {
                item(key = "accounts_empty") {
                    SmallTitle(text = "资产账户")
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
                                text = "还没有添加资产账户",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            } else {
                groupedAccounts.forEach { (groupName, groupList) ->
                    val includedList = groupList.filter { it.isIncludedInTotal }
                    val subtotal = if (groupName == "分期计划") {
                        includedList.sumOf { it.remainingAmount.coerceAtLeast(0.0) }
                    } else {
                        includedList.sumOf { it.amount }
                    }
                    item(key = "group_$groupName") {
                        SmallTitle(text = "$groupName · ${formatCompactMoney(subtotal)}")
                        TallyOverlayCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                        ) {
                            groupList.forEachIndexed { idx, account ->
                                AccountRowItem(
                                    account = account,
                                    transactions = transactions,
                                    onClick = { onEditAsset(account) },
                                )
                                if (idx < groupList.lastIndex) {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "big_items_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val subtitle = if (activeBigItems.isNotEmpty()) {
                        "我的大件 · 日均 ${String.format(Locale.CHINA, "¥%.2f", totalDailyCost)}"
                    } else {
                        "我的大件"
                    }
                    SmallTitle(
                        text = subtitle,
                        modifier = Modifier.weight(1f),
                    )
                    TallyTagChip(
                        text = "添加",
                        selected = true,
                        leadingIcon = TallyIcons.Add,
                        onClick = onAddBigItem,
                    )
                }
            }

            if (bigItems.isEmpty()) {
                item(key = "big_items_empty") {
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
                                text = "记录数码、家电等大件物品，自动计算日均持有成本",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = bigItems,
                    key = { "big_${it.id}" },
                ) { item ->
                    val statusText = when (item.status) {
                        BigItem.STATUS_RETIRED -> "已退役"
                        BigItem.STATUS_RESOLD -> "已转卖"
                        else -> "服役中"
                    }
                    val statusColor = when (item.status) {
                        BigItem.STATUS_RETIRED -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                        BigItem.STATUS_RESOLD -> FinanceColors.income
                        else -> progressAccent()
                    }
                    TallyOverlayCard(
                        onClick = { onEditBigItem(item) },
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
                                    text = item.name?.takeIf { it.isNotBlank() } ?: "未命名大件",
                                    style = MiuixTheme.textStyles.headline2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                TallyTagChip(
                                    text = statusText,
                                    selected = true,
                                    accentColor = statusColor,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "净成本 ${formatCompactMoney(item.netCost)} · 已用 ${item.usedDays} 天",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = String.format(Locale.CHINA, "¥%.2f/天", item.dailyCost),
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                            if (item.expectedMonths > 0) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = item.expectedProgress.coerceIn(0f, 1f),
                                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                        foregroundColor = statusColor,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun AccountRowItem(
    account: AssetAccount,
    transactions: List<Transaction>,
    onClick: () -> Unit,
) {
    val subtitle = remember(account, transactions) {
        when {
            account.hasCreditBillingConfig() -> {
                val summary = CreditCardBillingHelper.computeAccountSummary(account, transactions)
                "账单日 ${account.billingDay}日 · 距还款 ${summary.daysUntilRepayment}天"
            }
            account.type == 3 && account.interestRate > 0 -> {
                val kind = if (account.isFixedTerm) "定期" else "活期"
                "$kind · 年化 ${account.interestRate}%"
            }
            account.type == 4 && account.totalInstallments > 0 -> {
                val paid = account.paidInstallmentsList.size
                "已还 $paid / ${account.totalInstallments} 期"
            }
            !account.assetCategory.isNullOrBlank() -> account.assetCategory
            else -> account.noteText?.takeIf { it.isNotBlank() } ?: ""
        }
    }
    val displayAmount = if (account.type == 4) account.remainingAmount else account.amount
    val amountColor = when {
        account.type == 1 || account.type == 4 -> FinanceColors.expense
        account.amount < 0 -> FinanceColors.expense
        else -> MiuixTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = account.name ?: "未命名账户",
                    style = MiuixTheme.textStyles.headline2,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!account.isIncludedInTotal) {
                    Spacer(Modifier.width(6.dp))
                    TallyTagChip(text = "不计入", selected = false)
                }
            }
            if (subtitle.isNotBlank()) {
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
            text = formatMoney(displayAmount, account.currencySymbol ?: "¥"),
            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
            color = amountColor,
            maxLines = 1,
        )
    }
}
