package com.example.budgetapp.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

/**
 * Tally 单 Activity 根路由栈定义（miuix-nav 0.9.5-rc06）。
 * 底部/侧边导航只切换 Shell 内 HorizontalPager，绝不往 NavBackStack push。
 */
@Serializable
sealed interface TallyRoute : NavKey {
    @Serializable
    data object Shell : TallyRoute

    @Serializable
    data object Settings : TallyRoute

    @Serializable
    data object AppearanceSettings : TallyRoute

    @Serializable
    data object FontSettings : TallyRoute

    @Serializable
    data object NavigationSettings : TallyRoute

    @Serializable
    data object CategorySettings : TallyRoute

    @Serializable
    data object LedgerManager : TallyRoute

    @Serializable
    data class AaLedger(val ledgerId: Long) : TallyRoute

    @Serializable
    data object BackupSync : TallyRoute

    @Serializable
    data object AutomationSettings : TallyRoute

    @Serializable
    data object AssistantSettings : TallyRoute

    @Serializable
    data object A11yRuleManager : TallyRoute

    @Serializable
    data object AutoAssetRules : TallyRoute

    @Serializable
    data class AiChat(val screenshotPath: String? = null) : TallyRoute

    @Serializable
    data object AiSettings : TallyRoute

    @Serializable
    data object FinancialReport : TallyRoute

    @Serializable
    data object SecuritySettings : TallyRoute

    @Serializable
    data object About : TallyRoute

    @Serializable
    data object WallpaperSettings : TallyRoute

    @Serializable
    data object DefaultPageSettings : TallyRoute

    @Serializable
    data object RecordInteractionSettings : TallyRoute

    @Serializable
    data object HapticSettings : TallyRoute

    @Serializable
    data object RecurringRules : TallyRoute

    @Serializable
    data object AutoRenewal : TallyRoute

    @Serializable
    data object OvertimeSettings : TallyRoute

    @Serializable
    data object CurrencySettings : TallyRoute

    @Serializable
    data object BudgetHistory : TallyRoute

    @Serializable
    data object ReimburseHistory : TallyRoute

    @Serializable
    data object PhotoBackupSettings : TallyRoute

    @Serializable
    data object AssetCategorySettings : TallyRoute

    @Serializable
    data object VectorLearning : TallyRoute

    @Serializable
    data object AiCategoryRules : TallyRoute

    @Serializable
    data object AutoTrackLog : TallyRoute

    @Serializable
    data object AiGuide : TallyRoute

    @Serializable
    data object UserNotice : TallyRoute

    @Serializable
    data object PrivacyPolicy : TallyRoute

    @Serializable
    data object Donate : TallyRoute

    @Serializable
    data object Onboarding : TallyRoute
}
