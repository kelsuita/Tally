package com.example.budgetapp.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.util.HapticUtils
import com.example.budgetapp.util.ThemeConfig
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
private fun rememberInteractionNotifier(): Pair<SnackbarHostState, (String) -> Unit> {
    val scope = rememberCoroutineScope()
    val host = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, host) {
        { msg -> scope.launch { host.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }
    return host to notify
}

/** 默认启动页与明细快捷按钮设置页。 */
@Composable
fun DefaultPageSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE) }
    val (snackbarHostState, notify) = rememberInteractionNotifier()
    var defaultPage by remember { mutableStateOf(prefs.getInt("default_page", 0)) }
    var detailsQuickButton by remember { mutableStateOf(prefs.getBoolean("details_quick_button", true)) }
    val pageLabels = remember { listOf("记账", "明细", "预算", "资产", "统计") }

    TallySecondaryScaffold(
        title = "默认页面设置",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            SettingsDropdownRow(
                title = "启动时默认页面",
                summary = "每次打开应用后停留在指定标签页",
                items = pageLabels,
                selectedIndex = defaultPage.coerceIn(0, pageLabels.lastIndex),
                onSelectedIndexChange = {
                    defaultPage = it
                    prefs.edit().putInt("default_page", it).apply()
                    notify("默认页面已设为「${pageLabels[it]}」")
                },
            )
            SwitchPreference(
                title = "明细页快捷记账按钮",
                summary = "在明细页面右下角显示「记一笔」悬浮按钮",
                checked = detailsQuickButton,
                onCheckedChange = {
                    detailsQuickButton = it
                    prefs.edit().putBoolean("details_quick_button", it).apply()
                },
            )
        }
    }
}

/** 记账与交互偏好页（默认显示模式、快捷按钮、极简模式、振动）。 */
@Composable
fun RecordInteractionSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    onOpenDefaultPage: () -> Unit = {},
    onOpenHaptic: () -> Unit = {},
    onOpenOvertime: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE) }
    val (snackbarHostState, notify) = rememberInteractionNotifier()
    val hideOvertime = remember { ThemeConfig.isHideOvertimeEnabled(context) }
    var displayMode by remember { mutableStateOf(prefs.getInt("default_record_mode", 0)) }
    var quickMode by remember { mutableStateOf(prefs.getInt("quick_record_mode", 0)) }
    var minimalist by remember { mutableStateOf(prefs.getBoolean("minimalist_mode", false)) }
    var hapticEnabled by remember { mutableStateOf(HapticUtils.isEnabled(context)) }

    val displayLabels = if (hideOvertime) {
        listOf("结余", "收入", "支出")
    } else {
        listOf("结余", "收入", "支出", "加班工资", "加班工时")
    }
    val quickLabels = listOf("进入账单详情页", "直接记一笔", "打开 AI 记账助手")

    TallySecondaryScaffold(
        title = "记账与交互",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        CardSection(title = "记账首页显示") {
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                SettingsDropdownRow(
                    title = "记账页默认显示",
                    summary = "控制记账页列表默认筛选的收支模式",
                    items = displayLabels,
                    selectedIndex = displayMode.coerceIn(0, displayLabels.lastIndex),
                    onSelectedIndexChange = {
                        displayMode = it
                        prefs.edit().putInt("default_record_mode", it).apply()
                    },
                )
                SettingsDropdownRow(
                    title = "快捷记账按钮行为",
                    summary = "点击记账页快捷入口时执行的动作",
                    items = quickLabels,
                    selectedIndex = quickMode.coerceIn(0, quickLabels.lastIndex),
                    onSelectedIndexChange = {
                        quickMode = it
                        prefs.edit().putInt("quick_record_mode", it).apply()
                    },
                )
                SwitchPreference(
                    title = "极简模式",
                    summary = "隐藏记账页设置按钮，长按记账页概览卡片可进入设置",
                    checked = minimalist,
                    onCheckedChange = {
                        minimalist = it
                        prefs.edit().putBoolean("minimalist_mode", it).apply()
                    },
                )
            }
        }
        CardSection(title = "更多设置") {
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                ArrowPreference(
                    title = "默认启动页面与明细快捷按钮",
                    summary = "设置打开应用默认停留的页面",
                    onClick = onOpenDefaultPage,
                )
                ArrowPreference(
                    title = "加班薪资标准",
                    summary = "设置工作日与节假日时薪，用于加班工资记录",
                    onClick = onOpenOvertime,
                )
            }
        }
        CardSection(title = "振动反馈") {
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                SwitchPreference(
                    title = "振动反馈",
                    summary = "关闭后全局禁用按钮与交互触感反馈",
                    checked = hapticEnabled,
                    onCheckedChange = {
                        hapticEnabled = it
                        HapticUtils.setEnabled(context, it)
                        if (it) notify("已开启振动反馈") else notify("已关闭振动反馈")
                    },
                )
                ArrowPreference(
                    title = "振动控件细分",
                    summary = "已启用 ${HapticUtils.getEnabledScopeCount(context)} / ${HapticUtils.Scope.values().size} 项",
                    enabled = hapticEnabled,
                    onClick = onOpenHaptic,
                )
            }
        }
    }
}

/** 振动控件细分设置页。 */
@Composable
fun HapticSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val (snackbarHostState, notify) = rememberInteractionNotifier()
    var enabled by remember { mutableStateOf(HapticUtils.isEnabled(context)) }
    val scopeStates = remember {
        mutableStateMapOf<HapticUtils.Scope, Boolean>().apply {
            HapticUtils.Scope.values().forEach { put(it, HapticUtils.isScopeFlagEnabled(context, it)) }
        }
    }

    TallySecondaryScaffold(
        title = "振动控件细分",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            SwitchPreference(
                title = "总振动开关",
                summary = "关闭后所有控件均不触发振动",
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    HapticUtils.setEnabled(context, it)
                    notify(if (it) "已开启振动" else "已关闭振动")
                },
            )
        }
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            HapticUtils.Scope.values().forEach { scope ->
                SwitchPreference(
                    title = scope.title,
                    summary = scope.summary,
                    checked = scopeStates[scope] ?: true,
                    enabled = enabled,
                    onCheckedChange = { checked ->
                        scopeStates[scope] = checked
                        HapticUtils.setScopeEnabled(context, scope, checked)
                    },
                )
            }
        }
    }
}
