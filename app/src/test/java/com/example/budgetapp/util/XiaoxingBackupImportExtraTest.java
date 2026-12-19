package com.example.budgetapp.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.example.budgetapp.BackupData;
import com.example.budgetapp.database.AssetAccount;
import com.example.budgetapp.database.RecurringRule;
import com.example.budgetapp.database.Transaction;
import com.example.budgetapp.util.XiaoxingObjectBoxReader.FieldValue;
import com.example.budgetapp.util.XiaoxingObjectBoxReader.RelationRow;

import org.junit.Test;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class XiaoxingBackupImportExtraTest {

    @Test
    public void importsMultipleTagsBudgetsAndRecurringRules() throws Exception {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
        long detailTime = sdf.parse("2026-12-19 12:00").getTime();
        long budgetMonthlyStart = sdf.parse("2026-11-01 00:00").getTime();
        long budgetWeeklyStart = sdf.parse("2026-11-02 00:00").getTime();
        long budgetYearlyStart = sdf.parse("2026-10-15 00:00").getTime();
        long ruleStartExpense = sdf.parse("2027-01-05 09:30").getTime();
        long ruleStartIncome = sdf.parse("2027-01-05 08:15").getTime();
        long ruleStartQuarter = sdf.parse("2027-02-01 10:00").getTime();
        long ruleStartCustom = sdf.parse("2027-03-01 07:00").getTime();

        Map<String, List<Map<String, FieldValue>>> records = new LinkedHashMap<>();
        records.put("CurrencyEntity", Arrays.asList(
                row("id", 1, "code", "USD", "name", "美元")
        ));
        records.put("AccountBookEntity", Arrays.asList(
                row("id", 1L, "name", "Kelsuita", "currency", 0, "isDelete", false),
                row("id", 2L, "name", "旧账本", "currency", 0, "isDelete", true)
        ));
        records.put("AccountEntity", Arrays.asList(
                row("id", 1L, "name", "招行储蓄卡", "type", 0, "currency", 0,
                        "isRecordNetAssets", true, "isDelete", false)
        ));
        records.put("TypeEntity", Arrays.asList(
                row("id", 10L, "name", "居住"),
                row("id", 11L, "name", "收入")
        ));
        records.put("ItemTypeEntity", Arrays.asList(
                row("id", 20L, "name", "房租"),
                row("id", 21L, "name", "利息")
        ));
        records.put("TagEntity", Arrays.asList(
                row("id", 1L, "name", "优惠红包", "isDelete", true),
                row("id", 2L, "name", "家人补贴", "isDelete", false),
                row("id", 3L, "name", "微信", "isDelete", false),
                row("id", 4L, "name", "支付宝", "isDelete", false),
                row("id", 5L, "name", "出行", "isDelete", false),
                row("id", 6L, "name", "多余标签", "isDelete", false)
        ));
        records.put("DetailEntity", Arrays.asList(
                row("id", 1L, "detailType", 0, "time", detailTime, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 100.0,
                        "accountAmount", 100.0, "typeName", "居住", "itemTypeName", "房租",
                        "tagName", "", "isDelete", false),
                row("id", 2L, "detailType", 0, "time", detailTime, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 20.0,
                        "accountAmount", 20.0, "typeName", "居住", "itemTypeName", "房租",
                        "tagName", "#自带，标签", "isDelete", false)
        ));
        records.put("BudgetItemEntity", Arrays.asList(
                row("id", 1L, "name", "每月动产", "amount", 1000.0, "type", 0,
                        "detailType", 0, "isRepeat", true, "isDefault", true, "showHome", true,
                        "isHide", false, "bookId", 1L, "startDate", budgetMonthlyStart),
                row("id", 2L, "name", "备用月预算", "amount", 500.0, "type", 0,
                        "detailType", 0, "isRepeat", true, "isDefault", false, "showHome", false,
                        "isHide", false, "bookId", 1L, "startDate", budgetMonthlyStart),
                row("id", 3L, "name", "旧账本月预算", "amount", 2000.0, "type", 0,
                        "detailType", 0, "isRepeat", true, "isDefault", true, "showHome", true,
                        "isHide", false, "bookId", 2L, "startDate", budgetMonthlyStart),
                row("id", 4L, "name", "周预算", "amount", 200.0, "type", 2,
                        "detailType", 0, "isRepeat", true, "isDefault", false, "showHome", true,
                        "isHide", false, "bookId", 1L, "startDate", budgetWeeklyStart),
                row("id", 5L, "name", "年预算", "amount", 12000.0, "type", 1,
                        "detailType", 0, "isRepeat", true, "isDefault", false, "showHome", false,
                        "isHide", false, "bookId", 1L, "startDate", budgetYearlyStart),
                row("id", 6L, "name", "收入预算", "amount", 9999.0, "type", 0,
                        "detailType", 1, "isRepeat", true, "isDefault", true, "showHome", true,
                        "isHide", false, "bookId", 1L, "startDate", budgetMonthlyStart),
                row("id", 7L, "name", "一次性预算", "amount", 300.0, "type", 0,
                        "detailType", 0, "isRepeat", false, "isDefault", false, "showHome", true,
                        "isHide", false, "bookId", 1L, "startDate", budgetMonthlyStart),
                row("id", 8L, "name", "隐藏预算", "amount", 400.0, "type", 0,
                        "detailType", 0, "isRepeat", true, "isDefault", false, "showHome", true,
                        "isHide", true, "bookId", 1L, "startDate", budgetMonthlyStart)
        ));
        records.put("CycleEntity", Arrays.asList(
                row("id", 100L, "cycleType", 0, "bookId", 1L, "accountId", 1L,
                        "type", 2, "num", 1, "startTime", ruleStartExpense,
                        "nextCreateTime", ruleStartExpense, "endMode", 0,
                        "executeCount", 0, "addCount", 0, "isPause", false, "error", false,
                        "data", "{\"a\":\"2026-12-20 09:30:00\",\"b\":0,\"c\":10,\"d\":20,"
                                + "\"e\":1,\"g\":888.0,\"h\":0,\"q\":888.0,\"l\":\"每月房租\"}"),
                row("id", 101L, "cycleType", 0, "bookId", 1L, "accountId", 1L,
                        "type", 1, "num", 1, "startTime", ruleStartIncome,
                        "nextCreateTime", ruleStartIncome, "endMode", 2,
                        "executeCount", 3, "addCount", 1, "isPause", true, "error", false,
                        "data", "{\"b\":1,\"c\":11,\"d\":21,\"e\":1,\"g\":50.0,\"h\":0,"
                                + "\"q\":50.0,\"l\":\"利息收入\"}"),
                row("id", 102L, "cycleType", 1, "bookId", 1L, "accountId", 1L,
                        "type", 2, "num", 1, "startTime", ruleStartExpense,
                        "nextCreateTime", ruleStartExpense, "endMode", 0,
                        "executeCount", 6, "addCount", 0, "isPause", false, "error", false,
                        "data", "{\"b\":0,\"c\":10,\"d\":20,\"e\":1,\"g\":600.0,\"h\":0,\"q\":600.0}"),
                row("id", 103L, "cycleType", 0, "bookId", 1L, "accountId", 1L,
                        "type", 2, "num", 1, "startTime", ruleStartExpense,
                        "nextCreateTime", ruleStartExpense, "endMode", 0,
                        "executeCount", 0, "addCount", 0, "isPause", false, "error", false,
                        "data", "{\"b\":2,\"e\":1,\"g\":100.0,\"h\":0,\"q\":100.0}"),
                row("id", 104L, "cycleType", 0, "bookId", 1L, "accountId", 1L,
                        "type", 2, "num", 1, "startTime", ruleStartExpense,
                        "nextCreateTime", ruleStartExpense,
                        "endTime", ruleStartExpense - 86400000L, "endMode", 1,
                        "executeCount", 1, "addCount", 0, "isPause", false, "error", false,
                        "data", "{\"b\":0,\"c\":10,\"d\":20,\"e\":1,\"g\":10.0,\"h\":0,\"q\":10.0}"),
                row("id", 105L, "cycleType", 0, "bookId", 2L, "accountId", 1L,
                        "type", 2, "num", 1, "startTime", ruleStartExpense,
                        "nextCreateTime", ruleStartExpense, "endMode", 0,
                        "executeCount", 0, "addCount", 0, "isPause", false, "error", false,
                        "data", "{\"b\":0,\"c\":10,\"d\":20,\"e\":1,\"g\":10.0,\"h\":0,\"q\":10.0}"),
                row("id", 106L, "cycleType", 0, "bookId", 1L, "accountId", 1L,
                        "type", 3, "num", 1, "startTime", ruleStartQuarter,
                        "nextCreateTime", ruleStartQuarter, "endMode", 0,
                        "executeCount", 0, "addCount", 0, "isPause", false, "error", false,
                        "data", "{\"b\":0,\"c\":10,\"d\":20,\"e\":1,\"g\":300.0,\"h\":0,"
                                + "\"q\":300.0,\"l\":\"季度物业\"}"),
                row("id", 107L, "cycleType", 0, "bookId", 1L, "accountId", 1L,
                        "type", 5, "num", 2, "startTime", ruleStartCustom,
                        "nextCreateTime", ruleStartCustom, "endMode", 0,
                        "executeCount", 0, "addCount", 0, "isPause", false, "error", false,
                        "data", "{\"b\":0,\"c\":10,\"d\":20,\"e\":1,\"g\":140.0,\"h\":1,"
                                + "\"q\":20.0,\"l\":\"美元测试\"}"),
                row("id", 108L, "cycleType", 0, "bookId", 1L, "accountId", 1L,
                        "type", 2, "num", 1, "startTime", ruleStartExpense,
                        "nextCreateTime", ruleStartExpense, "endMode", 0,
                        "executeCount", 0, "addCount", 0, "isPause", false, "error", true,
                        "data", "{\"b\":0,\"c\":10,\"d\":20,\"e\":1,\"g\":10.0,\"h\":0,\"q\":10.0}")
        ));

        // DetailEntity.tags relationId=5：forward 0x08000014，inverse 0x08000016
        List<RelationRow> relations = Arrays.asList(
                new RelationRow(5, false, 1L, 2L),
                new RelationRow(5, true, 3L, 1L),
                new RelationRow(5, false, 1L, 4L),
                new RelationRow(5, false, 1L, 5L),
                new RelationRow(5, false, 1L, 6L),
                new RelationRow(5, false, 1L, 1L)
        );

        List<String> expCats = new ArrayList<>();
        List<String> incCats = new ArrayList<>();
        Map<String, List<String>> subMap = new HashMap<>();
        BackupData data = XiaoxingBackupImportParser.parseRecords(
                records, relations, expCats, incCats, subMap, new ArrayList<AssetAccount>()
        );

        assertEquals(2, data.records.size());
        Transaction first = data.records.get(0);
        Transaction second = data.records.get(1);
        assertEquals("家人补贴,微信,支付宝,出行,多余标签", first.tags);
        assertEquals("自带,标签", second.tags);

        assertNotNull(data.importedBudget);
        assertTrue(data.importedBudget.hasMonthly);
        assertEquals(1000.0, data.importedBudget.monthly, 0.0001);
        assertTrue(data.importedBudget.hasWeekly);
        assertEquals(200.0, data.importedBudget.weekly, 0.0001);
        assertTrue(data.importedBudget.hasYearly);
        assertEquals(12000.0, data.importedBudget.yearly, 0.0001);
        assertFalse(data.importedBudget.hasDaily);
        assertEquals(budgetYearlyStart, data.importedBudget.startTime);

        assertEquals(4, data.recurringRules.size());
        RecurringRule monthlyRent = findRule(data.recurringRules, "居住", "房租");
        assertNotNull(monthlyRent);
        assertEquals(0, monthlyRent.type);
        assertEquals(888.0, monthlyRent.amount, 0.0001);
        assertEquals("¥", monthlyRent.currencySymbol);
        assertEquals(1, monthlyRent.assetId);
        assertEquals("MONTH", monthlyRent.periodUnit);
        assertEquals(1, monthlyRent.periodInterval);
        assertEquals(ruleStartExpense, monthlyRent.startDate);
        assertEquals("09:30", monthlyRent.triggerTime);
        assertEquals("每月房租", monthlyRent.note);
        assertEquals(0L, monthlyRent.endDate);
        assertTrue(monthlyRent.isEnabled);

        RecurringRule interest = findRule(data.recurringRules, "利息", "");
        assertNotNull(interest);
        assertEquals(1, interest.type);
        assertEquals(50.0, interest.amount, 0.0001);
        assertEquals("WEEK", interest.periodUnit);
        assertEquals(1, interest.periodInterval);
        assertEquals(ruleStartIncome, interest.startDate);
        assertEquals("08:15", interest.triggerTime);
        assertFalse(interest.isEnabled);
        assertEquals("2027-01-12 23:59:59.999",
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
                        .format(new Date(interest.endDate)));

        RecurringRule quarterlyRule = null;
        for (RecurringRule r : data.recurringRules) {
            if ("季度物业".equals(r.note)) quarterlyRule = r;
        }
        assertNotNull(quarterlyRule);
        assertEquals("MONTH", quarterlyRule.periodUnit);
        assertEquals(3, quarterlyRule.periodInterval);
        assertEquals(ruleStartQuarter, quarterlyRule.startDate);
        assertEquals("10:00", quarterlyRule.triggerTime);

        RecurringRule usdRule = null;
        for (RecurringRule r : data.recurringRules) {
            if ("美元测试".equals(r.note)) usdRule = r;
        }
        assertNotNull(usdRule);
        assertEquals(20.0, usdRule.amount, 0.0001);
        assertEquals("$", usdRule.currencySymbol);
        assertEquals("DAY", usdRule.periodUnit);
        assertEquals(2, usdRule.periodInterval);
        assertEquals(ruleStartCustom, usdRule.startDate);
    }

    @Test
    public void budgetWeekAndPeriodBoundaries() {
        java.time.LocalDate sunday = java.time.LocalDate.of(2026, 11, 8);
        java.time.LocalDate monday = java.time.LocalDate.of(2026, 11, 2);
        assertEquals(monday, MonthlyBudget.weekStart(sunday));
        assertEquals(sunday, MonthlyBudget.weekEnd(monday));
        assertEquals(monday, MonthlyBudget.periodStart(MonthlyBudget.Period.WEEK, sunday));
        assertEquals(sunday, MonthlyBudget.periodEnd(MonthlyBudget.Period.WEEK, monday));
        assertEquals(java.time.LocalDate.of(2026, 11, 8),
                MonthlyBudget.periodStart(MonthlyBudget.Period.DAY, sunday));
        assertEquals(java.time.LocalDate.of(2026, 11, 30),
                MonthlyBudget.periodEnd(MonthlyBudget.Period.MONTH, sunday));
        assertEquals(java.time.LocalDate.of(2026, 1, 1),
                MonthlyBudget.periodStart(MonthlyBudget.Period.YEAR, sunday));
        assertEquals(java.time.LocalDate.of(2026, 12, 31),
                MonthlyBudget.periodEnd(MonthlyBudget.Period.YEAR, sunday));
    }

    private static RecurringRule findRule(List<RecurringRule> rules, String category, String subCategory) {
        for (RecurringRule r : rules) {
            if (category.equals(r.category) && subCategory.equals(r.subCategory)) return r;
        }
        return null;
    }

    private static Map<String, FieldValue> row(Object... keyValues) {
        Map<String, FieldValue> row = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            row.put((String) keyValues[i], FieldValue.of(keyValues[i + 1]));
        }
        return row;
    }
}
