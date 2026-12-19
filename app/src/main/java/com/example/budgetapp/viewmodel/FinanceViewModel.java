package com.example.budgetapp.viewmodel;

import android.app.Application;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.budgetapp.database.AaLedgerDao;
import com.example.budgetapp.database.AppDatabase;
import com.example.budgetapp.database.AssetAccount;
import com.example.budgetapp.database.AssetAccountDao;
import com.example.budgetapp.database.BigItem;
import com.example.budgetapp.database.BigItemDao;
import com.example.budgetapp.database.Goal;
import com.example.budgetapp.database.GoalDao;
import com.example.budgetapp.database.LedgerDao;
import com.example.budgetapp.database.LedgerEntity;
import com.example.budgetapp.database.LedgerMemberEntity;
import com.example.budgetapp.database.ReimbursementRecord;
import com.example.budgetapp.database.ReimbursementRecordDao;
import com.example.budgetapp.database.RenewalItem;
import com.example.budgetapp.database.SplitExpenseEntity;
import com.example.budgetapp.database.Transaction;
import com.example.budgetapp.database.TransactionDao;
import com.example.budgetapp.util.LedgerManager;

import java.util.List;
import java.util.function.Consumer;

/**
 * 核心 ViewModel：管理所有财务数据，包括账单、资产和预算存储目标。
 */
public class FinanceViewModel extends AndroidViewModel {
    private final TransactionDao transactionDao;
    private final AssetAccountDao assetDao;
    private final GoalDao goalDao; // 新增 GoalDao
    private final LedgerDao ledgerDao; // 新增多账本 DAO
    private final AaLedgerDao aaLedgerDao; // 新增 AA 记账 DAO
    private final BigItemDao bigItemDao; // 新增我的大件 DAO
    private final ReimbursementRecordDao reimbursementRecordDao;
    private final AppDatabase database; // 显式持有数据库引用以供 DAO 访问

    private final LiveData<List<Transaction>> allTransactions;
    private final LiveData<List<AssetAccount>> allAssets;
    private final LiveData<List<Goal>> allGoals; // 新增 LiveData 观察存储目标
    private final LiveData<List<BigItem>> allBigItems; // 新增 LiveData 观察我的大件
    private final LiveData<List<LedgerEntity>> allLedgers;
    private final LiveData<List<LedgerDao.LedgerSummary>> ledgerSummaries;
    private final LiveData<List<AaLedgerDao.AaLedgerSummary>> aaLedgerSummaries;
    private final LiveData<Long> effectiveLedgerId;
    private final LiveData<List<Transaction>> pendingReimburseTransactionsLive;
    private final LiveData<List<Transaction>> reimburseHistoryTransactionsLive;

    // ================= 新增：动态查询所需变量 =================
    // 存储当前请求的时间范围：[0]是start，[1]是end
    private final MutableLiveData<long[]> currentRangeFilter = new MutableLiveData<>();

    // 合并时间范围与当前激活账本的触发器
    private final MediatorLiveData<long[]> rangeAndLedgerTrigger = new MediatorLiveData<>();

    // 动态观察该时间段内的账单
    private final LiveData<List<Transaction>> rangeTransactions;
    public FinanceViewModel(@NonNull Application application) {
        super(application);
        LedgerManager.ensureInitialized(application);
        // 1. 获取数据库实例
        database = AppDatabase.getDatabase(application);

        // 2. 初始化所有 DAO
        transactionDao = database.transactionDao();
        assetDao = database.assetAccountDao();
        goalDao = database.goalDao(); // 初始化新 DAO
        ledgerDao = database.ledgerDao();
        aaLedgerDao = database.aaLedgerDao();
        bigItemDao = database.bigItemDao();
        reimbursementRecordDao = database.reimbursementRecordDao();

        // 3. 初始化 LiveData (观察者模式)
        effectiveLedgerId = LedgerManager.getEffectiveLedgerIdLive(application);
        pendingReimburseTransactionsLive = Transformations.switchMap(effectiveLedgerId, ledgerId ->
                transactionDao.getPendingReimburseTransactionsByLedgerLive(
                        ledgerId != null ? ledgerId : LedgerManager.TOTAL_LEDGER_ID
                )
        );
        reimburseHistoryTransactionsLive = Transformations.switchMap(effectiveLedgerId, ledgerId ->
                transactionDao.getReimburseHistoryTransactionsByLedgerLive(
                        ledgerId != null ? ledgerId : LedgerManager.TOTAL_LEDGER_ID
                )
        );
        allLedgers = ledgerDao.getAllLedgersLive();
        ledgerSummaries = ledgerDao.getLedgerSummariesLive();
        aaLedgerSummaries = aaLedgerDao.getAaLedgerSummariesLive();
        allTransactions = Transformations.switchMap(effectiveLedgerId, ledgerId ->
                transactionDao.getTransactionsByLedgerLive(ledgerId != null ? ledgerId : LedgerManager.TOTAL_LEDGER_ID)
        );
        allAssets = assetDao.getAllAssets();
        allGoals = goalDao.getAllGoals(); // 获取所有目标
        allBigItems = bigItemDao.getAllBigItemsLive();

        rangeAndLedgerTrigger.addSource(currentRangeFilter, range -> emitRangeAndLedger(range, effectiveLedgerId.getValue()));
        rangeAndLedgerTrigger.addSource(effectiveLedgerId, ledgerId -> emitRangeAndLedger(currentRangeFilter.getValue(), ledgerId));

        // 新增：利用 Transformations.switchMap 实现只要时间范围或账本变化，就自动去数据库查新数据
        rangeTransactions = Transformations.switchMap(rangeAndLedgerTrigger, params -> {
            if (params == null || params.length != 3) {
                return new MutableLiveData<>();
            }
            return transactionDao.getTransactionsByRangeAndLedgerLive(params[0], params[1], params[2]);
        });
    }

    private void emitRangeAndLedger(long[] range, Long ledgerId) {
        if (range == null || range.length != 2) return;
        long lid = ledgerId != null ? ledgerId : LedgerManager.getEffectiveLedgerId(getApplication());
        rangeAndLedgerTrigger.setValue(new long[]{range[0], range[1], lid});
    }

