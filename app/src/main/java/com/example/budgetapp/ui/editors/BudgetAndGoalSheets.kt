package com.example.budgetapp.ui.editors

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.Goal
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyDialog
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.viewmodel.FinanceViewModel
import java.time.YearMonth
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

/**
 * 预算设置抽屉（读写与 MonthlyBudget.kt 完全一致的 app_prefs 规范键）。
 */
@Composable
fun BudgetSettingSheet(
    show: Boolean,
    month: YearMonth,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    val monthAmountState = rememberTextFieldState()

    var enabled by remember { mutableStateOf(false) }
    var detailed by remember { mutableStateOf(false) }
    val categories = remember(show) { CategoryManager.getExpenseCategories(context) }
    val categoryAmounts = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(show, month) {
        if (!show) return@LaunchedEffect
        enabled = prefs.getBoolean("is_budget_enabled", false)
        detailed = prefs.getBoolean("is_detailed_budget_enabled", false)
        val currentMonthBudget = prefs.getFloat(
            "budget_${month.year}_${month.monthValue}",
            prefs.getFloat("monthly_budget", 0f),
        )
        monthAmountState.edit {
            replace(0, length, if (currentMonthBudget > 0f) trimDouble(currentMonthBudget.toDouble()) else "")
        }
        categoryAmounts.clear()
        categories.forEach { cat ->
            val v = prefs.getFloat("budget_cat_$cat", 0f)
            if (v > 0f) categoryAmounts[cat] = trimDouble(v.toDouble())
        }
    }

    TallyBottomSheet(
        show = show,
        title = "${month.year}年${month.monthValue}月预算",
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
                SwitchPreference(
                    title = "启用预算提醒",
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                )
                HorizontalDivider()
                SwitchPreference(
                    title = "按分类设置预算",
                    summary = "开启后月度总预算由各分类预算汇总得出",
                    checked = detailed,
                    enabled = enabled,
                    onCheckedChange = { detailed = it },
                )
            }

            if (enabled && !detailed) {
                SmallTitle(text = "本月总预算")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TextField(
                            state = monthAmountState,
                            label = "输入月度预算金额",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (enabled && detailed) {
                SmallTitle(text = "分类预算")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { cat ->
                            val state = rememberTextFieldState(categoryAmounts[cat].orEmpty())
                            LaunchedEffect(show, cat) {
                                val raw = categoryAmounts[cat].orEmpty()
                                state.edit { replace(0, length, raw) }
                            }
                            LaunchedEffect(state.text) {
                                categoryAmounts[cat] = state.text.toString()
                            }
                            TextField(
                                state = state,
                                label = cat,
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val editor = prefs.edit()
                        .putBoolean("is_budget_enabled", enabled)
                        .putBoolean("is_detailed_budget_enabled", detailed)
                    if (!detailed) {
                        val valFloat = monthAmountState.text.toString().trim().toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
                        editor.putFloat("budget_${month.year}_${month.monthValue}", valFloat)
                        editor.putFloat("monthly_budget", valFloat)
                    } else {
                        categories.forEach { cat ->
                            val v = categoryAmounts[cat]?.trim()?.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
                            editor.putFloat("budget_cat_$cat", v)
                        }
                    }
                    editor.apply()
                    onSaved()
                    onMessage("预算设置已保存")
                    onDismiss()
                },
                colors = primaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                Text("保存预算", style = MiuixTheme.textStyles.button)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * 储蓄目标新增/编辑抽屉。
 */
@Composable
fun GoalEditorSheet(
    show: Boolean,
    editingGoal: Goal?,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val nameState = rememberTextFieldState()
    val targetState = rememberTextFieldState()
    val savedState = rememberTextFieldState()
    val depositState = rememberTextFieldState()

    var isPriority by remember { mutableStateOf(false) }
    var isFinished by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(show, editingGoal?.id) {
        if (!show) return@LaunchedEffect
        errorText = null
        depositState.edit { replace(0, length, "") }
        if (editingGoal != null) {
            nameState.edit { replace(0, length, editingGoal.name.orEmpty()) }
            targetState.edit { replace(0, length, trimDouble(editingGoal.targetAmount)) }
            savedState.edit { replace(0, length, trimDouble(editingGoal.savedAmount)) }
            isPriority = editingGoal.isPriority
            isFinished = editingGoal.isFinished
        } else {
            nameState.edit { replace(0, length, "") }
            targetState.edit { replace(0, length, "") }
            savedState.edit { replace(0, length, "0") }
            isPriority = false
            isFinished = false
        }
    }

    TallyBottomSheet(
        show = show,
        title = if (editingGoal != null) "编辑储蓄目标" else "新建储蓄目标",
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
                        label = "目标名称",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = targetState,
                        label = "目标金额",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = savedState,
                        label = "当前已存金额",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (editingGoal != null) {
                        TextField(
                            state = depositState,
                            label = "快速追加存入/取出（负数取出）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                HorizontalDivider()
                SwitchPreference(
                    title = "设为优先目标",
                    checked = isPriority,
                    onCheckedChange = { isPriority = it },
                )
                if (editingGoal != null) {
                    HorizontalDivider()
                    SwitchPreference(
                        title = "标记已完成",
                        checked = isFinished,
                        onCheckedChange = { isFinished = it },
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
                        errorText = "请输入目标名称"
                        return@Button
                    }
                    val target = targetState.text.toString().trim().toDoubleOrNull()
                    if (target == null || !target.isFinite() || target <= 0.0) {
                        errorText = "请输入大于 0 的目标金额"
                        return@Button
                    }
                    val baseSaved = savedState.text.toString().trim().toDoubleOrNull() ?: 0.0
                    val delta = depositState.text.toString().trim().toDoubleOrNull() ?: 0.0
                    val finalSaved = (baseSaved + delta).coerceAtLeast(0.0)
                    errorText = null

                    if (editingGoal != null) {
                        editingGoal.name = name
                        editingGoal.targetAmount = target
                        editingGoal.savedAmount = finalSaved
                        editingGoal.isFinished = isFinished || finalSaved >= target
                        if (editingGoal.isFinished && editingGoal.finishedDate <= 0L) {
                            editingGoal.finishedDate = System.currentTimeMillis()
                        }
                        viewModel.updateGoal(editingGoal)
                        if (isPriority && !editingGoal.isPriority) {
                            viewModel.setPriorityGoal(editingGoal)
                        }
                        onMessage("已更新储蓄目标")
                    } else {
                        val goal = Goal(name, target, finalSaved, isPriority, System.currentTimeMillis())
                        viewModel.insertGoal(goal)
                        onMessage("已创建储蓄目标")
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
            if (editingGoal != null) {
                Spacer(Modifier.height(10.dp))
                TextButton(
                    text = "删除目标",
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
        title = "删除储蓄目标",
        summary = "确认删除「${editingGoal?.name.orEmpty()}」吗？",
        confirmText = "删除",
        destructive = true,
        onDismiss = { showDeleteConfirm = false },
        onConfirm = {
            editingGoal?.let {
                viewModel.deleteGoal(it)
                onMessage("已删除储蓄目标")
                onDismiss()
            }
        },
    )
}

/**
 * 快速核销报销弹窗。
 */
@Composable
fun QuickReimburseDialog(
    show: Boolean,
    tx: Transaction?,
    assets: List<AssetAccount>,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val amountState = rememberTextFieldState()
    var assetIndex by remember { mutableIntStateOf(0) }
    val assetOptions = remember(assets) {
        buildList {
            add("不关联入账账户")
            addAll(assets.map { it.name ?: "账户" })
        }
    }

    LaunchedEffect(show, tx?.id) {
        if (!show || tx == null) return@LaunchedEffect
        amountState.edit { replace(0, length, trimDouble(tx.remainingReimbursableAmount)) }
        assetIndex = 0
    }

    TallyDialog(
        show = show,
        title = "核销报销",
        summary = tx?.let { "待报销剩余 ${formatMoney(it.remainingReimbursableAmount, it.currencySymbol ?: "¥")}" },
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(
                state = amountState,
                label = "本次报销到账金额",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            OverlayDropdownPreference(
                title = "入账账户",
                items = assetOptions,
                selectedIndex = assetIndex.coerceIn(0, assetOptions.lastIndex),
                onSelectedIndexChange = { assetIndex = it },
            )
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
                    text = "确认核销",
                    onClick = {
                        val currentTx = tx ?: return@TextButton
                        val delta = amountState.text.toString().trim().toDoubleOrNull() ?: 0.0
                        if (delta <= 0.0) {
                            onMessage("请输入有效报销金额")
                            return@TextButton
                        }
                        val targetAssetId = if (assetIndex > 0) {
                            assets.getOrNull(assetIndex - 1)?.id ?: 0
                        } else {
                            0
                        }
                        viewModel.applyReimbursement(
                            currentTx.id,
                            delta,
                            targetAssetId,
                            System.currentTimeMillis(),
                        ) { ok ->
                            onMessage(if (ok) "报销核销成功" else "报销核销失败")
                        }
                        onDismiss()
                    },
                    colors = primaryTextButtonColors(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
