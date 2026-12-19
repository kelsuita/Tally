package com.example.budgetapp.ui.editors

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.LedgerEntity
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyDialog
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.formatDateTime
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.util.CurrencyUtils
import com.example.budgetapp.util.LedgerManager
import com.example.budgetapp.util.TagManager
import com.example.budgetapp.util.ThemeConfig
import com.example.budgetapp.viewmodel.FinanceViewModel
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val AMORTIZE_OPTIONS = listOf(0, 3, 6, 12, 24)

/**
 * 记一笔 / 编辑账单底部抽屉（始终保持组合，通过 show 驱动进退场）。
 */
@Composable
fun RecordEditorSheet(
    show: Boolean,
    editingTx: Transaction?,
    initialDate: LocalDate,
    assets: List<AssetAccount>,
    ledgers: List<LedgerEntity>,
    multiLedgerEnabled: Boolean,
    activeLedgerId: Long,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionKey = editingTx?.id ?: -1

    val amountState = rememberTextFieldState()
    val remarkState = rememberTextFieldState()

    var txType by remember { mutableIntStateOf(0) }
    var currencySymbol by remember { mutableStateOf("¥") }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedSubCategory by remember { mutableStateOf("") }
    var selectedAssetId by remember { mutableIntStateOf(0) }
    var selectedLedgerId by remember { mutableStateOf(LedgerManager.DEFAULT_LEDGER_ID) }
    var selectedDateTime by remember { mutableStateOf(LocalDateTime.now()) }
    var excludeFromBudget by remember { mutableStateOf(false) }
    var markPendingReimburse by remember { mutableStateOf(false) }
    var amortizeMonths by remember { mutableIntStateOf(0) }
    var showMoreOptions by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRevokeConfirm by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val selectedTags = remember { mutableStateListOf<String>() }

    val expenseCategories = remember(show) { CategoryManager.getExpenseCategories(context) }
    val incomeCategories = remember(show) { CategoryManager.getIncomeCategories(context) }
    val subCatEnabled = remember(show) { CategoryManager.isSubCategoryEnabled(context) }
    val recentTags = remember(show) { TagManager.getRecentTags(context) }

    LaunchedEffect(show, sessionKey, initialDate) {
        if (!show) return@LaunchedEffect
        errorText = null
        showMoreOptions = false
        if (editingTx != null) {
            txType = editingTx.type.coerceIn(0, 2)
            amountState.edit {
                replace(0, length, if (editingTx.amount > 0) trimDouble(editingTx.amount) else "")
            }
            val editRemark = ThemeConfig.extractEditableRemark(editingTx.note, editingTx.remark)
            remarkState.edit { replace(0, length, editRemark) }
            currencySymbol = editingTx.currencySymbol?.takeIf { it.isNotBlank() } ?: "¥"
            selectedCategory = editingTx.category.orEmpty()
            selectedSubCategory = editingTx.subCategory.orEmpty()
            selectedAssetId = editingTx.assetId
            selectedLedgerId = editingTx.ledgerId.takeIf { it > 0L } ?: LedgerManager.DEFAULT_LEDGER_ID
            selectedDateTime = Instant.ofEpochMilli(editingTx.date)
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime()
            excludeFromBudget = editingTx.excludeFromBudget
            markPendingReimburse = editingTx.reimburseStatus == Transaction.REIMBURSE_PENDING
            amortizeMonths = editingTx.amortizeMonths
            selectedTags.clear()
            selectedTags.addAll(TagManager.parseTags(editingTx.tags))
        } else {
            txType = 0
            amountState.edit { replace(0, length, "") }
            remarkState.edit { replace(0, length, "") }
            currencySymbol = "¥"
            selectedCategory = expenseCategories.firstOrNull().orEmpty()
            selectedSubCategory = ""
            selectedAssetId = 0
            selectedLedgerId = if (activeLedgerId > 0L) {
                activeLedgerId
            } else {
                ledgers.firstOrNull { it.isDefault }?.id ?: LedgerManager.DEFAULT_LEDGER_ID
            }
            selectedDateTime = LocalDateTime.of(initialDate, LocalTime.now())
            excludeFromBudget = false
            markPendingReimburse = false
            amortizeMonths = 0
            selectedTags.clear()
        }
    }

    val categories = when (txType) {
        1 -> incomeCategories
        2 -> listOf("资产互转")
        else -> expenseCategories
    }
    LaunchedEffect(txType, categories) {
        if (categories.isNotEmpty() && selectedCategory !in categories) {
            selectedCategory = categories.first()
            selectedSubCategory = ""
        }
    }
    val subCategories = remember(selectedCategory, subCatEnabled) {
        if (subCatEnabled && selectedCategory.isNotBlank()) {
            CategoryManager.getSubCategories(context, selectedCategory)
        } else {
            emptyList()
        }
    }

    TallyBottomSheet(
        show = show,
        title = if (editingTx != null) "编辑账单" else "记一笔",
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = 4.dp),
        ) {
            TallySegmentedTabs(
                tabs = listOf("支出", "收入", "转账"),
                selectedIndex = txType.coerceIn(0, 2),
                onSelect = { txType = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(12.dp))

            // 金额与币种
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TallyTagChip(
                        text = currencySymbol,
                        selected = true,
                        onClick = { showCurrencyPicker = true },
                    )
                    Spacer(Modifier.width(10.dp))
                    TextField(
                        state = amountState,
                        label = "输入金额",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }

            // 分类选择
            SmallTitle(text = "分类")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        TallyTagChip(
                            text = cat,
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                selectedSubCategory = ""
                            },
                        )
                    }
                }
                if (subCategories.isNotEmpty()) {
                    HorizontalDivider()
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TallyTagChip(
                            text = "不选二级",
                            selected = selectedSubCategory.isBlank(),
                            onClick = { selectedSubCategory = "" },
                        )
                        subCategories.forEach { sub ->
                            TallyTagChip(
                                text = sub,
                                selected = selectedSubCategory == sub,
                                onClick = { selectedSubCategory = sub },
                            )
                        }
                    }
                }
            }

            // 日期时间
            SmallTitle(text = "时间")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                val epochMillis = selectedDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val today = LocalDate.now()
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TallyTagChip(
                        text = "今天",
                        selected = selectedDateTime.toLocalDate() == today,
                        onClick = { selectedDateTime = LocalDateTime.of(today, selectedDateTime.toLocalTime()) },
                    )
                    TallyTagChip(
                        text = "昨天",
                        selected = selectedDateTime.toLocalDate() == today.minusDays(1),
                        onClick = { selectedDateTime = LocalDateTime.of(today.minusDays(1), selectedDateTime.toLocalTime()) },
                    )
                    TallyTagChip(
                        text = "前天",
                        selected = selectedDateTime.toLocalDate() == today.minusDays(2),
                        onClick = { selectedDateTime = LocalDateTime.of(today.minusDays(2), selectedDateTime.toLocalTime()) },
                    )
                    TallyTagChip(
                        text = formatDateTime(epochMillis),
                        selected = true,
                        leadingIcon = TallyIcons.Date,
                        onClick = { showDatePicker = true },
                    )
                }
            }

            // 资产与账本
            SmallTitle(text = "账户与账本")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TallyTagChip(
                        text = "不关联资产",
                        selected = selectedAssetId == 0,
                        onClick = { selectedAssetId = 0 },
                    )
                    assets.forEach { asset ->
                        TallyTagChip(
                            text = asset.name ?: "账户",
                            selected = selectedAssetId == asset.id,
                            onClick = { selectedAssetId = asset.id },
                        )
                    }
                }
                if (multiLedgerEnabled && ledgers.size > 1) {
                    HorizontalDivider()
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ledgers.filter { !it.isArchived && it.isNormalMode() }.forEach { ledger ->
                            TallyTagChip(
                                text = ledger.name,
                                selected = selectedLedgerId == ledger.id,
                                leadingIcon = TallyIcons.Book,
                                onClick = { selectedLedgerId = ledger.id },
                            )
                        }
                    }
                }
            }

            // 备注与标签
            SmallTitle(text = "备注与标签")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    TextField(
                        state = remarkState,
                        label = "添加备注（支持 #标签）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (recentTags.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            recentTags.take(10).forEach { tag ->
                                val isSelected = tag in selectedTags
                                TallyTagChip(
                                    text = "#$tag",
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) selectedTags.remove(tag) else selectedTags.add(tag)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 高级选项折叠
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                SwitchPreference(
                    title = "更多选项",
                    summary = "不计预算、报销标记、按月摊销",
                    checked = showMoreOptions,
                    onCheckedChange = { showMoreOptions = it },
                )
                AnimatedVisibility(visible = showMoreOptions) {
                    Column {
                        HorizontalDivider()
                        SwitchPreference(
                            title = "不计入预算",
                            checked = excludeFromBudget,
                            onCheckedChange = { excludeFromBudget = it },
                        )
                        if (txType == 0) {
                            HorizontalDivider()
                            SwitchPreference(
                                title = "标记为待报销",
                                checked = markPendingReimburse,
                                onCheckedChange = { markPendingReimburse = it },
                            )
                            HorizontalDivider()
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "大额按月摊销",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AMORTIZE_OPTIONS.forEach { m ->
                                        TallyTagChip(
                                            text = if (m == 0) "不摊销" else "${m}期",
                                            selected = amortizeMonths == m,
                                            onClick = { amortizeMonths = m },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 操作栏
            Button(
                onClick = {
                    val amount = amountState.text.toString().trim().toDoubleOrNull()
                    if (amount == null || !amount.isFinite() || amount <= 0.0) {
                        errorText = "请输入大于 0 的有效金额"
                        return@Button
                    }
                    errorText = null
                    val millis = selectedDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val remarkText = remarkState.text.toString().trim()
                    val noteTs = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(millis))
                    val noteText = if (remarkText.isNotEmpty()) "$noteTs $remarkText" else noteTs
                    val mergedTags = TagManager.mergeTagsWithRemark(selectedTags, remarkText)
                    if (mergedTags.isNotEmpty()) {
                        TagManager.recordUsedTags(context, mergedTags)
                    }

                    val tx = Transaction(
                        millis,
                        txType,
                        selectedCategory.ifBlank { if (txType == 1) "其他收入" else "其他" },
                        amount,
                        noteText,
                        remarkText,
                    )
                    tx.assetId = selectedAssetId
                    tx.subCategory = selectedSubCategory
                    tx.currencySymbol = currencySymbol.ifBlank { "¥" }
                    tx.excludeFromBudget = excludeFromBudget
                    tx.ledgerId = selectedLedgerId
                    tx.tags = TagManager.encodeTags(mergedTags)
                    tx.amortizeMonths = if (txType == 0) amortizeMonths else 0
                    tx.reimburseStatus = when {
                        txType != 0 -> Transaction.REIMBURSE_NONE
                        editingTx != null && editingTx.reimburseStatus == Transaction.REIMBURSE_DONE -> Transaction.REIMBURSE_DONE
                        markPendingReimburse -> Transaction.REIMBURSE_PENDING
                        else -> Transaction.REIMBURSE_NONE
                    }
                    if (editingTx != null) {
                        tx.id = editingTx.id
                        tx.reimbursedAmount = editingTx.reimbursedAmount
                        tx.reimburseTime = editingTx.reimburseTime
                        tx.reimburseAssetId = editingTx.reimburseAssetId
                        tx.isSettled = editingTx.isSettled
                        tx.recurringRuleId = editingTx.recurringRuleId
                        tx.scheduledExecuteTime = editingTx.scheduledExecuteTime
                        tx.photoPath = editingTx.photoPath
                        tx.targetObject = editingTx.targetObject
                        viewModel.updateTransactionWithAssetSync(editingTx, tx)
                        onMessage("已更新账单")
                    } else {
                        viewModel.addTransactionWithAssetSync(tx)
                        onMessage("已保存账单")
                    }
                    onDismiss()
                },
                colors = primaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                Text(
                    text = if (editingTx != null) "保存修改" else "保存账单",
                    style = MiuixTheme.textStyles.button,
                )
            }

            if (editingTx != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = "撤回账单",
                        onClick = { showRevokeConfirm = true },
                        colors = ButtonDefaults.textButtonColors(),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "删除",
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(
                            color = MiuixTheme.colorScheme.errorContainer,
                            textColor = MiuixTheme.colorScheme.error,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // 币种选择弹窗
    TallyDialog(
        show = showCurrencyPicker,
        title = "选择币种",
        onDismissRequest = { showCurrencyPicker = false },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CurrencyUtils.CURRENCY_SYMBOLS.forEachIndexed { idx, sym ->
                    val label = CurrencyUtils.CURRENCY_DISPLAY.getOrElse(idx) { sym }
                    TallyTagChip(
                        text = label,
                        selected = currencySymbol == sym,
                        onClick = {
                            currencySymbol = sym
                            showCurrencyPicker = false
                        },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            TextButton(
                text = "关闭",
                onClick = { showCurrencyPicker = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // 日期时间滚轮弹窗（Miuix NumberPicker）
    DateTimeWheelDialog(
        show = showDatePicker,
        initial = selectedDateTime,
        onDismiss = { showDatePicker = false },
        onConfirm = {
            selectedDateTime = it
            showDatePicker = false
        },
    )

    TallyConfirmDialog(
        show = showDeleteConfirm,
        title = "删除账单",
        summary = "确认删除这笔账单吗？删除后无法恢复。",
        confirmText = "删除",
        destructive = true,
        onDismiss = { showDeleteConfirm = false },
        onConfirm = {
            editingTx?.let {
                viewModel.deleteTransaction(it)
                scope.launch { onMessage("已删除账单") }
                onDismiss()
            }
        },
    )

    TallyConfirmDialog(
        show = showRevokeConfirm,
        title = "撤回账单",
        summary = "删除该账单并自动回退对应资产账户余额？",
        confirmText = "撤回",
        destructive = true,
        onDismiss = { showRevokeConfirm = false },
        onConfirm = {
            editingTx?.let {
                viewModel.revokeTransaction(it, it.assetId)
                onMessage("已撤回账单并恢复资产")
                onDismiss()
            }
        },
    )
}

@Composable
private fun DateTimeWheelDialog(
    show: Boolean,
    initial: LocalDateTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalDateTime) -> Unit,
) {
    var year by remember { mutableIntStateOf(initial.year) }
    var month by remember { mutableIntStateOf(initial.monthValue) }
    var day by remember { mutableIntStateOf(initial.dayOfMonth) }
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }

    LaunchedEffect(show, initial) {
        if (show) {
            year = initial.year
            month = initial.monthValue
            day = initial.dayOfMonth
            hour = initial.hour
            minute = initial.minute
        }
    }

    val maxDay = remember(year, month) { YearMonth.of(year, month).lengthOfMonth() }
    val clampedDay = day.coerceIn(1, maxDay)

    TallyDialog(
        show = show,
        title = "选择日期与时间",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberPicker(
                    value = year,
                    onValueChange = { year = it },
                    range = 2015..2035,
                    label = { "${it}年" },
                    modifier = Modifier.weight(1.2f),
                )
                NumberPicker(
                    value = month,
                    onValueChange = { month = it },
                    range = 1..12,
                    label = { "${it}月" },
                    modifier = Modifier.weight(0.9f),
                )
                NumberPicker(
                    value = clampedDay,
                    onValueChange = { day = it },
                    range = 1..maxDay,
                    label = { "${it}日" },
                    modifier = Modifier.weight(0.9f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberPicker(
                    value = hour,
                    onValueChange = { hour = it },
                    range = 0..23,
                    label = { String.format(Locale.CHINA, "%02d时", it) },
                    modifier = Modifier.weight(1f),
                )
                NumberPicker(
                    value = minute,
                    onValueChange = { minute = it },
                    range = 0..59,
                    label = { String.format(Locale.CHINA, "%02d分", it) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TextButton(
                    text = "取消",
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "确定",
                    onClick = {
                        onConfirm(LocalDateTime.of(year, month, clampedDay, hour, minute))
                    },
                    colors = primaryTextButtonColors(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

internal fun trimDouble(value: Double): String {
    return if (value % 1.0 == 0.0) {
        String.format(Locale.US, "%.0f", value)
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}
