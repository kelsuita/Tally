package com.example.budgetapp.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.budgetapp.BackupData
import com.example.budgetapp.BackupManager
import com.example.budgetapp.database.AppDatabase
import com.example.budgetapp.database.Transaction
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.formatDateTime
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.util.CategoryPresetJson
import com.example.budgetapp.util.DemoModeManager
import com.example.budgetapp.util.ExternalImportHelper
import com.example.budgetapp.util.LedgerManager
import com.example.budgetapp.util.TransactionDedupEngine
import com.example.budgetapp.viewmodel.FinanceViewModel
import com.example.budgetapp.widget.WidgetUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val THIRD_PARTY_SOURCES = listOf(
    "WECHAT" to "微信账单",
    "ALIPAY" to "支付宝账单",
    "YIMU" to "一木记账",
    "BEE" to "蜜蜂记账",
    "XIAOMI" to "小米记账",
    "FEIYA" to "斐芽记账",
    "KAPI" to "卡皮记账",
    "XIAOQING" to "小青记账",
    "XIAOXING" to "小星记账",
    "VERIFIN" to "Verifin",
)

/**
 * 备份、导入导出、WebDAV 云同步、重复账单清理与演示模式页面。
 */
@Composable
fun BackupSyncScreen(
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

    val webdavPrefs = remember { context.getSharedPreferences("webdav_prefs", Context.MODE_PRIVATE) }
    val urlState = rememberTextFieldState(webdavPrefs.getString("webdav_url", "").orEmpty())
    val userState = rememberTextFieldState(webdavPrefs.getString("webdav_username", "").orEmpty())
    val pwdState = rememberTextFieldState(webdavPrefs.getString("webdav_password", "").orEmpty())
    var autoSync by remember { mutableStateOf(webdavPrefs.getBoolean("webdav_auto_sync", false)) }
    var lastBackupTime by remember { mutableStateOf(webdavPrefs.getLong("webdav_last_backup_time", 0L)) }
    var isBusy by remember { mutableStateOf(false) }

    var showImportPicker by remember { mutableStateOf(false) }
    var selectedThirdParty by remember { mutableStateOf("WECHAT") }
    var showDedupSheet by remember { mutableStateOf(false) }
    var duplicateGroups by remember { mutableStateOf<List<TransactionDedupEngine.DuplicateGroup>>(emptyList()) }
    var demoMode by remember { mutableStateOf(DemoModeManager.isDemoMode(context)) }
    var showDemoConfirm by remember { mutableStateOf(false) }

    suspend fun persistBackupData(data: BackupData, replaceAll: Boolean): Pair<Int, Int> =
        withContext(Dispatchers.IO) {
            val prevRestoring = BackupManager.restoring
            BackupManager.restoring = true
            try {
                val db = AppDatabase.getDatabase(context.applicationContext)
                var txCount = 0
                var assetCount = 0
                db.runInTransaction {
                    val assetIdMap = HashMap<Int, Int>()
                    val txIdMap = HashMap<Int, Int>()
                    val existingAssets = if (replaceAll) emptyList() else db.assetAccountDao().getAllAssetsSync()
                    val existingAssetByKey = existingAssets.associateBy { (it.name ?: "") to it.type }
                    if (replaceAll) {
                        db.transactionDao().deleteAll()
                        db.assetAccountDao().deleteAll()
                        db.goalDao().deleteAll()
                        db.recurringRuleDao().deleteAll()
                        db.bigItemDao().deleteAll()
                        db.reimbursementRecordDao().deleteAll()
                    }
                    data.assets?.forEach { a ->
                        val oldId = a.id
                        val existing = if (replaceAll) null else existingAssetByKey[(a.name ?: "") to a.type]
                        if (existing != null) {
                            if (oldId > 0) assetIdMap[oldId] = existing.id
                            a.id = existing.id
                        } else {
                            a.id = 0
                            val newId = db.assetAccountDao().insertAndGetId(a).toInt()
                            if (oldId > 0) assetIdMap[oldId] = newId
                            assetCount++
                        }
                    }
                    data.records?.forEach { t ->
                        val oldTxId = t.id
                        t.id = 0
                        if (t.assetId > 0) {
                            val mapped = assetIdMap[t.assetId]
                            if (mapped != null) {
                                t.assetId = mapped
                            } else if (replaceAll) {
                                t.assetId = 0
                            }
                        }
                        if (t.reimburseAssetId > 0) {
                            val mapped = assetIdMap[t.reimburseAssetId]
                            if (mapped != null) {
                                t.reimburseAssetId = mapped
                            } else if (replaceAll) {
                                t.reimburseAssetId = 0
                            }
                        }
                        val newTxId = db.transactionDao().insertAndReturnId(t).toInt()
                        if (oldTxId > 0 && newTxId > 0) txIdMap[oldTxId] = newTxId
                        txCount++
                    }
                    data.goals?.forEach { g ->
                        g.id = 0
                        db.goalDao().insert(g)
                    }
                    data.recurringRules?.forEach { rule ->
                        rule.id = 0
                        if (rule.assetId > 0) {
                            val mapped = assetIdMap[rule.assetId]
                            if (mapped != null) {
                                rule.assetId = mapped
                            } else if (replaceAll) {
                                rule.assetId = 0
                            }
                        }
                        db.recurringRuleDao().insert(rule)
                    }
                    data.bigItems?.forEach { item ->
                        item.id = 0
                        if (item.linkedTransactionId > 0) {
                            item.linkedTransactionId = txIdMap[item.linkedTransactionId] ?: 0
                        }
                        db.bigItemDao().insert(item)
                    }
                }
                if (!data.expenseCategories.isNullOrEmpty()) {
                    CategoryManager.saveExpenseCategories(context, data.expenseCategories)
                }
                if (!data.incomeCategories.isNullOrEmpty()) {
                    CategoryManager.saveIncomeCategories(context, data.incomeCategories)
                }
                data.subCategoryMap?.forEach { (parent, subs) ->
                    if (!parent.isNullOrBlank() && subs != null) {
                        CategoryManager.saveSubCategories(context, parent, subs)
                    }
                }
                com.example.budgetapp.util.MonthlyBudget.applyImportedBudget(
                    context.applicationContext,
                    data.importedBudget,
                )
                WidgetUtils.updateAllWidgets(context.applicationContext)
                txCount to assetCount
            } finally {
                BackupManager.restoring = prevRestoring
            }
        }

    fun todayTag(): String = SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(Date())

    val exportZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val db = AppDatabase.getDatabase(context.applicationContext)
                    BackupManager.exportToZip(
                        context,
                        uri,
                        db.transactionDao().allTransactionsSync,
                        db.assetAccountDao().allAssetsSync,
                        db.goalDao().allGoalsSync,
                    )
                }
            }
            isBusy = false
            notify(if (result.isSuccess) "ZIP 备份导出成功" else "导出失败：${result.exceptionOrNull()?.message}")
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val prevRestoring = BackupManager.restoring
                    BackupManager.restoring = true
                    try {
                        val data = BackupManager.importFromZip(context, uri)
                        persistBackupData(data, replaceAll = true)
                    } finally {
                        BackupManager.restoring = prevRestoring
                    }
                }
            }
            isBusy = false
            result.onSuccess { (txCount, assetCount) ->
                notify("恢复完成：$txCount 笔账单，$assetCount 个账户")
                DemoModeManager.restartToMain(context)
            }.onFailure { err ->
                notify("导入失败：${err.message}")
            }
        }
    }

    val exportExcelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val db = AppDatabase.getDatabase(context.applicationContext)
                    BackupManager.exportToExcel(
                        context,
                        uri,
                        db.transactionDao().allTransactionsSync,
                        db.assetAccountDao().allAssetsSync,
                    )
                }
            }
            isBusy = false
            notify(if (result.isSuccess) "CSV 表格导出成功（Excel 可直接打开）" else "导出失败：${result.exceptionOrNull()?.message}")
        }
    }

    val importExcelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val prevRestoring = BackupManager.restoring
                    BackupManager.restoring = true
                    try {
                        val data = BackupManager.importFromExcel(context, uri)
                        persistBackupData(data, replaceAll = false)
                    } finally {
                        BackupManager.restoring = prevRestoring
                    }
                }
            }
            isBusy = false
            result.onSuccess { (txCount, assetCount) ->
                notify("表格导入完成：$txCount 笔账单，$assetCount 个账户")
            }.onFailure { err ->
                notify("导入失败：${err.message}")
            }
        }
    }

    val importThirdPartyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val source = selectedThirdParty
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val prevRestoring = BackupManager.restoring
                    BackupManager.restoring = true
                    try {
                        val db = AppDatabase.getDatabase(context.applicationContext)
                        val assets = db.assetAccountDao().allAssetsSync
                        val data = when (source) {
                            "WECHAT" -> BackupManager.importFromWeChat(context, uri, assets)
                            "ALIPAY" -> BackupManager.importFromAlipay(context, uri, assets)
                            "YIMU" -> BackupManager.importFromYimu(context, uri, assets)
                            "BEE" -> BackupManager.importFromBeeCount(context, uri, assets)
                            "XIAOMI" -> BackupManager.importFromXiaomi(context, uri, assets)
                            "FEIYA" -> BackupManager.importFromFeiya(context, uri, assets)
                            "KAPI" -> BackupManager.importFromKapi(context, uri, assets)
                            "XIAOQING" -> BackupManager.importFromXiaoqing(context, uri, assets)
                            "XIAOXING" -> BackupManager.importFromXiaoxing(context, uri, assets)
                            else -> BackupManager.importFromVerifin(context, uri, assets)
                        }
                        persistBackupData(data, replaceAll = false)
                    } finally {
                        BackupManager.restoring = prevRestoring
                    }
                }
            }
            isBusy = false
            result.onSuccess { (txCount, _) ->
                notify("第三方账单导入完成：$txCount 笔")
            }.onFailure { err ->
                notify("导入失败：${err.message}")
            }
        }
    }

    val exportCategoryJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val text = CategoryPresetJson.export(context)
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(text) }
                        ?: error("无法写入文件")
                }
            }
            isBusy = false
            notify(if (res.isSuccess) "分类预设 JSON 已导出" else "导出失败：${res.exceptionOrNull()?.message}")
        }
    }

    val importCategoryJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("无法读取文件")
                    CategoryPresetJson.import(context, raw)
                }
            }
            isBusy = false
            res.onSuccess { r ->
                notify("分类预设导入完成：支出 ${r.expenseCount} 项，收入 ${r.incomeCount} 项")
            }.onFailure { err ->
                notify("导入失败：${err.message}")
            }
        }
    }

    val importExternalJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("无法读取文件")
                    val parsed = ExternalImportHelper.parseExternalData(raw)
                    if (parsed.isEmpty()) error("未找到可导入的钱迹账单数据")
                    val prevRestoring = BackupManager.restoring
                    BackupManager.restoring = true
                    try {
                        val db = AppDatabase.getDatabase(context.applicationContext)
                        var inserted = 0
                        db.runInTransaction {
                            val existing = db.transactionDao().allTransactionsSync?.toMutableList() ?: mutableListOf()
                            val defaultLedgerId = LedgerManager.getDefaultLedgerIdSync(context)
                            parsed.forEach { t ->
                                if (!isDuplicateExternal(t, existing)) {
                                    t.id = 0
                                    if (t.ledgerId <= 0L) t.ledgerId = defaultLedgerId
                                    val newId = db.transactionDao().insertAndReturnId(t)
                                    if (newId > 0L) t.id = newId.toInt()
                                    existing.add(t)
                                    inserted++
                                }
                            }
                        }
                        WidgetUtils.updateAllWidgets(context.applicationContext)
                        inserted
                    } finally {
                        BackupManager.restoring = prevRestoring
                    }
                }
            }
            isBusy = false
            res.onSuccess { count ->
                BackupManager.triggerAutoUploadIfEnabled(context)
                notify("外部 JSON 导入完成：$count 笔账单")
            }
                .onFailure { err -> notify("导入失败：${err.message}") }
        }
    }

    TallySecondaryScaffold(
        title = "备份与同步",
        subtitle = if (isBusy) "正在处理..." else "",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        overlays = {
            // 第三方账单源选择抽屉
            TallyBottomSheet(
                show = showImportPicker,
                title = "选择第三方账单来源",
                onDismissRequest = { showImportPicker = false },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(innerPadding)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        THIRD_PARTY_SOURCES.forEach { (key, label) ->
                            TallyTagChip(
                                text = label,
                                selected = selectedThirdParty == key,
                                onClick = {
                                    selectedThirdParty = key
                                    showImportPicker = false
                                    importThirdPartyLauncher.launch(arrayOf("*/*"))
                                },
                            )
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }

            // 重复账单清理抽屉
            TallyBottomSheet(
                show = showDedupSheet,
                title = "重复账单扫描结果",
                onDismissRequest = { showDedupSheet = false },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(innerPadding)
                ) {
                    if (duplicateGroups.isEmpty()) {
                        TallyOverlayCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "未发现重复账单，账本数据非常干净！",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    } else {
                        Text(
                            text = if (duplicateGroups.size > 20) {
                                "共发现 ${duplicateGroups.size} 组疑似重复账单（以下预览前 20 组，清理将处理全部）"
                            } else {
                                "共发现 ${duplicateGroups.size} 组疑似重复账单"
                            },
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(8.dp))
                        TallyOverlayCard(modifier = Modifier.fillMaxWidth()) {
                            duplicateGroups.take(20).forEachIndexed { idx, group ->
                                val first = group.transactions.firstOrNull()
                                if (first != null) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "${first.category ?: "未分类"} · ${formatMoney(first.amount, first.currencySymbol ?: "¥")}（${group.transactions.size} 笔）",
                                            style = MiuixTheme.textStyles.headline2,
                                        )
                                        Text(
                                            text = formatDateTime(first.date),
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    if (idx < duplicateGroups.lastIndex && idx < 19) {
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        TextButton(
                            text = if (isBusy) "清理中..." else "一键保留每组最新并删除多余",
                            enabled = !isBusy,
                            onClick = {
                                if (isBusy) return@TextButton
                                scope.launch {
                                    isBusy = true
                                    val toDelete = duplicateGroups.flatMap { g ->
                                        g.transactions.filter { it.id != g.recommendedKeepId }
                                    }
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching { TransactionDedupEngine.deleteDuplicatesAndRollbackSync(context, toDelete) }
                                    }
                                    isBusy = false
                                    res.onSuccess { removed ->
                                        duplicateGroups = emptyList()
                                        showDedupSheet = false
                                        notify("已清理 $removed 笔重复账单")
                                    }.onFailure { err ->
                                        notify("清理失败：${err.message}")
                                    }
                                }
                            },
                            colors = ButtonDefaults.textButtonColors(
                                color = MiuixTheme.colorScheme.errorContainer,
                                textColor = MiuixTheme.colorScheme.error,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }

            TallyConfirmDialog(
                show = showDemoConfirm,
                title = if (demoMode) "退出演示模式" else "开启演示模式",
                summary = if (demoMode) "将恢复你真实的账本数据并重启应用。" else "将临时切换至演示数据集并重启应用，原数据安全保留。",
                confirmText = "确认并重启",
                onDismiss = { showDemoConfirm = false },
                onConfirm = {
                    isBusy = true
                    if (demoMode) {
                        DemoModeManager.disableDemoMode(context) {
                            demoMode = false
                            isBusy = false
                            DemoModeManager.restartToMain(context)
                        }
                    } else {
                        DemoModeManager.enableDemoMode(context) {
                            demoMode = true
                            isBusy = false
                            DemoModeManager.restartToMain(context)
                        }
                    }
                },
            )
        },
    ) { _ ->
        CardSection(title = "本地备份与导出") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                ArrowPreference(
                    title = "导出完整 ZIP 备份",
                    modifier = Modifier.preferenceFlashTarget("导出本地备份（ZIP）"),
                    summary = "包含全量账单、资产账户、储蓄目标及配置",
                    enabled = !isBusy,
                    onClick = { exportZipLauncher.launch("tally_backup_${todayTag()}.zip") },
                )
                ArrowPreference(
                    title = "从 ZIP 备份恢复",
                    modifier = Modifier.preferenceFlashTarget("从 ZIP 备份恢复"),
                    summary = "用本地备份包完整替换当前数据",
                    enabled = !isBusy,
                    onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                )
                ArrowPreference(
                    title = "导出 CSV 表格（Excel 可直接打开）",
                    modifier = Modifier.preferenceFlashTarget("导出 Excel / CSV 账单"),
                    summary = "UTF-8 CSV 格式，便于电脑查看与归档",
                    enabled = !isBusy,
                    onClick = { exportExcelLauncher.launch("tally_export_${todayTag()}.csv") },
                )
                ArrowPreference(
                    title = "导入 CSV 表格",
                    enabled = !isBusy,
                    onClick = { importExcelLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                )
                ArrowPreference(
                    title = "导入第三方账单",
                    modifier = Modifier.preferenceFlashTarget("导入第三方账单"),
                    summary = "支持微信、支付宝、一木、蜜蜂、小米、斐芽、卡皮、小星（.xls / .lch）等",
                    enabled = !isBusy,
                    onClick = { showImportPicker = true },
                )
                ArrowPreference(
                    title = "导出分类预设 JSON",
                    modifier = Modifier.preferenceFlashTarget("导出分类预设 JSON"),
                    summary = "导出收支分类与二级分类，便于备份或分享",
                    enabled = !isBusy,
                    onClick = { exportCategoryJsonLauncher.launch("柏芸记账_分类预设_${todayTag()}.json") },
                )
                ArrowPreference(
                    title = "导入分类预设 JSON",
                    modifier = Modifier.preferenceFlashTarget("导入分类预设 JSON"),
                    summary = "从分类预设 JSON 恢复收支分类与二级分类",
                    enabled = !isBusy,
                    onClick = { importCategoryJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                )
                ArrowPreference(
                    title = "导入外部 JSON（钱迹）",
                    modifier = Modifier.preferenceFlashTarget("导入外部 JSON（钱迹）"),
                    summary = "支持钱迹导出的 JSON 账单数组，自动过滤重复记录",
                    enabled = !isBusy,
                    onClick = { importExternalJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                )
            }
        }

        CardSection(title = "WebDAV 云端同步") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                SwitchPreference(
                    title = "自动云端同步",
                    modifier = Modifier.preferenceFlashTarget("WebDAV 自动同步"),
                    summary = if (lastBackupTime > 0L) {
                        "上次备份：${formatDateTime(lastBackupTime)}"
                    } else {
                        "数据变更后在后台静默上传"
                    },
                    checked = autoSync,
                    onCheckedChange = {
                        autoSync = it
                        webdavPrefs.edit()
                            .putBoolean("webdav_auto_sync", it)
                            .putString("webdav_url", urlState.text.toString().trim())
                            .putString("webdav_username", userState.text.toString().trim())
                            .putString("webdav_password", pwdState.text.toString())
                            .apply()
                    },
                )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TallyOverlayTextField(
                    state = urlState,
                    label = "WebDAV 服务器地址",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                TallyOverlayTextField(
                    state = userState,
                    label = "用户名",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                TallyOverlayTextField(
                    state = pwdState,
                    label = "应用密码",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    outputTransformation = OutputTransformation {
                        if (length > 0) replace(0, length, "•".repeat(length))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val u = urlState.text.toString().trim()
                            val usr = userState.text.toString().trim()
                            val pwd = pwdState.text.toString()
                            webdavPrefs.edit()
                                .putString("webdav_url", u)
                                .putString("webdav_username", usr)
                                .putString("webdav_password", pwd)
                                .apply()
                            if (u.isEmpty()) {
                                notify("请填写 WebDAV 地址")
                                return@Button
                            }
                            scope.launch {
                                isBusy = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val db = AppDatabase.getDatabase(context.applicationContext)
                                        BackupManager.uploadToWebDAV(
                                            context, u, usr, pwd,
                                            db.transactionDao().allTransactionsSync,
                                            db.assetAccountDao().allAssetsSync,
                                            db.goalDao().allGoalsSync,
                                        )
                                    }
                                }
                                isBusy = false
                                if (res.isSuccess) {
                                    val now = System.currentTimeMillis()
                                    webdavPrefs.edit().putLong("webdav_last_backup_time", now).apply()
                                    lastBackupTime = now
                                    notify("已上传到 WebDAV")
                                } else {
                                    notify("上传失败：${res.exceptionOrNull()?.message}")
                                }
                            }
                        },
                        enabled = !isBusy,
                        colors = primaryButtonColors(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("立即上传", style = MiuixTheme.textStyles.button)
                    }
                    Button(
                        onClick = {
                            val u = urlState.text.toString().trim()
                            val usr = userState.text.toString().trim()
                            val pwd = pwdState.text.toString()
                            webdavPrefs.edit()
                                .putString("webdav_url", u)
                                .putString("webdav_username", usr)
                                .putString("webdav_password", pwd)
                                .apply()
                            if (u.isEmpty()) {
                                notify("请填写 WebDAV 地址")
                                return@Button
                            }
                            scope.launch {
                                isBusy = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val prevRestoring = BackupManager.restoring
                                        BackupManager.restoring = true
                                        try {
                                            val data = BackupManager.downloadFromWebDAV(context, u, usr, pwd)
                                            persistBackupData(data, replaceAll = true)
                                        } finally {
                                            BackupManager.restoring = prevRestoring
                                        }
                                    }
                                }
                                isBusy = false
                                res.onSuccess { (txCount, assetCount) ->
                                    notify("云端恢复完成：$txCount 笔账单，$assetCount 个账户")
                                    DemoModeManager.restartToMain(context)
                                }.onFailure { err ->
                                    notify("恢复失败：${err.message}")
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("云端恢复", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
        }

        CardSection(title = "数据维护") {
            TallyOverlayCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                cornerRadius = AppCardRadius,
            ) {
                ArrowPreference(
                    title = "重复账单扫描与清理",
                    modifier = Modifier.preferenceFlashTarget("重复账单检测与清理"),
                    summary = "检测相同收支类型、金额且 10 分钟内重复的账单",
                    enabled = !isBusy,
                    onClick = {
                        scope.launch {
                            isBusy = true
                            val groups = withContext(Dispatchers.IO) {
                                runCatching { TransactionDedupEngine.scanDuplicateGroupsSync(context, 365, 10L * 60_000L) }
                                    .getOrDefault(emptyList())
                            }
                            isBusy = false
                            duplicateGroups = groups
                            showDedupSheet = true
                        }
                    },
                )
                SwitchPreference(
                    title = "演示模式",
                    modifier = Modifier.preferenceFlashTarget("演示数据模式"),
                    summary = "使用示例账单预览界面（开启或关闭会自动备份/恢复真实数据）",
                    checked = demoMode,
                    enabled = !isBusy,
                    onCheckedChange = { showDemoConfirm = true },
                )
            }
        }
    }
}

private fun isDuplicateExternal(newTx: Transaction, existing: List<Transaction>): Boolean =
    existing.any { ext ->
        ext.date == newTx.date &&
            ext.type == newTx.type &&
            kotlin.math.abs(ext.amount - newTx.amount) < 0.01 &&
            (ext.category ?: "") == (newTx.category ?: "") &&
            (ext.subCategory ?: "") == (newTx.subCategory ?: "") &&
            (ext.note ?: "") == (newTx.note ?: "") &&
            (ext.remark ?: "") == (newTx.remark ?: "")
    }
