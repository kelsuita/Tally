package com.example.budgetapp.util;

import com.example.budgetapp.BackupData;
import com.example.budgetapp.database.AssetAccount;
import com.example.budgetapp.database.Transaction;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;

import java.math.BigDecimal;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 小星记账导出 .xls（多工作表）解析器。
 *
 * 支持 支出 / 收入 / 转账 / 借贷 / 应付款 / 应收款 工作表，并按表头名称动态定位列，
 * 兼容导出时关闭部分可选列的情况。
 */
public final class XiaoxingImportParser {

    private static final String[] DATE_PATTERNS = {
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy/MM/dd HH:mm:ss",
            "yyyy/MM/dd HH:mm",
            "yyyy-M-d H:m:s",
            "yyyy-M-d H:m",
            "yyyy-MM-dd",
            "yyyy/MM/dd"
    };

    private enum SheetKind {
        EXPENSE,
        INCOME,
        TRANSFER,
        BORROW
    }

    private static final class SheetHeader {
        final SheetKind kind;
        final Map<String, Integer> columns;
        final int headerRowIndex;

        SheetHeader(SheetKind kind, Map<String, Integer> columns, int headerRowIndex) {
            this.kind = kind;
            this.columns = columns;
            this.headerRowIndex = headerRowIndex;
        }
    }

    private final List<AssetAccount> existingAssets;
    private final List<AssetAccount> newAssets = new ArrayList<>();
    private final List<Transaction> transactions = new ArrayList<>();

    private final List<String> expCats;
    private final List<String> incCats;
    private final Map<String, List<String>> subCatMap;

    private final Map<String, Integer> newAssetIdByKey = new HashMap<>();
    private final SimpleDateFormat[] dateFormats;
    private final SimpleDateFormat noteDateFormat = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
    private final SimpleDateFormat cellDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    private final DataFormatter dataFormatter = new DataFormatter(Locale.getDefault());

    private int maxAssetId = 0;

    private XiaoxingImportParser(
            List<String> expenseCategories,
            List<String> incomeCategories,
            Map<String, List<String>> subCategoryMap,
            List<AssetAccount> existingAssets
    ) {
        this.expCats = expenseCategories != null ? expenseCategories : new ArrayList<>();
        this.incCats = incomeCategories != null ? incomeCategories : new ArrayList<>();
        this.subCatMap = subCategoryMap != null ? subCategoryMap : new HashMap<>();
        this.existingAssets = existingAssets != null ? existingAssets : new ArrayList<>();

        for (AssetAccount asset : this.existingAssets) {
            if (asset != null && asset.id > maxAssetId) {
                maxAssetId = asset.id;
            }
        }

        this.dateFormats = new SimpleDateFormat[DATE_PATTERNS.length];
        for (int i = 0; i < DATE_PATTERNS.length; i++) {
            SimpleDateFormat format = new SimpleDateFormat(DATE_PATTERNS[i], Locale.getDefault());
            format.setLenient(false);
            dateFormats[i] = format;
        }
    }

    public static BackupData parse(
            Workbook workbook,
            List<String> expenseCategories,
            List<String> incomeCategories,
            Map<String, List<String>> subCategoryMap,
            List<AssetAccount> existingAssets
    ) {
        if (workbook == null) {
            throw new IllegalArgumentException("Excel 工作簿为空");
        }
        XiaoxingImportParser parser = new XiaoxingImportParser(
                expenseCategories, incomeCategories, subCategoryMap, existingAssets
        );
        return parser.parseWorkbook(workbook);
    }

    private BackupData parseWorkbook(Workbook workbook) {
        int recognizedSheets = 0;
        for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
            Sheet sheet = workbook.getSheetAt(i);
            if (sheet == null) continue;

            SheetHeader header = findHeader(sheet);
            if (header == null) continue;
            recognizedSheets++;

            switch (header.kind) {
                case EXPENSE:
                    parseExpenseSheet(sheet, header);
                    break;
                case INCOME:
                    parseIncomeSheet(sheet, header);
                    break;
                case TRANSFER:
                    parseTransferSheet(sheet, header);
                    break;
                case BORROW:
                    parseBorrowSheet(sheet, header);
                    break;
            }
        }

        if (recognizedSheets == 0) {
            throw new IllegalArgumentException("未识别到小星记账导出表头（支出/收入/转账/借贷/应付款/应收款）");
        }

