package com.example.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.TransactionEntity
import com.example.expensetracker.data.local.entity.TransactionWithCategory
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FinanceDao {

    // Transactions

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    abstract fun observeTransactions(): Flow<List<TransactionWithCategory>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    abstract suspend fun getTransaction(id: Int): TransactionWithCategory?

    @Query("SELECT * FROM transactions ORDER BY id")
    abstract suspend fun getAllTransactions(): List<TransactionEntity>

    @Insert
    abstract suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTransaction(transaction: TransactionEntity)

    @Insert
    abstract suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Update
    abstract suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    abstract suspend fun deleteTransaction(id: Int)

    @Query("DELETE FROM transactions")
    abstract suspend fun clearTransactions()

    // Categories

    @Query("SELECT * FROM categories ORDER BY isSystem ASC, id ASC")
    abstract fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY isSystem ASC, id ASC")
    abstract suspend fun getCategories(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE isSystem = 1 ORDER BY id LIMIT 1")
    abstract suspend fun getSystemCategory(): CategoryEntity?

    @Insert
    abstract suspend fun insertCategory(category: CategoryEntity): Long

    @Insert
    abstract suspend fun insertCategories(categories: List<CategoryEntity>)

    @Update
    abstract suspend fun updateCategory(category: CategoryEntity)

    @Query("UPDATE transactions SET categoryId = :toId WHERE categoryId = :fromId")
    abstract suspend fun reassignCategory(fromId: Int, toId: Int)

    @Query("DELETE FROM categories WHERE id = :id")
    abstract suspend fun deleteCategoryRow(id: Int)

    @Query("DELETE FROM categories")
    abstract suspend fun clearCategories()

    /** Moves the category's transactions to [fallbackId] first, so nothing is lost. */
    @Transaction
    open suspend fun deleteCategoryKeepingTransactions(id: Int, fallbackId: Int) {
        reassignCategory(id, fallbackId)
        deleteCategoryRow(id)
    }

    /** Replaces everything in one database transaction (restore from backup). */
    @Transaction
    open suspend fun replaceAll(categories: List<CategoryEntity>, transactions: List<TransactionEntity>) {
        clearTransactions()
        clearCategories()
        insertCategories(categories)
        insertTransactions(transactions)
    }
}
