package com.example.expensetracker.domain.analytics

import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.model.Period
import com.example.expensetracker.domain.model.PeriodType
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionType
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

object FinanceMath {
    fun balance(txs: Iterable<Transaction>, account: Account): Long = txs.sumOf { it.effectOn(account) }

    fun totalBalance(txs: Iterable<Transaction>): Long =
        txs.sumOf { it.effectOn(Account.MAIN) + it.effectOn(Account.SAVINGS) }

    fun income(txs: Iterable<Transaction>): Long =
        txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }

    fun expense(txs: Iterable<Transaction>): Long =
        txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }

    /** Balance of [account] as if the transaction [excludingId] (the one being edited) did not exist. */
    fun available(txs: Iterable<Transaction>, account: Account, excludingId: Int?): Long =
        txs.filter { it.id != excludingId }.sumOf { it.effectOn(account) }

    /**
     * Share of [income] that was not spent, or null when it says nothing: without income
     * there is nothing to save from, and without any spending yet it is always a hollow 100%.
     */
    fun savingsRate(income: Long, expense: Long): Double? =
        if (income <= 0 || expense <= 0) null else (income - expense).toDouble() / income

    /**
     * The savings balance that would be left without [tx], when that would push savings below
     * zero (or further below); null when removing it is fine.
     */
    fun savingsShortfallWithout(savingsBalance: Long, tx: Transaction): Long? {
        val after = savingsBalance - tx.effectOn(Account.SAVINGS)
        return if (after < 0 && after < savingsBalance) after else null
    }

    fun percent(fraction: Double): String {
        val value = fraction * 100
        val rounded = value.roundToInt()
        return when {
            value > 0 && value < 1 -> "<1%"
            rounded < 0 -> "−${-rounded}%"
            else -> "$rounded%"
        }
    }
}

data class CategoryShare(
    /** null for uncategorised money or the folded "Qalanları" slice. */
    val categoryId: Int?,
    val name: String,
    /** -1 means the neutral "rest" colour. */
    val colorSlot: Int,
    val iconKey: String,
    val amount: Long,
    val share: Float,
    val previousAmount: Long
)

data class BarGroup(val label: String, val detailLabel: String, val income: Long, val expense: Long)

data class BalancePoint(val date: LocalDate, val balance: Long)

data class BudgetStatus(val category: Category, val spent: Long, val limit: Long) {
    val ratio: Float get() = if (limit <= 0) 0f else spent.toFloat() / limit
    val remaining: Long get() = limit - spent
}

enum class InsightTone { INFO, GOOD, WARNING }

data class Insight(val tone: InsightTone, val text: String)

data class ReportData(
    val period: Period,
    val canGoNext: Boolean,
    val income: Long,
    val expense: Long,
    val previousIncome: Long,
    val previousExpense: Long,
    /** "keçən ayın eyni günlərinə" / "əvvəlki aya" — what the previous* figures cover. */
    val comparisonPhrase: String,
    /**
     * False when the records do not reach back over the whole comparison stretch (the user
     * started later): then the previous* figures are zero and no change is shown.
     */
    val hasComparison: Boolean,
    val averageDailyExpense: Long,
    val transactionCount: Int,
    val expenseCategories: List<CategoryShare>,
    val incomeCategories: List<CategoryShare>,
    val bars: List<BarGroup>,
    /** What one bar stands for: "Günlər üzrə", "Aylar üzrə", … */
    val barsSubtitle: String,
    val balancePoints: List<BalancePoint>,
    val dailyExpense: Map<LocalDate, Long>,
    /** Monday..Sunday spending totals. */
    val weekdayExpense: List<Long>,
    val budgets: List<BudgetStatus>,
    val insights: List<Insight>
) {
    val net: Long get() = income - expense
}

/** Keeps the biggest slices and folds the rest into one "Qalanları" slice. */
fun List<CategoryShare>.foldTail(maxSlices: Int = 6): List<CategoryShare> {
    if (size <= maxSlices) return this
    val head = take(maxSlices - 1)
    val tail = drop(maxSlices - 1)
    val rest = CategoryShare(
        categoryId = null,
        name = "Qalanları (${tail.size})",
        colorSlot = -1,
        iconKey = "other",
        amount = tail.sumOf { it.amount },
        share = tail.sumOf { it.share.toDouble() }.toFloat(),
        previousAmount = tail.sumOf { it.previousAmount }
    )
    return head + rest
}

