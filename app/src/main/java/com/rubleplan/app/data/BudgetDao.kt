package com.rubleplan.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE monthKey = :monthKey ORDER BY category COLLATE NOCASE")
    fun observeMonth(monthKey: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE monthKey = :monthKey ORDER BY id DESC")
    suspend fun findMonth(monthKey: String): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(budget: BudgetEntity)

    @Query("UPDATE budgets SET limitMinor = :limitMinor WHERE id = :id")
    suspend fun updateLimit(id: Long, limitMinor: Long)

    @Transaction
    suspend fun saveOrUpdate(category: String, monthKey: String, limitMinor: Long) {
        val existing = findMonth(monthKey).firstOrNull {
            it.category.trim().equals(category.trim(), ignoreCase = true)
        }
        if (existing == null) {
            insert(BudgetEntity(category = category.trim(), monthKey = monthKey, limitMinor = limitMinor))
        } else {
            updateLimit(existing.id, limitMinor)
        }
    }

    @Delete
    suspend fun delete(budget: BudgetEntity)
}
