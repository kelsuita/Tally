package com.example.budgetapp.util;

import com.example.budgetapp.BackupData;
import com.example.budgetapp.database.AssetAccount;
import com.example.budgetapp.database.RecurringRule;
import com.example.budgetapp.database.Transaction;
import com.example.budgetapp.util.XiaoxingObjectBoxReader.FieldValue;
import com.example.budgetapp.util.XiaoxingObjectBoxReader.RelationRow;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import static com.example.budgetapp.util.XiaoxingObjectBoxReader.asBool;
import static com.example.budgetapp.util.XiaoxingObjectBoxReader.asDouble;
import static com.example.budgetapp.util.XiaoxingObjectBoxReader.asInt;
import static com.example.budgetapp.util.XiaoxingObjectBoxReader.asLong;
import static com.example.budgetapp.util.XiaoxingObjectBoxReader.asString;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 将小星记账 ObjectBox/LMDB 备份记录映射为 Tally 的 BackupData。
 *
 * 处理范围：账户（含余额计算）、分类、标签快照、支出/收入/转账/借贷明细。
 * 退款子单、余额变更单（detailType=4）不单独生成账单，但参与账户余额计算；
 * 原始支出的 refundAmount 会从导入金额中扣除，与 xls 导入保持一致。
 */
public final class XiaoxingBackupImportParser {

    private final Map<String, List<Map<String, FieldValue>>> records;
    private final List<RelationRow> relations;
    private final List<AssetAccount> existingAssets;
    private final List<AssetAccount> newAssets = new ArrayList<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<RecurringRule> recurringRules = new ArrayList<>();
    private final List<String> expCats;
    private final List<String> incCats;
    private final Map<String, List<String>> subCatMap;

    private final Map<String, Integer> newAssetIdByKey = new HashMap<>();
    private final Map<Long, String> accountNameById = new HashMap<>();
    private final Map<Long, Integer> sourceAccountToTallyId = new HashMap<>();
    private final Map<Long, Map<String, FieldValue>> accountRowsById = new HashMap<>();
    private final Map<Long, Map<String, FieldValue>> bookRowsById = new HashMap<>();
    private final Map<Long, String> typeNameById = new HashMap<>();
    private final Map<Long, String> itemTypeNameById = new HashMap<>();
    private final Map<Long, String> shopNameById = new HashMap<>();
    private final Map<Integer, String> currencySymbolById = new HashMap<>();
    private final Map<Long, String> tagNameById = new HashMap<>();
    private final Set<Long> activeBookIds = new HashSet<>();
    private final Map<Long, LinkedHashSet<Long>> detailTagIds = new HashMap<>();
    private boolean hasBookRows = false;
    private final Map<Long, BigDecimal> accountIncome = new HashMap<>();
    private final Map<Long, BigDecimal> accountSpending = new HashMap<>();
    private final Map<Long, BigDecimal> targetLiabilityBalance = new HashMap<>();
    private final Map<Long, BigDecimal> targetLoanOutBalance = new HashMap<>();

    private final SimpleDateFormat noteDateFormat = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
    private int maxAssetId = 0;

    private XiaoxingBackupImportParser(
            Map<String, List<Map<String, FieldValue>>> records,
            List<RelationRow> relations,
            List<String> expenseCategories,
            List<String> incomeCategories,
            Map<String, List<String>> subCategoryMap,
            List<AssetAccount> existingAssets
    ) {
        this.records = records != null ? records : new HashMap<>();
        this.relations = relations != null ? relations : new ArrayList<>();
        this.expCats = expenseCategories != null ? expenseCategories : new ArrayList<>();
        this.incCats = incomeCategories != null ? incomeCategories : new ArrayList<>();
        this.subCatMap = subCategoryMap != null ? subCategoryMap : new HashMap<>();
        this.existingAssets = existingAssets != null ? existingAssets : new ArrayList<>();
        for (AssetAccount asset : this.existingAssets) {
            if (asset != null && asset.id > maxAssetId) {
                maxAssetId = asset.id;
            }
        }
    }

    public static BackupData parse(
            byte[] lmdbBytes,
            List<String> expenseCategories,
            List<String> incomeCategories,
            Map<String, List<String>> subCategoryMap,
            List<AssetAccount> existingAssets
    ) throws Exception {
        XiaoxingObjectBoxReader.Database db = XiaoxingObjectBoxReader.readAll(lmdbBytes);
        return parseRecords(db.records, db.relations, expenseCategories, incomeCategories, subCategoryMap, existingAssets);
    }

    public static BackupData parseRecords(
            Map<String, List<Map<String, FieldValue>>> records,
            List<String> expenseCategories,
            List<String> incomeCategories,
            Map<String, List<String>> subCategoryMap,
            List<AssetAccount> existingAssets
    ) {
        return parseRecords(records, new ArrayList<RelationRow>(),
                expenseCategories, incomeCategories, subCategoryMap, existingAssets);
    }

    public static BackupData parseRecords(
            Map<String, List<Map<String, FieldValue>>> records,
            List<RelationRow> relations,
            List<String> expenseCategories,
            List<String> incomeCategories,
            Map<String, List<String>> subCategoryMap,
            List<AssetAccount> existingAssets
    ) {
        XiaoxingBackupImportParser parser = new XiaoxingBackupImportParser(
                records, relations, expenseCategories, incomeCategories, subCategoryMap, existingAssets
        );
        return parser.parse();
    }

