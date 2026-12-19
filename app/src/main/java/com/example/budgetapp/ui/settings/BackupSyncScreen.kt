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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import com.example.budgetapp.ui.components.TallyBottomSheet
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.formatDateTime
import com.example.budgetapp.ui.components.formatMoney
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.util.DemoModeManager
import com.example.budgetapp.util.TransactionDedupEngine
import com.example.budgetapp.viewmodel.FinanceViewModel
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
    "VERIFIN" to "Verifin",
)

/**
 * 备份、导入导出、WebDAV 云同步、重复账单清理与演示模式页面。
 */
@Composable
fun BackupSyncScreen(
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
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

    fun persistBackupData(data: BackupData): Pair<Int, Int> {
        var txCount = 0
        var assetCount = 0
        data.records?.forEach { t ->
            t.id = 0
            viewModel.addTransaction(t)
            txCount++
        }
        data.assets?.forEach { a ->
            a.id = 0
            viewModel.addAsset(a)
            assetCount++
        }
        data.goals?.forEach { g ->
            g.id = 0
            viewModel.insertGoal(g)
        }
        return txCount to assetCount
    }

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
                runCatching { BackupManager.importFromZip(context, uri) }
            }
            isBusy = false
            result.onSuccess { data ->
                val (txCount, assetCount) = persistBackupData(data)
                notify("导入完成：$txCount 笔账单，$assetCount 个账户")
            }.onFailure { err ->
                notify("导入失败：${err.message}")
            }
        }
    }

    val exportExcelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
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
            notify(if (result.isSuccess) "Excel 导出成功" else "导出失败：${result.exceptionOrNull()?.message}")
        }
    }

    val importExcelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching { BackupManager.importFromExcel(context, uri) }
            }
            isBusy = false
            result.onSuccess { data ->
                val (txCount, assetCount) = persistBackupData(data)
                notify("Excel 导入完成：$txCount 笔账单，$assetCount 个账户")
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
                    val db = AppDatabase.getDatabase(context.applicationContext)
                    val assets = db.assetAccountDao().allAssetsSync
                    when (source) {
                        "WECHAT" -> BackupManager.importFromWeChat(context, uri, assets)
                        "ALIPAY" -> BackupManager.importFromAlipay(context, uri, assets)
                        "YIMU" -> BackupManager.importFromYimu(context, uri, assets)
                        "BEE" -> BackupManager.importFromBeeCount(context, uri, assets)
                        "XIAOMI" -> BackupManager.importFromXiaomi(context, uri, assets)
                        "FEIYA" -> BackupManager.importFromFeiya(context, uri, assets)
                        "KAPI" -> BackupManager.importFromKapi(context, uri, assets)
                        "XIAOQING" -> BackupManager.importFromXiaoqing(context, uri, assets)
                        else -> BackupManager.importFromVerifin(context, uri, assets)
                    }
                }
            }
            isBusy = false
            result.onSuccess { data ->
                val (txCount, _) = persistBackupData(data)
                notify("第三方账单导入完成：$txCount 笔")
            }.onFailure { err ->
                notify("导入失败：${err.message}")
            }
        }
    }

    val dateTag = remember { SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(Date()) }

    TallySecondaryScaffold(
        title = "备份与同步",
        subtitle = if (isBusy) "正在处理..." else "",
        onBack = onBack,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        SmallTitle(text = "本地备份与导出")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            ArrowPreference(
                title = "导出完整 ZIP 备份",
                summary = "包含全量账单、资产账户、储蓄目标及配置",
                enabled = !isBusy,
                onClick = { exportZipLauncher.launch("tally_backup_$dateTag.zip") },
            )
            HorizontalDivider()
            ArrowPreference(
                title = "从 ZIP 备份恢复",
                summary = "选择本地导出的备份包导入",
                enabled = !isBusy,
                onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
            )
            HorizontalDivider()
            ArrowPreference(
                title = "导出 Excel 表格",
                summary = "导出为 .xlsx 便于电脑查看与归档",
                enabled = !isBusy,
                onClick = { exportExcelLauncher.launch("tally_export_$dateTag.xlsx") },
            )
            HorizontalDivider()
            ArrowPreference(
                title = "导入 Excel 表格",
                enabled = !isBusy,
                onClick = { importExcelLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "*/*")) },
            )
            HorizontalDivider()
            ArrowPreference(
                title = "导入第三方账单",
                summary = "支持微信、支付宝、一木、蜜蜂、小米、斐芽、卡皮等",
                enabled = !isBusy,
                onClick = { showImportPicker = true },
            )
        }

        SmallTitle(text = "WebDAV 云端同步")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            SwitchPreference(
                title = "自动云端同步",
                summary = if (lastBackupTime > 0L) {
                    "上次备份：${formatDateTime(lastBackupTime)}"
                } else {
                    "数据变更后在后台静默上传"
                },
                checked = autoSync,
                onCheckedChange = {
                    autoSync = it
                    webdavPrefs.edit().putBoolean("webdav_auto_sync", it).apply()
                },
            )
            HorizontalDivider()
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(
                    state = urlState,
                    label = "WebDAV 服务器地址",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    state = userState,
                    label = "用户名",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    state = pwdState,
                    label = "应用密码",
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
                                    runCatching { BackupManager.downloadFromWebDAV(context, u, usr, pwd) }
                                }
                                isBusy = false
                                res.onSuccess { data ->
                                    val (txCount, assetCount) = persistBackupData(data)
                                    notify("云端恢复完成：$txCount 笔账单，$assetCount 个账户")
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

        SmallTitle(text = "数据维护")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            ArrowPreference(
                title = "重复账单扫描与清理",
                summary = "自动检测金额、日期与分类完全一致的重复记录",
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
            HorizontalDivider()
            SwitchPreference(
                title = "演示模式",
                summary = "使用示例账单预览界面（开启或关闭会自动备份/恢复真实数据）",
                checked = demoMode,
                enabled = !isBusy,
                onCheckedChange = { showDemoConfirm = true },
            )
        }
    }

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
                .padding(horizontal = 12.dp),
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
            Spacer(Modifier.height(16.dp))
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
                .padding(horizontal = 12.dp),
        ) {
            if (duplicateGroups.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "未发现重复账单，账本数据非常干净！",
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                Text(
                    text = "共发现 ${duplicateGroups.size} 组疑似重复账单",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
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
                    text = "一键保留每组最新并删除多余",
                    onClick = {
                        scope.launch {
                            val toDelete = duplicateGroups.flatMap { g ->
                                g.transactions.filter { it.id != g.recommendedKeepId }
                            }
                            val removed = withContext(Dispatchers.IO) {
                                TransactionDedupEngine.deleteDuplicatesAndRollbackSync(context, toDelete)
                            }
                            duplicateGroups = emptyList()
                            showDedupSheet = false
                            notify("已清理 $removed 笔重复账单")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        textColor = MiuixTheme.colorScheme.error,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    TallyConfirmDialog(
        show = showDemoConfirm,
        title = if (demoMode) "退出演示模式" else "开启演示模式",
        summary = if (demoMode) "将恢复你真实的账本数据。" else "将临时切换至演示数据集，原数据安全保留。",
        confirmText = "确认",
        onDismiss = { showDemoConfirm = false },
        onConfirm = {
            isBusy = true
            if (demoMode) {
                DemoModeManager.disableDemoMode(context) {
                    demoMode = false
                    isBusy = false
                    notify("已退出演示模式")
                }
            } else {
                DemoModeManager.enableDemoMode(context) {
                    demoMode = true
                    isBusy = false
                    notify("已开启演示模式")
                }
            }
        },
    )
}
