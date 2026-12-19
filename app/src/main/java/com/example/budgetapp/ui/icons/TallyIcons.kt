package com.example.budgetapp.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BackupData
import top.yukonga.miuix.kmp.icon.symbol.BankCards
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.PrivacySecurity
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.icon.symbol.SystemPersonalization
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * 集中管理 Tally 所有 Miuix 0.9.5-rc06 可变符号图标（100% 验证存在于 miuix-icons-symbol）。
 * 通过 lazy 缓存 ImageVector，避免重组时反复构建矢量路径。
 */
object TallyIcons {
    val Back: ImageVector by lazy { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
    val Forward: ImageVector by lazy { MiuixIcons.Symbol.ChevronForward.toImageVector() }
    val Close: ImageVector by lazy { MiuixIcons.Symbol.Close1.toImageVector() }
    val Ok: ImageVector by lazy { MiuixIcons.Symbol.Ok.toImageVector() }
    val More: ImageVector by lazy { MiuixIcons.Symbol.More.toImageVector() }
    val Refresh: ImageVector by lazy { MiuixIcons.Symbol.Refresh.toImageVector() }
    val Search: ImageVector by lazy { MiuixIcons.Symbol.Search.toImageVector() }
    val SearchClear: ImageVector by lazy { MiuixIcons.Symbol.SearchBoxClear.toImageVector() }
    val Sort: ImageVector by lazy { MiuixIcons.Symbol.Sort1.toImageVector() }
    val Settings: ImageVector by lazy { MiuixIcons.Symbol.Settings.toImageVector() }

    // 底部主导航标签（已验证存在于 Starwish / miuix-icons-symbol 0.9.5-rc06）
    val TabRecord: ImageVector by lazy { MiuixIcons.Symbol.HomeScreen.toImageVector() }
    val TabDetails: ImageVector by lazy { MiuixIcons.Symbol.Sort1.toImageVector() }
    val TabBudget: ImageVector by lazy { MiuixIcons.Symbol.Favorites.toImageVector() }
    val TabAssets: ImageVector by lazy { MiuixIcons.Symbol.BankCards.toImageVector() }
    val TabStats: ImageVector by lazy { MiuixIcons.Symbol.DigitalStatistics.toImageVector() }

    // 设置分组图标
    val Appearance: ImageVector by lazy { MiuixIcons.Symbol.SystemPersonalization.toImageVector() }
    val Backup: ImageVector by lazy { MiuixIcons.Symbol.BackupData.toImageVector() }
    val Cloud: ImageVector by lazy { MiuixIcons.Symbol.CloudFill.toImageVector() }
    val Security: ImageVector by lazy { MiuixIcons.Symbol.PrivacySecurity.toImageVector() }
    val Notifications: ImageVector by lazy { MiuixIcons.Symbol.Notifications.toImageVector() }
    val Info: ImageVector by lazy { MiuixIcons.Symbol.Info.toImageVector() }
    val Tune: ImageVector by lazy { MiuixIcons.Symbol.Tune.toImageVector() }
    val Link: ImageVector by lazy { MiuixIcons.Symbol.Link.toImageVector() }
    val Show: ImageVector by lazy { MiuixIcons.Symbol.Show.toImageVector() }
    val Hide: ImageVector by lazy { MiuixIcons.Symbol.Hide.toImageVector() }
}
