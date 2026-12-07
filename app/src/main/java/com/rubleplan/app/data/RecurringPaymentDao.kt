package com.rubleplan.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringPaymentDao {
    @Query("SELECT * FROM recurring_payments ORDER BY nextDueEpochDay ASC, id DESC")
    fun observeAll(): Flow<List<RecurringPaymentEntity>>

    @Insert
    suspend fun insert(payment: RecurringPaymentEntity)

    @Update
    suspend fun update(payment: RecurringPaymentEntity)

    @Query("UPDATE recurring_payments SET nextDueEpochDay = :nextDueEpochDay WHERE id = :paymentId AND nextDueEpochDay = :expectedDueEpochDay AND isActive = 1")
    suspend fun advanceDueIfUnchanged(paymentId: Long, expectedDueEpochDay: Long, nextDueEpochDay: Long): Int

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Transaction
    suspend fun postPaymentOnce(
        paymentId: Long,
        expectedDueEpochDay: Long,
        nextDueEpochDay: Long,
        transaction: TransactionEntity
    ): Boolean {
        val advanced = advanceDueIfUnchanged(paymentId, expectedDueEpochDay, nextDueEpochDay)
        if (advanced != 1) return false
        insertTransaction(transaction)
        return true
    }

    @Delete
    suspend fun delete(payment: RecurringPaymentEntity)
}
