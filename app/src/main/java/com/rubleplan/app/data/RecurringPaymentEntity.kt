package com.rubleplan.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring_payments")
data class RecurringPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amountMinor: Long,
    val category: String,
    val frequency: String,
    val nextDueEpochDay: Long,
    val isActive: Boolean = true,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val WEEKLY = "WEEKLY"
        const val MONTHLY = "MONTHLY"
        const val YEARLY = "YEARLY"
    }
}
