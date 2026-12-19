package com.example.budgetapp.ui.features

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.budgetapp.database.AppDatabase
import com.example.budgetapp.ui.components.SecondaryTopBarIcon
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySecondaryRawScaffold
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.viewmodel.FinanceViewModel
import java.io.File
import java.util.Collections
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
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
    val id: Long,
    val isMine: Boolean,
    val text: String,
    val drafts: List<TransactionDraft> = emptyList(),
    val confirmedDraftIndexes: Set<Int> = emptySet(),
)

/** 进程级幂等集合：防止截图路由在旋转/重建/从设置返回时被重复识别与重复入账。 */
private val processedScreenshots: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

/**
 * AI 智能记账与账单问答对话页（支持解析草稿一键确认入账、截图兜底识别、转账草稿联动）。
 */
@Composable
fun AiChatScreen(
    viewModel: FinanceViewModel,
    screenshotPath: String? = null,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    showBackButton: Boolean = true,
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
    var nextId by remember { mutableLongStateOf(1L) }
    val messages = remember { mutableStateListOf<ChatEntry>() }
    val inFlightDraftKeys = remember { mutableSetOf<String>() }

    fun newEntry(
        isMine: Boolean,
        text: String,
        drafts: List<TransactionDraft> = emptyList(),
        confirmedDraftIndexes: Set<Int> = emptySet(),
    ): ChatEntry {
        val id = nextId++
        return ChatEntry(id = id, isMine = isMine, text = text, drafts = drafts, confirmedDraftIndexes = confirmedDraftIndexes)
    }

    fun persistHistory() {
        if (!AiChatHistoryManager.isSaveHistoryEnabled(context)) return
        val items = messages.map { AiChatHistoryManager.HistoryItem(it.isMine, it.text) }
        AiChatHistoryManager.saveMessagesAsync(context, items)
    }

    suspend fun commitDraft(draft: TransactionDraft): Boolean {
        if (draft.isTransfer) {
            if (draft.fromAssetId <= 0 || draft.toAssetId <= 0 || draft.fromAssetId == draft.toAssetId) {
                return false
            }
            val pair = withContext(Dispatchers.IO) {
                val dao = AppDatabase.getDatabase(context.applicationContext).assetAccountDao()
                dao.getAssetByIdSync(draft.fromAssetId) to dao.getAssetByIdSync(draft.toAssetId)
            }
            val from = pair.first
            val to = pair.second
            if (from == null || to == null) return false
            return suspendCancellableCoroutine { cont ->
                viewModel.transferAsset(from, to, draft.amount, draft.discount, draft.note.orEmpty()) { ok ->
                    if (cont.isActive) cont.resume(ok)
                }
            }
        }
        viewModel.addTransactionWithAssetSync(draft.toTransaction())
        return true
    }

    // 先加载历史，再处理一次性截图识别，避免并发覆盖旧对话，也避免旋转/返回设置重复触发
    LaunchedEffect(Unit) {
        val saved = withContext(Dispatchers.IO) {
            runCatching { AiChatHistoryManager.loadMessages(context) }.getOrDefault(emptyList())
        }
        if (saved.isNotEmpty() && messages.isEmpty()) {
            saved.forEach { messages.add(newEntry(isMine = it.isMine, text = it.content.orEmpty())) }
        }
        val path = screenshotPath?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val file = File(path)
        if (!file.exists()) return@LaunchedEffect
        val screenshotKey = "${file.absolutePath}|${file.length()}|${file.lastModified()}"
        if (!processedScreenshots.add(screenshotKey)) return@LaunchedEffect
        val config = AiConfig.load(context)
        if (!config.isEnabledAndReady) {
            notify("收到截图，但请先完善 AI 配置")
            onOpenAiSettings()
            return@LaunchedEffect
        }
        isSending = true
        messages.add(newEntry(isMine = true, text = "[截图识单] 正在分析截图..."))
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = file.readBytes()
                val mime = if (path.lowercase().endsWith(".png")) "image/png" else "image/jpeg"
                AiAccountingClient().apply { setConfig(config) }
                    .parseVisionImage(context, "请识别这张账单截图中的收支或转账信息", bytes, mime)
            }
        }
        isSending = false
        res.onSuccess { drafts ->
            if (drafts.isNullOrEmpty()) {
                messages.add(newEntry(isMine = false, text = "未从截图中识别出明确账单。"))
            } else if (AiConfig.isSilentAiRecordingEnabled(context)) {
                val confirmed = mutableSetOf<Int>()
                drafts.forEachIndexed { idx, d -> if (commitDraft(d)) confirmed.add(idx) }
                messages.add(
                    newEntry(
                        isMine = false,
                        text = "已静默入账 ${confirmed.size} / ${drafts.size} 笔账单。",
                        drafts = drafts,
                        confirmedDraftIndexes = confirmed,
                    ),
                )
            } else {
                messages.add(
                    newEntry(
                        isMine = false,
                        text = "已从截图识别出 ${drafts.size} 笔账单，请确认：",
                        drafts = drafts,
                    ),
                )
            }
        }.onFailure { err ->
            messages.add(newEntry(isMine = false, text = "截图识别失败：${err.message}"))
        }
        persistHistory()
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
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
        messages.add(newEntry(isMine = true, text = text))
        persistHistory()

        scope.launch {
            isSending = true
            val client = AiAccountingClient().apply { setConfig(config) }
            if (mode == 0) {
                val result = withContext(Dispatchers.IO) {
                    runCatching { client.parseText(context, text) }
                }
                result.onSuccess { drafts ->
                    if (drafts.isNullOrEmpty()) {
                        messages.add(newEntry(isMine = false, text = "未识别出明确账单，请补充金额与事项。"))
                    } else if (AiConfig.isSilentAiRecordingEnabled(context)) {
                        val confirmed = mutableSetOf<Int>()
                        drafts.forEachIndexed { idx, d -> if (commitDraft(d)) confirmed.add(idx) }
                        messages.add(
                            newEntry(
                                isMine = false,
                                text = "已静默入账 ${confirmed.size} / ${drafts.size} 笔账单：",
                                drafts = drafts,
                                confirmedDraftIndexes = confirmed,
                            ),
                        )
                    } else {
                        messages.add(
                            newEntry(
                                isMine = false,
                                text = "已识别出 ${drafts.size} 笔账单，请确认是否入账：",
                                drafts = drafts,
                            ),
                        )
                    }
                }.onFailure { err ->
                    messages.add(newEntry(isMine = false, text = "识别失败：${err.message}"))
                }
            } else {
                val historyPairs = messages.dropLast(1).takeLast(6).map {
                    arrayOf(if (it.isMine) "user" else "assistant", it.text)
                }
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val ctx = LocalLedgerContextBuilder.buildContextForQuestion(context, text)
                        client.answerLedgerQuestion(context, text, ctx, historyPairs)
                    }
                }
                result.onSuccess { reply ->
                    messages.add(newEntry(isMine = false, text = reply.orEmpty()))
                }.onFailure { err ->
                    messages.add(newEntry(isMine = false, text = "回答失败：${err.message}"))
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
        showBackButton = showBackButton,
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
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (messages.isEmpty() && AiConfig.isShowPresetQuestionsEnabled(context)) {
                    FlowRow(
                        modifier = Modifier.padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val presets = if (mode == 0) {
                            listOf("午饭花了32元", "打车去高铁站48")
                        } else {
                            listOf("本月餐饮花了多少？", "最近一周消费趋势如何？")
                        }
                        presets.forEach { preset ->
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
                    TallyOverlayTextField(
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
        overlays = {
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
        },
    ) { innerPadding, backdropMod ->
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
                key = { _, entry -> entry.id },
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
                            TallyOverlayCard(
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
                                            text = if (draft.isTransfer) "资产转账" else (draft.category ?: "未分类"),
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
                                                val draftKey = "${entry.id}_$draftIdx"
                                                scope.launch {
                                                    val cur = messages.getOrNull(msgIdx) ?: return@launch
                                                    if (draftIdx in cur.confirmedDraftIndexes) return@launch
                                                    if (!inFlightDraftKeys.add(draftKey)) return@launch
                                                    try {
                                                        val ok = commitDraft(draft)
                                                        if (ok) {
                                                            val freshIdx = messages.indexOfFirst { it.id == cur.id }
                                                            if (freshIdx >= 0) {
                                                                val latest = messages[freshIdx]
                                                                messages[freshIdx] = latest.copy(
                                                                    confirmedDraftIndexes = latest.confirmedDraftIndexes + draftIdx,
                                                                )
                                                            }
                                                            notify("已入账：${if (draft.isTransfer) "资产转账" else draft.category}")
                                                        } else {
                                                            notify("转账或入账失败，请在记账页手动处理")
                                                        }
                                                    } finally {
                                                        inFlightDraftKeys.remove(draftKey)
                                                    }
                                                }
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
    }
}