        BackupData data = new BackupData(transactions, newAssets);
        data.expenseCategories = expCats;
        data.incomeCategories = incCats;
        data.subCategoryMap = subCatMap;
        return data;
    }

    private SheetHeader findHeader(Sheet sheet) {
        int scanMax = Math.min(sheet.getLastRowNum(), 30);
        for (int r = 0; r <= scanMax; r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;

            Map<String, Integer> columns = new LinkedHashMap<>();
            int lastCell = Math.max((int) row.getLastCellNum(), 0);
            for (int c = 0; c < lastCell; c++) {
                String header = normalizeHeader(cellText(row.getCell(c)));
                if (!header.isEmpty()) {
                    columns.putIfAbsent(header, c);
                }
            }
            if (columns.isEmpty()) continue;

            SheetKind kind = null;
            if (hasHeader(columns, "支出日期") || hasHeader(columns, "支出金额")) {
                kind = SheetKind.EXPENSE;
            } else if (hasHeader(columns, "收入日期") || hasHeader(columns, "收入金额")) {
                kind = SheetKind.INCOME;
            } else if (hasHeader(columns, "转账日期")
                    || (hasHeader(columns, "转出账户") && hasHeader(columns, "转入账户"))) {
                kind = SheetKind.TRANSFER;
            } else if (hasHeader(columns, "借贷日期") || hasHeader(columns, "借贷类别")) {
                kind = SheetKind.BORROW;
            }
            if (kind == null) continue;

            int dateCol = findColumn(columns,
                    kind == SheetKind.EXPENSE ? "支出日期"
                            : kind == SheetKind.INCOME ? "收入日期"
                            : kind == SheetKind.TRANSFER ? "转账日期" : "借贷日期",
                    "日期");
            int amountCol = findColumn(columns,
                    kind == SheetKind.EXPENSE ? "支出金额"
                            : kind == SheetKind.INCOME ? "收入金额" : "金额");
            if (dateCol < 0 || amountCol < 0) continue;

            return new SheetHeader(kind, columns, r);
        }
        return null;
    }

    private void parseExpenseSheet(Sheet sheet, SheetHeader header) {
        for (int r = header.headerRowIndex + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;

            long date = parseDate(value(row, header, "支出日期", "日期"));
            if (date <= 0L) continue;

            String amountRaw = value(row, header, "支出金额", "金额");
            if (amountRaw.isEmpty()) continue;
            double gross = Math.abs(parseAmount(amountRaw));
            if (!Double.isFinite(gross)) continue;

            double discount = Math.max(0.0, parseAmount(value(row, header, "优惠")));
            if (!Double.isFinite(discount)) discount = 0.0;
            double refund = Math.max(0.0, parseAmount(value(row, header, "退款")));
            if (!Double.isFinite(refund)) refund = 0.0;
            double netAmount = Math.max(0.0, gross - refund);

            String major = value(row, header, "支出大类", "大类", "分类");
            String minor = value(row, header, "支出小类", "小类", "二级分类");
            String category = major.isEmpty() ? "其他" : major;
            String subCategory = minor;
            if (!subCategory.isEmpty() && subCategory.equals(category)) {
                subCategory = "";
            }
            ensureCategory(expCats, subCatMap, category, subCategory);

            String accountName = value(row, header, "支出账户", "账户");
            int assetId = resolveOwnAccount(accountName, -1);

            String merchant = value(row, header, "商家");
            String includeFlag = value(row, header, "收支统计设置");
            String budgetFlag = value(row, header, "预算统计设置");
            String baseRemark = normalizeRemark(value(row, header, "备注"));

            List<String> meta = new ArrayList<>();
            if (!merchant.isEmpty() && !baseRemark.contains(merchant)) {
                meta.add("商家: " + merchant);
            }
            if (refund > 0.004) {
                meta.add("退款: " + formatAmount(refund));
            }
            if (discount > 0.004 && netAmount <= 0.004) {
                meta.add("优惠: " + formatAmount(discount));
            }
            if (includeFlag.contains("不计入收支")) {
                meta.add("不计入收支");
            }
            String remark = joinRemark(baseRemark, meta);

            Transaction t = new Transaction();
            t.date = date;
            t.type = 0;
            t.category = category;
            t.subCategory = subCategory;
            t.amount = netAmount;
            t.note = buildNote(date, remark);
            t.remark = "";
            t.assetId = assetId;
            t.currencySymbol = currencyToSymbol(value(row, header, "币种"));
            t.tags = encodeTags(value(row, header, "标签"));
            t.excludeFromBudget = budgetFlag.contains("不计入预算");
            transactions.add(t);
        }
    }

    private void parseIncomeSheet(Sheet sheet, SheetHeader header) {
        for (int r = header.headerRowIndex + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;

            long date = parseDate(value(row, header, "收入日期", "日期"));
            if (date <= 0L) continue;

            String amountRaw = value(row, header, "收入金额", "金额");
            if (amountRaw.isEmpty()) continue;
            double amount = Math.abs(parseAmount(amountRaw));
            if (!Double.isFinite(amount)) continue;

            String major = value(row, header, "收入大类", "大类", "分类");
            String minor = value(row, header, "收入小类", "小类", "二级分类");
            String category;
            String subCategory = "";
            if (major.isEmpty() || "收入".equals(major) || "其它".equals(major) || "其他".equals(major)) {
                category = minor.isEmpty() ? "其他收入" : minor;
            } else {
                category = major;
                subCategory = minor;
            }
            if (!subCategory.isEmpty() && subCategory.equals(category)) {
                subCategory = "";
            }
            ensureCategory(incCats, subCatMap, category, subCategory);

            String accountName = value(row, header, "收入账户", "账户");
            int assetId = resolveOwnAccount(accountName, -1);

            double refund = Math.max(0.0, parseAmount(value(row, header, "退款")));
            String merchant = value(row, header, "商家");
            String includeFlag = value(row, header, "收支统计设置");
            String budgetFlag = value(row, header, "预算统计设置");
            String baseRemark = normalizeRemark(value(row, header, "备注"));

            List<String> meta = new ArrayList<>();
            if (!merchant.isEmpty() && !baseRemark.contains(merchant)) {
                meta.add("商家: " + merchant);
            }
            if (refund > 0.004) {
                meta.add("退款: " + formatAmount(refund));
            }
            if (includeFlag.contains("不计入收支")) {
                meta.add("不计入收支");
            }
            String remark = joinRemark(baseRemark, meta);

            Transaction t = new Transaction();
            t.date = date;
            t.type = 1;
            t.category = category;
            t.subCategory = subCategory;
            t.amount = amount;
            t.note = buildNote(date, remark);
            t.remark = "";
            t.assetId = assetId;
            t.currencySymbol = currencyToSymbol(value(row, header, "币种"));
            t.tags = encodeTags(value(row, header, "标签"));
            t.excludeFromBudget = budgetFlag.contains("不计入预算");
            transactions.add(t);
        }
    }

    private void parseTransferSheet(Sheet sheet, SheetHeader header) {
        for (int r = header.headerRowIndex + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;

            long date = parseDate(value(row, header, "转账日期", "日期"));
            if (date <= 0L) continue;

            double amount = Math.abs(parseAmount(value(row, header, "金额")));
            if (!Double.isFinite(amount) || amount <= 0.0) continue;

            String fromName = cleanName(value(row, header, "转出账户", "付款账户", "账户"));
            String toName = cleanName(value(row, header, "转入账户", "收款账户"));
            if (fromName.isEmpty() && toName.isEmpty()) continue;

            String transferType = value(row, header, "转账类别", "类别", "类型");
            int fromId = resolveOwnAccount(fromName, -1);
            resolveOwnAccount(toName, -1);

            String fromDisplay = fromName.isEmpty() ? "未知账户" : fromName;
            String toDisplay = toName.isEmpty() ? "未知账户" : toName;
            StringBuilder note = new StringBuilder(fromDisplay).append(" -> ").append(toDisplay);
            if (!transferType.isEmpty() && !"账户互转".equals(transferType)) {
                note.append(" [").append(transferType).append("]");
            }
            String remark = normalizeRemark(value(row, header, "备注"));
            if (!remark.isEmpty()) {
                note.append(" | 备注: ").append(remark);
            }

            Transaction t = new Transaction();
            t.date = date;
            t.type = 2;
            t.category = "资产互转";
            t.subCategory = "";
            t.amount = amount;
            t.note = note.toString();
            t.remark = "";
            t.assetId = fromId;
            t.currencySymbol = currencyToSymbol(value(row, header, "币种"));
            t.tags = encodeTags(value(row, header, "标签"));
            transactions.add(t);
        }
    }

    private void parseBorrowSheet(Sheet sheet, SheetHeader header) {
        for (int r = header.headerRowIndex + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;

            long date = parseDate(value(row, header, "借贷日期", "日期"));
            if (date <= 0L) continue;

            double amount = Math.abs(parseAmount(value(row, header, "金额")));
            if (!Double.isFinite(amount) || amount <= 0.0) continue;

            String borrowType = value(row, header, "借贷类别", "类别", "类型");
            String targetName = cleanName(value(row, header, "借贷对象", "对象"));
            String accountName = cleanName(value(row, header, "账户"));
            String baseRemark = normalizeRemark(value(row, header, "备注"));
            String currencySymbol = currencyToSymbol(value(row, header, "币种"));
            String tags = encodeTags(value(row, header, "标签"));

            Transaction t = new Transaction();
            t.date = date;
            t.amount = amount;
            t.remark = "";
            t.currencySymbol = currencySymbol;
            t.tags = tags;

            if (borrowType.contains("借入")) {
                resolveTargetAccount(targetName, 1);
                t.type = 3;
                t.category = "借入";
                t.subCategory = "";
                t.targetObject = targetName;
                t.assetId = resolveOwnAccount(accountName, -1);
                t.note = buildNote(date, joinRemark(baseRemark, objectMeta(baseRemark, targetName)));
            } else if (borrowType.contains("借出")) {
                resolveTargetAccount(targetName, 2);
                t.type = 4;
                t.category = "借出";
                t.subCategory = "";
                t.targetObject = targetName;
                t.assetId = resolveOwnAccount(accountName, -1);
                t.note = buildNote(date, joinRemark(baseRemark, objectMeta(baseRemark, targetName)));
            } else if (borrowType.contains("收款")) {
                int fromId = resolveTargetAccount(targetName, 2);
                resolveOwnAccount(accountName, -1);
                t.type = 2;
                t.category = "资产互转";
                t.subCategory = "";
                t.assetId = fromId;
                t.note = buildTransferNote(targetName, accountName, baseRemark);
            } else if (borrowType.contains("还款") || borrowType.startsWith("还")) {
                int fromId = resolveOwnAccount(accountName, -1);
                resolveTargetAccount(targetName, 1);
                t.type = 2;
                t.category = "资产互转";
                t.subCategory = "";
                t.assetId = fromId;
                t.note = buildTransferNote(accountName, targetName, baseRemark);
            } else {
                // 未知借贷类别兜底为从己方账户转至借贷对象账户，保留原始记录。
                int fromId = resolveOwnAccount(accountName, -1);
                resolveTargetAccount(targetName, 1);
                t.type = 2;
                t.category = "资产互转";
                t.subCategory = "";
                t.assetId = fromId;
                StringBuilder note = new StringBuilder();
                note.append(accountName.isEmpty() ? "未知账户" : accountName)
                        .append(" -> ")
                        .append(targetName.isEmpty() ? "未知账户" : targetName);
                if (!borrowType.isEmpty()) {
                    note.append(" [").append(borrowType).append("]");
                }
                if (!baseRemark.isEmpty()) {
                    note.append(" | 备注: ").append(baseRemark);
                }
                t.note = note.toString();
            }

            transactions.add(t);
        }
    }

    private List<String> objectMeta(String baseRemark, String targetName) {
        List<String> meta = new ArrayList<>();
        if (!targetName.isEmpty() && !baseRemark.contains(targetName)) {
            meta.add("对象: " + targetName);
        }
        return meta;
    }

    private String buildTransferNote(String fromName, String toName, String remark) {
        String fromDisplay = fromName == null || fromName.isEmpty() ? "未知账户" : fromName;
        String toDisplay = toName == null || toName.isEmpty() ? "未知账户" : toName;
        String note = fromDisplay + " -> " + toDisplay;
        if (remark != null && !remark.isEmpty()) {
            note += " | 备注: " + remark;
        }
        return note;
    }

    private void ensureCategory(
            List<String> categories,
            Map<String, List<String>> subCategories,
            String category,
            String subCategory
    ) {
        if (category == null || category.isEmpty()) category = "其他";
        if (!categories.contains(category)) {
            categories.add(category);
        }
        if (subCategory != null && !subCategory.isEmpty()) {
            List<String> subs = subCategories.get(category);
            if (subs == null) {
                subs = new ArrayList<>();
                subCategories.put(category, subs);
            }
            if (!subs.contains(subCategory)) {
                subs.add(subCategory);
            }
        }
    }

    private int resolveOwnAccount(String rawName, int forcedType) {
        String name = cleanName(rawName);
        if (name.isEmpty() || "/".equals(name)) return 0;

        AssetAccount existing = findExactAccount(existingAssets, name, null);
        if (existing != null) return existing.id;

        AssetAccount created = findExactAccount(newAssets, name, null);
        if (created != null) return created.id;

        AssetAccount fuzzy = findUniqueFuzzyAccount(existingAssets, name);
        if (fuzzy != null) return fuzzy.id;

        int type = forcedType >= 0 ? forcedType : inferAssetType(name);
        return createNewAsset(name, type);
    }

    private int resolveTargetAccount(String rawName, int type) {
        String name = cleanName(rawName);
        if (name.isEmpty()) return 0;

        AssetAccount existing = findExactAccount(existingAssets, name, type);
        if (existing != null) return existing.id;

        AssetAccount created = findExactAccount(newAssets, name, type);
        if (created != null) return created.id;

        return createNewAsset(name, type);
    }

    private int createNewAsset(String name, int type) {
        String key = type + "|" + name;
        Integer cached = newAssetIdByKey.get(key);
        if (cached != null) return cached;

        AssetAccount asset = new AssetAccount(name, 0.0, type);
        asset.id = ++maxAssetId;
        newAssets.add(asset);
        newAssetIdByKey.put(key, asset.id);
        return asset.id;
    }

    private AssetAccount findExactAccount(List<AssetAccount> assets, String name, Integer type) {
        for (AssetAccount asset : assets) {
            if (asset == null) continue;
            if (!name.equals(cleanName(asset.name))) continue;
            if (type == null || asset.type == type) {
                return asset;
            }
        }
        return null;
    }

    private AssetAccount findUniqueFuzzyAccount(List<AssetAccount> assets, String name) {
        if (name.length() < 2) return null;
        AssetAccount matched = null;
        for (AssetAccount asset : assets) {
            if (asset == null) continue;
            String assetName = cleanName(asset.name);
            if (assetName.length() < 2) continue;
            if (assetName.contains(name) || name.contains(assetName)) {
                if (matched != null && matched.id != asset.id) {
                    return null;
                }
                matched = asset;
            }
        }
        return matched;
    }

    private int inferAssetType(String name) {
        if (name == null) return 0;
        String normalized = name.toLowerCase(Locale.ROOT);
        if (normalized.contains("花呗")
                || normalized.contains("白条")
                || normalized.contains("信用卡")
                || normalized.contains("借呗")
                || normalized.contains("分付")
                || normalized.contains("月付")) {
            return 1;
        }
        return 0;
    }

    private static String cleanName(String raw) {
        return cleanText(raw);
    }

    private static String normalizeRemark(String raw) {
        String s = cleanText(raw);
        if (s.isEmpty()) return "";
        s = s.replace("\r\n", "\n").replace('\r', '\n');
        return s.replaceAll("[\\t ]*\\n+[\\t ]*", " ").trim();
    }

    private static String joinRemark(String baseRemark, List<String> meta) {
        StringBuilder sb = new StringBuilder();
        if (baseRemark != null && !baseRemark.isEmpty()) {
            sb.append(baseRemark);
        }
        if (meta != null) {
            for (String item : meta) {
                if (item == null || item.isEmpty()) continue;
                if (baseRemark != null && baseRemark.contains(item)) continue;
                if (sb.length() > 0) sb.append(" | ");
                sb.append(item);
            }
        }
        return sb.toString();
    }

    private String buildNote(long date, String remark) {
        String time = noteDateFormat.format(new Date(date));
        if (remark == null || remark.isEmpty()) return time;
        return time + " " + remark;
    }

    private String value(Row row, SheetHeader header, String... names) {
        for (String name : names) {
            int col = findColumn(header.columns, name);
            if (col >= 0) {
                String text = cellText(row.getCell(col));
                if (!text.isEmpty()) return text;
            }
        }
        return "";
    }

    private String cellText(Cell cell) {
        if (cell == null) return "";
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            type = cell.getCachedFormulaResultType();
        }
        switch (type) {
            case STRING:
                return cleanText(cell.getStringCellValue());
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    Date date = cell.getDateCellValue();
                    return date == null ? "" : cellDateFormat.format(date);
                }
                double numeric = cell.getNumericCellValue();
                if (!Double.isFinite(numeric)) return "";
                return BigDecimal.valueOf(numeric).stripTrailingZeros().toPlainString();
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case BLANK:
                return "";
            default:
                return cleanText(dataFormatter.formatCellValue(cell));
        }
    }

    private long parseDate(String raw) {
        String s = cleanText(raw);
        if (s.isEmpty()) return -1L;

        if (s.matches("^\\d{5}(\\.\\d+)?$")) {
            try {
                double serial = Double.parseDouble(s);
                if (DateUtil.isValidExcelDate(serial)) {
                    Date d = DateUtil.getJavaDate(serial);
                    if (d != null) return d.getTime();
                }
            } catch (Exception ignored) {
            }
        }

        for (SimpleDateFormat format : dateFormats) {
            ParsePosition position = new ParsePosition(0);
            Date date = format.parse(s, position);
            if (date != null && position.getIndex() >= s.length()) {
                return date.getTime();
            }
        }
        return -1L;
    }

    private static double parseAmount(String raw) {
        String s = cleanText(raw);
        if (s.isEmpty()) return 0.0;
        s = s.replace("JP¥", "")
                .replace("¥", "")
                .replace("$", "")
                .replace("€", "")
                .replace("£", "")
                .replace(",", "")
                .replace("，", "")
                .replace(" ", "");
        if (s.startsWith("(") && s.endsWith(")") && s.length() > 1) {
            s = "-" + s.substring(1, s.length() - 1);
        }
        try {
            double value = Double.parseDouble(s);
            return Double.isFinite(value) ? value : 0.0;
        } catch (Exception e) {
            return 0.0;
        }
    }

    private static String formatAmount(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private static String currencyToSymbol(String raw) {
        String name = cleanText(raw);
        if (name.isEmpty()) return "¥";
        String upper = name.toUpperCase(Locale.ROOT);
        if (upper.equals("CNY") || upper.equals("RMB") || name.contains("人民币") || name.equals("元")) return "¥";
        if (upper.equals("USD") || name.contains("美元")) return "$";
        if (upper.equals("JPY") || name.contains("日元")) return "JP¥";
        if (upper.equals("HKD") || name.contains("港币") || name.contains("港元")) return "HK$";
        if (upper.equals("TWD") || name.contains("新台币") || name.contains("台币")) return "NT$";
        if (upper.equals("EUR") || name.contains("欧元")) return "€";
        if (upper.equals("GBP") || name.contains("英镑")) return "£";
        if (upper.equals("KRW") || name.contains("韩元")) return "₩";
        if (upper.equals("CAD") || name.contains("加元")) return "C$";
        if (upper.equals("AUD") || name.contains("澳元")) return "A$";
        if (upper.equals("SGD") || name.contains("新加坡元")) return "S$";
        if (upper.equals("NZD") || name.contains("新西兰元")) return "NZ$";
        if (upper.equals("THB") || name.contains("泰铢")) return "฿";
        if (upper.equals("RUB") || name.contains("卢布")) return "₽";
        return "¥";
    }

    private static String encodeTags(String raw) {
        String s = cleanText(raw);
        if (s.isEmpty()) return "";
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        String[] parts = s.split("[，,、;；]+");
        for (String part : parts) {
            String tag = part.trim();
            while (tag.startsWith("#")) {
                tag = tag.substring(1).trim();
            }
            if (tag.isEmpty()) continue;
            if (tag.length() > 16) tag = tag.substring(0, 16);
            tags.add(tag);
            if (tags.size() >= 5) break;
        }
        return String.join(",", tags);
    }

    private static String normalizeHeader(String raw) {
        return cleanText(raw).replaceAll("\\s+", "");
    }

    private static boolean hasHeader(Map<String, Integer> columns, String name) {
        return columns.containsKey(normalizeHeader(name));
    }

    private static int findColumn(Map<String, Integer> columns, String... names) {
        for (String name : names) {
            String normalized = normalizeHeader(name);
            Integer exact = columns.get(normalized);
            if (exact != null) return exact;
        }
        for (String name : names) {
            String normalized = normalizeHeader(name);
            if (normalized.isEmpty()) continue;
            for (Map.Entry<String, Integer> entry : columns.entrySet()) {
                if (entry.getKey().contains(normalized)) {
                    return entry.getValue();
                }
            }
        }
        return -1;
    }

    private static String cleanText(String raw) {
        if (raw == null) return "";
        return raw.replace("\uFEFF", "")
                .replace("\u00A0", " ")
                .trim();
    }
}