    private BackupData parse() {
        currencySymbolById.put(0, "¥");
        loadReferenceMaps();
        buildDetailTagIndex();

        List<Map<String, FieldValue>> activeDetails = new ArrayList<>();
        for (Map<String, FieldValue> detail : rows("DetailEntity")) {
            if (asBool(detail, "isDelete") || asBool(detail, "isPre")) continue;
            activeDetails.add(detail);
        }

        computeAccountBalances(activeDetails);
        computeBorrowTargetBalances(activeDetails);
        importAccounts(activeDetails);

        for (Map<String, FieldValue> detail : activeDetails) {
            importDetail(detail);
        }
        importRecurringRules();

        BackupData data = new BackupData(transactions, newAssets);
        data.expenseCategories = expCats;
        data.incomeCategories = incCats;
        data.subCategoryMap = subCatMap;
        data.importedBudget = parseImportedBudget();
        data.recurringRules = recurringRules;
        return data;
    }

    private void loadReferenceMaps() {
        for (Map<String, FieldValue> row : rows("AccountEntity")) {
            long id = asLong(row, "id");
            String name = cleanText(asString(row, "name"));
            if (id > 0) {
                accountRowsById.put(id, row);
                if (!name.isEmpty()) accountNameById.put(id, name);
            }
        }
        for (Map<String, FieldValue> row : rows("AccountBookEntity")) {
            long id = asLong(row, "id");
            if (id > 0) {
                bookRowsById.put(id, row);
                hasBookRows = true;
                if (!asBool(row, "isDelete")) activeBookIds.add(id);
            }
        }
        for (Map<String, FieldValue> row : rows("TypeEntity")) {
            long id = asLong(row, "id");
            String name = cleanText(asString(row, "name"));
            if (id > 0 && !name.isEmpty()) typeNameById.put(id, name);
        }
        for (Map<String, FieldValue> row : rows("ItemTypeEntity")) {
            long id = asLong(row, "id");
            String name = cleanText(asString(row, "name"));
            if (id > 0 && !name.isEmpty()) itemTypeNameById.put(id, name);
        }
        for (Map<String, FieldValue> row : rows("ShopEntity")) {
            long id = asLong(row, "id");
            String name = cleanText(asString(row, "name"));
            if (id > 0 && !name.isEmpty()) shopNameById.put(id, name);
        }
        for (Map<String, FieldValue> row : rows("CurrencyEntity")) {
            int id = asInt(row, "id");
            String code = cleanText(asString(row, "code"));
            String name = cleanText(asString(row, "name"));
            currencySymbolById.put(id, currencyCodeToSymbol(code, name));
        }
        for (Map<String, FieldValue> row : rows("TagEntity")) {
            long id = asLong(row, "id");
            String name = cleanText(asString(row, "name"));
            if (id > 0 && !name.isEmpty()) tagNameById.put(id, name);
        }
    }

    private List<Map<String, FieldValue>> rows(String entityName) {
        List<Map<String, FieldValue>> list = records.get(entityName);
        return list != null ? list : new ArrayList<>();
    }

    private void computeAccountBalances(List<Map<String, FieldValue>> activeDetails) {
        for (Map<String, FieldValue> detail : activeDetails) {
            int typ = asInt(detail, "detailType");
            if (typ < 0 || typ > 4) {
                throw new IllegalArgumentException("不支持的小星明细类型: " + typ);
            }
            long accountId = asLong(detail, "accountId");
            if (accountId > 0) {
                BigDecimal amount = decimal(asDouble(detail, "accountAmount"));
                if (typ == 1 || typ == 4) {
                    accountIncome.merge(accountId, amount, BigDecimal::add);
                } else {
                    accountSpending.merge(accountId, amount, BigDecimal::add);
                }
            }
            long account2Id = asLong(detail, "account2Id");
            if (account2Id > 0 && (typ == 2 || typ == 3)) {
                BigDecimal amount2 = decimal(asDouble(detail, "accountAmount2"));
                accountIncome.merge(account2Id, amount2, BigDecimal::add);
            }
        }
    }

    private void computeBorrowTargetBalances(List<Map<String, FieldValue>> activeDetails) {
        for (Map<String, FieldValue> detail : activeDetails) {
            if (asInt(detail, "detailType") != 3) continue;
            String itemName = resolveItemTypeName(detail);
            long accountId = asLong(detail, "accountId");
            long account2Id = asLong(detail, "account2Id");
            BigDecimal amount = decimal(displayAmount(detail));
            if (itemName.contains("借入")) {
                targetLiabilityBalance.merge(accountId, amount, BigDecimal::add);
            } else if (itemName.contains("还款") || itemName.startsWith("还")) {
                targetLiabilityBalance.merge(account2Id, amount.negate(), BigDecimal::add);
            } else if (itemName.contains("借出")) {
                targetLoanOutBalance.merge(account2Id, amount, BigDecimal::add);
            } else if (itemName.contains("收款")) {
                targetLoanOutBalance.merge(accountId, amount.negate(), BigDecimal::add);
            }
        }
    }