    /**
     * 【新增】同步增加账单及对应的双边资产余额（用于 AI 记账和正常入账）
     */
    public void addTransactionWithAssetSync(Transaction transaction) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            // 兜底保护：若目标账本为 AA 账本且为支出，自动分流写入 split_expenses 并触发云端同步，绝不误入个人 transactions
            if (transaction != null && transaction.ledgerId > 0L && transaction.type == 0) {
                LedgerEntity targetLedger = ledgerDao.getLedgerByIdSync(transaction.ledgerId);
                if (targetLedger != null && targetLedger.isAaMode()) {
                    com.example.budgetapp.aa.AaQuickRecordHelper.insertQuickAaExpenseSync(
                            getApplication(),
                            transaction.ledgerId,
                            transaction.amount,
                            transaction.category,
                            transaction.subCategory,
                            transaction.note,
                            transaction.remark,
                            transaction.date
                    );
                    notifyWidgetUpdate();
                    return;
                }
            }
            database.runInTransaction(() -> {
                // 1. 处理己方支付账户（如微信、支付宝）的资产变更
                if (transaction.assetId != 0) {
                    AssetAccount asset = assetDao.getAssetByIdSync(transaction.assetId);
                    if (asset != null) {
                        applyAssetBalance(asset, transaction); // 调用已有的加减逻辑
                        assetDao.update(asset);
                    }
                }

                // 2. 处理对方资产（负债/借出对象）的变更
                if (transaction.type == 3 || transaction.type == 4) {
                    // 类型3（负债借入）或类型4（借出）：增加对应的负债/借出账户金额
                    if (transaction.targetObject != null && !transaction.targetObject.isEmpty()) {
                        int targetType = (transaction.type == 3) ? 1 : 2;
                        AssetAccount targetAccount = assetDao.getAssetByNameAndType(transaction.targetObject, targetType);
                        if (targetAccount == null) {
                            // 如果是新对象，直接创建这个资产
                            targetAccount = new AssetAccount(transaction.targetObject, transaction.amount, targetType);
                            assetDao.insert(targetAccount);
                        } else {
                            // 如果已有对象，累加欠款/借出额
                            targetAccount.amount += transaction.amount;
                            assetDao.update(targetAccount);
                        }
                    }
                } else if (transaction.type == 0) {
                    AssetAccount liabilityAccount = findAccountForNote(transaction, 1);
                    if (liabilityAccount != null) {
                        liabilityAccount.amount -= transaction.amount;
                        if (liabilityAccount.amount <= 0) {
                            liabilityAccount.amount = 0;
                        }
                        assetDao.update(liabilityAccount);
                    }
                } else if (transaction.type == 1) {
                    AssetAccount lentAccount = findAccountForNote(transaction, 2);
                    if (lentAccount != null) {
                        lentAccount.amount -= transaction.amount;
                        if (lentAccount.amount <= 0) {
                            lentAccount.amount = 0;
                        }
                        assetDao.update(lentAccount);
                    }
                }

                // 3. 最终把账单记录插进数据库（确保 ledgerId 有效）
                if (transaction.ledgerId <= 0L) {
                    transaction.ledgerId = LedgerManager.getDefaultLedgerIdSync(getApplication());
                }
                com.example.budgetapp.util.TagManager.autoPopulateTagsIfNeeded(getApplication(), transaction);
                transactionDao.insert(transaction);
            });
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate(); // 事务完成后通知桌面小部件刷新
        });
    }

    // ================= 账单记录 (Transaction) 相关 =================

    public LiveData<List<Transaction>> getAllTransactions() {
        return allTransactions;
    }

    public LiveData<List<Transaction>> getSettledTransactionsByRangeLive(long start, long end) {
        return Transformations.switchMap(effectiveLedgerId, ledgerId ->
                transactionDao.getSettledTransactionsByRangeAndLedgerLive(
                        start, end, ledgerId != null ? ledgerId : LedgerManager.TOTAL_LEDGER_ID
                )
        );
    }

    public LiveData<com.example.budgetapp.database.TransactionStatsSummary> getTransactionStatsSummaryLive() {
        return transactionDao.getTransactionStatsSummaryLive();
    }

    public void addTransaction(Transaction transaction) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (transaction.ledgerId <= 0L) {
                transaction.ledgerId = LedgerManager.getDefaultLedgerIdSync(getApplication());
            }
            transactionDao.insert(transaction);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate(); // 【新增】
        });
    }

    public void deleteTransaction(Transaction transaction) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            transactionDao.delete(transaction);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate(); // 【新增】
            // 【向量分类】账单删除后同步删除对应样本（FR-6.5）
            try {
                if (transaction != null && transaction.id > 0) {
                    com.example.budgetapp.vector.VectorLearningQueue.get(getApplication())
                            .enqueueDelete(transaction.id);
                }
            } catch (Throwable ignored) {
            }
        });
    }

    public void updateTransaction(Transaction transaction) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            // 【向量分类】先取旧值，判断分类是否被修改（FR-6）
            Transaction old = null;
            try {
                old = transactionDao.getByIdSync(transaction.id);
            } catch (Throwable ignored) {
            }
            transactionDao.update(transaction);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate(); // 【新增】
            syncVectorSample(old, transaction);
        });
    }

    /**
     * 【增强】同步修改历史账单及对应的双边资产余额
     */
    public void updateTransactionWithAssetSync(Transaction oldTx, Transaction newTx) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            database.runInTransaction(() -> {
                // 1. 处理己方支付账户（如微信、支付宝）的资产变更
                if (oldTx.assetId == newTx.assetId && oldTx.assetId != 0) {
                    AssetAccount asset = assetDao.getAssetByIdSync(oldTx.assetId);
                    if (asset != null) {
                        revertAssetBalance(asset, oldTx); // 先撤回旧金额
                        applyAssetBalance(asset, newTx);  // 再应用新金额
                        assetDao.update(asset);
                    }
                } else {
                    if (oldTx.assetId != 0) {
                        AssetAccount oldAsset = assetDao.getAssetByIdSync(oldTx.assetId);
                        if (oldAsset != null) {
                            revertAssetBalance(oldAsset, oldTx);
                            assetDao.update(oldAsset);
                        }
                    }
                    if (newTx.assetId != 0) {
                        AssetAccount newAsset = assetDao.getAssetByIdSync(newTx.assetId);
                        if (newAsset != null) {
                            applyAssetBalance(newAsset, newTx);
                            assetDao.update(newAsset);
                        }
                    }
                }

                // 2. 处理对方资产（负债/借出对象）的变更
                // a) 撤回旧交易对负债/借出账户的影响
                if (oldTx.type == 3 || oldTx.type == 4) {
                    // 旧交易是负债借入或借出：减少对应账户金额
                    if (oldTx.targetObject != null && !oldTx.targetObject.isEmpty()) {
                        int oldTargetType = (oldTx.type == 3) ? 1 : 2;
                        AssetAccount oldTargetAccount = assetDao.getAssetByNameAndType(oldTx.targetObject, oldTargetType);
                        if (oldTargetAccount != null) {
                            oldTargetAccount.amount -= oldTx.amount;
                            if (oldTargetAccount.amount <= 0) {
                                oldTargetAccount.amount = 0;
                            }
                            assetDao.update(oldTargetAccount);
                        }
                    }
                } else if (oldTx.type == 0) {
                    AssetAccount liabilityAccount = findAccountForNote(oldTx, 1);
                    if (liabilityAccount != null) {
                        liabilityAccount.amount += oldTx.amount;
                        assetDao.update(liabilityAccount);
                    }
                } else if (oldTx.type == 1) {
                    AssetAccount lentAccount = findAccountForNote(oldTx, 2);
                    if (lentAccount != null) {
                        lentAccount.amount += oldTx.amount;
                        assetDao.update(lentAccount);
                    }
                }
                
                // b) 应用新交易对负债/借出账户的影响
                if (newTx.type == 3 || newTx.type == 4) {
                    // 新交易是负债借入或借出：增加对应账户金额
                    if (newTx.targetObject != null && !newTx.targetObject.isEmpty()) {
                        int newTargetType = (newTx.type == 3) ? 1 : 2;
                        AssetAccount newTargetAccount = assetDao.getAssetByNameAndType(newTx.targetObject, newTargetType);
                        if (newTargetAccount == null) {
                            newTargetAccount = new AssetAccount(newTx.targetObject, newTx.amount, newTargetType);
                            assetDao.insert(newTargetAccount);
                        } else {
                            newTargetAccount.amount += newTx.amount;
                            assetDao.update(newTargetAccount);
                        }
                    }
                } else if (newTx.type == 0) {
                    AssetAccount liabilityAccount = findAccountForNote(newTx, 1);
                    if (liabilityAccount != null) {
                        liabilityAccount.amount -= newTx.amount;
                        if (liabilityAccount.amount <= 0) {
                            liabilityAccount.amount = 0;
                        }
                        assetDao.update(liabilityAccount);
                    }
                } else if (newTx.type == 1) {
                    AssetAccount lentAccount = findAccountForNote(newTx, 2);
                    if (lentAccount != null) {
                        lentAccount.amount -= newTx.amount;
                        if (lentAccount.amount <= 0) {
                            lentAccount.amount = 0;
                        }
                        assetDao.update(lentAccount);
                    }
                }

                // 3. 最终更新数据库中的账单记录
                transactionDao.update(newTx);
            });
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate(); // 【新增】事务完成后通知刷新
            syncVectorSample(oldTx, newTx);
        });
    }

    /**
     * 【向量分类】应用内修改分类后重新学习（FR-6）。
     *
     * 只改标签不重算向量；文本变了才重新 embedding。类型变成转账/借还时删除样本。
     */
    private void syncVectorSample(Transaction oldTx, Transaction newTx) {
        try {
            if (newTx == null || newTx.id <= 0) return;
            if (!com.example.budgetapp.vector.VectorConfig.isEnabled(getApplication())) return;

            // 变成转账/借入/借出 → 不属于分类学习范围，删除样本
            if (newTx.type != 0 && newTx.type != 1) {
                com.example.budgetapp.vector.VectorLearningQueue.get(getApplication())
                        .enqueueDelete(newTx.id);
                return;
            }

            boolean catChanged = oldTx == null || !eq(oldTx.category, newTx.category);
            boolean subChanged = oldTx == null || !eq(oldTx.subCategory, newTx.subCategory);
            boolean textChanged = oldTx == null || !eq(oldTx.note, newTx.note);
            if (!catChanged && !subChanged && !textChanged) return;

            com.example.budgetapp.vector.VectorLearningQueue.get(getApplication())
                    .enqueueRelabel(newTx.id, newTx.note, newTx.type,
                            newTx.category, newTx.subCategory, textChanged);
        } catch (Throwable ignored) {
        }
    }

    private static boolean eq(String a, String b) {
        return (a == null ? "" : a).equals(b == null ? "" : b);
    }

    /** 按备注/去除时间前缀后的备注/remark 匹配目标负债或借出账户。 */
    private AssetAccount findAccountForNote(Transaction tx, int type) {
        if (tx == null) return null;
        AssetAccount found = null;
        if (tx.note != null && !tx.note.isEmpty()) {
            found = assetDao.getAssetByNameAndType(tx.note, type);
            if (found == null) {
                String stripped = com.example.budgetapp.util.ThemeConfig.stripLeadingNoteTime(tx.note);
                if (!stripped.isEmpty() && !stripped.equals(tx.note)) {
                    found = assetDao.getAssetByNameAndType(stripped, type);
                }
            }
        }
        if (found == null && tx.remark != null && !tx.remark.trim().isEmpty()) {
            found = assetDao.getAssetByNameAndType(tx.remark.trim(), type);
        }
        return found;
    }

    private void rollbackAllReimbursements(Transaction tx) {
        if (tx == null) return;
        List<ReimbursementRecord> records = reimbursementRecordDao.getByTxIdSync(tx.id);
        if (records != null && !records.isEmpty()) {
            for (ReimbursementRecord rec : records) {
                if (rec.assetId <= 0 || rec.amount <= 0.0 || !Double.isFinite(rec.amount)) continue;
                AssetAccount asset = assetDao.getAssetByIdSync(rec.assetId);
                if (asset == null) continue;
                if (asset.type == 0 || asset.type == 3) {
                    asset.amount -= rec.amount;
                } else if (asset.type == 1 || asset.type == 2) {
                    asset.amount += rec.amount;
                }
                if (Double.isFinite(asset.amount)) assetDao.update(asset);
            }
            reimbursementRecordDao.deleteByTxId(tx.id);
            return;
        }
        // 兼容旧数据：没有分笔流水时按交易上的累计报销字段回滚
        if (tx.reimbursedAmount > 0.004 && tx.reimburseAssetId > 0) {
            AssetAccount asset = assetDao.getAssetByIdSync(tx.reimburseAssetId);
            if (asset != null) {
                if (asset.type == 0 || asset.type == 3) {
                    asset.amount -= tx.reimbursedAmount;
                } else if (asset.type == 1 || asset.type == 2) {
                    asset.amount += tx.reimbursedAmount;
                }
                if (Double.isFinite(asset.amount)) assetDao.update(asset);
            }
        }
    }

    // 【增强】撤回账单对己方资产的影响 (兼容 0支出, 1收入, 2转账, 3负债/理财, 4借出)
    private void revertAssetBalance(AssetAccount asset, Transaction tx) {
        if (asset.type == 0 || asset.type == 3) {
            // 普通资产/理财账户：撤回支出(0)和借出(4)余额增加，撤回收入(1)和负债借入(3)余额减少
            if (tx.type == 0 || tx.type == 4) asset.amount += tx.amount;
            else if (tx.type == 1 || tx.type == 3) asset.amount -= tx.amount;
        } else if (asset.type == 1) {
            // 负债账户(信用卡)：撤回支出(0)和借出(4)负债减少，撤回收入(1)和负债借入(3)负债增加
            if (tx.type == 0 || tx.type == 4) asset.amount -= tx.amount;
            else if (tx.type == 1 || tx.type == 3) asset.amount += tx.amount;
        } else if (asset.type == 2) {
            // 借出账户：撤回支出(0)和借出(4)借出减少，撤回收入(1)和负债借入(3)借出增加（撤回还款）
            if (tx.type == 0 || tx.type == 4) asset.amount -= tx.amount;
            else if (tx.type == 1 || tx.type == 3) asset.amount += tx.amount;
        }
    }

    // 【增强】应用账单对己方资产的影响 (兼容 0支出, 1收入, 2转账, 3负债/理财, 4借出)
    private void applyAssetBalance(AssetAccount asset, Transaction tx) {
        if (asset.type == 0 || asset.type == 3) {
            // 普通资产/理财账户：支出(0)和借出(4)余额减少，收入(1)和负债借入(3)余额增加
            if (tx.type == 0 || tx.type == 4) asset.amount -= tx.amount;
            else if (tx.type == 1 || tx.type == 3) asset.amount += tx.amount;
        } else if (asset.type == 1) {
            // 负债账户(信用卡)：支出(0)和借出(4)负债增加，收入(1)和负债借入(3)负债减少（还债）
            if (tx.type == 0 || tx.type == 4) asset.amount += tx.amount;
            else if (tx.type == 1 || tx.type == 3) asset.amount -= tx.amount;
        } else if (asset.type == 2) {
            // 借出账户：支出(0)和借出(4)借出增加，收入(1)和负债借入(3)借出减少（对方还钱）
            if (tx.type == 0 || tx.type == 4) asset.amount += tx.amount;
            else if (tx.type == 1 || tx.type == 3) asset.amount -= tx.amount;
        }
    }

    // ================= 资产账户 (Asset) 相关 =================

    public LiveData<List<AssetAccount>> getAllAssets() {
        return allAssets;
    }

    public void addAsset(AssetAccount asset) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            assetDao.insert(asset);
            ensureInterestAlarmIfNeeded();
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate();
        });
    }

    public void updateAsset(AssetAccount asset) {
        updateAsset(asset, null, null);
    }

    /**
     * 事务化更新可变字段，并按原余额差值合并并发余额变动，避免表单旧快照覆盖新流水。
     */
    public void updateAsset(AssetAccount asset, Double originalAmount, Consumer<Boolean> callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            final boolean[] ok = {false};
            database.runInTransaction(() -> {
                if (asset == null) return;
                AssetAccount fresh = assetDao.getAssetByIdSync(asset.id);
                if (fresh == null) return;
                double formAmount = Double.isFinite(asset.amount) ? asset.amount : fresh.amount;
                if (originalAmount != null && Double.isFinite(originalAmount)) {
                    double delta = formAmount - originalAmount;
                    double next = Math.abs(fresh.amount - originalAmount) <= 0.005
                            ? formAmount
                            : fresh.amount + delta;
                    if (Double.isFinite(next)) fresh.amount = next;
                } else if (Double.isFinite(asset.amount)) {
                    fresh.amount = asset.amount;
                }
                fresh.name = asset.name;
                fresh.isIncludedInTotal = asset.isIncludedInTotal;
                fresh.assetCategory = asset.assetCategory;
                fresh.noteText = asset.noteText;
                fresh.colorType = asset.colorType;
                fresh.customColorHex = asset.customColorHex;
                fresh.svgIcon = asset.svgIcon;
                fresh.photoPaths = asset.photoPaths;
                fresh.repaymentHighlightColor = asset.repaymentHighlightColor;
                fresh.durationMonths = asset.durationMonths;
                fresh.expectedReturn = asset.expectedReturn;
                fresh.depositDate = asset.depositDate;
                fresh.creditLimit = asset.creditLimit;
                fresh.billingDay = asset.billingDay;
                fresh.repaymentDayType = asset.repaymentDayType;
                fresh.repaymentDayValue = asset.repaymentDayValue;
                fresh.interestRate = asset.interestRate;
                fresh.isFixedTerm = asset.isFixedTerm;
                fresh.isCompoundInterest = asset.isCompoundInterest;
                fresh.totalInstallments = asset.totalInstallments;
                fresh.installmentAmount = asset.installmentAmount;
                fresh.updateTime = asset.updateTime > 0 ? asset.updateTime : System.currentTimeMillis();
                assetDao.update(fresh);
                ok[0] = true;
            });
            if (ok[0]) {
                ensureInterestAlarmIfNeeded();
                com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
                notifyWidgetUpdate();
            }
            if (callback != null) {
                final boolean result = ok[0];
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.accept(result));
            }
        });
    }

    public void deleteAsset(AssetAccount asset) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            assetDao.delete(asset);
            ensureInterestAlarmIfNeeded();
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate();
        });
    }

    private void ensureInterestAlarmIfNeeded() {
        try {
            List<AssetAccount> deposits = assetDao.getCurrentDepositAssetsSync();
            boolean hasActive = false;
            if (deposits != null) {
                for (AssetAccount a : deposits) {
                    if (a != null && a.interestRate > 0 && !a.isFixedTerm) {
                        hasActive = true;
                        break;
                    }
                }
            }
            if (hasActive) {
                com.example.budgetapp.service.DailyInterestService.scheduleAlarm(getApplication());
            }
        } catch (Throwable ignored) {
        }
    }

    // ================= 预算目标 (Goal) 相关 =================

    public LiveData<List<Goal>> getAllGoals() {
        return allGoals;
    }

    public void insertGoal(Goal goal) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            goalDao.insert(goal);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    public void deleteGoal(Goal goal) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            goalDao.delete(goal);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    /**
     * 设置唯一优先目标
     * 逻辑：清空之前所有的优先标记，将当前目标设为优先
     */
    public void setPriorityGoal(Goal goal) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            goalDao.clearPriorities(); // 先将所有目标的 isPriority 设为 0
            goal.isPriority = true;
            goalDao.update(goal); // 更新当前目标的优先状态
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    /**
     * 事务化保存/更新储蓄目标，避免多线程竞态导致优先目标状态错乱。
     */
    public void saveGoal(Goal goal, boolean clearOtherPriorities) {
        if (goal == null) return;
        AppDatabase.databaseWriteExecutor.execute(() -> {
            database.runInTransaction(() -> {
                if (clearOtherPriorities) {
                    goalDao.clearPriorities();
                }
                if (goal.id > 0) {
                    goalDao.update(goal);
                } else {
                    goalDao.insert(goal);
                }
            });
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    // ================= 业务逻辑：撤回与自动续费 =================

    /**
     * 【增强】撤回账单功能
     * @param transaction 要删除的账单
     * @param targetAssetId 关联要恢复余额的己方资产ID
     */
    public void revokeTransaction(Transaction transaction, int targetAssetId) {
        revokeTransaction(transaction, targetAssetId, null);
    }

    public void revokeTransaction(Transaction transaction, int targetAssetId, Consumer<Boolean> callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (transaction == null) {
                if (callback != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.accept(false));
                }
                return;
            }
            final boolean[] revoked = {false};
            database.runInTransaction(() -> {
                // 0. 幂等校验：防止双击或并发撤回导致双倍退回资产余额
                Transaction existing = transactionDao.getByIdSync(transaction.id);
                if (existing == null) {
                    return;
                }
                // 1. 删除交易流水
                transactionDao.delete(existing);
                revoked[0] = true;

                // 2. 撤回己方支付账户余额（始终以数据库中的 existing 为准）
                int ownAssetId = existing.assetId != 0 ? existing.assetId : targetAssetId;
                if (ownAssetId != 0) {
                    AssetAccount asset = assetDao.getAssetByIdSync(ownAssetId);
                    if (asset != null) {
                        revertAssetBalance(asset, existing);
                        assetDao.update(asset);
                    }
                }

                // 2b. 若该支出已存在报销/退款抵扣，按流水逐笔回滚对应入账资产余额
                if (existing.type == 0) {
                    rollbackAllReimbursements(existing);
                }

                // 3. 撤回对方资产 (负债/借出对象)
                if (existing.type == 3 || existing.type == 4) {
                    if (existing.targetObject != null && !existing.targetObject.isEmpty()) {
                        int targetAssetType = (existing.type == 3) ? 1 : 2;
                        AssetAccount targetAccount = assetDao.getAssetByNameAndType(existing.targetObject, targetAssetType);
                        if (targetAccount != null) {
                            targetAccount.amount -= existing.amount;
                            if (targetAccount.amount <= 0.01) {
                                assetDao.delete(targetAccount);
                            } else {
                                assetDao.update(targetAccount);
                            }
                        }
                    }
                } else if (existing.type == 0) {
                    AssetAccount liabilityAccount = findAccountForNote(existing, 1);
                    if (liabilityAccount != null) {
                        liabilityAccount.amount += existing.amount;
                        assetDao.update(liabilityAccount);
                    }
                } else if (existing.type == 1) {
                    AssetAccount lentAccount = findAccountForNote(existing, 2);
                    if (lentAccount != null) {
                        lentAccount.amount += existing.amount;
                        assetDao.update(lentAccount);
                    }
                }
                try {
                    com.example.budgetapp.vector.VectorLearningQueue.get(getApplication()).enqueueDelete(existing.id);
                } catch (Throwable ignored) {
                }
            });
            if (revoked[0]) {
                com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
                notifyWidgetUpdate();
            }
            if (callback != null) {
                final boolean ok = revoked[0];
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.accept(ok));
            }
        });
    }

    // ================= 我的大件 (BigItem) 相关 =================

    public LiveData<List<BigItem>> getAllBigItems() {
        return allBigItems;
    }

    public void insertBigItem(BigItem item) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            bigItemDao.insert(item);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    public void updateBigItem(BigItem item) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            bigItemDao.update(item);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    public void deleteBigItem(BigItem item) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            bigItemDao.delete(item);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    /**
     * 记一笔并同步创建关联大件（原支出与大件卡片原子写入，自动绑定 linkedTransactionId）
     */
    public void addTransactionWithAssetSyncAndBigItem(Transaction transaction, BigItem optionalBigItem) {
        if (optionalBigItem == null) {
            addTransactionWithAssetSync(transaction);
            return;
        }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            database.runInTransaction(() -> {
                if (transaction.assetId != 0) {
                    AssetAccount asset = assetDao.getAssetByIdSync(transaction.assetId);
                    if (asset != null) {
                        applyAssetBalance(asset, transaction);
                        assetDao.update(asset);
                    }
                }
                if (transaction.ledgerId <= 0L) {
                    transaction.ledgerId = LedgerManager.getDefaultLedgerIdSync(getApplication());
                }
                long newTxId = transactionDao.insertAndReturnId(transaction);
                optionalBigItem.linkedTransactionId = (int) newTxId;
                bigItemDao.insert(optionalBigItem);
            });
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate();
        });
    }

    // ================= 报销与退款抵扣相关 =================

    public LiveData<List<Transaction>> getPendingReimburseTransactionsLive() {
        return pendingReimburseTransactionsLive;
    }

    public LiveData<List<Transaction>> getReimburseHistoryTransactionsLive() {
        return reimburseHistoryTransactionsLive;
    }

    /**
     * 对支出账单发起报销或退款抵扣（支持部分抵扣与多次追加抵扣），同步增加入账资产余额（或减少信用卡负债）。
     */
    public void applyReimbursement(int txId, double deltaAmount, int targetAssetId, long reimburseTime, Consumer<Boolean> callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            final boolean[] ok = {false};
            database.runInTransaction(() -> {
                Transaction tx = transactionDao.getByIdSync(txId);
                if (tx == null || tx.type != 0 || !Double.isFinite(deltaAmount) || deltaAmount <= 0.004) {
                    return;
                }
                double remaining = tx.getRemainingReimbursableAmount();
                if (remaining <= 0.004) {
                    return;
                }
                double actualDelta = Math.min(deltaAmount, remaining);
                long now = reimburseTime > 0L ? reimburseTime : System.currentTimeMillis();
                // 兼容旧数据：首次产生分笔流水前，把已有的累计报销记为一笔历史流水
                if (reimbursementRecordDao.countByTxIdSync(tx.id) == 0 && tx.reimbursedAmount > 0.004) {
                    reimbursementRecordDao.insert(new ReimbursementRecord(
                            tx.id, tx.reimburseAssetId, tx.reimbursedAmount, tx.reimburseTime));
                }
                double newReimbursed = tx.reimbursedAmount + actualDelta;
                if (tx.amount - newReimbursed <= 0.005) {
                    newReimbursed = tx.amount;
                    tx.reimburseStatus = Transaction.REIMBURSE_DONE;
                } else if (tx.reimburseStatus == Transaction.REIMBURSE_DONE) {
                    tx.reimburseStatus = Transaction.REIMBURSE_PENDING;
                }
                tx.reimbursedAmount = newReimbursed;
                tx.reimburseTime = now;
                double appliedToAsset = 0.0;
                if (targetAssetId > 0) {
                    tx.reimburseAssetId = targetAssetId;
                    AssetAccount asset = assetDao.getAssetByIdSync(targetAssetId);
                    if (asset != null) {
                        if (asset.type == 0 || asset.type == 3) {
                            asset.amount += actualDelta;
                            appliedToAsset = actualDelta;
                        } else if (asset.type == 1 || asset.type == 2) {
                            double before = Math.max(0.0, asset.amount);
                            appliedToAsset = Math.min(actualDelta, before);
                            asset.amount = before - appliedToAsset;
                        }
                        if (Double.isFinite(asset.amount)) {
                            assetDao.update(asset);
                        }
                    }
                } else {
                    tx.reimburseAssetId = 0;
                }
                reimbursementRecordDao.insert(new ReimbursementRecord(
                        tx.id, targetAssetId, targetAssetId > 0 ? appliedToAsset : actualDelta, now));
                transactionDao.update(tx);
                ok[0] = true;
            });
            if (ok[0]) {
                com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
                notifyWidgetUpdate();
            }
            if (callback != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.accept(ok[0]));
            }
        });
    }

    /**
     * 撤销某笔支出的全部报销/退款抵扣，同步回滚入账资产余额。
     */
    public void revokeReimbursement(int txId, boolean revertToPending, Consumer<Boolean> callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            final boolean[] ok = {false};
            database.runInTransaction(() -> {
                Transaction tx = transactionDao.getByIdSync(txId);
                if (tx == null || tx.type != 0) {
                    return;
                }
                rollbackAllReimbursements(tx);
                tx.reimbursedAmount = 0.0;
                tx.reimburseTime = 0L;
                tx.reimburseAssetId = 0;
                tx.reimburseStatus = revertToPending ? Transaction.REIMBURSE_PENDING : Transaction.REIMBURSE_NONE;
                transactionDao.update(tx);
                ok[0] = true;
            });
            if (ok[0]) {
                com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
                notifyWidgetUpdate();
            }
            if (callback != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.accept(ok[0]));
            }
        });
    }

    public void updateGoal(Goal goal) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            goalDao.update(goal);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }
    /**
     * 处理自动续费扣款逻辑
     */
    public void processAutoRenewal(RenewalItem renewal, int assetId) {
        if (renewal == null || !Double.isFinite(renewal.amount) || renewal.amount <= 0.0) return;
        AppDatabase.databaseWriteExecutor.execute(() -> {
            final boolean[] done = {false};
            database.runInTransaction(() -> {
                AssetAccount asset = assetDao.getAssetByIdSync(assetId);
                boolean canProcess = false;
                if (asset != null) {
                    if (asset.type == 0 && asset.amount >= renewal.amount) {
                        asset.amount -= renewal.amount;
                        canProcess = true;
                    } else if (asset.type == 1 || asset.type == 2) {
                        asset.amount += renewal.amount;
                        canProcess = true;
                    }
                }
                if (!canProcess || !Double.isFinite(asset.amount)) return;
                assetDao.update(asset);
                Transaction transaction = new Transaction();
                transaction.amount = renewal.amount;
                transaction.type = 0;
                transaction.category = "自动续费";
                transaction.note = "项目: " + renewal.object;
                transaction.date = System.currentTimeMillis();
                transaction.assetId = assetId;
                transaction.currencySymbol = asset.currencySymbol != null && !asset.currencySymbol.isEmpty()
                        ? asset.currencySymbol : "¥";
                if (transaction.ledgerId <= 0L) {
                    transaction.ledgerId = LedgerManager.getDefaultLedgerIdSync(getApplication());
                }
                com.example.budgetapp.util.TagManager.autoPopulateTagsIfNeeded(getApplication(), transaction);
                transactionDao.insert(transaction);
                done[0] = true;
            });
            if (done[0]) {
                com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
                notifyWidgetUpdate();
            }
        });
    }

    // ================= 业务逻辑：撤回与自动续费 =================
    // (在 ViewModel 中新增转移方法)

    /**
     * 资产转移：处理余额增减（包含优惠逻辑和货币转换），并生成一条转账记录
     */
    public void transferAsset(AssetAccount fromAccount, AssetAccount toAccount, double amount, double discount, String note) {
        transferAsset(fromAccount, toAccount, amount, discount, note, null);
    }

    public void transferAsset(AssetAccount fromAccount, AssetAccount toAccount, double amount, double discount, String note, Consumer<Boolean> callback) {
        double preDeduct = amount - discount;
        if (fromAccount == null || toAccount == null || fromAccount.id == toAccount.id
                || !Double.isFinite(amount) || !Double.isFinite(discount)
                || !Double.isFinite(preDeduct) || amount <= 0.0 || preDeduct <= 0.0) {
            if (callback != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.accept(false));
            }
            return;
        }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            final boolean[] transferred = {false};
            database.runInTransaction(() -> {
                AssetAccount freshFrom = assetDao.getAssetByIdSync(fromAccount.id);
                AssetAccount freshTo = assetDao.getAssetByIdSync(toAccount.id);
                if (freshFrom == null || freshTo == null) return;
                // 实际扣款金额 = 设定转账金额 - 优惠金额 (手续费以负 discount 传入)
                double actualDeduct = amount - discount;
                if (!Double.isFinite(actualDeduct) || actualDeduct <= 0.0) return;
                String safeNote = note != null ? note : "";
                String fromCurrencySymbol = (freshFrom.currencySymbol != null && !freshFrom.currencySymbol.isEmpty())
                        ? freshFrom.currencySymbol : "¥";
                String toCurrencySymbol = (freshTo.currencySymbol != null && !freshTo.currencySymbol.isEmpty())
                        ? freshTo.currencySymbol : "¥";

                // 货币转换逻辑
                SharedPreferences prefs = getApplication().getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE);
                boolean isCurrencyEnabled = prefs.getBoolean("enable_currency", false);
                boolean singleCurrencyMode = prefs.getBoolean("single_currency_mode", false);

                if (isCurrencyEnabled && singleCurrencyMode) {
                    String fromCurrencyCode = getCurrencyCode(fromCurrencySymbol);
                    String toCurrencyCode = getCurrencyCode(toCurrencySymbol);

                    if (!fromCurrencyCode.equals(toCurrencyCode)) {
                        com.example.budgetapp.util.ExchangeRateManager rateManager =
                            new com.example.budgetapp.util.ExchangeRateManager(getApplication());
                        double convertedAmount = convertAmountSync(rateManager, amount, fromCurrencyCode, toCurrencyCode);
                        if (!Double.isFinite(convertedAmount) || convertedAmount <= 0.0) return;
                        if (freshFrom.type == 1) {
                            freshFrom.amount += actualDeduct;
                        } else {
                            freshFrom.amount -= actualDeduct;
                        }
                        if (freshTo.type == 1) {
                            freshTo.amount -= convertedAmount;
                        } else {
                            freshTo.amount += convertedAmount;
                        }
                        if (!Double.isFinite(freshFrom.amount) || !Double.isFinite(freshTo.amount)) return;
                        long now = System.currentTimeMillis();
                        freshFrom.updateTime = now;
                        freshTo.updateTime = now;
                        assetDao.update(freshFrom);
                        assetDao.update(freshTo);
                        Transaction transaction = new Transaction();
                        transaction.amount = actualDeduct;
                        transaction.type = 2;
                        transaction.category = "资产互转";
                        transaction.currencySymbol = fromCurrencySymbol;
                        String noteContent = freshFrom.name + "(" + fromCurrencySymbol + String.format("%.2f", amount) + ") -> "
                            + freshTo.name + "(" + toCurrencySymbol + String.format("%.2f", convertedAmount) + ")";
                        if (discount > 0) {
                            noteContent += " (优惠:" + discount + ")";
                        } else if (discount < 0) {
                            noteContent += " (手续费:" + (-discount) + ")";
                        }
                        transaction.note = noteContent + (safeNote.isEmpty() ? "" : " | 备注: " + safeNote);
                        transaction.date = now;
                        transaction.assetId = freshFrom.id;
                        if (transaction.ledgerId <= 0L) {
                            transaction.ledgerId = LedgerManager.getDefaultLedgerIdSync(getApplication());
                        }
                        com.example.budgetapp.util.TagManager.autoPopulateTagsIfNeeded(getApplication(), transaction);
                        transactionDao.insert(transaction);
                        transferred[0] = true;
                        return;
                    }
                }

                if (freshFrom.type == 1) {
                    freshFrom.amount += actualDeduct;
                } else {
                    freshFrom.amount -= actualDeduct;
                }
                if (freshTo.type == 1) {
                    freshTo.amount -= amount;
                } else {
                    freshTo.amount += amount;
                }
                if (!Double.isFinite(freshFrom.amount) || !Double.isFinite(freshTo.amount)) return;
                long now = System.currentTimeMillis();
                freshFrom.updateTime = now;
                freshTo.updateTime = now;
                assetDao.update(freshFrom);
                assetDao.update(freshTo);

                Transaction transaction = new Transaction();
                transaction.amount = actualDeduct;
                transaction.type = 2;
                transaction.category = "资产互转";
                transaction.currencySymbol = fromCurrencySymbol;
                String noteContent = freshFrom.name + " -> " + freshTo.name;
                if (discount > 0) {
                    noteContent += " (账单:" + amount + " 优惠:" + discount + ")";
                } else if (discount < 0) {
                    noteContent += " (账单:" + amount + " 手续费:" + (-discount) + ")";
                }
                transaction.note = noteContent + (safeNote.isEmpty() ? "" : " | 备注: " + safeNote);
                transaction.date = now;
                transaction.assetId = freshFrom.id;
                if (transaction.ledgerId <= 0L) {
                    transaction.ledgerId = LedgerManager.getDefaultLedgerIdSync(getApplication());
                }
                com.example.budgetapp.util.TagManager.autoPopulateTagsIfNeeded(getApplication(), transaction);
                transactionDao.insert(transaction);
                transferred[0] = true;
            });
            if (transferred[0]) {
                com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
                notifyWidgetUpdate();
            }
            if (callback != null) {
                final boolean result = transferred[0];
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> callback.accept(result));
            }
        });
    }
    
    /**
     * 同步获取汇率并转换金额（从缓存）
     */
    private double convertAmountSync(com.example.budgetapp.util.ExchangeRateManager rateManager, 
                                     double amount, String fromCurrency, String toCurrency) {
        if (fromCurrency.equals(toCurrency)) {
            return amount;
        }
        
        // 尝试从缓存获取汇率
        SharedPreferences ratePrefs = getApplication().getSharedPreferences("exchange_rate_prefs", android.content.Context.MODE_PRIVATE);
        try {
            String ratesJson = ratePrefs.getString("rates_json", "{}");
            String baseCurrency = ratePrefs.getString("base_currency", "");
            
            org.json.JSONObject rates = new org.json.JSONObject(ratesJson);
            
            // 如果基础货币是转出货币，直接获取转入货币汇率
            if (baseCurrency.equals(fromCurrency) && rates.has(toCurrency)) {
                double rate = rates.getDouble(toCurrency);
                return (Double.isFinite(rate) && rate > 0.0) ? amount * rate : Double.NaN;
            }
            // 如果基础货币是转入货币，需要取倒数
            else if (baseCurrency.equals(toCurrency) && rates.has(fromCurrency)) {
                double rate = rates.getDouble(fromCurrency);
                return (Double.isFinite(rate) && rate > 0.0) ? amount / rate : Double.NaN;
            }
            // 如果基础货币都不是，需要交叉计算
            else if (rates.has(fromCurrency) && rates.has(toCurrency)) {
                double fromRate = rates.getDouble(fromCurrency);
                double toRate = rates.getDouble(toCurrency);
                if (!Double.isFinite(fromRate) || fromRate <= 0.0 || !Double.isFinite(toRate) || toRate <= 0.0) {
                    return Double.NaN;
                }
                return amount * (toRate / fromRate);
            }
        } catch (Exception e) {
            android.util.Log.e("FinanceViewModel", "Error converting currency", e);
        }
        
        // 无法转换或汇率非法时返回 NaN，调用方会中止转账而不是静默 1:1
        return Double.NaN;
    }
    
    /**
     * 将货币符号转换为货币代码（统一复用 CurrencyUtils 映射）
     */
    private String getCurrencyCode(String symbol) {
        if ("¢".equals(symbol)) return "JPY";
        return com.example.budgetapp.util.CurrencyUtils.symbolToCode(symbol);
    }
