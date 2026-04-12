package com.example.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.ExpenseEntity
import com.example.expensetracker.data.local.entity.TreasuryEntity
import kotlinx.coroutines.flow.Flow

data class ExpenseWithCategory(
    val id: Int,
    val amount: Double,
    val timestamp: Long,
    val note: String,
    val categoryId: Int,
    val categoryName: String,
    val categoryColor: Int,
    val categoryIcon: Int,
    val isIncome: Boolean,
    val isTreasuryRelated: Boolean = false
)

@Dao
interface ExpenseDao {

    @Query("""
        SELECT e.id, e.amount, e.timestamp, e.note, c.id as categoryId, c.name as categoryName, c.colorArgb as categoryColor, c.iconId as categoryIcon, e.isIncome, e.isTreasuryRelated
        FROM expenses e
        INNER JOIN categories c ON e.categoryId = c.id
        ORDER BY e.timestamp DESC
    """)
    fun getAllExpenses(): Flow<List<ExpenseWithCategory>>

    @Query("""
        SELECT e.id, e.amount, e.timestamp, e.note, c.id as categoryId, c.name as categoryName, c.colorArgb as categoryColor, c.iconId as categoryIcon, e.isIncome, e.isTreasuryRelated
        FROM expenses e
        INNER JOIN categories c ON e.categoryId = c.id
        WHERE e.timestamp >= :startTime AND e.timestamp <= :endTime
        ORDER BY e.timestamp DESC
    """)
    fun getExpensesBetweenDates(startTime: Long, endTime: Long): Flow<List<ExpenseWithCategory>>

    @Insert
    suspend fun insertExpense(expense: ExpenseEntity)

    @androidx.room.Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @androidx.room.Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE categoryId = :categoryId")
    suspend fun deleteExpensesByCategory(categoryId: Int)

    @androidx.room.Delete
    suspend fun deleteCategory(category: CategoryEntity)

    @Insert
    suspend fun insertCategory(category: CategoryEntity)

    @Query("SELECT * FROM categories")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    // Treasury
    @Query("SELECT * FROM treasury WHERE id = 1")
    fun getTreasury(): Flow<TreasuryEntity?>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun updateTreasury(treasury: TreasuryEntity)
}
