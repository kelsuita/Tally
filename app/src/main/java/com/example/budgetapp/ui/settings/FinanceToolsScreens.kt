package com.example.budgetapp.ui.settings

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.AppDatabase
import com.example.budgetapp.database.Goal
import com.example.budgetapp.database.RecurringRule
import com.example.budgetapp.database.RenewalItem
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.SecondaryTopBarIcon
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.formatDateTime
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.components.isCountableExpense
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.util.AssistantConfig
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.util.MonthlyBudget
import com.example.budgetapp.util.RecurringTransactionManager
import com.example.budgetapp.viewmodel.FinanceViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private fun RecurringRule.cloneRule(): RecurringRule = RecurringRule().also { copy ->
    copy.id = id
    copy.type = type
    copy.amount = amount
    copy.currencySymbol = currencySymbol
    copy.category = category
    copy.subCategory = subCategory
    copy.assetId = assetId
    copy.periodUnit = periodUnit
    copy.periodInterval = periodInterval
    copy.startDate = startDate
    copy.endDate = endDate
    copy.triggerTime = triggerTime
    copy.note = note
    copy.isEnabled = isEnabled
    copy.createTime = createTime
}

private fun trimAmount(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

@Composable
private fun rememberNotifier(): Pair<SnackbarHostState, (String) -> Unit> {
    val scope = rememberCoroutineScope()
    val host = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, host) {
        { msg -> scope.launch { host.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }
    return host to notify
}

/** 周期记账规则管理页。 */
@Composable
fun RecurringRulesScreen(
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (snackbarHostState, notify) = rememberNotifier()
    val assets by viewModel.getAllAssets().observeLiveState(emptyList())
    var rules by remember { mutableStateOf<List<RecurringRule>>(emptyList()) }
    var reloadTick by remember { mutableIntStateOf(0) }

    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<RecurringRule?>(null) }
    var deletingRule by remember { mutableStateOf<RecurringRule?>(null) }
    var typeIndex by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedAssetId by remember { mutableIntStateOf(0) }
    var unitIndex by remember { mutableIntStateOf(2) }
    val amountState = rememberTextFieldState()
    val intervalState = rememberTextFieldState("1")
    val triggerState = rememberTextFieldState("00:00")
    val noteState = rememberTextFieldState()
    val startDateState = rememberTextFieldState()
    val scrollState = rememberScrollState()

    LaunchedEffect(reloadTick) {
        rules = withContext(Dispatchers.IO) {
            runCatching { AppDatabase.getDatabase(context).recurringRuleDao().getAllRulesSync() }
                .getOrDefault(emptyList())
        }
    }

    val categories = remember(typeIndex, showEditor) {
        if (typeIndex == 1) CategoryManager.getIncomeCategories(context)
        else CategoryManager.getExpenseCategories(context)
    }
    val unitLabels = listOf("天", "周", "月", "年")
    val unitKeys = listOf("DAY", "WEEK", "MONTH", "YEAR")

    fun openEditor(rule: RecurringRule?) {
        editingRule = rule
        if (rule == null) {
            typeIndex = 0
            selectedCategory = CategoryManager.getExpenseCategories(context).firstOrNull().orEmpty()
            selectedAssetId = 0
            unitIndex = 2
            amountState.edit { replace(0, length, "") }
            intervalState.edit { replace(0, length, "1") }
            triggerState.edit { replace(0, length, "00:00") }
            noteState.edit { replace(0, length, "") }
            startDateState.edit { replace(0, length, LocalDate.now().toString()) }
        } else {
            typeIndex = if (rule.type == 1) 1 else 0
            selectedCategory = rule.category.orEmpty()
            selectedAssetId = rule.assetId
            unitIndex = unitKeys.indexOf(rule.periodUnit).takeIf { it >= 0 } ?: 2
            amountState.edit { replace(0, length, trimAmount(rule.amount)) }
            intervalState.edit { replace(0, length, rule.periodInterval.coerceAtLeast(1).toString()) }
            triggerState.edit { replace(0, length, rule.triggerTime.orEmpty().ifBlank { "00:00" }) }
            noteState.edit { replace(0, length, rule.note.orEmpty()) }
            val date = Instant.ofEpochMilli(rule.startDate.takeIf { it > 0 } ?: System.currentTimeMillis())
                .atZone(ZoneId.systemDefault()).toLocalDate()
            startDateState.edit { replace(0, length, date.toString()) }
        }
        showEditor = true
    }

    fun regenerateCurrentMonth() {
        val ym = YearMonth.now()
        RecurringTransactionManager.generateMonthlyRecurringTransactions(context, ym.year, ym.monthValue - 1)
    }

    TallySecondaryScaffold(
        title = "周期记账规则",
        subtitle = "到期自动生成待生效账单",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(
                icon = TallyIcons.Add,
                contentDescription = "新增周期规则",
                onClick = { openEditor(null) },
            )
        },
        overlays = {
            TallyBottomSheet(
                show = showEditor,
                title = if (editingRule != null) "编辑周期规则" else "新增周期规则",
                scrollOffset = { scrollState.value.toFloat() },
                onDismissRequest = { showEditor = false },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(innerPadding)
                ) {
                    TallySegmentedTabs(
                        tabs = listOf("支出", "收入"),
                        selectedIndex = typeIndex,
                        onSelect = { idx ->
                            typeIndex = idx
                            val list = if (idx == 1) CategoryManager.getIncomeCategories(context)
                            else CategoryManager.getExpenseCategories(context)
                            if (selectedCategory !in list) selectedCategory = list.firstOrNull().orEmpty()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    TallyOverlayCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TallyOverlayTextField(
                                state = amountState,
                                label = "金额",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                categories.forEach { cat ->
                                    TallyTagChip(
                                        text = cat,
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                    )
                                }
                            }
                        }
                    }

                    SmallTitle(text = "周期")
                    TallyOverlayCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                unitLabels.forEachIndexed { idx, label ->
                                    TallyTagChip(text = "每$label", selected = unitIndex == idx, onClick = { unitIndex = idx })
                                }
                            }
                            TallyOverlayTextField(
                                state = intervalState,
                                label = "间隔数量（如每 2 月）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TallyOverlayTextField(
                                state = startDateState,
                                label = "开始日期（yyyy-MM-dd）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TallyOverlayTextField(
                                state = triggerState,
                                label = "生效时间（HH:mm）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    SmallTitle(text = "关联资产与备注")
                    TallyOverlayCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TallyTagChip(text = "不关联资产", selected = selectedAssetId == 0, onClick = { selectedAssetId = 0 })
                                assets.filter { it.type in 0..1 }.forEach { asset ->
                                    TallyTagChip(
                                        text = asset.name ?: "账户",
                                        selected = selectedAssetId == asset.id,
                                        onClick = { selectedAssetId = asset.id },
                                    )
                                }
                            }
                            TallyOverlayTextField(
                                state = noteState,
                                label = "备注（选填）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val amount = amountState.text.toString().trim().toDoubleOrNull()
                            if (amount == null || amount <= 0.0 || !amount.isFinite()) {
                                notify("请输入有效金额")
                                return@Button
                            }
                            val interval = intervalState.text.toString().trim().toIntOrNull()
                            if (interval == null || interval < 1) {
                                notify("间隔必须为正整数")
                                return@Button
                            }
                            val start = runCatching { LocalDate.parse(startDateState.text.toString().trim()) }.getOrNull()
                            if (start == null) {
                                notify("开始日期格式应为 yyyy-MM-dd")
                                return@Button
                            }
                            if (selectedCategory.isBlank()) {
                                notify("请选择分类")
                                return@Button
                            }
                            val startMillis = start.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            val rule = editingRule?.cloneRule() ?: RecurringRule()
                            rule.type = typeIndex
                            rule.amount = amount
                            rule.currencySymbol = selectedAssetId.takeIf { it > 0 }
                                ?.let { id -> assets.firstOrNull { it.id == id }?.currencySymbol }
                                ?.takeIf { !it.isNullOrBlank() } ?: "¥"
                            rule.category = selectedCategory
                            rule.assetId = selectedAssetId
                            rule.periodUnit = unitKeys[unitIndex]
                            rule.periodInterval = interval
                            rule.startDate = startMillis
                            rule.triggerTime = triggerState.text.toString().trim().ifBlank { "00:00" }
                            rule.note = noteState.text.toString().trim()
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val dao = AppDatabase.getDatabase(context).recurringRuleDao()
                                        if (rule.id > 0) dao.update(rule) else dao.insert(rule)
                                        regenerateCurrentMonth()
                                    }.isSuccess
                                }
                                notify(if (ok) "周期规则已保存" else "保存失败")
                                showEditor = false
                                reloadTick++
                            }
                        },
                        colors = primaryButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("保存规则", style = MiuixTheme.textStyles.button)
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }

            TallyConfirmDialog(
                show = deletingRule != null,
                title = "删除周期规则",
                summary = "删除后不再生成新的周期账单，已有账单保留。",
                confirmText = "删除",
                destructive = true,
                onDismiss = { deletingRule = null },
                onConfirm = {
                    val target = deletingRule ?: return@TallyConfirmDialog
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching { AppDatabase.getDatabase(context).recurringRuleDao().delete(target) }
                        }
                        deletingRule = null
                        reloadTick++
                        notify("已删除周期规则")
                    }
                },
            )
        },
    ) { _ ->
        if (rules.isEmpty()) {
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Text(
                    text = "暂无周期记账规则，点击右上角 + 新建（如每月房租、会员续费等）。",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                rules.forEachIndexed { idx, rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            val unitLabel = when (rule.periodUnit) {
                                "DAY" -> "天"; "WEEK" -> "周"; "YEAR" -> "年"; else -> "月"
                            }
                            Text(
                                text = "${rule.category.ifBlank { "未分类" }} · ${formatMoney(rule.amount, rule.currencySymbol ?: "¥")}",
                                style = MiuixTheme.textStyles.headline2,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (rule.type == 1) "收入" else "支出",
                                style = MiuixTheme.textStyles.footnote2,
                                color = if (rule.type == 1) FinanceColors.income else FinanceColors.expense,
                            )
                            Text(
                                text = "每 ${rule.periodInterval} $unitLabel · 起始 ${Instant.ofEpochMilli(rule.startDate).atZone(ZoneId.systemDefault()).toLocalDate()}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            if (!rule.note.isNullOrBlank()) {
                                Text(
                                    text = rule.note.orEmpty(),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        Switch(
                            checked = rule.isEnabled,
                            onCheckedChange = { checked ->
                                val copy = rule.cloneRule().apply { isEnabled = checked }
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        runCatching {
                                            AppDatabase.getDatabase(context).recurringRuleDao().update(copy)
                                            if (checked) regenerateCurrentMonth()
                                        }
                                    }
                                    reloadTick++
                                    notify(if (checked) "规则已启用并生成账单" else "规则已停用")
                                }
                            },
                        )
                        IconButton(onClick = { openEditor(rule) }) {
                            Icon(TallyIcons.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { deletingRule = rule }) {
                            Icon(
                                TallyIcons.Delete,
                                contentDescription = "删除",
                                tint = MiuixTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (idx < rules.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

/** 自动续费管理页。 */
@Composable
fun AutoRenewalScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val (snackbarHostState, notify) = rememberNotifier()
    val config = remember { AssistantConfig(context) }
    val items = remember { mutableStateListOf<RenewalItem>().apply { addAll(config.getRenewalList()) } }

    var showEditor by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableIntStateOf(-1) }
    var periodIndex by remember { mutableIntStateOf(0) }
    var unitIndex by remember { mutableIntStateOf(2) }
    val yearDateState = rememberTextFieldState()
    val monthDateState = rememberTextFieldState()
    val dayDateState = rememberTextFieldState()
    val objectState = rememberTextFieldState()
    val amountState = rememberTextFieldState()
    val durationState = rememberTextFieldState("1")
    val scrollState = rememberScrollState()

    fun openEditor(index: Int) {
        editingIndex = index
        val item = items.getOrNull(index)
        val today = LocalDate.now()
        periodIndex = when (item?.period) { "Year" -> 1; "Custom" -> 2; else -> 0 }
        unitIndex = when (item?.durationUnit) { "Day" -> 0; "Week" -> 1; "Year" -> 3; else -> 2 }
        yearDateState.edit { replace(0, length, (item?.year?.takeIf { it > 0 } ?: today.year).toString()) }
        monthDateState.edit { replace(0, length, (item?.month?.takeIf { it > 0 } ?: today.monthValue).toString()) }
        dayDateState.edit { replace(0, length, (item?.day?.takeIf { it > 0 } ?: today.dayOfMonth).toString()) }
        objectState.edit { replace(0, length, item?.`object`.orEmpty()) }
        amountState.edit { replace(0, length, item?.amount?.takeIf { it > 0f }?.let { trimAmount(it.toDouble()) }.orEmpty()) }
        durationState.edit { replace(0, length, (item?.durationValue?.takeIf { it > 0 } ?: 1).toString()) }
        showEditor = true
    }

    TallySecondaryScaffold(
        title = "自动续费管理",
        subtitle = "会员与订阅周期提醒",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(TallyIcons.Add, "新增续费项目", onClick = { openEditor(-1) })
        },
        overlays = {
            TallyBottomSheet(
                show = showEditor,
                title = if (editingIndex >= 0) "编辑续费项目" else "新增续费项目",
                scrollOffset = { scrollState.value.toFloat() },
                onDismissRequest = { showEditor = false },
            ) { innerPadding ->
                Column(
                    Modifier.fillMaxWidth().verticalScroll(scrollState).padding(innerPadding),
                ) {
                    TallySegmentedTabs(
                        tabs = listOf("每月", "每年", "自定义"),
                        selectedIndex = periodIndex,
                        onSelect = { periodIndex = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    TallyOverlayCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TallyOverlayTextField(state = objectState, label = "项目名称（如 视频会员）", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
                            TallyOverlayTextField(state = amountState, label = "续费金额", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                            if (periodIndex == 2) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TallyOverlayTextField(state = yearDateState, label = "年", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                    TallyOverlayTextField(state = monthDateState, label = "月", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                    TallyOverlayTextField(state = dayDateState, label = "日", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                }
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (periodIndex == 1) {
                                        TallyOverlayTextField(state = monthDateState, label = "月", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                    }
                                    TallyOverlayTextField(state = dayDateState, label = "日", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    if (periodIndex == 2) {
                        TallyOverlayCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TallyOverlayTextField(state = durationState, label = "间隔数量", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("天", "周", "月", "年").forEachIndexed { idx, label ->
                                        TallyTagChip(text = "每 $label", selected = unitIndex == idx, onClick = { unitIndex = idx })
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val name = objectState.text.toString().trim()
                            val amount = amountState.text.toString().trim().toFloatOrNull()
                            if (name.isEmpty()) { notify("请输入项目名称"); return@Button }
                            if (amount == null || amount <= 0f || !amount.isFinite()) { notify("请输入有效金额"); return@Button }
                            val month = monthDateState.text.toString().trim().toIntOrNull()?.takeIf { it in 1..12 }
                                ?: run { notify("月份应为 1-12"); return@Button }
                            val day = dayDateState.text.toString().trim().toIntOrNull()?.takeIf { it in 1..31 }
                                ?: run { notify("日期应为 1-31"); return@Button }
                            val year = yearDateState.text.toString().trim().toIntOrNull()?.takeIf { it in 1970..2200 }
                                ?: LocalDate.now().year
                            val duration = durationState.text.toString().trim().toIntOrNull() ?: 1
                            if (periodIndex == 2 && duration < 1) { notify("间隔必须大于 0"); return@Button }
                            val item = items.getOrNull(editingIndex) ?: RenewalItem()
                            item.`object` = name
                            item.amount = amount
                            item.period = when (periodIndex) { 1 -> "Year"; 2 -> "Custom"; else -> "Month" }
                            item.year = if (periodIndex == 2) year else 0
                            item.month = month
                            item.day = day
                            item.durationValue = if (periodIndex == 2) duration else 1
                            item.durationUnit = listOf("Day", "Week", "Month", "Year")[unitIndex.coerceIn(0, 3)]
                            if (editingIndex < 0) items.add(item) else items[editingIndex] = item
                            config.saveRenewalList(items.toList())
                            showEditor = false
                            notify("续费项目已保存")
                        },
                        colors = primaryButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("保存", style = MiuixTheme.textStyles.button) }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }
        },
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            if (items.isEmpty()) {
                Text(
                    text = "暂无自动续费项目，点击右上角 + 添加。",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                items.forEachIndexed { idx, item ->
                    val unitLabel = when (item.durationUnit) { "Day" -> "天"; "Week" -> "周"; "Year" -> "年"; else -> "月" }
                    val cycle = when (item.period) {
                        "Year" -> "每年"
                        "Custom" -> "每 ${item.durationValue} $unitLabel"
                        else -> "每月"
                    }
                    val dateText = when (item.period) {
                        "Year" -> "${item.month}月${item.day}日"
                        "Custom" -> "${item.year}年${item.month}月${item.day}日 起算"
                        else -> "每月 ${item.day} 日"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { openEditor(idx) }.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.`object`.orEmpty().ifBlank { "未命名项目" }, style = MiuixTheme.textStyles.headline2, color = MiuixTheme.colorScheme.onSurface)
                            Text("${formatMoney(item.amount.toDouble())} · $cycle", style = MiuixTheme.textStyles.footnote1, color = FinanceColors.expense)
                            Text(dateText, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        IconButton(onClick = {
                            items.removeAt(idx)
                            config.saveRenewalList(items.toList())
                            notify("已删除续费项目")
                        }) {
                            Icon(TallyIcons.Delete, contentDescription = "删除", tint = MiuixTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < items.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

/** 加班薪资标准设置页。 */
@Composable
fun OvertimeSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val (snackbarHostState, notify) = rememberNotifier()
    val config = remember { AssistantConfig(context) }
    val salaryState = rememberTextFieldState(config.monthlyBaseSalary.takeIf { it > 0f }?.let { trimAmount(it.toDouble()) }.orEmpty())
    val weekdayState = rememberTextFieldState(config.weekdayOvertimeRate.takeIf { it > 0f }?.let { trimAmount(it.toDouble()) }.orEmpty())
    val holidayState = rememberTextFieldState(config.holidayOvertimeRate.takeIf { it > 0f }?.let { trimAmount(it.toDouble()) }.orEmpty())

    TallySecondaryScaffold(
        title = "加班薪资标准",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TallyOverlayTextField(state = salaryState, label = "月薪底薪（元）", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                TallyOverlayTextField(state = weekdayState, label = "工作日时薪（元/小时）", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                TallyOverlayTextField(state = holidayState, label = "节假日/周末时薪（元/小时）", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val salary = salaryState.text.toString().trim().toFloatOrNull() ?: 0f
                            if (salary < 0f) { notify("月薪不能为负数"); return@Button }
                            val estimated = if (salary > 0f) salary / 174f else 0f
                            weekdayState.edit { replace(0, length, trimAmount(estimated.toDouble())) }
                            notify("已按 21.75 天 × 8 小时估算工作日时薪")
                        },
                        colors = primaryButtonColors(),
                        modifier = Modifier.weight(1f),
                    ) { Text("按底薪估算", style = MiuixTheme.textStyles.button) }
                    Button(
                        onClick = {
                            val salary = salaryState.text.toString().trim().toFloatOrNull() ?: 0f
                            val weekday = weekdayState.text.toString().trim().toFloatOrNull() ?: 0f
                            val holiday = holidayState.text.toString().trim().toFloatOrNull() ?: 0f
                            if (salary < 0f || weekday < 0f || holiday < 0f) { notify("金额不能为负"); return@Button }
                            config.monthlyBaseSalary = salary
                            config.weekdayOvertimeRate = weekday
                            config.holidayOvertimeRate = holiday
                            notify("加班薪资标准已保存")
                        },
                        colors = primaryButtonColors(),
                        modifier = Modifier.weight(1f),
                    ) { Text("保存", style = MiuixTheme.textStyles.button) }
                }
            }
        }
    }
}

private data class CurrencyOption(val code: String, val symbol: String, val name: String)

private val CURRENCY_OPTIONS = listOf(
    CurrencyOption("CNY", "¥", "人民币"), CurrencyOption("USD", "$", "美元"), CurrencyOption("EUR", "€", "欧元"),
    CurrencyOption("GBP", "£", "英镑"), CurrencyOption("HKD", "HK$", "港币"), CurrencyOption("TWD", "NT$", "新台币"),
    CurrencyOption("JPY", "JP¥", "日元"), CurrencyOption("KRW", "₩", "韩元"), CurrencyOption("CAD", "C$", "加元"),
    CurrencyOption("AUD", "A$", "澳元"), CurrencyOption("SGD", "S$", "新加坡元"), CurrencyOption("NZD", "NZ$", "新西兰元"),
    CurrencyOption("INR", "₹", "印度卢比"), CurrencyOption("RUB", "₽", "卢布"), CurrencyOption("THB", "฿", "泰铢"),
    CurrencyOption("VND", "₫", "越南盾"), CurrencyOption("PHP", "₱", "比索"), CurrencyOption("BRL", "R$", "雷亚尔"),
    CurrencyOption("IDR", "Rp", "印尼盾"), CurrencyOption("MYR", "RM", "林吉特"), CurrencyOption("CHF", "CHF", "瑞郎"),
    CurrencyOption("TRY", "₺", "土耳其里拉"), CurrencyOption("ILS", "₪", "谢克尔"), CurrencyOption("SEK", "kr", "瑞典克朗"),
    CurrencyOption("NOK", "kr", "挪威克朗"), CurrencyOption("DKK", "kr", "丹麦克朗"), CurrencyOption("PLN", "zł", "波兰兹罗提"),
    CurrencyOption("CZK", "Kč", "捷克克朗"), CurrencyOption("HUF", "Ft", "匈牙利福林"), CurrencyOption("AED", "DH", "阿联酋迪拉姆"),
    CurrencyOption("SAR", "SR", "沙特里亚尔"), CurrencyOption("ZAR", "R", "南非兰特"),
)

/** 货币单位设置页。 */
@Composable
fun CurrencySettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    val (snackbarHostState, notify) = rememberNotifier()
    var enabled by remember { mutableStateOf(prefs.getBoolean("enable_currency", false)) }
    var singleMode by remember { mutableStateOf(prefs.getBoolean("single_currency_mode", false)) }
    var currentCode by remember { mutableStateOf(prefs.getString("default_currency_code", "CNY") ?: "CNY") }
    var currentSymbol by remember { mutableStateOf(prefs.getString("default_currency_symbol", "¥") ?: "¥") }

    TallySecondaryScaffold(
        title = "货币单位设置",
        subtitle = "当前：$currentCode ($currentSymbol)",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            SwitchPreference(
                title = "启用多币种记账",
                modifier = Modifier.preferenceFlashTarget("支持的币种"),
                summary = "记账时显示币种选择，按币种符号记录金额",
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    prefs.edit().putBoolean("enable_currency", it).apply()
                    notify(if (it) "已启用多币种" else "已关闭多币种")
                },
            )
            SwitchPreference(
                title = "单币种模式",
                summary = "隐藏币种切换入口，仅使用默认货币",
                checked = singleMode,
                enabled = enabled,
                onCheckedChange = {
                    singleMode = it
                    prefs.edit().putBoolean("single_currency_mode", it).apply()
                },
            )
        }
        SmallTitle(text = "默认货币（${CURRENCY_OPTIONS.size} 种）")
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            FlowRow(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CURRENCY_OPTIONS.forEach { option ->
                    TallyTagChip(
                        text = "${option.code} ${option.symbol} ${option.name}",
                        selected = currentCode == option.code,
                        onClick = {
                            currentCode = option.code
                            currentSymbol = option.symbol
                            prefs.edit()
                                .putString("default_currency_code", option.code)
                                .putString("default_currency_symbol", option.symbol)
                                .apply()
                            notify("默认货币已设为 ${option.name} (${option.symbol})")
                        },
                    )
                }
            }
        }
    }
}

/** 预算历史时间线页。 */
@Composable
fun BudgetHistoryScreen(
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    val (snackbarHostState, notify) = rememberNotifier()
    val transactions by viewModel.getAllTransactions().observeLiveState(emptyList())
    val goals by viewModel.getAllGoals().observeLiveState(emptyList())
    var showDateBg by remember { mutableStateOf(prefs.getBoolean(MonthlyBudget.KEY_RECORD_DATE_BACKGROUND, true)) }
    var showRecordCard by remember { mutableStateOf(prefs.getBoolean(MonthlyBudget.KEY_RECORD_CARD, true)) }
    var deletingGoal by remember { mutableStateOf<Goal?>(null) }

    data class HistoryMonth(val month: YearMonth, val budget: Double, val spent: Double, val surplus: Double)

    val months = remember(transactions, prefs) {
        val today = YearMonth.now()
        val startRaw = prefs.getLong("budget_start_time", 0L)
        val startMonth = if (startRaw > 0L) {
            YearMonth.from(Instant.ofEpochMilli(startRaw).atZone(ZoneId.systemDefault()))
        } else {
            today.minusMonths(5)
        }
        val detailed = prefs.getBoolean("is_detailed_budget_enabled", false)
        val cats = CategoryManager.getExpenseCategories(context)
        val result = ArrayList<HistoryMonth>()
        var ym = startMonth
        while (!ym.isAfter(today)) {
            val budget = if (detailed) {
                cats.sumOf { prefs.getFloat("budget_cat_$it", 0f).toDouble() }
            } else {
                prefs.getFloat("budget_${ym.year}_${ym.monthValue}", prefs.getFloat("monthly_budget", 0f)).toDouble()
            }
            val spent = transactions.filter {
                it.isCountableExpense() && !it.excludeFromBudget &&
                    YearMonth.from(Instant.ofEpochMilli(it.date).atZone(ZoneId.systemDefault())) == ym
            }.sumOf { it.effectiveAmount }
            if (budget > 0.0 || spent > 0.0) {
                result.add(HistoryMonth(ym, budget, spent, budget - spent))
            }
            ym = ym.plusMonths(1)
            if (result.size > 120) break
        }
        result.reversed()
    }
    val finishedGoals = remember(goals) {
        goals.filter { it.isFinished }.sortedByDescending { it.finishedDate }
    }

    TallySecondaryScaffold(
        title = "预算历史",
        subtitle = "月度预算结余与目标达成记录",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        overlays = {
            TallyConfirmDialog(
                show = deletingGoal != null,
                title = "删除目标记录",
                summary = "将从历史中删除已完成目标「${deletingGoal?.name.orEmpty()}」。",
                confirmText = "删除",
                destructive = true,
                onDismiss = { deletingGoal = null },
                onConfirm = {
                    deletingGoal?.let {
                        viewModel.deleteGoal(it)
                        notify("已删除目标记录")
                    }
                    deletingGoal = null
                },
            )
        },
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            SwitchPreference(
                title = "日历预算底色",
                summary = "在记账页日历中标识预算相关日期",
                checked = showDateBg,
                onCheckedChange = {
                    showDateBg = it
                    prefs.edit().putBoolean(MonthlyBudget.KEY_RECORD_DATE_BACKGROUND, it).apply()
                },
            )
            SwitchPreference(
                title = "记账页显示预算卡片",
                summary = "在记账页顶部展示本月预算进度",
                checked = showRecordCard,
                onCheckedChange = {
                    showRecordCard = it
                    prefs.edit().putBoolean(MonthlyBudget.KEY_RECORD_CARD, it).apply()
                },
            )
        }
        if (finishedGoals.isNotEmpty()) {
            SmallTitle(text = "目标达成")
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                finishedGoals.forEachIndexed { idx, goal ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { deletingGoal = goal }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(goal.name ?: "未命名目标", style = MiuixTheme.textStyles.headline2, color = MiuixTheme.colorScheme.onSurface)
                            Text(
                                text = "达成于 ${if (goal.finishedDate > 0) formatDateTime(goal.finishedDate) else "未知时间"} · 目标 ${formatMoney(goal.targetAmount)}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = FinanceColors.income,
                            )
                        }
                        Icon(TallyIcons.Delete, contentDescription = "删除", tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(18.dp))
                    }
                    if (idx < finishedGoals.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
        SmallTitle(text = "月度预算时间线")
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            if (months.isEmpty()) {
                Text(
                    text = "暂无预算历史，设置月度预算后这里会记录每月的预算执行情况。",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                months.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${item.month.year}年${item.month.monthValue}月",
                                style = MiuixTheme.textStyles.headline2,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "预算 ${formatMoney(item.budget)} · 支出 ${formatMoney(item.spent)}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Text(
                            text = if (item.surplus >= 0) "结余 ${formatMoney(item.surplus)}" else "超支 ${formatMoney(-item.surplus)}",
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                            color = if (item.surplus >= 0) FinanceColors.income else FinanceColors.expense,
                        )
                    }
                    if (idx < months.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

/** 报销历史页。 */
@Composable
fun ReimburseHistoryScreen(
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val (snackbarHostState, _) = rememberNotifier()
    val history by viewModel.getReimburseHistoryTransactionsLive().observeLiveState(emptyList())
    val assets by viewModel.getAllAssets().observeLiveState(emptyList())
    val sorted = remember(history) {
        history.filter { it.reimburseStatus != Transaction.REIMBURSE_NONE || it.reimbursedAmount > 0.0 }
            .sortedWith(compareByDescending<Transaction> { it.reimburseTime }.thenByDescending { it.date })
    }

    TallySecondaryScaffold(
        title = "报销历史",
        subtitle = "共 ${sorted.size} 笔报销/退款记录",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            if (sorted.isEmpty()) {
                Text(
                    text = "暂无报销历史记录。为支出标记「待报销」并在预算页核销后，会在此显示记录。",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                sorted.forEachIndexed { idx, tx ->
                    val done = tx.reimburseStatus == Transaction.REIMBURSE_DONE
                    val remaining = tx.remainingReimbursableAmount
                    val assetName = assets.firstOrNull { it.id == tx.reimburseAssetId }?.name
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "${tx.category?.ifBlank { "未分类" } ?: "未分类"} · ${formatMoney(tx.amount, tx.currencySymbol?.ifBlank { "¥" } ?: "¥")}",
                                    style = MiuixTheme.textStyles.headline2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "原账单：${formatDateTime(tx.date)}",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            TallyTagChip(
                                text = if (done) "已结清" else if (tx.reimburseStatus == Transaction.REIMBURSE_PENDING) "待报销" else "已撤销",
                                selected = done,
                                accentColor = if (done) FinanceColors.income else FinanceColors.warning,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "已报销 ${formatMoney(tx.reimbursedAmount)}" +
                                if (remaining > 0.004) " · 剩余待报销 ${formatMoney(remaining)}" else "",
                            style = MiuixTheme.textStyles.footnote1,
                            color = FinanceColors.income,
                        )
                        if (tx.reimburseTime > 0L) {
                            Text(
                                text = "最近核销：${formatDateTime(tx.reimburseTime)}" + (if (!assetName.isNullOrBlank()) " · 入账至 $assetName" else ""),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    if (idx < sorted.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}
