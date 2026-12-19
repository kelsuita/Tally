package com.kelsuita.tally.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kelsuita.tally.aa.AaQuickRecordHelper
import com.kelsuita.tally.aa.AaSplitCalculator
import com.kelsuita.tally.aa.AaSyncConfig
import com.kelsuita.tally.database.LedgerEntity
import com.kelsuita.tally.database.LedgerMemberEntity
import com.kelsuita.tally.database.SplitExpenseEntity
import com.kelsuita.tally.ui.components.SecondaryTopBarIcon
import com.kelsuita.tally.ui.components.TallyBottomSheet
import com.kelsuita.tally.ui.components.TallyConfirmDialog
import com.kelsuita.tally.ui.components.TallyDialog
import com.kelsuita.tally.ui.components.TallyDialogActionButton
import com.kelsuita.tally.ui.components.TallyDialogActionRow
import com.kelsuita.tally.ui.components.TallyOverlayCard
import com.kelsuita.tally.ui.components.TallyOverlayTextField
import com.kelsuita.tally.ui.components.TallySecondaryScaffold
import com.kelsuita.tally.ui.components.TallyTagChip
import com.kelsuita.tally.ui.icons.TallyIcons
import com.kelsuita.tally.ui.theme.FinanceColors
import com.kelsuita.tally.ui.theme.primaryButtonColors
import com.kelsuita.tally.ui.theme.primaryTextButtonColors
import com.kelsuita.tally.util.CategoryManager
import com.kelsuita.tally.util.LedgerManager
import com.kelsuita.tally.viewmodel.FinanceViewModel
import java.util.UUID
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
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
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 多账本与 AA 账本管理页面。
 */
