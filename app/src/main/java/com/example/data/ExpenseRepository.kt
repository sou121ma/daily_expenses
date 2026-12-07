package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class ExpenseRepository(
    private val dao: ExpensesDao
) {
    constructor(context: Context) : this(
        ExpensesDatabase.getInstance(context).expensesDao()
    )

    fun observeProfile(): Flow<UserProfile?> = dao.observeProfile()

    fun observeMonths(): Flow<List<ExpenseMonth>> = dao.observeMonths()

    fun observeMonthTotals(): Flow<Map<String, Double>> =
        dao.observeMonthTotals().map { rows ->
            rows.associate { it.monthId to it.totalAmount }
        }

    fun observeEntries(monthId: String): Flow<List<ExpenseEntryWithCustomCosts>> =
        dao.observeEntriesWithCustomCosts(monthId)

    suspend fun saveProfile(
        fullName: String,
        mobileNumber: String
    ): Result<UserProfile> {
        return try {
            val trimmedName = fullName.trim()
            val digitsMobile = mobileNumber.filter { it.isDigit() }
            require(trimmedName.isNotEmpty() && trimmedName.length <= 80) {
                "Please enter your full name."
            }
            require(digitsMobile.length == 10) {
                "Mobile number must be exactly 10 digits."
            }

            val now = System.currentTimeMillis()
            val existing = dao.getProfileOnce()
            val profile = UserProfile(
                id = UserProfile.LOCAL_PROFILE_ID,
                fullName = trimmedName,
                mobileNumber = digitsMobile,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            dao.upsertProfile(profile)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createMonth(
        year: Int,
        month: Int,
        appContext: Context
    ): Result<ExpenseMonth> {
        return try {
            require(year in 2000..2100) { "Year must be between 2000 and 2100." }
            require(month in 1..12) { "Month must be between 1 and 12." }

            val docId = DateAndCurrencyUtils.monthDocId(year, month)
            val existing = dao.getMonthById(docId)
            if (existing != null) {
                val currentEntries = dao.getEntriesWithCustomCostsOnce(docId)
                withContext(Dispatchers.IO) {
                    MonthlyFileExporter.writeMonthlyCsvFile(appContext, existing, currentEntries)
                }
                return Result.success(existing)
            }

            val monthName = DateAndCurrencyUtils.monthName(month)
            val days = DateAndCurrencyUtils.daysInMonth(year, month)
            val fileName = DateAndCurrencyUtils.buildCsvFileName(monthName, year)
            val now = System.currentTimeMillis()

            val createdMonth = ExpenseMonth(
                id = docId,
                year = year.toLong(),
                month = month.toLong(),
                monthName = monthName,
                daysInMonth = days.toLong(),
                fileName = fileName,
                createdAt = now,
                updatedAt = now
            )
            dao.upsertMonth(createdMonth)
            withContext(Dispatchers.IO) {
                MonthlyFileExporter.writeMonthlyCsvFile(appContext, createdMonth, emptyList())
            }
            Result.success(createdMonth)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMonth(
        month: ExpenseMonth,
        appContext: Context
    ): Result<Unit> {
        return try {
            require(month.id.isNotBlank()) { "Month ID cannot be blank." }
            dao.deleteMonthById(month.id)
            withContext(Dispatchers.IO) {
                MonthlyFileExporter.deleteMonthlyCsvFile(appContext, month.fileName)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertEntry(
        month: ExpenseMonth,
        input: ExpenseEntryInput,
        existingEntry: ExpenseEntry?
    ): Result<Unit> {
        return try {
            require(month.id.isNotBlank()) { "Month ID cannot be blank." }
            require(input.dayOfMonth in 1..month.daysInMonth.toInt()) { "Invalid day of month." }
            validateAmount(input.autoAmount, "Auto")
            validateAmount(input.trainAmount, "Train")
            validateAmount(input.metroAmount, "Metro")
            validateAmount(input.tiffinAmount, "Tiffin")
            validateAmount(input.busAmount, "Bus")
            validateAmount(input.launchAmount, "Launch")
            validateAmount(input.extraAmount, "Extra")

            val validatedCustomDrafts = input.customCosts.mapIndexed { idx, cost ->
                val cleanName = cost.name.trim()
                require(cleanName.isNotEmpty() && cleanName.length <= 80) {
                    "Custom cost name cannot be empty."
                }
                validateAmount(cost.amount, cleanName)
                cost.copy(
                    id = cost.id.ifBlank { UUID.randomUUID().toString() },
                    name = cleanName,
                    createdAt = if (cost.createdAt > 0L) cost.createdAt else System.currentTimeMillis() + idx
                )
            }

            val trimmedTag = input.launchTag.trim().take(30)
            val trimmedNote = input.note.trim().take(200)
            val customSum = validatedCustomDrafts.sumOf { it.amount }
            val total = input.autoAmount + input.trainAmount + input.metroAmount +
                input.tiffinAmount + input.busAmount + input.launchAmount +
                input.extraAmount + customSum
            require(!total.isNaN() && !total.isInfinite() && total >= 0.0) {
                "Total amount is invalid."
            }

            val entryId = "${month.id}_${DateAndCurrencyUtils.dayDocId(input.dayOfMonth)}"
            val existing = existingEntry ?: dao.getEntryById(entryId)
            val now = System.currentTimeMillis()
            val entity = ExpenseEntry(
                id = entryId,
                monthId = month.id,
                dayOfMonth = input.dayOfMonth.toLong(),
                autoAmount = input.autoAmount,
                trainAmount = input.trainAmount,
                metroAmount = input.metroAmount,
                tiffinAmount = input.tiffinAmount,
                busAmount = input.busAmount,
                launchAmount = input.launchAmount,
                launchTag = trimmedTag,
                extraAmount = input.extraAmount,
                note = trimmedNote,
                totalAmount = total,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            val customEntities = validatedCustomDrafts.map { draft ->
                CustomCost(
                    id = draft.id,
                    entryId = entryId,
                    monthId = month.id,
                    dayOfMonth = input.dayOfMonth.toLong(),
                    name = draft.name,
                    amount = draft.amount,
                    createdAt = draft.createdAt
                )
            }
            dao.upsertEntryWithCustomCosts(entity, customEntities)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(
        monthId: String,
        dayOfMonth: Int
    ): Result<Unit> {
        return try {
            dao.deleteEntry(monthId, dayOfMonth.toLong())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun buildBackupJson(): Result<String> {
        return try {
            val profile = dao.getProfileOnce()
            val months = dao.getMonthsOnce()
            val allEntries = dao.getAllEntriesWithCustomCostsOnce()
            val entriesByMonth = allEntries.groupBy { it.entry.monthId }
            val json = BackupRestoreManager.serializeBackup(profile, months, entriesByMonth)
            Result.success(json)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreValidatedBackup(
        backup: ValidatedBackup,
        appContext: Context
    ): Result<Unit> {
        return try {
            val oldMonths = dao.getMonthsOnce()
            dao.replaceAllDataAtomically(
                profile = backup.profile,
                months = backup.months,
                entries = backup.entries,
                customCosts = backup.customCosts
            )
            // Keep local YourExpenses CSV folder in sync with restored data
            withContext(Dispatchers.IO) {
                val restoredMonthIds = backup.months.map { it.id }.toSet()
                oldMonths.filter { it.id !in restoredMonthIds }.forEach { removed ->
                    MonthlyFileExporter.deleteMonthlyCsvFile(appContext, removed.fileName)
                }
                val entriesWithCostsByMonth = dao.getAllEntriesWithCustomCostsOnce()
                    .groupBy { it.entry.monthId }
                backup.months.forEach { month ->
                    MonthlyFileExporter.writeMonthlyCsvFile(
                        context = appContext,
                        month = month,
                        entries = entriesWithCostsByMonth[month.id].orEmpty()
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun validateAmount(value: Double, label: String) {
        require(!value.isNaN() && !value.isInfinite() && value >= 0.0 && value <= 1_000_000.0) {
            "$label amount must be between 0 and 1,000,000."
        }
    }
}
