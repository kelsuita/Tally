package com.example.budgetapp.ui.settings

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.components.SecondaryTopBarIcon
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyDialog
import com.example.budgetapp.ui.components.TallyDialogActionButton
import com.example.budgetapp.ui.components.TallyDialogActionRow
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.CategoryManager
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 分类预设管理页（支出/收入分类增删排序 + 二级分类管理 + 显示开关）。
 */
@Composable
fun CategorySettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    var tabIndex by remember { mutableIntStateOf(0) } // 0=支出, 1=收入
    var subCatEnabled by remember { mutableStateOf(CategoryManager.isSubCategoryEnabled(context)) }
    var detailedEnabled by remember { mutableStateOf(CategoryManager.isDetailedCategoryEnabled(context)) }
    var hideCustom by remember { mutableStateOf(CategoryManager.isCustomCategoryHidden(context)) }
    var presetEnabled by remember { mutableStateOf(CategoryManager.isPresetCategoryEnabled(context)) }

    val expenseList = remember { mutableStateListOf<String>().apply { addAll(CategoryManager.getExpenseCategories(context)) } }
    val incomeList = remember { mutableStateListOf<String>().apply { addAll(CategoryManager.getIncomeCategories(context)) } }
    val activeList = if (tabIndex == 0) expenseList else incomeList

    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var lastPendingDelete by remember { mutableStateOf("") }
    LaunchedEffect(pendingDelete) {
        if (pendingDelete != null) lastPendingDelete = pendingDelete.orEmpty()
    }
    var editingSubParent by remember { mutableStateOf<String?>(null) }
    var lastEditingSubParent by remember { mutableStateOf("") }
    LaunchedEffect(editingSubParent) {
        if (editingSubParent != null) lastEditingSubParent = editingSubParent.orEmpty()
    }
    var subRevision by remember { mutableIntStateOf(0) }
    val newCatState = rememberTextFieldState()
    val newSubState = rememberTextFieldState()
    val subList = remember { mutableStateListOf<String>() }

    fun reloadCategories() {
        expenseList.clear()
        expenseList.addAll(CategoryManager.getExpenseCategories(context))
        incomeList.clear()
        incomeList.addAll(CategoryManager.getIncomeCategories(context))
    }

    fun persistActive() {
        if (tabIndex == 0) {
            CategoryManager.saveExpenseCategories(context, expenseList.toList())
        } else {
            CategoryManager.saveIncomeCategories(context, incomeList.toList())
        }
    }

    TallySecondaryScaffold(
        title = "分类预设管理",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(
                icon = TallyIcons.Add,
                contentDescription = "新增分类",
                onClick = {
                    newCatState.edit { replace(0, length, "") }
                    showAddDialog = true
                },
            )
        },
        overlays = {
            // 新增分类弹窗
            TallyDialog(
                show = showAddDialog,
                title = if (tabIndex == 0) "新增支出分类" else "新增收入分类",
                onDismissRequest = { showAddDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TallyOverlayTextField(
                        state = newCatState,
                        label = "分类名称",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    TallyDialogActionRow {
                        TallyDialogActionButton(
                            text = "取消",
                            onClick = { showAddDialog = false },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        TallyDialogActionButton(
                            text = "添加",
                            onClick = {
                                val name = newCatState.text.toString().trim()
                                if (name.isEmpty()) {
                                    notify("请输入分类名称")
                                    return@TallyDialogActionButton
                                }
                                if (name.contains(',')) {
                                    notify("分类名称不能包含英文逗号")
                                    return@TallyDialogActionButton
                                }
                                if (name in activeList) {
                                    notify("该分类已存在")
                                    return@TallyDialogActionButton
                                }
                                activeList.add(name)
                                persistActive()
                                showAddDialog = false
                                notify("已添加「$name」")
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 删除确认弹窗
            TallyConfirmDialog(
                show = pendingDelete != null,
                title = "删除分类",
                summary = "确认从预设列表中删除「$lastPendingDelete」吗？已有历史账单不受影响。",
                confirmText = "删除",
                destructive = true,
                onDismiss = { pendingDelete = null },
                onConfirm = {
                    val name = pendingDelete ?: return@TallyConfirmDialog
                    if (activeList.size <= 1) {
                        notify("至少保留一个分类")
                        return@TallyConfirmDialog
                    }
                    activeList.remove(name)
                    persistActive()
                    notify("已删除「$name」")
                },
            )

            // 二级分类管理抽屉
            TallyBottomSheet(
                show = editingSubParent != null,
                title = "$lastEditingSubParent · 二级分类",
                onDismissRequest = { editingSubParent = null },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(innerPadding)
                ) {
                    TallyOverlayCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TallyOverlayTextField(
                                state = newSubState,
                                label = "输入二级分类名称",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            TallyTagChip(
                                text = "添加",
                                selected = true,
                                leadingIcon = TallyIcons.Add,
                                onClick = {
                                    val parent = editingSubParent ?: return@TallyTagChip
                                    val name = newSubState.text.toString().trim()
                                    if (name.isEmpty()) {
                                        notify("请输入二级分类名称")
                                        return@TallyTagChip
                                    }
                                    if (name.contains(',')) {
                                        notify("名称不能包含英文逗号")
                                        return@TallyTagChip
                                    }
                                    if (name in subList) {
                                        notify("该二级分类已存在")
                                        return@TallyTagChip
                                    }
                                    subList.add(name)
                                    CategoryManager.saveSubCategories(context, parent, subList.toList())
                                    subRevision++
                                    newSubState.edit { replace(0, length, "") }
                                },
                            )
                        }
                    }
                    if (subList.isNotEmpty()) {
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
                                subList.toList().forEach { sub ->
                                    TallyTagChip(
                                        text = sub,
                                        selected = true,
                                        trailingIcon = TallyIcons.Close,
                                        onClick = {
                                            val parent = editingSubParent ?: return@TallyTagChip
                                            subList.remove(sub)
                                            CategoryManager.saveSubCategories(context, parent, subList.toList())
                                            subRevision++
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }
        },
    ) { _ ->
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            TallySegmentedTabs(
                tabs = listOf("支出分类", "收入分类"),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))

        CardSection(title = "分类选项") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .preferenceFlashTarget("分类预设管理"),
                cornerRadius = AppCardRadius,
            ) {
                SwitchPreference(
                    title = "启用二级分类",
                    summary = "开启后点击分类可展开管理子分类",
                    checked = subCatEnabled,
                    onCheckedChange = {
                        subCatEnabled = it
                        CategoryManager.setSubCategoryEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "详细分类显示",
                    checked = detailedEnabled,
                    onCheckedChange = {
                        detailedEnabled = it
                        CategoryManager.setDetailedCategoryEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "预设分类开关",
                    summary = "开启系统内置推荐分类体系",
                    checked = presetEnabled,
                    onCheckedChange = {
                        presetEnabled = it
                        CategoryManager.setPresetCategoryEnabled(context, it)
                        reloadCategories()
                    },
                )
                SwitchPreference(
                    title = "隐藏自定义分类入口",
                    checked = hideCustom,
                    onCheckedChange = {
                        hideCustom = it
                        CategoryManager.setCustomCategoryHidden(context, it)
                        reloadCategories()
                    },
                )
            }
        }

        val subCounts = remember(activeList.toList(), subRevision, subCatEnabled) {
            if (!subCatEnabled) emptyMap()
            else activeList.associateWith { CategoryManager.getSubCategories(context, it).size }
        }
        SmallTitle(text = "当前分类（${activeList.size} 项）")
        TallyOverlayCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
            cornerRadius = AppCardRadius,
        ) {
            activeList.forEachIndexed { idx, category ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (subCatEnabled) {
                                Modifier.clickable {
                                    editingSubParent = category
                                    subList.clear()
                                    subList.addAll(CategoryManager.getSubCategories(context, category))
                                    newSubState.edit { replace(0, length, "") }
                                }
                            } else {
                                Modifier
                            },
                        )
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category,
                            style = MiuixTheme.textStyles.headline2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        if (subCatEnabled) {
                            val subCount = subCounts[category] ?: 0
                            Text(
                                text = if (subCount > 0) "${subCount} 个二级分类 · 点击管理" else "点击添加二级分类",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    if (idx > 0) {
                        IconButton(
                            onClick = {
                                val prev = activeList[idx - 1]
                                activeList[idx - 1] = category
                                activeList[idx] = prev
                                persistActive()
                            },
                        ) {
                            Text("↑", style = MiuixTheme.textStyles.body1)
                        }
                    }
                    if (idx < activeList.lastIndex) {
                        IconButton(
                            onClick = {
                                val next = activeList[idx + 1]
                                activeList[idx + 1] = category
                                activeList[idx] = next
                                persistActive()
                            },
                        ) {
                            Text("↓", style = MiuixTheme.textStyles.body1)
                        }
                    }
                    IconButton(onClick = { pendingDelete = category }) {
                        Icon(
                            imageVector = TallyIcons.Delete,
                            contentDescription = "删除分类",
                            tint = MiuixTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (idx < activeList.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}