object ReportBuilder {

    fun build(
        all: List<Transaction>,
        categories: List<Category>,
        period: Period,
        today: LocalDate,
        zone: ZoneId
    ): ReportData {
        val dated = all.map { it to AzDates.toDate(it.timestamp, zone) }
        // The day record keeping began: nothing before it can be compared with or averaged over.
        val historyStart = dated.minOfOrNull { it.second }
        val current = dated.filter { it.second in period }
        val txs = current.map { it.first }
        val elapsedDays = if (today in period) {
            ChronoUnit.DAYS.between(period.start, today).toInt() + 1
        } else {
            period.dayCount
        }

        // An ongoing period is compared with the same number of days of the previous one
        // (1–3 Dec vs 1–3 Nov), otherwise early in a month spending always looks "down 90%".
        val previousPeriod = period.previous()
        val partial = elapsedDays < period.dayCount
        val compareDays = minOf(elapsedDays, previousPeriod.dayCount).toLong()
        val compareEnd = if (partial) previousPeriod.start.plusDays(compareDays) else previousPeriod.endExclusive
        // Only compare with a stretch the records fully cover. A first entry on 1 December has
        // no November to compare with, and one on 20 November would make a full December look
        // like "+200% vs November" against ten recorded days.
        val hasComparison = historyStart != null && !historyStart.isAfter(previousPeriod.start)
        val previous = if (!hasComparison) {
            emptyList()
        } else {
            dated
                .filter { !it.second.isBefore(previousPeriod.start) && it.second.isBefore(compareEnd) }
                .map { it.first }
        }

        val income = FinanceMath.income(txs)
        val expense = FinanceMath.expense(txs)
        val previousIncome = FinanceMath.income(previous)
        val previousExpense = FinanceMath.expense(previous)
        val comparisonPhrase = period.previousPhrase(partial)
        val expenseCategories = shares(txs, previous, TransactionType.EXPENSE)
        val incomeCategories = shares(txs, previous, TransactionType.INCOME)

        val dailyExpense = current
            .filter { it.first.type == TransactionType.EXPENSE }
            .groupBy({ it.second }, { it.first.amountMinor })
            .mapValues { (_, v) -> v.sum() }

        val weekday = LongArray(7)
        current.filter { it.first.type == TransactionType.EXPENSE }
            .forEach { (tx, date) -> weekday[date.dayOfWeek.value - 1] += tx.amountMinor }

        val budgets = if (period.type == PeriodType.MONTH) budgetStatuses(categories, txs) else emptyList()

        // Average over the days on record: from the period start, or from the first entry ever
        // when that is later (started on the 15th → spending ÷ 6 days on the 20th, not ÷ 20).
        val averageFrom = if (historyStart != null && historyStart.isAfter(period.start)) historyStart else period.start
        val averageTo = if (today in period) today else period.endInclusive
        val averageDays = (ChronoUnit.DAYS.between(averageFrom, averageTo) + 1).coerceAtLeast(1)
        val (barGroups, barsSubtitle) = bars(current, period)

        return ReportData(
            period = period,
            canGoNext = !period.endExclusive.isAfter(today) || dated.any { !it.second.isBefore(period.endExclusive) },
            income = income,
            expense = expense,
            previousIncome = previousIncome,
            previousExpense = previousExpense,
            comparisonPhrase = comparisonPhrase,
            hasComparison = hasComparison,
            averageDailyExpense = expense / averageDays,
            transactionCount = txs.size,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            bars = barGroups,
            barsSubtitle = barsSubtitle,
            // Start the line at the first entry ever, not on months of empty zero balance.
            balancePoints = balanceSeries(
                dated,
                maxOf(period.start, historyStart ?: period.start),
                period.endExclusive.minusDays(1),
                today
            ),
            dailyExpense = dailyExpense,
            weekdayExpense = weekday.toList(),
            budgets = budgets,
            insights = insights(comparisonPhrase, txs, zone, income, expense, previousExpense, expenseCategories, budgets)
        )
    }

