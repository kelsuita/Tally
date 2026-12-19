package com.example.budgetapp.ui.editors

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.budgetapp.aa.AaQuickRecordHelper
import com.example.budgetapp.database.AssetAccount
import com.example.budgetapp.database.BigItem
import com.example.budgetapp.database.LedgerEntity
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyDialog
import com.example.budgetapp.ui.components.TallyDialogActionButton
import com.example.budgetapp.ui.components.TallyDialogActionRow
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySegmentedTabs
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.formatDateTime
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.FinanceColors
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.util.CurrencyUtils
import com.example.budgetapp.util.LedgerManager
import com.example.budgetapp.util.TagManager
import com.example.budgetapp.util.ThemeConfig
import com.example.budgetapp.viewmodel.FinanceViewModel
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val MAX_TAGS_PER_TX = 5
private val AMORTIZE_OPTIONS = listOf(0, 3, 6, 12, 24)

/**
 * 记一笔 / 编辑账单底部抽屉（始终保持组合，通过 show 驱动进退场）。
 */
@Composable
fun RecordEditorSheet(
    show: Boolean,
    editingTx: Transaction?,
    initialDate: LocalDate,
    assets: List<AssetAccount>,
    ledgers: List<LedgerEntity>,
    multiLedgerEnabled: Boolean,
    activeLedgerId: Long,
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionKey = editingTx?.id ?: -1

    val amountState = rememberTextFieldState()
    val remarkState = rememberTextFieldState()
    val targetObjectState = rememberTextFieldState()
    val bigItemNameState = rememberTextFieldState()

    var txType by remember { mutableIntStateOf(0) }
    var currencySymbol by remember { mutableStateOf("¥") }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedSubCategory by remember { mutableStateOf("") }
    var selectedAssetId by remember { mutableIntStateOf(0) }
    var selectedLedgerId by remember { mutableStateOf(LedgerManager.DEFAULT_LEDGER_ID) }
    var selectedDateTime by remember { mutableStateOf(LocalDateTime.now()) }
    var excludeFromBudget by remember { mutableStateOf(false) }
    var excludeFromStats by remember { mutableStateOf(false) }
    var markPendingReimburse by remember { mutableStateOf(false) }
    var amortizeMonths by remember { mutableIntStateOf(0) }
    var syncToBigItem by remember { mutableStateOf(false) }
    var photoPath by remember { mutableStateOf("") }
    var pendingCameraFile by remember { mutableStateOf<java.io.File?>(null) }
    var showMoreOptions by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRevokeConfirm by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val selectedTags = remember { mutableStateListOf<String>() }
    val scrollState = rememberScrollState()

    fun handlePickedPhoto(uri: Uri) {
        val savedPath = runCatching { copyUriToAppPhoto(context, uri) }.getOrNull().orEmpty()
        if (savedPath.isNotBlank()) {
            photoPath = savedPath
            runCatching { backupPhotoIfEnabled(context, uri) }
            onMessage("已添加照片备注")
        } else {
            onMessage("照片保存失败")
        }
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) handlePickedPhoto(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingCameraFile
        if (ok && file != null && file.exists()) handlePickedPhoto(Uri.fromFile(file))
        pendingCameraFile = null
    }

    val expenseCategories = remember(show) { CategoryManager.getExpenseCategories(context) }
    val incomeCategories = remember(show) { CategoryManager.getIncomeCategories(context) }
    val subCatEnabled = remember(show) { CategoryManager.isSubCategoryEnabled(context) }
    val recentTags = remember(show) { TagManager.getRecentTags(context) }

    LaunchedEffect(show) {
        if (!show) {
            showDatePicker = false
            showCurrencyPicker = false
            showDeleteConfirm = false
            showRevokeConfirm = false
            submitting = false
        }
    }

    LaunchedEffect(show, sessionKey, initialDate) {
        if (!show) return@LaunchedEffect
        errorText = null
        submitting = false
        if (editingTx != null) {
            txType = editingTx.type
            amountState.edit {
                replace(0, length, if (editingTx.amount > 0) trimDouble(editingTx.amount) else "")
            }
            val editRemark = ThemeConfig.extractEditableRemark(editingTx.note, editingTx.remark)
            remarkState.edit { replace(0, length, editRemark) }
            currencySymbol = editingTx.currencySymbol?.takeIf { it.isNotBlank() } ?: "¥"
            selectedCategory = editingTx.category.orEmpty()
            selectedSubCategory = editingTx.subCategory.orEmpty()
            selectedAssetId = editingTx.assetId
            selectedLedgerId = editingTx.ledgerId.takeIf { it > 0L } ?: LedgerManager.DEFAULT_LEDGER_ID
            selectedDateTime = Instant.ofEpochMilli(editingTx.date)
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime()
            excludeFromBudget = editingTx.excludeFromBudget
            excludeFromStats = editingTx.excludeFromStats
            markPendingReimburse = editingTx.reimburseStatus == Transaction.REIMBURSE_PENDING
            amortizeMonths = editingTx.amortizeMonths
            targetObjectState.edit { replace(0, length, editingTx.targetObject.orEmpty()) }
            photoPath = editingTx.photoPath.orEmpty()
            syncToBigItem = false
            bigItemNameState.edit { replace(0, length, "") }
            showMoreOptions = editingTx.excludeFromBudget ||
                editingTx.excludeFromStats ||
                editingTx.reimburseStatus != Transaction.REIMBURSE_NONE ||
                editingTx.amortizeMonths > 0
            selectedTags.clear()
            selectedTags.addAll(TagManager.parseTags(editingTx.tags))
        } else {
            txType = 0
            showMoreOptions = false
            amountState.edit { replace(0, length, "") }
            remarkState.edit { replace(0, length, "") }
            currencySymbol = "¥"
            selectedCategory = expenseCategories.firstOrNull().orEmpty()
            selectedSubCategory = ""
            selectedAssetId = 0
            val defaultNormal = ledgers.firstOrNull { it.isDefault && !it.isArchived && it.isNormalMode() }?.id
                ?: ledgers.firstOrNull { !it.isArchived && it.isNormalMode() }?.id
                ?: LedgerManager.DEFAULT_LEDGER_ID
            selectedLedgerId = if (multiLedgerEnabled && activeLedgerId > 0L &&
                ledgers.any { it.id == activeLedgerId && !it.isArchived && it.isNormalMode() }
            ) {
                activeLedgerId
            } else {
                defaultNormal
            }
            selectedDateTime = LocalDateTime.of(initialDate, LocalTime.now())
            excludeFromBudget = false
            excludeFromStats = false
            markPendingReimburse = false
            amortizeMonths = 0
            syncToBigItem = false
            photoPath = ""
            targetObjectState.edit { replace(0, length, "") }
            bigItemNameState.edit { replace(0, length, "") }
            selectedTags.clear()
        }
    }

    LaunchedEffect(show, editingTx, ledgers, multiLedgerEnabled) {
        if (!show || editingTx != null || ledgers.isEmpty()) return@LaunchedEffect
        val current = ledgers.firstOrNull { it.id == selectedLedgerId }
        val valid = current != null && !current.isArchived && (current.isNormalMode() || (multiLedgerEnabled && current.isAaMode()))
        if (!valid || !multiLedgerEnabled) {
            selectedLedgerId = ledgers.firstOrNull { it.isDefault && !it.isArchived && it.isNormalMode() }?.id
                ?: ledgers.firstOrNull { !it.isArchived && it.isNormalMode() }?.id
                ?: LedgerManager.DEFAULT_LEDGER_ID
        }
    }

    val selectedLedgerEntity = remember(ledgers, selectedLedgerId) {
        ledgers.firstOrNull { it.id == selectedLedgerId }
    }
    val isAaLedgerSelected = editingTx == null && multiLedgerEnabled && selectedLedgerEntity?.isAaMode == true
    LaunchedEffect(isAaLedgerSelected) {
        if (isAaLedgerSelected && txType != 0) {
            txType = 0
            selectedCategory = expenseCategories.firstOrNull().orEmpty()
            selectedSubCategory = ""
        }
    }
    val selectableLedgers = remember(ledgers, editingTx) {
        ledgers.filter { !it.isArchived && (it.isNormalMode() || (editingTx == null && it.isAaMode())) }
    }

    val baseCategories = when (txType) {
        1 -> incomeCategories
        0 -> expenseCategories
        3 -> listOf("借入")
        4 -> listOf("借出")
        else -> listOf(selectedCategory.ifBlank { if (txType == 2) "资产互转" else "其他" })
    }
    val categories = remember(baseCategories, selectedCategory) {
        if (selectedCategory.isNotBlank() && selectedCategory !in baseCategories) {
            listOf(selectedCategory) + baseCategories
        } else {
            baseCategories
        }
    }
    val subCategories = remember(show, selectedCategory, subCatEnabled) {
        if (subCatEnabled && selectedCategory.isNotBlank()) {
            CategoryManager.getSubCategories(context, selectedCategory)
        } else {
            emptyList()
        }
    }
    val selectableAssets = remember(assets, selectedAssetId) {
        assets.filter { it.type in 0..2 || it.id == selectedAssetId }
    }
    val allDisplayedTags = remember(selectedTags.toList(), recentTags) {
        (selectedTags + recentTags).distinct().take(15)
    }

    TallyBottomSheet(
        show = show,
        title = if (editingTx != null) "编辑账单" else "记一笔",
        scrollOffset = { scrollState.value.toFloat() },
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(innerPadding)
        ) {
            if (editingTx == null || editingTx.type in 0..1) {
                val tabIndex = when (txType) { 1 -> 1; 3 -> 2; 4 -> 3; else -> 0 }
                TallySegmentedTabs(
                    tabs = listOf("支出", "收入", "负债", "借出"),
                    selectedIndex = tabIndex,
                    onSelect = { newTab ->
                        val newType = when (newTab) { 1 -> 1; 2 -> 3; 3 -> 4; else -> 0 }
                        if (newType != txType) {
                            if (editingTx != null && editingTx.hasReimbursement() && newType != 0) {
                                errorText = "该账单已有报销记录，无法改为其他类型"
                                return@TallySegmentedTabs
                            }
                            if (isAaLedgerSelected && newType != 0) {
                                errorText = "AA 账本仅支持记录支出"
                                return@TallySegmentedTabs
                            }
                            errorText = null
                            txType = newType
                            selectedCategory = when (newType) {
                                1 -> incomeCategories.firstOrNull().orEmpty()
                                0 -> expenseCategories.firstOrNull().orEmpty()
                                3 -> "借入"
                                4 -> "借出"
                                else -> ""
                            }
                            selectedSubCategory = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
            } else {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Text(
                        text = if (txType == 2) "转账记录（类型已锁定；如需调整账户余额请使用资产转账）" else "借贷记录（类型已锁定，可修改金额、对象与备注）",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (txType == 3 || txType == 4) {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TallyOverlayTextField(
                            state = targetObjectState,
                            label = if (txType == 3) "输入负债对象（必填）" else "输入借出对象（必填）",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "保存后会自动在资产账户中同步对应负债/借出对象余额。",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            // 金额与币种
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
                    TallyTagChip(
                        text = currencySymbol,
                        selected = true,
                        onClick = { if (editingTx?.type != 2) showCurrencyPicker = true },
                    )
                    Spacer(Modifier.width(10.dp))
                    TallyOverlayTextField(
                        state = amountState,
                        label = "输入金额",
                        useLabelAsPlaceholder = true,
                        enabled = editingTx?.type != 2,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 分类选择
            SmallTitle(text = "分类")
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
                    categories.forEach { cat ->
                        TallyTagChip(
                            text = cat,
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                selectedSubCategory = ""
                            },
                        )
                    }
                }
                if (subCategories.isNotEmpty()) {
                    HorizontalDivider()
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TallyTagChip(
                            text = "不选二级",
                            selected = selectedSubCategory.isBlank(),
                            onClick = { selectedSubCategory = "" },
                        )
                        subCategories.forEach { sub ->
                            TallyTagChip(
                                text = sub,
                                selected = selectedSubCategory == sub,
                                onClick = { selectedSubCategory = sub },
                            )
                        }
                    }
                }
            }

            // 日期时间
            SmallTitle(text = "时间")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                val epochMillis = selectedDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val today = LocalDate.now()
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TallyTagChip(
                        text = "今天",
                        selected = selectedDateTime.toLocalDate() == today,
                        onClick = { selectedDateTime = LocalDateTime.of(today, selectedDateTime.toLocalTime()) },
                    )
                    TallyTagChip(
                        text = "昨天",
                        selected = selectedDateTime.toLocalDate() == today.minusDays(1),
                        onClick = { selectedDateTime = LocalDateTime.of(today.minusDays(1), selectedDateTime.toLocalTime()) },
                    )
                    TallyTagChip(
                        text = "前天",
                        selected = selectedDateTime.toLocalDate() == today.minusDays(2),
                        onClick = { selectedDateTime = LocalDateTime.of(today.minusDays(2), selectedDateTime.toLocalTime()) },
                    )
                    TallyTagChip(
                        text = formatDateTime(epochMillis),
                        selected = true,
                        leadingIcon = TallyIcons.Date,
                        onClick = { showDatePicker = true },
                    )
                }
            }

            // 资产与账本
            SmallTitle(text = "账户与账本")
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
                    TallyTagChip(
                        text = "不关联资产",
                        selected = selectedAssetId == 0,
                        onClick = { if (editingTx?.type != 2) selectedAssetId = 0 },
                    )
                    selectableAssets.forEach { asset ->
                        TallyTagChip(
                            text = asset.name ?: "账户",
                            selected = selectedAssetId == asset.id,
                            onClick = { if (editingTx?.type != 2) selectedAssetId = asset.id },
                        )
                    }
                    if (selectedAssetId > 0 && assets.none { it.id == selectedAssetId }) {
                        TallyTagChip(
                            text = "原关联账户已删除",
                            selected = true,
                            accentColor = FinanceColors.warning,
                        )
                    }
                }
                if (multiLedgerEnabled && selectableLedgers.size > 1) {
                    HorizontalDivider()
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        selectableLedgers.forEach { ledger ->
                            TallyTagChip(
                                text = ledger.name + if (ledger.isAaMode()) "（AA）" else "",
                                selected = selectedLedgerId == ledger.id,
                                leadingIcon = TallyIcons.Book,
                                onClick = { selectedLedgerId = ledger.id },
                            )
                        }
                    }
                }
            }

            // 备注与标签
            SmallTitle(text = "备注与标签")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    TallyOverlayTextField(
                        state = remarkState,
                        label = "添加备注（支持 #标签）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (allDisplayedTags.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            allDisplayedTags.forEach { tag ->
                                val isSelected = tag in selectedTags
                                TallyTagChip(
                                    text = "#$tag",
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) {
                                            selectedTags.remove(tag)
                                        } else if (selectedTags.size < MAX_TAGS_PER_TX) {
                                            selectedTags.add(tag)
                                        } else {
                                            errorText = "单笔账单最多选择 $MAX_TAGS_PER_TX 个标签"
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 照片备注
            val photoBitmap = remember(photoPath) {
                if (photoPath.isBlank()) {
                    null
                } else {
                    runCatching {
                        if (photoPath.startsWith("content://")) {
                            context.contentResolver.openInputStream(Uri.parse(photoPath))?.use { BitmapFactory.decodeStream(it) }
                        } else {
                            BitmapFactory.decodeFile(photoPath)
                        }
                    }.getOrNull()
                }
            }
            SmallTitle(text = "照片备注")
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (photoBitmap != null) {
                        Image(
                            bitmap = photoBitmap.asImageBitmap(),
                            contentDescription = "照片备注",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewPhoto(context, photoPath, onMessage) },
                        )
                    } else if (photoPath.isNotBlank()) {
                        Text(
                            text = "已关联照片：$photoPath",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TallyTagChip(
                            text = "拍照",
                            selected = false,
                            leadingIcon = TallyIcons.Add,
                            onClick = {
                                val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                                if (dir != null) {
                                    dir.mkdirs()
                                    val file = java.io.File(
                                        dir,
                                        "JPEG_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}_${System.currentTimeMillis() % 1000}.jpg",
                                    )
                                    pendingCameraFile = file
                                    runCatching {
                                        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                                        cameraLauncher.launch(uri)
                                    }.onFailure { onMessage("无法启动相机") }
                                } else {
                                    onMessage("无法创建照片目录")
                                }
                            },
                        )
                        TallyTagChip(
                            text = if (photoPath.isBlank()) "从相册选择" else "更换照片",
                            selected = false,
                            onClick = { galleryLauncher.launch("image/*") },
                        )
                        if (photoPath.isNotBlank()) {
                            TallyTagChip(
                                text = "查看",
                                selected = true,
                                onClick = { viewPhoto(context, photoPath, onMessage) },
                            )
                            TallyTagChip(
                                text = "移除",
                                selected = false,
                                onClick = {
                                    photoPath = ""
                                    onMessage("已移除照片")
                                },
                            )
                        }
                    }
                }
            }

            // 高级选项折叠
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                SwitchPreference(
                    title = "更多选项",
                    summary = "不计预算、不计收支、报销标记、按月摊销、同步大件",
                    checked = showMoreOptions,
                    onCheckedChange = { showMoreOptions = it },
                )
                AnimatedVisibility(visible = showMoreOptions) {
                    Column {
                        HorizontalDivider()
                        SwitchPreference(
                            title = "不计入预算",
                            checked = excludeFromBudget,
                            onCheckedChange = { excludeFromBudget = it },
                        )
                        if (txType == 0 || txType == 1) {
                            HorizontalDivider()
                            SwitchPreference(
                                title = "不计入收支",
                                summary = "账单保留在明细中，但不计入收支统计、预算与汇总",
                                checked = excludeFromStats,
                                onCheckedChange = { excludeFromStats = it },
                            )
                        }
                        if (txType == 0) {
                            HorizontalDivider()
                            val isReimburseDone = editingTx?.reimburseStatus == Transaction.REIMBURSE_DONE
                            SwitchPreference(
                                title = "标记为待报销",
                                summary = if (isReimburseDone) "已完成报销核销" else null,
                                checked = markPendingReimburse,
                                enabled = !isReimburseDone,
                                onCheckedChange = { markPendingReimburse = it },
                            )
                            HorizontalDivider()
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "大额按月摊销",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(8.dp))
                                val amortizeOptions = remember(amortizeMonths) {
                                    if (amortizeMonths > 0 && amortizeMonths !in AMORTIZE_OPTIONS) {
                                        (AMORTIZE_OPTIONS + amortizeMonths).sorted()
                                    } else {
                                        AMORTIZE_OPTIONS
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    amortizeOptions.forEach { m ->
                                        TallyTagChip(
                                            text = if (m == 0) "不摊销" else "${m}期",
                                            selected = amortizeMonths == m,
                                            onClick = { amortizeMonths = m },
                                        )
                                    }
                                }
                            }
                        }
                        if (editingTx == null && (txType == 0 || txType == 1) && !isAaLedgerSelected) {
                            HorizontalDivider()
                            SwitchPreference(
                                title = "同步加入「我的大件」",
                                summary = "自动创建大件卡片，实时追踪日均持有成本",
                                checked = syncToBigItem,
                                onCheckedChange = { syncToBigItem = it },
                            )
                            if (syncToBigItem) {
                                TallyOverlayTextField(
                                    state = bigItemNameState,
                                    label = "大件名称（留空默认取备注或分类）",
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 12.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 错误提示就近显示在操作按钮上方
            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            // 操作栏
            Button(
                enabled = !submitting,
                onClick = {
                    if (!show || submitting) return@Button
                    val amount = amountState.text.toString().trim().toDoubleOrNull()
                    if (amount == null || !amount.isFinite() || amount <= 0.0) {
                        errorText = "请输入大于 0 的有效金额"
                        return@Button
                    }
                    if (editingTx != null && editingTx.hasReimbursement() && amount + 0.005 < editingTx.reimbursedAmount) {
                        errorText = "金额不能低于已报销金额（${trimDouble(editingTx.reimbursedAmount)}）"
                        return@Button
                    }
                    val targetObject = targetObjectState.text.toString().trim()
                    if ((txType == 3 || txType == 4) && targetObject.isEmpty()) {
                        errorText = if (txType == 3) "请输入负债对象" else "请输入借出对象"
                        return@Button
                    }
                    val millis = selectedDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val remarkText = remarkState.text.toString().trim()
                    if (isAaLedgerSelected) {
                        val aaLedger = selectedLedgerEntity
                        if (aaLedger != null) {
                            errorText = null
                            submitting = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        AaQuickRecordHelper.insertQuickAaExpenseSync(
                                            context.applicationContext,
                                            aaLedger.id,
                                            amount,
                                            selectedCategory.ifBlank { "餐饮" },
                                            selectedSubCategory,
                                            remarkText.ifBlank { selectedCategory.ifBlank { "餐饮" } },
                                            remarkText,
                                            millis,
                                        )
                                    }.getOrNull()
                                }
                                if (res != null) {
                                    onMessage("已记入 AA 账本「${res.ledgerName}」并全员均摊")
                                    onDismiss()
                                } else {
                                    submitting = false
                                    errorText = "AA 记账失败，请检查账本成员或金额"
                                }
                            }
                            return@Button
                        }
                    }
                    errorText = null
                    submitting = true
                    val noteTs = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(millis))
                    val noteText = if (editingTx != null && editingTx.type == 2) {
                        editingTx.note.orEmpty()
                    } else if (remarkText.isNotEmpty()) {
                        "$noteTs $remarkText"
                    } else {
                        noteTs
                    }
                    val mergedTags = TagManager.mergeTagsWithRemark(selectedTags, remarkText)
                    if (mergedTags.isNotEmpty()) {
                        TagManager.recordUsedTags(context, mergedTags)
                    }

                    val tx = Transaction(
                        millis,
                        txType,
                        selectedCategory.ifBlank {
                            when (txType) {
                                1 -> "其他收入"
                                2 -> "资产互转"
                                3 -> "借入"
                                4 -> "借出"
                                else -> "其他"
                            }
                        },
                        amount,
                        noteText,
                        remarkText,
                    )
                    tx.assetId = selectedAssetId
                    tx.subCategory = selectedSubCategory
                    tx.currencySymbol = currencySymbol.ifBlank { "¥" }
                    tx.excludeFromBudget = excludeFromBudget
                    tx.excludeFromStats = if (txType == 0 || txType == 1) excludeFromStats else false
                    tx.ledgerId = selectedLedgerId
                    tx.tags = TagManager.encodeTags(mergedTags)
                    tx.amortizeMonths = if (txType == 0) amortizeMonths else 0
                    tx.photoPath = photoPath
                    tx.targetObject = if (txType == 3 || txType == 4) targetObject else ""
                    if (editingTx != null && editingTx.type == 2) {
                        // 转账记录（type=2）在账单编辑器中仅允许修改时间/备注，金额/账户/分类/账本保持原值
                        tx.amount = editingTx.amount
                        tx.category = editingTx.category.ifBlank { "资产互转" }
                        tx.subCategory = editingTx.subCategory
                        tx.assetId = editingTx.assetId
                        tx.ledgerId = editingTx.ledgerId
                        tx.currencySymbol = editingTx.currencySymbol
                        tx.excludeFromBudget = editingTx.excludeFromBudget
                        tx.excludeFromStats = editingTx.excludeFromStats
                        tx.amortizeMonths = 0
                        tx.tags = editingTx.tags
                    }
                    if (editingTx != null && (editingTx.type == 3 || editingTx.type == 4)) {
                        tx.targetObject = targetObject
                    }
                    tx.reimburseStatus = when {
                        txType != 0 -> Transaction.REIMBURSE_NONE
                        editingTx != null && editingTx.reimburseStatus == Transaction.REIMBURSE_DONE -> Transaction.REIMBURSE_DONE
                        markPendingReimburse -> Transaction.REIMBURSE_PENDING
                        else -> Transaction.REIMBURSE_NONE
                    }
                    if (editingTx != null) {
                        tx.id = editingTx.id
                        tx.reimbursedAmount = editingTx.reimbursedAmount
                        tx.reimburseTime = editingTx.reimburseTime
                        tx.reimburseAssetId = editingTx.reimburseAssetId
                        tx.isSettled = editingTx.isSettled
                        tx.recurringRuleId = editingTx.recurringRuleId
                        tx.scheduledExecuteTime = editingTx.scheduledExecuteTime
                        tx.photoPath = photoPath
                        if (editingTx.isSettled && editingTx.type != 2) {
                            viewModel.updateTransactionWithAssetSync(editingTx, tx)
                        } else {
                            viewModel.updateTransaction(tx)
                        }
                        onMessage("已更新账单")
                    } else {
                        val optionalBigItem = if (syncToBigItem && (txType == 0 || txType == 1)) {
                            val finalCategory = tx.category.ifBlank { if (txType == 1) "其他收入" else "其他" }
                            val itemName = bigItemNameState.text.toString().trim()
                                .ifEmpty { remarkText.trim() }
                                .ifEmpty { selectedSubCategory.ifBlank { finalCategory } }
                            BigItem(
                                itemName,
                                finalCategory,
                                amount,
                                millis,
                                if (txType == 0) amortizeMonths else 0,
                            ).apply {
                                subCategory = selectedSubCategory
                                note = remarkText.trim()
                                photoPath = tx.photoPath.orEmpty()
                            }
                        } else {
                            null
                        }
                        if (optionalBigItem != null) {
                            viewModel.addTransactionWithAssetSyncAndBigItem(tx, optionalBigItem)
                        } else {
                            viewModel.addTransactionWithAssetSync(tx)
                        }
                        onMessage("已保存账单")
                    }
                    onDismiss()
                },
                colors = primaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Text(
                    text = if (editingTx != null) "保存修改" else "保存账单",
                    style = MiuixTheme.textStyles.button,
                )
            }

            if (editingTx != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (editingTx.type != 2) {
                        TextButton(
                            text = "撤回账单",
                            onClick = { showRevokeConfirm = true },
                            colors = ButtonDefaults.textButtonColors(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(
                        text = "删除",
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(
                            color = MiuixTheme.colorScheme.errorContainer,
                            textColor = MiuixTheme.colorScheme.error,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }

    // 币种选择弹窗（带滚动容器，防止 48 个币种裁切出屏）
    TallyDialog(
        show = show && showCurrencyPicker,
        title = "选择币种",
        onDismissRequest = { showCurrencyPicker = false },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CurrencyUtils.CURRENCY_SYMBOLS.forEachIndexed { idx, sym ->
                        val label = CurrencyUtils.CURRENCY_DISPLAY.getOrElse(idx) { sym }
                        TallyTagChip(
                            text = label,
                            selected = currencySymbol == sym,
                            onClick = {
                                currencySymbol = sym
                                showCurrencyPicker = false
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            TallyDialogActionButton(
                text = "关闭",
                onClick = { showCurrencyPicker = false },
                role = GlassDialogButtonRole.Normal,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // 日期时间滚轮弹窗（Miuix NumberPicker）
    DateTimeWheelDialog(
        show = show && showDatePicker,
        initial = selectedDateTime,
        onDismiss = { showDatePicker = false },
        onConfirm = {
            selectedDateTime = it
            showDatePicker = false
        },
    )

    TallyConfirmDialog(
        show = show && showDeleteConfirm,
        title = "删除账单",
        summary = "仅删除账单记录，不会回退资产账户余额；如需回退余额请使用「撤回账单」。",
        confirmText = "删除",
        destructive = true,
        onDismiss = { showDeleteConfirm = false },
        onConfirm = {
            editingTx?.let {
                viewModel.deleteTransaction(it)
                onMessage("已删除账单")
                onDismiss()
            }
        },
    )

    TallyConfirmDialog(
        show = show && showRevokeConfirm,
        title = "撤回账单",
        summary = "删除该账单并自动回退对应资产账户余额？",
        confirmText = "撤回",
        destructive = true,
        onDismiss = { showRevokeConfirm = false },
        onConfirm = {
            editingTx?.let { tx ->
                viewModel.revokeTransaction(tx, tx.assetId) { ok ->
                    if (ok) {
                        onMessage("已撤回账单并恢复资产")
                        onDismiss()
                    } else {
                        onMessage("账单不存在或撤回失败")
                    }
                }
            }
        },
    )
}

@Composable
private fun DateTimeWheelDialog(
    show: Boolean,
    initial: LocalDateTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalDateTime) -> Unit,
) {
    var year by remember { mutableIntStateOf(initial.year) }
    var month by remember { mutableIntStateOf(initial.monthValue) }
    var day by remember { mutableIntStateOf(initial.dayOfMonth) }
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }

    LaunchedEffect(show, initial) {
        if (show) {
            year = initial.year
            month = initial.monthValue
            day = initial.dayOfMonth
            hour = initial.hour
            minute = initial.minute
        }
    }

    val maxDay = remember(year, month) { YearMonth.of(year, month).lengthOfMonth() }
    LaunchedEffect(maxDay) {
        if (day > maxDay) day = maxDay
    }
    val clampedDay = day.coerceIn(1, maxDay)
    val yearRange = remember(initial.year) { minOf(2015, initial.year)..maxOf(2035, initial.year) }

    TallyDialog(
        show = show,
        title = "选择日期与时间",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumberPicker(
                        value = year,
                        onValueChange = { year = it },
                        range = yearRange,
                        visibleItemCount = 3,
                        label = { "${it}年" },
                        modifier = Modifier.weight(1.2f),
                    )
                    NumberPicker(
                        value = month,
                        onValueChange = { month = it },
                        range = 1..12,
                        visibleItemCount = 3,
                        label = { "${it}月" },
                        modifier = Modifier.weight(0.9f),
                    )
                    NumberPicker(
                        value = clampedDay,
                        onValueChange = { day = it },
                        range = 1..maxDay,
                        visibleItemCount = 3,
                        label = { "${it}日" },
                        modifier = Modifier.weight(0.9f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumberPicker(
                        value = hour,
                        onValueChange = { hour = it },
                        range = 0..23,
                        visibleItemCount = 3,
                        label = { String.format(Locale.CHINA, "%02d时", it) },
                        modifier = Modifier.weight(1f),
                    )
                    NumberPicker(
                        value = minute,
                        onValueChange = { minute = it },
                        range = 0..59,
                        visibleItemCount = 3,
                        label = { String.format(Locale.CHINA, "%02d分", it) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            TallyDialogActionRow {
                TallyDialogActionButton(
                    text = "取消",
                    onClick = onDismiss,
                    role = GlassDialogButtonRole.Normal,
                    modifier = Modifier.weight(1f),
                )
                TallyDialogActionButton(
                    text = "确定",
                    onClick = {
                        onConfirm(LocalDateTime.of(year, month, clampedDay, hour, minute))
                    },
                    role = GlassDialogButtonRole.Primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

internal fun trimDouble(value: Double): String {
    return if (value % 1.0 == 0.0) {
        String.format(Locale.US, "%.0f", value)
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

private fun openPhotoSourceStream(context: Context, uri: Uri): java.io.InputStream? {
    return if (uri.scheme == "file") {
        uri.path?.let { path -> runCatching { java.io.File(path).inputStream() }.getOrNull() }
    } else {
        runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
    }
}

private fun copyUriToAppPhoto(context: Context, uri: Uri): String {
    val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        ?: java.io.File(context.filesDir, "photos")
    if (!dir.exists()) dir.mkdirs()
    val out = java.io.File(dir, "tally_photo_${System.currentTimeMillis()}.jpg")
    val input = openPhotoSourceStream(context, uri) ?: error("无法读取图片")
    input.use { src ->
        out.outputStream().use { dst -> src.copyTo(dst) }
    }
    return out.absolutePath
}

private fun backupPhotoIfEnabled(context: Context, uri: Uri) {
    val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    if (!prefs.getBoolean("enable_photo_backup", false)) return
    val tree = prefs.getString("photo_backup_uri", "").orEmpty()
    if (tree.isBlank()) return
    val dir = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(tree)) }.getOrNull() ?: return
    if (!dir.canWrite()) return
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val dest = runCatching { dir.createFile("image/jpeg", "柏芸记账_${stamp}.jpg") }.getOrNull() ?: return
    runCatching {
        val input = openPhotoSourceStream(context, uri) ?: return
        input.use { src ->
            context.contentResolver.openOutputStream(dest.uri)?.use { dst -> src.copyTo(dst) }
        }
    }
}

private fun viewPhoto(context: Context, path: String, onMessage: (String) -> Unit) {
    if (path.isBlank()) return
    val uri: Uri? = if (path.startsWith("content://")) {
        Uri.parse(path)
    } else {
        val file = java.io.File(path)
        if (!file.exists()) null else runCatching {
            FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        }.getOrNull()
    }
    if (uri == null) {
        onMessage("照片不存在或无法打开")
        return
    }
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "image/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }.onFailure { onMessage("无法打开图片") }
}
