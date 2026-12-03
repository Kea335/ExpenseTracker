package com.example.expensetracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.expensetracker.data.local.dao.FinanceDao
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.TransactionEntity

@Database(
    entities = [TransactionEntity::class, CategoryEntity::class],
    version = 5,
    exportSchema = true
)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract val dao: FinanceDao

    companion object {
        const val DATABASE_NAME = "expenses_db"
    }
}
