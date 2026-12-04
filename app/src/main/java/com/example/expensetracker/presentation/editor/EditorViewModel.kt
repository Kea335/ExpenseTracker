package com.example.expensetracker.presentation.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.domain.analytics.FinanceMath
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionInput
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.domain.repository.FinanceRepository
import com.example.expensetracker.presentation.components.savingsDeleteBlockedMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

data class EditorState(
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val editingId: Int? = null,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    /** Expense: paid from. Income: paid into. Transfer: source. */
    val account: Account = Account.MAIN,
    val categoryId: Int? = null,
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.now().withSecond(0).withNano(0),
    val note: String = "",
    val categories: List<Category> = emptyList(),
    /** Balances without the transaction being edited, for the "enough money?" check. */
    val mainAvailable: Long = 0,
    val savingsAvailable: Long = 0,
    /** Savings as stored now, the edited transaction included. */
    val savingsBalance: Long = 0,
    /** Signed amount, only for showing an existing balance adjustment. */
    val adjustmentAmount: Long = 0,
    val showErrors: Boolean = false,
    val saving: Boolean = false
) {
    val isEdit: Boolean get() = editingId != null
    val needsCategory: Boolean get() = type == TransactionType.INCOME || type == TransactionType.EXPENSE
    private val amountResult: Money.ParseResult get() = Money.parse(amountText)
    val amountMinor: Long? get() = (amountResult as? Money.ParseResult.Ok)?.minor
    val amountError: String? get() = (amountResult as? Money.ParseResult.Error)?.message
    val categoryError: String?
        get() = if (needsCategory && categories.none { it.id == categoryId }) "Kateqoriya seçin" else null

    /**
     * Savings can never go below zero: everything in it was put there through the app. That
     * also holds when a deposit is edited down or turned into something else after part of it
     * was spent. A change that leaves savings no worse than they are now is always allowed.
     */
    val fundsError: String?
        get() {
            if (type == TransactionType.ADJUSTMENT) return null
            val amount = amountMinor ?: return null
            val effect = Transaction(0, type, amount, account, null, 0L, "").effectOn(Account.SAVINGS)
            val after = savingsAvailable + effect
            if (after >= 0 || after >= savingsBalance) return null
            return if (effect < 0) {
                "Xəzinədə kifayət qədər vəsait yoxdur (mövcud: ${Money.format(savingsAvailable)})"
            } else {
                "Bu dəyişiklikdən sonra xəzinə balansı ${Money.format(after)} olar. Əvvəlcə xəzinədən edilən xərcləri düzəldin."
            }
        }

    val isValid: Boolean get() = amountError == null && categoryError == null && fundsError == null
}

sealed interface EditorEvent {
    data object Done : EditorEvent
    data class Message(val text: String) : EditorEvent
}

/**
 * Loads the transaction once (state lives in the ViewModel, so rotating the screen no longer
 * overwrites what the user is typing) and validates before saving.
 */
@HiltViewModel
class EditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: FinanceRepository
) : ViewModel() {

    private val editingId: Int? = savedStateHandle.get<Int>("id")?.takeIf { it > 0 }
    private val zone: ZoneId = ZoneId.systemDefault()

    private val _state = MutableStateFlow(EditorState(editingId = editingId))
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        val presetType = savedStateHandle.get<String>("type")
            ?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() }
            ?.takeIf { it != TransactionType.ADJUSTMENT }
        val presetAccount = savedStateHandle.get<String>("account")
            ?.let { runCatching { Account.valueOf(it) }.getOrNull() }

        viewModelScope.launch {
            if (editingId == null) {
                _state.update {
                    it.copy(
                        loading = false,
                        type = presetType ?: TransactionType.EXPENSE,
                        account = presetAccount ?: Account.MAIN
                    )
                }
                return@launch
            }
            val tx = repository.getTransaction(editingId)
            if (tx == null) {
                _state.update { it.copy(loading = false, notFound = true) }
                return@launch
            }
            val dateTime = AzDates.toDateTime(tx.timestamp, zone)
            _state.update {
                it.copy(
                    loading = false,
                    type = tx.type,
                    amountText = Money.toInput(tx.amountMinor),
                    adjustmentAmount = tx.amountMinor,
                    account = tx.account,
                    categoryId = tx.category?.id,
                    date = dateTime.toLocalDate(),
                    time = dateTime.toLocalTime().withSecond(0).withNano(0),
                    note = tx.note
                )
            }
        }
        viewModelScope.launch {
            repository.categories.collect { categories -> _state.update { it.copy(categories = categories) } }
        }
        viewModelScope.launch {
            repository.transactions.collect { txs ->
                _state.update {
                    it.copy(
                        mainAvailable = FinanceMath.available(txs, Account.MAIN, editingId),
                        savingsAvailable = FinanceMath.available(txs, Account.SAVINGS, editingId),
                        savingsBalance = FinanceMath.balance(txs, Account.SAVINGS)
                    )
                }
            }
        }
    }

    fun setType(type: TransactionType) = _state.update { it.copy(type = type) }
    fun setAmount(text: String) = _state.update { it.copy(amountText = text.take(20)) }
    fun setAccount(account: Account) = _state.update { it.copy(account = account) }
    fun setCategory(id: Int) = _state.update { it.copy(categoryId = id) }
    fun setDate(date: LocalDate) = _state.update { it.copy(date = date) }
    fun setTime(time: LocalTime) = _state.update { it.copy(time = time) }
    fun setNote(note: String) = _state.update { it.copy(note = note.take(200)) }

    fun save() {
        val s = _state.value
        if (s.saving || s.type == TransactionType.ADJUSTMENT) return
        if (!s.isValid) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        val amount = s.amountMinor ?: return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                repository.saveTransaction(
                    TransactionInput(
                        id = editingId,
                        type = s.type,
                        amountMinor = amount,
                        account = s.account,
                        categoryId = s.categoryId,
                        timestamp = LocalDateTime.of(s.date, s.time).atZone(zone).toInstant().toEpochMilli(),
                        note = s.note
                    )
                )
                _events.send(EditorEvent.Done)
            } catch (e: Exception) {
                _state.update { it.copy(saving = false) }
                _events.send(EditorEvent.Message("Yadda saxlanmadı: ${e.message}"))
            }
        }
    }

    fun delete() {
        val id = editingId ?: return
        val s = _state.value
        // Deleting a deposit that was already spent would leave savings negative.
        if (s.savingsAvailable < 0 && s.savingsAvailable < s.savingsBalance) {
            viewModelScope.launch {
                _events.send(EditorEvent.Message(savingsDeleteBlockedMessage(s.savingsAvailable)))
            }
            return
        }
        viewModelScope.launch {
            repository.deleteTransaction(id)
            _events.send(EditorEvent.Done)
        }
    }

    fun createCategory(category: Category) {
        viewModelScope.launch {
            val id = repository.saveCategory(category)
            _state.update { it.copy(categoryId = id) }
        }
    }
}
