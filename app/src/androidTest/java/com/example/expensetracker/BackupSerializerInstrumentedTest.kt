package com.example.expensetracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.expensetracker.data.backup.BackupSerializer
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.BackupSnapshot
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.TransactionRecord
import com.example.expensetracker.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a device because org.json is only a stub in local unit tests. */
@RunWith(AndroidJUnit4::class)
class BackupSerializerInstrumentedTest {

    @Test
    fun jsonBackupRoundTrips() {
        val snapshot = BackupSnapshot(
            categories = listOf(
                Category(1, "Qida \"ev\"", 0, "food", 40_000, false),
                Category(2, "Digər", 7, "other", null, true)
            ),
            transactions = listOf(
                TransactionRecord(10, TransactionType.EXPENSE, 1_250, Account.SAVINGS, 1, 1_764_000_000_000, "Çörək; süd\nyeni sətir"),
                TransactionRecord(11, TransactionType.TRANSFER, 5_000, Account.MAIN, null, 1_764_000_100_000, ""),
                TransactionRecord(12, TransactionType.ADJUSTMENT, -300, Account.MAIN, null, 1_764_000_200_000, "")
            )
        )
        val restored = BackupSerializer.fromJson(BackupSerializer.toJson(snapshot, 0))
        assertEquals(snapshot, restored)
    }

    @Test
    fun foreignFilesAreRejectedWithReadableMessage() {
        listOf("", "not json", "{\"format\":\"other\"}", "[]").forEach { text ->
            try {
                BackupSerializer.fromJson(text)
                fail("accepted: $text")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
    }

    @Test
    fun damagedAmountsAndUnknownTypesAreRejected() {
        fun backupWith(type: String, amount: Long) = """
            {"format":"zenith-backup","version":1,"categories":[],
             "transactions":[{"id":1,"type":"$type","amountMinor":$amount,"account":"MAIN",
                              "categoryId":null,"timestamp":0,"note":""}]}
        """.trimIndent()

        listOf(
            backupWith("EXPENSE", -500) to "Ehtiyat nüsxədə yanlış məbləğ var",
            backupWith("INCOME", 0) to "Ehtiyat nüsxədə yanlış məbləğ var",
            backupWith("REFUND", 500) to "Naməlum əməliyyat növü: REFUND"
        ).forEach { (text, message) ->
            try {
                BackupSerializer.fromJson(text)
                fail("accepted: $text")
            } catch (e: IllegalArgumentException) {
                assertEquals(message, e.message)
            }
        }
        // A negative adjustment is a normal correction.
        assertEquals(-500L, BackupSerializer.fromJson(backupWith("ADJUSTMENT", -500)).transactions.single().amountMinor)
    }
}
