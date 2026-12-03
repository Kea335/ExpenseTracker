package com.example.expensetracker.di

import android.app.Application
import androidx.room.Room
import com.example.expensetracker.data.local.ExpenseDatabase
import com.example.expensetracker.data.local.SeedCallback
import com.example.expensetracker.data.local.dao.FinanceDao
import com.example.expensetracker.data.local.migration.Migrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideExpenseDatabase(app: Application): ExpenseDatabase {
        return Room.databaseBuilder(
            app,
            ExpenseDatabase::class.java,
            ExpenseDatabase.DATABASE_NAME
        )
            .addMigrations(Migrations.MIGRATION_4_5)
            // Only the pre-release schemas 1-3 (never shipped with real data) may be wiped.
            // Any future schema change needs a real Migration, otherwise Room refuses to open.
            .fallbackToDestructiveMigrationFrom(1, 2, 3)
            .addCallback(SeedCallback())
            .build()
    }

    @Provides
    @Singleton
    fun provideFinanceDao(db: ExpenseDatabase): FinanceDao = db.dao
}
