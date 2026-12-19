package com.example.budgetapp.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.budgetapp.ui.appearance.AppFonts
import com.example.budgetapp.ui.appearance.FontDownloads
import com.example.budgetapp.ui.appearance.TallyAppearance
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyDialog
import com.example.budgetapp.ui.components.TallyDialogActionButton
import com.example.budgetapp.ui.components.TallyDialogActionRow
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 当前字体来源的中文名称，供设置页摘要使用。 */
fun fontChoiceName(choice: Int): String = when (choice) {
    AppFonts.DOWNLOADED_SERIF -> "梦源宋体 Full VF"
    AppFonts.CUSTOM -> "自定义字体"
    else -> "跟随系统"
}

private fun standardWeightName(weight: Int): String = when (weight) {
    100 -> "极细"
    200 -> "特细"
    300 -> "细体"
    400 -> "常规"
    500 -> "中等"
    600 -> "半粗"
    700 -> "粗体"
    800 -> "特粗"
    900 -> "黑体"
    else -> "自定义"
}

/**
 * 字体设置子页（对齐星愿 FontSettingsPage）：
 * - 字体预览卡
 * - 系统字体 / 梦源宋体 Full VF（约 60MB，前台服务下载）/ 自定义字体导入
 * - 生效范围（全部 / 仅标题 / 仅正文）
 * - 可变字体字重滑块（支持点击精确输入 100–900）
 */
