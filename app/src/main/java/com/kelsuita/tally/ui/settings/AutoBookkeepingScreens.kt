package com.kelsuita.tally.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kelsuita.tally.a11y.A11yRule
import com.kelsuita.tally.a11y.A11yRuleEngine
import com.kelsuita.tally.a11y.A11yRuleRepository
import com.kelsuita.tally.a11y.A11ySnapshotStore
import com.kelsuita.tally.a11y.CapturedNode
import com.kelsuita.tally.a11y.FieldSelector
import com.kelsuita.tally.database.AppDatabase
import com.kelsuita.tally.database.AssetAccount
import com.kelsuita.tally.ui.components.SecondaryTopBarIcon
import com.kelsuita.tally.ui.components.TallyBottomSheet
import com.kelsuita.tally.ui.components.TallyConfirmDialog
import com.kelsuita.tally.ui.components.TallyDialog
import com.kelsuita.tally.ui.components.TallyDialogActionButton
import com.kelsuita.tally.ui.components.TallyOverlayCard
import com.kelsuita.tally.ui.components.TallyOverlayTextField
import com.kelsuita.tally.ui.components.TallySecondaryScaffold
import com.kelsuita.tally.ui.components.TallyTagChip
import com.kelsuita.tally.ui.icons.TallyIcons
import com.kelsuita.tally.ui.theme.FinanceColors
import com.kelsuita.tally.ui.theme.primaryButtonColors
import com.kelsuita.tally.ui.theme.primaryTextButtonColors
import com.kelsuita.tally.util.AssistantConfig
import com.kelsuita.tally.util.AutoAssetManager
import com.kelsuita.tally.util.KeywordManager
import com.kelsuita.tally.util.ShizukuManager
import com.kelsuita.tally.xiaoai.XiaoAiHookConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private const val SHIZUKU_PREFS = "assistant_settings"
private const val KEY_SHIZUKU_KEEP_ALIVE = "shizuku_keep_alive_enabled"
private const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001

private fun describeShizukuStatus(): String = when {
    !ShizukuManager.isShizukuAvailable() -> "Shizuku 未运行"
    ShizukuManager.hasShizukuPermission() -> "Shizuku 已授权"
    else -> "Shizuku 运行中，尚未授予应用权限"
}

private fun openShizukuApp(context: Context) {
    try {
        val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (launch != null) {
            context.startActivity(launch)
            return
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=moe.shizuku.privileged.api")))
    } catch (_: Throwable) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/")))
        } catch (_: Throwable) {
        }
    }
}

/**
 * 记账助手设置（恢复自旧版 AssistantManagerActivity / KeywordSettingActivity）：
 * - 核心开关：无障碍自动记账、弹窗显示资产
 * - 触发关键词管理（旧版兜底引擎按应用匹配支出/收入关键词）
 * - Shizuku 后台保活与无障碍静默激活
 */
