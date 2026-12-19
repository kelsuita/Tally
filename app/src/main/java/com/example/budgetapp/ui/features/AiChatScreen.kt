package com.example.budgetapp.ui.features

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ai.AiAccountingClient
import com.example.budgetapp.ai.AiChatHistoryManager
import com.example.budgetapp.ai.AiConfig
import com.example.budgetapp.ai.LocalLedgerContextBuilder
import com.example.budgetapp.ai.TransactionDraft
import com.example.budgetapp.ui.components.SecondaryTopBarIcon
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallySecondaryRawScaffold
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.viewmodel.FinanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private data class ChatEntry(
    val isMine: Boolean,
    val text: String,
    val drafts: List<TransactionDraft> = emptyList(),
    val confirmedDraftIndexes: Set<Int> = emptySet(),
)

/**
 * AI 智能记账与账单问答对话页（支持解析草稿一键确认入账）。
 */
@Composable
fun AiChatScreen(
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val inputState = rememberTextFieldState()

    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    var mode by remember { mutableIntStateOf(0) } // 0=智能记账, 1=账单问答
    var isSending by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf<ChatEntry>().apply {
            val saved = AiChatHistoryManager.loadMessages(context)
            saved.forEach { add(ChatEntry(isMine = it.isMine, text = it.content.orEmpty())) }
        }
    }

    fun persistHistory() {
        if (!AiChatHistoryManager.isSaveHistoryEnabled(context)) return
        val items = messages.map { AiChatHistoryManager.HistoryItem(it.isMine, it.text) }
        AiChatHistoryManager.saveMessagesAsync(context, items)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun sendText(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || isSending) return
        val config = AiConfig.load(context)
        if (!config.isEnabledAndReady) {
            notify("请先在 AI 设置中填写 API 地址、密钥和模型")
            onOpenAiSettings()
            return
        }
        inputState.edit { replace(0, length, "") }
        messages.add(ChatEntry(isMine = true, text = text))
        persistHistory()

        scope.launch {
            isSending = true
            val client = AiAccountingClient().apply { setConfig(config) }
            if (mode == 0 && !LocalLedgerContextBuilder.isQueryIntent(text)) {
                val result = withContext(Dispatchers.IO) {
                    runCatching { client.parseText(context, text) }
                }
                result.onSuccess { drafts ->
                    if (drafts.isNullOrEmpty()) {
                        messages.add(ChatEntry(isMine = false, text = "未识别出明确账单，请补充金额与事项。"))
                    } else {
                        messages.add(
                            ChatEntry(
                                isMine = false,
                                text = "已识别出 ${drafts.size} 笔账单，请确认是否入账：",
                                drafts = drafts,
                            ),
                        )
                    }
                }.onFailure { err ->
                    messages.add(ChatEntry(isMine = false, text = "识别失败：${err.message}"))
                }
            } else {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val ctx = LocalLedgerContextBuilder.buildContextForQuestion(context, text)
                        client.answerLedgerQuestion(context, text, ctx, emptyList())
                    }
                }
                result.onSuccess { reply ->
                    messages.add(ChatEntry(isMine = false, text = reply.orEmpty()))
                }.onFailure { err ->
                    messages.add(ChatEntry(isMine = false, text = "回答失败：${err.message}"))
                }
            }
            isSending = false
            persistHistory()
        }
    }

    TallySecondaryRawScaffold(
        title = "AI 记账助手",
        subtitle = if (isSending) "思考中..." else "",
        onBack = onBack,
        scrollBehavior = scrollBehavior,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(
                icon = TallyIcons.Delete,
                contentDescription = "清空对话",
                onClick = { showClearConfirm = true },
            )
            SecondaryTopBarIcon(
                icon = TallyIcons.Tune,
                contentDescription = "AI 设置",
                onClick = onOpenAiSettings,
            )
        },
        bottomContent = {
            TallySegmentedTabs(
                tabs = listOf("智能记账", "账单问答"),
                selectedIndex = mode,
                onSelect = { mode = it },
                floatingOverBackdrop = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LocalPageBackground.current)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (messages.isEmpty() && AiConfig.isShowPresetQuestionsEnabled(context)) {
                    FlowRow(
                        modifier = Modifier.padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("午饭花了32元", "打车去高铁站48", "本月餐饮花了多少？").forEach { preset ->
                            TallyTagChip(
                                text = preset,
                                selected = false,
                                onClick = { sendText(preset) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextField(
                        state = inputState,
                        label = if (mode == 0) "例如：咖啡28元、发工资8000" else "问问你的账本数据",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { sendText(inputState.text.toString()) },
                        enabled = !isSending,
                        colors = primaryButtonColors(),
                    ) {
                        Text(if (isSending) "..." else "发送", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        },
    ) { innerPadding, backdropMod ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(backdropMod)
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                overscrollEffect = null,
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 12.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    items = messages,
                    key = { idx, _ -> "msg_$idx" },
                ) { msgIdx, entry ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (entry.isMine) Alignment.End else Alignment.Start,
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (entry.isMine) MiuixTheme.colorScheme.primary
                                    else MiuixTheme.colorScheme.surfaceContainer,
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = entry.text,
                                style = MiuixTheme.textStyles.body2,
                                color = if (entry.isMine) MiuixTheme.colorScheme.onPrimary
                                else MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        if (entry.drafts.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            entry.drafts.forEachIndexed { draftIdx, draft ->
                                val confirmed = draftIdx in entry.confirmedDraftIndexes
                                Card(
                                    modifier = Modifier.widthIn(max = 310.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = draft.category ?: "未分类",
                                                style = MiuixTheme.textStyles.headline2,
                                            )
                                            if (!draft.note.isNullOrBlank()) {
                                                Text(
                                                    text = draft.note,
                                                    style = MiuixTheme.textStyles.footnote1,
                                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                )
                                            }
                                            Text(
                                                text = formatMoney(draft.amount, draft.currencySymbol ?: "¥"),
                                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (draft.type == 1) FinanceColors.income else FinanceColors.expense,
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        TallyTagChip(
                                            text = if (confirmed) "已入账" else "确认入账",
                                            selected = !confirmed,
                                            accentColor = if (confirmed) FinanceColors.income else MiuixTheme.colorScheme.primary,
                                            onClick = if (confirmed) null else {
                                                {
                                                    viewModel.addTransactionWithAssetSync(draft.toTransaction())
                                                    messages[msgIdx] = entry.copy(
                                                        confirmedDraftIndexes = entry.confirmedDraftIndexes + draftIdx,
                                                    )
                                                    notify("已入账：${draft.category}")
                                                }
                                            },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
                item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
            }
            TallyConfirmDialog(
                show = showClearConfirm,
                title = "清空对话记录",
                summary = "确定要清空全部 AI 记账与账单问答历史记录吗？已确认入账的账单不会被删除。",
                confirmText = "清空",
                destructive = true,
                onDismiss = { showClearConfirm = false },
                onConfirm = {
                    AiChatHistoryManager.clearHistory(context)
                    messages.clear()
                    notify("已清空对话记录")
                },
            )
        }
    }
}
