package com.example.budgetapp.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ai.AiAccountingClient
import com.example.budgetapp.ai.AiChatHistoryManager
import com.example.budgetapp.ai.AiConfig
import com.example.budgetapp.ai.AiModelProfile
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.util.PromptManager
import com.example.budgetapp.util.ScreenshotAutoSaveManager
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * AI 记账模型、接口、提示词与配置预设管理页面。
 */
@Composable
fun AiSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    onOpenAiGuide: () -> Unit = {},
    onOpenAiCategoryRules: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    val initial = remember { AiConfig.load(context) }
    var enabled by remember { mutableStateOf(initial.enabled) }
    var saveHistory by remember { mutableStateOf(AiChatHistoryManager.isSaveHistoryEnabled(context)) }
    var showPresets by remember { mutableStateOf(AiConfig.isShowPresetQuestionsEnabled(context)) }
    var silentRecord by remember { mutableStateOf(AiConfig.isSilentAiRecordingEnabled(context)) }
    val screenshotAutoSaveManager = remember { ScreenshotAutoSaveManager(context) }
    var screenshotAutoSave by remember { mutableStateOf(screenshotAutoSaveManager.isEnabled()) }

    val baseUrlState = rememberTextFieldState(initial.baseUrl.orEmpty())
    val apiKeyState = rememberTextFieldState(initial.apiKey.orEmpty())
    val textModelState = rememberTextFieldState(initial.textModel.orEmpty())
    val visionModelState = rememberTextFieldState(initial.visionModel.orEmpty())
    val audioModelState = rememberTextFieldState(initial.audioModel.orEmpty())
    val textBaseUrlState = rememberTextFieldState(initial.textBaseUrl.orEmpty())
    val textApiKeyState = rememberTextFieldState(initial.textApiKey.orEmpty())
    val visionBaseUrlState = rememberTextFieldState(initial.visionBaseUrl.orEmpty())
    val visionApiKeyState = rememberTextFieldState(initial.visionApiKey.orEmpty())
    val audioBaseUrlState = rememberTextFieldState(initial.audioBaseUrl.orEmpty())
    val audioApiKeyState = rememberTextFieldState(initial.audioApiKey.orEmpty())

    var isTesting by remember { mutableStateOf(false) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var showPromptSheet by remember { mutableStateOf(false) }
    var hasCustomPrompt by remember { mutableStateOf(PromptManager.hasCustomPrompt(context)) }
    val promptState = rememberTextFieldState(PromptManager.getCustomPrompt(context).orEmpty())
    val profiles = remember { mutableStateListOf<AiModelProfile>().apply { addAll(AiModelProfile.loadProfiles(context)) } }

    val importPromptLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (text != null) {
                promptState.edit { replace(0, length, text) }
                notify("已导入提示词文件")
            } else {
                notify("读取提示词文件失败")
            }
        }
    }
    val exportPromptLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                        it.write(promptState.text.toString())
                    } ?: error("无法写入")
                }.isSuccess
            }
            notify(if (ok) "提示词已导出" else "导出提示词失败")
        }
    }

    fun saveConfig(): AiConfig {
        val cfg = AiConfig.load(context)
        cfg.enabled = enabled
        cfg.baseUrl = baseUrlState.text.toString().trim()
        cfg.apiKey = apiKeyState.text.toString().trim()
        cfg.textBaseUrl = textBaseUrlState.text.toString().trim()
        cfg.textApiKey = textApiKeyState.text.toString().trim()
        cfg.visionBaseUrl = visionBaseUrlState.text.toString().trim()
        cfg.visionApiKey = visionApiKeyState.text.toString().trim()
        cfg.audioBaseUrl = audioBaseUrlState.text.toString().trim()
        cfg.audioApiKey = audioApiKeyState.text.toString().trim()
        cfg.textModel = textModelState.text.toString().trim()
        cfg.visionModel = visionModelState.text.toString().trim()
        cfg.audioModel = audioModelState.text.toString().trim()
        cfg.save(context)
        return cfg
    }

    TallySecondaryScaffold(
        title = "AI 模型与提示词",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        overlays = {
            TallyBottomSheet(
                show = showPromptSheet,
                title = "自定义提示词",
                onDismissRequest = { showPromptSheet = false },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(innerPadding)
                ) {
                    TallyOverlayTextField(
                        state = promptState,
                        label = "输入附加提示词规则",
                        useLabelAsPlaceholder = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "当前 ${promptState.text.length} 字 · 建议不少于 50 字，留空保存将恢复默认提示词",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "提示词会在系统默认规则基础上追加，请保留账单 JSON 字段与格式要求，避免模型输出无法解析。",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(
                            text = "导入 .txt",
                            onClick = { importPromptLauncher.launch(arrayOf("text/plain", "*/*")) },
                            colors = ButtonDefaults.textButtonColors(),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "导出 .txt",
                            onClick = { exportPromptLauncher.launch("tally_prompt.txt") },
                            colors = ButtonDefaults.textButtonColors(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(
                            text = "恢复默认",
                            onClick = {
                                PromptManager.clearCustomPrompt(context)
                                promptState.edit { replace(0, length, "") }
                                hasCustomPrompt = false
                                showPromptSheet = false
                                notify("已恢复默认提示词")
                            },
                            colors = ButtonDefaults.textButtonColors(),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val cleaned = promptState.text.toString().trim()
                                if (cleaned.isEmpty()) {
                                    PromptManager.clearCustomPrompt(context)
                                    hasCustomPrompt = false
                                    notify("内容为空，已恢复默认提示词")
                                } else {
                                    PromptManager.saveCustomPrompt(context, cleaned)
                                    hasCustomPrompt = true
                                    notify("已保存自定义提示词")
                                }
                                showPromptSheet = false
                            },
                            colors = primaryButtonColors(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("保存", style = MiuixTheme.textStyles.button)
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }
        },
    ) { _ ->
        CardSection(title = "基础开关") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                SwitchPreference(
                    title = "启用 AI 智能记账",
                    modifier = Modifier.preferenceFlashTarget("启用 AI 记账助手"),
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        saveConfig()
                    },
                )
                SwitchPreference(
                    title = "保存对话历史",
                    modifier = Modifier.preferenceFlashTarget("保存对话历史"),
                    checked = saveHistory,
                    onCheckedChange = {
                        saveHistory = it
                        AiChatHistoryManager.setSaveHistoryEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "显示预设快捷提问",
                    modifier = Modifier.preferenceFlashTarget("显示预设提问"),
                    checked = showPresets,
                    onCheckedChange = {
                        showPresets = it
                        AiConfig.setShowPresetQuestionsEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "AI 识别静默入账",
                    modifier = Modifier.preferenceFlashTarget("静默记账模式"),
                    summary = "跳过二次确认，识别完成后直接记入账本",
                    checked = silentRecord,
                    onCheckedChange = {
                        silentRecord = it
                        AiConfig.setSilentAiRecordingEnabled(context, it)
                    },
                )
                SwitchPreference(
                    title = "截图自动保存为照片备注",
                    modifier = Modifier.preferenceFlashTarget("截图自动保存为照片备注"),
                    summary = "需先在「照片备注与备份」中启用备份并设置目录",
                    checked = screenshotAutoSave,
                    onCheckedChange = {
                        screenshotAutoSave = it
                        screenshotAutoSaveManager.setEnabled(it)
                        notify(if (it) "已开启截图自动保存" else "已关闭截图自动保存")
                    },
                )
            }
        }

        CardSection(title = "接口与模型（OpenAI 兼容）") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .preferenceFlashTarget("API 接口与模型配置"),
                cornerRadius = AppCardRadius,
            ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TallyOverlayTextField(
                    state = baseUrlState,
                    label = "Base URL（如 https://api.openai.com/v1）",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                TallyOverlayTextField(
                    state = apiKeyState,
                    label = "API Key",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    outputTransformation = OutputTransformation {
                        if (length > 0) replace(0, length, "•".repeat(length))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TallyOverlayTextField(
                    state = textModelState,
                    label = "文本模型（如 gpt-4o-mini / deepseek-chat）",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                TallyOverlayTextField(
                    state = visionModelState,
                    label = "视觉模型（可选，用于截图识单）",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                TallyOverlayTextField(
                    state = audioModelState,
                    label = "语音模型（可选，用于语音转文字）",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            saveConfig()
                            notify("已保存 AI 配置")
                        },
                        colors = primaryButtonColors(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("保存配置", style = MiuixTheme.textStyles.button)
                    }
                    Button(
                        onClick = {
                            val cfg = saveConfig()
                            scope.launch {
                                isTesting = true
                                testResultText = "正在测试连通性..."
                                val res = withContext(Dispatchers.IO) {
                                    runCatching { AiAccountingClient().apply { setConfig(cfg) }.testConfiguration(context) }
                                }
                                isTesting = false
                                res.onSuccess { tr ->
                                    testResultText = tr.summary()
                                    notify(if (tr.textOk) "连接成功" else "连接未通过，请查看详情")
                                }.onFailure { err ->
                                    testResultText = "测试失败：${err.message}"
                                    notify("测试失败")
                                }
                            }
                        },
                        enabled = !isTesting,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isTesting) "测试中..." else "测试连接", style = MiuixTheme.textStyles.button)
                    }
                }
                if (testResultText != null) {
                    Text(
                        text = testResultText.orEmpty(),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        }

        CardSection(title = "高级：独立接口覆写（可选）") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "留空则使用上方共享的 Base URL / API Key；可为视觉、音频模型单独指定网关与密钥。",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    TallyOverlayTextField(state = textBaseUrlState, label = "文本 Base URL 覆写", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
                    TallyOverlayTextField(
                        state = textApiKeyState,
                        label = "文本 API Key 覆写",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        outputTransformation = OutputTransformation {
                            if (length > 0) replace(0, length, "•".repeat(length))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TallyOverlayTextField(state = visionBaseUrlState, label = "视觉 Base URL 覆写", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
                    TallyOverlayTextField(
                        state = visionApiKeyState,
                        label = "视觉 API Key 覆写",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        outputTransformation = OutputTransformation {
                            if (length > 0) replace(0, length, "•".repeat(length))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TallyOverlayTextField(state = audioBaseUrlState, label = "音频 Base URL 覆写", useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
                    TallyOverlayTextField(
                        state = audioApiKeyState,
                        label = "音频 API Key 覆写",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        outputTransformation = OutputTransformation {
                            if (length > 0) replace(0, length, "•".repeat(length))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        CardSection(title = "自定义提示词") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                ArrowPreference(
                    title = "编辑自定义 System Prompt",
                    modifier = Modifier.preferenceFlashTarget("自定义提示词"),
                    summary = if (hasCustomPrompt) "已启用自定义提示词" else "使用系统默认提示词",
                    onClick = {
                        promptState.edit { replace(0, length, PromptManager.getCustomPrompt(context).orEmpty()) }
                        showPromptSheet = true
                    },
                )
            }
        }

        CardSection(title = "AI 规则与帮助") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                ArrowPreference(
                    title = "AI 分类关键字规则",
                    modifier = Modifier.preferenceFlashTarget("AI 分类关键字规则"),
                    summary = "按备注关键字强制匹配分类与二级分类",
                    onClick = onOpenAiCategoryRules,
                )
                ArrowPreference(
                    title = "AI 记账使用指南",
                    modifier = Modifier.preferenceFlashTarget("AI 记账使用指南"),
                    summary = "配置步骤、兼容平台与常见问题",
                    onClick = onOpenAiGuide,
                )
            }
        }

        if (profiles.isNotEmpty()) {
            CardSection(title = "已保存的模型预设") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    cornerRadius = AppCardRadius,
                ) {
                profiles.forEachIndexed { idx, p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name ?: p.modelName ?: "预设", style = MiuixTheme.textStyles.headline2)
                            Text(
                                text = "${p.type ?: "text"} · ${p.modelName.orEmpty()}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        TallyTagChip(
                            text = "应用",
                            selected = true,
                            onClick = {
                                if (!p.baseUrl.isNullOrBlank()) baseUrlState.edit { replace(0, length, p.baseUrl) }
                                if (!p.apiKey.isNullOrBlank()) apiKeyState.edit { replace(0, length, p.apiKey) }
                                when (p.type) {
                                    "vision" -> visionModelState.edit { replace(0, length, p.modelName.orEmpty()) }
                                    "audio" -> audioModelState.edit { replace(0, length, p.modelName.orEmpty()) }
                                    else -> textModelState.edit { replace(0, length, p.modelName.orEmpty()) }
                                }
                                saveConfig()
                                notify("已应用预设「${p.name ?: p.modelName ?: "预设"}」")
                            },
                        )
                        IconButton(
                            onClick = {
                                AiModelProfile.deleteProfile(context, p.id)
                                profiles.remove(p)
                            },
                        ) {
                            Icon(
                                imageVector = TallyIcons.Delete,
                                contentDescription = "删除预设",
                                tint = MiuixTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (idx < profiles.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
                }
            }
        }
    }
}
