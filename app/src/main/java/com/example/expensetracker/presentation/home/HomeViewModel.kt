package com.example.expensetracker.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.domain.analytics.FinanceMath
import com.example.expensetracker.domain.analytics.HomeSummary
import com.example.expensetracker.domain.analytics.HomeSummaryBuilder
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionInput
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.domain.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: FinanceRepository
) : ViewModel() {

    val state: StateFlow<HomeSummary> = combine(repository.transactions, repository.categories) { txs, categories ->
        HomeSummaryBuilder.build(txs, categories, LocalDate.now(), ZoneId.systemDefault())
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeSummary())

    fun delete(tx: Transaction) {
        viewModelScope.launch { repository.deleteTransaction(tx.id) }
    }

    fun restore(tx: Transaction) {
        viewModelScope.launch { repository.restoreTransaction(tx) }
    }

    /** Records the difference between the real balance and the app's balance as an adjustment. */
    fun adjustBalance(account: Account, actualMinor: Long) {
        viewModelScope.launch {
            val current = FinanceMath.balance(repository.transactions.first(), account)
            val difference = actualMinor - current
            if (difference != 0L) {
                repository.saveTransaction(
                    TransactionInput(
                        id = null,
                        type = TransactionType.ADJUSTMENT,
                        amountMinor = difference,
                        account = account,
                        categoryId = null,
                        timestamp = System.currentTimeMillis(),
                        note = "Faktiki balansa uyğunlaşdırma"
                    )
                )
            }
        }
    }
}
