package com.example.budgetapp.ui.editors

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.budgetapp.ui.components.TallyDialogActionButton
import com.example.budgetapp.ui.components.TallyDialogActionRow
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayDropdownPreference
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.util.MonthlyBudget
import com.example.budgetapp.viewmodel.FinanceViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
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
    initialPeriod: MonthlyBudget.Period = MonthlyBudget.Period.MONTH,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    val monthAmountState = rememberTextFieldState()
    val dailyAmountState = rememberTextFieldState()
    val weeklyAmountState = rememberTextFieldState()
    val yearlyAmountState = rememberTextFieldState()
    val scrollState = rememberScrollState()

    var periodIndex by remember { mutableIntStateOf(initialPeriod.ordinal) }
    var enabled by remember { mutableStateOf(false) }
    var detailed by remember { mutableStateOf(false) }
    var dailyEnabled by remember { mutableStateOf(false) }
    var weeklyEnabled by remember { mutableStateOf(false) }
    var yearlyEnabled by remember { mutableStateOf(false) }
    var showDateBg by remember { mutableStateOf(true) }
    var showRecordCard by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val categories = remember(show) { CategoryManager.getExpenseCategories(context) }
    val categoryStates = remember(categories) { categories.associateWith { TextFieldState() } }

    LaunchedEffect(show, month, categories, initialPeriod) {
        if (!show) {
            submitting = false
            return@LaunchedEffect
        }
        errorText = null
        submitting = false
        periodIndex = initialPeriod.ordinal.coerceIn(0, MonthlyBudget.Period.values().lastIndex)
        enabled = prefs.getBoolean(MonthlyBudget.KEY_ENABLED, false)
        detailed = prefs.getBoolean(MonthlyBudget.KEY_DETAILED_ENABLED, false)
        dailyEnabled = prefs.getBoolean(MonthlyBudget.KEY_DAILY_ENABLED, false)
        weeklyEnabled = prefs.getBoolean(MonthlyBudget.KEY_WEEKLY_ENABLED, false)
        yearlyEnabled = prefs.getBoolean(MonthlyBudget.KEY_YEARLY_ENABLED, false)
        showDateBg = prefs.getBoolean(MonthlyBudget.KEY_RECORD_DATE_BACKGROUND, true)
        showRecordCard = prefs.getBoolean(MonthlyBudget.KEY_RECORD_CARD, true)
        val currentMonthBudget = prefs.getFloat(
            "budget_${month.year}_${month.monthValue}",
            prefs.getFloat(MonthlyBudget.KEY_MONTHLY_BUDGET, 0f),
        )
        monthAmountState.edit {
            val text = if (currentMonthBudget.isFinite() && currentMonthBudget > 0f) {
                trimDouble(currentMonthBudget.toDouble())
            } else {
                ""
            }
            replace(0, length, text)
        }
        fun setAmountState(state: TextFieldState, key: String) {
            val value = prefs.getFloat(key, 0f)
            val text = if (value.isFinite() && value > 0f) trimDouble(value.toDouble()) else ""
            state.edit { replace(0, length, text) }
        }
        setAmountState(dailyAmountState, MonthlyBudget.KEY_DAILY_BUDGET)
        setAmountState(weeklyAmountState, MonthlyBudget.KEY_WEEKLY_BUDGET)
        setAmountState(yearlyAmountState, MonthlyBudget.KEY_YEARLY_BUDGET)
        categories.forEach { cat ->
            val v = prefs.getFloat("budget_cat_$cat", 0f)
            val txt = if (v.isFinite() && v > 0f) trimDouble(v.toDouble()) else ""
            categoryStates[cat]?.edit { replace(0, length, txt) }
        }
    }

    val period = MonthlyBudget.Period.fromOrdinal(periodIndex)
    val sheetTitle = if (period == MonthlyBudget.Period.MONTH) {
        "${month.year}年${month.monthValue}月预算"
    } else {
        "${period.todayLabel}预算设置"
    }

    TallyBottomSheet(
        show = show,
        title = sheetTitle,
        scrollOffset = { scrollState.value.toFloat() },
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(innerPadding)
        ) {
            TallySegmentedTabs(
                tabs = MonthlyBudget.Period.values().map { it.tabLabel },
                selectedIndex = periodIndex.coerceIn(0, MonthlyBudget.Period.values().lastIndex),
                onSelect = { periodIndex = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            )

            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                val selectedEnabled = when (period) {
                    MonthlyBudget.Period.DAY -> dailyEnabled
                    MonthlyBudget.Period.WEEK -> weeklyEnabled
                    MonthlyBudget.Period.MONTH -> enabled
                    MonthlyBudget.Period.YEAR -> yearlyEnabled
                }
                SwitchPreference(
                    title = "启用${period.tabLabel}预算",
                    summary = "在预算页显示${period.todayLabel}预算进度",
                    checked = selectedEnabled,
                    onCheckedChange = { checked ->
                        when (period) {
                            MonthlyBudget.Period.DAY -> dailyEnabled = checked
                            MonthlyBudget.Period.WEEK -> weeklyEnabled = checked
                            MonthlyBudget.Period.MONTH -> enabled = checked
                            MonthlyBudget.Period.YEAR -> yearlyEnabled = checked
                        }
                    },
                )
                if (period == MonthlyBudget.Period.MONTH) {
                    HorizontalDivider()
                    SwitchPreference(
                        title = "按分类设置预算",
                        summary = "开启后月度总预算由各分类预算汇总得出",
                        checked = detailed,
                        enabled = enabled,
                        onCheckedChange = { detailed = it },
                    )
                }
                HorizontalDivider()
                SwitchPreference(
                    title = "记账页显示预算卡片",
                    summary = "在记账页顶部显示预算进度",
                    checked = showRecordCard,
                    onCheckedChange = {
                        showRecordCard = it
                        prefs.edit().putBoolean(MonthlyBudget.KEY_RECORD_CARD, it).apply()
                    },
                )
                HorizontalDivider()
                SwitchPreference(
                    title = "日历预算底色",
                    summary = "在记账页日历中按每日预算比例着色",
                    checked = showDateBg,
                    onCheckedChange = {
                        showDateBg = it
                        prefs.edit().putBoolean(MonthlyBudget.KEY_RECORD_DATE_BACKGROUND, it).apply()
                    },
                )
            }

            if (period == MonthlyBudget.Period.DAY && dailyEnabled) {
                SmallTitle(text = "日预算金额")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TallyOverlayTextField(
                            state = dailyAmountState,
                            label = "输入日预算金额",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (period == MonthlyBudget.Period.WEEK && weeklyEnabled) {
                SmallTitle(text = "周预算金额")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TallyOverlayTextField(
                            state = weeklyAmountState,
                            label = "输入周预算金额",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (period == MonthlyBudget.Period.YEAR && yearlyEnabled) {
                SmallTitle(text = "年预算金额")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TallyOverlayTextField(
                            state = yearlyAmountState,
                            label = "输入年预算金额",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (period == MonthlyBudget.Period.MONTH && enabled && !detailed) {
                SmallTitle(text = "本月总预算")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TallyOverlayTextField(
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

            if (period == MonthlyBudget.Period.MONTH && enabled && detailed) {
                SmallTitle(text = "分类预算")
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { cat ->
                            key(cat) {
                                val state = categoryStates.getValue(cat)
                                TallyOverlayTextField(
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
                enabled = !submitting,
                onClick = {
                    if (!show || submitting) return@Button

                    fun parseAmount(raw: String, label: String): Float? {
                        val trimmed = raw.trim()
                        if (trimmed.isEmpty()) return 0f
                        val parsed = trimmed.toFloatOrNull()
                        if (parsed == null || !parsed.isFinite() || parsed < 0f) {
                            errorText = "${label}预算金额格式无效"
                            return null
                        }
                        return parsed
                    }

                    val editor = prefs.edit()
                        .putBoolean(MonthlyBudget.KEY_ENABLED, enabled)
                        .putBoolean(MonthlyBudget.KEY_DETAILED_ENABLED, detailed)
                        .putBoolean(MonthlyBudget.KEY_DAILY_ENABLED, dailyEnabled)
                        .putBoolean(MonthlyBudget.KEY_WEEKLY_ENABLED, weeklyEnabled)
                        .putBoolean(MonthlyBudget.KEY_YEARLY_ENABLED, yearlyEnabled)

                    if (enabled) {
                        if (!detailed) {
                            val valFloat = parseAmount(monthAmountState.text.toString(), "月度")
                                ?: return@Button
                            editor.putFloat("budget_${month.year}_${month.monthValue}", valFloat)
                            if (month == YearMonth.now() || !prefs.contains(MonthlyBudget.KEY_MONTHLY_BUDGET)) {
                                editor.putFloat(MonthlyBudget.KEY_MONTHLY_BUDGET, valFloat)
                            }
                        } else {
                            categories.forEach { cat ->
                                val v = parseAmount(
                                    categoryStates[cat]?.text?.toString().orEmpty(),
                                    "分类「$cat」",
                                ) ?: return@Button
                                editor.putFloat("budget_cat_$cat", v)
                            }
                        }
                    }

                    if (dailyEnabled) {
                        val valFloat = parseAmount(dailyAmountState.text.toString(), "日")
                            ?: return@Button
                        editor.putFloat(MonthlyBudget.KEY_DAILY_BUDGET, valFloat)
                    }
                    if (weeklyEnabled) {
                        val valFloat = parseAmount(weeklyAmountState.text.toString(), "周")
                            ?: return@Button
                        editor.putFloat(MonthlyBudget.KEY_WEEKLY_BUDGET, valFloat)
                    }
                    if (yearlyEnabled) {
                        val valFloat = parseAmount(yearlyAmountState.text.toString(), "年")
                            ?: return@Button
                        editor.putFloat(MonthlyBudget.KEY_YEARLY_BUDGET, valFloat)
                    }

                    val zone = ZoneId.systemDefault()
                    val today = LocalDate.now()
                    var earliestStart = Long.MAX_VALUE
                    if (enabled) {
                        val monthStart = month.atDay(1)
                            .atStartOfDay(zone)
                            .toInstant()
                            .toEpochMilli()
                        earliestStart = minOf(earliestStart, monthStart)
                    }
                    if (dailyEnabled) {
                        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
                        earliestStart = minOf(earliestStart, start)
                    }
                    if (weeklyEnabled) {
                        val start = MonthlyBudget.weekStart(today)
                            .atStartOfDay(zone).toInstant().toEpochMilli()
                        earliestStart = minOf(earliestStart, start)
                    }
                    if (yearlyEnabled) {
                        val start = today.withDayOfYear(1)
                            .atStartOfDay(zone).toInstant().toEpochMilli()
                        earliestStart = minOf(earliestStart, start)
                    }
                    if (earliestStart != Long.MAX_VALUE) {
                        val existingStart = prefs.getLong(MonthlyBudget.KEY_START_TIME, 0L)
                        if (existingStart == 0L || existingStart > earliestStart) {
                            editor.putLong(MonthlyBudget.KEY_START_TIME, earliestStart)
                        }
                    }
                    errorText = null
                    submitting = true
                    editor.apply()
                    com.example.budgetapp.widget.WidgetUtils.updateAllWidgets(context)
                    onSaved()
                    onMessage("预算设置已保存")
                    onDismiss()
                },
                colors = primaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Text("保存预算", style = MiuixTheme.textStyles.button)
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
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
    val scrollState = rememberScrollState()

    var depositMode by remember { mutableIntStateOf(0) } // 0=存入, 1=取出
    var isPriority by remember { mutableStateOf(false) }
    var isFinished by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(show) {
        if (!show) {
            showDeleteConfirm = false
            submitting = false
        }
    }

    LaunchedEffect(show, editingGoal?.id) {
        if (!show) return@LaunchedEffect
        errorText = null
        submitting = false
        depositMode = 0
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
        scrollOffset = { scrollState.value.toFloat() },
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(innerPadding)
        ) {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TallyOverlayTextField(
                        state = nameState,
                        label = "目标名称",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TallyOverlayTextField(
                        state = targetState,
                        label = "目标金额",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TallyOverlayTextField(
                        state = savedState,
                        label = "当前已存金额",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (editingGoal != null) {
                        TallySegmentedTabs(
                            tabs = listOf("追加存入", "取出金额"),
                            selectedIndex = depositMode,
                            onSelect = { depositMode = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TallyOverlayTextField(
                            state = depositState,
                            label = if (depositMode == 0) "本次存入金额（选填）" else "本次取出金额（选填）",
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
                enabled = !submitting,
                onClick = {
                    if (!show || submitting) return@Button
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
                    val rawSaved = savedState.text.toString().trim()
                    val baseSaved = if (rawSaved.isEmpty()) 0.0 else {
                        val v = rawSaved.toDoubleOrNull()
                        if (v == null || !v.isFinite() || v < 0.0) {
                            errorText = "已存金额格式无效"
                            return@Button
                        }
                        v
                    }
                    val rawDelta = depositState.text.toString().trim()
                    val delta = if (editingGoal == null || rawDelta.isEmpty()) 0.0 else {
                        val v = rawDelta.toDoubleOrNull()
                        if (v == null || !v.isFinite() || v < 0.0) {
                            errorText = "变动金额格式无效"
                            return@Button
                        }
                        if (depositMode == 0) v else -v
                    }
                    val combinedSaved = baseSaved + delta
                    if (!combinedSaved.isFinite()) {
                        errorText = "金额计算溢出，请检查输入"
                        return@Button
                    }
                    if (delta < 0.0 && combinedSaved < -0.005) {
                        errorText = "取出金额不能超过当前已存金额"
                        return@Button
                    }
                    val finalSaved = combinedSaved.coerceAtLeast(0.0)
                    errorText = null
                    submitting = true

                    val copy = Goal(
                        name,
                        target,
                        finalSaved,
                        isPriority,
                        editingGoal?.createdAt ?: System.currentTimeMillis(),
                    )
                    if (editingGoal != null) {
                        copy.id = editingGoal.id
                    }
                    val finished = if (editingGoal != null) isFinished else finalSaved >= target
                    copy.isFinished = finished
                    copy.finishedDate = if (finished) {
                        editingGoal?.finishedDate?.takeIf { it > 0L } ?: System.currentTimeMillis()
                    } else {
                        0L
                    }
                    viewModel.saveGoal(copy, isPriority)
                    onMessage(if (editingGoal != null) "已更新储蓄目标" else "已创建储蓄目标")
                    onDismiss()
                },
                colors = primaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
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
                )
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }

    TallyConfirmDialog(
        show = show && showDeleteConfirm,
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
    val eligibleAssets = remember(assets) { assets.filter { it.type in 0..3 } }
    var assetIndex by remember { mutableIntStateOf(0) }
    var submitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val assetOptions = remember(eligibleAssets) {
        buildList {
            add("不关联入账账户")
            addAll(eligibleAssets.map { it.name ?: "账户" })
        }
    }

    LaunchedEffect(show, tx?.id) {
        if (!show || tx == null) {
            submitting = false
            return@LaunchedEffect
        }
        errorText = null
        submitting = false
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
            TallyOverlayTextField(
                state = amountState,
                label = "本次报销到账金额",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            TallyOverlayDropdownPreference(
                title = "入账账户",
                items = assetOptions,
                selectedIndex = assetIndex.coerceIn(0, assetOptions.lastIndex),
                onSelectedIndexChange = { assetIndex = it },
            )
            if (errorText != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorText.orEmpty(),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            TallyDialogActionRow {
                TallyDialogActionButton(
                    text = "取消",
                    onClick = onDismiss,
                    role = GlassDialogButtonRole.Normal,
                    modifier = Modifier.weight(1f),
                )
                TallyDialogActionButton(
                    text = "确认核销",
                    enabled = !submitting,
                    onClick = {
                        if (!show || submitting) return@TallyDialogActionButton
                        val currentTx = tx ?: return@TallyDialogActionButton
                        val delta = amountState.text.toString().trim().toDoubleOrNull()
                        if (delta == null || !delta.isFinite() || delta <= 0.0) {
                            errorText = "请输入大于 0 的有效报销金额"
                            return@TallyDialogActionButton
                        }
                        if (delta > currentTx.remainingReimbursableAmount + 0.005) {
                            errorText = "金额不能超过待报销剩余（${trimDouble(currentTx.remainingReimbursableAmount)}）"
                            return@TallyDialogActionButton
                        }
                        errorText = null
                        submitting = true
                        val targetAssetId = if (assetIndex > 0) {
                            eligibleAssets.getOrNull(assetIndex - 1)?.id ?: 0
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
                    role = GlassDialogButtonRole.Primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
