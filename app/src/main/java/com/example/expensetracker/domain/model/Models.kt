package com.example.expensetracker.domain.model

/**
 * INCOME and EXPENSE are real money in or out. TRANSFER moves money between the two
 * accounts and is never counted as income or spending. ADJUSTMENT corrects an account
 * balance to the real figure (signed amount) and is also left out of income/expense.
 */
enum class TransactionType { INCOME, EXPENSE, TRANSFER, ADJUSTMENT }

enum class Account(val title: String) {
    MAIN("Cari hesab"),
    SAVINGS("Xəzinə");

    val other: Account get() = if (this == MAIN) SAVINGS else MAIN
}

data class Category(
    val id: Int,
    val name: String,
    /** Index into the fixed 8-colour categorical chart palette. */
    val colorSlot: Int,
    val iconKey: String,
    val monthlyBudgetMinor: Long? = null,
    /** The fallback category ("Digər"); it cannot be deleted. */
    val isSystem: Boolean = false
)

/**
 * @param account for INCOME the account money goes into, for EXPENSE the account it is
 *   paid from, for TRANSFER the source account (the destination is [Account.other]),
 *   for ADJUSTMENT the corrected account.
 * @param amountMinor always positive, except for ADJUSTMENT where the sign is the direction.
 */
data class Transaction(
    val id: Int,
    val type: TransactionType,
    val amountMinor: Long,
    val account: Account,
    val category: Category?,
    val timestamp: Long,
    val note: String
) {
    /** How much this transaction changes the balance of [target]. */
    fun effectOn(target: Account): Long = when (type) {
        TransactionType.INCOME -> if (account == target) amountMinor else 0
        TransactionType.EXPENSE -> if (account == target) -amountMinor else 0
        TransactionType.ADJUSTMENT -> if (account == target) amountMinor else 0
        TransactionType.TRANSFER -> when (target) {
            account -> -amountMinor
            else -> amountMinor
        }
    }
}

/** What the editor hands to the repository; [id] null means a new transaction. */
data class TransactionInput(
    val id: Int?,
    val type: TransactionType,
    val amountMinor: Long,
    val account: Account,
    val categoryId: Int?,
    val timestamp: Long,
    val note: String
)

/** Plain rows for backup/restore, independent of Room. */
data class TransactionRecord(
    val id: Int,
    val type: TransactionType,
    val amountMinor: Long,
    val account: Account,
    val categoryId: Int?,
    val timestamp: Long,
    val note: String
)

data class BackupSnapshot(
    val categories: List<Category>,
    val transactions: List<TransactionRecord>
)
