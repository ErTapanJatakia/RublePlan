package com.rubleplan.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amountMinor: Long,
    val type: String,
    val category: String,
    val note: String = "",
    val occurredAtEpochMillis: Long,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val INCOME = "INCOME"
        const val EXPENSE = "EXPENSE"
    }
}
