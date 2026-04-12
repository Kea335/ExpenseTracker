package com.example.expensetracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.ExpenseEntity
import com.example.expensetracker.data.local.entity.TreasuryEntity
import com.example.expensetracker.data.local.dao.ExpenseDao

@Database(entities = [ExpenseEntity::class, CategoryEntity::class, TreasuryEntity::class], version = 4, exportSchema = false)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract val dao: ExpenseDao
    
    companion object {
        const val DATABASE_NAME = "expenses_db"
    }
}
