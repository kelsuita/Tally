package com.example.budgetapp.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.budgetapp.BuildConfig
import com.example.budgetapp.MyApplication
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyDialog
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.CurrencyUtils
import com.example.budgetapp.util.ThemeConfig
import kotlinx.coroutines.launch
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

/**
 * 安全锁与通用显示偏好页面。
 */
@Composable
fun SecuritySettingsScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    val prefs = remember { context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE) }
    var hasPassword by remember { mutableStateOf(prefs.getString("app_password", "").orEmpty().isNotEmpty()) }
    var singleLineRemark by remember { mutableStateOf(ThemeConfig.isSingleLineRemarkEnabled(context)) }
    var hideOvertime by remember { mutableStateOf(ThemeConfig.isHideOvertimeEnabled(context)) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val currentPinState = rememberTextFieldState()
    val pinState = rememberTextFieldState()
    val confirmPinState = rememberTextFieldState()
    var pinDialogWasEdit by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    TallySecondaryScaffold(
        title = "安全与通用",
        onBack = onBack,
        snackbarHostState = snackbarHostState,
        overlays = {
            TallyDialog(
                show = showPinDialog,
                title = if (pinDialogWasEdit) "修改应用锁密码" else "设置应用锁密码",
                onDismissRequest = { showPinDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (pinDialogWasEdit) {
                        TextField(
                            state = currentPinState,
                            label = "输入当前密码",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            outputTransformation = OutputTransformation {
                                if (length > 0) replace(0, length, "•".repeat(length))
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    TextField(
                        state = pinState,
                        label = "输入新数字密码（至少 4 位）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        outputTransformation = OutputTransformation {
                            if (length > 0) replace(0, length, "•".repeat(length))
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        state = confirmPinState,
                        label = "再次确认新密码",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        outputTransformation = OutputTransformation {
                            if (length > 0) replace(0, length, "•".repeat(length))
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pinError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = pinError.orEmpty(),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        TextButton(
                            text = "取消",
                            onClick = { showPinDialog = false },
                            colors = ButtonDefaults.textButtonColors(),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "保存",
                            onClick = {
                                if (pinDialogWasEdit) {
                                    val saved = prefs.getString("app_password", "").orEmpty()
                                    if (currentPinState.text.toString() != saved) {
                                        pinError = "当前密码不正确"
                                        return@TextButton
                                    }
                                }
                                val pwd = pinState.text.toString()
                                val confirm = confirmPinState.text.toString()
                                if (pwd.length < 4 || !pwd.all { it.isDigit() }) {
                                    pinError = "密码至少需要 4 位纯数字"
                                    return@TextButton
                                }
                                if (pwd != confirm) {
                                    pinError = "两次输入的密码不一致"
                                    return@TextButton
                                }
                                prefs.edit().putString("app_password", pwd).apply()
                                MyApplication.isUnlocked = true
                                hasPassword = true
                                pinError = null
                                showPinDialog = false
                                notify("应用锁密码已保存")
                            },
                            colors = primaryTextButtonColors(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            TallyConfirmDialog(
                show = showClearConfirm,
                title = "清除应用锁密码",
                summary = "清除后打开应用将不再需要密码或生物识别验证。",
                confirmText = "清除",
                destructive = true,
                onDismiss = { showClearConfirm = false },
                onConfirm = {
                    prefs.edit().remove("app_password").apply()
                    MyApplication.isUnlocked = true
                    hasPassword = false
                    notify("已清除应用锁密码")
                },
            )
        },
    ) { _ ->
        SmallTitle(text = "应用锁")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            ArrowPreference(
                title = if (hasPassword) "修改应用锁密码" else "设置应用锁密码",
                summary = if (hasPassword) "已启用密码保护（支持生物识别）" else "开启后进入应用需要验证密码或指纹",
                onClick = {
                    pinDialogWasEdit = hasPassword
                    pinError = null
                    currentPinState.edit { replace(0, length, "") }
                    pinState.edit { replace(0, length, "") }
                    confirmPinState.edit { replace(0, length, "") }
                    showPinDialog = true
                },
            )
            if (hasPassword) {
                HorizontalDivider()
                ArrowPreference(
                    title = "关闭并清除密码",
                    onClick = { showClearConfirm = true },
                )
            }
        }

        SmallTitle(text = "显示偏好")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            SwitchPreference(
                title = "账单备注单行显示",
                summary = "长备注超出部分使用省略号截断",
                checked = singleLineRemark,
                onCheckedChange = {
                    singleLineRemark = it
                    ThemeConfig.setSingleLineRemarkEnabled(context, it)
                },
            )
            HorizontalDivider()
            SwitchPreference(
                title = "隐藏加班相关元素",
                checked = hideOvertime,
                onCheckedChange = {
                    hideOvertime = it
                    ThemeConfig.setHideOvertimeEnabled(context, it)
                },
            )
        }

        SmallTitle(text = "支持的币种")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            FlowRow(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CurrencyUtils.CURRENCY_DISPLAY.forEach { display ->
                    TallyTagChip(text = display, selected = false)
                }
            }
        }
    }
}

/**
 * 关于柏芸记账与开源许可页面。
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    val licenses = remember {
        listOf(
            "Miuix Compose Multiplatform" to "Apache-2.0 · 0.9.5-rc06",
            "AndroidLiquidGlass / Backdrop" to "Apache-2.0 · Kyant0",
            "Jetpack Compose & AndroidX" to "Apache-2.0 · Google",
            "Room Persistence Library" to "Apache-2.0 · Google",
            "ONNX Runtime Android" to "MIT · Microsoft",
            "OkHttp & Gson & ZXing" to "Apache-2.0",
            "Apache POI" to "Apache-2.0",
            "Lunar Java" to "MIT · 6tail",
        )
    }

    TallySecondaryScaffold(
        title = "关于",
        onBack = onBack,
    ) { _ ->
        SmallTitle(text = "应用信息")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "柏芸记账 · Tally",
                    style = MiuixTheme.textStyles.title2,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "包名：${BuildConfig.APPLICATION_ID}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TallyTagChip(text = "Miuix 0.9.5-rc06", selected = true)
                    TallyTagChip(text = "OS4 Glass", selected = false)
                    TallyTagChip(text = "Liquid Glass", selected = false)
                }
            }
        }

        SmallTitle(text = "开源许可")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        ) {
            licenses.forEachIndexed { idx, (name, info) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = name,
                        style = MiuixTheme.textStyles.headline2,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = info,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (idx < licenses.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}
