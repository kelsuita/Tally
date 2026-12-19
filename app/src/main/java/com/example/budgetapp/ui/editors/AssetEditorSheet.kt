package com.example.budgetapp.ui.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.BigItem
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.util.AssetCategoryManager
import com.example.budgetapp.viewmodel.FinanceViewModel
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val ASSET_TYPES = listOf("资产", "负债", "借出", "理财", "分期")
private val BIG_ITEM_STATUSES = listOf("服役中", "已退役", "已转卖")

/**
 * 资产账户新增/编辑抽屉。
 */
@Composable
fun AssetEditorSheet(
    show: Boolean,
    editingAsset: AssetAccount?,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val nameState = rememberTextFieldState()
    val amountState = rememberTextFieldState()
    val noteState = rememberTextFieldState()
    val creditLimitState = rememberTextFieldState()
    val billingDayState = rememberTextFieldState()
    val repaymentDayState = rememberTextFieldState()
    val interestRateState = rememberTextFieldState()
    val totalInstState = rememberTextFieldState()
    val instAmountState = rememberTextFieldState()

    var assetType by remember { mutableIntStateOf(0) }
    var includeInTotal by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf("") }
    var isFixedTerm by remember { mutableStateOf(false) }
    var isCompound by remember { mutableStateOf(false) }
    var repayType by remember { mutableIntStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val assetCatEnabled = remember(show) { AssetCategoryManager.isEnabled(context) }
    val assetCategories = remember(show) { AssetCategoryManager.getCategories(context) }

    LaunchedEffect(show, editingAsset?.id) {
        if (!show) return@LaunchedEffect
        errorText = null
        if (editingAsset != null) {
            assetType = editingAsset.type.coerceIn(0, 4)
            nameState.edit { replace(0, length, editingAsset.name.orEmpty()) }
            amountState.edit { replace(0, length, trimDouble(editingAsset.amount)) }
            noteState.edit { replace(0, length, editingAsset.noteText.orEmpty()) }
            includeInTotal = editingAsset.isIncludedInTotal
            selectedCategory = editingAsset.assetCategory.orEmpty()
            creditLimitState.edit { replace(0, length, if (editingAsset.creditLimit > 0) trimDouble(editingAsset.creditLimit) else "") }
            billingDayState.edit { replace(0, length, if (editingAsset.billingDay > 0) editingAsset.billingDay.toString() else "") }
            repaymentDayState.edit { replace(0, length, if (editingAsset.repaymentDayValue > 0) editingAsset.repaymentDayValue.toString() else "") }
            repayType = editingAsset.repaymentDayType.coerceIn(0, 1)
            interestRateState.edit { replace(0, length, if (editingAsset.interestRate > 0) trimDouble(editingAsset.interestRate) else "") }
            isFixedTerm = editingAsset.isFixedTerm
            isCompound = editingAsset.isCompoundInterest
            totalInstState.edit { replace(0, length, if (editingAsset.totalInstallments > 0) editingAsset.totalInstallments.toString() else "") }
            instAmountState.edit { replace(0, length, if (editingAsset.installmentAmount > 0) trimDouble(editingAsset.installmentAmount) else "") }
        } else {
            assetType = 0
            nameState.edit { replace(0, length, "") }
            amountState.edit { replace(0, length, "") }
            noteState.edit { replace(0, length, "") }
            includeInTotal = true
            selectedCategory = ""
            creditLimitState.edit { replace(0, length, "") }
            billingDayState.edit { replace(0, length, "") }
            repaymentDayState.edit { replace(0, length, "") }
            repayType = 0
            interestRateState.edit { replace(0, length, "") }
            isFixedTerm = false
            isCompound = false
            totalInstState.edit { replace(0, length, "") }
            instAmountState.edit { replace(0, length, "") }
        }
    }

    TallyBottomSheet(
        show = show,
        title = if (editingAsset != null) "编辑账户" else "新增账户",
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = 4.dp),
        ) {
            SmallTitle(text = "基本信息")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                OverlayDropdownPreference(
                    title = "账户类型",
                    items = ASSET_TYPES,
                    selectedIndex = assetType,
                    onSelectedIndexChange = { assetType = it },
                )
                HorizontalDivider()
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextField(
                        state = nameState,
                        label = "账户名称",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = amountState,
                        label = if (assetType == 1) "当前待还余额" else "账户余额",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = noteState,
                        label = "备注（选填）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                HorizontalDivider()
                SwitchPreference(
                    title = "计入总资产",
                    checked = includeInTotal,
                    onCheckedChange = { includeInTotal = it },
                )
            }

            if (assetCatEnabled && assetCategories.isNotEmpty()) {
                SmallTitle(text = "账户分类")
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
                            text = "默认",
                            selected = selectedCategory.isBlank(),
                            onClick = { selectedCategory = "" },
                        )
                        assetCategories.forEach { cat ->
                            TallyTagChip(
                                text = cat,
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                            )
                        }
                    }
                }
            }

            if (assetType == 1) {
                SmallTitle(text = "信用账户设置（选填）")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextField(
                            state = creditLimitState,
                            label = "信用额度",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextField(
                            state = billingDayState,
                            label = "每月账单日（1-28）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextField(
                            state = repaymentDayState,
                            label = if (repayType == 0) "每月固定还款日（1-28）" else "账单日后N天还款",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HorizontalDivider()
                    OverlayDropdownPreference(
                        title = "还款日计算方式",
                        items = listOf("每月固定日期", "账单日后固定天数"),
                        selectedIndex = repayType,
                        onSelectedIndexChange = { repayType = it },
                    )
                }
            }

            if (assetType == 3) {
                SmallTitle(text = "理财计息（选填）")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TextField(
                            state = interestRateState,
                            label = "年利率 (%)",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HorizontalDivider()
                    SwitchPreference(
                        title = "定期理财",
                        checked = isFixedTerm,
                        onCheckedChange = { isFixedTerm = it },
                    )
                    HorizontalDivider()
                    SwitchPreference(
                        title = "复利计息",
                        checked = isCompound,
                        onCheckedChange = { isCompound = it },
                    )
                }
            }

            if (assetType == 4) {
                SmallTitle(text = "分期信息")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextField(
                            state = totalInstState,
                            label = "总期数",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextField(
                            state = instAmountState,
                            label = "每期金额",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Button(
                onClick = {
                    val name = nameState.text.toString().trim()
                    if (name.isEmpty()) {
                        errorText = "请输入账户名称"
                        return@Button
                    }
                    val amount = amountState.text.toString().trim().toDoubleOrNull() ?: 0.0
                    if (!amount.isFinite()) {
                        errorText = "余额格式无效"
                        return@Button
                    }
                    errorText = null
                    val target = editingAsset ?: AssetAccount(name, amount, assetType)
                    target.name = name
                    target.amount = amount
                    target.type = assetType
                    target.isIncludedInTotal = includeInTotal
                    target.assetCategory = selectedCategory
                    target.noteText = noteState.text.toString().trim()
                    target.updateTime = System.currentTimeMillis()
                    if (assetType == 1) {
                        target.creditLimit = creditLimitState.text.toString().trim().toDoubleOrNull() ?: 0.0
                        target.billingDay = billingDayState.text.toString().trim().toIntOrNull()?.coerceIn(0, 31) ?: 0
                        target.repaymentDayType = repayType
                        target.repaymentDayValue = repaymentDayState.text.toString().trim().toIntOrNull()?.coerceIn(0, 45) ?: 0
                    }
                    if (assetType == 3) {
                        target.interestRate = interestRateState.text.toString().trim().toDoubleOrNull() ?: 0.0
                        target.isFixedTerm = isFixedTerm
                        target.isCompoundInterest = isCompound
                    }
                    if (assetType == 4) {
                        target.totalInstallments = totalInstState.text.toString().trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
                        target.installmentAmount = instAmountState.text.toString().trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    }

                    if (editingAsset != null) {
                        viewModel.updateAsset(target)
                        onMessage("已更新账户")
                    } else {
                        viewModel.addAsset(target)
                        onMessage("已新增账户")
                    }
                    onDismiss()
                },
                colors = primaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                Text("保存", style = MiuixTheme.textStyles.button)
            }

            if (editingAsset != null) {
                Spacer(Modifier.height(10.dp))
                TextButton(
                    text = "删除账户",
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        textColor = MiuixTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    TallyConfirmDialog(
        show = showDeleteConfirm,
        title = "删除账户",
        summary = "确认删除「${editingAsset?.name.orEmpty()}」吗？",
        confirmText = "删除",
        destructive = true,
        onDismiss = { showDeleteConfirm = false },
        onConfirm = {
            editingAsset?.let {
                viewModel.deleteAsset(it)
                onMessage("已删除账户")
                onDismiss()
            }
        },
    )
}

/**
 * 资产互转抽屉。
 */
@Composable
fun AssetTransferSheet(
    show: Boolean,
    assets: List<AssetAccount>,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val amountState = rememberTextFieldState()
    val feeState = rememberTextFieldState()
    val noteState = rememberTextFieldState()
    var fromIndex by remember { mutableIntStateOf(0) }
    var toIndex by remember { mutableIntStateOf(if (assets.size > 1) 1 else 0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(show, assets.size) {
        if (!show) return@LaunchedEffect
        amountState.edit { replace(0, length, "") }
        feeState.edit { replace(0, length, "") }
        noteState.edit { replace(0, length, "") }
        fromIndex = 0
        toIndex = if (assets.size > 1) 1 else 0
        errorText = null
    }

    val names = remember(assets) { assets.map { it.name ?: "账户" } }

    TallyBottomSheet(
        show = show,
        title = "资产转账",
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = 4.dp),
        ) {
            if (assets.size < 2) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = "至少需要 2 个资产账户才能进行互转。",
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 12.dp),
                ) {
                    OverlayDropdownPreference(
                        title = "转出账户",
                        items = names,
                        selectedIndex = fromIndex.coerceIn(0, names.lastIndex),
                        onSelectedIndexChange = { fromIndex = it },
                    )
                    HorizontalDivider()
                    OverlayDropdownPreference(
                        title = "转入账户",
                        items = names,
                        selectedIndex = toIndex.coerceIn(0, names.lastIndex),
                        onSelectedIndexChange = { toIndex = it },
                    )
                    HorizontalDivider()
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextField(
                            state = amountState,
                            label = "转账金额",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextField(
                            state = feeState,
                            label = "手续费/优惠（选填）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextField(
                            state = noteState,
                            label = "备注（选填）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                Button(
                    onClick = {
                        val from = assets.getOrNull(fromIndex)
                        val to = assets.getOrNull(toIndex)
                        if (from == null || to == null || from.id == to.id) {
                            errorText = "请选择两个不同的账户"
                            return@Button
                        }
                        val amount = amountState.text.toString().trim().toDoubleOrNull()
                        if (amount == null || !amount.isFinite() || amount <= 0.0) {
                            errorText = "请输入大于 0 的转账金额"
                            return@Button
                        }
                        val discount = feeState.text.toString().trim().toDoubleOrNull() ?: 0.0
                        errorText = null
                        viewModel.transferAsset(from, to, amount, discount, noteState.text.toString().trim())
                        onMessage("已完成转账")
                        onDismiss()
                    },
                    colors = primaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                ) {
                    Text("确认转账", style = MiuixTheme.textStyles.button)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * 我的大件新增/编辑抽屉。
 */
@Composable
fun BigItemEditorSheet(
    show: Boolean,
    editingItem: BigItem?,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val nameState = rememberTextFieldState()
    val categoryState = rememberTextFieldState()
    val priceState = rememberTextFieldState()
    val monthsState = rememberTextFieldState()
    val resaleState = rememberTextFieldState()
    val noteState = rememberTextFieldState()

    var status by remember { mutableIntStateOf(BigItem.STATUS_ACTIVE) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(show, editingItem?.id) {
        if (!show) return@LaunchedEffect
        errorText = null
        if (editingItem != null) {
            nameState.edit { replace(0, length, editingItem.name.orEmpty()) }
            categoryState.edit { replace(0, length, editingItem.category.orEmpty()) }
            priceState.edit { replace(0, length, trimDouble(editingItem.purchasePrice)) }
            monthsState.edit { replace(0, length, if (editingItem.expectedMonths > 0) editingItem.expectedMonths.toString() else "36") }
            resaleState.edit { replace(0, length, if (editingItem.resalePrice > 0) trimDouble(editingItem.resalePrice) else "") }
            noteState.edit { replace(0, length, editingItem.note.orEmpty()) }
            status = editingItem.status.coerceIn(0, 2)
        } else {
            nameState.edit { replace(0, length, "") }
            categoryState.edit { replace(0, length, "数码") }
            priceState.edit { replace(0, length, "") }
            monthsState.edit { replace(0, length, "36") }
            resaleState.edit { replace(0, length, "") }
            noteState.edit { replace(0, length, "") }
            status = BigItem.STATUS_ACTIVE
        }
    }

    TallyBottomSheet(
        show = show,
        title = if (editingItem != null) "编辑大件" else "新增大件",
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = 4.dp),
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 12.dp),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextField(
                        state = nameState,
                        label = "物品名称",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = categoryState,
                        label = "分类（如 数码、家电）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = priceState,
                        label = "购入价格",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = monthsState,
                        label = "预期使用月数",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "当前状态",
                    items = BIG_ITEM_STATUSES,
                    selectedIndex = status,
                    onSelectedIndexChange = { status = it },
                )
                if (status == BigItem.STATUS_RESOLD) {
                    HorizontalDivider()
                    Column(modifier = Modifier.padding(12.dp)) {
                        TextField(
                            state = resaleState,
                            label = "转卖回血金额",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                HorizontalDivider()
                Column(modifier = Modifier.padding(12.dp)) {
                    TextField(
                        state = noteState,
                        label = "备注（选填）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            Button(
                onClick = {
                    val name = nameState.text.toString().trim()
                    if (name.isEmpty()) {
                        errorText = "请输入物品名称"
                        return@Button
                    }
                    val price = priceState.text.toString().trim().toDoubleOrNull()
                    if (price == null || !price.isFinite() || price <= 0.0) {
                        errorText = "请输入有效的购入价格"
                        return@Button
                    }
                    val months = monthsState.text.toString().trim().toIntOrNull()?.coerceAtLeast(1) ?: 36
                    errorText = null
                    val target = editingItem ?: BigItem(
                        name,
                        categoryState.text.toString().trim().ifEmpty { "其他" },
                        price,
                        System.currentTimeMillis(),
                        months,
                    )
                    target.name = name
                    target.category = categoryState.text.toString().trim().ifEmpty { "其他" }
                    target.purchasePrice = price
                    target.expectedMonths = months
                    target.status = status
                    target.resalePrice = if (status == BigItem.STATUS_RESOLD) {
                        resaleState.text.toString().trim().toDoubleOrNull() ?: 0.0
                    } else {
                        0.0
                    }
                    target.retireDate = if (status != BigItem.STATUS_ACTIVE && target.retireDate <= 0L) {
                        System.currentTimeMillis()
                    } else if (status == BigItem.STATUS_ACTIVE) {
                        0L
                    } else {
                        target.retireDate
                    }
                    target.note = noteState.text.toString().trim()

                    if (editingItem != null) {
                        viewModel.updateBigItem(target)
                        onMessage("已更新大件")
                    } else {
                        viewModel.insertBigItem(target)
                        onMessage("已新增大件")
                    }
                    onDismiss()
                },
                colors = primaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                Text("保存", style = MiuixTheme.textStyles.button)
            }
            if (editingItem != null) {
                Spacer(Modifier.height(10.dp))
                TextButton(
                    text = "删除大件",
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        textColor = MiuixTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    TallyConfirmDialog(
        show = showDeleteConfirm,
        title = "删除大件",
        summary = "确认删除「${editingItem?.name.orEmpty()}」吗？",
        confirmText = "删除",
        destructive = true,
        onDismiss = { showDeleteConfirm = false },
        onConfirm = {
            editingItem?.let {
                viewModel.deleteBigItem(it)
                onMessage("已删除大件")
                onDismiss()
            }
        },
    )
}
