package com.example.budgetapp.ui.components

import com.example.budgetapp.database.Transaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionStatsFlagTest {

    @Test
    fun excludeFromStats_keepsRecordButRemovesItFromCountableTotals() {
        val expense = Transaction(1_000L, 0, "餐饮", 10.0).apply {
            excludeFromStats = true
        }
        assertTrue(expense.isExpenseRecord())
        assertFalse(expense.isCountableExpense())
        assertFalse(expense.isCountableIncome())

        expense.excludeFromStats = false
        assertTrue(expense.isCountableExpense())

        val income = Transaction(2_000L, 1, "工资", 100.0).apply {
            excludeFromStats = true
        }
        assertTrue(income.isIncomeRecord())
        assertFalse(income.isCountableIncome())
        assertFalse(income.isCountableExpense())

        income.excludeFromStats = false
        assertTrue(income.isCountableIncome())
    }
}
