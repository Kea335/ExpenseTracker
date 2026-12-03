package com.example.expensetracker.data

import com.example.expensetracker.data.local.migration.LegacyMigrationPlanner
import com.example.expensetracker.data.local.migration.LegacyMigrationPlanner.LegacyCategory
import com.example.expensetracker.data.local.migration.LegacyMigrationPlanner.LegacyExpense
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyMigrationPlannerTest {

    // The six categories the old app seeded, in its order.
    private val categories = listOf(
        LegacyCategory(1, "Qida", 0xFFE57373.toInt()),
        LegacyCategory(2, "Nəqliyyat", 0xFF64B5F6.toInt()),
        LegacyCategory(3, "Əyləncə", 0xFFFFB74D.toInt()),
        LegacyCategory(4, "Kommunal", 0xFF81C784.toInt()),
        LegacyCategory(5, "Xəzinə", 0xFFFF2B6D.toInt()),
        LegacyCategory(6, "Digər", 0xFFBA68C8.toInt())
    )

    private fun expense(id: Int, amount: Double, cat: Int, income: Boolean, treasury: Boolean) =
        LegacyExpense(id, amount, cat, 1_700_000_000_000L + id, "", income, treasury)

    @Test
    fun `old treasury actions become transfers and expenses from savings`() {
        val plan = LegacyMigrationPlanner.plan(
            categories,
            listOf(
                expense(1, 1000.0, 1, income = true, treasury = false),   // ordinary income
                expense(2, 25.5, 1, income = false, treasury = false),    // ordinary expense
                expense(3, 300.0, 5, income = false, treasury = true),    // add to treasury
                expense(4, 50.0, 5, income = true, treasury = true),      // take from treasury
                expense(5, 40.0, 2, income = false, treasury = true)      // pay from treasury
            ),
            storedTreasuryMinor = 21_000,
            now = 0
        )
        val byId = plan.transactions.associateBy { it.id }
        assertEquals(TransactionType.INCOME, byId[1]!!.type)
        assertEquals(2550L, byId[2]!!.amountMinor)

        assertEquals(TransactionType.TRANSFER, byId[3]!!.type)
        assertEquals(Account.MAIN, byId[3]!!.account)
        assertNull(byId[3]!!.categoryId)

        assertEquals(TransactionType.TRANSFER, byId[4]!!.type)
        assertEquals(Account.SAVINGS, byId[4]!!.account)

        assertEquals(TransactionType.EXPENSE, byId[5]!!.type)
        assertEquals(Account.SAVINGS, byId[5]!!.account)
        assertEquals(2, byId[5]!!.categoryId)

        // 300 - 50 - 40 = 210 ₼ matches the stored balance, so no adjustment is needed.
        assertTrue(plan.transactions.none { it.type == TransactionType.ADJUSTMENT })
        // "Xəzinə" is no longer a category once nothing ordinary uses it.
        assertTrue(plan.categories.none { it.name == "Xəzinə" })
        assertTrue(plan.categories.single { it.isSystem }.name == "Digər")
    }

    @Test
    fun `a drifted treasury balance is kept with one adjustment`() {
        val plan = LegacyMigrationPlanner.plan(
            categories,
            listOf(expense(1, 100.0, 5, income = false, treasury = true)),
            storedTreasuryMinor = 7_500, // the old app showed 75 ₼, transactions say 100 ₼
            now = 42
        )
        val adjustment = plan.transactions.single { it.type == TransactionType.ADJUSTMENT }
        assertEquals(-2_500L, adjustment.amountMinor)
        assertEquals(Account.SAVINGS, adjustment.account)
        assertNull(adjustment.id)
    }

    @Test
    fun `zero amounts are dropped and negative amounts flip direction`() {
        val plan = LegacyMigrationPlanner.plan(
            categories,
            listOf(
                expense(1, 0.0, 5, income = false, treasury = true),
                expense(2, -20.0, 5, income = false, treasury = true),
                expense(3, -5.0, 1, income = false, treasury = false)
            ),
            storedTreasuryMinor = null,
            now = 0
        )
        val byId = plan.transactions.associateBy { it.id }
        assertNull(byId[1])
        assertEquals(Account.SAVINGS, byId[2]!!.account) // "-20 into savings" = 20 out of savings
        assertEquals(2_000L, byId[2]!!.amountMinor)
        assertEquals(TransactionType.INCOME, byId[3]!!.type)
    }

    @Test
    fun `Xəzinə category is kept when ordinary rows use it, and Digər is created if missing`() {
        val noOther = categories.filter { it.name != "Digər" }
        val plan = LegacyMigrationPlanner.plan(
            noOther,
            listOf(expense(1, 10.0, 5, income = false, treasury = false)),
            storedTreasuryMinor = null,
            now = 0
        )
        assertTrue(plan.categories.any { it.name == "Xəzinə" })
        val system = plan.categories.single { it.isSystem }
        assertEquals("Digər", system.name)
        assertEquals(6, system.id)
    }

    @Test
    fun `old colours map to the nearest palette slot`() {
        assertEquals(4, LegacyMigrationPlanner.nearestSlot(0xFFE57373.toInt())) // salmon -> pink
        assertEquals(0, LegacyMigrationPlanner.nearestSlot(0xFF64B5F6.toInt())) // blue
        assertEquals("food", LegacyMigrationPlanner.iconFor("Qida"))
        assertEquals("tag", LegacyMigrationPlanner.iconFor("Hobbi"))
    }

    @Test
    fun `migrated categories get distinct colours`() {
        val plan = LegacyMigrationPlanner.plan(categories, emptyList(), storedTreasuryMinor = null, now = 0)
        val slots = plan.categories.map { it.colorSlot }
        assertEquals(slots.size, slots.toSet().size)
    }
}
