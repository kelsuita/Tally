package com.kelsuita.tally.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.kelsuita.tally.BackupData;
import com.kelsuita.tally.database.AssetAccount;
import com.kelsuita.tally.database.Transaction;
import com.kelsuita.tally.util.XiaoxingObjectBoxReader.FieldValue;

import org.junit.Test;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class XiaoxingBackupImportParserTest {

    @Test
    public void mapsAccountsTransactionsBalancesAndFlags() throws Exception {
        long date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .parse("2026-12-19 12:00").getTime();

        Map<String, List<Map<String, FieldValue>>> records = new LinkedHashMap<>();

        records.put("CurrencyEntity", Arrays.asList(
                row("id", 1, "code", "USD", "name", "美元")
        ));
        records.put("AccountBookEntity", Arrays.asList(
                row("id", 1L, "currency", 0)
        ));
        records.put("AccountEntity", Arrays.asList(
                row("id", 1L, "name", "招行储蓄卡", "type", 0, "currency", 0,
                        "isRecordNetAssets", true, "isDelete", false),
                row("id", 2L, "name", "花呗", "type", 2, "currency", 0,
                        "isRecordNetAssets", false, "isDelete", false,
                        "billingDate", 5, "repayDate", 10, "repayDayType", 1),
                row("id", 3L, "name", "旧账户", "type", 0, "currency", 0,
                        "isRecordNetAssets", true, "isDelete", true),
                row("id", 4L, "name", "Steam", "type", 0, "currency", 1,
                        "isRecordNetAssets", true, "isDelete", false),
                row("id", 5L, "name", "张三", "type", 7, "currency", 0,
                        "isRecordNetAssets", true, "isDelete", false),
                row("id", 6L, "name", "已删未使用", "type", 0, "currency", 0,
                        "isRecordNetAssets", true, "isDelete", true)
        ));

        records.put("DetailEntity", Arrays.asList(
                // 支出：部分退款 + 商家 + 标签 + 不计入收支
                row("id", 1L, "detailType", 0, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 100.0,
                        "accountAmount", 100.0, "refundAmount", 30.0,
                        "shopName", "淘宝", "remark", "厚被子", "tagName", "出差，工作",
                        "typeName", "购物", "itemTypeName", "生活用品",
                        "isNotInclude", true, "isReimbursement", false),
                // 收入：大类为“收入”时使用小类作为分类
                row("id", 2L, "detailType", 1, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 500.0,
                        "accountAmount", 500.0, "typeName", "收入", "itemTypeName", "红包"),
                // 转账：信用还款
                row("id", 3L, "detailType", 2, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "account2Id", 2L,
                        "amount", 200.0, "accountAmount", 200.0, "accountAmount2", 200.0,
                        "itemTypeName", "信用还款"),
                // 借入：own=account2Id，target=accountId
                row("id", 4L, "detailType", 3, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 5L, "account2Id", 1L,
                        "amount", 1000.0, "accountAmount", 1000.0, "accountAmount2", 1000.0,
                        "itemTypeName", "借入", "remark", "周转"),
                // 还款：own=accountId，target=account2Id
                row("id", 5L, "detailType", 3, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "account2Id", 5L,
                        "amount", 400.0, "accountAmount", 400.0, "accountAmount2", 400.0,
                        "itemTypeName", "还款"),
                // 退款子单：只参与余额，不生成交易
                row("id", 6L, "detailType", 4, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 30.0,
                        "accountAmount", 30.0, "from", 5, "cycleId", 1L),
                // 余额变更单：引用已删账户，需导入该账户
                row("id", 7L, "detailType", 4, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 3L, "amount", 50.0,
                        "accountAmount", 50.0, "from", 0),
                // 已删除明细：不参与余额与导入
                row("id", 8L, "detailType", 0, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 6L, "amount", 999.0,
                        "accountAmount", 999.0, "isDelete", true),
                // 借出：own=accountId，target=account2Id
                row("id", 9L, "detailType", 3, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "account2Id", 5L,
                        "amount", 80.0, "accountAmount", 80.0, "accountAmount2", 80.0,
                        "itemTypeName", "借出"),
                // 收款：own=account2Id，target=accountId
                row("id", 10L, "detailType", 3, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 5L, "account2Id", 1L,
                        "amount", 30.0, "accountAmount", 30.0, "accountAmount2", 30.0,
                        "itemTypeName", "收款"),
                // 外币支出：amount 是账本本位币金额，统计与交易金额都取 amount
                row("id", 11L, "detailType", 0, "time", date, "accountBookId", 1L,
                        "currency", 1, "accountId", 4L, "amount", 10.0,
                        "currencyAmount", 2.5, "accountAmount", 2.5,
                        "typeName", "游戏", "itemTypeName", "充值"),
                // 全额退款 + 优惠 + 不计入预算/收支
                row("id", 12L, "detailType", 0, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 50.0,
                        "accountAmount", 50.0, "refundAmount", 50.0,
                        "preferentialAmount", 5.0, "typeName", "购物", "itemTypeName", "生活用品",
                        "isNotInclude", true, "isReimbursement", true),
                row("id", 13L, "detailType", 4, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 50.0,
                        "accountAmount", 50.0, "from", 5, "cycleId", 12L)
        ));

        List<String> expCats = new ArrayList<>();
        List<String> incCats = new ArrayList<>();
        Map<String, List<String>> subMap = new HashMap<>();

        BackupData data = XiaoxingBackupImportParser.parseRecords(
                records, expCats, incCats, subMap, new ArrayList<>()
        );

        assertEquals(9, data.records.size());
        assertEquals(6, data.assets.size());

        // 支出：退款从金额扣除，保留备注/商家/标签，不计入收支
        Transaction refunded = data.records.get(0);
        assertEquals(0, refunded.type);
        assertEquals("购物", refunded.category);
        assertEquals("生活用品", refunded.subCategory);
        assertEquals(70.0, refunded.amount, 0.0001);
        assertEquals("¥", refunded.currencySymbol);
        assertTrue(refunded.note.startsWith("12-19 12:00 "));
        assertTrue(refunded.note.contains("厚被子"));
        assertTrue(refunded.note.contains("商家: 淘宝"));
        assertTrue(refunded.note.contains("退款: 30.00"));
        assertEquals("出差,工作", refunded.tags);
        assertTrue(refunded.excludeFromStats);
        assertFalse(refunded.excludeFromBudget);

        // 收入：大类为“收入”时使用收入小类作为分类
        Transaction income = data.records.get(1);
        assertEquals(1, income.type);
        assertEquals("红包", income.category);
        assertEquals("", income.subCategory);
        assertEquals(500.0, income.amount, 0.0001);
        assertTrue(incCats.contains("红包"));

        // 转账
        Transaction transfer = data.records.get(2);
        assertEquals(2, transfer.type);
        assertEquals(200.0, transfer.amount, 0.0001);
        assertEquals("招行储蓄卡 -> 花呗 [信用还款]", transfer.note);

        // 借入 -> 类型 3，创建负债对象
        Transaction borrowIn = data.records.get(3);
        assertEquals(3, borrowIn.type);
        assertTrue(borrowIn.note.startsWith("12-19 12:00 周转 | 对象: 张三"));
        assertEquals("张三", borrowIn.targetObject);
        assertEquals(1000.0, borrowIn.amount, 0.0001);

        // 还款 -> 资产互转，从己方账户到负债对象
        Transaction repay = data.records.get(4);
        assertEquals(2, repay.type);
        assertEquals("招行储蓄卡 -> 张三", repay.note);
        assertEquals(400.0, repay.amount, 0.0001);

        // 借出 -> 类型 4，创建借出对象（与负债对象分属不同类型）
        Transaction lendOut = data.records.get(5);
        assertEquals(4, lendOut.type);
        assertEquals("张三", lendOut.targetObject);
        assertEquals(80.0, lendOut.amount, 0.0001);

        // 收款 -> 资产互转，从借出对象回到己方账户
        Transaction collect = data.records.get(6);
        assertEquals(2, collect.type);
        assertEquals("张三 -> 招行储蓄卡", collect.note);

        // 外币支出使用账本本位币 amount 与币种符号，currencyAmount 仅保留为原币输入金额
        Transaction usd = data.records.get(7);
        assertEquals(0, usd.type);
        assertEquals("¥", usd.currencySymbol);
        assertEquals(10.0, usd.amount, 0.0001);
        assertEquals("游戏", usd.category);
        assertEquals("充值", usd.subCategory);

        // 全额退款 + 优惠 + 两个统计排除标记
        Transaction zeroNet = data.records.get(8);
        assertEquals(0.0, zeroNet.amount, 0.0001);
        assertTrue(zeroNet.note.contains("退款: 50.00"));
        assertTrue(zeroNet.note.contains("优惠: 5.00"));
        assertTrue(zeroNet.excludeFromStats);
        assertTrue(zeroNet.excludeFromBudget);

        // 账户余额与属性
        AssetAccount bank = findAsset(data.assets, "招行储蓄卡", 0);
        assertNotNull(bank);
        // 余额 = 收入/退款子单/收款 - 支出/转账/还款/借出
        assertEquals(780.0, bank.amount, 0.0001);
        assertTrue(bank.isIncludedInTotal);

        AssetAccount huabei = findAsset(data.assets, "花呗", 1);
        assertNotNull(huabei);
        assertEquals(-200.0, huabei.amount, 0.0001);
        assertFalse(huabei.isIncludedInTotal);
        assertEquals(5, huabei.billingDay);
        assertEquals(10, huabei.repaymentDayValue);
        assertEquals(1, huabei.repaymentDayType);

        AssetAccount deletedButReferenced = findAsset(data.assets, "旧账户", 0);
        assertNotNull(deletedButReferenced);
        assertEquals(50.0, deletedButReferenced.amount, 0.0001);
        assertEquals(null, findAsset(data.assets, "已删未使用", 0));

        AssetAccount steam = findAsset(data.assets, "Steam", 0);
        assertNotNull(steam);
        assertEquals("$", steam.currencySymbol);
        assertEquals(-2.5, steam.amount, 0.0001);

        AssetAccount liabilityTarget = findAsset(data.assets, "张三", 1);
        assertNotNull(liabilityTarget);
        assertEquals(600.0, liabilityTarget.amount, 0.0001);

        AssetAccount loanOutTarget = findAsset(data.assets, "张三", 2);
        assertNotNull(loanOutTarget);
        assertEquals(50.0, loanOutTarget.amount, 0.0001);

        // 借贷交易账户归属
        assertEquals(bank.id, borrowIn.assetId);
        assertEquals(bank.id, repay.assetId);
        assertEquals(bank.id, lendOut.assetId);
        assertEquals(loanOutTarget.id, collect.assetId);

        // 分类回写
        assertTrue(expCats.contains("购物"));
        assertTrue(subMap.get("购物").contains("生活用品"));
    }

    @Test
    public void mapsBaseCurrencyRefundsAndXiaoxingExclusionFlags() throws Exception {
        long date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .parse("2026-12-19 12:00").getTime();
        Map<String, List<Map<String, FieldValue>>> records = new LinkedHashMap<>();
        records.put("CurrencyEntity", Arrays.asList(
                row("id", 1, "code", "USD", "name", "美元"),
                row("id", 4, "code", "JPY", "name", "日元")
        ));
        records.put("AccountBookEntity", Arrays.asList(
                row("id", 1L, "currency", 0)
        ));
        records.put("AccountEntity", Arrays.asList(
                row("id", 1L, "name", "招行储蓄卡", "type", 0, "currency", 0,
                        "isRecordNetAssets", true, "isDelete", false)
        ));
        records.put("DetailEntity", Arrays.asList(
                // 外币支出：统计取账本本位币 amount，不取原币 currencyAmount
                row("id", 1L, "detailType", 0, "time", date, "accountBookId", 1L,
                        "currency", 4, "accountId", 1L, "amount", 30.02,
                        "currencyAmount", 720.0, "accountAmount", 30.02,
                        "typeName", "购物", "itemTypeName", "虚拟充值"),
                // bx != 0：报销关联的原支出与报销款收入都不计入收支/预算
                row("id", 2L, "detailType", 0, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 69.8,
                        "accountAmount", 69.8, "bx", 2,
                        "typeName", "居家", "itemTypeName", "水电燃气"),
                row("id", 3L, "detailType", 1, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 69.8,
                        "accountAmount", 69.8, "bx", 2, "cycleId", 2L,
                        "typeName", "收入", "itemTypeName", "报销款"),
                // isReimbursement：只排除预算，统计照算
                row("id", 4L, "detailType", 0, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 100.0,
                        "accountAmount", 100.0, "isReimbursement", true,
                        "typeName", "购物", "itemTypeName", "生活用品"),
                // 收入退款同样从统计金额中扣除
                row("id", 5L, "detailType", 1, "time", date, "accountBookId", 1L,
                        "currency", 0, "accountId", 1L, "amount", 50.0,
                        "accountAmount", 50.0, "refundAmount", 20.0,
                        "typeName", "收入", "itemTypeName", "红包")
        ));

        BackupData data = XiaoxingBackupImportParser.parseRecords(
                records, new ArrayList<>(), new ArrayList<>(), new HashMap<>(), new ArrayList<>()
        );
        assertEquals(5, data.records.size());

        Transaction foreign = data.records.get(0);
        assertEquals(30.02, foreign.amount, 0.0001);
        assertEquals("¥", foreign.currencySymbol);

        Transaction bxExpense = data.records.get(1);
        assertTrue(bxExpense.excludeFromStats);
        assertTrue(bxExpense.excludeFromBudget);

        Transaction bxIncome = data.records.get(2);
        assertTrue(bxIncome.excludeFromStats);
        assertTrue(bxIncome.excludeFromBudget);

        Transaction reimburseOnly = data.records.get(3);
        assertFalse(reimburseOnly.excludeFromStats);
        assertTrue(reimburseOnly.excludeFromBudget);

        Transaction incomeRefund = data.records.get(4);
        assertEquals(30.0, incomeRefund.amount, 0.0001);
        assertTrue(incomeRefund.note.contains("退款: 20.00"));
    }

    private static Map<String, FieldValue> row(Object... keyValues) {
        Map<String, FieldValue> row = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            row.put((String) keyValues[i], FieldValue.of(keyValues[i + 1]));
        }
        return row;
    }

    private static AssetAccount findAsset(List<AssetAccount> assets, String name, int type) {
        if (assets == null) return null;
        for (AssetAccount asset : assets) {
            if (name.equals(asset.name) && asset.type == type) return asset;
        }
        return null;
    }
}
