package com.rubleplan.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TransactionEntity::class, BudgetEntity::class, RecurringPaymentEntity::class, SavingsGoalEntity::class],
    version = 2,
    exportSchema = false
)
abstract class RublePlanDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringPaymentDao(): RecurringPaymentDao
    abstract fun savingsGoalDao(): SavingsGoalDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS budgets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, category TEXT NOT NULL, monthKey TEXT NOT NULL, limitMinor INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_budgets_monthKey ON budgets(monthKey)")
                db.execSQL("CREATE TABLE IF NOT EXISTS recurring_payments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, amountMinor INTEGER NOT NULL, category TEXT NOT NULL, frequency TEXT NOT NULL, nextDueEpochDay INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS savings_goals (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, targetMinor INTEGER NOT NULL, savedMinor INTEGER NOT NULL, targetEpochDay INTEGER, createdAtEpochMillis INTEGER NOT NULL)")
            }
        }

        @Volatile private var instance: RublePlanDatabase? = null

        fun getInstance(context: Context): RublePlanDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RublePlanDatabase::class.java,
                    "rubleplan.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
