package com.rubleplan.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<SavingsGoalEntity>>

    @Insert
    suspend fun insert(goal: SavingsGoalEntity)

    @Update
    suspend fun update(goal: SavingsGoalEntity)

    @Query("UPDATE savings_goals SET savedMinor = CASE WHEN :amountMinor > targetMinor - savedMinor THEN targetMinor ELSE savedMinor + :amountMinor END WHERE id = :goalId AND savedMinor >= 0 AND savedMinor < targetMinor AND targetMinor > 0 AND :amountMinor > 0")
    suspend fun addContributionWithinTarget(goalId: Long, amountMinor: Long): Int

    @Delete
    suspend fun delete(goal: SavingsGoalEntity)
}
