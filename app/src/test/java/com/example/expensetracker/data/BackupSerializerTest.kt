package com.example.expensetracker.data

import com.example.expensetracker.data.backup.BackupSerializer
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun `csv amounts are plain numbers`() {
        assertEquals("1800,00", BackupSerializer.csvAmount(180_000))
        assertEquals("-7,95", BackupSerializer.csvAmount(-795))
        assertEquals("1234567,05", BackupSerializer.csvAmount(123_456_705))
    }
}
