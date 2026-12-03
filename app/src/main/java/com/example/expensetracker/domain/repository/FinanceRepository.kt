package com.example.expensetracker.domain.repository

import com.example.expensetracker.domain.model.BackupSnapshot
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionInput
import kotlinx.coroutines.flow.Flow

interface FinanceRepository {
    /** All transactions, newest first. */
    val transactions: Flow<List<Transaction>>
    val categories: Flow<List<Category>>

    suspend fun getTransaction(id: Int): Transaction?
    suspend fun saveTransaction(input: TransactionInput): Int
    suspend fun deleteTransaction(id: Int)
    /** Puts a deleted transaction back with its original id (undo). */
    suspend fun restoreTransaction(transaction: Transaction)

    suspend fun saveCategory(category: Category): Int
    /** Deletes a category and moves its transactions to the system "Digər" category. */
    suspend fun deleteCategory(id: Int)

    suspend fun exportSnapshot(): BackupSnapshot
    suspend fun importSnapshot(snapshot: BackupSnapshot)

    /** Deletes every transaction and puts the default categories back (budgets removed). */
    suspend fun resetAll()
}
