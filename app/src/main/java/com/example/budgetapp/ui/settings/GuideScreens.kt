package com.example.budgetapp.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ai.AiConfig
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.theme.primaryButtonColors
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.CategoryManager
import com.example.budgetapp.util.ThemeConfig
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

object OnboardingPrefs {
    private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed_v1"

    fun isCompleted(context: Context): Boolean =
        context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ONBOARDING_COMPLETED, false)

    fun markCompleted(context: Context) {
        context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).apply()
    }
}

@Composable
private fun GuideArticle(title: String, body: String) {
    CardSection(title = title) {
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp), cornerRadius = AppCardRadius) {
            Text(
                text = body.trimIndent().replace("**", ""),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

/** 新手引导页（也用于从关于页重新查看）。 */
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    onBack: (() -> Unit)? = null,
    showBackButton: Boolean = false,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE) }
    var hideOvertime by remember { mutableStateOf(ThemeConfig.isHideOvertimeEnabled(context)) }
    var subCategory by remember { mutableStateOf(CategoryManager.isSubCategoryEnabled(context)) }
    var minimalist by remember { mutableStateOf(prefs.getBoolean("minimalist_mode", false)) }
    var aiEnabled by remember { mutableStateOf(AiConfig.load(context).enabled) }

    fun persistAndFinish() {
        ThemeConfig.setHideOvertimeEnabled(context, hideOvertime)
        CategoryManager.setSubCategoryEnabled(context, subCategory)
        prefs.edit().putBoolean("minimalist_mode", minimalist).apply()
        val cfg = AiConfig.load(context)
        cfg.enabled = aiEnabled
        cfg.save(context)
        OnboardingPrefs.markCompleted(context)
        onFinish()
    }

    TallySecondaryScaffold(
        title = "欢迎使用柏芸记账",
        onBack = onBack ?: { onFinish() },
        showBackButton = showBackButton,
    ) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp), cornerRadius = AppCardRadius) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("本地优先的 Android 记账应用", style = MiuixTheme.textStyles.title3, color = MiuixTheme.colorScheme.onSurface)
                Text(
                    text = "支持多账本与 AA 分账、预算与储蓄目标、资产与负债管理、周期记账与自动续费、无障碍/小爱/AI 多方式自动记账、WebDAV 云备份与照片备注。所有核心数据默认保存在本机，密码与生物识别保护可选开启。",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        CardSection(title = "先做几个基础选择") {
            TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp), cornerRadius = AppCardRadius) {
                SwitchPreference(
                    title = "隐藏加班相关元素",
                    summary = "不需要加班工资/工时记录时可关闭入口",
                    checked = hideOvertime,
                    onCheckedChange = { hideOvertime = it },
                )
                SwitchPreference(
                    title = "启用二级分类",
                    summary = "在分类管理中为收支分类添加更细的子分类",
                    checked = subCategory,
                    onCheckedChange = { subCategory = it },
                )
                SwitchPreference(
                    title = "极简模式",
                    summary = "隐藏记账页设置按钮，长按记账页概览卡片可进入设置",
                    checked = minimalist,
                    onCheckedChange = { minimalist = it },
                )
                SwitchPreference(
                    title = "启用 AI 智能记账",
                    summary = "开启后可在 AI 模型设置中配置接口与模型（可稍后设置）",
                    checked = aiEnabled,
                    onCheckedChange = { aiEnabled = it },
                )
            }
        }
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp), cornerRadius = AppCardRadius) {
            Text(
                text = "继续即表示你已阅读并同意《用户须知》与《隐私政策》。本应用不强制登录账号，AI 与云同步功能仅在你自己配置后使用。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(16.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(
                text = "跳过",
                onClick = {
                    OnboardingPrefs.markCompleted(context)
                    onFinish()
                },
                colors = primaryTextButtonColors(),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { persistAndFinish() },
                colors = primaryButtonColors(),
                modifier = Modifier.weight(2f),
            ) {
                Text("同意并开始使用", style = MiuixTheme.textStyles.button)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun UserNoticeScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val uriHandler = LocalUriHandler.current
    TallySecondaryScaffold(title = "用户须知", onBack = onBack, showBackButton = showBackButton) { _ ->
        GuideArticle(
            "项目简介",
            """
            **柏芸记账** 是一款本地优先的 Android 原生记账应用。核心数据保存在设备本地数据库中，不强制注册账号，也不会上传到开发者服务器。

            - 支持多账本、AA 多人分账、预算与储蓄目标、资产负债、周期记账与自动续费。
            - 支持无障碍、小爱、快捷磁贴与 AI 大模型等多种记账方式。
            - 支持 WebDAV 自动云备份与本地 ZIP / CSV / JSON 导入导出。
            """,
        )
        GuideArticle(
            "自动记账与权限说明",
            """
            自动记账需要开启系统「无障碍服务」，用于识别支付完成页面并弹出记账确认窗；不会读取与记账无关的页面内容。小爱记账劫持需要 LSPosed 模块支持，仅对支持的澎湃 OS 版本生效。

            快捷磁贴、悬浮窗、拍照照片备注可能申请相机、通知或读取图片权限；拒绝不影响手动记账核心功能。
            """,
        )
        GuideArticle(
            "隐私安全承诺",
            """
            账单、资产、预算、报销与照片路径等数据默认仅保存在本机。AI 识单仅在你自己填写 API Key 后向对应模型服务发送必要的文本或截图内容；WebDAV 同步仅上传到你配置的服务器。应用锁密码使用本地哈希校验，不会上传。
            """,
        )
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = "项目源码与反馈",
                summary = "GitHub · kelsuita/Tally",
                onClick = { uriHandler.openUri("https://github.com/kelsuita/Tally") },
            )
        }
    }
}

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    TallySecondaryScaffold(title = "隐私政策", onBack = onBack, showBackButton = showBackButton) { _ ->
        GuideArticle(
            "前言",
            "本政策说明柏芸记账如何收集、使用、存储和保护你的信息。我们坚持数据最小化与本地优先原则，仅在你主动使用相关功能时处理必要信息。",
        )
        GuideArticle(
            "一、信息的收集与使用",
            """
            1. 账单、资产、预算、分类、目标等数据由你在本地录入，保存在应用本地数据库。
            2. 开启无障碍自动记账时，应用仅在支付/账单页面读取界面文本用于识别金额、商户与时间。
            3. 开启 AI 记账时，应用会将你输入或选择的文本/截图发送至你自己配置的模型接口；API Key 仅保存在本机设置中。
            4. 开启 WebDAV 备份时，应用会将备份数据上传至你填写的服务器地址。
            """,
        )
        GuideArticle(
            "二、存储与保护",
            "本地数据受 Android 系统应用沙箱保护。开启应用锁后，应用会启用系统安全窗口标记并验证密码或生物识别。请妥善保管设备与 WebDAV 凭据。",
        )
        GuideArticle(
            "三、共享、转让与公开披露",
            "除你主动配置的 AI 接口、WebDAV 服务器或系统分享功能外，我们不会向任何第三方共享、转让或公开披露你的账单数据。",
        )
        GuideArticle(
            "四、你的权利",
            "你可以随时在应用内查看、修改、导出或删除账单与资产数据，也可以在「备份与同步」中导出完整备份或清除全部应用数据（卸载应用或系统清除数据）。",
        )
        GuideArticle(
            "五、未成年人保护",
            "若你是未成年人，请在监护人同意和指导下使用本应用，并谨慎开启 AI 与云同步等联网功能。",
        )
        GuideArticle(
            "六、政策更新与联系方式",
            "本政策可能随功能更新而调整，更新后将在应用内展示。如有疑问或建议，可通过 GitHub 仓库提交反馈。",
        )
    }
}