@Composable
fun FontSettingsScreen(
    appearance: TallyAppearance,
    onUpdateAppearance: (TallyAppearance) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val fontRevision by AppFonts.revision.collectAsState()
    val download by FontDownloads.state.collectAsState()
    val downloadHidden by FontDownloads.dialogHidden.collectAsState()
    val downloading = download is FontDownloads.State.Running
    val downloadProgress = (download as? FontDownloads.State.Running)?.progress ?: 0f
    val downloadFailed = download is FontDownloads.State.Failed
    val serifReady = remember(download, fontRevision) { AppFonts.serifDownloaded(context) }

    val choice = appearance.fontChoice
    val fontScope = appearance.fontScope

    var importError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSerifDownload by remember { mutableStateOf(false) }
    var serifDownloadMb by remember { mutableStateOf(AppFonts.SERIF_DOWNLOAD_MB) }

    fun notify(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) }
    }

    LaunchedEffect(download) {
        when (download) {
            FontDownloads.State.Cancelled -> {
                if (!AppFonts.serifDownloaded(context) && choice == AppFonts.DOWNLOADED_SERIF) {
                    onUpdateAppearance(appearance.copy(fontChoice = AppFonts.FOLLOW_SYSTEM))
                }
                FontDownloads.reset()
            }

            FontDownloads.State.Done -> {
                FontDownloads.reset()
                notify("梦源宋体已下载完成")
            }

            else -> Unit
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        FontDownloads.start(context)
    }
    fun startSerifDownload() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            FontDownloads.start(context)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                AppFonts.importCustom(context, uri)
                val imported = AppFonts.customFile(context)
                val single = AppFonts.isSingleWeight(imported)
                onUpdateAppearance(
                    appearance.copy(
                        fontChoice = AppFonts.CUSTOM,
                        fontWeight = if (single) AppFonts.DEFAULT_WEIGHT else appearance.fontWeight,
                    ),
                )
                if (single) {
                    notify("该字体仅包含单一字重，已跳过字重调整")
                } else if (AppFonts.lacksUiWeights(imported, appearance.fontWeight)) {
                    notify("该字体缺少部分常用字重，系统将自动合成")
                }
            } catch (_: AppFonts.FontTooLarge) {
                importError = "字体文件过大（上限 128 MB）"
            } catch (_: Exception) {
                importError = "无法读取该字体文件，请选择有效的 TTF/OTF 字体"
            }
        }
    }

    fun selectFont(index: Int) {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
        when (index) {
            AppFonts.DOWNLOADED_SERIF -> {
                if (serifReady || downloading) {
                    onUpdateAppearance(appearance.copy(fontChoice = AppFonts.DOWNLOADED_SERIF))
                } else {
                    serifDownloadMb = AppFonts.serifDownloadMb(context)
                    confirmSerifDownload = true
                }
            }

            AppFonts.CUSTOM -> {
                picker.launch(arrayOf("*/*"))
            }

            else -> {
                onUpdateAppearance(appearance.copy(fontChoice = AppFonts.FOLLOW_SYSTEM))
            }
        }
    }

    val weightRange = remember(choice, fontRevision) { AppFonts.weightRange(context, choice) }
    val weightEnabled = weightRange != null
    val sliderRange = weightRange ?: (AppFonts.MIN_WEIGHT..AppFonts.MAX_WEIGHT)
    val sliderWeight = appearance.fontWeight.coerceIn(sliderRange)
    val defaultWeight = AppFonts.DEFAULT_WEIGHT.coerceIn(sliderRange)
    val weightInstances = remember(choice, fontRevision) {
        if (choice == AppFonts.CUSTOM) AppFonts.customWeightInstances(AppFonts.customFile(context)) else emptyList()
    }
    var weightDraft by remember { mutableFloatStateOf(sliderWeight.toFloat()) }
    var weightDragging by remember { mutableStateOf(false) }
    LaunchedEffect(sliderWeight, weightDragging) {
        if (!weightDragging) weightDraft = sliderWeight.toFloat()
    }
    val draftWeight = weightDraft.roundToInt().coerceIn(sliderRange)
    val weightKeyPoints = remember(choice, weightRange, weightInstances) {
        when {
            weightRange == null -> emptyList()
            choice == AppFonts.DOWNLOADED_SERIF -> listOf(400f, 500f, 700f, 900f)
            weightInstances.isNotEmpty() -> (
                weightInstances.map { it.weight } + listOf(weightRange.first, weightRange.last)
                ).distinct().sorted().map { it.toFloat() }

            else -> (
                listOf(weightRange.first) + (100..900 step 100).filter { it in weightRange } + listOf(weightRange.last)
                ).distinct().sorted().map { it.toFloat() }
        }
    }
    val weightDescription = when {
        !weightEnabled -> null
        choice == AppFonts.CUSTOM -> AppFonts.weightInstanceName(weightInstances, draftWeight)
            ?: standardWeightName(AppFonts.nearestStandardWeight(choice, draftWeight))

        else -> standardWeightName(AppFonts.nearestStandardWeight(choice, draftWeight))
    }
    var weightDialog by rememberSaveable { mutableStateOf(false) }
    var weightHoldDown by rememberSaveable { mutableStateOf(false) }
    val weightInput = rememberTextFieldState()

    val fontItems = remember { listOf("跟随系统", "梦源宋体 Full VF", "自定义字体") }
    val scopeItems = remember { listOf("全部生效", "仅标题生效", "仅正文生效") }

    TallySecondaryScaffold(
        title = "字体",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        horizontalPadding = 12.dp,
        overlays = {
            TallyDialog(
                show = (downloading || downloadFailed) && !downloadHidden,
                title = if (downloadFailed) "字体下载失败" else "正在下载梦源宋体",
                onDismissRequest = { if (downloadFailed) FontDownloads.reset() },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (downloadFailed) {
                            "网络异常或字体文件校验失败，请稍后重试。"
                        } else {
                            "下载进度 ${(downloadProgress * 100).toInt()}%"
                        },
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (!downloadFailed) {
                        LinearProgressIndicator(
                            progress = downloadProgress.coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    TallyDialogActionRow {
                        if (downloadFailed) {
                            TallyDialogActionButton(
                                text = "暂不",
                                onClick = {
                                    FontDownloads.reset()
                                    onUpdateAppearance(appearance.copy(fontChoice = AppFonts.FOLLOW_SYSTEM))
                                },
                                role = GlassDialogButtonRole.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            TallyDialogActionButton(
                                text = "重试",
                                onClick = { startSerifDownload() },
                                role = GlassDialogButtonRole.Primary,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            TallyDialogActionButton(
                                text = "取消",
                                onClick = {
                                    FontDownloads.cancel(context)
                                    onUpdateAppearance(appearance.copy(fontChoice = AppFonts.FOLLOW_SYSTEM))
                                },
                                role = GlassDialogButtonRole.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            TallyDialogActionButton(
                                text = "后台下载",
                                onClick = {
                                    FontDownloads.hideDialog()
                                    notify("已转入后台下载，可在通知栏查看进度")
                                },
                                role = GlassDialogButtonRole.Primary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            TallyConfirmDialog(
                show = confirmSerifDownload,
                title = "下载梦源宋体 Full VF",
                summary = "首次使用梦源宋体需下载约 ${serifDownloadMb} MB 的可变字体文件，下载完成后自动生效。",
                confirmText = "下载",
                onDismiss = { confirmSerifDownload = false },
                onConfirm = {
                    onUpdateAppearance(appearance.copy(fontChoice = AppFonts.DOWNLOADED_SERIF))
                    startSerifDownload()
                },
            )

            TallyConfirmDialog(
                show = confirmDelete,
                title = "删除已下载的梦源宋体",
                summary = "删除后将释放约 ${AppFonts.SERIF_DOWNLOAD_MB} MB 存储空间，下次使用需重新下载。",
                confirmText = "删除",
                destructive = true,
                onDismiss = { confirmDelete = false },
                onConfirm = {
                    AppFonts.deleteSerif(context)
                    if (appearance.fontChoice == AppFonts.DOWNLOADED_SERIF) {
                        onUpdateAppearance(appearance.copy(fontChoice = AppFonts.FOLLOW_SYSTEM))
                    }
                },
            )

            TallyDialog(
                show = importError != null,
                title = "导入字体失败",
                summary = importError.orEmpty(),
                onDismissRequest = { importError = null },
            ) {
                TallyDialogActionRow {
                    TallyDialogActionButton(
                        text = "确定",
                        onClick = { importError = null },
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            TallyDialog(
                show = weightEnabled && weightDialog,
                title = "字体粗细",
                summary = "默认 $defaultWeight，可选范围 ${sliderRange.first}–${sliderRange.last}",
                onDismissRequest = { weightDialog = false },
                onDismissFinished = { weightHoldDown = false },
            ) {
                TallyOverlayTextField(
                    state = weightInput,
                    inputTransformation = InputTransformation {
                        val text = asCharSequence()
                        if (text.length > 3 || !text.all { it.isDigit() }) revertAllChanges()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    label = "字重数值（100–900）",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                TallyDialogActionRow {
                    TallyDialogActionButton(
                        text = "取消",
                        onClick = { weightDialog = false },
                        role = GlassDialogButtonRole.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    TallyDialogActionButton(
                        text = "确定",
                        onClick = {
                            val weight = AppFonts.normalizeWeight(
                                weightInput.text.toString().toIntOrNull() ?: AppFonts.DEFAULT_WEIGHT,
                            ).coerceIn(sliderRange)
                            weightDraft = weight.toFloat()
                            if (weight != appearance.fontWeight) {
                                onUpdateAppearance(appearance.copy(fontWeight = weight))
                            }
                            weightDialog = false
                        },
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FontPreviewCard()

            TallyOverlayCard(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                SettingsDropdownRow(
                    title = "字体选择",
                    modifier = Modifier.preferenceFlashTarget("字体选择"),
                    summary = when {
                        downloading -> "梦源宋体下载中 ${(downloadProgress * 100).toInt()}%"
                        choice == AppFonts.DOWNLOADED_SERIF && !serifReady -> "梦源宋体尚未下载完整，点击下载"
                        choice == AppFonts.FOLLOW_SYSTEM -> "使用系统默认字体"
                        else -> "当前：${fontChoiceName(choice)}"
                    },
                    items = fontItems,
                    selectedIndex = choice.coerceIn(0, fontItems.lastIndex),
                    onSelectedIndexChange = ::selectFont,
                )
                AnimatedVisibility(
                    visible = choice != AppFonts.FOLLOW_SYSTEM,
                    enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                    exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                ) {
                    Column {
                        SettingsDropdownRow(
                            title = "字体生效范围",
                            modifier = Modifier.preferenceFlashTarget("字体生效范围"),
                            summary = "选择自定义字体应用到标题还是正文",
                            items = scopeItems,
                            selectedIndex = fontScope.coerceIn(0, scopeItems.lastIndex),
                            onSelectedIndexChange = { onUpdateAppearance(appearance.copy(fontScope = it)) },
                        )
                        if (choice == AppFonts.CUSTOM) {
                            ArrowPreference(
                                title = "重新选择自定义字体",
                                modifier = Modifier.preferenceFlashTarget("自定义字体"),
                                summary = "从本地选择新的 TTF / OTF 字体文件",
                                onClick = { picker.launch(arrayOf("*/*")) },
                            )
                        }
                        if (serifReady) {
                            ArrowPreference(
                                title = "删除已下载的梦源宋体",
                                modifier = Modifier.preferenceFlashTarget("删除已下载的梦源宋体"),
                                summary = "释放约 ${AppFonts.SERIF_DOWNLOAD_MB} MB 存储空间",
                                onClick = { confirmDelete = true },
                            )
                        }
                    }
                }
                SliderPreference(
                    title = "字体粗细",
                    modifier = Modifier.preferenceFlashTarget("字体粗细"),
                    summary = when {
                        choice == AppFonts.FOLLOW_SYSTEM -> "选择自定义或下载字体后可调整字重"
                        choice == AppFonts.DOWNLOADED_SERIF && !serifReady ->
                            if (downloading) "下载完成后可调节字重" else "请先下载字体后再调节字重"
                        !weightEnabled -> "当前字体仅包含单一字重，无法调节粗细"
                        else -> "拖动滑块或点击输入 100–900 的精确字重"
                    },
                    valueText = if (!weightEnabled || weightDescription == null) {
                        null
                    } else {
                        "$draftWeight · $weightDescription"
                    },
                    value = weightDraft.coerceIn(sliderRange.first.toFloat(), sliderRange.last.toFloat()),
                    onValueChange = { value ->
                        weightDragging = true
                        weightDraft = value.roundToInt().coerceIn(sliderRange).toFloat()
                    },
                    onClick = if (weightEnabled) {
                        {
                            weightInput.setTextAndPlaceCursorAtEnd(draftWeight.toString())
                            weightHoldDown = true
                            weightDialog = true
                        }
                    } else {
                        null
                    },
                    holdDownState = weightHoldDown,
                    enabled = weightEnabled,
                    valueRange = sliderRange.first.toFloat()..sliderRange.last.toFloat(),
                    onValueChangeFinished = {
                        weightDragging = false
                        val weight = weightDraft.roundToInt().coerceIn(sliderRange)
                        if (weight != appearance.fontWeight) {
                            onUpdateAppearance(appearance.copy(fontWeight = weight))
                        }
                    },
                    steps = 0,
                    showKeyPoints = weightEnabled,
                    keyPoints = weightKeyPoints,
                    magnetThreshold = 0.01f,
                    hapticEffect = SliderDefaults.SliderHapticEffect.Step,
                )
            }
        }
    }
}

private const val SAMPLE_TEXT_CN = "睡起觉微寒 梅花鬓上残"
private const val SAMPLE_TEXT_EN = "The Quick Brown Fox Jumps"
private const val SAMPLE_TEXT_NUM = "0123456789 !@#$%&  本月预算 3,280.00"

/** 字体预览卡（对齐星愿 FontPreviewCard，自动沿用当前主题已应用的字体与生效范围）。 */
@Composable
fun FontPreviewCard() {
    TallyOverlayCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = SAMPLE_TEXT_CN,
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = SAMPLE_TEXT_EN,
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = SAMPLE_TEXT_NUM,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
