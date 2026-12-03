package com.example.expensetracker.data.local.migration

import com.example.expensetracker.data.local.DefaultCategories
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.TransactionType
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Pure mapping from the version-4 data (Double amounts, isIncome / isTreasuryRelated flags,
 * a "Xəzinə" category and a separately stored treasury balance) to the version-5 model.
 * Kept free of Android types so it can be unit tested.
 */
object LegacyMigrationPlanner {

    data class LegacyCategory(val id: Int, val name: String, val colorArgb: Int)

    data class LegacyExpense(
        val id: Int,
        val amount: Double,
        val categoryId: Int,
        val timestamp: Long,
        val note: String,
        val isIncome: Boolean,
        val isTreasuryRelated: Boolean
    )

    data class NewCategory(val id: Int, val name: String, val colorSlot: Int, val iconKey: String, val isSystem: Boolean)

    data class NewTransaction(
        /** null = let SQLite assign one (only the balance adjustment). */
        val id: Int?,
        val type: TransactionType,
        val amountMinor: Long,
        val account: Account,
        val categoryId: Int?,
        val timestamp: Long,
        val note: String
    )

    data class Plan(val categories: List<NewCategory>, val transactions: List<NewTransaction>)

    const val TREASURY_NAME = "Xəzinə"
    const val ADJUSTMENT_NOTE = "Yeniləmə: xəzinə balansı əvvəlki dəyərə uyğunlaşdırıldı"

    /** Light-mode values of the categorical chart palette, in slot order. */
    private val paletteRgb = intArrayOf(
        0x257DE0, 0xF47230, 0x00B894, 0xF2A600, 0xEE7FAC, 0x008A17, 0x6A4CE2, 0xEC4647
    )

    fun plan(
        categories: List<LegacyCategory>,
        expenses: List<LegacyExpense>,
        storedTreasuryMinor: Long?,
        now: Long
    ): Plan {
        val treasuryIds = categories.filter { it.name.trim().equals(TREASURY_NAME, ignoreCase = true) }
            .map { it.id }.toSet()
        val mapped = expenses.mapNotNull { map(it, treasuryIds) }

        // The "Xəzinə" category is only kept if ordinary income/expense rows still use it.
        val stillUsed = mapped.mapNotNull { it.categoryId }.toSet()
        val kept = categories.filter { it.id !in treasuryIds || it.id in stillUsed }

        var systemId = kept.firstOrNull { it.name.trim().equals(DefaultCategories.SYSTEM_NAME, ignoreCase = true) }?.id
        val slots = assignSlots(kept.map { it.colorArgb })
        val newCategories = kept.mapIndexed { index, it ->
            NewCategory(
                id = it.id,
                name = it.name.trim().ifEmpty { "Adsız" },
                colorSlot = slots[index],
                iconKey = iconFor(it.name),
                isSystem = it.id == systemId
            )
        }.toMutableList()
        if (systemId == null) {
            systemId = (categories.maxOfOrNull { it.id } ?: 0) + 1
            newCategories += NewCategory(systemId, DefaultCategories.SYSTEM_NAME, 7, "other", true)
        }

        val validIds = newCategories.map { it.id }.toSet()
        val transactions = mapped.map { t ->
            val needsCategory = t.type == TransactionType.INCOME || t.type == TransactionType.EXPENSE
            when {
                t.categoryId != null && t.categoryId !in validIds -> t.copy(categoryId = systemId)
                needsCategory && t.categoryId == null -> t.copy(categoryId = systemId)
                else -> t
            }
        }.toMutableList()

        // The old app stored the treasury balance separately and its bugs could make it
        // drift from the transactions. Keep the figure the user saw with one adjustment.
        if (storedTreasuryMinor != null) {
            val derived = transactions.sumOf { savingsEffect(it) }
            val difference = storedTreasuryMinor - derived
            if (difference != 0L) {
                transactions += NewTransaction(
                    id = null,
                    type = TransactionType.ADJUSTMENT,
                    amountMinor = difference,
                    account = Account.SAVINGS,
                    categoryId = null,
                    timestamp = now,
                    note = ADJUSTMENT_NOTE
                )
            }
        }
        return Plan(newCategories, transactions)
    }

    fun map(e: LegacyExpense, treasuryCategoryIds: Set<Int>): NewTransaction? {
        val signed = (e.amount * 100).roundToLong()
        if (signed == 0L) return null
        val negative = signed < 0
        val amount = abs(signed)

        return when {
            // Old "add to / take from treasury": an internal transfer, not income or spending.
            e.isTreasuryRelated && e.categoryId in treasuryCategoryIds -> {
                var fromMain = !e.isIncome
                if (negative) fromMain = !fromMain
                NewTransaction(
                    e.id, TransactionType.TRANSFER, amount,
                    if (fromMain) Account.MAIN else Account.SAVINGS,
                    null, e.timestamp, e.note
                )
            }
            // Old "pay from treasury": spending paid from savings.
            e.isTreasuryRelated -> {
                val isIncome = e.isIncome != negative
                if (isIncome) {
                    NewTransaction(e.id, TransactionType.INCOME, amount, if (e.isIncome) Account.MAIN else Account.SAVINGS, e.categoryId, e.timestamp, e.note)
                } else {
                    NewTransaction(e.id, TransactionType.EXPENSE, amount, Account.SAVINGS, e.categoryId, e.timestamp, e.note)
                }
            }
            else -> {
                val isIncome = e.isIncome != negative
                NewTransaction(
                    e.id,
                    if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                    amount, Account.MAIN, e.categoryId, e.timestamp, e.note
                )
            }
        }
    }

    private fun savingsEffect(t: NewTransaction): Long = when (t.type) {
        TransactionType.INCOME, TransactionType.ADJUSTMENT -> if (t.account == Account.SAVINGS) t.amountMinor else 0
        TransactionType.EXPENSE -> if (t.account == Account.SAVINGS) -t.amountMinor else 0
        TransactionType.TRANSFER -> if (t.account == Account.SAVINGS) -t.amountMinor else t.amountMinor
    }

    /**
     * Nearest palette slot per colour, but without giving two categories the same slot while
     * free slots remain — two identical colours in the donut would be unreadable.
     */
    fun assignSlots(colors: List<Int>): List<Int> {
        val used = mutableSetOf<Int>()
        return colors.map { argb ->
            val free = paletteRgb.indices.filter { it !in used }
            val slot = if (free.isEmpty()) nearestSlot(argb) else free.minBy { distance(argb, paletteRgb[it]) }
            used += slot
            slot
        }
    }

    private fun distance(a: Int, b: Int): Int {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return dr * dr + dg * dg + db * db
    }

    fun nearestSlot(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return paletteRgb.indices.minBy { i ->
            val p = paletteRgb[i]
            val dr = r - ((p shr 16) and 0xFF)
            val dg = g - ((p shr 8) and 0xFF)
            val db = b - (p and 0xFF)
            dr * dr + dg * dg + db * db
        }
    }

    fun iconFor(name: String): String {
        val n = name.trim().lowercase()
        return when {
            "qida" in n || "yemək" in n || "market" in n -> "food"
            "nəqliyyat" in n || "taksi" in n || "benzin" in n -> "transport"
            "əyləncə" in n -> "entertainment"
            "kommunal" in n -> "utilities"
            "xəzinə" in n -> "savings"
            "maaş" in n -> "salary"
            "sağlamlıq" in n || "dərman" in n -> "health"
            "digər" in n -> "other"
            else -> "tag"
        }
    }
}
