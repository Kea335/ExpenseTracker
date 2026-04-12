package com.example.expensetracker.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.local.dao.ExpenseWithCategory
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.ExpenseEntity
import com.example.expensetracker.data.local.entity.TreasuryEntity
import com.example.expensetracker.domain.repository.ExpenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ExpenseRepository
) : ViewModel() {

    val expenses: StateFlow<List<ExpenseWithCategory>> = repository.getAllExpenses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalIncome: StateFlow<Double> = expenses.map { list ->
        list.filter { it.isIncome && (!it.isTreasuryRelated || it.categoryName == "Xəzinə") }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalExpense: StateFlow<Double> = expenses.map { list ->
        list.filter { !it.isIncome && (!it.isTreasuryRelated || it.categoryName == "Xəzinə") }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val balance: StateFlow<Double> = expenses.map { list ->
        val income = list.filter { it.isIncome && (!it.isTreasuryRelated || it.categoryName == "Xəzinə") }.sumOf { it.amount }
        val expense = list.filter { !it.isIncome && (!it.isTreasuryRelated || it.categoryName == "Xəzinə") }.sumOf { it.amount }
        income - expense
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val expenseByCategory: StateFlow<List<Triple<String, Double, Int>>> = expenses.map { list ->
        list.filter { !it.isIncome }
            .groupBy { Triple(it.categoryName, it.categoryColor, it.categoryId) }
            .map { (categoryInfo, expenses) -> 
                Triple(categoryInfo.first, expenses.sumOf { it.amount }, categoryInfo.second) 
            }
            .sortedByDescending { it.second }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val treasury: StateFlow<Double> = repository.getTreasury().map { it?.balance ?: 0.0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val categories: StateFlow<List<CategoryEntity>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addToTreasury(amount: Double) {
        viewModelScope.launch {
            val current = treasury.value
            repository.updateTreasury(TreasuryEntity(balance = current + amount))
            
            val cats = repository.getAllCategories().first()
            val xezineCat = cats.find { it.name == "Xəzinə" } ?: cats.first()
            
            repository.insertExpense(
                ExpenseEntity(
                    amount = amount,
                    categoryId = xezineCat.id,
                    timestamp = System.currentTimeMillis(),
                    note = "Xəzinəyə mədaxil",
                    isIncome = false,
                    isTreasuryRelated = true
                )
            )
        }
    }

    fun withdrawFromTreasury(amount: Double) {
        viewModelScope.launch {
            val current = treasury.value
            if (current >= amount) {
                repository.updateTreasury(TreasuryEntity(balance = current - amount))
                
                val cats = repository.getAllCategories().first()
                val xezineCat = cats.find { it.name == "Xəzinə" } ?: cats.first()
                
                repository.insertExpense(
                    ExpenseEntity(
                        amount = amount,
                        categoryId = xezineCat.id,
                        timestamp = System.currentTimeMillis(),
                        note = "Xəzinədən məxaric",
                        isIncome = true,
                        isTreasuryRelated = true
                    )
                )
            }
        }
    }

    fun transferTreasuryToIncome(amount: Double) {
        viewModelScope.launch {
            val currentTreasury = treasury.value
            if (currentTreasury >= amount) {
                // Decrease treasury
                repository.updateTreasury(TreasuryEntity(balance = currentTreasury - amount))
                
                // Add as income
                val categories = repository.getAllCategories().first()
                val xezineCat = categories.find { it.name == "Xəzinə" } ?: categories.first()
                
                repository.insertExpense(
                    ExpenseEntity(
                        amount = amount,
                        categoryId = xezineCat.id,
                        timestamp = System.currentTimeMillis(),
                        note = "Xəzinədən Gəlirə transfer",
                        isIncome = true,
                        isTreasuryRelated = true
                    )
                )
            }
        }
    }

    fun payFromTreasury(amount: Double, categoryId: Int, note: String) {
        viewModelScope.launch {
            val currentTreasury = treasury.value
            if (currentTreasury >= amount) {
                // Decrease treasury
                repository.updateTreasury(TreasuryEntity(balance = currentTreasury - amount))
                
                // Add as expense
                repository.insertExpense(
                    ExpenseEntity(
                        amount = amount,
                        categoryId = categoryId,
                        timestamp = System.currentTimeMillis(),
                        note = note,
                        isIncome = false,
                        isTreasuryRelated = true
                    )
                )
            }
        }
    }

    fun deleteExpense(expense: ExpenseWithCategory) {
        viewModelScope.launch {
            // If it's treasury related, we should reverse the treasury change
            if (expense.isTreasuryRelated) {
                val currentTreasury = treasury.value
                if (expense.categoryName == "Xəzinə") {
                    // It was a transfer to/from treasury
                    if (expense.isIncome) {
                        // Was "Withdraw" or "Transfer to Income" -> reverse by adding back to treasury
                        repository.updateTreasury(TreasuryEntity(balance = currentTreasury + expense.amount))
                    } else {
                        // Was "Add to Treasury" -> reverse by subtracting from treasury
                        repository.updateTreasury(TreasuryEntity(balance = (currentTreasury - expense.amount).coerceAtLeast(0.0)))
                    }
                } else {
                    // Was a "Pay from Treasury" -> reverse by adding back to treasury
                    repository.updateTreasury(TreasuryEntity(balance = currentTreasury + expense.amount))
                }
            }

            repository.deleteExpense(
                ExpenseEntity(
                    id = expense.id,
                    amount = expense.amount,
                    categoryId = expense.categoryId,
                    timestamp = expense.timestamp,
                    note = expense.note,
                    isIncome = expense.isIncome,
                    isTreasuryRelated = expense.isTreasuryRelated
                )
            )
        }
    }

    init {
        checkAndPopulateCategories()
    }

    private fun checkAndPopulateCategories() {
        viewModelScope.launch {
            val categories = repository.getAllCategories().first()
            if (categories.isEmpty()) {
                val initialCategories = listOf(
                    CategoryEntity(name = "Qida", colorArgb = 0xFFE57373.toInt(), iconId = 0),
                    CategoryEntity(name = "Nəqliyyat", colorArgb = 0xFF64B5F6.toInt(), iconId = 1),
                    CategoryEntity(name = "Əyləncə", colorArgb = 0xFFFFB74D.toInt(), iconId = 2),
                    CategoryEntity(name = "Kommunal", colorArgb = 0xFF81C784.toInt(), iconId = 3),
                    CategoryEntity(name = "Xəzinə", colorArgb = 0xFFFF2B6D.toInt(), iconId = 4),
                    CategoryEntity(name = "Digər", colorArgb = 0xFFBA68C8.toInt(), iconId = 5)
                )
                initialCategories.forEach { repository.insertCategory(it) }
            } else if (categories.none { it.name == "Xəzinə" }) {
                repository.insertCategory(CategoryEntity(name = "Xəzinə", colorArgb = 0xFFFF2B6D.toInt(), iconId = 4))
            }
        }
    }
}
