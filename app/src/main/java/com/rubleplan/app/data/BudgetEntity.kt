package com.rubleplan.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "budgets", indices = [Index(value = ["monthKey"])])
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val monthKey: String,
    val limitMinor: Long,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)
