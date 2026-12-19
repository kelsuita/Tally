package com.example.budgetapp.util

import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.components.floatingGlassBarWidth
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeConfigAndAdaptiveTest {

    @Test
    fun stripLeadingNoteTime_handlesTimestampPlainAndBlank() {
        assertEquals("咖啡", ThemeConfig.stripLeadingNoteTime("12-19 08:30 咖啡"))
        assertEquals("午餐外卖", ThemeConfig.stripLeadingNoteTime("午餐外卖"))
        assertEquals("", ThemeConfig.stripLeadingNoteTime(null))
        assertEquals("", ThemeConfig.stripLeadingNoteTime("   "))
    }

    @Test
    fun extractEditableRemark_prefersExplicitRemarkAndSkipsPreviewSentinel() {
        assertEquals("打车", ThemeConfig.extractEditableRemark("12-19 09:10 备注", "打车"))
        assertEquals("地铁", ThemeConfig.extractEditableRemark("12-19 09:10 地铁", "PREVIEW_BILL"))
        assertEquals("早餐", ThemeConfig.extractEditableRemark("12-19 07:45 早餐", "   "))
        assertEquals("无时间备注", ThemeConfig.extractEditableRemark("无时间备注", null))
    }

    @Test
    fun floatingGlassBarWidth_clampsCorrectly() {
        assertEquals(320.dp, floatingGlassBarWidth(360.dp))
        assertEquals(380.dp, floatingGlassBarWidth(500.dp))
        assertEquals(0.dp, floatingGlassBarWidth(20.dp))
    }
}
