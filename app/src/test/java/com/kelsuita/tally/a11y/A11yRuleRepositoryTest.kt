package com.kelsuita.tally.a11y

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class A11yRuleRepositoryTest {

    @Test
    fun defaultRulesCoverXiaoxingParityPackages() {
        val rules = A11yRuleRepository.getDefaultBuiltInRules()
        val packages = rules.map { it.packageName }.toSet()
        listOf(
            "com.taobao.taobao",
            "com.tmall.wireless",
            "com.dianping.v1",
            "com.jd.jrapp",
            "com.jd.waimai",
            "com.ss.android.ugc.aweme.lite",
            "com.ss.android.ugc.live",
            "com.ss.android.ugc.livelite",
            "cn.gov.pbc.dcep",
            "com.mybank.android.phone",
        ).forEach { pkg ->
            assertTrue("缺少默认规则包名：$pkg", pkg in packages)
        }
        assertEquals("内置规则 ID 不应重复", rules.size, rules.map { it.id }.toSet().size)
        assertTrue("内置规则应配置包名与金额提取器", rules.all {
            it.packageName.isNotBlank() && it.amountSelector.isConfigured()
        })
    }

    @Test
    fun taobaoSuccessPageRuleMatchesAmount() {
        val rule = A11yRuleRepository.getDefaultBuiltInRules()
            .first { it.id == "builtin_taobao_pay_success_order" }
        val snapshot = A11yNodeSnapshot(
            packageName = "com.taobao.taobao",
            appName = "淘宝",
            activityName = "PayResultActivity",
            nodes = listOf(
                CapturedNode(0, 0, "", "支付成功", "", "TextView"),
                CapturedNode(1, 1, "", "¥12.34", "", "TextView"),
                CapturedNode(2, 1, "", "查看订单", "", "Button"),
            ),
        )
        val result = A11yRuleEngine.testSingleRule(snapshot, rule)
        assertTrue(result.reason, result.matched)
        assertEquals(12.34, result.result?.amount ?: 0.0, 0.0001)
    }
}