    private void importAccounts(List<Map<String, FieldValue>> activeDetails) {
        Set<Long> referencedIds = new HashSet<>();
        for (Map<String, FieldValue> detail : activeDetails) {
            addIfPositive(referencedIds, asLong(detail, "accountId"));
            addIfPositive(referencedIds, asLong(detail, "account2Id"));
            addIfPositive(referencedIds, asLong(detail, "refundAccountId"));
        }

        for (Map<String, FieldValue> row : rows("AccountEntity")) {
            long sourceId = asLong(row, "id");
            if (sourceId <= 0) continue;
            String name = cleanText(asString(row, "name"));
            if (name.isEmpty()) continue;
            if (asBool(row, "isDelete") && !referencedIds.contains(sourceId)) continue;

            int sourceType = asInt(row, "type");
            if (sourceType == 7) {
                // 小星的借贷对象账户会按借入/借出分别映射到 Tally 的负债/借出账户。
                continue;
            }
            int tallyType = sourceType == 2 ? 1 : 0;
            BigDecimal balance = balanceOf(sourceId);

            AssetAccount existing = findExistingAsset(name, tallyType);
            if (existing != null) {
                sourceAccountToTallyId.put(sourceId, existing.id);
                continue;
            }
            String key = assetKey(name, tallyType);
            Integer existingNewId = newAssetIdByKey.get(key);
            if (existingNewId != null) {
                sourceAccountToTallyId.put(sourceId, existingNewId);
                continue;
            }

            double amount = tallyType == 1 ? balance.negate().doubleValue() : balance.doubleValue();
            int newId = createAccount(name, tallyType, amount, symbolForAccount(row), row);
            sourceAccountToTallyId.put(sourceId, newId);
        }
    }

    private BigDecimal balanceOf(long sourceAccountId) {
        BigDecimal income = accountIncome.getOrDefault(sourceAccountId, BigDecimal.ZERO);
        BigDecimal spending = accountSpending.getOrDefault(sourceAccountId, BigDecimal.ZERO);
        return income.subtract(spending).setScale(2, RoundingMode.HALF_UP);
    }

    private int createAccount(
            String name,
            int type,
            double amount,
            String currencySymbol,
            Map<String, FieldValue> sourceRow
    ) {
        AssetAccount asset = new AssetAccount(name, amount, type);
        asset.id = ++maxAssetId;
        asset.currencySymbol = currencySymbol == null || currencySymbol.isEmpty() ? "¥" : currencySymbol;
        asset.isIncludedInTotal = asBool(sourceRow, "isRecordNetAssets");
        String remark = cleanText(asString(sourceRow, "remark"));
        String otherInfo = cleanText(asString(sourceRow, "otherInfo"));
        if (!remark.isEmpty()) {
            asset.noteText = remark;
        } else if (!otherInfo.isEmpty()) {
            asset.noteText = otherInfo;
        }
        if (type == 1) {
            int billingDay = asInt(sourceRow, "billingDate");
            int repayDay = asInt(sourceRow, "repayDate");
            int repayDayType = asInt(sourceRow, "repayDayType");
            if (billingDay > 0) asset.billingDay = billingDay;
            if (repayDay > 0) asset.repaymentDayValue = repayDay;
            asset.repaymentDayType = repayDayType;
        }
        asset.updateTime = System.currentTimeMillis();
        newAssets.add(asset);
        newAssetIdByKey.put(assetKey(name, type), asset.id);
        return asset.id;
    }

