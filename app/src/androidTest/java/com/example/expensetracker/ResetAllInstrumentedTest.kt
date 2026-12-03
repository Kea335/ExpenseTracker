package com.example.expensetracker

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.expensetracker.data.local.DefaultCategories
import com.example.expensetracker.data.local.ExpenseDatabase
import com.example.expensetracker.data.local.SeedCallback
import com.example.expensetracker.data.repository.FinanceRepositoryImpl
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.BackupSnapshot
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.TransactionRecord
import com.example.expensetracker.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Uses a throw-away in-memory database, never the app's real one. */
@RunWith(AndroidJUnit4::class)
class ResetAllInstrumentedTest {

    private lateinit var db: ExpenseDatabase
    private lateinit var repository: FinanceRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, ExpenseDatabase::class.java)
            .addCallback(SeedCallback())
            .build()
        repository = FinanceRepositoryImpl(db.dao)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun resetDeletesTransactionsAndRestoresDefaultCategories() = runBlocking {
        repository.importSnapshot(
            BackupSnapshot(
                categories = listOf(
                    Category(1, "Kafe", 3, "cafe", 15_000, false),
                    Category(2, "Digər", 7, "other", null, true)
                ),
                transactions = listOf(
                    TransactionRecord(1, TransactionType.INCOME, 150_000, Account.MAIN, 2, 1_764_000_000_000, "Maaş"),
                    TransactionRecord(2, TransactionType.EXPENSE, 450, Account.MAIN, 1, 1_764_000_100_000, "Qəhvə"),
                    TransactionRecord(3, TransactionType.TRANSFER, 20_000, Account.MAIN, null, 1_764_000_200_000, "")
                )
            )
        )
        assertEquals(3, repository.transactions.first().size)

        repository.resetAll()

        assertTrue(repository.transactions.first().isEmpty())
        val categories = repository.categories.first()
        assertEquals(DefaultCategories.all.map { it.name }.toSet(), categories.map { it.name }.toSet())
        assertTrue("budgets are cleared", categories.all { it.monthlyBudgetMinor == null })
        assertEquals("exactly one undeletable fallback", 1, categories.count { it.isSystem })
    }

    @Test
    fun appWorksNormallyAfterReset() = runBlocking {
        repository.resetAll()
        repository.resetAll() // twice in a row is fine

        val food = repository.categories.first().first { it.name == "Qida" }
        repository.importSnapshot(repository.exportSnapshot().copy(
            transactions = listOf(TransactionRecord(1, TransactionType.EXPENSE, 999, Account.MAIN, food.id, 1_764_000_000_000, ""))
        ))
        assertEquals(1, repository.transactions.first().size)
    }
}
