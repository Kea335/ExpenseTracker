package com.example.expensetracker.presentation.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.domain.analytics.ReportBuilder
import com.example.expensetracker.domain.analytics.ReportData
import com.example.expensetracker.domain.model.Period
import com.example.expensetracker.domain.model.PeriodType
import com.example.expensetracker.domain.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class ReportsViewModel @Inject constructor(
    repository: FinanceRepository
) : ViewModel() {

    private val _period = MutableStateFlow(Period.of(PeriodType.MONTH, LocalDate.now()))
    val period: StateFlow<Period> = _period.asStateFlow()

    /** Whole calendar periods (not "start until now"), so future-dated entries are included too. */
    val report: StateFlow<ReportData?> = combine(repository.transactions, repository.categories, _period) { txs, categories, period ->
        ReportBuilder.build(txs, categories, period, LocalDate.now(), ZoneId.systemDefault())
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Switches to a calendar week, month or year; a custom range comes from [setRange]. */
    fun setType(type: PeriodType) {
        if (type == PeriodType.CUSTOM) return
        val current = _period.value
        val today = LocalDate.now()
        val anchor = if (today in current) today else current.start
        _period.value = Period.of(type, anchor)
    }

    /** A range the user picked, both days included. */
    fun setRange(first: LocalDate, last: LocalDate) { _period.value = Period.custom(first, last) }

    /** "Son N gün": the N days ending today. */
    fun setLastDays(days: Int) { _period.value = Period.lastDays(days, LocalDate.now()) }

    fun previous() { _period.value = _period.value.previous() }
    fun next() { _period.value = _period.value.next() }

    fun goToCurrent() {
        val current = _period.value
        val today = LocalDate.now()
        _period.value = if (current.type == PeriodType.CUSTOM) {
            Period.lastDays(current.dayCount, today)
        } else {
            Period.of(current.type, today)
        }
    }
}
