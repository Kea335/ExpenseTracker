package com.example.expensetracker.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "treasury")
data class TreasuryEntity(
    @PrimaryKey val id: Int = 1,
    val balance: Double = 0.0
)
