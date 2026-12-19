package com.example.budgetapp.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.navigation.TallyRoute
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

enum class SettingsSearchGroup(val label: String) {
    Appearance("外观与主题"),
    Font("字体设置"),
    Navigation("底部导航栏"),
    Category("分类预设管理"),
    Ledger("多账本与 AA 记账"),
    Report("财务月报与年报"),
    Backup("备份与 WebDAV 同步"),
    AiChat("AI 记账助手"),
    AiSettings("AI 模型与提示词"),
    Automation("自动记账与自动化"),
    Security("安全与通用"),
    About("关于柏芸记账"),
}

data class SettingsSearchEntry(
    val group: SettingsSearchGroup,
    val title: String,
    val summary: String?,
    val ancestors: List<String>,
    val targetRoute: TallyRoute,
    val flashKey: String = title,
) {
    val breadcrumb: String get() = (ancestors + title).joinToString(" / ")
}

data class SettingsSearchScope(
    val monetEnabled: Boolean = false,
    val effectiveKeyColor: Int = 0,
    val shaderSupported: Boolean = true,
    val blurActive: Boolean = true,
    val floatingNavBar: Boolean = true,
    val floatingNavBarStyle: Int = 1,
    val multiLedgerEnabled: Boolean = false,
    val hasAppLock: Boolean = false,
    val aiEnabled: Boolean = false,
    val predictiveBackFixVisible: Boolean = true,
)

