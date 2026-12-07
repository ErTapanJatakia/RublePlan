package com.rubleplan.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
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

    @Delete
    suspend fun delete(payment: RecurringPaymentEntity)
}
