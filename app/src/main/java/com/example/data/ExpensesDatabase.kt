package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfile::class,
        ExpenseMonth::class,
        ExpenseEntry::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ExpensesDatabase : RoomDatabase() {
    abstract fun expensesDao(): ExpensesDao

    companion object {
        @Volatile
        private var INSTANCE: ExpensesDatabase? = null

        fun getInstance(context: Context): ExpensesDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExpensesDatabase::class.java,
                    "your_expenses_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
