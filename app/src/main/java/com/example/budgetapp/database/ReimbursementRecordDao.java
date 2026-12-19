package com.example.budgetapp.database;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ReimbursementRecordDao {
    @Insert
    long insert(ReimbursementRecord record);

    @Query("SELECT * FROM reimbursement_records WHERE txId = :txId ORDER BY time ASC, id ASC")
    List<ReimbursementRecord> getByTxIdSync(int txId);

    @Query("DELETE FROM reimbursement_records WHERE txId = :txId")
    void deleteByTxId(int txId);

    @Query("DELETE FROM reimbursement_records")
    void deleteAll();

    @Query("SELECT COUNT(*) FROM reimbursement_records WHERE txId = :txId")
    int countByTxIdSync(int txId);
}