fun settingsSearchIndex(scope: SettingsSearchScope): List<SettingsSearchEntry> = buildList {
    fun entry(
        group: SettingsSearchGroup,
        title: String,
        targetRoute: TallyRoute,
        summary: String? = null,
        section: String? = null,
        flashKey: String = title,
    ) = add(
        SettingsSearchEntry(
            group = group,
            title = title,
            summary = summary,
            ancestors = listOfNotNull(group.label, section),
            targetRoute = targetRoute,
            flashKey = flashKey,
        ),
    )

    // 外观与主题
    entry(
        SettingsSearchGroup.Appearance,
        "浅色模式 / 深色模式 / 跟随系统",
        TallyRoute.AppearanceSettings,
        summary = "切换应用明暗主题",
        flashKey = "跟随系统",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "Monet 动态取色",
        TallyRoute.AppearanceSettings,
        summary = "基于壁纸或预置种子色生成 Miuix 调色板",
        section = "主题与色彩",
    )
    if (scope.monetEnabled) {
        entry(
            SettingsSearchGroup.Appearance,
            "种子颜色",
            TallyRoute.AppearanceSettings,
            section = "主题与色彩",
        )
        entry(
            SettingsSearchGroup.Appearance,
            "深色模式纯黑背景",
            TallyRoute.AppearanceSettings,
            summary = "OLED 屏幕下使用 #000000 纯黑画布",
            section = "主题与色彩",
        )
        if (scope.effectiveKeyColor != 0) {
            entry(
                SettingsSearchGroup.Appearance,
                "调色板风格",
                TallyRoute.AppearanceSettings,
                section = "主题与色彩",
            )
            entry(
                SettingsSearchGroup.Appearance,
                "色彩规范",
                TallyRoute.AppearanceSettings,
                section = "主题与色彩",
            )
        }
    }
    entry(
        SettingsSearchGroup.Appearance,
        "实时背景模糊",
        TallyRoute.AppearanceSettings,
        summary = if (scope.shaderSupported) "启用顶栏/底栏与弹窗实时模糊" else "需 Android 13+",
        section = "主题与色彩",
    )
    if (scope.blurActive) {
        entry(
            SettingsSearchGroup.Appearance,
            "OS4 Glass 材质",
            TallyRoute.AppearanceSettings,
            summary = "顶栏、对话框与抽屉采用 Miuix 0.9.5 Glass 风格",
            section = "主题与色彩",
        )
    }
    entry(
        SettingsSearchGroup.Appearance,
        "底部导航栏",
        TallyRoute.AppearanceSettings,
        summary = "悬浮样式、Liquid Glass 模糊强度与标签显隐",
        section = "交互与显示",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "预测性返回",
        TallyRoute.AppearanceSettings,
        summary = "使用系统预测性返回手势动画",
        section = "交互与显示",
    )
    if (scope.predictiveBackFixVisible) {
        entry(
            SettingsSearchGroup.Appearance,
            "预测性返回修复",
            TallyRoute.AppearanceSettings,
            summary = "部分设备缺少逐帧进度时的预览补偿",
            section = "交互与显示",
        )
    }
    entry(
        SettingsSearchGroup.Appearance,
        "边缘侧滑返回",
        TallyRoute.AppearanceSettings,
        section = "交互与显示",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "Pager 手势拦截",
        TallyRoute.AppearanceSettings,
        section = "交互与显示",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "全局界面缩放",
        TallyRoute.AppearanceSettings,
        summary = "调整字体与组件比例",
        section = "交互与显示",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "自定义背景壁纸",
        TallyRoute.WallpaperSettings,
        summary = "日/夜壁纸、裸露文字颜色与标题栏背景样式",
        section = "主题与色彩",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "记账与交互",
        TallyRoute.RecordInteractionSettings,
        summary = "记账页默认显示、快捷按钮行为、极简模式与振动",
        section = "交互与显示",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "默认启动页面",
        TallyRoute.DefaultPageSettings,
        summary = "启动默认停留页面与明细页快捷记账按钮",
        section = "交互与显示",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "振动反馈",
        TallyRoute.HapticSettings,
        summary = "振动总开关与控件细分",
        section = "交互与显示",
    )
    entry(
        SettingsSearchGroup.Appearance,
        "振动控件细分",
        TallyRoute.HapticSettings,
        section = "交互与显示",
    )

    // 字体子页
    entry(
        SettingsSearchGroup.Font,
        "自定义字体",
        TallyRoute.FontSettings,
        summary = "跟随系统 / 梦源宋体 Full VF / 自定义字体导入",
        flashKey = "字体选择",
    )
    entry(
        SettingsSearchGroup.Font,
        "字体选择",
        TallyRoute.FontSettings,
        summary = "选择系统字体、梦源宋体或导入本地字体",
    )
    entry(
        SettingsSearchGroup.Font,
        "字体生效范围",
        TallyRoute.FontSettings,
        summary = "全部生效 / 仅标题生效 / 仅正文生效",
    )
    entry(
        SettingsSearchGroup.Font,
        "字体粗细",
        TallyRoute.FontSettings,
        summary = "可变字体字重滑块（100–900）",
    )

    // 底部导航栏子页
    entry(
        SettingsSearchGroup.Navigation,
        "悬浮底部导航栏",
        TallyRoute.NavigationSettings,
        summary = "关闭则恢复贴底标准 Miuix 导航栏",
    )
    if (scope.floatingNavBar) {
        entry(
            SettingsSearchGroup.Navigation,
            "悬浮导航栏风格",
            TallyRoute.NavigationSettings,
            summary = "Miuix 悬浮 / OS4 Glass / Liquid Glass",
        )
        if (scope.floatingNavBarStyle == 2) {
            entry(
                SettingsSearchGroup.Navigation,
                "Liquid Glass 模糊强度",
                TallyRoute.NavigationSettings,
                summary = "调节液态玻璃折射模糊半径",
            )
        }
    }
    entry(SettingsSearchGroup.Navigation, "显示「明细」标签", TallyRoute.NavigationSettings, section = "主导航标签")
    entry(SettingsSearchGroup.Navigation, "显示「预算」标签", TallyRoute.NavigationSettings, section = "主导航标签")
    entry(SettingsSearchGroup.Navigation, "显示「资产」标签", TallyRoute.NavigationSettings, section = "主导航标签")

    // 分类
    entry(
        SettingsSearchGroup.Category,
        "分类预设管理",
        TallyRoute.CategorySettings,
        summary = "收支分类增删排序与二级分类管理",
    )
    entry(
        SettingsSearchGroup.Category,
        "资产分类设置",
        TallyRoute.AssetCategorySettings,
        summary = "启用资产分类并管理账户分类列表",
    )

    // 多账本与 AA
    entry(
        SettingsSearchGroup.Ledger,
        "启用多账本模式",
        TallyRoute.LedgerManager,
        summary = "独立管理个人、旅行、家庭账本",
    )
    entry(
        SettingsSearchGroup.Ledger,
        "AA 分账账本",
        TallyRoute.LedgerManager,
        summary = "多人共同记账与自动结算",
    )
    entry(
        SettingsSearchGroup.Ledger,
        "AA 同步服务配置",
        TallyRoute.LedgerManager,
        summary = "服务器地址与创建口令",
    )
    entry(
        SettingsSearchGroup.Ledger,
        "接管自动/静默记账",
        TallyRoute.LedgerManager,
        summary = "在 AA 账本详情页开启自动记账接管",
    )

    // 财务报告
    entry(
        SettingsSearchGroup.Report,
        "财务月报与年报",
        TallyRoute.FinancialReport,
        summary = "收支画像、消费习惯亮点与 AI 点评",
    )
    entry(SettingsSearchGroup.Report, "预算历史", TallyRoute.BudgetHistory, summary = "月度预算结余与目标达成时间线")
    entry(SettingsSearchGroup.Report, "报销历史", TallyRoute.ReimburseHistory, summary = "历史报销与退款核销记录")
    entry(SettingsSearchGroup.Report, "周期记账规则", TallyRoute.RecurringRules, summary = "按天/周/月/年自动生成周期账单")
    entry(SettingsSearchGroup.Report, "自动续费管理", TallyRoute.AutoRenewal, summary = "会员与订阅续费项目管理")
    entry(SettingsSearchGroup.Report, "加班薪资标准", TallyRoute.OvertimeSettings, summary = "月薪底薪与工作日/节假日时薪")
    entry(SettingsSearchGroup.Report, "货币单位设置", TallyRoute.CurrencySettings, summary = "默认货币、多币种与单币种模式")

    // 备份与同步
    entry(SettingsSearchGroup.Backup, "导出本地备份（ZIP）", TallyRoute.BackupSync, section = "本地备份与导出")
    entry(SettingsSearchGroup.Backup, "从 ZIP 备份恢复", TallyRoute.BackupSync, section = "本地备份与导出")
    entry(SettingsSearchGroup.Backup, "导出 Excel / CSV 账单", TallyRoute.BackupSync, section = "本地备份与导出")
    entry(SettingsSearchGroup.Backup, "导入第三方账单", TallyRoute.BackupSync, summary = "微信/支付宝/一木/蜜蜂/小米等", section = "本地备份与导出")
    entry(SettingsSearchGroup.Backup, "导出分类预设 JSON", TallyRoute.BackupSync, summary = "备份或分享收支分类与二级分类", section = "本地备份与导出")
    entry(SettingsSearchGroup.Backup, "导入分类预设 JSON", TallyRoute.BackupSync, summary = "从 JSON 恢复分类预设", section = "本地备份与导出")
    entry(SettingsSearchGroup.Backup, "导入外部 JSON（钱迹）", TallyRoute.BackupSync, summary = "从钱迹 JSON 导入账单", section = "本地备份与导出")
    entry(SettingsSearchGroup.Backup, "照片备注与备份", TallyRoute.PhotoBackupSettings, summary = "选择照片备份目录与截图自动保存", section = "数据维护")
    entry(SettingsSearchGroup.Backup, "WebDAV 自动同步", TallyRoute.BackupSync, section = "WebDAV 云端同步")
    entry(SettingsSearchGroup.Backup, "重复账单检测与清理", TallyRoute.BackupSync, section = "数据维护")
    entry(SettingsSearchGroup.Backup, "演示数据模式", TallyRoute.BackupSync, section = "数据维护")

    // AI 助手 & AI 设置
    entry(SettingsSearchGroup.AiChat, "AI 记账助手", TallyRoute.AiChat(), summary = "自然语言记账、识别草稿确认与账单问答")
    entry(SettingsSearchGroup.AiSettings, "启用 AI 记账助手", TallyRoute.AiSettings, section = "基础开关")
    entry(SettingsSearchGroup.AiSettings, "保存对话历史", TallyRoute.AiSettings, section = "基础开关")
    entry(SettingsSearchGroup.AiSettings, "显示预设提问", TallyRoute.AiSettings, section = "基础开关")
    entry(SettingsSearchGroup.AiSettings, "静默记账模式", TallyRoute.AiSettings, section = "基础开关")
    entry(SettingsSearchGroup.AiSettings, "API 接口与模型配置", TallyRoute.AiSettings, summary = "OpenAI 兼容 Base URL、API Key 与模型", section = "接口与模型")
    entry(SettingsSearchGroup.AiSettings, "自定义提示词", TallyRoute.AiSettings, section = "自定义提示词")
    entry(SettingsSearchGroup.AiSettings, "截图自动保存为照片备注", TallyRoute.AiSettings, section = "基础开关")
    entry(SettingsSearchGroup.AiSettings, "独立接口覆写", TallyRoute.AiSettings, summary = "文本 / 视觉 / 音频模型独立 Base URL 与 Key", section = "接口与模型")
    entry(SettingsSearchGroup.AiSettings, "AI 分类关键字规则", TallyRoute.AiCategoryRules, summary = "按备注关键字强制匹配分类", section = "AI 规则与帮助")
    entry(SettingsSearchGroup.AiSettings, "AI 记账使用指南", TallyRoute.AiGuide, summary = "配置步骤与常见问题", section = "AI 规则与帮助")

    // 自动化
    entry(SettingsSearchGroup.Automation, "启用自动记账监听", TallyRoute.AutomationSettings, section = "无障碍自动记账")
    entry(SettingsSearchGroup.Automation, "记账助手设置", TallyRoute.AssistantSettings, summary = "触发关键词、核心模块与 Shizuku 后台保活", section = "无障碍自动记账")
    entry(SettingsSearchGroup.Automation, "触发关键词管理", TallyRoute.AssistantSettings, summary = "按应用配置支出/收入触发关键词", section = "触发关键词管理")
    entry(SettingsSearchGroup.Automation, "无障碍规则管理", TallyRoute.A11yRuleManager, summary = "规则集编辑、导入导出、节点点选与沙盒试跑", section = "无障碍自动记账")
    entry(SettingsSearchGroup.Automation, "规则引擎识别", TallyRoute.A11yRuleManager, section = "引擎配置")
    entry(SettingsSearchGroup.Automation, "自动资产关联", TallyRoute.AutoAssetRules, summary = "按应用与关键词自动匹配资产账户", section = "无障碍自动记账")
    entry(SettingsSearchGroup.Automation, "自动关联资产账户", TallyRoute.AutoAssetRules, section = "常规设置")
    entry(SettingsSearchGroup.Automation, "自动记账防重检测", TallyRoute.AutomationSettings, section = "无障碍自动记账")
    entry(SettingsSearchGroup.Automation, "抓取日志记录", TallyRoute.AutomationSettings, section = "无障碍自动记账")
    entry(SettingsSearchGroup.Automation, "启用小爱记账劫持", TallyRoute.AutomationSettings, section = "澎湃 OS 4 小爱 AI 记账劫持")
    entry(SettingsSearchGroup.Automation, "启用 BGE 本地向量分类", TallyRoute.AutomationSettings, section = "本地文本向量智能分类（BGE）")
    entry(SettingsSearchGroup.Automation, "运行日志与节点快照", TallyRoute.AutoTrackLog, summary = "运行日志筛选、导出与无障碍节点快照", section = "无障碍自动记账")
    entry(SettingsSearchGroup.Automation, "本地向量模型", TallyRoute.VectorLearning, summary = "学习本机账单或 CSV、重建锚点与清空向量库", section = "本地文本向量智能分类（BGE）")

    // 安全与通用
    entry(
        SettingsSearchGroup.Security,
        if (scope.hasAppLock) "修改应用锁密码" else "设置应用锁密码",
        TallyRoute.SecuritySettings,
        summary = "应用密码锁与生物识别保护",
        section = "应用锁",
        flashKey = "应用锁密码",
    )
    if (scope.hasAppLock) {
        entry(
            SettingsSearchGroup.Security,
            "关闭并清除密码",
            TallyRoute.SecuritySettings,
            section = "应用锁",
        )
    }
    entry(SettingsSearchGroup.Security, "账单备注单行显示", TallyRoute.SecuritySettings, section = "显示偏好")
    entry(SettingsSearchGroup.Security, "隐藏加班相关元素", TallyRoute.SecuritySettings, section = "显示偏好")
    entry(SettingsSearchGroup.Security, "启用生物识别解锁", TallyRoute.SecuritySettings, section = "应用锁")
    entry(SettingsSearchGroup.Security, "支持的币种", TallyRoute.SecuritySettings)

    // 关于
    entry(SettingsSearchGroup.About, "关于柏芸记账", TallyRoute.About, summary = "版本信息、包名、仓库与开源致谢")
    entry(SettingsSearchGroup.About, "用户须知", TallyRoute.UserNotice)
    entry(SettingsSearchGroup.About, "隐私政策", TallyRoute.PrivacyPolicy)
    entry(SettingsSearchGroup.About, "新手引导", TallyRoute.Onboarding)
    entry(SettingsSearchGroup.About, "赞赏支持", TallyRoute.Donate)
}

