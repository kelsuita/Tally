package com.example.budgetapp.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.budgetapp.a11y.A11yNodeSnapshot
import com.example.budgetapp.a11y.A11yRule
import com.example.budgetapp.a11y.A11yRuleRepository
import com.example.budgetapp.a11y.A11ySnapshotStore
import com.example.budgetapp.database.AppDatabase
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
import com.example.budgetapp.ui.components.formatDateTime
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.AiCategoryRuleManager
import com.example.budgetapp.util.AssetCategoryManager
import com.example.budgetapp.util.AutoTrackLogManager
import com.example.budgetapp.util.BatchInputParser
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.util.CategoryRule
import com.example.budgetapp.util.RuleValidator
import com.example.budgetapp.util.ScreenshotAutoSaveManager
import com.example.budgetapp.vector.BgeEmbedder
import com.example.budgetapp.vector.CategoryVectorStore
import com.example.budgetapp.vector.VectorConfig
import com.example.budgetapp.vector.VectorLearningPipeline
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
private fun rememberDataNotifier(): Pair<SnackbarHostState, (String) -> Unit> {
    val scope = rememberCoroutineScope()
    val host = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, host) {
        { msg -> scope.launch { host.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }
    return host to notify
}

/** 照片备注与备份设置页。 */
@Composable
fun PhotoBackupSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
    val (snackbarHostState, notify) = rememberDataNotifier()
    val screenshotManager = remember { ScreenshotAutoSaveManager(context) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("enable_photo_backup", false)) }
    var autoSaveScreenshot by remember { mutableStateOf(screenshotManager.isEnabled()) }
    var uriString by remember { mutableStateOf(prefs.getString("photo_backup_uri", "").orEmpty()) }
    val dirName = remember(uriString) {
        if (uriString.isBlank()) "" else {
            runCatching { DocumentFile.fromTreeUri(context, Uri.parse(uriString))?.name }.getOrNull()
                ?: Uri.parse(uriString).lastPathSegment.orEmpty()
        }
    }

    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        val str = uri.toString()
        uriString = str
        prefs.edit().putString("photo_backup_uri", str).apply()
        notify("存储目录已设置")
    }

    TallySecondaryScaffold(
        title = "照片备注与备份",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            SwitchPreference(
                title = "启用照片备注备份",
                summary = "记账添加照片时保存到指定文件夹",
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    prefs.edit().putBoolean("enable_photo_backup", it).apply()
                    notify(if (it) "已启用照片备份" else "已关闭照片备份")
                },
            )
            ArrowPreference(
                title = "选择存储目录",
                summary = if (dirName.isBlank()) "未设置（使用 SAF 授权文件夹）" else "当前：$dirName",
                onClick = { treeLauncher.launch(null) },
            )
            if (uriString.isNotBlank()) {
                ArrowPreference(
                    title = "清除已选目录",
                    summary = uriString,
                    onClick = {
                        uriString = ""
                        prefs.edit().remove("photo_backup_uri").apply()
                        notify("已清除存储目录")
                    },
                )
            }
        }
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            SwitchPreference(
                title = "截图自动保存为照片备注",
                modifier = Modifier.preferenceFlashTarget("截图自动保存为照片备注"),
                summary = if (enabled && uriString.isNotBlank()) "截图将保存到上述目录" else "需先启用照片备份并设置目录",
                checked = autoSaveScreenshot,
                enabled = enabled && uriString.isNotBlank(),
                onCheckedChange = {
                    autoSaveScreenshot = it
                    screenshotManager.setEnabled(it)
                    notify(if (it) "已开启截图自动保存" else "已关闭截图自动保存")
                },
            )
        }
    }
}

