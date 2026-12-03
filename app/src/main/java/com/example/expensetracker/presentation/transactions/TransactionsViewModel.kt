package com.example.expensetracker.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.domain.analytics.FinanceMath
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.domain.repository.FinanceRepository
import com.example.expensetracker.presentation.components.title
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

enum class TypeFilter(val title: String) {
    ALL("Hamısı"),
    EXPENSE("Xərclər"),
    INCOME("Gəlirlər"),
    TRANSFER("Köçürmələr")
}

data class DayGroup(val date: LocalDate, val header: String, val items: List<Transaction>, val net: Long)

data class TransactionsState(
    val loaded: Boolean = false,
    val hasAny: Boolean = false,
    val categories: List<Category> = emptyList(),
    val groups: List<DayGroup> = emptyList(),
    val count: Int = 0,
    val income: Long = 0,
    val expense: Long = 0
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val repository: FinanceRepository
) : ViewModel() {

    private val az = Locale.forLanguageTag("az")

    // The text field reads this directly so typing never lags behind the filtering work.
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _typeFilter = MutableStateFlow(TypeFilter.ALL)
    val typeFilter: StateFlow<TypeFilter> = _typeFilter.asStateFlow()

    private val _categoryFilter = MutableStateFlow<Int?>(null)
    val categoryFilter: StateFlow<Int?> = _categoryFilter.asStateFlow()

    val state: StateFlow<TransactionsState> = combine(
        repository.transactions,
        repository.categories,
        _query,
        _typeFilter,
        _categoryFilter
    ) { txs, categories, query, type, categoryId ->
        build(txs, categories, query, type, categoryId)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionsState())

    fun setQuery(value: String) { _query.value = value }
    fun setType(value: TypeFilter) { _typeFilter.value = value }
    fun setCategory(id: Int?) { _categoryFilter.value = id }

    fun delete(tx: Transaction) {
        viewModelScope.launch { repository.deleteTransaction(tx.id) }
    }

    fun restore(tx: Transaction) {
        viewModelScope.launch { repository.restoreTransaction(tx) }
    }

    private fun build(
        txs: List<Transaction>,
        categories: List<Category>,
        query: String,
        type: TypeFilter,
        categoryId: Int?
    ): TransactionsState {
        val needle = query.trim().lowercase(az).replace('.', ',')
        val filtered = txs.filter { tx ->
            val typeMatches = when (type) {
                TypeFilter.ALL -> true
                TypeFilter.EXPENSE -> tx.type == TransactionType.EXPENSE
                TypeFilter.INCOME -> tx.type == TransactionType.INCOME
                TypeFilter.TRANSFER -> tx.type == TransactionType.TRANSFER || tx.type == TransactionType.ADJUSTMENT
            }
            typeMatches &&
                (categoryId == null || tx.category?.id == categoryId) &&
                (needle.isEmpty() || matches(tx, needle))
        }
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val groups = filtered
            .groupBy { AzDates.toDate(it.timestamp, zone) }
            .map { (date, items) ->
                DayGroup(
                    date = date,
                    header = AzDates.dayHeader(date, today),
                    items = items,
                    net = FinanceMath.income(items) - FinanceMath.expense(items)
                )
            }
        return TransactionsState(
            loaded = true,
            hasAny = txs.isNotEmpty(),
            categories = categories,
            groups = groups,
            count = filtered.size,
            income = FinanceMath.income(filtered),
            expense = FinanceMath.expense(filtered)
        )
    }

    private fun matches(tx: Transaction, needle: String): Boolean {
        val haystack = listOf(
            tx.note,
            tx.title(),
            tx.category?.name.orEmpty(),
            Money.toInput(kotlin.math.abs(tx.amountMinor)),
            Money.format(kotlin.math.abs(tx.amountMinor), withCurrency = false).replace(" ", "")
        )
        return haystack.any { it.lowercase(az).contains(needle) }
    }
}
