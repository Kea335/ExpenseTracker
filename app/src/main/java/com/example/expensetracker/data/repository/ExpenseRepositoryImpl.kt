package com.example.expensetracker.data.repository

import com.example.expensetracker.data.local.dao.ExpenseDao
import com.example.expensetracker.data.local.dao.ExpenseWithCategory
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.ExpenseEntity
import com.example.expensetracker.data.local.entity.TreasuryEntity
import com.example.expensetracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow

class ExpenseRepositoryImpl(
    private val dao: ExpenseDao
) : ExpenseRepository {

    override fun getAllExpenses(): Flow<List<ExpenseWithCategory>> {
        return dao.getAllExpenses()
    }

    override fun getExpensesBetweenDates(startTime: Long, endTime: Long): Flow<List<ExpenseWithCategory>> {
        return dao.getExpensesBetweenDates(startTime, endTime)
    }

    override suspend fun insertExpense(expense: ExpenseEntity) {
        dao.insertExpense(expense)
    }

    override suspend fun updateExpense(expense: ExpenseEntity) {
        dao.updateExpense(expense)
    }

    override suspend fun deleteExpense(expense: ExpenseEntity) {
        dao.deleteExpense(expense)
    }

    override suspend fun insertCategory(category: CategoryEntity) {
        dao.insertCategory(category)
    }

    override suspend fun deleteCategory(category: CategoryEntity) {
        dao.deleteCategory(category)
    }

    override suspend fun deleteExpensesByCategory(categoryId: Int) {
        dao.deleteExpensesByCategory(categoryId)
    }

    override fun getAllCategories(): Flow<List<CategoryEntity>> {
        return dao.getAllCategories()
    }

    override fun getTreasury(): Flow<TreasuryEntity?> {
        return dao.getTreasury()
    }

    override suspend fun updateTreasury(treasury: TreasuryEntity) {
        dao.updateTreasury(treasury)
    }
}
