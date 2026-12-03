package com.example.expensetracker.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

object DefaultCategories {
    data class Seed(val name: String, val colorSlot: Int, val iconKey: String, val isSystem: Boolean = false)

    const val SYSTEM_NAME = "Digər"

    /** One colour slot each, in the palette's fixed order. */
    val all = listOf(
        Seed("Qida", 0, "food"),
        Seed("Nəqliyyat", 1, "transport"),
        Seed("Kommunal", 2, "utilities"),
        Seed("Əyləncə", 3, "entertainment"),
        Seed("Alış-veriş", 4, "shopping"),
        Seed("Maaş", 5, "salary"),
        Seed("Sağlamlıq", 6, "health"),
        Seed(SYSTEM_NAME, 7, "other", isSystem = true)
    )
}

/**
 * Seeds the default categories on a fresh (or wiped) database and makes sure the
 * undeletable "Digər" fallback category always exists.
 */
class SeedCallback : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        val count = db.query("SELECT COUNT(*) FROM categories").use { if (it.moveToFirst()) it.getInt(0) else 0 }
        if (count == 0) {
            DefaultCategories.all.forEach { insert(db, it) }
            return
        }
        val systemCount = db.query("SELECT COUNT(*) FROM categories WHERE isSystem = 1")
            .use { if (it.moveToFirst()) it.getInt(0) else 0 }
        if (systemCount == 0) {
            insert(db, DefaultCategories.all.last())
        }
    }

    private fun insert(db: SupportSQLiteDatabase, seed: DefaultCategories.Seed) {
        db.execSQL(
            "INSERT INTO categories (name, colorSlot, iconKey, monthlyBudgetMinor, isSystem) VALUES (?, ?, ?, NULL, ?)",
            arrayOf<Any?>(seed.name, seed.colorSlot, seed.iconKey, if (seed.isSystem) 1 else 0)
        )
    }
}