    private void importDetail(Map<String, FieldValue> detail) {
        int detailType = asInt(detail, "detailType");
        if (detailType == 4) {
            // 退款子单与余额变更单只参与余额计算，不重复生成统计账单。
            return;
        }
        if (detailType < 0 || detailType > 3) {
            throw new IllegalArgumentException("不支持的小星明细类型: " + detailType);
        }
        long date = asLong(detail, "time");
        if (date <= 0L) return;

        int currencyId = asInt(detail, "currency");
        long bookId = asLong(detail, "accountBookId");
        int bookCurrency = 0;
        Map<String, FieldValue> bookRow = bookRowsById.get(bookId);
        if (bookRow != null) {
            bookCurrency = asInt(bookRow, "currency");
        }
        boolean baseCurrency = currencyId == bookCurrency;
        double gross = baseCurrency
                ? asDouble(detail, "amount")
                : asDouble(detail, "currencyAmount");
        String currencySymbol = currencySymbolById.getOrDefault(currencyId, "¥");
        String tags = buildDetailTags(detail);
        String baseRemark = normalizeRemark(asString(detail, "remark"));
        boolean excludeFromStats = asBool(detail, "isNotInclude");
        boolean excludeFromBudget = asBool(detail, "isReimbursement");

        if (detailType == 0) {
            double refund = baseCurrency
                    ? asDouble(detail, "refundAmount")
                    : asDouble(detail, "refundCurrencyAmount");
            refund = Math.max(0.0, refund);
            double netAmount = Math.max(0.0, gross - refund);
            double discount = Math.max(0.0, asDouble(detail, "preferentialAmount"));

            String typeName = resolveTypeName(detail);
            String itemTypeName = resolveItemTypeName(detail);
            String category = typeName.isEmpty() ? "其他" : typeName;
            String subCategory = itemTypeName;
            if (!subCategory.isEmpty() && subCategory.equals(category)) subCategory = "";
            ensureCategory(expCats, subCatMap, category, subCategory);

            String shopName = resolveShopName(detail);
            List<String> meta = new ArrayList<>();
            if (!shopName.isEmpty() && !baseRemark.contains(shopName)) meta.add("商家: " + shopName);
            if (refund > 0.004) meta.add("退款: " + formatAmount(refund));
            if (discount > 0.004 && netAmount <= 0.004) meta.add("优惠: " + formatAmount(discount));
            String remark = joinRemark(baseRemark, meta);

            Transaction t = new Transaction();
            t.date = date;
            t.type = 0;
            t.category = category;
            t.subCategory = subCategory;
            t.amount = netAmount;
            t.note = buildNote(date, remark);
            t.remark = "";
            t.assetId = tallyAccountId(asLong(detail, "accountId"));
            t.currencySymbol = currencySymbol;
            t.tags = tags;
            t.excludeFromBudget = excludeFromBudget;
            t.excludeFromStats = excludeFromStats;
            transactions.add(t);
            return;
        }

        if (detailType == 1) {
            double amount = Math.abs(gross);
            String typeName = resolveTypeName(detail);
            String itemTypeName = resolveItemTypeName(detail);
            String category;
            String subCategory = "";
            if (typeName.isEmpty() || "收入".equals(typeName) || "其它".equals(typeName) || "其他".equals(typeName)) {
                category = itemTypeName.isEmpty() ? "其他收入" : itemTypeName;
            } else {
                category = typeName;
                subCategory = itemTypeName;
            }
            if (!subCategory.isEmpty() && subCategory.equals(category)) subCategory = "";
            ensureCategory(incCats, subCatMap, category, subCategory);

            double refund = baseCurrency
                    ? asDouble(detail, "refundAmount")
                    : asDouble(detail, "refundCurrencyAmount");
            String shopName = resolveShopName(detail);
            List<String> meta = new ArrayList<>();
            if (!shopName.isEmpty() && !baseRemark.contains(shopName)) meta.add("商家: " + shopName);
            if (refund > 0.004) meta.add("退款: " + formatAmount(refund));
            String remark = joinRemark(baseRemark, meta);

            Transaction t = new Transaction();
            t.date = date;
            t.type = 1;
            t.category = category;
            t.subCategory = subCategory;
            t.amount = amount;
            t.note = buildNote(date, remark);
            t.remark = "";
            t.assetId = tallyAccountId(asLong(detail, "accountId"));
            t.currencySymbol = currencySymbol;
            t.tags = tags;
            t.excludeFromBudget = excludeFromBudget;
            t.excludeFromStats = excludeFromStats;
            transactions.add(t);
            return;
        }

        if (detailType == 2) {
            long fromSource = asLong(detail, "accountId");
            long toSource = asLong(detail, "account2Id");
            String fromName = accountName(fromSource, "未知账户");
            String toName = accountName(toSource, "未知账户");
            String transferType = resolveItemTypeName(detail);

            StringBuilder note = new StringBuilder(fromName).append(" -> ").append(toName);
            if (!transferType.isEmpty() && !"账户互转".equals(transferType)) {
                note.append(" [").append(transferType).append("]");
            }
            if (!baseRemark.isEmpty()) {
                note.append(" | 备注: ").append(baseRemark);
            }

            Transaction t = new Transaction();
            t.date = date;
            t.type = 2;
            t.category = "资产互转";
            t.subCategory = "";
            t.amount = Math.abs(gross);
            t.note = note.toString();
            t.remark = "";
            t.assetId = tallyAccountId(fromSource);
            t.currencySymbol = currencySymbol;
            t.tags = tags;
            t.excludeFromBudget = excludeFromBudget;
            t.excludeFromStats = excludeFromStats;
            transactions.add(t);
            return;
        }

        // detailType == 3 借入 / 借出 / 还款 / 收款
        importBorrowDetail(
                detail, date, Math.abs(gross), currencySymbol, tags,
                baseRemark, excludeFromStats, excludeFromBudget
        );
    }

    private void importBorrowDetail(
            Map<String, FieldValue> detail,
            long date,
            double amount,
            String currencySymbol,
            String tags,
            String baseRemark,
            boolean excludeFromStats,
            boolean excludeFromBudget
    ) {
        String itemName = resolveItemTypeName(detail);
        long accountId = asLong(detail, "accountId");
        long account2Id = asLong(detail, "account2Id");

        long ownSource;
        long targetSource;
        if (itemName.contains("借出")) {
            ownSource = accountId;
            targetSource = account2Id;
        } else if (itemName.contains("收款")) {
            ownSource = account2Id;
            targetSource = accountId;
        } else if (itemName.contains("借入")) {
            ownSource = account2Id;
            targetSource = accountId;
        } else {
            // 还款及未知类别按“从己方账户到对象账户”处理
            ownSource = accountId;
            targetSource = account2Id;
        }

        int ownId = tallyAccountId(ownSource);
        String ownName = accountName(ownSource, "未知账户");
        String targetName = accountName(targetSource, "未知对象");

        Transaction t = new Transaction();
        t.date = date;
        t.amount = amount;
        t.remark = "";
        t.currencySymbol = currencySymbol;
        t.tags = tags;
        t.excludeFromBudget = excludeFromBudget;
        t.excludeFromStats = excludeFromStats;

        if (itemName.contains("借入")) {
            resolveTargetAccount(targetSource, 1, targetName);
            t.type = 3;
            t.category = "借入";
            t.subCategory = "";
            t.targetObject = targetName;
            t.assetId = ownId;
            t.note = buildNote(date, joinRemark(baseRemark, objectMeta(baseRemark, targetName)));
        } else if (itemName.contains("借出")) {
            resolveTargetAccount(targetSource, 2, targetName);
            t.type = 4;
            t.category = "借出";
            t.subCategory = "";
            t.targetObject = targetName;
            t.assetId = ownId;
            t.note = buildNote(date, joinRemark(baseRemark, objectMeta(baseRemark, targetName)));
        } else if (itemName.contains("收款")) {
            int fromId = resolveTargetAccount(targetSource, 2, targetName);
            t.type = 2;
            t.category = "资产互转";
            t.subCategory = "";
            t.assetId = fromId;
            t.note = buildTransferNote(targetName, ownName, baseRemark);
        } else {
            // 还款/兜底：己方账户 -> 负债对象
            resolveTargetAccount(targetSource, 1, targetName);
            t.type = 2;
            t.category = "资产互转";
            t.subCategory = "";
            t.assetId = ownId;
            String note = buildTransferNote(ownName, targetName, baseRemark);
            if (!itemName.isEmpty() && !itemName.contains("还款") && !itemName.startsWith("还")) {
                note = note + " [" + itemName + "]";
            }
            t.note = note;
        }
        transactions.add(t);
    }

