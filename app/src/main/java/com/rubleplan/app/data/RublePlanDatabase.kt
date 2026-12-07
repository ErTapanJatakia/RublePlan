package com.rubleplan.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [TransactionEntity::class], version = 1, exportSchema = false)
abstract class RublePlanDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile private var instance: RublePlanDatabase? = null

        fun getInstance(context: Context): RublePlanDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RublePlanDatabase::class.java,
                    "rubleplan.db"
                ).build().also { instance = it }
            }
    }
}
