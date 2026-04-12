package com.example.expensetracker.presentation.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.local.dao.ExpenseWithCategory
import com.example.expensetracker.domain.repository.ExpenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.util.*
import javax.inject.Inject

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repository: ExpenseRepository
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(0) // 0: Week, 1: Month, 2: Year
    val selectedPeriod: StateFlow<Int> = _selectedPeriod.asStateFlow()

    private val _selectedType = MutableStateFlow(0) // 0: Expense, 1: Income, 2: Both
    val selectedType: StateFlow<Int> = _selectedType.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val filteredExpenses: StateFlow<List<ExpenseWithCategory>> = combine(_selectedPeriod, _selectedType) { period, type ->
        period to type
    }
        .flatMapLatest { (period, type) ->
            val (startTime, endTime) = getTimeRange(period)
            repository.getExpensesBetweenDates(startTime, endTime)
                .map { list ->
                    if (type == 2) list else list.filter { it.isIncome == (type == 1) }
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val totalIncome: StateFlow<Double> = _selectedPeriod
        .flatMapLatest { period ->
            val (startTime, endTime) = getTimeRange(period)
            repository.getExpensesBetweenDates(startTime, endTime)
                .map { list -> list.filter { it.isIncome && (!it.isTreasuryRelated || it.categoryName == "Xəzinə") }.sumOf { it.amount } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val totalExpense: StateFlow<Double> = _selectedPeriod
        .flatMapLatest { period ->
            val (startTime, endTime) = getTimeRange(period)
            repository.getExpensesBetweenDates(startTime, endTime)
                .map { list -> list.filter { !it.isIncome && (!it.isTreasuryRelated || it.categoryName == "Xəzinə") }.sumOf { it.amount } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun setPeriod(period: Int) {
        _selectedPeriod.value = period
    }

    fun setType(type: Int) {
        _selectedType.value = type
    }

    private fun getTimeRange(period: Int): Pair<Long, Long> {
        val calendar = Calendar.getInstance()
        val endTime = calendar.timeInMillis
        
        when (period) {
            0 -> { // Week
                calendar.set(Calendar.DAY_OF_WEEK, calendar.firstDayOfWeek)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            1 -> { // Month
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            2 -> { // Year
                calendar.set(Calendar.DAY_OF_YEAR, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
        }
        
        return Pair(calendar.timeInMillis, endTime)
    }
}