    fun budgetStatuses(categories: List<Category>, monthTxs: List<Transaction>): List<BudgetStatus> {
        val spentByCategory = monthTxs
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.category?.id }
            .mapValues { (_, v) -> v.sumOf { it.amountMinor } }
        return categories
            .filter { (it.monthlyBudgetMinor ?: 0) > 0 }
            .map { BudgetStatus(it, spentByCategory[it.id] ?: 0, it.monthlyBudgetMinor ?: 0) }
            .sortedByDescending { it.ratio }
    }

    private fun shares(
        current: List<Transaction>,
        previous: List<Transaction>,
        type: TransactionType
    ): List<CategoryShare> {
        val relevant = current.filter { it.type == type }
        val total = relevant.sumOf { it.amountMinor }
        val previousByCategory = previous
            .filter { it.type == type }
            .groupBy { it.category?.id }
            .mapValues { (_, v) -> v.sumOf { it.amountMinor } }
        return relevant
            .groupBy { it.category?.id }
            .map { (id, list) ->
                val category = list.first().category
                val amount = list.sumOf { it.amountMinor }
                CategoryShare(
                    categoryId = id,
                    name = category?.name ?: "Kateqoriyasız",
                    colorSlot = category?.colorSlot ?: -1,
                    iconKey = category?.iconKey ?: "other",
                    amount = amount,
                    share = if (total > 0) amount.toFloat() / total else 0f,
                    previousAmount = previousByCategory[id] ?: 0
                )
            }
            .sortedByDescending { it.amount }
    }

    /** One bucket per bar: the days [from]..[to] (both included). */
    private data class Bucket(val label: String, val detail: String, val from: LocalDate, val to: LocalDate)

    /** Bars for the period plus the subtitle that says what one bar is. */
    private fun bars(current: List<Pair<Transaction, LocalDate>>, period: Period): Pair<List<BarGroup>, String> {
        val (buckets, subtitle) = when (period.type) {
            PeriodType.WEEK -> dayBuckets(period, weekdayLabels = true) to "Günlər üzrə"
            PeriodType.MONTH -> {
                val lastDay = period.endInclusive.dayOfMonth
                (1..lastDay step 7).map { first ->
                    val last = minOf(first + 6, lastDay)
                    Bucket(
                        "$first–$last",
                        "$first–$last ${AzDates.monthName(period.start)}",
                        period.start.withDayOfMonth(first),
                        period.start.withDayOfMonth(last)
                    )
                } to "Həftələr üzrə (ayın günləri)"
            }
            PeriodType.YEAR -> monthBuckets(period) to "Aylar üzrə"
            // A picked range gets as many bars as stay readable: days, 7-day steps, months or years.
            PeriodType.CUSTOM -> when {
                period.dayCount <= 14 -> dayBuckets(period, weekdayLabels = false) to "Günlər üzrə"
                period.dayCount <= 92 -> weekBuckets(period) to "7 günlük hissələr üzrə"
                period.dayCount <= 731 -> monthBuckets(period) to "Aylar üzrə"
                else -> yearBuckets(period) to "İllər üzrə"
            }
        }
        val groups = buckets.map { bucket ->
            val inBucket = current.filter { !it.second.isBefore(bucket.from) && !it.second.isAfter(bucket.to) }.map { it.first }
            BarGroup(bucket.label, bucket.detail, FinanceMath.income(inBucket), FinanceMath.expense(inBucket))
        }
        return groups to subtitle
    }

    private fun dayBuckets(period: Period, weekdayLabels: Boolean): List<Bucket> =
        (0 until period.dayCount).map { offset ->
            val day = period.start.plusDays(offset.toLong())
            Bucket(
                if (weekdayLabels) AzDates.weekdayShort(day.dayOfWeek) else day.dayOfMonth.toString(),
                "${AzDates.short(day)}, ${AzDates.weekday(day.dayOfWeek)}",
                day,
                day
            )
        }

    private fun weekBuckets(period: Period): List<Bucket> =
        (0 until period.dayCount step 7).map { offset ->
            val from = period.start.plusDays(offset.toLong())
            val to = minOf(from.plusDays(6), period.endInclusive)
            Bucket(AzDates.short(from), AzDates.range(from, to), from, to)
        }

    /** Calendar months, clipped to the period (a range may start or end mid-month). */
    private fun monthBuckets(period: Period): List<Bucket> {
        val out = ArrayList<Bucket>()
        var month = period.start.withDayOfMonth(1)
        while (month.isBefore(period.endExclusive)) {
            val from = maxOf(month, period.start)
            val to = minOf(month.plusMonths(1).minusDays(1), period.endInclusive)
            val wholeMonth = from == month && to == month.plusMonths(1).minusDays(1)
            out += Bucket(
                AzDates.monthShort(month),
                if (wholeMonth) "${AzDates.monthName(month)} ${month.year}" else AzDates.range(from, to),
                from,
                to
            )
            month = month.plusMonths(1)
        }
        return out
    }

    private fun yearBuckets(period: Period): List<Bucket> {
        val out = ArrayList<Bucket>()
        var year = period.start.withDayOfYear(1)
        while (year.isBefore(period.endExclusive)) {
            val from = maxOf(year, period.start)
            val to = minOf(year.plusYears(1).minusDays(1), period.endInclusive)
            out += Bucket(year.year.toString(), AzDates.range(from, to), from, to)
            year = year.plusYears(1)
        }
        return out
    }

    /**
     * Total balance (both accounts) at the end of each day from [first] to [last].
     * Days after today are only drawn when a future-dated transaction needs them.
     */
    fun balanceSeries(
        dated: List<Pair<Transaction, LocalDate>>,
        first: LocalDate,
        last: LocalDate,
        today: LocalDate
    ): List<BalancePoint> {
        val latestFuture = dated.map { it.second }.filter { it.isAfter(today) && !it.isAfter(last) }.maxOrNull()
        val end = listOfNotNull(minOf(last, today), latestFuture).max()
        if (end.isBefore(first)) return emptyList()

        var running = dated.filter { it.second.isBefore(first) }
            .sumOf { it.first.effectOn(Account.MAIN) + it.first.effectOn(Account.SAVINGS) }
        val deltaByDay = dated.filter { !it.second.isBefore(first) && !it.second.isAfter(end) }
            .groupBy({ it.second }, { it.first.effectOn(Account.MAIN) + it.first.effectOn(Account.SAVINGS) })
            .mapValues { (_, v) -> v.sum() }

        val points = ArrayList<BalancePoint>()
        var day = first
        while (!day.isAfter(end)) {
            running += deltaByDay[day] ?: 0
            points += BalancePoint(day, running)
            day = day.plusDays(1)
        }
        return points
    }

    private fun insights(
        comparisonPhrase: String,
        txs: List<Transaction>,
        zone: ZoneId,
        income: Long,
        expense: Long,
        previousExpense: Long,
        expenseCategories: List<CategoryShare>,
        budgets: List<BudgetStatus>
    ): List<Insight> {
        if (txs.isEmpty()) return listOf(Insight(InsightTone.INFO, "Bu dövrdə hələ əməliyyat yoxdur."))
        val out = mutableListOf<Insight>()

        budgets.filter { it.ratio > 1f }.forEach {
            out += Insight(InsightTone.WARNING, "“${it.category.name}” büdcəsi ${Money.format(it.spent - it.limit)} aşılıb.")
        }
        budgets.filter { it.ratio in 0.8f..1f }.forEach {
            out += Insight(InsightTone.WARNING, "“${it.category.name}” büdcəsi ${FinanceMath.percent(it.ratio.toDouble())} dolub.")
        }

        expenseCategories.firstOrNull()?.let { top ->
            out += Insight(
                InsightTone.INFO,
                "Ən çox xərc “${top.name}” kateqoriyasındadır: ${Money.format(top.amount)} (${FinanceMath.percent(top.share.toDouble())})."
            )
        }

        if (previousExpense > 0 && expense > 0) {
            val change = (expense - previousExpense).toDouble() / previousExpense
            if (abs(change) >= 0.05) {
                out += Insight(
                    if (change > 0) InsightTone.WARNING else InsightTone.GOOD,
                    "Xərclər $comparisonPhrase nisbətən ${FinanceMath.percent(abs(change))} ${if (change > 0) "artıb" else "azalıb"}."
                )
            }
        }

        FinanceMath.savingsRate(income, expense)?.let { rate ->
            out += if (rate >= 0) {
                Insight(InsightTone.GOOD, "Qənaət dərəcəsi ${FinanceMath.percent(rate)}: gəlirdən ${Money.format(income - expense)} artıq qalıb.")
            } else {
                Insight(InsightTone.WARNING, "Xərclər gəliri ${Money.format(expense - income)} üstələyib.")
            }
        }

        expenseCategories
            .filter { it.previousAmount > 0 && it.categoryId != null }
            .map { it to (it.amount - it.previousAmount).toDouble() / it.previousAmount }
            .filter { it.second >= 0.2 }
            .maxByOrNull { it.second }
            ?.let { (share, growth) ->
                out += Insight(
                    InsightTone.WARNING,
                    "“${share.name}” xərcləri $comparisonPhrase nisbətən ${FinanceMath.percent(growth)} artıb."
                )
            }

        txs.filter { it.type == TransactionType.EXPENSE }.maxByOrNull { it.amountMinor }?.let { biggest ->
            val label = biggest.note.ifBlank { biggest.category?.name ?: "xərc" }
            out += Insight(
                InsightTone.INFO,
                "Ən böyük tək xərc: ${Money.format(biggest.amountMinor)} — $label, ${AzDates.short(AzDates.toDate(biggest.timestamp, zone))}."
            )
        }
        return out.take(5)
    }
}

