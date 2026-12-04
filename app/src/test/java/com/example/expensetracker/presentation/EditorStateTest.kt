package com.example.expensetracker.presentation

import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.presentation.editor.EditorState
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorStateTest {

    @Test
    fun `cannot pay more from savings than there is`() {
        val state = EditorState(
            type = TransactionType.EXPENSE,
            amountText = "50",
            account = Account.SAVINGS,
            savingsAvailable = 2_000,
            savingsBalance = 2_000
        )
        assertTrue(state.fundsError!!.startsWith("Xəzinədə kifayət qədər vəsait yoxdur"))
        assertNull(state.copy(amountText = "20").fundsError)
    }

    @Test
    fun `a spent deposit cannot be edited below what was spent`() {
        // 100 ₼ put into savings, 80 ₼ of it already spent: 20 ₼ left.
        val deposit = EditorState(
            type = TransactionType.TRANSFER,
            amountText = "50",
            account = Account.MAIN,
            savingsAvailable = -8_000,
            savingsBalance = 2_000
        )
        assertTrue(deposit.fundsError!!.startsWith("Bu dəyişiklikdən sonra xəzinə balansı"))
        assertNull(deposit.copy(amountText = "90").fundsError)
        // Turning it into an ordinary expense would also take the 100 ₼ out of savings.
        assertTrue(deposit.copy(type = TransactionType.EXPENSE, amountText = "100").fundsError != null)
    }

    @Test
    fun `old negative savings do not block unrelated edits`() {
        val state = EditorState(
            type = TransactionType.EXPENSE,
            amountText = "5",
            account = Account.MAIN,
            savingsAvailable = -1_000,
            savingsBalance = -1_000
        )
        assertNull(state.fundsError)
    }
}
