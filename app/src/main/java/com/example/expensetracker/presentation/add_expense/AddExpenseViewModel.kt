package com.example.expensetracker.presentation.add_expense

import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.data.local.entity.ExpenseEntity
import com.example.expensetracker.domain.repository.ExpenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AddExpenseViewModel @Inject constructor(
    private val repository: ExpenseRepository
) : ViewModel() {

    val categories: StateFlow<List<CategoryEntity>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _amount = MutableStateFlow("")
    val amount = _amount.asStateFlow()

    private val _note = MutableStateFlow("")
    val note = _note.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Int?>(null)
    val selectedCategoryId = _selectedCategoryId.asStateFlow()

    private val _timestamp = MutableStateFlow(System.currentTimeMillis())
    val timestamp = _timestamp.asStateFlow()

    private val _isIncome = MutableStateFlow(false)
    val isIncome = _isIncome.asStateFlow()

    private var editingExpenseId: Int? = null

    fun setExpenseToEdit(expenseId: Int) {
        editingExpenseId = expenseId
        viewModelScope.launch {
            repository.getAllExpenses().collect { expenses ->
                expenses.find { it.id == expenseId }?.let { expense ->
                    _amount.value = expense.amount.toString()
                    _note.value = expense.note
                    _selectedCategoryId.value = expense.categoryId
                    _timestamp.value = expense.timestamp
                    _isIncome.value = expense.isIncome
                }
            }
        }
    }

    fun toggleIsIncome(isIncome: Boolean) {
        _isIncome.value = isIncome
    }

    fun updateAmount(newAmount: String) {
        _amount.value = newAmount
    }

    fun updateNote(newNote: String) {
        _note.value = newNote
    }

    fun updateTimestamp(newTimestamp: Long) {
        _timestamp.value = newTimestamp
    }

    fun selectCategory(categoryId: Int) {
        _selectedCategoryId.value = categoryId
    }

    fun addCategory(name: String, color: androidx.compose.ui.graphics.Color) {
        viewModelScope.launch {
            repository.insertCategory(
                CategoryEntity(
                    name = name,
                    colorArgb = color.toArgb(),
                    iconId = 0 // Default icon or handle icon selection
                )
            )
        }
    }

    fun deleteCategory(categoryId: Int) {
        viewModelScope.launch {
            categories.value.find { it.id == categoryId }?.let { category ->
                repository.deleteExpensesByCategory(categoryId)
                repository.deleteCategory(category)
                if (_selectedCategoryId.value == categoryId) {
                    _selectedCategoryId.value = null
                }
            }
        }
    }

    fun saveExpense(onSuccess: () -> Unit) {
        val amountValue = _amount.value.toDoubleOrNull()
        val categoryId = _selectedCategoryId.value
        
        if (amountValue != null && amountValue > 0 && categoryId != null) {
            viewModelScope.launch {
                val expense = ExpenseEntity(
                    id = editingExpenseId ?: 0,
                    amount = amountValue,
                    categoryId = categoryId,
                    timestamp = _timestamp.value,
                    note = _note.value,
                    isIncome = _isIncome.value
                )
                if (editingExpenseId != null) {
                    repository.updateExpense(expense)
                } else {
                    repository.insertExpense(expense)
                }
                onSuccess()
            }
        }
    }

    fun deleteExpense(onSuccess: () -> Unit) {
        editingExpenseId?.let { id ->
            viewModelScope.launch {
                val amountValue = _amount.value.toDoubleOrNull() ?: 0.0
                val categoryId = _selectedCategoryId.value ?: 0
                repository.deleteExpense(
                    ExpenseEntity(
                        id = id,
                        amount = amountValue,
                        categoryId = categoryId,
                        timestamp = _timestamp.value,
                        note = _note.value,
                        isIncome = _isIncome.value
                    )
                )
                onSuccess()
            }
        }
    }
}