data class HomeSummary(
    val loaded: Boolean = false,
    val mainBalance: Long = 0,
    val savingsBalance: Long = 0,
    val monthLabel: String = "",
    val monthIncome: Long = 0,
    val monthExpense: Long = 0,
    val previousMonthIncome: Long = 0,
    val previousMonthExpense: Long = 0,
    val comparisonPhrase: String = "",
    /** Total balance at the end of each of the last 30 days. */
    val balanceTrend: List<BalancePoint> = emptyList(),
    val budgets: List<BudgetStatus> = emptyList(),
    val monthCategories: List<CategoryShare> = emptyList(),
    val lastSixMonths: List<BarGroup> = emptyList(),
    val recent: List<Transaction> = emptyList(),
    val hasTransactions: Boolean = false
) {
    val total: Long get() = mainBalance + savingsBalance
}

object HomeSummaryBuilder {
    fun build(all: List<Transaction>, categories: List<Category>, today: LocalDate, zone: ZoneId): HomeSummary {
        val month = ReportBuilder.build(all, categories, Period.of(PeriodType.MONTH, today), today, zone)
        val dated = all.map { it to AzDates.toDate(it.timestamp, zone) }

        val sixMonths = (5 downTo 0).map { back ->
            val period = Period.of(PeriodType.MONTH, today.minusMonths(back.toLong()))
            val txs = dated.filter { it.second in period }.map { it.first }
            BarGroup(
                AzDates.monthShort(period.start),
                "${AzDates.monthName(period.start)} ${period.start.year}",
                FinanceMath.income(txs),
                FinanceMath.expense(txs)
            )
        }

        return HomeSummary(
            loaded = true,
            mainBalance = FinanceMath.balance(all, Account.MAIN),
            savingsBalance = FinanceMath.balance(all, Account.SAVINGS),
            monthLabel = month.period.label(),
            monthIncome = month.income,
            monthExpense = month.expense,
            previousMonthIncome = month.previousIncome,
            previousMonthExpense = month.previousExpense,
            comparisonPhrase = month.comparisonPhrase,
            balanceTrend = ReportBuilder.balanceSeries(
                dated.filter { !it.second.isAfter(today) },
                today.minusDays(29),
                today,
                today
            ),
            budgets = month.budgets,
            monthCategories = month.expenseCategories,
            lastSixMonths = sixMonths,
            recent = all.sortedWith(compareByDescending<Transaction> { it.timestamp }.thenByDescending { it.id }).take(6),
            hasTransactions = all.isNotEmpty()
        )
    }
}
