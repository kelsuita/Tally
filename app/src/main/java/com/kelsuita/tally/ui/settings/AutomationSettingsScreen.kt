package com.kelsuita.tally.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import com.kelsuita.tally.ui.components.TallyOverlayCard
import com.kelsuita.tally.vector.BgeEmbedder
import com.kelsuita.tally.vector.VectorLearningQueue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kelsuita.tally.ui.components.TallyBottomSheet
import com.kelsuita.tally.ui.components.TallyConfirmDialog
import com.kelsuita.tally.ui.components.TallySecondaryScaffold
import com.kelsuita.tally.ui.components.TallyTagChip
import com.kelsuita.tally.ui.navigation.TallyRoute
import com.kelsuita.tally.ui.theme.FinanceColors
import com.kelsuita.tally.util.AssistantConfig
import com.kelsuita.tally.util.AutoTrackLogManager
import com.kelsuita.tally.util.ShizukuManager
import com.kelsuita.tally.util.TransactionDedupEngine
import com.kelsuita.tally.vector.VectorConfig
import com.kelsuita.tally.xiaoai.XiaoAiHookConfig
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
    onNavigate: (TallyRoute) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    val assistantConfig = remember { AssistantConfig(context) }
    var a11yRunning by remember { mutableStateOf(runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false)) }
    var overlayGranted by remember { mutableStateOf(isOverlayPermissionGranted(context)) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var assistantEnabled by remember { mutableStateOf(assistantConfig.isEnabled) }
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
                val wasRunning = a11yRunning
                a11yRunning = runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false)
                overlayGranted = isOverlayPermissionGranted(context)
                if (!wasRunning && a11yRunning && assistantEnabled && !overlayGranted) {
                    showOverlayPermissionDialog = true
                }
                vecReady = VectorConfig.isModelReady(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showLogsSheet by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf<List<AutoTrackLogManager.LogEntry>>(emptyList()) }

    TallySecondaryScaffold(
        title = "自动记账与自动化",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        overlays = {
            TallyConfirmDialog(
                show = showAccessibilityDialog,
                title = "需要开启无障碍服务",
                summary = "屏幕自动记账需要开启「柏芸记账无障碍记账」服务，开启后返回本页即可生效。",
                confirmText = "去开启",
                onDismiss = { showAccessibilityDialog = false },
                onConfirm = {
                    showAccessibilityDialog = false
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        .onFailure { notify("无法打开系统无障碍设置") }
                },
            )
            OverlayPermissionRequiredDialog(
                show = showOverlayPermissionDialog,
                onDismiss = { showOverlayPermissionDialog = false },
                onConfirm = {
                    showOverlayPermissionDialog = false
                    if (!openOverlayPermissionSettings(context)) {
                        notify("无法打开悬浮窗权限设置")
                    }
                },
            )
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
                        TallyOverlayCard(modifier = Modifier.fillMaxWidth()) {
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
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }
        },
    ) { _ ->
        CardSection(title = "无障碍自动记账") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                ArrowPreference(
                    title = "无障碍服务状态",
                    modifier = Modifier.preferenceFlashTarget("无障碍服务状态"),
                    summary = if (a11yRunning) "运行中 · 点击前往系统设置" else "未运行 · 点击开启无障碍服务",
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }.onFailure { notify("无法打开系统无障碍设置") }
                    },
                )
                ArrowPreference(
                    title = "悬浮窗权限",
                    modifier = Modifier.preferenceFlashTarget("悬浮窗权限"),
                    summary = if (overlayGranted) "已授予 · 点击前往系统设置" else "未授予 · 命中后将直接后台记账，无法弹出确认窗",
                    onClick = {
                        if (!openOverlayPermissionSettings(context)) {
                            notify("无法打开悬浮窗权限设置")
                        }
                    },
                )
                SwitchPreference(
                    title = "启用自动记账助手",
                    modifier = Modifier.preferenceFlashTarget("启用自动记账监听"),
                    summary = when {
                        !a11yRunning -> "无障碍服务未开启，开启后请授权无障碍服务"
                        !overlayGranted -> "无障碍已开启，但未授予悬浮窗权限，命中后将直接后台记账"
                        else -> "监听微信/支付宝等支付页面并弹出记账确认窗"
                    },
                    checked = assistantEnabled,
                    onCheckedChange = { checked ->
                        assistantEnabled = checked
                        assistantConfig.isEnabled = checked
                        if (checked) {
                            if (XiaoAiHookConfig.isAutoBookkeepingEnabled(context)) {
                                XiaoAiHookConfig.setAutoBookkeepingEnabled(context, false)
                                xiaoAiAuto = false
                                notify("已开启无障碍自动记账，并停用小爱自动记账接管")
                            } else {
                                notify("已开启屏幕自动记账")
                            }
                            if (!a11yRunning) {
                                showAccessibilityDialog = true
                            } else if (!overlayGranted) {
                                showOverlayPermissionDialog = true
                            }
                        } else {
                            notify("已关闭屏幕自动记账")
                        }
                    },
                )
                ArrowPreference(
                    title = "记账助手设置",
                    modifier = Modifier.preferenceFlashTarget("记账助手设置"),
                    summary = "触发关键词管理、核心模块开关与 Shizuku 后台保活",
                    onClick = { onNavigate(TallyRoute.AssistantSettings) },
                )
                ArrowPreference(
                    title = "无障碍规则管理",
                    modifier = Modifier.preferenceFlashTarget("无障碍规则管理"),
                    summary = "启用规则引擎、编辑规则集、导入导出与沙盒试跑",
                    onClick = { onNavigate(TallyRoute.A11yRuleManager) },
                )
                ArrowPreference(
                    title = "自动资产关联",
                    modifier = Modifier.preferenceFlashTarget("自动资产关联"),
                    summary = "按应用与关键词自动匹配资产账户，支持自定义关联规则",
                    onClick = { onNavigate(TallyRoute.AutoAssetRules) },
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
                    title = "运行日志与节点快照",
                    modifier = Modifier.preferenceFlashTarget("运行日志与节点快照"),
                    summary = "日志筛选、错误统计、清空与无障碍节点快照",
                    onClick = { onNavigate(TallyRoute.AutoTrackLog) },
                )
            }
        }

        CardSection(title = "澎湃 OS 4 小爱 AI 记账劫持") {
            TallyOverlayCard(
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
                        if (it && assistantConfig.isEnabled) {
                            assistantConfig.isEnabled = false
                            assistantEnabled = false
                            notify("已开启小爱自动记账接管，并停用无障碍自动记账")
                        }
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
            TallyOverlayCard(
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
                ArrowPreference(
                    title = "向量模型学习与维护",
                    modifier = Modifier.preferenceFlashTarget("本地向量模型"),
                    summary = "批量学习本机账单/CSV、查看向量库状态、重建锚点与清空向量库",
                    onClick = { onNavigate(TallyRoute.VectorLearning) },
                )
            }
        }
    }
}
