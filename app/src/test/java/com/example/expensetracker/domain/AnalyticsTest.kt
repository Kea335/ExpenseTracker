package com.example.expensetracker.domain

import com.example.expensetracker.domain.analytics.FinanceMath
import com.example.expensetracker.domain.analytics.ReportBuilder
import com.example.expensetracker.domain.analytics.foldTail
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Period
import com.example.expensetracker.domain.model.PeriodType
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class AnalyticsTest {

    private val zone: ZoneId = ZoneOffset.ofHours(4)
    private val food = Category(1, "Qida", 0, "food", monthlyBudgetMinor = 10_000)
    private val transport = Category(2, "Nəqliyyat", 1, "transport")
    private val salary = Category(3, "Maaş", 5, "salary")
    private var nextId = 1

    private fun tx(
        type: TransactionType,
        amount: Long,
        date: LocalDate,
        account: Account = Account.MAIN,
        category: Category? = null
    ) = Transaction(
        id = nextId++,
        type = type,
        amountMinor = amount,
        account = account,
        category = category,
        timestamp = date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli(),
        note = ""
    )

    @Test
    fun `transfers move money between accounts without changing the total`() {
        val d = LocalDate.of(2026, 12, 1)
        val txs = listOf(
            tx(TransactionType.INCOME, 100_000, d, category = salary),
            tx(TransactionType.TRANSFER, 30_000, d, Account.MAIN),          // main -> savings
            tx(TransactionType.EXPENSE, 5_000, d, Account.SAVINGS, food),   // paid from savings
            tx(TransactionType.TRANSFER, 2_000, d, Account.SAVINGS)         // savings -> main
        )
        assertEquals(72_000, FinanceMath.balance(txs, Account.MAIN))
        assertEquals(23_000, FinanceMath.balance(txs, Account.SAVINGS))
        assertEquals(95_000, FinanceMath.totalBalance(txs))
        // Transfers are neither income nor spending.
        assertEquals(100_000, FinanceMath.income(txs))
        assertEquals(5_000, FinanceMath.expense(txs))
    }

    @Test
    fun `adjustments change a balance but not income or expense`() {
        val d = LocalDate.of(2026, 12, 1)
        val txs = listOf(
            tx(TransactionType.ADJUSTMENT, -1_500, d, Account.SAVINGS),
            tx(TransactionType.ADJUSTMENT, 4_000, d, Account.MAIN)
        )
        assertEquals(-1_500, FinanceMath.balance(txs, Account.SAVINGS))
        assertEquals(4_000, FinanceMath.balance(txs, Account.MAIN))
        assertEquals(0, FinanceMath.income(txs))
        assertEquals(0, FinanceMath.expense(txs))
    }

    @Test
    fun `available balance ignores the transaction being edited`() {
        val d = LocalDate.of(2026, 12, 1)
        val deposit = tx(TransactionType.TRANSFER, 10_000, d, Account.MAIN)
        val spend = tx(TransactionType.EXPENSE, 8_000, d, Account.SAVINGS, food)
        val txs = listOf(deposit, spend)
        assertEquals(2_000, FinanceMath.available(txs, Account.SAVINGS, excludingId = null))
        assertEquals(10_000, FinanceMath.available(txs, Account.SAVINGS, excludingId = spend.id))
    }

    @Test
    fun `month report totals, categories, previous period and budgets`() {
        val today = LocalDate.of(2026, 12, 20)
        val txs = listOf(
            tx(TransactionType.INCOME, 200_000, LocalDate.of(2026, 12, 1), category = salary),
            tx(TransactionType.EXPENSE, 12_000, LocalDate.of(2026, 12, 5), category = food),
            tx(TransactionType.EXPENSE, 3_000, LocalDate.of(2026, 12, 6), category = transport),
            tx(TransactionType.TRANSFER, 50_000, LocalDate.of(2026, 12, 7), Account.MAIN),
            tx(TransactionType.EXPENSE, 6_000, LocalDate.of(2026, 11, 1), category = food),
            // Future-dated inside the month: still part of December.
            tx(TransactionType.EXPENSE, 1_000, LocalDate.of(2026, 12, 28), category = transport)
        )
        val report = ReportBuilder.build(
            txs, listOf(food, transport, salary), Period.of(PeriodType.MONTH, today), today, zone
        )
        assertEquals(200_000, report.income)
        assertEquals(16_000, report.expense)
        assertEquals(6_000, report.previousExpense)
        assertTrue(report.hasComparison)
        assertEquals(800, report.averageDailyExpense) // 16 000 / 20 elapsed days
        assertEquals("Qida", report.expenseCategories.first().name)
        assertEquals(6_000, report.expenseCategories.first().previousAmount)
        assertEquals(5, report.bars.size) // 1–7, 8–14, 15–21, 22–28, 29–31
        assertEquals(16_000, report.bars.sumOf { it.expense })

        val budget = report.budgets.single()
        assertEquals(12_000, budget.spent)
        assertTrue(budget.ratio > 1f)
        assertTrue(report.insights.any { "büdcəsi" in it.text })

        // Balance line runs to the future-dated entry, not just to today.
        assertEquals(LocalDate.of(2026, 12, 28), report.balancePoints.last().date)
        assertEquals(FinanceMath.totalBalance(txs), report.balancePoints.last().balance)
        // Nothing is dated in January, so the screen does not offer an empty next month.
        assertFalse(report.canGoNext)
    }

    @Test
    fun `an ongoing month is compared with the same days of the previous month`() {
        val today = LocalDate.of(2026, 12, 3)
        val txs = listOf(
            tx(TransactionType.EXPENSE, 2_000, LocalDate.of(2026, 12, 2), category = food),
            tx(TransactionType.EXPENSE, 1_000, LocalDate.of(2026, 11, 1), category = food),
            tx(TransactionType.EXPENSE, 50_000, LocalDate.of(2026, 11, 20), category = food)
        )
        val ongoing = ReportBuilder.build(txs, listOf(food), Period.of(PeriodType.MONTH, today), today, zone)
        assertEquals(1_000, ongoing.previousExpense)
        assertEquals("keçən ayın eyni günlərinə", ongoing.comparisonPhrase)
        assertTrue(ongoing.insights.any { it.text.startsWith("Xərclər keçən ayın eyni günlərinə nisbətən 100% artıb") })

        val finished = ReportBuilder.build(txs, listOf(food), Period.of(PeriodType.MONTH, today.minusMonths(1)), today, zone)
        assertEquals("əvvəlki aya", finished.comparisonPhrase)
    }

    @Test
    fun `cannot page into an empty future`() {
        val today = LocalDate.of(2026, 12, 20)
        val txs = listOf(tx(TransactionType.EXPENSE, 1_000, today, category = food))
        val report = ReportBuilder.build(txs, listOf(food), Period.of(PeriodType.MONTH, today), today, zone)
        assertFalse(report.canGoNext)
        val november = ReportBuilder.build(txs, listOf(food), Period.of(PeriodType.MONTH, today.minusMonths(1)), today, zone)
        assertTrue(november.canGoNext)
    }

    @Test
    fun `small categories fold into one slice`() {
        val d = LocalDate.of(2026, 12, 2)
        val cats = (1..9).map { Category(it, "K$it", it % 8, "tag") }
        val txs = cats.mapIndexed { i, c -> tx(TransactionType.EXPENSE, (10 - i) * 1_000L, d, category = c) }
        val report = ReportBuilder.build(txs, cats, Period.of(PeriodType.MONTH, d), d, zone)
        val folded = report.expenseCategories.foldTail(6)
        assertEquals(6, folded.size)
        assertEquals(-1, folded.last().colorSlot)
        assertEquals(report.expense, folded.sumOf { it.amount })
    }

    @Test
    fun `a fresh start has nothing to compare with and no hollow savings rate`() {
        val first = LocalDate.of(2026, 12, 1)
        val txs = listOf(tx(TransactionType.INCOME, 2_000, first, category = salary))
        val report = ReportBuilder.build(txs, listOf(salary), Period.of(PeriodType.MONTH, first), first, zone)
        assertFalse(report.hasComparison)
        assertEquals(0, report.previousIncome)
        // 20 ₼ income and no spending yet is not "100% savings".
        assertTrue(report.insights.none { "Qənaət" in it.text })
        assertNull(FinanceMath.savingsRate(2_000, 0))
        assertNull(FinanceMath.savingsRate(0, 500))
        assertEquals(0.75, FinanceMath.savingsRate(2_000, 500)!!, 1e-9)
    }

    @Test
    fun `a previous period the records only partly cover is not compared`() {
        val today = LocalDate.of(2027, 1, 5)
        val txs = listOf(
            tx(TransactionType.EXPENSE, 1_000, LocalDate.of(2026, 11, 20), category = food),
            tx(TransactionType.EXPENSE, 30_000, LocalDate.of(2026, 12, 10), category = food)
        )
        val december = ReportBuilder.build(txs, listOf(food), Period.of(PeriodType.MONTH, LocalDate.of(2026, 12, 1)), today, zone)
        assertFalse(december.hasComparison)
        assertEquals(0, december.previousExpense)
        assertEquals(0, december.expenseCategories.single().previousAmount)
        assertTrue(december.insights.none { "artıb" in it.text || "azalıb" in it.text })

        // January has a fully recorded December before it.
        val january = ReportBuilder.build(txs, listOf(food), Period.of(PeriodType.MONTH, today), today, zone)
        assertTrue(january.hasComparison)
    }

    @Test
    fun `daily average counts only the days since the first entry`() {
        val today = LocalDate.of(2026, 12, 20)
        val txs = listOf(tx(TransactionType.EXPENSE, 6_000, LocalDate.of(2026, 12, 15), category = food))
        val report = ReportBuilder.build(txs, listOf(food), Period.of(PeriodType.MONTH, today), today, zone)
        assertEquals(1_000, report.averageDailyExpense) // 6 000 over 15–20 Dec, not over 20 days
    }

    @Test
    fun `a custom range is compared with the same number of days before it`() {
        val today = LocalDate.of(2026, 12, 20)
        val txs = listOf(
            tx(TransactionType.EXPENSE, 4_000, LocalDate.of(2026, 11, 1), category = food),
            tx(TransactionType.EXPENSE, 2_000, LocalDate.of(2026, 11, 25), category = food),
            tx(TransactionType.EXPENSE, 3_000, LocalDate.of(2026, 12, 4), category = food),
            tx(TransactionType.EXPENSE, 9_000, LocalDate.of(2026, 12, 15), category = food)
        )
        val range = Period.custom(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10))
        val report = ReportBuilder.build(txs, listOf(food), range, today, zone)
        assertEquals(3_000, report.expense)
        assertEquals(2_000, report.previousExpense) // 21–30 Nov
        assertEquals("əvvəlki 10 günə", report.comparisonPhrase)
        assertEquals(10, report.bars.size)
        assertEquals("Günlər üzrə", report.barsSubtitle)
        assertTrue(report.budgets.isEmpty())
        assertTrue(report.canGoNext)
    }

    @Test
    fun `custom range bars stay readable for any length`() {
        val start = LocalDate.of(2025, 1, 10)
        val txs = (0 until 900 step 3).map { tx(TransactionType.EXPENSE, 100, start.plusDays(it.toLong()), category = food) }
        fun reportFor(days: Long) = ReportBuilder.build(
            txs, listOf(food), Period.custom(start, start.plusDays(days - 1)), LocalDate.of(2028, 1, 1), zone
        )

        val month = reportFor(30)
        assertEquals(5, month.bars.size) // 7+7+7+7+2 days
        assertEquals("7 günlük hissələr üzrə", month.barsSubtitle)
        assertEquals(month.expense, month.bars.sumOf { it.expense })

        val quarter = reportFor(120) // 10 Jan – 9 May: Jan (clipped) … May (clipped)
        assertEquals(listOf("Yan", "Fev", "Mar", "Apr", "May"), quarter.bars.map { it.label })
        assertEquals("10–31 Yan 2025", quarter.bars.first().detailLabel)
        assertEquals("Fevral 2025", quarter.bars[1].detailLabel)
        assertEquals(quarter.expense, quarter.bars.sumOf { it.expense })

        val long = reportFor(900)
        assertEquals(listOf("2025", "2026", "2027"), long.bars.map { it.label })
        assertEquals(long.expense, long.bars.sumOf { it.expense })
    }

    @Test
    fun `removing a deposit that was already spent is refused`() {
        val d = LocalDate.of(2026, 12, 1)
        val deposit = tx(TransactionType.TRANSFER, 10_000, d, Account.MAIN)
        val spend = tx(TransactionType.EXPENSE, 8_000, d, Account.SAVINGS, food)
        val lunch = tx(TransactionType.EXPENSE, 500, d, Account.MAIN, food)
        val savings = FinanceMath.balance(listOf(deposit, spend, lunch), Account.SAVINGS)
        assertEquals(2_000, savings)
        assertEquals(-8_000L, FinanceMath.savingsShortfallWithout(savings, deposit))
        assertNull(FinanceMath.savingsShortfallWithout(savings, spend))
        assertNull(FinanceMath.savingsShortfallWithout(savings, lunch))
        // Savings that are already negative (old data) do not block unrelated deletions.
        assertNull(FinanceMath.savingsShortfallWithout(-1_000, lunch))
    }
}
