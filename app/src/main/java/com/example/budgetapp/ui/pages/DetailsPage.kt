package com.example.budgetapp.ui.pages

import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.PeriodStepperRow
import com.example.budgetapp.ui.components.LocalTallyContentBackdrop
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyFab
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.TallyTopAppBar
import com.example.budgetapp.ui.components.TransactionItemRow
import com.example.budgetapp.ui.components.combineScrollPadding
import com.example.budgetapp.ui.components.formatCompactMoney
import com.example.budgetapp.ui.components.formatDateHeader
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.components.formatMonthYear
import com.example.budgetapp.ui.components.isCountableExpense
import com.example.budgetapp.ui.components.isCountableIncome
import com.example.budgetapp.ui.components.rememberSingleLineRemark
import com.example.budgetapp.ui.components.txAssetName
import com.example.budgetapp.ui.components.txDisplayRemark
import com.example.budgetapp.ui.components.txLocalDate
import com.example.budgetapp.ui.components.txYearMonth
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.LocalShellBackdrop
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.util.TagManager
import java.time.LocalDate
import java.time.YearMonth
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 明细页：周期切换（按月/按年/全部）+ Miuix SearchBar + 多维筛选抽屉 + 按日分组时间线。
 */
@Composable
fun DetailsPage(
    transactions: List<Transaction>,
    assets: List<AssetAccount>,
    bottomClearance: Dp,
    onAddRecord: (LocalDate) -> Unit = {},
    onEditRecord: (Transaction) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val showQuickButton = remember {
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .getBoolean("details_quick_button", true)
    }
    val focusManager = LocalFocusManager.current
    val scrollBehavior = MiuixScrollBehavior()
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val shellBackdrop = LocalShellBackdrop.current ?: LocalPageBackdrop.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val effectiveBackdrop = if (blurActive) pageBackdrop else null
    val singleLineRemark = rememberSingleLineRemark()
    val filterScrollState = rememberScrollState()

    var periodMode by rememberSaveable { mutableIntStateOf(0) } // 0=按月, 1=按年, 2=全部
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var currentYear by rememberSaveable { mutableIntStateOf(LocalDate.now().year) }

    val searchState = rememberTextFieldState()
    val searchQuery = searchState.text.toString()

    var showFilterSheet by remember { mutableStateOf(false) }
    var filterType by remember { mutableIntStateOf(-1) } // -1=全部, 0=支出, 1=收入, 2=转账
    var filterCategory by remember { mutableStateOf<String?>(null) }
    var filterAssetId by remember { mutableIntStateOf(-1) } // -1=全部
    var filterTag by remember { mutableStateOf<String?>(null) }
    var filterReimburseOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableIntStateOf(0) } // 0=最新优先, 1=最早优先, 2=金额降序

    val assetsById = remember(assets) { assets.associateBy { it.id } }
    val allCategories = remember(transactions) {
        transactions.mapNotNull { it.category?.takeIf { c -> c.isNotBlank() } }.distinct().sorted()
    }
    val allTags = remember(transactions) {
        transactions.flatMap { TagManager.parseTags(it.tags) }.distinct().sorted()
    }

    val activeFilterCount = (if (filterType >= 0) 1 else 0) +
        (if (filterCategory != null) 1 else 0) +
        (if (filterAssetId >= 0) 1 else 0) +
        (if (filterTag != null) 1 else 0) +
        (if (filterReimburseOnly) 1 else 0) +
        (if (sortMode != 0) 1 else 0)

    val filtered = remember(
        transactions, periodMode, currentMonth, currentYear, searchQuery,
        filterType, filterCategory, filterAssetId, filterTag, filterReimburseOnly, sortMode,
    ) {
        val q = searchQuery.trim().lowercase()
        val list = transactions.filter { tx ->
            val inPeriod = when (periodMode) {
                0 -> txYearMonth(tx) == currentMonth
                1 -> txLocalDate(tx).year == currentYear
                else -> true
            }
            if (!inPeriod) return@filter false
            if (filterType >= 0 && tx.type != filterType) return@filter false
            if (filterCategory != null && tx.category != filterCategory) return@filter false
            if (filterAssetId >= 0 && tx.assetId != filterAssetId) return@filter false
            if (filterTag != null && !TagManager.hasTag(tx, filterTag)) return@filter false
            if (filterReimburseOnly && tx.reimburseStatus != Transaction.REIMBURSE_PENDING) return@filter false
            if (q.isNotEmpty()) {
                val matched = tx.category.orEmpty().lowercase().contains(q) ||
                    tx.subCategory.orEmpty().lowercase().contains(q) ||
                    txDisplayRemark(tx).lowercase().contains(q) ||
                    tx.note.orEmpty().lowercase().contains(q) ||
                    tx.tags.orEmpty().lowercase().contains(q) ||
                    tx.amount.toString().contains(q)
                if (!matched) return@filter false
            }
            true
        }
        when (sortMode) {
            1 -> list.sortedBy { it.date }
            2 -> list.sortedByDescending { if (it.type == 0) it.effectiveAmount else it.amount }
            else -> list.sortedByDescending { it.date }
        }
    }

    val periodIncome = remember(filtered) { filtered.filter { it.isCountableIncome() }.sumOf { it.amount } }
    val periodExpense = remember(filtered) { filtered.filter { it.isCountableExpense() }.sumOf { it.effectiveAmount } }

    val groupedByDate = remember(filtered, sortMode) {
        if (sortMode == 2) {
            emptyList()
        } else {
            val map = linkedMapOf<LocalDate, MutableList<Transaction>>()
            filtered.forEach { tx ->
                map.getOrPut(txLocalDate(tx)) { mutableListOf() }.add(tx)
            }
            map.entries.toList()
        }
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
                title = "明细",
                subtitle = "共 ${filtered.size} 笔",
                glass = glassActive,
                blurEnabled = blurActive,
                pageBackground = pageBackground,
                backdrop = effectiveBackdrop,
                scrollBehavior = scrollBehavior,
                actions = {
                    Box {
                        TopBarActionButton(
                            icon = TallyIcons.Filter,
                            contentDescription = "筛选",
                            onClick = { showFilterSheet = true },
                        )
                        if (activeFilterCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MiuixTheme.colorScheme.primary),
                            )
                        }
                    }
                    TopBarActionButton(
                        icon = TallyIcons.Settings,
                        contentDescription = "设置",
                        onClick = onOpenSettings,
                    )
                },
            )
        },
        floatingActionButton = {
            if (showQuickButton) {
                TallyFab(
                    icon = TallyIcons.Add,
                    contentDescription = "记一笔",
                    onClick = { onAddRecord(LocalDate.now()) },
                    modifier = Modifier.padding(bottom = bottomClearance),
                )
            }
        },
    ) { innerPadding ->
        val contentPadding = combineScrollPadding(innerPadding, extraBottom = bottomClearance + if (showQuickButton) 80.dp else 16.dp)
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
                        tabs = listOf("按月", "按年", "全部"),
                        selectedIndex = periodMode,
                        onSelect = { periodMode = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    TallyOverlayTextField(
                        state = searchState,
                        label = "搜索分类、备注、标签或金额",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        onKeyboardAction = { focusManager.clearFocus() },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchState.edit { replace(0, length, "") } },
                                ) {
                                    Icon(
                                        imageVector = TallyIcons.Close,
                                        contentDescription = "清空搜索",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(6.dp))
            }

            if (periodMode != 2) {
                item(key = "stepper") {
                    PeriodStepperRow(
                        label = if (periodMode == 0) formatMonthYear(currentMonth) else "${currentYear}年",
                        onPrevious = {
                            if (periodMode == 0) currentMonth = currentMonth.minusMonths(1)
                            else currentYear--
                        },
                        onNext = {
                            if (periodMode == 0) currentMonth = currentMonth.plusMonths(1)
                            else currentYear++
                        },
                    )
                }
            }

            if (activeFilterCount > 0) {
                item(key = "active_filters") {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (filterType >= 0) {
                            TallyTagChip(
                                text = when (filterType) {
                                    0 -> "支出"
                                    1 -> "收入"
                                    else -> "转账"
                                },
                                selected = true,
                                trailingIcon = TallyIcons.Close,
                                onClick = { filterType = -1 },
                            )
                        }
                        if (filterCategory != null) {
                            TallyTagChip(
                                text = filterCategory.orEmpty(),
                                selected = true,
                                trailingIcon = TallyIcons.Close,
                                onClick = { filterCategory = null },
                            )
                        }
                        if (filterAssetId >= 0) {
                            TallyTagChip(
                                text = assetsById[filterAssetId]?.name ?: "账户",
                                selected = true,
                                trailingIcon = TallyIcons.Close,
                                onClick = { filterAssetId = -1 },
                            )
                        }
                        if (filterTag != null) {
                            TallyTagChip(
                                text = "#${filterTag.orEmpty()}",
                                selected = true,
                                trailingIcon = TallyIcons.Close,
                                onClick = { filterTag = null },
                            )
                        }
                        if (filterReimburseOnly) {
                            TallyTagChip(
                                text = "仅待报销",
                                selected = true,
                                trailingIcon = TallyIcons.Close,
                                onClick = { filterReimburseOnly = false },
                            )
                        }
                        if (sortMode != 0) {
                            TallyTagChip(
                                text = if (sortMode == 1) "最早优先" else "金额降序",
                                selected = true,
                                trailingIcon = TallyIcons.Close,
                                onClick = { sortMode = 0 },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }

            item(key = "summary") {
                TallyOverlayCard(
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
                        DetailsSummaryCol("收入", formatMoney(periodIncome), FinanceColors.income, Modifier.weight(1f))
                        DetailsSummaryCol("支出", formatMoney(periodExpense), FinanceColors.expense, Modifier.weight(1f))
                        DetailsSummaryCol("结余", formatMoney(periodIncome - periodExpense, signed = true), MiuixTheme.colorScheme.onSurface, Modifier.weight(1f))
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty") {
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "没有找到匹配的账单",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            } else if (sortMode == 2) {
                item(key = "sorted_amount_title") {
                    SmallTitle(text = "按金额降序")
                }
                itemsIndexed(
                    items = filtered,
                    key = { _, tx -> "amt_${tx.id}" },
                ) { _, tx ->
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 8.dp),
                    ) {
                        TransactionItemRow(
                            tx = tx,
                            assetName = txAssetName(tx, assetsById),
                            singleLineRemark = singleLineRemark,
                            onClick = { onEditRecord(tx) },
                        )
                    }
                }
            } else {
                items(
                    items = groupedByDate,
                    key = { (date, _) -> date.toEpochDay() },
                ) { (date, list) ->
                    val dExp = list.filter { it.isCountableExpense() }.sumOf { it.effectiveAmount }
                    val dInc = list.filter { it.isCountableIncome() }.sumOf { it.amount }
                    val title = buildString {
                        append(formatDateHeader(date))
                        if (dExp > 0.0 || dInc > 0.0) {
                            append(" · ")
                            if (dExp > 0.0) append("支 ${formatCompactMoney(dExp)}")
                            if (dExp > 0.0 && dInc > 0.0) append(" ")
                            if (dInc > 0.0) append("收 ${formatCompactMoney(dInc)}")
                        }
                    }
                    SmallTitle(text = title)
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        list.forEachIndexed { idx, tx ->
                            TransactionItemRow(
                                tx = tx,
                                assetName = txAssetName(tx, assetsById),
                                singleLineRemark = singleLineRemark,
                                onClick = { onEditRecord(tx) },
                            )
                            if (idx < list.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }
        }
    // 多维筛选抽屉（位于 Scaffold 内，采样全窗 shellBackdrop）
    TallyBottomSheet(
        show = showFilterSheet,
        title = "筛选与排序",
        backdropOverride = shellBackdrop,
        scrollOffset = { filterScrollState.value.toFloat() },
        onDismissRequest = { showFilterSheet = false },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(filterScrollState)
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            SmallTitle(text = "排序方式")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("最新优先", "最早优先", "金额降序").forEachIndexed { idx, label ->
                        TallyTagChip(
                            text = label,
                            selected = sortMode == idx,
                            onClick = { sortMode = idx },
                        )
                    }
                }
            }

            SmallTitle(text = "账单类型")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(-1 to "全部", 0 to "支出", 1 to "收入", 2 to "转账").forEach { (valType, label) ->
                        TallyTagChip(
                            text = label,
                            selected = filterType == valType,
                            onClick = { filterType = valType },
                        )
                    }
                }
                HorizontalDivider()
                SwitchPreference(
                    title = "仅看等待报销的账单",
                    checked = filterReimburseOnly,
                    onCheckedChange = { filterReimburseOnly = it },
                )
            }

            if (allCategories.isNotEmpty()) {
                SmallTitle(text = "分类")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TallyTagChip(
                            text = "全部分类",
                            selected = filterCategory == null,
                            onClick = { filterCategory = null },
                        )
                        allCategories.forEach { cat ->
                            TallyTagChip(
                                text = cat,
                                selected = filterCategory == cat,
                                onClick = { filterCategory = if (filterCategory == cat) null else cat },
                            )
                        }
                    }
                }
            }

            if (assets.isNotEmpty()) {
                SmallTitle(text = "资产账户")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TallyTagChip(
                            text = "全部账户",
                            selected = filterAssetId == -1,
                            onClick = { filterAssetId = -1 },
                        )
                        assets.forEach { asset ->
                            TallyTagChip(
                                text = asset.name ?: "账户",
                                selected = filterAssetId == asset.id,
                                onClick = { filterAssetId = if (filterAssetId == asset.id) -1 else asset.id },
                            )
                        }
                    }
                }
            }

            if (allTags.isNotEmpty()) {
                SmallTitle(text = "场景标签")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TallyTagChip(
                            text = "全部标签",
                            selected = filterTag == null,
                            onClick = { filterTag = null },
                        )
                        allTags.forEach { tag ->
                            TallyTagChip(
                                text = "#$tag",
                                selected = filterTag == tag,
                                onClick = { filterTag = if (filterTag == tag) null else tag },
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = "重置",
                    onClick = {
                        filterType = -1
                        filterCategory = null
                        filterAssetId = -1
                        filterTag = null
                        filterReimburseOnly = false
                        sortMode = 0
                    },
                    colors = ButtonDefaults.textButtonColors(),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { showFilterSheet = false },
                    colors = primaryButtonColors(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("完成", style = MiuixTheme.textStyles.button)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
        }
    }
    }
}

@Composable
private fun DetailsSummaryCol(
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
            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
