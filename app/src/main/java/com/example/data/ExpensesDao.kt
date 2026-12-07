package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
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

    @Query("SELECT * FROM expense_months ORDER BY year DESC, month DESC")
    suspend fun getMonthsOnce(): List<ExpenseMonth>

    @Query("SELECT * FROM expense_months WHERE id = :monthId LIMIT 1")
    suspend fun getMonthById(monthId: String): ExpenseMonth?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonth(month: ExpenseMonth)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonths(months: List<ExpenseMonth>)

    @Query("DELETE FROM expense_months WHERE id = :monthId")
    suspend fun deleteMonthById(monthId: String)

    @Query("DELETE FROM expense_months")
    suspend fun deleteAllMonths()

    // --- Monthly Totals for Dashboard Overview ---
    @Query(
        """
        SELECT
            e.monthId AS monthId,
            COALESCE(
                SUM(
                    e.autoAmount + e.trainAmount + e.metroAmount + e.tiffinAmount +
                    e.busAmount + e.launchAmount + e.extraAmount +
                    COALESCE((SELECT SUM(c.amount) FROM custom_costs c WHERE c.entryId = e.id), 0.0)
                ),
                0.0
            ) AS totalAmount
        FROM expense_entries e
        GROUP BY e.monthId
        """
    )
    fun observeMonthTotals(): Flow<List<MonthTotalRow>>

    // --- Expense Entries + Custom Costs ---
    @Transaction
    @Query("SELECT * FROM expense_entries WHERE monthId = :monthId ORDER BY dayOfMonth ASC")
    fun observeEntriesWithCustomCosts(monthId: String): Flow<List<ExpenseEntryWithCustomCosts>>

    @Transaction
    @Query("SELECT * FROM expense_entries WHERE monthId = :monthId ORDER BY dayOfMonth ASC")
    suspend fun getEntriesWithCustomCostsOnce(monthId: String): List<ExpenseEntryWithCustomCosts>

    @Transaction
    @Query("SELECT * FROM expense_entries ORDER BY monthId ASC, dayOfMonth ASC")
    suspend fun getAllEntriesWithCustomCostsOnce(): List<ExpenseEntryWithCustomCosts>

    @Query("SELECT * FROM expense_entries WHERE id = :entryId LIMIT 1")
    suspend fun getEntryById(entryId: String): ExpenseEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: ExpenseEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<ExpenseEntry>)

    @Query("DELETE FROM expense_entries WHERE monthId = :monthId AND dayOfMonth = :dayOfMonth")
    suspend fun deleteEntry(monthId: String, dayOfMonth: Long)

    // --- Custom Costs ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomCosts(costs: List<CustomCost>)

    @Query("DELETE FROM custom_costs WHERE entryId = :entryId")
    suspend fun deleteCustomCostsForEntry(entryId: String)

    @Transaction
    suspend fun upsertEntryWithCustomCosts(entry: ExpenseEntry, customCosts: List<CustomCost>) {
        upsertEntry(entry)
        deleteCustomCostsForEntry(entry.id)
        if (customCosts.isNotEmpty()) {
            upsertCustomCosts(customCosts)
        }
    }

    @Transaction
    suspend fun replaceAllDataAtomically(
        profile: UserProfile?,
        months: List<ExpenseMonth>,
        entries: List<ExpenseEntry>,
        customCosts: List<CustomCost>
    ) {
        deleteAllMonths() // Cascades to expense_entries and custom_costs
        if (profile != null) {
            upsertProfile(profile)
        }
        if (months.isNotEmpty()) {
            upsertMonths(months)
        }
        if (entries.isNotEmpty()) {
            upsertEntries(entries)
        }
        if (customCosts.isNotEmpty()) {
            upsertCustomCosts(customCosts)
        }
    }
}