// ================= 新增：动态按需加载 API =================

    /**
     * Fragment 调用此方法设置当前要查看的时间范围
     */
    public void setDateRange(long startMillis, long endMillis) {
        currentRangeFilter.setValue(new long[]{startMillis, endMillis});
    }

    /**
     * Fragment 观察此 LiveData 获取按需加载的账单数据
     */
    public LiveData<List<Transaction>> getRangeTransactions() {
        return rangeTransactions;
    }

    public LiveData<List<Transaction>> observeTransactionsInRange(long startMillis, long endMillis) {
        return Transformations.switchMap(effectiveLedgerId, ledgerId ->
                transactionDao.getTransactionsByRangeAndLedgerLive(
                        startMillis, endMillis, ledgerId != null ? ledgerId : LedgerManager.TOTAL_LEDGER_ID
                )
        );
    }

    /**
     * 直接获取指定时间段的总收支（用于顶部面板统计）
     */
    public LiveData<Double> getTotalAmountByType(long start, long end, int type) {
        return Transformations.switchMap(effectiveLedgerId, ledgerId ->
                transactionDao.getTotalAmountByTypeAndLedgerLive(
                        start, end, type, ledgerId != null ? ledgerId : LedgerManager.TOTAL_LEDGER_ID
                )
        );
    }

    /**
     * 获取指定时间段的加班总金额
     */
    public LiveData<Double> getOvertimeTotalAmount(long start, long end) {
        return Transformations.switchMap(effectiveLedgerId, ledgerId ->
                transactionDao.getOvertimeTotalAmountAndLedgerLive(
                        start, end, ledgerId != null ? ledgerId : LedgerManager.TOTAL_LEDGER_ID
                )
        );
    }

    /**
     * 供 DetailsFragment 使用：直接从数据库进行多条件混合查询
     */
    // 修改方法签名，增加 Float minAmount, Float maxAmount 参数
    public LiveData<List<Transaction>> getFilteredTransactions(long start, long end, Integer type, Float minAmount, Float maxAmount, String keyword, String assetName) {
        return Transformations.switchMap(effectiveLedgerId, ledgerId ->
                transactionDao.getFilteredTransactionsByLedger(
                        start, end, type, minAmount, maxAmount, keyword, assetName,
                        ledgerId != null ? ledgerId : LedgerManager.TOTAL_LEDGER_ID
                )
        );
    }

    // ================= 多账本管理 API =================

    public LiveData<List<LedgerEntity>> getAllLedgers() {
        return allLedgers;
    }

    public LiveData<List<LedgerDao.LedgerSummary>> getLedgerSummaries() {
        return ledgerSummaries;
    }

    public LiveData<List<AaLedgerDao.AaLedgerSummary>> getAaLedgerSummaries() {
        return aaLedgerSummaries;
    }

    public LiveData<LedgerEntity> getLedgerByIdLive(long ledgerId) {
        return ledgerDao.getLedgerByIdLive(ledgerId);
    }

    public LiveData<List<LedgerMemberEntity>> getAaActiveMembers(long ledgerId) {
        return aaLedgerDao.getActiveMembersLive(ledgerId);
    }

    public LiveData<List<LedgerMemberEntity>> getAaAllMembers(long ledgerId) {
        return aaLedgerDao.getAllMembersLive(ledgerId);
    }

    public LiveData<List<SplitExpenseEntity>> getAaActiveExpenses(long ledgerId) {
        return aaLedgerDao.getActiveExpensesLive(ledgerId);
    }

    public LiveData<List<String>> getAaPendingExpenseIds(long ledgerId) {
        return aaLedgerDao.getPendingExpenseIdsLive(ledgerId);
    }

    public LiveData<Long> getEffectiveLedgerId() {
        return effectiveLedgerId;
    }

    public LiveData<Long> getActiveLedgerId() {
        return LedgerManager.getActiveLedgerIdLive(getApplication());
    }

    public LiveData<Boolean> getMultiLedgerEnabled() {
        return LedgerManager.getMultiLedgerEnabledLive(getApplication());
    }

    public void selectLedger(long ledgerId) {
        LedgerManager.setActiveLedgerId(getApplication(), ledgerId);
    }

    public void createLedger(String name, String description, String type, boolean includeInTotal, Consumer<Long> onCreated) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            String cleanName = name != null ? name.trim() : "";
            String cleanDesc = description != null ? description.trim() : "";
            String cleanType = LedgerEntity.TYPE_AA.equals(type) ? LedgerEntity.TYPE_AA : LedgerEntity.TYPE_NORMAL;
            boolean effectiveInclude = LedgerEntity.TYPE_AA.equals(cleanType) ? false : includeInTotal;
            LedgerEntity entity = new LedgerEntity(cleanName, cleanDesc, cleanType, effectiveInclude);
            entity.sortOrder = ledgerDao.countAllLedgersSync();
            long newId = ledgerDao.insert(entity);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            if (onCreated != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> onCreated.accept(newId));
            }
        });
    }

    public void updateLedger(LedgerEntity ledger) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (ledger == null) return;
            if (ledger.isAaMode()) {
                ledger.includeInTotal = false;
                ledger.isDefault = false;
            }
            ledgerDao.update(ledger);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    public void setDefaultLedger(long ledgerId) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            database.runInTransaction(() -> {
                LedgerEntity target = ledgerDao.getLedgerByIdSync(ledgerId);
                if (target == null || target.isAaMode()) return;
                ledgerDao.clearDefaultFlag();
                ledgerDao.setDefaultById(ledgerId);
            });
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    /**
     * 删除账本（严格执行保护规则）：
     * - 至少保留 1 个普通账本
     * - 若删除当前默认账本，自动将剩余列表中首个普通账本设为新默认
     * - 若 migrateToDefault == true，将该账本下所有账单迁移至目标默认账本；否则级联删除账单
     * - 若删除的是当前正在浏览的账本，自动切回默认账本
     */
    public void deleteLedger(long ledgerId, boolean migrateToDefault, Consumer<String> onResult) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            final String[] errorMsg = {null};
            final long[] fallbackDefaultId = {LedgerManager.DEFAULT_LEDGER_ID};
            database.runInTransaction(() -> {
                LedgerEntity target = ledgerDao.getLedgerByIdSync(ledgerId);
                if (target == null) {
                    errorMsg[0] = "账本不存在";
                    return;
                }
                if (target.isNormalMode() && ledgerDao.countNormalLedgersSync() <= 1) {
                    errorMsg[0] = "至少保留一个普通账本";
                    return;
                }

                // 确定删除后的默认账本
                long targetDefaultId = LedgerManager.DEFAULT_LEDGER_ID;
                List<LedgerEntity> all = ledgerDao.getAllLedgersSync();
                if (target.isDefault) {
                    LedgerEntity nextDefault = null;
                    for (LedgerEntity l : all) {
                        if (l.id != ledgerId && l.isNormalMode()) {
                            nextDefault = l;
                            break;
                        }
                    }
                    if (nextDefault == null) {
                        errorMsg[0] = "至少保留一个普通账本";
                        return;
                    }
                    ledgerDao.clearDefaultFlag();
                    ledgerDao.setDefaultById(nextDefault.id);
                    targetDefaultId = nextDefault.id;
                } else {
                    LedgerEntity curDef = ledgerDao.getDefaultLedgerSync();
                    if (curDef != null && curDef.id != ledgerId) {
                        targetDefaultId = curDef.id;
                    } else {
                        for (LedgerEntity l : all) {
                            if (l.id != ledgerId && l.isNormalMode()) {
                                ledgerDao.clearDefaultFlag();
                                ledgerDao.setDefaultById(l.id);
                                targetDefaultId = l.id;
                                break;
                            }
                        }
                    }
                }
                fallbackDefaultId[0] = targetDefaultId;

                if (migrateToDefault) {
                    ledgerDao.migrateTransactions(ledgerId, targetDefaultId);
                } else {
                    ledgerDao.deleteTransactionsByLedger(ledgerId);
                }
                if (target.isAaMode()) {
                    aaLedgerDao.deleteMembersByLedger(ledgerId);
                    aaLedgerDao.deleteExpensesByLedger(ledgerId);
                    aaLedgerDao.deletePendingOpsByLedger(ledgerId);
                }
                ledgerDao.deleteById(ledgerId);
            });

            if (errorMsg[0] == null) {
                long activeId = LedgerManager.getActiveLedgerId(getApplication());
                if (activeId == ledgerId) {
                    LedgerManager.setActiveLedgerId(getApplication(), fallbackDefaultId[0]);
                }
                com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
                notifyWidgetUpdate();
            }
            if (onResult != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> onResult.accept(errorMsg[0]));
            }
        });
    }

    // ================= AA 账本专属操作 API =================

    /**
     * 创建 AA 账本并原子写入房主成员与 myMemberId 绑定
     */
    public void createAaLedger(String name, String description, String ownerNickname, Consumer<Long> onCreated) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            final long[] createdId = {0L};
            database.runInTransaction(() -> {
                String cleanName = name != null ? name.trim() : "";
                String cleanDesc = description != null ? description.trim() : "";
                String cleanNick = ownerNickname != null ? ownerNickname.trim() : "";
                if (cleanName.isEmpty() || cleanNick.isEmpty()) {
                    return;
                }
                LedgerEntity entity = new LedgerEntity(cleanName, cleanDesc, LedgerEntity.TYPE_AA, false);
                entity.sortOrder = ledgerDao.countAllLedgersSync();
                long newId = ledgerDao.insert(entity);
                createdId[0] = newId;

                LedgerMemberEntity owner = new LedgerMemberEntity(newId, cleanNick);
                aaLedgerDao.upsertMember(owner);
                ledgerDao.updateMyMemberId(newId, owner.memberId);
            });
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            if (onCreated != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> onCreated.accept(createdId[0]));
            }
        });
    }

    public void setLedgerArchived(long ledgerId, boolean archived) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            ledgerDao.updateArchived(ledgerId, archived);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    public void setAaMyMemberId(long ledgerId, String memberId) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            ledgerDao.updateMyMemberId(ledgerId, memberId);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    /**
     * 安全兜底：仅当本地未同步的旧 AA 账本在数据库事务内确认完全没有成员记录时，才补建一个默认房主“我”（不主动推送至云端）。
     */
    public void ensureDefaultAaOwnerIfEmpty(long ledgerId) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            database.runInTransaction(() -> {
                LedgerEntity ledger = ledgerDao.getLedgerByIdSync(ledgerId);
                if (ledger == null || !ledger.isAaMode()) return;
                if (ledger.roomId != null && !ledger.roomId.trim().isEmpty()) return;
                List<LedgerMemberEntity> all = aaLedgerDao.getAllMembersSync(ledgerId);
                if (all != null) {
                    for (LedgerMemberEntity m : all) {
                        if (m != null && !m.isDeleted) return;
                    }
                }
                LedgerMemberEntity owner = new LedgerMemberEntity(ledgerId, "我");
                aaLedgerDao.upsertMember(owner);
                ledgerDao.updateMyMemberId(ledgerId, owner.memberId);
            });
        });
    }

    public void addAaMember(long ledgerId, String nickname, Consumer<String> onCreated) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            String clean = nickname != null ? nickname.trim() : "";
            if (clean.isEmpty()) return;
            LedgerMemberEntity member = new LedgerMemberEntity(ledgerId, clean);
            aaLedgerDao.upsertMember(member);
            LedgerEntity ledger = ledgerDao.getLedgerByIdSync(ledgerId);
            if (ledger != null && (ledger.myMemberId == null || ledger.myMemberId.trim().isEmpty())) {
                ledgerDao.updateMyMemberId(ledgerId, member.memberId);
            }
            com.example.budgetapp.aa.AaSyncEngine.enqueueMemberChangeAndPush(getApplication(), ledgerId, member);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            if (onCreated != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> onCreated.accept(member.memberId));
            }
        });
    }

    public void renameAaMember(String memberId, String newNickname) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (memberId == null || newNickname == null || newNickname.trim().isEmpty()) return;
            LedgerMemberEntity m = aaLedgerDao.getMemberByIdSync(memberId);
            if (m == null) return;
            m.nickname = newNickname.trim();
            m.updatedAt = System.currentTimeMillis();
            aaLedgerDao.updateMember(m);
            com.example.budgetapp.aa.AaSyncEngine.enqueueMemberChangeAndPush(getApplication(), m.ledgerId, m);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    public void softDeleteAaMember(String memberId) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (memberId == null || memberId.trim().isEmpty()) return;
            long now = System.currentTimeMillis();
            aaLedgerDao.softDeleteMember(memberId, now);
            LedgerMemberEntity m = aaLedgerDao.getMemberByIdSync(memberId);
            if (m != null) {
                com.example.budgetapp.aa.AaSyncEngine.enqueueMemberChangeAndPush(getApplication(), m.ledgerId, m);
            }
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    public void upsertAaExpense(SplitExpenseEntity expense) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (expense == null) return;
            expense.updatedAt = System.currentTimeMillis();
            aaLedgerDao.upsertExpense(expense);
            com.example.budgetapp.aa.AaSyncEngine.enqueueExpenseChangeAndPush(getApplication(), expense.ledgerId, expense);
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    public void softDeleteAaExpense(String expenseId) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (expenseId == null || expenseId.trim().isEmpty()) return;
            long now = System.currentTimeMillis();
            aaLedgerDao.softDeleteExpense(expenseId, now);
            SplitExpenseEntity exp = aaLedgerDao.getExpenseByIdSync(expenseId);
            if (exp != null) {
                com.example.budgetapp.aa.AaSyncEngine.enqueueExpenseChangeAndPush(getApplication(), exp.ledgerId, exp);
            }
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
        });
    }

    /**
     * AA 结算并转入个人账本：将当前用户在该行程中的实际个人净支出汇总生成一笔普通支出账单，
     * 写入指定普通账本（默认写入默认账本），并在转入时统一关联默认资产并同步计算资产余额。
     */
    public void transferAaSettlementToPersonalLedger(
            long targetNormalLedgerId,
            double amountYuan,
            String category,
            String note,
            String remark,
            Runnable onDone
    ) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            if (amountYuan <= 0.0) return;
            long resolvedLedgerId = targetNormalLedgerId;
            LedgerEntity target = ledgerDao.getLedgerByIdSync(resolvedLedgerId);
            if (target == null || target.isAaMode()) {
                resolvedLedgerId = LedgerManager.getDefaultLedgerIdSync(getApplication());
            }
            SharedPreferences prefs = getApplication().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
            String currencySymbol = prefs.getString("default_currency_symbol", "¥");

            com.example.budgetapp.util.AssistantConfig assistantConfig =
                    new com.example.budgetapp.util.AssistantConfig(getApplication());
            int resolvedAssetId = 0;
            if (assistantConfig.isAssetsEnabled() && assistantConfig.getDefaultAssetId() > 0) {
                AssetAccount defaultAcc = assetDao.getAssetByIdSync(assistantConfig.getDefaultAssetId());
                if (defaultAcc != null) {
                    resolvedAssetId = defaultAcc.id;
                }
            }

            final long finalLedgerId = resolvedLedgerId;
            final int finalAssetId = resolvedAssetId;
            final String finalCurrency = currencySymbol != null ? currencySymbol : "¥";

            database.runInTransaction(() -> {
                Transaction tx = new Transaction();
                tx.date = System.currentTimeMillis();
                tx.type = 0; // 支出
                tx.category = (category != null && !category.trim().isEmpty()) ? category.trim() : "其他";
                tx.subCategory = "";
                tx.amount = amountYuan;
                tx.note = note != null ? note : "";
                tx.remark = remark != null ? remark : "";
                tx.assetId = finalAssetId;
                tx.currencySymbol = finalCurrency;
                tx.isSettled = true;
                tx.ledgerId = finalLedgerId;

                transactionDao.insert(tx);

                if (finalAssetId > 0) {
                    AssetAccount asset = assetDao.getAssetByIdSync(finalAssetId);
                    if (asset != null) {
                        applyAssetBalance(asset, tx);
                        asset.updateTime = System.currentTimeMillis();
                        assetDao.update(asset);
                    }
                }
            });
            com.example.budgetapp.BackupManager.triggerAutoUploadIfEnabled(getApplication());
            notifyWidgetUpdate();
            if (onDone != null) {
                onDone.run();
            }
        });
    }

    // ================= 通知桌面小组件刷新 =================
    private void notifyWidgetUpdate() {
        com.example.budgetapp.widget.WidgetUtils.updateAllWidgets(getApplication());
    }

}
