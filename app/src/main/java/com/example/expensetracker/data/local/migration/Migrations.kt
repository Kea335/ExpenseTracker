package com.example.expensetracker.data.local.migration

import android.database.Cursor
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migrations {

    // Copied from app/schemas/.../5.json so the tables match what Room expects exactly.
    private const val CREATE_CATEGORIES =
        "CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorSlot` INTEGER NOT NULL, `iconKey` TEXT NOT NULL, `monthlyBudgetMinor` INTEGER, `isSystem` INTEGER NOT NULL)"
    private const val CREATE_TRANSACTIONS =
        "CREATE TABLE IF NOT EXISTS `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `account` TEXT NOT NULL, `categoryId` INTEGER, `timestamp` INTEGER NOT NULL, `note` TEXT NOT NULL, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
    private const val INDEX_CATEGORY =
        "CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)"
    private const val INDEX_TIMESTAMP =
        "CREATE INDEX IF NOT EXISTS `index_transactions_timestamp` ON `transactions` (`timestamp`)"

    /**
     * v4 -> v5: Double amounts become qəpik, the isIncome/isTreasuryRelated flags become
     * real transaction types (transfers no longer count as income or spending), and the
     * separately stored treasury balance is replaced by a balance derived from transactions.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val categories = db.query("SELECT id, name, colorArgb FROM categories").use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(
                            LegacyMigrationPlanner.LegacyCategory(
                                id = c.int("id"),
                                name = c.string("name"),
                                colorArgb = c.int("colorArgb")
                            )
                        )
                    }
                }
            }
            val expenses = db.query(
                "SELECT id, amount, categoryId, timestamp, note, isIncome, isTreasuryRelated FROM expenses"
            ).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(
                            LegacyMigrationPlanner.LegacyExpense(
                                id = c.int("id"),
                                amount = c.getDouble(c.getColumnIndexOrThrow("amount")),
                                categoryId = c.int("categoryId"),
                                timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp")),
                                note = c.string("note"),
                                isIncome = c.int("isIncome") != 0,
                                isTreasuryRelated = c.int("isTreasuryRelated") != 0
                            )
                        )
                    }
                }
            }
            val storedTreasury: Long? = if (tableExists(db, "treasury")) {
                db.query("SELECT balance FROM treasury WHERE id = 1").use { c ->
                    if (c.moveToFirst()) Math.round(c.getDouble(0) * 100) else null
                }
            } else {
                null
            }

            val plan = LegacyMigrationPlanner.plan(categories, expenses, storedTreasury, System.currentTimeMillis())

            db.execSQL("DROP TABLE IF EXISTS `expenses`")
            db.execSQL("DROP TABLE IF EXISTS `treasury`")
            db.execSQL("DROP TABLE IF EXISTS `categories`")
            db.execSQL(CREATE_CATEGORIES)
            db.execSQL(CREATE_TRANSACTIONS)
            db.execSQL(INDEX_CATEGORY)
            db.execSQL(INDEX_TIMESTAMP)

            plan.categories.forEach { c ->
                db.execSQL(
                    "INSERT INTO categories (id, name, colorSlot, iconKey, monthlyBudgetMinor, isSystem) VALUES (?, ?, ?, ?, NULL, ?)",
                    arrayOf<Any?>(c.id, c.name, c.colorSlot, c.iconKey, if (c.isSystem) 1 else 0)
                )
            }
            plan.transactions.forEach { t ->
                if (t.id != null) {
                    db.execSQL(
                        "INSERT INTO transactions (id, type, amountMinor, account, categoryId, timestamp, note) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(t.id, t.type.name, t.amountMinor, t.account.name, t.categoryId, t.timestamp, t.note)
                    )
                } else {
                    db.execSQL(
                        "INSERT INTO transactions (type, amountMinor, account, categoryId, timestamp, note) VALUES (?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(t.type.name, t.amountMinor, t.account.name, t.categoryId, t.timestamp, t.note)
                    )
                }
            }
        }
    }

    private fun tableExists(db: SupportSQLiteDatabase, name: String): Boolean =
        db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf<Any?>(name))
            .use { it.moveToFirst() }

    private fun Cursor.int(column: String): Int = getInt(getColumnIndexOrThrow(column))
    private fun Cursor.string(column: String): String = getString(getColumnIndexOrThrow(column)) ?: ""
}