    private int resolveTargetAccount(long targetSourceId, int tallyType, String targetName) {
        String name = targetName == null || targetName.isEmpty() ? "未知对象" : targetName;
        AssetAccount existing = findExistingAsset(name, tallyType);
        if (existing != null) return existing.id;
        String key = assetKey(name, tallyType);
        Integer created = newAssetIdByKey.get(key);
        if (created != null) return created;

        BigDecimal balance = tallyType == 1
                ? targetLiabilityBalance.getOrDefault(targetSourceId, BigDecimal.ZERO)
                : targetLoanOutBalance.getOrDefault(targetSourceId, BigDecimal.ZERO);
        String symbol = "¥";
        Map<String, FieldValue> sourceRow = accountRowsById.get(targetSourceId);
        if (sourceRow != null) {
            symbol = symbolForAccount(sourceRow);
        }
        Map<String, FieldValue> wrapper = sourceRow != null ? sourceRow : new HashMap<>();
        int id = createAccount(name, tallyType, balance.setScale(2, RoundingMode.HALF_UP).doubleValue(), symbol, wrapper);
        if (targetSourceId > 0) {
            sourceAccountToTallyId.put(targetSourceId, id);
        }
        return id;
    }

    private AssetAccount findExistingAsset(String name, int type) {
        for (AssetAccount asset : existingAssets) {
            if (asset == null) continue;
            if (asset.type == type && name.equals(cleanText(asset.name))) {
                return asset;
            }
        }
        return null;
    }

    private int tallyAccountId(long sourceId) {
        if (sourceId <= 0) return 0;
        Integer mapped = sourceAccountToTallyId.get(sourceId);
        return mapped != null ? mapped : 0;
    }

    private String accountName(long sourceId, String fallback) {
        if (sourceId <= 0) return fallback;
        String name = accountNameById.get(sourceId);
        return name == null || name.isEmpty() ? fallback : name;
    }

    private String symbolForAccount(Map<String, FieldValue> accountRow) {
        int currencyId = asInt(accountRow, "currency");
        return currencySymbolById.getOrDefault(currencyId, "¥");
    }

    private String resolveTypeName(Map<String, FieldValue> detail) {
        String snapshot = cleanText(asString(detail, "typeName"));
        if (!snapshot.isEmpty()) return snapshot;
        String fallback = typeNameById.get(asLong(detail, "typeId"));
        return fallback != null ? fallback : "";
    }

    private String resolveItemTypeName(Map<String, FieldValue> detail) {
        String snapshot = cleanText(asString(detail, "itemTypeName"));
        if (!snapshot.isEmpty()) return snapshot;
        String fallback = itemTypeNameById.get(asLong(detail, "itemTypeId"));
        return fallback != null ? fallback : "";
    }

    private String resolveShopName(Map<String, FieldValue> detail) {
        String snapshot = cleanText(asString(detail, "shopName"));
        if (!snapshot.isEmpty()) return snapshot;
        String fallback = shopNameById.get(asLong(detail, "shopId"));
        return fallback != null ? fallback : "";
    }

    private double displayAmount(Map<String, FieldValue> detail) {
        int currencyId = asInt(detail, "currency");
        int bookCurrency = 0;
        Map<String, FieldValue> book = bookRowsById.get(asLong(detail, "accountBookId"));
        if (book != null) bookCurrency = asInt(book, "currency");
        return currencyId == bookCurrency
                ? asDouble(detail, "amount")
                : asDouble(detail, "currencyAmount");
    }

    private void ensureCategory(
            List<String> categories,
            Map<String, List<String>> subCategories,
            String category,
            String subCategory
    ) {
        if (category == null || category.isEmpty()) category = "其他";
        if (!categories.contains(category)) categories.add(category);
        if (subCategory != null && !subCategory.isEmpty()) {
            List<String> subs = subCategories.get(category);
            if (subs == null) {
                subs = new ArrayList<>();
                subCategories.put(category, subs);
            }
            if (!subs.contains(subCategory)) subs.add(subCategory);
        }
    }

