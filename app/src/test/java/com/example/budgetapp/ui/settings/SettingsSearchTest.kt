package com.example.budgetapp.ui.settings

import com.example.budgetapp.ui.navigation.TallyRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {

    @Test
    fun blankQueryReturnsEmptyResults() {
        val index = settingsSearchIndex(SettingsSearchScope())
        assertTrue(searchSettings("", index).isEmpty())
        assertTrue(searchSettings("   ", index).isEmpty())
    }

    @Test
    fun monetChildrenHiddenWhenMonetDisabled() {
        val off = settingsSearchIndex(SettingsSearchScope(monetEnabled = false))
        assertFalse(off.any { it.title == "种子颜色" })
        assertFalse(off.any { it.title == "调色板风格" })
        assertFalse(off.any { it.title == "色彩规范" })

        val onWithSeed = settingsSearchIndex(SettingsSearchScope(monetEnabled = true, effectiveKeyColor = 1))
        assertTrue(onWithSeed.any { it.title == "种子颜色" })
        assertTrue(onWithSeed.any { it.title == "调色板风格" })
        assertTrue(onWithSeed.any { it.title == "色彩规范" })
    }

    @Test
    fun liquidBlurOnlyIndexedWhenLiquidStyleActive() {
        val glassStyle = settingsSearchIndex(
            SettingsSearchScope(floatingNavBar = true, floatingNavBarStyle = 1),
        )
        assertFalse(glassStyle.any { it.title == "Liquid Glass 模糊强度" })

        val liquidDisabled = settingsSearchIndex(
            SettingsSearchScope(floatingNavBar = false, floatingNavBarStyle = 2),
        )
        assertFalse(liquidDisabled.any { it.title == "Liquid Glass 模糊强度" })

        val liquidActive = settingsSearchIndex(
            SettingsSearchScope(floatingNavBar = true, floatingNavBarStyle = 2),
        )
        val entry = liquidActive.first { it.title == "Liquid Glass 模糊强度" }
        assertEquals(TallyRoute.NavigationSettings, entry.targetRoute)
    }

    @Test
    fun appLockClearEntryTracksLockState() {
        val unlocked = settingsSearchIndex(SettingsSearchScope(hasAppLock = false))
        assertFalse(unlocked.any { it.title == "关闭并清除密码" })
        assertTrue(unlocked.any { it.title == "设置应用锁密码" })

        val locked = settingsSearchIndex(SettingsSearchScope(hasAppLock = true))
        assertTrue(locked.any { it.title == "关闭并清除密码" })
        assertTrue(locked.any { it.title == "修改应用锁密码" })
    }

    @Test
    fun fontAndPredictiveBackEntriesTargetExpectedRoutes() {
        val index = settingsSearchIndex(SettingsSearchScope())
        assertEquals(TallyRoute.FontSettings, index.first { it.title == "自定义字体" }.targetRoute)
        assertEquals(TallyRoute.FontSettings, index.first { it.title == "字体选择" }.targetRoute)
        assertEquals(TallyRoute.FontSettings, index.first { it.title == "字体生效范围" }.targetRoute)
        assertEquals(TallyRoute.FontSettings, index.first { it.title == "字体粗细" }.targetRoute)
        assertEquals(TallyRoute.AppearanceSettings, index.first { it.title == "预测性返回" }.targetRoute)
        assertEquals(TallyRoute.AppearanceSettings, index.first { it.title == "预测性返回修复" }.targetRoute)
    }

    @Test
    fun titleMatchRanksBeforeBreadcrumbOrSummaryMatch() {
        val index = listOf(
            SettingsSearchEntry(
                group = SettingsSearchGroup.Backup,
                title = "导出记录",
                summary = "包含模糊搜索配置",
                ancestors = listOf("备份"),
                targetRoute = TallyRoute.BackupSync,
            ),
            SettingsSearchEntry(
                group = SettingsSearchGroup.Appearance,
                title = "实时背景模糊",
                summary = "开启渲染模糊",
                ancestors = listOf("外观与主题"),
                targetRoute = TallyRoute.AppearanceSettings,
            ),
        )
        val groups = searchSettings("模糊", index)
        assertEquals(SettingsSearchGroup.Appearance, groups.first().first)
    }
}