/** 资产分类设置页。 */
@Composable
fun AssetCategorySettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (snackbarHostState, notify) = rememberDataNotifier()
    var enabled by remember { mutableStateOf(AssetCategoryManager.isEnabled(context)) }
    val categories = remember { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(AssetCategoryManager.getCategories(context)) } }
    var showEditDialog by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableIntStateOf(-1) }
    var deletingCategory by remember { mutableStateOf<String?>(null) }
    val nameState = rememberTextFieldState()

    fun persist() = AssetCategoryManager.saveCategories(context, categories.toList())

    TallySecondaryScaffold(
        title = "资产分类设置",
        subtitle = if (enabled) "已开启 · ${categories.size} 个分类" else "未开启",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(TallyIcons.Add, "新增资产分类", onClick = {
                editingIndex = -1
                nameState.edit { replace(0, length, "") }
                showEditDialog = true
            })
        },
        overlays = {
            TallyDialog(
                show = showEditDialog,
                title = if (editingIndex >= 0) "编辑资产分类" else "新增资产分类",
                onDismissRequest = { showEditDialog = false },
            ) {
                Column(Modifier.fillMaxWidth()) {
                    TallyOverlayTextField(
                        state = nameState,
                        label = "分类名称",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    TallyDialogActionRow {
                        TallyDialogActionButton(
                            text = "取消",
                            onClick = { showEditDialog = false },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        TallyDialogActionButton(
                            text = "保存",
                            onClick = {
                                val name = nameState.text.toString().trim()
                                if (name.isEmpty()) { notify("请输入分类名称"); return@TallyDialogActionButton }
                                if (name.contains(',')) { notify("分类名称不能包含英文逗号"); return@TallyDialogActionButton }
                                if (editingIndex >= 0) {
                                    val old = categories[editingIndex]
                                    if (name != old) {
                                        if (name in categories) { notify("该分类已存在"); return@TallyDialogActionButton }
                                        categories[editingIndex] = name
                                        persist()
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                runCatching {
                                                    AppDatabase.getDatabase(context).assetAccountDao()
                                                        .updateAssetCategoryName(old, name)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (name in categories) { notify("该分类已存在"); return@TallyDialogActionButton }
                                    categories.add(name)
                                    persist()
                                }
                                showEditDialog = false
                                notify("资产分类已保存")
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            TallyConfirmDialog(
                show = deletingCategory != null,
                title = "删除资产分类",
                summary = "删除「${deletingCategory.orEmpty()}」后，已使用该分类的账户将变为未分类。",
                confirmText = "删除",
                destructive = true,
                onDismiss = { deletingCategory = null },
                onConfirm = {
                    val name = deletingCategory ?: return@TallyConfirmDialog
                    categories.remove(name)
                    persist()
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                AppDatabase.getDatabase(context).assetAccountDao().clearAssetCategory(name)
                            }
                        }
                    }
                    deletingCategory = null
                    notify("已删除资产分类")
                },
            )
        },
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            SwitchPreference(
                title = "开启资产分类",
                summary = "在资产账户编辑与列表中展示分类",
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    AssetCategoryManager.setEnabled(context, it)
                },
            )
        }
        SmallTitle(text = "分类列表（${categories.size}）")
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            if (categories.isEmpty()) {
                Text(
                    text = "暂无资产分类，点击右上角 + 添加（如 现金、银行卡、基金等）。",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                categories.forEachIndexed { idx, cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(cat, style = MiuixTheme.textStyles.headline2, color = MiuixTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        IconButton(onClick = { editingIndex = idx; nameState.edit { replace(0, length, cat) }; showEditDialog = true }) {
                            Icon(TallyIcons.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { deletingCategory = cat }) {
                            Icon(TallyIcons.Delete, contentDescription = "删除", tint = MiuixTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < categories.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

/** 本地向量模型学习与维护页。 */
@Composable
fun VectorLearningScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (snackbarHostState, notify) = rememberDataNotifier()
    var sourceIndex by remember { mutableIntStateOf(0) }
    var vecEnabled by remember { mutableStateOf(VectorConfig.isEnabled(context)) }
    var predictSub by remember { mutableStateOf(VectorConfig.predictSubEnabled(context)) }
    var modelReady by remember { mutableStateOf(BgeEmbedder.get(context).isReady()) }
    var count by remember { mutableIntStateOf(0) }
    var pairs by remember { mutableIntStateOf(0) }
    var categories by remember { mutableIntStateOf(0) }
    var bytes by remember { mutableStateOf(0L) }
    var anchors by remember { mutableIntStateOf(0) }
    var stale by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }

    var running by remember { mutableStateOf(VectorLearningPipeline.isRunning()) }
    var stageLabel by remember { mutableStateOf("准备中") }
    var progressPercent by remember { mutableIntStateOf(0) }
    var progressDetail by remember { mutableStateOf("") }
    var resultTitle by remember { mutableStateOf<String?>(null) }
    var resultSummary by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        val info = withContext(Dispatchers.IO) {
            runCatching {
                val store = CategoryVectorStore.get(context)
                val e = BgeEmbedder.get(context)
                if (!e.isReady()) e.warmUpAsync()
                Triple(store, e.isReady(), store.staleCount(context))
            }.getOrNull()
        }
        if (info != null) {
            val (store, ready, st) = info
            modelReady = ready
            val c = withContext(Dispatchers.IO) {
                runCatching { listOf(store.count(), store.countDistinctPairs(), store.countDistinctCategories(), store.anchorCount()) }
            }.getOrDefault(listOf(0, 0, 0, 0))
            count = c[0]; pairs = c[1]; categories = c[2]; anchors = c[3]
            bytes = withContext(Dispatchers.IO) { runCatching { store.totalBytes() }.getOrDefault(0L) }
            stale = st
            VectorConfig.setModelReady(context, ready)
        }
    }

    fun buildListener(): VectorLearningPipeline.Listener = object : VectorLearningPipeline.Listener {
        override fun onStage(stage: Int, label: String) {
            stageLabel = label
            progressPercent = when (stage) {
                VectorLearningPipeline.STAGE_PARSE -> 8
                VectorLearningPipeline.STAGE_CLEAN -> 18
                VectorLearningPipeline.STAGE_EMBED -> 30
                VectorLearningPipeline.STAGE_STORE -> 96
                else -> progressPercent
            }
        }
        override fun onProgress(done: Int, total: Int) {
            val frac = if (total <= 0) 0f else done.toFloat() / total.toFloat()
            progressPercent = (20 + frac * 75f).toInt().coerceIn(0, 99)
            progressDetail = "$done / $total"
        }
        override fun onFinished(r: VectorLearningPipeline.LearnResult?) {
            running = false
            progressPercent = 100
            resultTitle = "学习完成"
            resultSummary = r?.summary() ?: "完成"
            refreshTick++
            notify("本地向量学习完成")
        }
        override fun onError(msg: String?) {
            running = false
            resultTitle = "学习失败"
            resultSummary = msg.orEmpty()
            notify("学习失败：${msg.orEmpty()}")
        }
    }

    fun startLocal() {
        if (running) return
        running = true
        resultTitle = null
        resultSummary = ""
        stageLabel = "准备中"
        progressPercent = 0
        progressDetail = ""
        VectorLearningPipeline.startLocal(context, buildListener())
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (running) { notify("已有学习任务进行中"); return@rememberLauncherForActivityResult }
        running = true
        resultTitle = null
        resultSummary = ""
        stageLabel = "准备中"
        progressPercent = 0
        progressDetail = ""
        VectorLearningPipeline.startCsv(context, uri, buildListener())
    }

    TallySecondaryScaffold(
        title = "本地向量模型",
        subtitle = if (modelReady) "模型已就绪 · 离线推理" else "模型未加载",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(TallyIcons.Refresh, "刷新状态", onClick = { refreshTick++ })
        },
        overlays = {
            TallyConfirmDialog(
                show = showClearConfirm,
                title = "清空向量库",
                summary = "将删除全部已学习样本与锚点，此操作不可撤销。",
                confirmText = "清空",
                destructive = true,
                onDismiss = { showClearConfirm = false },
                onConfirm = {
                    scope.launch {
                        withContext(Dispatchers.IO) { runCatching { CategoryVectorStore.get(context).clearAll() } }
                        refreshTick++
                        notify("已清空向量库")
                    }
                },
            )
        },
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            SwitchPreference(
                title = "启用本地向量分类",
                summary = if (modelReady) "BGE 模型已就绪（${VectorConfig.modelVersion(context)}）" else "首次启用后将在后台加载模型",
                checked = vecEnabled,
                onCheckedChange = {
                    vecEnabled = it
                    VectorConfig.setEnabled(context, it)
                    if (it) {
                        BgeEmbedder.get(context).warmUpAsync()
                        notify("正在后台加载 BGE 向量模型")
                        refreshTick++
                    }
                },
            )
            SwitchPreference(
                title = "同时预测二级分类",
                checked = predictSub,
                enabled = vecEnabled,
                onCheckedChange = {
                    predictSub = it
                    VectorConfig.setPredictSubEnabled(context, it)
                },
            )
        }
        SmallTitle(text = "向量库状态")
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("样本 $count 条 · 分类对 $pairs 个 · 覆盖 $categories 个分类", style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurface)
                Text("锚点 $anchors 个 · 占用 ${"%.1f".format(Locale.US, bytes / 1024.0 / 1024.0)} MB · 失效样本 $stale 条", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                if (!modelReady) {
                    Text("模型未就绪：请启用向量分类并等待后台加载完成。", style = MiuixTheme.textStyles.footnote1, color = FinanceColors.warning)
                }
            }
        }
        SmallTitle(text = "样本学习")
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TallySegmentedTabs(
                    tabs = listOf("本机账单", "导入 CSV"),
                    selectedIndex = sourceIndex,
                    onSelect = { sourceIndex = it },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (running) {
                    LinearProgressIndicator(progress = progressPercent / 100f, modifier = Modifier.fillMaxWidth())
                    Text("阶段：$stageLabel $progressPercent% $progressDetail", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (sourceIndex == 0) startLocal()
                            else csvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                        },
                        enabled = !running,
                        colors = primaryButtonColors(),
                        modifier = Modifier.weight(1f),
                    ) { Text(if (sourceIndex == 0) "开始学习本机账单" else "选择 CSV 并学习", style = MiuixTheme.textStyles.button) }
                    if (running) {
                        Button(
                            onClick = { VectorLearningPipeline.cancel(); notify("正在取消学习") },
                            modifier = Modifier.weight(1f),
                        ) { Text("取消学习", style = MiuixTheme.textStyles.button) }
                    }
                }
            }
        }
        if (resultTitle != null) {
            SmallTitle(text = "学习结果")
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(resultTitle.orEmpty(), style = MiuixTheme.textStyles.headline2, color = MiuixTheme.colorScheme.onSurface)
                    Text(resultSummary, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.primary)
                }
            }
        }
        SmallTitle(text = "维护操作")
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                notify("正在重建锚点…")
                                withContext(Dispatchers.IO) {
                                    runCatching { CategoryVectorStore.get(context).rebuildAnchors(context) }
                                }
                                refreshTick++
                                notify("锚点已重建")
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("重建锚点", style = MiuixTheme.textStyles.button) }
                    Button(
                        onClick = {
                            scope.launch {
                                val n = withContext(Dispatchers.IO) {
                                    runCatching { CategoryVectorStore.get(context).deleteStale(context) }.getOrDefault(0)
                                }
                                refreshTick++
                                notify("已清理 $n 条失效样本")
                            }
                        },
                        enabled = stale > 0,
                        modifier = Modifier.weight(1f),
                    ) { Text("清理失效（$stale）", style = MiuixTheme.textStyles.button) }
                }
                top.yukonga.miuix.kmp.basic.TextButton(
                    text = "清空向量库",
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        textColor = MiuixTheme.colorScheme.error,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** AI 分类关键字规则管理页。 */
@Composable
fun AiCategoryRulesScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val (snackbarHostState, notify) = rememberDataNotifier()
    var rules by remember { mutableStateOf<List<CategoryRule>>(emptyList()) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var showEditor by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableIntStateOf(-1) }
    var deletingIndex by remember { mutableIntStateOf(-1) }
    var typeIndex by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedSub by remember { mutableStateOf("") }
    val keywordState = rememberTextFieldState()
    val scrollState = rememberScrollState()

    var duplicateDialog by remember { mutableStateOf(false) }
    var duplicateMessage by remember { mutableStateOf("") }
    var pendingKeywords by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingType by remember { mutableIntStateOf(0) }
    var pendingCategory by remember { mutableStateOf("") }
    var pendingSub by remember { mutableStateOf("") }
    var pendingEditIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(reloadTick) {
        rules = AiCategoryRuleManager.getRules(context)
    }
    val categories = remember(typeIndex, showEditor) {
        if (typeIndex == 1) CategoryManager.getIncomeCategories(context)
        else CategoryManager.getExpenseCategories(context)
    }
    val subCategories = remember(selectedCategory, showEditor) {
        if (selectedCategory.isBlank()) emptyList() else CategoryManager.getSubCategories(context, selectedCategory)
    }

    fun openEditor(index: Int) {
        editingIndex = index
        val rule = rules.getOrNull(index)
        if (rule == null) {
            typeIndex = 0
            selectedCategory = CategoryManager.getExpenseCategories(context).firstOrNull().orEmpty()
            selectedSub = ""
            keywordState.edit { replace(0, length, "") }
        } else {
            typeIndex = rule.type.coerceIn(0, 1)
            selectedCategory = rule.category
            selectedSub = rule.subCategory.orEmpty()
            keywordState.edit { replace(0, length, rule.keyword) }
        }
        showEditor = true
    }

    fun saveValid(keywords: List<String>, type: Int, category: String, sub: String, editIndex: Int) {
        if (keywords.isEmpty()) {
            notify("没有可保存的关键字")
            return
        }
        val newRules = keywords.map { CategoryRule(it, category, sub, type) }
        if (editIndex >= 0) {
            AiCategoryRuleManager.replaceRule(context, editIndex, newRules)
        } else {
            AiCategoryRuleManager.addRules(context, newRules)
        }
        reloadTick++
        showEditor = false
        notify(if (editIndex >= 0) "规则已更新" else "已添加 ${newRules.size} 条规则")
    }

    TallySecondaryScaffold(
        title = "AI 分类关键字规则",
        subtitle = "共 ${rules.size} 条规则 · 命中后自动设置分类",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(TallyIcons.Add, "新增规则", onClick = { openEditor(-1) })
        },
        overlays = {
            TallyBottomSheet(
                show = showEditor,
                title = if (editingIndex >= 0) "编辑关键字规则" else "新增关键字规则",
                scrollOffset = { scrollState.value.toFloat() },
                onDismissRequest = { showEditor = false },
            ) { innerPadding ->
                Column(
                    Modifier.fillMaxWidth().verticalScroll(scrollState).padding(innerPadding),
                ) {
                    TallySegmentedTabs(
                        tabs = listOf("支出", "收入"),
                        selectedIndex = typeIndex,
                        onSelect = { idx ->
                            typeIndex = idx
                            val list = if (idx == 1) CategoryManager.getIncomeCategories(context)
                            else CategoryManager.getExpenseCategories(context)
                            if (selectedCategory !in list) {
                                selectedCategory = list.firstOrNull().orEmpty()
                                selectedSub = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    TallyOverlayCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TallyOverlayTextField(
                                state = keywordState,
                                label = "关键字（多个用空格分隔，最多 20 个）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text("分类", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                categories.forEach { cat ->
                                    TallyTagChip(
                                        text = cat,
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat; selectedSub = "" },
                                    )
                                }
                            }
                            if (subCategories.isNotEmpty()) {
                                HorizontalDivider()
                                Text("二级分类（可选）", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TallyTagChip(text = "不选", selected = selectedSub.isBlank(), onClick = { selectedSub = "" })
                                    subCategories.forEach { sub ->
                                        TallyTagChip(text = sub, selected = selectedSub == sub, onClick = { selectedSub = sub })
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (selectedCategory.isBlank()) { notify("请选择分类"); return@Button }
                            val keywords = BatchInputParser.parseKeywords(keywordState.text.toString())
                            val validation = RuleValidator.validate(context, keywords, editingIndex)
                            if (!validation.isValid) {
                                notify(validation.errorMessage.ifBlank { "关键字无效" })
                                return@Button
                            }
                            if (validation.duplicateKeywords.isNotEmpty() && validation.validKeywords.isNotEmpty()) {
                                duplicateMessage = "以下关键字与已有规则重复，将被跳过：${validation.duplicateKeywords.joinToString("、")}。是否继续保存其余 ${validation.validKeywords.size} 个关键字？"
                                pendingKeywords = validation.validKeywords
                                pendingType = typeIndex
                                pendingCategory = selectedCategory
                                pendingSub = selectedSub
                                pendingEditIndex = editingIndex
                                duplicateDialog = true
                                return@Button
                            }
                            if (validation.validKeywords.isEmpty()) {
                                notify("所有关键字均已存在")
                                return@Button
                            }
                            saveValid(validation.validKeywords, typeIndex, selectedCategory, selectedSub, editingIndex)
                        },
                        colors = primaryButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("保存规则", style = MiuixTheme.textStyles.button) }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }
            TallyConfirmDialog(
                show = duplicateDialog,
                title = "发现重复关键字",
                summary = duplicateMessage,
                confirmText = "跳过并保存",
                onDismiss = { duplicateDialog = false },
                onConfirm = {
                    duplicateDialog = false
                    saveValid(pendingKeywords, pendingType, pendingCategory, pendingSub, pendingEditIndex)
                },
            )
            TallyConfirmDialog(
                show = deletingIndex >= 0,
                title = "删除规则",
                summary = "确认删除关键字「${rules.getOrNull(deletingIndex)?.keyword.orEmpty()}」的规则吗？",
                confirmText = "删除",
                destructive = true,
                onDismiss = { deletingIndex = -1 },
                onConfirm = {
                    val idx = deletingIndex
                    deletingIndex = -1
                    if (idx >= 0) {
                        AiCategoryRuleManager.deleteRule(context, idx)
                        reloadTick++
                        notify("规则已删除")
                    }
                },
            )
        },
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            if (rules.isEmpty()) {
                Text(
                    text = "暂无关键字规则。添加后 AI 识别账单时会优先按关键字匹配分类。",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                rules.forEachIndexed { idx, rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { openEditor(idx) }
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(rule.keyword, style = MiuixTheme.textStyles.headline2, color = MiuixTheme.colorScheme.onSurface)
                            Text(
                                text = "${if (rule.type == 1) "收入" else "支出"} · ${rule.category}" +
                                    if (rule.subCategory.orEmpty().isNotBlank()) " / ${rule.subCategory}" else "",
                                style = MiuixTheme.textStyles.footnote1,
                                color = if (rule.type == 1) FinanceColors.income else FinanceColors.expense,
                            )
                        }
                        IconButton(onClick = { openEditor(idx) }) {
                            Icon(TallyIcons.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { deletingIndex = idx }) {
                            Icon(TallyIcons.Delete, contentDescription = "删除", tint = MiuixTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < rules.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

/** 运行日志与无障碍节点快照页。 */
@Composable
fun AutoTrackLogScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (snackbarHostState, notify) = rememberDataNotifier()
    var tabIndex by remember { mutableIntStateOf(0) }
    var logEnabled by remember { mutableStateOf(AutoTrackLogManager.isLogEnabled(context)) }
    var appLogEnabled by remember { mutableStateOf(AutoTrackLogManager.isAppLogEnabled(context)) }
    var levelFilter by remember { mutableStateOf(AutoTrackLogManager.LEVEL_ALL) }
    val searchState = rememberTextFieldState()
    val searchQuery = searchState.text.toString()
    var logs by remember { mutableStateOf<List<AutoTrackLogManager.LogEntry>>(emptyList()) }
    var snapshots by remember { mutableStateOf<List<A11yNodeSnapshot>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showClearLogsConfirm by remember { mutableStateOf(false) }
    var showClearSnapshotsConfirm by remember { mutableStateOf(false) }
    var detailSnapshot by remember { mutableStateOf<A11yNodeSnapshot?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refreshTick, levelFilter, tabIndex, searchQuery) {
        if (tabIndex == 0) {
            logs = withContext(Dispatchers.IO) {
                runCatching {
                    AutoTrackLogManager.getFilteredLogs(context, levelFilter, AutoTrackLogManager.MODULE_ALL, null, searchQuery)
                        .takeLast(300).reversed()
                }.getOrDefault(emptyList())
            }
        } else {
            snapshots = withContext(Dispatchers.IO) { runCatching { A11ySnapshotStore.loadSnapshots(context) }.getOrDefault(emptyList()) }
        }
    }

    fun copyText(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        notify("已复制到剪贴板")
    }

    TallySecondaryScaffold(
        title = "运行日志与节点快照",
        subtitle = if (tabIndex == 0) "错误 ${AutoTrackLogManager.countErrors(logs)} 条" else "最近 ${snapshots.size} 条快照",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(TallyIcons.Refresh, "刷新", onClick = { refreshTick++ })
        },
        overlays = {
            TallyBottomSheet(
                show = detailSnapshot != null,
                title = detailSnapshot?.let { "${it.appName.ifBlank { it.packageName }} · 节点详情" } ?: "节点详情",
                onDismissRequest = { detailSnapshot = null },
            ) { innerPadding ->
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding),
                ) {
                    val snap = detailSnapshot
                    if (snap != null) {
                        Button(
                            onClick = {
                                val texts = snap.nodes.mapNotNull { node ->
                                    node.displayText.takeIf { it.length in 2..30 }
                                }.distinct().take(3)
                                val rule = A11yRule(
                                    name = "${snap.appName.ifBlank { snap.packageName.ifBlank { "应用" } }} · 快照规则",
                                    packageName = snap.packageName,
                                    activityContains = snap.activityName,
                                    mustContainTexts = texts,
                                    txTypeMode = A11yRule.TX_TYPE_AUTO,
                                    triggerMode = A11yRule.TRIGGER_FORCE_POPUP,
                                )
                                A11yRuleRepository.upsertRule(context, rule)
                                detailSnapshot = null
                                notify("已从快照创建规则，可在无障碍规则管理中继续编辑")
                            },
                            colors = primaryButtonColors(),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        ) { Text("从此快照建规则", style = MiuixTheme.textStyles.button) }
                        Text(
                            text = "${snap.packageName} / ${snap.activityName}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        TallyOverlayCard(Modifier.fillMaxWidth()) {
                            snap.nodes.forEachIndexed { i, node ->
                                Column(
                                    Modifier.fillMaxWidth().clickable { copyText("节点", node.displayText.ifBlank { node.viewId }) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = "#${node.index} " + node.className.substringAfterLast('.').ifBlank { "Node" } +
                                            if (node.viewId.isNotBlank()) " · ${node.viewId}" else "",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = node.displayText.ifBlank { "（无文本）" },
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                                if (i < snap.nodes.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                            }
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }
            TallyConfirmDialog(
                show = showClearLogsConfirm,
                title = "清空运行日志",
                summary = "确认删除全部已记录的运行日志吗？",
                confirmText = "清空",
                destructive = true,
                onDismiss = { showClearLogsConfirm = false },
                onConfirm = {
                    scope.launch {
                        withContext(Dispatchers.IO) { runCatching { AutoTrackLogManager.clearLogs(context) } }
                        refreshTick++
                        notify("已清空运行日志")
                    }
                },
            )
            TallyConfirmDialog(
                show = showClearSnapshotsConfirm,
                title = "清空节点快照",
                summary = "确认删除全部无障碍节点快照吗？",
                confirmText = "清空",
                destructive = true,
                onDismiss = { showClearSnapshotsConfirm = false },
                onConfirm = {
                    A11ySnapshotStore.clearAll(context)
                    refreshTick++
                    notify("已清空节点快照")
                },
            )
        },
    ) { _ ->
        TallySegmentedTabs(
            tabs = listOf("运行日志", "节点快照"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(8.dp))
        if (tabIndex == 0) {
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                SwitchPreference(
                    title = "记录应用运行日志",
                    summary = "抓取本应用 Logcat 与崩溃异常（默认开启）",
                    checked = appLogEnabled,
                    onCheckedChange = {
                        appLogEnabled = it
                        AutoTrackLogManager.setAppLogEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "开启无障碍节点抓取日志",
                    checked = logEnabled,
                    onCheckedChange = {
                        logEnabled = it
                        AutoTrackLogManager.setLogEnabled(context, it)
                    },
                )
            }
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TallyOverlayTextField(
                        state = searchState,
                        label = "搜索关键字 / 标签 / 包名",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AutoTrackLogManager.LEVEL_ALL to "全部",
                            AutoTrackLogManager.LEVEL_ERROR to "错误",
                            AutoTrackLogManager.LEVEL_WARN_PLUS to "警告+",
                            AutoTrackLogManager.LEVEL_INFO to "信息",
                            AutoTrackLogManager.LEVEL_DEBUG to "调试",
                        ).forEach { (key, label) ->
                            TallyTagChip(text = label, selected = levelFilter == key, onClick = { levelFilter = key })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { refreshTick++ },
                            colors = primaryButtonColors(),
                            modifier = Modifier.weight(1f),
                        ) { Text("刷新日志", style = MiuixTheme.textStyles.button) }
                        Button(
                            onClick = { showClearLogsConfirm = true },
                            modifier = Modifier.weight(1f),
                        ) { Text("清空日志", style = MiuixTheme.textStyles.button) }
                    }
                }
            }
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                if (logs.isEmpty()) {
                    Text(
                        text = "暂无匹配的日志记录",
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(20.dp),
                    )
                } else {
                    logs.forEachIndexed { idx, entry ->
                        Column(
                            Modifier.fillMaxWidth().clickable { copyText("日志", entry.message.orEmpty()) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "${entry.time} · ${entry.level} · ${entry.module} · ${entry.tag.ifBlank { entry.packageName }}",
                                style = MiuixTheme.textStyles.footnote2,
                                color = if (entry.isError) MiuixTheme.colorScheme.error
                                else if (entry.isWarn) FinanceColors.warning else MiuixTheme.colorScheme.primary,
                            )
                            Text(
                                text = entry.message.orEmpty(),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        if (idx < logs.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                    }
                }
            }
        } else {
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { refreshTick++ }, colors = primaryButtonColors(), modifier = Modifier.weight(1f)) {
                        Text("刷新快照", style = MiuixTheme.textStyles.button)
                    }
                    Button(onClick = { showClearSnapshotsConfirm = true }, modifier = Modifier.weight(1f)) {
                        Text("清空快照", style = MiuixTheme.textStyles.button)
                    }
                }
            }
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                if (snapshots.isEmpty()) {
                    Text(
                        text = "暂无节点快照。抓取日志开启后，识别到账单页面时会自动保存最近 20 条节点树快照。",
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(20.dp),
                    )
                } else {
                    snapshots.forEachIndexed { idx, snap ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { detailSnapshot = snap }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = snap.appName.ifBlank { snap.packageName.ifBlank { "未知应用" } },
                                    style = MiuixTheme.textStyles.headline2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${formatDateTime(snap.timestamp)} · ${snap.nodes.size} 个节点",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = snap.packageName + if (snap.activityName.isNotBlank()) " / ${snap.activityName}" else "",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                            Icon(TallyIcons.Forward, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions, modifier = Modifier.size(18.dp))
                        }
                        if (idx < snapshots.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}