fun searchSettings(
    query: String,
    index: List<SettingsSearchEntry>,
): List<Pair<SettingsSearchGroup, List<SettingsSearchEntry>>> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    return index
        .filter {
            it.title.contains(q, ignoreCase = true) ||
                it.summary?.contains(q, ignoreCase = true) == true ||
                it.breadcrumb.contains(q, ignoreCase = true)
        }
        .sortedBy { if (it.title.contains(q, ignoreCase = true)) 0 else 1 }
        .groupBy { it.group }
        .toList()
}

/**
 * 全屏 Miuix 0.9.5 GlassSearchOverlay（对齐星愿 SettingsSearchOverlay）。
 */
@Composable
fun SettingsSearchOverlay(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    scope: SettingsSearchScope,
    blurEnabled: Boolean,
    wideLayout: Boolean,
    onEntryClick: (SettingsSearchEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val layoutDirection = LocalLayoutDirection.current
    val listState = rememberLazyListState()
    val index = remember(scope) { settingsSearchIndex(scope) }

    LaunchedEffect(expanded) {
        if (expanded) listState.scrollToItem(0)
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val baseSide = if (wideLayout) 32.dp else 12.dp
    val sideStart = maxOf(baseSide, cutout.calculateStartPadding(layoutDirection))
    val sideEnd = maxOf(baseSide, cutout.calculateEndPadding(layoutDirection))
    val headerReserve = statusTop +
        GlassSearchOverlayDefaults.BarHeight +
        GlassSearchOverlayDefaults.VerticalPadding * 2 +
        8.dp

    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        label = "搜索设置项",
        scrollOffset = {
            if (listState.firstVisibleItemIndex > 0) 100f
            else listState.firstVisibleItemScrollOffset.toFloat()
        },
        blurEnabled = blurEnabled,
        searchIcon = TallyIcons.Search,
        closeIcon = TallyIcons.Close,
    ) { query ->
        LaunchedEffect(query) {
            listState.scrollToItem(0)
        }
        val groups = remember(query, index) { searchSettings(query, index) }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = sideStart,
                end = sideEnd,
                top = headerReserve,
                bottom = navBottom + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (query.isNotBlank() && groups.isEmpty()) {
                item(key = "settings_search_empty") {
                    SearchResultWidthSlot(wideLayout = wideLayout) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .squircleSurface(
                                            color = MiuixTheme.colorScheme.secondaryContainer,
                                            cornerRadius = 15.dp,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = TallyIcons.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        tint = MiuixTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                Text(
                                    text = "未找到相关设置项",
                                    style = MiuixTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "试试搜索“模糊”、“Monet”、“WebDAV”或“密码”",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
            groups.forEach { (group, entries) ->
                item(key = "search_${group.name}") {
                    SearchResultWidthSlot(wideLayout = wideLayout) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                            Column(Modifier.fillMaxWidth()) {
                                entries.forEachIndexed { entryIndex, entry ->
                                    SettingsSearchResultRow(
                                        entry = entry,
                                        query = query,
                                        showIcon = entryIndex == 0,
                                        onClick = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            onEntryClick(entry)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultWidthSlot(
    wideLayout: Boolean,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .then(if (wideLayout) Modifier.widthIn(max = 880.dp) else Modifier)
                .fillMaxWidth(),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsSearchResultRow(
    entry: SettingsSearchEntry,
    query: String,
    showIcon: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showIcon) {
            SettingsSearchGroupIcon(entry.group)
            Spacer(Modifier.width(14.dp))
        } else {
            Spacer(Modifier.width(42.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = highlightedMatch(entry.title, query),
                style = MiuixTheme.textStyles.headline1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.breadcrumb,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsSearchGroupIcon(group: SettingsSearchGroup) {
    when (group) {
        SettingsSearchGroup.Appearance -> SettingsEntryIcon(SettingsAccents.Purple, TallyIcons.Appearance)
        SettingsSearchGroup.Font -> SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Tune)
        SettingsSearchGroup.Navigation -> SettingsEntryIcon(SettingsAccents.Purple, TallyIcons.Tune)
        SettingsSearchGroup.Category -> SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Tags)
        SettingsSearchGroup.Ledger -> SettingsEntryIcon(SettingsAccents.Blue, TallyIcons.Book)
        SettingsSearchGroup.Report -> SettingsEntryIcon(SettingsAccents.Green, TallyIcons.TabStats)
        SettingsSearchGroup.Backup -> SettingsEntryIcon(SettingsAccents.Blue, TallyIcons.Cloud)
        SettingsSearchGroup.AiChat -> SettingsEntryIcon(SettingsAccents.Purple, TallyIcons.Notes)
        SettingsSearchGroup.AiSettings -> SettingsEntryIcon(SettingsAccents.Orange, TallyIcons.Tune)
        SettingsSearchGroup.Automation -> SettingsEntryIcon(SettingsAccents.Red, TallyIcons.Notifications)
        SettingsSearchGroup.Security -> SettingsEntryIcon(SettingsAccents.Green, TallyIcons.Security)
        SettingsSearchGroup.About -> SettingsEntryIcon(SettingsAccents.Gray, TallyIcons.Info)
    }
}

@Composable
private fun highlightedMatch(title: String, query: String): AnnotatedString {
    val q = query.trim()
    val accent = MiuixTheme.colorScheme.primary
    return remember(title, q, accent) {
        if (q.isEmpty()) {
            AnnotatedString(title)
        } else {
            buildAnnotatedString {
                var cursor = 0
                while (true) {
                    val idx = title.indexOf(q, startIndex = cursor, ignoreCase = true)
                    if (idx < 0) {
                        append(title.substring(cursor))
                        break
                    }
                    append(title.substring(cursor, idx))
                    withStyle(SpanStyle(color = accent)) {
                        append(title.substring(idx, idx + q.length))
                    }
                    cursor = idx + q.length
                }
            }
        }
    }
}