@Composable
fun AssistantSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }
    val config = remember { AssistantConfig(context) }
    val assistantSp = remember { context.getSharedPreferences(SHIZUKU_PREFS, Context.MODE_PRIVATE) }

    var assistantEnabled by remember { mutableStateOf(config.isEnabled) }
    var assetsEnabled by remember { mutableStateOf(config.isAssetsEnabled) }
    var a11yRunning by remember { mutableStateOf(runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false)) }
    var overlayGranted by remember { mutableStateOf(isOverlayPermissionGranted(context)) }
    var shizukuKeepAlive by remember { mutableStateOf(assistantSp.getBoolean(KEY_SHIZUKU_KEEP_ALIVE, false)) }
    var shizukuStatus by remember { mutableStateOf(describeShizukuStatus()) }

    val supportedApps = remember {
        KeywordManager.getSupportedApps().entries.map { it.key to it.value }.sortedBy { it.second }
    }
    var selectedPkg by remember { mutableStateOf(supportedApps.firstOrNull()?.first ?: KeywordManager.PKG_WECHAT) }
    var selectedType by remember { mutableIntStateOf(KeywordManager.TYPE_EXPENSE) }
    val keywordInput = rememberTextFieldState()
    var keywordRevision by remember { mutableIntStateOf(0) }
    val currentKeywords = remember(selectedPkg, selectedType, keywordRevision) {
        KeywordManager.getKeywords(context, selectedPkg, selectedType).sorted()
    }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var showShizukuGuide by remember { mutableStateOf(false) }

    fun openOverlaySettings() {
        if (!openOverlayPermissionSettings(context)) {
            notify("无法打开悬浮窗权限设置")
        }
    }

    fun activateKeepAlive() {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    ShizukuManager.grantBackgroundKeepAlive(context.applicationContext)
                    ShizukuManager.enableAccessibilityService(context.applicationContext)
                }.getOrDefault(false)
            }
            if (ok) {
                assistantSp.edit().putBoolean(KEY_SHIZUKU_KEEP_ALIVE, true).apply()
                shizukuKeepAlive = true
                config.isEnabled = true
                assistantEnabled = true
                a11yRunning = runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false)
                overlayGranted = isOverlayPermissionGranted(context)
                if (!overlayGranted) {
                    showOverlayPermissionDialog = true
                }
                notify("后台保护与无障碍权限已激活")
            } else {
                assistantSp.edit().putBoolean(KEY_SHIZUKU_KEEP_ALIVE, false).apply()
                shizukuKeepAlive = false
                a11yRunning = runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false)
                overlayGranted = isOverlayPermissionGranted(context)
                notify("激活失败，请检查 Shizuku 权限")
            }
            shizukuStatus = describeShizukuStatus()
        }
    }

    val activateLatest = rememberUpdatedState { activateKeepAlive() }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val wasRunning = a11yRunning
                a11yRunning = runCatching { ShizukuManager.isAccessibilityRunning(context) }.getOrDefault(false)
                overlayGranted = isOverlayPermissionGranted(context)
                shizukuStatus = describeShizukuStatus()
                if (!wasRunning && a11yRunning && assistantEnabled && !overlayGranted) {
                    showOverlayPermissionDialog = true
                }
                val wanted = assistantSp.getBoolean(KEY_SHIZUKU_KEEP_ALIVE, false)
                val hasPermission = runCatching { ShizukuManager.hasShizukuPermission() }.getOrDefault(false)
                if (wanted && hasPermission && !a11yRunning) {
                    activateLatest.value()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    TallySecondaryScaffold(
        title = "记账助手设置",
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
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        .onFailure { notify("无法打开系统无障碍设置") }
                },
            )
            TallyConfirmDialog(
                show = showShizukuGuide,
                title = "Shizuku 未运行",
                summary = "Shizuku 可通过无线调试或 Root 赋予系统权限，开启后可免跳转自动激活无障碍服务并保持后台存活。",
                confirmText = "打开 Shizuku",
                cancelText = "稍后再说",
                onDismiss = { showShizukuGuide = false },
                onConfirm = { openShizukuApp(context) },
            )
            OverlayPermissionRequiredDialog(
                show = showOverlayPermissionDialog,
                onDismiss = { showOverlayPermissionDialog = false },
                onConfirm = {
                    showOverlayPermissionDialog = false
                    openOverlaySettings()
                },
            )
        },
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CardSection(title = "核心模块") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    SwitchPreference(
                        title = "启用无障碍自动记账",
                        modifier = Modifier.preferenceFlashTarget("启用自动记账监听"),
                        summary = when {
                            !a11yRunning -> "无障碍服务未开启，开启后请授权系统无障碍服务"
                            !overlayGranted -> "无障碍已开启，但未授予悬浮窗权限，命中后将直接后台记账"
                            else -> "正在监听支付与账单页面，命中后弹出确认窗"
                        },
                        checked = assistantEnabled,
                        onCheckedChange = { checked ->
                            assistantEnabled = checked
                            config.isEnabled = checked
                            if (checked) {
                                if (runCatching { XiaoAiHookConfig.isAutoBookkeepingEnabled(context) }.getOrDefault(false)) {
                                    XiaoAiHookConfig.setAutoBookkeepingEnabled(context, false)
                                    notify("已开启无障碍自动记账，并停用小爱自动记账接管")
                                } else {
                                    notify("已开启屏幕自动记账")
                                }
                                val hasShizuku = runCatching { ShizukuManager.hasShizukuPermission() }.getOrDefault(false)
                                if (shizukuKeepAlive && hasShizuku) {
                                    activateKeepAlive()
                                } else if (!a11yRunning) {
                                    showAccessibilityDialog = true
                                } else if (!overlayGranted) {
                                    showOverlayPermissionDialog = true
                                }
                            } else {
                                notify("已关闭屏幕自动记账")
                            }
                        },
                    )
                    SwitchPreference(
                        title = "自动记账弹窗显示资产",
                        summary = "在自动记账确认弹窗中显示并选择关联资产账户",
                        checked = assetsEnabled,
                        onCheckedChange = { checked ->
                            assetsEnabled = checked
                            config.isAssetsEnabled = checked
                            notify(if (checked) "已开启资产选择，重启应用后生效" else "已关闭资产选择，重启应用后生效")
                        },
                    )
                    ArrowPreference(
                        title = "系统无障碍服务",
                        modifier = Modifier.preferenceFlashTarget("无障碍服务状态"),
                        summary = if (a11yRunning) "运行中 · 点击前往系统设置" else "未运行 · 点击前往系统设置开启",
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                                .onFailure { notify("无法打开系统无障碍设置") }
                        },
                    )
                    ArrowPreference(
                        title = "悬浮窗权限",
                        modifier = Modifier.preferenceFlashTarget("悬浮窗权限"),
                        summary = if (overlayGranted) "已授予 · 点击前往系统设置" else "未授予 · 命中后将直接后台记账，无法弹出确认窗",
                        onClick = { openOverlaySettings() },
                    )
                }
            }

            CardSection(title = "触发关键词管理") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "用于旧版兜底引擎：当无障碍规则集未命中时，页面出现所选应用的关键词即触发记账。",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            supportedApps.forEach { (pkg, label) ->
                                TallyTagChip(
                                    text = label,
                                    selected = selectedPkg == pkg,
                                    onClick = { selectedPkg = pkg },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TallyTagChip(
                                text = "支出触发词",
                                selected = selectedType == KeywordManager.TYPE_EXPENSE,
                                onClick = { selectedType = KeywordManager.TYPE_EXPENSE },
                            )
                            TallyTagChip(
                                text = "收入触发词",
                                selected = selectedType == KeywordManager.TYPE_INCOME,
                                onClick = { selectedType = KeywordManager.TYPE_INCOME },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TallyOverlayTextField(
                                state = keywordInput,
                                label = "输入触发关键词",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.weight(1f),
                            )
                            TallyTagChip(
                                text = "添加",
                                selected = true,
                                leadingIcon = TallyIcons.Add,
                                onClick = {
                                    val kw = keywordInput.text.toString().trim()
                                    if (kw.isEmpty()) {
                                        notify("请输入关键词")
                                    } else if (kw in currentKeywords) {
                                        notify("该关键词已存在")
                                    } else {
                                        KeywordManager.addKeyword(context, selectedPkg, selectedType, kw)
                                        keywordInput.edit { replace(0, length, "") }
                                        keywordRevision++
                                        notify("已添加：$kw")
                                    }
                                },
                            )
                        }
                        if (currentKeywords.isEmpty()) {
                            Text(
                                text = "该应用暂无关键词，点击上方添加",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                currentKeywords.forEach { kw ->
                                    TallyTagChip(
                                        text = kw,
                                        selected = true,
                                        trailingIcon = TallyIcons.Close,
                                        onClick = {
                                            KeywordManager.removeKeyword(context, selectedPkg, selectedType, kw)
                                            keywordRevision++
                                            notify("已删除：$kw")
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            CardSection(title = "Shizuku 后台保活") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    SwitchPreference(
                        title = "Shizuku 自动保活",
                        summary = shizukuStatus,
                        checked = shizukuKeepAlive,
                        onCheckedChange = { checked ->
                            if (!checked) {
                                shizukuKeepAlive = false
                                assistantSp.edit().putBoolean(KEY_SHIZUKU_KEEP_ALIVE, false).apply()
                                notify("已关闭 Shizuku 自动保活")
                            } else {
                                val available = runCatching { ShizukuManager.isShizukuAvailable() }.getOrDefault(false)
                                if (!available) {
                                    shizukuKeepAlive = false
                                    assistantSp.edit().putBoolean(KEY_SHIZUKU_KEEP_ALIVE, false).apply()
                                    showShizukuGuide = true
                                } else {
                                    val hasPermission = runCatching { ShizukuManager.hasShizukuPermission() }.getOrDefault(false)
                                    if (hasPermission) {
                                        activateKeepAlive()
                                    } else {
                                        shizukuKeepAlive = true
                                        assistantSp.edit().putBoolean(KEY_SHIZUKU_KEEP_ALIVE, true).apply()
                                        try {
                                            ShizukuManager.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                                        } catch (_: Throwable) {
                                        }
                                        notify("请在 Shizuku 弹窗中授予权限，授权后返回本页自动激活")
                                    }
                                }
                            }
                        },
                    )
                    ArrowPreference(
                        title = "打开 Shizuku",
                        summary = "启动 Shizuku 服务或前往官网下载",
                        onClick = { openShizukuApp(context) },
                    )
                }
            }
        }
    }
}

/**
 * 无障碍规则管理（恢复自旧版 MiuixA11yRuleManagerActivity）：
 * 规则集开关、导入/导出/重置、规则增删改、节点点选与沙盒试跑。
 */
@Composable
fun A11yRuleManagerScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    var rules by remember { mutableStateOf(A11yRuleRepository.loadRules(context)) }
    var engineEnabled by remember { mutableStateOf(A11yRuleRepository.isRuleEngineEnabled(context)) }
    var legacyFallback by remember { mutableStateOf(A11yRuleRepository.isLegacyFallbackEnabled(context)) }
    var editingRule by remember { mutableStateOf<A11yRule?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importMerge by remember { mutableStateOf(true) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = A11yRuleRepository.exportRuleSetJson(context)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                notify(if (ok) "规则集已导出为 JSON 文件" else "导出失败")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                        val res = A11yRuleRepository.importRuleSetJson(context, raw, merge = importMerge)
                        if (res.success) A11yRuleRepository.loadRules(context) to res.message
                        else rules to res.message
                    }.getOrNull()
                }
                if (result != null) {
                    rules = result.first
                    notify(result.second)
                } else {
                    notify("读取文件失败")
                }
            }
        }
    }

    val currentEditing = editingRule
    if (currentEditing != null) {
        key(currentEditing.id) {
            A11yRuleEditorScreen(
                initialRule = currentEditing,
                onBack = { editingRule = null },
                onSave = { saved ->
                    rules = A11yRuleRepository.upsertRule(context, saved)
                    notify("已保存规则「${saved.name}」")
                    editingRule = null
                },
                onDelete = { ruleId ->
                    rules = A11yRuleRepository.deleteRule(context, ruleId)
                    notify("已删除规则")
                    editingRule = null
                },
            )
        }
        return
    }

    val clipboard = remember(context) { context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager }

    TallySecondaryScaffold(
        title = "无障碍规则管理",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(
                icon = TallyIcons.Add,
                contentDescription = "新建规则",
                onClick = {
                    editingRule = A11yRule(
                        id = UUID.randomUUID().toString(),
                        name = "",
                        enabled = true,
                        priority = 95,
                        isBuiltIn = false,
                    )
                },
            )
        },
        overlays = {
            TallyDialog(
                show = showExportDialog,
                title = "导出规则集",
                summary = "共 ${rules.size} 条规则，选择导出方式：",
                onDismissRequest = { showExportDialog = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TallyDialogActionButton(
                        text = "复制到剪贴板（JSON 文本）",
                        role = GlassDialogButtonRole.Primary,
                        onClick = {
                            showExportDialog = false
                            val json = A11yRuleRepository.exportRuleSetJson(context)
                            clipboard?.setPrimaryClip(ClipData.newPlainText("柏芸记账_无障碍规则集", json))
                            notify("已复制 ${rules.size} 条规则到剪贴板")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TallyDialogActionButton(
                        text = "导出为本地 .json 文件",
                        onClick = {
                            showExportDialog = false
                            val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(Date())
                            exportLauncher.launch("柏芸记账_无障碍规则集_$ts.json")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TallyDialogActionButton(
                        text = "取消",
                        onClick = { showExportDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            TallyDialog(
                show = showImportDialog,
                title = "导入规则集",
                summary = "可选择合并到现有规则或完全覆盖：",
                onDismissRequest = { showImportDialog = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TallyTagChip(
                            text = "合并导入",
                            selected = importMerge,
                            onClick = { importMerge = true },
                        )
                        TallyTagChip(
                            text = "覆盖导入",
                            selected = !importMerge,
                            onClick = { importMerge = false },
                        )
                    }
                    TallyDialogActionButton(
                        text = "从剪贴板粘贴 JSON",
                        role = GlassDialogButtonRole.Primary,
                        onClick = {
                            showImportDialog = false
                            val clip = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isBlank()) {
                                notify("剪贴板为空")
                            } else {
                                val res = A11yRuleRepository.importRuleSetJson(context, clip, merge = importMerge)
                                if (res.success) {
                                    rules = A11yRuleRepository.loadRules(context)
                                }
                                notify(res.message)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TallyDialogActionButton(
                        text = "选择本地 .json 文件",
                        onClick = {
                            showImportDialog = false
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TallyDialogActionButton(
                        text = "取消",
                        onClick = { showImportDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            TallyConfirmDialog(
                show = showResetConfirm,
                title = "恢复默认规则集",
                summary = "将重置为内置默认规则集，当前自定义规则会被替换（建议先导出备份）。",
                confirmText = "确认恢复",
                destructive = true,
                onDismiss = { showResetConfirm = false },
                onConfirm = {
                    rules = A11yRuleRepository.resetToDefaults(context)
                    notify("已恢复默认规则集")
                },
            )
        },
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CardSection(title = "引擎配置") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    SwitchPreference(
                        title = "启用无障碍规则引擎",
                        modifier = Modifier.preferenceFlashTarget("规则引擎识别"),
                        summary = "按优先级匹配已启用的规则集，命中后自动提取金额/备注/资产/时间",
                        checked = engineEnabled,
                        onCheckedChange = { checked ->
                            engineEnabled = checked
                            A11yRuleRepository.setRuleEngineEnabled(context, checked)
                        },
                    )
                    SwitchPreference(
                        title = "保留内置兜底引擎",
                        summary = "规则集未命中时，自动回退至原有的微信/支付宝内置解析逻辑",
                        checked = legacyFallback,
                        onCheckedChange = { checked ->
                            legacyFallback = checked
                            A11yRuleRepository.setLegacyFallbackEnabled(context, checked)
                        },
                    )
                }
            }

            CardSection(title = "规则集导入与导出") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    ArrowPreference(
                        title = "导出规则集",
                        summary = "支持导出 JSON 文件或复制到剪贴板分享",
                        onClick = { showExportDialog = true },
                    )
                    ArrowPreference(
                        title = "导入规则集",
                        summary = "从 JSON 文件或剪贴板导入（支持合并或覆盖）",
                        onClick = { showImportDialog = true },
                    )
                    ArrowPreference(
                        title = "恢复默认规则集",
                        summary = "重置为应用内置的微信、支付宝、云闪付、美团等默认规则",
                        onClick = { showResetConfirm = true },
                    )
                }
            }

            SmallTitle(text = "规则列表（${rules.count { it.enabled }}/${rules.size} 已启用）")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                rules.forEachIndexed { idx, rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingRule = rule }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = rule.name.ifBlank { "未命名规则" },
                                    style = MiuixTheme.textStyles.headline2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (rule.isBuiltIn) "默认" else "自定义",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = if (rule.isBuiltIn) MiuixTheme.colorScheme.primary else FinanceColors.income,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            (if (rule.isBuiltIn) MiuixTheme.colorScheme.primary else FinanceColors.income)
                                                .copy(alpha = 0.14f),
                                        )
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${rule.packageName.ifBlank { "未设包名" }} · 优先级 ${rule.priority}",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (rule.mustContainTexts.isNotEmpty()) {
                                    "必含：${rule.mustContainTexts.joinToString("、")}"
                                } else {
                                    "页面：${rule.activityContains.ifBlank { "任意页面" }}"
                                },
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { checked ->
                                rules = A11yRuleRepository.upsertRule(context, rule.copy(enabled = checked))
                            },
                        )
                    }
                    if (idx < rules.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun A11yRuleEditorScreen(
    initialRule: A11yRule,
    onBack: () -> Unit,
    onSave: (A11yRule) -> Unit,
    onDelete: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }
    BackHandler(onBack = onBack)

    val snapshots = remember { A11ySnapshotStore.loadSnapshots(context) }
    val nameState = rememberTextFieldState(initialRule.name)
    val packageState = rememberTextFieldState(initialRule.packageName)
    val activityState = rememberTextFieldState(initialRule.activityContains)
    val mustState = rememberTextFieldState(initialRule.mustContainTexts.joinToString(", "))
    val mustNotState = rememberTextFieldState(initialRule.mustNotContainTexts.joinToString(", "))
    val fixedCategoryState = rememberTextFieldState(initialRule.fixedCategory)
    val priorityState = rememberTextFieldState(initialRule.priority.toString())
    val cooldownState = rememberTextFieldState(initialRule.cooldownSeconds.toString())
    var txTypeMode by remember { mutableIntStateOf(initialRule.txTypeMode.coerceIn(0, 2)) }
    var triggerMode by remember { mutableIntStateOf(initialRule.triggerMode.coerceIn(0, 2)) }
    var amountSel by remember { mutableStateOf(initialRule.amountSelector) }
    var remarkSel by remember { mutableStateOf(initialRule.remarkSelector) }
    var assetSel by remember { mutableStateOf(initialRule.assetSelector) }
    var timeSel by remember { mutableStateOf(initialRule.timeSelector) }

    var selectedSnapIdx by remember {
        val matched = snapshots.indexOfFirst { it.packageName == initialRule.packageName }.takeIf { it >= 0 }
        mutableIntStateOf(matched ?: 0)
    }
    var sandboxResult by remember { mutableStateOf<A11yRuleEngine.TestResult?>(null) }
    var showAppPicker by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var nodePickerTarget by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(showAppPicker) {
        if (showAppPicker && installedApps.isEmpty()) {
            installedApps = withContext(Dispatchers.IO) {
                runCatching {
                    val pm = context.packageManager
                    pm.getInstalledApplications(0)
                        .filter { it.packageName != context.packageName && pm.getLaunchIntentForPackage(it.packageName) != null }
                        .map { pm.getApplicationLabel(it).toString() to it.packageName }
                        .sortedBy { it.first }
                }.getOrDefault(emptyList())
            }
        }
    }

    fun buildCurrentRule(): A11yRule {
        val mustList = mustState.text.toString().split(",", "，", "\n").map { it.trim() }.filter { it.isNotEmpty() }
        val notList = mustNotState.text.toString().split(",", "，", "\n").map { it.trim() }.filter { it.isNotEmpty() }
        val pkg = packageState.text.toString().trim()
        return initialRule.copy(
            name = nameState.text.toString().trim().ifBlank { "$pkg 规则" },
            isBuiltIn = false,
            packageName = pkg,
            activityContains = activityState.text.toString().trim(),
            mustContainTexts = mustList,
            mustNotContainTexts = notList,
            txTypeMode = txTypeMode,
            amountSelector = amountSel,
            remarkSelector = remarkSel,
            assetSelector = assetSel,
            timeSelector = timeSel,
            fixedCategory = fixedCategoryState.text.toString().trim(),
            triggerMode = triggerMode,
            priority = priorityState.text.toString().toIntOrNull()?.coerceIn(1, 999) ?: 50,
            cooldownSeconds = cooldownState.text.toString().toIntOrNull()?.coerceIn(1, 60) ?: 5,
        )
    }

    val activeSnapshot = snapshots.getOrNull(selectedSnapIdx)
    val okColor = FinanceColors.income
    val errColor = MiuixTheme.colorScheme.error

    TallySecondaryScaffold(
        title = if (initialRule.name.isBlank()) "新建无障碍规则" else "编辑规则",
        onBack = onBack,
        snackbarHostState = snackbarHostState,
        overlays = {
            TallyBottomSheet(
                show = showAppPicker,
                title = "选择目标应用",
                onDismissRequest = { showAppPicker = false },
            ) { innerPadding ->
                val searchState = rememberTextFieldState()
                val query = searchState.text.toString().trim()
                val filtered = remember(installedApps, query) {
                    if (query.isEmpty()) installedApps else installedApps.filter {
                        it.first.contains(query, ignoreCase = true) || it.second.contains(query, ignoreCase = true)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(innerPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TallyOverlayTextField(
                        state = searchState,
                        label = "搜索应用名或包名",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (filtered.isEmpty()) {
                        Text(
                            text = "未找到应用",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                    filtered.take(80).forEach { (label, pkg) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    packageState.edit { replace(0, length, pkg) }
                                    if (nameState.text.isBlank()) {
                                        nameState.edit { replace(0, length, "$label · 自动记账") }
                                    }
                                    showAppPicker = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = label,
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = pkg,
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }

            val targetField = nodePickerTarget
            TallyBottomSheet(
                show = targetField != null && activeSnapshot != null,
                title = "从快照点选节点",
                onDismissRequest = { nodePickerTarget = null },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(innerPadding),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    activeSnapshot?.nodes?.forEach { node ->
                        RuleNodePickItem(node = node) {
                            val picked = if (node.viewId.isNotBlank()) {
                                FieldSelector(FieldSelector.MODE_VIEW_ID, node.viewId)
                            } else {
                                FieldSelector(FieldSelector.MODE_INDEX, node.index.toString())
                            }
                            when (targetField) {
                                "amount" -> amountSel = picked
                                "remark" -> remarkSel = picked
                                "asset" -> assetSel = picked
                                "time" -> timeSel = picked
                            }
                            nodePickerTarget = null
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }

            TallyConfirmDialog(
                show = showDeleteConfirm,
                title = "删除规则",
                summary = "确认删除规则「${nameState.text.toString().ifBlank { initialRule.name }}」？",
                confirmText = "确认删除",
                destructive = true,
                onDismiss = { showDeleteConfirm = false },
                onConfirm = { onDelete(initialRule.id) },
            )
        },
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CardSection(title = "应用与触发页面") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TallyOverlayTextField(
                            state = nameState,
                            label = "规则名称（如：京东金融支付成功）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TallyOverlayTextField(
                                state = packageState,
                                label = "应用包名（必填）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.weight(1f),
                            )
                            TallyTagChip(
                                text = "选应用",
                                selected = true,
                                onClick = { showAppPicker = true },
                            )
                        }
                        TallyOverlayTextField(
                            state = activityState,
                            label = "页面类名包含（可选，如 PayResultActivity）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TallyOverlayTextField(
                            state = mustState,
                            label = "页面必含文本（多个用逗号隔开，如：支付成功, 完成）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TallyOverlayTextField(
                            state = mustNotState,
                            label = "页面排除文本（可选，防误触）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            CardSection(title = "记账行为") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsDropdownRow(
                            title = "交易类型",
                            items = listOf("支出", "收入", "自动判断（含收款/退款词为收入）"),
                            selectedIndex = txTypeMode.coerceIn(0, 2),
                            onSelectedIndexChange = { txTypeMode = it },
                        )
                        SettingsDropdownRow(
                            title = "触发方式",
                            items = listOf("跟随全局设置", "强制弹出确认窗", "强制静默入库"),
                            selectedIndex = triggerMode.coerceIn(0, 2),
                            onSelectedIndexChange = { triggerMode = it },
                        )
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TallyOverlayTextField(
                                state = fixedCategoryState,
                                label = "固定一级分类（留空则走关键词/向量自动分类）",
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TallyOverlayTextField(
                                    state = priorityState,
                                    label = "优先级（越大越先）",
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                )
                                TallyOverlayTextField(
                                    state = cooldownState,
                                    label = "冷却防抖(秒)",
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            SmallTitle(text = "节点提取配置（除金额外均可选）")
            FieldSelectorCard(
                fieldLabel = "金额（必填）",
                selector = amountSel,
                onChange = { amountSel = it },
                canPickFromSnapshot = activeSnapshot != null,
                onPickNode = { nodePickerTarget = "amount" },
            )
            FieldSelectorCard(
                fieldLabel = "备注 / 商户（可选）",
                selector = remarkSel,
                onChange = { remarkSel = it },
                canPickFromSnapshot = activeSnapshot != null,
                onPickNode = { nodePickerTarget = "remark" },
            )
            FieldSelectorCard(
                fieldLabel = "资产 / 支付方式（可选）",
                selector = assetSel,
                onChange = { assetSel = it },
                canPickFromSnapshot = activeSnapshot != null,
                onPickNode = { nodePickerTarget = "asset" },
            )
            FieldSelectorCard(
                fieldLabel = "交易时间（可选，留空取当前时间）",
                selector = timeSel,
                onChange = { timeSel = it },
                canPickFromSnapshot = activeSnapshot != null,
                onPickNode = { nodePickerTarget = "time" },
            )

            CardSection(title = "沙盒试跑（使用日志中的节点快照）") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (snapshots.isEmpty()) {
                            Text(
                                text = "暂无节点快照：请先在「自动化与小爱」开启「开启节点抓取日志」，切到目标 App 页面后再回来试跑。",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        } else {
                            val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.CHINA) }
                            val snapLabels = remember(snapshots) {
                                snapshots.map { s ->
                                    "${s.appName.ifBlank { s.packageName }} (${fmt.format(Date(s.timestamp))}) · ${s.nodes.size}节点"
                                }
                            }
                            SettingsDropdownRow(
                                title = "测试快照",
                                items = snapLabels,
                                selectedIndex = selectedSnapIdx.coerceIn(0, snapshots.lastIndex),
                                onSelectedIndexChange = {
                                    selectedSnapIdx = it
                                    sandboxResult = null
                                },
                            )
                            TextButton(
                                text = "立即试跑当前规则",
                                colors = primaryTextButtonColors(),
                                onClick = {
                                    val snap = snapshots.getOrNull(selectedSnapIdx)
                                    if (snap != null) {
                                        sandboxResult = A11yRuleEngine.testSingleRule(snap, buildCurrentRule())
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val testRes = sandboxResult
                            if (testRes != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            (if (testRes.matched) okColor else errColor).copy(alpha = 0.14f),
                                        )
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = if (testRes.matched) "✓ 命中成功" else "✗ 未命中：${testRes.reason}",
                                        style = MiuixTheme.textStyles.body2,
                                        fontWeight = FontWeight.Bold,
                                        color = if (testRes.matched) okColor else errColor,
                                    )
                                    val r = testRes.result
                                    if (r != null) {
                                        Text(
                                            text = "类型：${if (r.txType == 1) "收入" else "支出"}   金额：${String.format(Locale.CHINA, "%.2f", r.amount)}",
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "备注：${r.remark.ifBlank { "（未提取）" }}",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        Text(
                                            text = "资产：${r.assetText.ifBlank { "（未提取）" }}   时间：${r.timeRaw.ifBlank { "当前时间" }}",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val built = buildCurrentRule()
                    when {
                        built.packageName.isBlank() -> notify("请填写应用包名")
                        !built.amountSelector.isConfigured() -> notify("请配置金额节点的定位方式")
                        else -> onSave(built)
                    }
                },
                colors = primaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Text("保存规则", style = MiuixTheme.textStyles.button)
            }
            if (initialRule.name.isNotBlank()) {
                TextButton(
                    text = "删除此规则",
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        textColor = MiuixTheme.colorScheme.error,
                    ),
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun FieldSelectorCard(
    fieldLabel: String,
    selector: FieldSelector,
    onChange: (FieldSelector) -> Unit,
    canPickFromSnapshot: Boolean,
    onPickNode: () -> Unit,
) {
    val modeIdx = FieldSelector.ALL_MODES.indexOf(selector.mode).coerceAtLeast(0)
    TallyOverlayCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        cornerRadius = AppCardRadius,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsDropdownRow(
                title = fieldLabel,
                items = FieldSelector.ALL_MODE_LABELS,
                selectedIndex = modeIdx,
                onSelectedIndexChange = { idx ->
                    onChange(selector.copy(mode = FieldSelector.ALL_MODES[idx]))
                },
            )
            if (selector.mode != FieldSelector.MODE_NONE) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val valueHint = when (selector.mode) {
                        FieldSelector.MODE_VIEW_ID -> "节点 ID（如 com.tencent.mm:id/xxx 或后缀）"
                        FieldSelector.MODE_ANCHOR_NEXT -> "锚点文本（如：付款方式 / 商品说明）"
                        FieldSelector.MODE_REGEX -> "正则表达式（括号第1组为提取值）"
                        FieldSelector.MODE_INDEX -> "节点序号（如 4）"
                        else -> ""
                    }
                    val valueState = rememberTextFieldState(selector.value)
                    LaunchedEffect(selector.value) {
                        if (valueState.text.toString() != selector.value) {
                            valueState.edit { replace(0, length, selector.value) }
                        }
                    }
                    LaunchedEffect(valueState.text) {
                        val text = valueState.text.toString()
                        if (text != selector.value) onChange(selector.copy(value = text))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TallyOverlayTextField(
                            state = valueState,
                            label = valueHint,
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.weight(1f),
                        )
                        if (canPickFromSnapshot) {
                            TallyTagChip(
                                text = "点选",
                                selected = true,
                                onClick = onPickNode,
                            )
                        }
                    }
                    if (selector.mode == FieldSelector.MODE_ANCHOR_NEXT) {
                        val offsetState = rememberTextFieldState(selector.offset.toString())
                        LaunchedEffect(selector.offset) {
                            if (offsetState.text.toString() != selector.offset.toString()) {
                                offsetState.edit { replace(0, length, selector.offset.toString()) }
                            }
                        }
                        LaunchedEffect(offsetState.text) {
                            val v = offsetState.text.toString().filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 15) ?: 1
                            if (v != selector.offset) onChange(selector.copy(offset = v))
                        }
                        TallyOverlayTextField(
                            state = offsetState,
                            label = "锚点后第几个非空节点（默认 1）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val extractState = rememberTextFieldState(selector.extractRegex)
                    LaunchedEffect(selector.extractRegex) {
                        if (extractState.text.toString() != selector.extractRegex) {
                            extractState.edit { replace(0, length, selector.extractRegex) }
                        }
                    }
                    LaunchedEffect(extractState.text) {
                        val text = extractState.text.toString()
                        if (text != selector.extractRegex) onChange(selector.copy(extractRegex = text))
                    }
                    TallyOverlayTextField(
                        state = extractState,
                        label = "二次清洗正则（可选，留空保留原文）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleNodePickItem(node: CapturedNode, onClick: () -> Unit) {
    val shortId = node.viewId.substringAfter(":id/", node.viewId)
    TallyOverlayCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onClick,
    ) {
        Text(
            text = "#${node.index}  ${node.displayText.ifBlank { "(无文本)" }}",
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (shortId.isNotBlank() || node.className.isNotBlank()) {
            Text(
                text = listOfNotNull(
                    shortId.takeIf { it.isNotBlank() }?.let { "id: $it" },
                    node.className.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 自动资产关联规则（恢复自旧版 AutoAssetActivity）：
 * 无障碍自动记账时按 应用包名 + 页面关键词 精确匹配资产账户。
 */
@Composable
fun AutoAssetRulesScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    val appMap = remember { KeywordManager.getSupportedApps() }
    val appEntries = remember { appMap.entries.map { it.key to it.value }.sortedBy { it.second } }

    var autoEnabled by remember { mutableStateOf(AutoAssetManager.isEnabled(context)) }
    var rules by remember { mutableStateOf(AutoAssetManager.getRules(context)) }
    var assets by remember { mutableStateOf<List<AssetAccount>>(emptyList()) }
    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AutoAssetManager.AssetRule?>(null) }
    var pendingDelete by remember { mutableStateOf<AutoAssetManager.AssetRule?>(null) }

    val assetNameMap = remember(assets) { assets.associate { it.id to (it.name ?: "账户#${it.id}") } }
    val sortedRules = remember(rules) {
        rules.sortedWith(compareBy({ appMap[it.packageName] ?: it.packageName }, { it.keyword }, { it.assetId }))
    }

    LaunchedEffect(Unit) {
        assets = withContext(Dispatchers.IO) {
            runCatching {
                val db = AppDatabase.getDatabase(context.applicationContext)
                buildList {
                    db.assetAccountDao().getAssetsByTypeSync(0)?.let(::addAll)
                    db.assetAccountDao().getAssetsByTypeSync(1)?.let(::addAll)
                }
            }.getOrDefault(emptyList())
        }
    }

    val currentDelete = pendingDelete

    TallySecondaryScaffold(
        title = "自动资产关联",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        actions = {
            SecondaryTopBarIcon(
                icon = TallyIcons.Add,
                contentDescription = "新增规则",
                onClick = {
                    if (assets.isEmpty()) {
                        notify("暂无可用资产账户")
                    } else {
                        editingRule = null
                        showEditor = true
                    }
                },
            )
        },
        overlays = {
            TallyConfirmDialog(
                show = currentDelete != null,
                title = "删除关联规则",
                summary = currentDelete?.let { rule ->
                    val appLabel = appMap[rule.packageName] ?: rule.packageName
                    val assetLabel = assetNameMap[rule.assetId] ?: "账户#${rule.assetId}"
                    "确定删除「$appLabel · ${rule.keyword}」→ $assetLabel 吗？"
                }.orEmpty(),
                confirmText = "删除",
                destructive = true,
                onDismiss = { pendingDelete = null },
                onConfirm = {
                    val target = pendingDelete ?: return@TallyConfirmDialog
                    AutoAssetManager.removeRule(context, target)
                    rules = AutoAssetManager.getRules(context)
                    notify("已删除关联规则")
                },
            )
            TallyBottomSheet(
                show = showEditor,
                title = if (editingRule == null) "新增关联规则" else "编辑关联规则",
                onDismissRequest = { showEditor = false },
            ) { innerPadding ->
                key(editingRule, showEditor) {
                    val initial = editingRule
                    var selectedPkg by remember { mutableStateOf(initial?.packageName ?: appEntries.firstOrNull()?.first.orEmpty()) }
                    var selectedAssetId by remember { mutableIntStateOf(initial?.assetId ?: assets.firstOrNull()?.id ?: 0) }
                    val keywordState = rememberTextFieldState(initial?.keyword.orEmpty())
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(innerPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "选择应用",
                            style = MiuixTheme.textStyles.headline2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            appEntries.forEach { (pkg, label) ->
                                TallyTagChip(
                                    text = label,
                                    selected = selectedPkg == pkg,
                                    onClick = { selectedPkg = pkg },
                                )
                            }
                        }
                        Text(
                            text = "触发关键词",
                            style = MiuixTheme.textStyles.headline2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        TallyOverlayTextField(
                            state = keywordState,
                            label = "页面出现该关键词时自动关联账户",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "关联资产账户",
                            style = MiuixTheme.textStyles.headline2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        if (assets.isEmpty()) {
                            Text(
                                text = "暂无可用资产账户，请先在资产页添加账户",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                assets.forEach { asset ->
                                    TallyTagChip(
                                        text = asset.name ?: "账户#${asset.id}",
                                        selected = selectedAssetId == asset.id,
                                        onClick = { selectedAssetId = asset.id },
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextButton(
                                text = "取消",
                                onClick = { showEditor = false },
                                colors = ButtonDefaults.textButtonColors(),
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                text = "保存",
                                colors = primaryTextButtonColors(),
                                onClick = {
                                    val keyword = keywordState.text.toString().trim()
                                    when {
                                        selectedPkg.isBlank() -> notify("请选择应用")
                                        keyword.isEmpty() -> notify("请输入关键词")
                                        selectedAssetId <= 0 -> notify("请选择关联资产账户")
                                        else -> {
                                            if (initial != null) AutoAssetManager.removeRule(context, initial)
                                            AutoAssetManager.addRule(context, AutoAssetManager.AssetRule(selectedPkg, keyword, selectedAssetId))
                                            rules = AutoAssetManager.getRules(context)
                                            showEditor = false
                                            notify(if (initial != null) "规则已更新" else "规则已添加")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.navigationBarsPadding().height(16.dp))
                    }
                }
            }
        },
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CardSection(title = "常规设置") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                    SwitchPreference(
                        title = "自动资产关联",
                        modifier = Modifier.preferenceFlashTarget("自动关联资产账户"),
                        summary = "无障碍自动记账时根据应用与关键词匹配对应账户，未命中时使用默认资产",
                        checked = autoEnabled,
                        onCheckedChange = { checked ->
                            autoEnabled = checked
                            AutoAssetManager.setEnabled(context, checked)
                            notify(if (checked) "已开启自动资产关联" else "已关闭自动资产关联")
                        },
                    )
                }
            }

            SmallTitle(text = "自动关联规则（${sortedRules.size}）")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                if (sortedRules.isEmpty()) {
                    Text(
                        text = "暂无关联规则，点击右上角 + 添加",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(20.dp),
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        sortedRules.forEachIndexed { idx, rule ->
                            val appLabel = appMap[rule.packageName] ?: rule.packageName
                            val assetLabel = assetNameMap[rule.assetId] ?: "账户#${rule.assetId}"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editingRule = rule
                                        showEditor = true
                                    }
                                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$appLabel · ${rule.keyword}",
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "关联账户：$assetLabel",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { pendingDelete = rule }) {
                                    Icon(
                                        imageVector = TallyIcons.Delete,
                                        contentDescription = "删除规则",
                                        tint = MiuixTheme.colorScheme.error,
                                    )
                                }
                            }
                            if (idx < sortedRules.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
