package com.example.expensetracker.di

import com.example.expensetracker.data.local.dao.FinanceDao
import com.example.expensetracker.data.repository.FinanceRepositoryImpl
import com.example.expensetracker.domain.repository.FinanceRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideFinanceRepository(dao: FinanceDao): FinanceRepository = FinanceRepositoryImpl(dao)
}
