package com.example.expensetracker.domain.repository

import com.example.expensetracker.data.local.dao.ExpenseWithCategory
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.ExpenseEntity
import com.example.expensetracker.data.local.entity.TreasuryEntity
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun getAllExpenses(): Flow<List<ExpenseWithCategory>>
    fun getExpensesBetweenDates(startTime: Long, endTime: Long): Flow<List<ExpenseWithCategory>>
    suspend fun insertExpense(expense: ExpenseEntity)
    suspend fun updateExpense(expense: ExpenseEntity)
    suspend fun deleteExpense(expense: ExpenseEntity)
    suspend fun insertCategory(category: CategoryEntity)
    suspend fun deleteCategory(category: CategoryEntity)
    suspend fun deleteExpensesByCategory(categoryId: Int)
    fun getAllCategories(): Flow<List<CategoryEntity>>
    fun getTreasury(): Flow<TreasuryEntity?>
    suspend fun updateTreasury(treasury: TreasuryEntity)
}
