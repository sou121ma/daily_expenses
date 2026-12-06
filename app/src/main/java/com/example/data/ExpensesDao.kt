package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpensesDao {
    // --- User Profile ---
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfileOnce(): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfile)

    // --- Expense Months ---
    @Query("SELECT * FROM expense_months ORDER BY year DESC, month DESC")
    fun observeMonths(): Flow<List<ExpenseMonth>>

    @Query("SELECT * FROM expense_months WHERE id = :monthId LIMIT 1")
    suspend fun getMonthById(monthId: String): ExpenseMonth?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonth(month: ExpenseMonth)

    @Query("DELETE FROM expense_months WHERE id = :monthId")
    suspend fun deleteMonthById(monthId: String)

    // --- Expense Entries ---
    @Query("SELECT * FROM expense_entries WHERE monthId = :monthId ORDER BY dayOfMonth ASC")
    fun observeEntriesForMonth(monthId: String): Flow<List<ExpenseEntry>>

    @Query("SELECT * FROM expense_entries WHERE monthId = :monthId ORDER BY dayOfMonth ASC")
    suspend fun getEntriesForMonthOnce(monthId: String): List<ExpenseEntry>

    @Query("SELECT * FROM expense_entries WHERE id = :entryId LIMIT 1")
    suspend fun getEntryById(entryId: String): ExpenseEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: ExpenseEntry)

    @Query("DELETE FROM expense_entries WHERE monthId = :monthId AND dayOfMonth = :dayOfMonth")
    suspend fun deleteEntry(monthId: String, dayOfMonth: Long)
}
