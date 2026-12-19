package com.example.budgetapp.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.example.budgetapp.BackupData;
import com.example.budgetapp.database.AssetAccount;
import com.example.budgetapp.database.Transaction;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class XiaoxingImportParserTest {

    @Test
    public void parsesExpenseIncomeTransferAndBorrowSheets() throws Exception {
        AssetAccount bank = new AssetAccount("工商银行银联卡", 0.0, 0);
        bank.id = 5;
        AssetAccount wechat = new AssetAccount("微信钱包", 0.0, 0);
        wechat.id = 7;
        List<AssetAccount> existingAssets = Arrays.asList(bank, wechat);

        List<String> expCats = new ArrayList<>(Arrays.asList("餐饮", "购物"));
        List<String> incCats = new ArrayList<>(Arrays.asList("工资", "礼金"));
        Map<String, List<String>> subMap = new HashMap<>();
        subMap.put("餐饮", new ArrayList<>(Arrays.asList("早餐")));

        BackupData data = XiaoxingImportParser.parse(
                buildWorkbook(), expCats, incCats, subMap, existingAssets
        );
        assertEquals(9, data.records.size());

        // 支出：正常记录
        Transaction lunch = data.records.get(0);
        assertEquals(0, lunch.type);
        assertEquals("餐饮", lunch.category);
        assertEquals("午餐", lunch.subCategory);
        assertEquals(20.72, lunch.amount, 0.0001);
        assertEquals(5, lunch.assetId);
        assertEquals("¥", lunch.currencySymbol);
        assertTrue(lunch.note.startsWith("12-19 12:00 "));
        assertTrue(lunch.note.contains("客户午餐"));
        assertTrue(lunch.note.contains("商家: 天天炒饭"));
        assertEquals("出差,工作", lunch.tags);
        assertEquals(false, lunch.excludeFromStats);

        // 支出：退款抵扣、预算排除、美元、新账户负债推断（花呗）
        Transaction refunded = data.records.get(1);
        assertEquals(0, refunded.type);
        assertEquals("购物", refunded.category);
        assertEquals("生活用品", refunded.subCategory);
        assertEquals(0.0, refunded.amount, 0.0001);
        assertEquals("$", refunded.currencySymbol);
        assertTrue(refunded.excludeFromBudget);
        assertTrue(refunded.excludeFromStats);
        assertTrue(refunded.note.contains("退款: 70.98"));
        assertTrue(refunded.note.contains("商家: 淘宝"));
        assertTrue(refunded.note.contains("厚被子"));
        AssetAccount huabei = findAsset(data.assets, "花呗", 1);
        assertNotNull(huabei);
        assertEquals(huabei.id, refunded.assetId);

        // 收入：大类为“收入”时使用小类作为分类
        Transaction redPacket = data.records.get(2);
        assertEquals(1, redPacket.type);
        assertEquals("红包", redPacket.category);
        assertEquals("", redPacket.subCategory);
        assertEquals(20.0, redPacket.amount, 0.0001);
        assertEquals(7, redPacket.assetId);
        assertTrue(redPacket.note.startsWith("12-19 15:01 "));
        assertTrue(incCats.contains("红包"));

        // 收入：非通用大类保留二级分类
        Transaction salary = data.records.get(3);
        assertEquals(1, salary.type);
        assertEquals("工资", salary.category);
        assertEquals("基本工资", salary.subCategory);

        // 转账：信用还款
        Transaction repay = data.records.get(4);
        assertEquals(2, repay.type);
        assertEquals("资产互转", repay.category);
        assertEquals(5.69, repay.amount, 0.0001);
        assertEquals("支付宝 -> 花呗 [信用还款] | 备注: 还花呗", repay.note);
        assertNotNull(findAsset(data.assets, "支付宝", 0));
        assertEquals(1, countAssets(data.assets, "花呗"));

        // 借贷：借入 -> 类型 3，创建负债对象
        Transaction borrowIn = data.records.get(5);
        assertEquals(3, borrowIn.type);
        assertEquals("借入", borrowIn.category);
        assertEquals("人", borrowIn.targetObject);
        assertEquals(5, borrowIn.assetId);
        assertTrue(borrowIn.note.contains("妈妈"));
        assertTrue(borrowIn.note.contains("对象: 人"));
        assertNotNull(findAsset(data.assets, "人", 1));

        // 借贷：还款 -> 资产互转，从己方账户到负债对象
        Transaction borrowRepay = data.records.get(6);
        assertEquals(2, borrowRepay.type);
        assertEquals("资产互转", borrowRepay.category);
        assertEquals(5, borrowRepay.assetId);
        assertEquals("工商银行银联卡 -> 人", borrowRepay.note);

        // 借贷：借出 -> 类型 4，创建借出对象（与负债对象分属不同类型）
        Transaction lendOut = data.records.get(7);
        assertEquals(4, lendOut.type);
        assertEquals("借出", lendOut.category);
        assertEquals("人", lendOut.targetObject);
        assertTrue(lendOut.note.contains("唐坤阳借"));
        assertNotNull(findAsset(data.assets, "招商银行万事网联卡", 0));
        AssetAccount loanOut = findAsset(data.assets, "人", 2);
        assertNotNull(loanOut);

        // 借贷：收款 -> 资产互转，从借出对象回到己方账户
        Transaction collect = data.records.get(8);
        assertEquals(2, collect.type);
        assertEquals("资产互转", collect.category);
        assertEquals(loanOut.id, collect.assetId);
        assertEquals("人 -> 微信钱包", collect.note);
        assertEquals(2, countAssets(data.assets, "人"));

        // 分类及二级分类回写
        assertTrue(expCats.contains("餐饮"));
        assertTrue(expCats.contains("购物"));
        assertTrue(subMap.get("餐饮").contains("午餐"));
        assertTrue(subMap.get("购物").contains("生活用品"));
        assertTrue(incCats.contains("工资"));
        assertTrue(subMap.get("工资").contains("基本工资"));
    }

    @Test
    public void handlesMinimalOptionalColumns() throws Exception {
        Workbook wb = new HSSFWorkbook();
        Sheet expense = wb.createSheet("支出");
        Row header = expense.createRow(0);
        header.createCell(0).setCellValue("支出日期");
        header.createCell(1).setCellValue("支出大类");
        header.createCell(2).setCellValue("支出金额");
        Row row = expense.createRow(1);
        row.createCell(0).setCellValue("2026/12/19 09:05");
        row.createCell(1).setCellValue("交通");
        row.createCell(2).setCellValue("3.5");

        BackupData data = XiaoxingImportParser.parse(
                wb, new ArrayList<>(), new ArrayList<>(), new HashMap<>(), new ArrayList<>()
        );
        assertEquals(1, data.records.size());
        Transaction tx = data.records.get(0);
        assertEquals(0, tx.type);
        assertEquals("交通", tx.category);
        assertEquals(3.5, tx.amount, 0.0001);
        assertEquals("", tx.subCategory);
        assertEquals("¥", tx.currencySymbol);
        assertTrue(tx.note.startsWith("12-19 09:05"));
    }

    private static Workbook buildWorkbook() {
        Workbook wb = new HSSFWorkbook();

        Sheet expense = wb.createSheet("支出");
        setRow(expense.createRow(0), "账本", "支出日期", "支出大类", "支出小类", "支出金额",
                "支出账户", "优惠", "退款", "退款账户", "币种", "商家", "角色", "报销",
                "收支统计设置", "预算统计设置", "标签", "备注", "图片名（可在本地或云盘的备份文件夹中查看）", "关联标记");
        setRow(expense.createRow(1), "Kelsuita", "2026-12-19 12:00:00", "餐饮", "午餐", 20.72,
                "工商银行银联卡", "1.00", "", "", "人民币", "天天炒饭", "Kelsuita：20.72", "非报销",
                "", "", "出差，工作", "客户午餐", "", "");
        setRow(expense.createRow(2), "Kelsuita", "2026-11-28 16:57:33", "购物", "生活用品", 70.98,
                "花呗", "0.50", "70.98", "工商银行银联卡:70.98(2026-12-10 15:23:26);", "美元", "淘宝",
                "Kelsuita：0.00", "非报销", "不计入收支", "不计入预算", "", "厚被子", "", "");

        Sheet income = wb.createSheet("收入");
        setRow(income.createRow(0), "账本", "收入日期", "收入大类", "收入小类", "收入金额", "币种",
                "收入账户", "退款", "退款账户", "商家", "角色", "报销", "收支统计设置", "预算统计设置", "标签", "备注");
        setRow(income.createRow(1), "Kelsuita", "2026-12-19 15:01:15", "收入", "红包", 20.0, "人民币",
                "微信钱包", "", "", "", "Kelsuita：20.00", "", "", "", "", "新年红包");
        setRow(income.createRow(2), "Kelsuita", "2026-12-14 10:00:00", "工资", "基本工资", 800.0, "人民币",
                "微信钱包", "", "", "", "Kelsuita：800.00", "", "", "", "", "");

        Sheet transfer = wb.createSheet("转账");
        setRow(transfer.createRow(0), "账本", "转账日期", "转账类别", "金额", "币种", "转出账户", "转入账户", "标签", "备注");
        setRow(transfer.createRow(1), "Kelsuita", "2026-12-18 09:31:48", "信用还款", 5.69, "人民币",
                "支付宝", "花呗", "", "还花呗");

        Sheet borrow = wb.createSheet("借贷");
        setRow(borrow.createRow(0), "账本", "借贷日期", "借贷类别", "金额", "币种", "借贷对象", "账户", "标签", "备注");
        setRow(borrow.createRow(1), "Kelsuita", "2026-07-28 16:32:00", "借入", 2000.0, "人民币", "人", "工商银行银联卡", "", "妈妈");
        setRow(borrow.createRow(2), "Kelsuita", "2026-07-29 17:16:00", "还款", 2000.0, "人民币", "人", "工商银行银联卡", "", "");
        setRow(borrow.createRow(3), "Kelsuita", "2026-06-15 15:36:00", "借出", 100.0, "人民币", "人", "招商银行万事网联卡", "", "唐坤阳借");
        setRow(borrow.createRow(4), "Kelsuita", "2026-06-18 17:38:10", "收款", 100.0, "人民币", "人", "微信钱包", "", "");

        return wb;
    }

    private static void setRow(Row row, Object... values) {
        for (int i = 0; i < values.length; i++) {
            Object value = values[i];
            if (value instanceof Number) {
                row.createCell(i).setCellValue(((Number) value).doubleValue());
            } else {
                row.createCell(i).setCellValue(String.valueOf(value));
            }
        }
    }

    private static AssetAccount findAsset(List<AssetAccount> assets, String name, int type) {
        if (assets == null) return null;
        for (AssetAccount asset : assets) {
            if (name.equals(asset.name) && asset.type == type) return asset;
        }
        return null;
    }

    private static int countAssets(List<AssetAccount> assets, String name) {
        int count = 0;
        if (assets != null) {
            for (AssetAccount asset : assets) {
                if (name.equals(asset.name)) count++;
            }
        }
        return count;
    }
}