@Composable
fun AiGuideScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    onOpenAiSettings: () -> Unit = {},
) {
    TallySecondaryScaffold(title = "AI 记账配置指南", onBack = onBack, showBackButton = showBackButton) { _ ->
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = "前往 AI 模型设置",
                summary = "填写 Base URL、API Key 与模型名称",
                onClick = onOpenAiSettings,
            )
        }
        GuideArticle(
            "应用内配置步骤",
            """
            1. 进入「设置 → AI 模型与提示词」，启用 AI 智能记账。
            2. 填写 OpenAI 兼容的 Base URL（例如 https://api.openai.com/v1）与 API Key。
            3. 填写文本模型名称；截图识单可额外填写视觉模型，语音输入可填写音频模型。
            4. 点击「测试连接」，确认文本接口连通后即可在记账页点击 AI 图标使用。
            """,
        )
        GuideArticle(
            "兼容平台与参数",
            "任何兼容 OpenAI Chat Completions 接口的服务均可使用，例如 OpenAI、DeepSeek、通义千问兼容模式、硅基流动、OpenRouter 等。若不同模型使用不同网关，可在独立接口覆写中分别填写文本/视觉/音频 Base URL 与 Key。",
        )
        GuideArticle(
            "常见问题",
            """
            - 识别不到截图：请确认已填写视觉模型或使用支持图片的模型。
            - 请求超时：检查网络、代理与 Base URL 是否包含 /v1。
            - 分类不准确：可配置「AI 分类关键字规则」，或在自定义提示词中补充你的记账习惯。
            - 担心隐私：聊天与截图仅发送至你填写的接口；不使用时可随时关闭 AI 记账。
            """,
        )
    }
}

@Composable
fun DonateScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val uriHandler = LocalUriHandler.current
    TallySecondaryScaffold(title = "赞赏支持", onBack = onBack, showBackButton = showBackButton) { _ ->
        GuideArticle(
            "感谢使用柏芸记账",
            "如果这个应用对你的日常记账有帮助，欢迎在 GitHub 关注项目、提交问题与建议，或向身边有需要的朋友推荐。你的反馈会帮助应用持续改进。",
        )
        TallyOverlayCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = "访问 GitHub 项目主页",
                summary = "查看更新记录、反馈问题与支持作者",
                onClick = { uriHandler.openUri("https://github.com/kelsuita/Tally") },
            )
        }
    }
}