    private String buildTransferNote(String fromName, String toName, String remark) {
        String note = (fromName == null || fromName.isEmpty() ? "未知账户" : fromName)
                + " -> "
                + (toName == null || toName.isEmpty() ? "未知账户" : toName);
        if (remark != null && !remark.isEmpty()) note += " | 备注: " + remark;
        return note;
    }

    private List<String> objectMeta(String baseRemark, String targetName) {
        List<String> meta = new ArrayList<>();
        if (targetName != null && !targetName.isEmpty() && !baseRemark.contains(targetName)) {
            meta.add("对象: " + targetName);
        }
        return meta;
    }

    private String buildNote(long date, String remark) {
        String time = noteDateFormat.format(new Date(date));
        return remark == null || remark.isEmpty() ? time : time + " " + remark;
    }

    private static String joinRemark(String baseRemark, List<String> meta) {
        StringBuilder sb = new StringBuilder();
        if (baseRemark != null && !baseRemark.isEmpty()) sb.append(baseRemark);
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

    private static void addIfPositive(Set<Long> set, long value) {
        if (value > 0) set.add(value);
    }

    private static BigDecimal decimal(double value) {
        if (!Double.isFinite(value)) return BigDecimal.ZERO;
        return BigDecimal.valueOf(value);
    }

    private static String formatAmount(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private static String assetKey(String name, int type) {
        return type + "|" + name;
    }

    private static String cleanText(String raw) {
        if (raw == null) return "";
        return raw.replace("\uFEFF", "").replace("\u00A0", " ").trim();
    }

    private static String normalizeRemark(String raw) {
        String s = cleanText(raw);
        if (s.isEmpty()) return "";
        s = s.replace("\r\n", "\n").replace('\r', '\n');
        return s.replaceAll("[\\t ]*\\n+[\\t ]*", " ").trim();
    }

    private static String encodeTags(String raw) {
        String s = cleanText(raw);
        if (s.isEmpty()) return "";
        return encodeTagNames(Arrays.asList(s.split("[，,、;；]+")));
    }

    private static String encodeTagNames(List<String> names) {
        if (names == null || names.isEmpty()) return "";
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        for (String part : names) {
            String tag = cleanText(part);
            while (tag.startsWith("#")) tag = tag.substring(1).trim();
            if (tag.isEmpty()) continue;
            if (tag.length() > 16) tag = tag.substring(0, 16);
            tags.add(tag);
            if (tags.size() >= 5) break;
        }
        return String.join(",", tags);
    }

    private void buildDetailTagIndex() {
        for (RelationRow rel : relations) {
            // ObjectBox RelationInfo relationId=5 对应 DetailEntity.tags <-> TagEntity.tags
            if (rel.relationId != 5) continue;
            long detailId = rel.inverse ? rel.targetId : rel.sourceId;
            long tagId = rel.inverse ? rel.sourceId : rel.targetId;
            detailTagIds.computeIfAbsent(detailId, k -> new LinkedHashSet<>()).add(tagId);
        }
    }

    private String buildDetailTags(Map<String, FieldValue> detail) {
        long detailId = asLong(detail, "id");
        Set<Long> ids = detailTagIds.get(detailId);
        if (ids != null && !ids.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (Long id : ids) {
                String name = tagNameById.get(id);
                if (name != null && !name.isEmpty()) names.add(name);
            }
            if (!names.isEmpty()) return encodeTagNames(names);
        }
        return encodeTags(asString(detail, "tagName"));
    }

    private BackupData.ImportedBudget parseImportedBudget() {
        List<Map<String, FieldValue>> items = rows("BudgetItemEntity");
        if (items.isEmpty()) return null;
        Map<Integer, Map<String, FieldValue>> chosen = new HashMap<>();
        Map<Integer, Integer> chosenScore = new HashMap<>();
        for (Map<String, FieldValue> row : items) {
            if (asBool(row, "isHide")) continue;
            if (asInt(row, "detailType") != 0) continue; // 仅导入支出预算
            if (!asBool(row, "isRepeat")) continue; // Tally 预算为长期规则
            long bookId = asLong(row, "bookId");
            if (hasBookRows && bookId > 0 && !activeBookIds.contains(bookId)) continue;
            int type = asInt(row, "type"); // 0=月 1=年 2=周
            if (type < 0 || type > 2) continue;
            double amount = asDouble(row, "amount");
            if (!Double.isFinite(amount) || amount <= 0.004) continue;
            int score = (asBool(row, "isDefault") ? 2 : 0) + (asBool(row, "showHome") ? 1 : 0);
            Integer prevScore = chosenScore.get(type);
            if (prevScore == null || score > prevScore) {
                chosen.put(type, row);
                chosenScore.put(type, score);
            }
        }
        if (chosen.isEmpty()) return null;
        BackupData.ImportedBudget budget = new BackupData.ImportedBudget();
        boolean any = false;
        for (Map.Entry<Integer, Map<String, FieldValue>> entry : chosen.entrySet()) {
            Map<String, FieldValue> row = entry.getValue();
            double amount = asDouble(row, "amount");
            int type = entry.getKey();
            if (type == 0) {
                budget.hasMonthly = true;
                budget.monthly = amount;
                any = true;
            } else if (type == 1) {
                budget.hasYearly = true;
                budget.yearly = amount;
                any = true;
            } else if (type == 2) {
                budget.hasWeekly = true;
                budget.weekly = amount;
                any = true;
            }
            long start = asLong(row, "startDate");
            if (start > 0 && (budget.startTime <= 0 || start < budget.startTime)) {
                budget.startTime = start;
            }
        }
        return any ? budget : null;
    }

    private static final class CyclePeriod {
        final String unit;
        final int interval;

        CyclePeriod(String unit, int interval) {
            this.unit = unit;
            this.interval = interval;
        }
    }

    private void importRecurringRules() {
        for (Map<String, FieldValue> row : rows("CycleEntity")) {
            if (asInt(row, "cycleType") != 0) continue; // 仅普通周期记账规则；分期/还款计划不映射为周期规则
            if (asBool(row, "error")) continue;
            long bookId = asLong(row, "bookId");
            if (hasBookRows && bookId > 0 && !activeBookIds.contains(bookId)) continue;
            if (isCycleEnded(row)) continue;
            String dataJson = asString(row, "data");
            if (dataJson == null || dataJson.trim().isEmpty()) continue;
            JsonObject data;
            try {
                JsonElement parsed = JsonParser.parseString(dataJson);
                if (!parsed.isJsonObject()) continue;
                data = parsed.getAsJsonObject();
            } catch (Exception ignored) {
                continue;
            }
            int detailType = jsonInt(data, 0, "detailType", "b");
            if (detailType != 0 && detailType != 1) continue;
            long bookIdFromData = jsonLong(data, bookId, "accountBookId", "m");
            int bookCurrency = 0;
            Map<String, FieldValue> bookRow = bookRowsById.get(bookId);
            if (bookRow == null) bookRow = bookRowsById.get(bookIdFromData);
            if (bookRow != null) bookCurrency = asInt(bookRow, "currency");
            int currencyId = jsonInt(data, 0, "currency", "h");
            double gross = jsonDouble(data, 0, "amount", "g");
            double currencyAmount = jsonDouble(data, 0, "currencyAmount", "q");
            double amount = currencyId == bookCurrency
                    ? (Math.abs(gross) > 0.0001 ? gross : currencyAmount)
                    : (Math.abs(currencyAmount) > 0.0001 ? currencyAmount : gross);
            amount = Math.abs(amount);
            if (!Double.isFinite(amount) || amount <= 0.004) continue;

            long typeId = jsonLong(data, 0, "typeId", "c");
            long itemTypeId = jsonLong(data, 0, "itemTypeId", "d");
            String typeName = cleanText(typeNameById.get(typeId));
            String itemTypeName = cleanText(itemTypeNameById.get(itemTypeId));
            String category;
            String subCategory = "";
            if (detailType == 0) {
                category = typeName.isEmpty() ? "其他" : typeName;
                subCategory = itemTypeName;
                if (!subCategory.isEmpty() && subCategory.equals(category)) subCategory = "";
                ensureCategory(expCats, subCatMap, category, subCategory);
            } else {
                if (typeName.isEmpty() || "收入".equals(typeName) || "其它".equals(typeName) || "其他".equals(typeName)) {
                    category = itemTypeName.isEmpty() ? "其他收入" : itemTypeName;
                } else {
                    category = typeName;
                    subCategory = itemTypeName;
                }
                if (!subCategory.isEmpty() && subCategory.equals(category)) subCategory = "";
                ensureCategory(incCats, subCatMap, category, subCategory);
            }

            CyclePeriod period = resolveCyclePeriod(row);
            if (period == null) continue;
            long rawStart = asLong(row, "nextCreateTime");
            if (rawStart <= 0L) rawStart = asLong(row, "startTime");
            if (rawStart <= 0L) continue;
            int endMode = asInt(row, "endMode");
            long endDate = 0L;
            if (endMode == 1) {
                endDate = asLong(row, "endTime");
            } else if (endMode == 2) {
                int total = asInt(row, "executeCount");
                int done = asInt(row, "addCount");
                int remaining = total - done;
                if (remaining <= 0) continue;
                endDate = advanceCycleEndTime(rawStart, period.unit, period.interval, remaining - 1);
            }

            long sourceAccountId = jsonLong(data, asLong(row, "accountId"), "accountId", "e");
            String remark = normalizeRemark(jsonString(data, null, "remark", "l"));
            String note = remark;
            int cycleTypeRaw = asInt(row, "type");
            if (cycleTypeRaw == 6 || cycleTypeRaw == 7) {
                String suffix = "(小星自动顺延工作日规则，Tally按每日近似)";
                note = note.isEmpty() ? suffix : note + " " + suffix;
            }

            RecurringRule rule = new RecurringRule();
            rule.type = detailType;
            rule.amount = amount;
            rule.currencySymbol = currencySymbolById.getOrDefault(currencyId, "¥");
            rule.category = category;
            rule.subCategory = subCategory;
            rule.assetId = tallyAccountId(sourceAccountId);
            rule.periodUnit = period.unit;
            rule.periodInterval = period.interval;
            rule.startDate = rawStart;
            rule.endDate = endDate;
            rule.triggerTime = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(rawStart));
            rule.note = note;
            rule.isEnabled = !asBool(row, "isPause");
            rule.createTime = System.currentTimeMillis();
            recurringRules.add(rule);
        }
    }

    private boolean isCycleEnded(Map<String, FieldValue> row) {
        int endMode = asInt(row, "endMode");
        if (endMode == 0) return false;
        if (endMode == 2) return asInt(row, "addCount") >= asInt(row, "executeCount");
        long endTime = asLong(row, "endTime");
        long next = asLong(row, "nextCreateTime");
        return endTime > 0L && next > 0L && next > endTime;
    }

    private static CyclePeriod resolveCyclePeriod(Map<String, FieldValue> row) {
        int type = asInt(row, "type");
        switch (type) {
            case 0: return new CyclePeriod("DAY", 1);
            case 1: return new CyclePeriod("WEEK", 1);
            case 2: return new CyclePeriod("MONTH", 1);
            case 3: return new CyclePeriod("MONTH", 3);
            case 4: return new CyclePeriod("YEAR", 1);
            case 5: return new CyclePeriod("DAY", Math.max(1, asInt(row, "num")));
            case 6:
            case 7: return new CyclePeriod("DAY", 1);
            default: return null;
        }
    }

    private static long advanceCycleEndTime(long startMs, String unit, int interval, int steps) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(startMs);
        int anchorDay = cal.get(Calendar.DAY_OF_MONTH);
        for (int i = 0; i < steps; i++) {
            if ("DAY".equals(unit)) {
                cal.add(Calendar.DAY_OF_MONTH, interval);
            } else if ("WEEK".equals(unit)) {
                cal.add(Calendar.WEEK_OF_YEAR, interval);
            } else if ("YEAR".equals(unit)) {
                cal.add(Calendar.YEAR, interval);
                int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
                cal.set(Calendar.DAY_OF_MONTH, Math.min(anchorDay, maxDay));
            } else {
                cal.add(Calendar.MONTH, interval);
                int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
                cal.set(Calendar.DAY_OF_MONTH, Math.min(anchorDay, maxDay));
            }
        }
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        return cal.getTimeInMillis();
    }

