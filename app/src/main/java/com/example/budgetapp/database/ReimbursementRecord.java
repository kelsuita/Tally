package com.example.budgetapp.database;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 报销/退款抵扣流水：记录每笔支出按次入账到的资产账户与金额，
 * 避免多次部分报销到不同账户后撤销时错账。
 */
@Entity(tableName = "reimbursement_records", indices = {@Index(value = {"txId"})})
public class ReimbursementRecord {
    @PrimaryKey(autoGenerate = true)
    public int id;
    public int txId;
    public int assetId;
    public double amount;
    public long time;

    public ReimbursementRecord(int txId, int assetId, double amount, long time) {
        this.txId = txId;
        this.assetId = assetId;
        this.amount = amount;
        this.time = time;
    }
}