@Composable
fun LedgerManagerScreen(
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    onOpenAaLedger: (Long) -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    val allLedgers by viewModel.allLedgers.observeAsStateLocal(emptyList())
    val activeLedgerId by viewModel.activeLedgerId.observeAsStateLocal(LedgerManager.DEFAULT_LEDGER_ID)
    var multiEnabled by remember { mutableStateOf(LedgerManager.isMultiLedgerEnabled(context)) }

    val normalLedgers = remember(allLedgers) { allLedgers.filter { it.isNormalMode() && !it.isArchived } }
    val aaLedgers = remember(allLedgers) { allLedgers.filter { it.isAaMode() && !it.isArchived } }

    var showCreateNormal by remember { mutableStateOf(false) }
    var showCreateAa by remember { mutableStateOf(false) }
    var deletingLedger by remember { mutableStateOf<LedgerEntity?>(null) }
    var lastDeletingLedgerName by remember { mutableStateOf("") }
    if (deletingLedger != null) lastDeletingLedgerName = deletingLedger?.name.orEmpty()

    val nameState = rememberTextFieldState()
    val descState = rememberTextFieldState()
    val ownerState = rememberTextFieldState()
    val serverUrlState = rememberTextFieldState(AaSyncConfig.getServerUrl(context))
    val passcodeState = rememberTextFieldState(AaSyncConfig.getCreatePasscode(context))

    TallySecondaryScaffold(
        title = "多账本与 AA",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        overlays = {
            // 新建普通账本
            TallyDialog(
                show = showCreateNormal,
                title = "新建账本",
                onDismissRequest = { showCreateNormal = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TallyOverlayTextField(
                        state = nameState,
                        label = "账本名称（最多 4 字）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    TallyOverlayTextField(
                        state = descState,
                        label = "备注（选填）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    TallyDialogActionRow {
                        TallyDialogActionButton(
                            text = "取消",
                            onClick = { showCreateNormal = false },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        TallyDialogActionButton(
                            text = "创建",
                            onClick = {
                                val name = nameState.text.toString().trim()
                                if (name.isEmpty()) {
                                    notify("请输入账本名称")
                                    return@TallyDialogActionButton
                                }
                                if (name.length > LedgerManager.MAX_NAME_LENGTH) {
                                    notify("账本名称最多 ${LedgerManager.MAX_NAME_LENGTH} 个字")
                                    return@TallyDialogActionButton
                                }
                                viewModel.createLedger(name, descState.text.toString().trim(), LedgerEntity.TYPE_NORMAL, true) { _ ->
                                    notify("已创建账本「$name」")
                                }
                                showCreateNormal = false
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 新建 AA 账本
            TallyDialog(
                show = showCreateAa,
                title = "新建 AA 账本",
                onDismissRequest = { showCreateAa = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TallyOverlayTextField(
                        state = nameState,
                        label = "账本名称（如 毕业旅行）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    TallyOverlayTextField(
                        state = ownerState,
                        label = "你的昵称",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    TallyDialogActionRow {
                        TallyDialogActionButton(
                            text = "取消",
                            onClick = { showCreateAa = false },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        TallyDialogActionButton(
                            text = "创建",
                            onClick = {
                                val name = nameState.text.toString().trim()
                                if (name.isEmpty()) {
                                    notify("请输入 AA 账本名称")
                                    return@TallyDialogActionButton
                                }
                                val nick = ownerState.text.toString().trim().ifEmpty { "我" }
                                viewModel.createAaLedger(name, descState.text.toString().trim(), nick) { id ->
                                    scope.launch {
                                        if (id > 0L) onOpenAaLedger(id)
                                    }
                                }
                                showCreateAa = false
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            TallyConfirmDialog(
                show = deletingLedger != null,
                title = "删除账本",
                summary = "删除「$lastDeletingLedgerName」后，其下账单将迁移至默认账本。",
                confirmText = "删除",
                destructive = true,
                onDismiss = { deletingLedger = null },
                onConfirm = {
                    deletingLedger?.let { l ->
                        viewModel.deleteLedger(l.id, true) { msg ->
                            notify(msg ?: "已删除账本")
                        }
                    }
                },
            )
        },
    ) { _ ->
        TallyOverlayCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
            cornerRadius = AppCardRadius,
        ) {
            SwitchPreference(
                title = "启用多账本模式",
                modifier = Modifier.preferenceFlashTarget("启用多账本模式"),
                summary = "开启后可在记账主页顶部切换个人/旅行/工作等独立账本",
                checked = multiEnabled,
                onCheckedChange = {
                    multiEnabled = it
                    LedgerManager.setMultiLedgerEnabled(context, it)
                },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallTitle(text = "普通账本", modifier = Modifier.weight(1f))
            TallyTagChip(
                text = "新建",
                selected = true,
                leadingIcon = TallyIcons.Add,
                onClick = {
                    nameState.edit { replace(0, length, "") }
                    descState.edit { replace(0, length, "") }
                    showCreateNormal = true
                },
            )
        }
        TallyOverlayCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            normalLedgers.forEachIndexed { idx, ledger ->
                val titleColor by animateColorAsState(
                    targetValue = if (activeLedgerId == ledger.id) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    },
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                    label = "LedgerActiveTitle",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.selectLedger(ledger.id)
                            notify("已切换至「${ledger.name}」")
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = ledger.name,
                                style = MiuixTheme.textStyles.headline2,
                                color = titleColor,
                            )
                            if (ledger.isDefault) {
                                Spacer(Modifier.width(6.dp))
                                TallyTagChip(text = "默认", selected = true)
                            }
                        }
                        if (ledger.description.isNotBlank()) {
                            Text(
                                text = ledger.description,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    if (!ledger.isDefault) {
                        TallyTagChip(
                            text = "设默认",
                            selected = false,
                            onClick = {
                                viewModel.setDefaultLedger(ledger.id)
                                notify("已设为默认账本")
                            },
                        )
                        IconButton(onClick = { deletingLedger = ledger }) {
                            Icon(
                                imageVector = TallyIcons.Delete,
                                contentDescription = "删除",
                                tint = MiuixTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (idx < normalLedgers.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallTitle(text = "AA 分账账本", modifier = Modifier.weight(1f))
            TallyTagChip(
                text = "新建 AA",
                selected = true,
                leadingIcon = TallyIcons.Add,
                onClick = {
                    nameState.edit { replace(0, length, "") }
                    descState.edit { replace(0, length, "") }
                    ownerState.edit { replace(0, length, "我") }
                    showCreateAa = true
                },
            )
        }
        TallyOverlayCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .preferenceFlashTarget("AA 分账账本"),
            cornerRadius = AppCardRadius,
        ) {
            if (aaLedgers.isEmpty()) {
                Text(
                    text = "暂无 AA 账本，点击右上角新建即可开始多人均摊记账与自动结算。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                aaLedgers.forEachIndexed { idx, ledger ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenAaLedger(ledger.id) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ledger.name,
                                style = MiuixTheme.textStyles.headline2,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            if (ledger.description.isNotBlank()) {
                                Text(
                                    text = ledger.description,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        Icon(
                            imageVector = TallyIcons.Forward,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (idx < aaLedgers.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        CardSection(title = "AA 同步服务配置（可选）") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .preferenceFlashTarget("AA 同步服务配置"),
                cornerRadius = AppCardRadius,
            ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TallyOverlayTextField(
                    state = serverUrlState,
                    label = "同步服务地址（https://...）",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                TallyOverlayTextField(
                    state = passcodeState,
                    label = "创建房间口令（可选）",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        AaSyncConfig.setServerUrl(context, serverUrlState.text.toString().trim())
                        AaSyncConfig.setCreatePasscode(context, passcodeState.text.toString().trim())
                        notify("已保存 AA 同步配置")
                    },
                    colors = primaryButtonColors(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("保存同步配置", style = MiuixTheme.textStyles.button)
                }
            }
        }
        }
    }
}

/**
 * AA 账本详情页面：成员管理 + 结算建议 + 均摊记账。
 */
@Composable
fun AaLedgerScreen(
    ledgerId: Long,
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    val ledgerLive = remember(ledgerId) { viewModel.getLedgerByIdLive(ledgerId) }
    val membersLive = remember(ledgerId) { viewModel.getAaActiveMembers(ledgerId) }
    val allMembersLive = remember(ledgerId) { viewModel.getAaAllMembers(ledgerId) }
    val expensesLive = remember(ledgerId) { viewModel.getAaActiveExpenses(ledgerId) }
    val ledger by ledgerLive.observeAsStateLocal(null)
    val members by membersLive.observeAsStateLocal(emptyList())
    val allMembers by allMembersLive.observeAsStateLocal(emptyList())
    val expenses by expensesLive.observeAsStateLocal(emptyList())

    LaunchedEffect(ledgerId) {
        viewModel.ensureDefaultAaOwnerIfEmpty(ledgerId)
    }

    val settlement = remember(allMembers, expenses) {
        AaSplitCalculator.calculateSettlement(allMembers.ifEmpty { members }, expenses)
    }
    val memberMap = remember(allMembers, members) {
        (allMembers.ifEmpty { members }).associateBy { it.memberId }
    }

    var showAddMember by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    var deletingExpense by remember { mutableStateOf<SplitExpenseEntity?>(null) }
    val memberNameState = rememberTextFieldState()
    val titleState = rememberTextFieldState()
    val amountState = rememberTextFieldState()
    var payerIndex by remember { mutableIntStateOf(0) }
    val expenseCats = remember { CategoryManager.getExpenseCategories(context) }
    var selectedCategory by remember { mutableStateOf(expenseCats.firstOrNull().orEmpty().ifBlank { "餐饮" }) }
    var takeoverEnabled by remember(ledgerId) {
        mutableStateOf(AaQuickRecordHelper.isTakeoverEnabledFor(context, ledgerId))
    }

    TallySecondaryScaffold(
        title = ledger?.name ?: "AA 账本",
        subtitle = "${members.size} 位成员 · ${expenses.size} 笔消费",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        overlays = {
            TallyDialog(
                show = showAddMember,
                title = "添加成员",
                onDismissRequest = { showAddMember = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TallyOverlayTextField(
                        state = memberNameState,
                        label = "成员昵称",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    TallyDialogActionRow {
                        TallyDialogActionButton(
                            text = "取消",
                            onClick = { showAddMember = false },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        TallyDialogActionButton(
                            text = "添加",
                            onClick = {
                                val name = memberNameState.text.toString().trim()
                                if (name.isEmpty()) return@TallyDialogActionButton
                                viewModel.addAaMember(ledgerId, name) { notify("已添加成员「$name」") }
                                showAddMember = false
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            TallyBottomSheet(
                show = showAddExpense,
                title = "记一笔 AA（全员均摊）",
                onDismissRequest = { showAddExpense = false },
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
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TallyOverlayTextField(
                                state = titleState,
                                label = "消费标题（如 晚饭火锅）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TallyOverlayTextField(
                                state = amountState,
                                label = "总金额（元）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (members.isNotEmpty()) {
                            HorizontalDivider()
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "付款人",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Spacer(Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val safePayer = payerIndex.coerceIn(0, members.lastIndex)
                                    members.forEachIndexed { idx, m ->
                                        TallyTagChip(
                                            text = m.nickname,
                                            selected = safePayer == idx,
                                            onClick = { payerIndex = idx },
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        FlowRow(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            expenseCats.take(8).forEach { cat ->
                                TallyTagChip(
                                    text = cat,
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val cents = AaSplitCalculator.parseYuanToCents(amountState.text.toString().trim())
                            if (cents == null || cents <= 0L) {
                                notify("请输入有效的消费金额")
                                return@Button
                            }
                            if (members.isEmpty()) {
                                notify("请先添加成员")
                                return@Button
                            }
                            val payer = members[payerIndex.coerceIn(0, members.lastIndex)]
                            val shares = AaSplitCalculator.splitEqual(cents, members.map { it.memberId })
                            val now = System.currentTimeMillis()
                            val expense = SplitExpenseEntity(
                                ledgerId,
                                cents,
                                titleState.text.toString().trim().ifEmpty { selectedCategory },
                                selectedCategory,
                                "",
                                payer.memberId,
                                SplitExpenseEntity.MODE_EQUAL,
                                AaSplitCalculator.serializeShares(shares),
                                now,
                            )
                            viewModel.upsertAaExpense(expense)
                            notify("已记录 AA 消费")
                            showAddExpense = false
                        },
                        colors = primaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                    ) {
                        Text("保存", style = MiuixTheme.textStyles.button)
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }

            TallyConfirmDialog(
                show = deletingExpense != null,
                title = "删除 AA 记录",
                summary = "确认删除这笔 AA 消费吗？",
                confirmText = "删除",
                destructive = true,
                onDismiss = { deletingExpense = null },
                onConfirm = {
                    deletingExpense?.let {
                        viewModel.softDeleteAaExpense(it.expenseId)
                        notify("已删除 AA 记录")
                    }
                },
            )
        },
        actions = {
            SecondaryTopBarIcon(
                icon = TallyIcons.Add,
                contentDescription = "记一笔 AA",
                onClick = {
                    titleState.edit { replace(0, length, "") }
                    amountState.edit { replace(0, length, "") }
                    payerIndex = 0
                    showAddExpense = true
                },
            )
        },
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallTitle(text = "成员", modifier = Modifier.weight(1f))
            TallyTagChip(
                text = "添加成员",
                selected = true,
                leadingIcon = TallyIcons.Add,
                onClick = {
                    memberNameState.edit { replace(0, length, "") }
                    showAddMember = true
                },
            )
        }
        TallyOverlayCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            FlowRow(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                members.forEach { member ->
                    val isMe = ledger?.myMemberId == member.memberId
                    TallyTagChip(
                        text = member.nickname + if (isMe) "（我）" else "",
                        selected = isMe,
                        onClick = {
                            viewModel.setAaMyMemberId(ledgerId, member.memberId)
                            notify("已将「${member.nickname}」设为我")
                        },
                    )
                }
            }
        }

        SmallTitle(text = "结算方案")
        TallyOverlayCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "总消费 ¥${AaSplitCalculator.formatCents(settlement.totalExpenseCents)}",
                    style = MiuixTheme.textStyles.headline2,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                settlement.memberBalances.forEach { mb ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(mb.nickname, style = MiuixTheme.textStyles.body2)
                        val color = when {
                            mb.netBalanceCents > 0 -> FinanceColors.income
                            mb.netBalanceCents < 0 -> FinanceColors.expense
                            else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                        }
                        Text(
                            text = (if (mb.netBalanceCents > 0) "+¥" else if (mb.netBalanceCents < 0) "-¥" else "¥") +
                                AaSplitCalculator.formatCents(kotlin.math.abs(mb.netBalanceCents)),
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                            color = color,
                        )
                    }
                }
                if (settlement.transfers.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    settlement.transfers.forEach { t ->
                        Text(
                            text = "${t.fromName} → ${t.toName}：¥${AaSplitCalculator.formatCents(t.amountCents)}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }

        if (ledger?.isArchived != true) {
            SmallTitle(text = "自动记账接管")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                SwitchPreference(
                    title = "接管自动/静默记账",
                    summary = if (takeoverEnabled) {
                        "已开启：小爱/自动记账捕获支出时将弹出确认窗并预选本 AA 账本（自己买单·全员均摊）"
                    } else {
                        "开启后，自动记账捕获的支出将优先弹出确认窗记入本 AA 账本"
                    },
                    checked = takeoverEnabled,
                    onCheckedChange = { checked ->
                        takeoverEnabled = checked
                        AaQuickRecordHelper.setTakeoverLedgerId(context, if (checked) ledgerId else 0L)
                        notify(
                            if (checked) "已开启本 AA 账本接管自动记账"
                            else "已关闭 AA 接管，自动记账恢复默认账本"
                        )
                    },
                )
            }
        }

        SmallTitle(text = "AA 消费明细")
        TallyOverlayCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            if (expenses.isEmpty()) {
                Text(
                    text = "暂无消费记录，点击右上角「+」记一笔 AA。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                expenses.forEachIndexed { idx, exp ->
                    val payerName = memberMap[exp.payerId]?.nickname ?: "未知"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exp.title.ifBlank { exp.category },
                                style = MiuixTheme.textStyles.headline2,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "$payerName 付款 · ${AaSplitCalculator.splitModeLabel(exp.splitMode)}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Text(
                            text = "¥${AaSplitCalculator.formatCents(exp.totalAmount)}",
                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                            color = FinanceColors.expense,
                        )
                        IconButton(onClick = { deletingExpense = exp }) {
                            Icon(
                                imageVector = TallyIcons.Delete,
                                contentDescription = "删除",
                                tint = MiuixTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (idx < expenses.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> LiveData<T>.observeAsStateLocal(initial: T): State<T> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember(this) { mutableStateOf(value ?: initial) }
    DisposableEffect(this, lifecycleOwner) {
        val observer = Observer<T> { next -> if (next != null) state.value = next }
        observe(lifecycleOwner, observer)
        onDispose { removeObserver(observer) }
    }
    return state
}