    private static JsonElement jsonField(JsonObject obj, String... keys) {
        for (String key : keys) {
            if (obj == null || key == null) continue;
            if (obj.has(key)) {
                JsonElement element = obj.get(key);
                if (element != null && !element.isJsonNull()) return element;
            }
        }
        return null;
    }

    private static int jsonInt(JsonObject obj, int fallback, String... keys) {
        JsonElement element = jsonField(obj, keys);
        if (element == null) return fallback;
        try {
            return element.getAsInt();
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static long jsonLong(JsonObject obj, long fallback, String... keys) {
        JsonElement element = jsonField(obj, keys);
        if (element == null) return fallback;
        try {
            return element.getAsLong();
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static double jsonDouble(JsonObject obj, double fallback, String... keys) {
        JsonElement element = jsonField(obj, keys);
        if (element == null) return fallback;
        try {
            return element.getAsDouble();
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static String jsonString(JsonObject obj, String fallback, String... keys) {
        JsonElement element = jsonField(obj, keys);
        if (element == null) return fallback;
        try {
            return element.getAsString();
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static String currencyCodeToSymbol(String code, String name) {
        String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        switch (c) {
            case "CNY":
            case "RMB":
                return "¥";
            case "USD":
                return "$";
            case "EUR":
                return "€";
            case "GBP":
                return "£";
            case "HKD":
                return "HK$";
            case "TWD":
                return "NT$";
            case "JPY":
                return "JP¥";
            case "KRW":
                return "₩";
            case "CAD":
                return "C$";
            case "AUD":
                return "A$";
            case "SGD":
                return "S$";
            case "NZD":
                return "NZ$";
            case "INR":
                return "₹";
            case "RUB":
                return "₽";
            case "THB":
                return "฿";
            case "VND":
                return "₫";
            case "PHP":
                return "₱";
            case "BRL":
                return "R$";
            case "IDR":
                return "Rp";
            case "MYR":
                return "RM";
            case "CHF":
                return "CHF";
            case "TRY":
                return "₺";
            case "ILS":
                return "₪";
            case "SEK":
            case "NOK":
            case "DKK":
                return "kr";
            case "PLN":
                return "zł";
            case "CZK":
                return "Kč";
            case "HUF":
                return "Ft";
            case "RON":
                return "lei";
            case "BGN":
                return "лв";
            case "RSD":
                return "RSD";
            case "BYN":
                return "BYN";
            case "UAH":
                return "₴";
            case "MDL":
                return "L";
            case "ALL":
                return "Lek";
            case "BAM":
                return "KM";
            case "MKD":
                return "den";
            case "GEL":
                return "₾";
            case "AMD":
                return "֏";
            case "AZN":
                return "₼";
            case "KWD":
                return "KD";
            case "SAR":
                return "SR";
            case "AED":
                return "DH";
            case "ZAR":
                return "R";
            case "NGN":
                return "₦";
            case "EGP":
                return "E£";
            default:
                String n = name == null ? "" : name;
                if (n.contains("人民币") || n.equals("元")) return "¥";
                if (n.contains("美元")) return "$";
                if (n.contains("日元")) return "JP¥";
                if (n.contains("欧元")) return "€";
                if (n.contains("英镑")) return "£";
                if (n.contains("港币") || n.contains("港元")) return "HK$";
                return "¥";
        }
    }
}
