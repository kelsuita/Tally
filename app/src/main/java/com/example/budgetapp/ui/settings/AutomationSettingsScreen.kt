package com.example.budgetapp.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.budgetapp.vector.BgeEmbedder
import com.example.budgetapp.vector.VectorLearningQueue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.budgetapp.a11y.A11yRuleRepository
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.util.AssistantConfig
import com.example.budgetapp.util.AutoAssetManager
import com.example.budgetapp.util.AutoTrackLogManager
import com.example.budgetapp.util.ShizukuManager
import com.example.budgetapp.util.TransactionDedupEngine
import com.example.budgetapp.vector.VectorConfig
import com.example.budgetapp.xiaoai.XiaoAiHookConfig
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 自动化设置页：无障碍自动记账、防重检测、抓取日志、HyperOS 4 小爱记账劫持、本地 BGE 向量分类。
 */
@Composable
fun AutomationSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    val assistantConfig = remember { AssistantConfig(context) }
    var a11yRunning by remember { mutableStateOf(runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false)) }
    var assistantEnabled by remember { mutableStateOf(assistantConfig.isEnabled) }
    var ruleEngineEnabled by remember { mutableStateOf(A11yRuleRepository.isRuleEngineEnabled(context)) }
    var legacyFallback by remember { mutableStateOf(A11yRuleRepository.isLegacyFallbackEnabled(context)) }
    var autoAssetEnabled by remember { mutableStateOf(AutoAssetManager.isEnabled(context)) }
    var dedupEnabled by remember { mutableStateOf(TransactionDedupEngine.isDedupEnabled(context)) }
    var logEnabled by remember { mutableStateOf(AutoTrackLogManager.isLogEnabled(context)) }

    var xiaoAiEnabled by remember { mutableStateOf(XiaoAiHookConfig.isEnabled(context)) }
    var xiaoAiAuto by remember { mutableStateOf(XiaoAiHookConfig.isAutoBookkeepingEnabled(context)) }
    var xiaoAiForce by remember { mutableStateOf(XiaoAiHookConfig.isForceBookkeeping(context)) }
    var xiaoAiFallbackAi by remember { mutableStateOf(XiaoAiHookConfig.isFallbackAiEnabled(context)) }
    var xiaoAiFallbackSilent by remember { mutableStateOf(XiaoAiHookConfig.isFallbackAiSilent(context)) }
    val xiaoAiActive = remember { runCatching { XiaoAiHookConfig.isModuleActive() }.getOrDefault(false) }
    val hyperOsVersion = remember {
        runCatching { XiaoAiHookConfig.getHyperOsVersion() }.getOrDefault("").ifBlank { "未知" }
    }

    var vecEnabled by remember { mutableStateOf(VectorConfig.isEnabled(context)) }
    var vecSub by remember { mutableStateOf(VectorConfig.predictSubEnabled(context)) }
    var vecLearnLocal by remember { mutableStateOf(VectorConfig.learnLocalTx(context)) }
    var vecLearnBg by remember { mutableStateOf(VectorConfig.learnBackgroundSave(context)) }
    var vecReady by remember { mutableStateOf(VectorConfig.isModelReady(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                a11yRunning = runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false)
                vecReady = VectorConfig.isModelReady(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showLogsSheet by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf<List<AutoTrackLogManager.LogEntry>>(emptyList()) }

    TallySecondaryScaffold(
        title = "自动化与小爱",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        overlays = {
            TallyBottomSheet(
                show = showLogsSheet,
                title = "运行日志（最近 60 条）",
                onDismissRequest = { showLogsSheet = false },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(innerPadding)
                        .padding(horizontal = 12.dp),
                ) {
                    TextButton(
                        text = "清空日志",
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    AutoTrackLogManager.clearLogs(context)
                                }
                                logs = emptyList()
                                notify("已清空日志")
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (logs.isEmpty()) {
                        Text(
                            text = "暂无日志记录",
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            logs.forEachIndexed { idx, entry ->
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${entry.time} · ${entry.level} · ${entry.module}",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = if (entry.isError) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = entry.message.orEmpty(),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                                if (idx < logs.lastIndex) {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        },
    ) { _ ->
        CardSection(title = "无障碍自动记账") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                ArrowPreference(
                    title = "无障碍服务状态",
                    summary = if (a11yRunning) "运行中 · 点击前往系统设置" else "未运行 · 点击开启无障碍服务",
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }.onFailure { notify("无法打开系统无障碍设置") }
                    },
                )
                SwitchPreference(
                    title = "启用自动记账助手",
                    modifier = Modifier.preferenceFlashTarget("启用自动记账监听"),
                    checked = assistantEnabled,
                    onCheckedChange = {
                        assistantEnabled = it
                        assistantConfig.isEnabled = it
                    },
                )
                SwitchPreference(
                    title = "无障碍规则引擎",
                    modifier = Modifier.preferenceFlashTarget("规则引擎识别"),
                    summary = "使用新版结构化节点规则提取账单",
                    checked = ruleEngineEnabled,
                    onCheckedChange = {
                        ruleEngineEnabled = it
                        A11yRuleRepository.setRuleEngineEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "旧版规则兜底",
                    checked = legacyFallback,
                    enabled = ruleEngineEnabled,
                    onCheckedChange = {
                        legacyFallback = it
                        A11yRuleRepository.setLegacyFallbackEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "自动匹配资产账户",
                    modifier = Modifier.preferenceFlashTarget("自动关联资产账户"),
                    checked = autoAssetEnabled,
                    onCheckedChange = {
                        autoAssetEnabled = it
                        AutoAssetManager.setEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "自动防重检测",
                    modifier = Modifier.preferenceFlashTarget("自动记账防重检测"),
                    summary = "避免短时间内重复抓取同一笔支付",
                    checked = dedupEnabled,
                    onCheckedChange = {
                        dedupEnabled = it
                        TransactionDedupEngine.setDedupEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "开启节点抓取日志",
                    modifier = Modifier.preferenceFlashTarget("抓取日志记录"),
                    checked = logEnabled,
                    onCheckedChange = {
                        logEnabled = it
                        AutoTrackLogManager.setLogEnabled(context, it)
                    },
                )
                ArrowPreference(
                    title = "查看运行与抓取日志",
                    summary = "排查无障碍、小爱劫持与向量推理问题",
                    onClick = {
                        scope.launch {
                            logs = withContext(Dispatchers.IO) {
                                runCatching { AutoTrackLogManager.getLogs(context, null).takeLast(60).reversed() }
                                    .getOrDefault(emptyList())
                            }
                            showLogsSheet = true
                        }
                    },
                )
            }
        }

        CardSection(title = "澎湃 OS 4 小爱 AI 记账劫持") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TallyTagChip(
                        text = if (xiaoAiActive) "LSPosed 已激活" else "模块未激活",
                        selected = xiaoAiActive,
                        accentColor = if (xiaoAiActive) FinanceColors.income else FinanceColors.warning,
                    )
                    TallyTagChip(
                        text = "OS: $hyperOsVersion",
                        selected = false,
                    )
                }
                SwitchPreference(
                    title = "启用小爱记账劫持",
                    modifier = Modifier.preferenceFlashTarget("启用小爱记账劫持"),
                    checked = xiaoAiEnabled,
                    onCheckedChange = {
                        xiaoAiEnabled = it
                        XiaoAiHookConfig.setEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "自动记账同步",
                    checked = xiaoAiAuto,
                    enabled = xiaoAiEnabled,
                    onCheckedChange = {
                        xiaoAiAuto = it
                        XiaoAiHookConfig.setAutoBookkeepingEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "强制劫持模式",
                    checked = xiaoAiForce,
                    enabled = xiaoAiEnabled,
                    onCheckedChange = {
                        xiaoAiForce = it
                        XiaoAiHookConfig.setForceBookkeeping(context, it)
                    },
                )
                SwitchPreference(
                    title = "AI 截图兜底识别",
                    checked = xiaoAiFallbackAi,
                    enabled = xiaoAiEnabled,
                    onCheckedChange = {
                        xiaoAiFallbackAi = it
                        XiaoAiHookConfig.setFallbackAiEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "AI 兜底静默入库",
                    checked = xiaoAiFallbackSilent,
                    enabled = xiaoAiEnabled && xiaoAiFallbackAi,
                    onCheckedChange = {
                        xiaoAiFallbackSilent = it
                        XiaoAiHookConfig.setFallbackAiSilent(context, it)
                    },
                )
            }
        }

        CardSection(title = "本地文本向量智能分类（BGE）") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                SwitchPreference(
                    title = "启用本地向量分类",
                    modifier = Modifier.preferenceFlashTarget("启用 BGE 本地向量分类"),
                    summary = if (vecReady) "模型已就绪（离线推理）" else "首次启用后将在后台初始化模型",
                    checked = vecEnabled,
                    onCheckedChange = {
                        vecEnabled = it
                        VectorConfig.setEnabled(context, it)
                        if (it) {
                            try {
                                BgeEmbedder.get(context).warmUpAsync()
                            } catch (_: Throwable) {
                            }
                            try {
                                VectorLearningQueue.get(context).resumePending()
                            } catch (_: Throwable) {
                            }
                            notify("正在后台初始化 BGE 向量模型")
                        }
                    },
                )
                SwitchPreference(
                    title = "同时预测二级分类",
                    checked = vecSub,
                    enabled = vecEnabled,
                    onCheckedChange = {
                        vecSub = it
                        VectorConfig.setPredictSubEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "从手动账单持续学习",
                    checked = vecLearnLocal,
                    enabled = vecEnabled,
                    onCheckedChange = {
                        vecLearnLocal = it
                        VectorConfig.setLearnLocalTx(context, it)
                    },
                )
                SwitchPreference(
                    title = "从后台自动账单学习",
                    checked = vecLearnBg,
                    enabled = vecEnabled,
                    onCheckedChange = {
                        vecLearnBg = it
                        VectorConfig.setLearnBackgroundSave(context, it)
                    },
                )
            }
        }
    }
}
