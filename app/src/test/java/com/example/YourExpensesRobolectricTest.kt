package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupRestoreManager
import com.example.data.CustomCostDraft
import com.example.data.DateAndCurrencyUtils
import com.example.data.ExpenseEntryInput
import com.example.data.ExpenseRepository
import com.example.data.ExpensesDatabase
import com.example.data.MonthTotals
import com.example.data.MonthlyFileExporter
import com.example.data.StorageCacheManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YourExpensesRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: ExpensesDatabase
    private lateinit var repository: ExpenseRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ExpensesDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ExpenseRepository(db.expensesDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `add edit delete multiple custom costs and verify daily and monthly totals`() = runTest {
        val decMonth = repository.createMonth(2026, 12, context).getOrThrow()

        // Base categories: 40 + 20 + 30 + 50 + 20 + 0 + 10 = 170
        // Custom costs: Medicine 50 + Stationery 30 + Mobile Recharge 199 + Other 100 = 379
        // Expected Daily Total = 549
        val med = CustomCostDraft(id = "c1", name = "Medicine", amount = 50.0, createdAt = 1L)
        val stat = CustomCostDraft(id = "c2", name = "Stationery", amount = 30.0, createdAt = 2L)
        val recharge = CustomCostDraft(id = "c3", name = "Mobile Recharge", amount = 199.0, createdAt = 3L)
        val other = CustomCostDraft(id = "c4", name = "Other", amount = 100.0, createdAt = 4L)

        val addInput = ExpenseEntryInput(
            dayOfMonth = 7,
            autoAmount = 40.0,
            trainAmount = 20.0,
            metroAmount = 30.0,
            tiffinAmount = 50.0,
            busAmount = 20.0,
            launchAmount = 0.0,
            launchTag = "",
            extraAmount = 10.0,
            customCosts = listOf(med, stat, recharge, other),
            note = "Office duty"
        )
        assertTrue(repository.upsertEntry(decMonth, addInput, null).isSuccess)

        val entriesAfterAdd = repository.observeEntries(decMonth.id).first()
        assertEquals(1, entriesAfterAdd.size)
        val day7 = entriesAfterAdd.first()
        assertEquals(4, day7.sortedCustomCosts.size)
        assertEquals(379.0, day7.customCostsTotal, 0.001)
        assertEquals(549.0, day7.computedTotal(), 0.001)

        val monthTotalsAfterAdd = repository.observeMonthTotals().first()
        assertEquals(549.0, monthTotalsAfterAdd[decMonth.id] ?: 0.0, 0.001)

        // Edit Medicine (50 -> 75) and Delete Stationery (30)
        // New custom total = 75 + 199 + 100 = 374; New daily total = 170 + 374 = 544
        val editInput = addInput.copy(
            customCosts = listOf(
                med.copy(amount = 75.0),
                recharge,
                other
            )
        )
        assertTrue(repository.upsertEntry(decMonth, editInput, day7.entry).isSuccess)

        val entriesAfterEdit = repository.observeEntries(decMonth.id).first()
        val updatedDay7 = entriesAfterEdit.first()
        assertEquals(3, updatedDay7.sortedCustomCosts.size)
        assertEquals("Medicine", updatedDay7.sortedCustomCosts[0].name)
        assertEquals(75.0, updatedDay7.sortedCustomCosts[0].amount, 0.001)
        assertEquals(374.0, updatedDay7.customCostsTotal, 0.001)
        assertEquals(544.0, updatedDay7.computedTotal(), 0.001)

        val agg = MonthTotals.fromEntries(entriesAfterEdit)
        assertEquals(374.0, agg.customTotal, 0.001)
        assertEquals(544.0, agg.grandTotal, 0.001)

        val monthTotalsAfterEdit = repository.observeMonthTotals().first()
        assertEquals(544.0, monthTotalsAfterEdit[decMonth.id] ?: 0.0, 0.001)

        // Delete entry cascades and deletes all custom costs
        assertTrue(repository.deleteEntry(decMonth.id, 7).isSuccess)
        assertTrue(repository.observeEntries(decMonth.id).first().isEmpty())
    }

    @Test
    fun `backup and atomic restore preserve profile months entries notes and custom costs while rejecting corrupted files`() = runTest {
        repository.saveProfile("Soumajit Maity", "7585081578").getOrThrow()
        val nov = repository.createMonth(2026, 11, context).getOrThrow()
        val dec = repository.createMonth(2026, 12, context).getOrThrow()

        repository.upsertEntry(
            nov,
            ExpenseEntryInput(
                dayOfMonth = 15,
                autoAmount = 30.0,
                trainAmount = 15.0,
                metroAmount = 0.0,
                tiffinAmount = 40.0,
                busAmount = 0.0,
                launchAmount = 0.0,
                launchTag = "Bank",
                extraAmount = 0.0,
                customCosts = listOf(
                    CustomCostDraft(id = "nov_c1", name = "Book", amount = 120.0, createdAt = 10L)
                ),
                note = "November client visit"
            ),
            null
        ).getOrThrow()

        repository.upsertEntry(
            dec,
            ExpenseEntryInput(
                dayOfMonth = 7,
                autoAmount = 40.0,
                trainAmount = 20.0,
                metroAmount = 30.0,
                tiffinAmount = 50.0,
                busAmount = 20.0,
                launchAmount = 0.0,
                launchTag = "",
                extraAmount = 10.0,
                customCosts = listOf(
                    CustomCostDraft(id = "dec_c1", name = "Medicine", amount = 50.0, createdAt = 20L),
                    CustomCostDraft(id = "dec_c2", name = "Stationery", amount = 30.0, createdAt = 21L)
                ),
                note = "December duty"
            ),
            null
        ).getOrThrow()

        // Create JSON backup
        val backupJson = repository.buildBackupJson().getOrThrow()

        // Reject corrupted backups cleanly
        assertTrue(BackupRestoreManager.parseAndValidateBackup("").isFailure)
        assertTrue(BackupRestoreManager.parseAndValidateBackup("{not-json").isFailure)
        assertTrue(BackupRestoreManager.parseAndValidateBackup("""{"appName":"OtherApp","backupVersion":1,"months":[]}""").isFailure)
        assertTrue(
            BackupRestoreManager.parseAndValidateBackup(
                backupJson.replace("\"amount\": 50", "\"amount\": -10")
            ).isFailure
        )

        // Mutate database to simulate fresh/different state before restore
        repository.deleteMonth(nov, context).getOrThrow()
        repository.deleteMonth(dec, context).getOrThrow()
        repository.saveProfile("Other User", "9999999999").getOrThrow()
        assertTrue(repository.observeMonths().first().isEmpty())

        // Validate & restore backup atomically
        val validated = BackupRestoreManager.parseAndValidateBackup(backupJson).getOrThrow()
        assertEquals(2, validated.monthCount)
        assertEquals(2, validated.entryCount)
        assertEquals(3, validated.customCostCount)

        repository.restoreValidatedBackup(validated, context).getOrThrow()

        val restoredProfile = repository.observeProfile().first()
        assertNotNull(restoredProfile)
        assertEquals("Soumajit Maity", restoredProfile?.fullName)
        assertEquals("7585081578", restoredProfile?.mobileNumber)

        val restoredMonths = repository.observeMonths().first()
        assertEquals(2, restoredMonths.size)

        val restoredDecEntries = repository.observeEntries("2026-12").first()
        assertEquals(1, restoredDecEntries.size)
        assertEquals("December duty", restoredDecEntries[0].entry.note)
        assertEquals(2, restoredDecEntries[0].sortedCustomCosts.size)
        assertEquals("Medicine", restoredDecEntries[0].sortedCustomCosts[0].name)
        assertEquals(50.0, restoredDecEntries[0].sortedCustomCosts[0].amount, 0.001)
        assertEquals("Stationery", restoredDecEntries[0].sortedCustomCosts[1].name)
        assertEquals(30.0, restoredDecEntries[0].sortedCustomCosts[1].amount, 0.001)
        assertEquals(250.0, restoredDecEntries[0].computedTotal(), 0.001)

        val totals = repository.observeMonthTotals().first()
        assertEquals(205.0, totals["2026-11"] ?: 0.0, 0.001)
        assertEquals(250.0, totals["2026-12"] ?: 0.0, 0.001)
    }

    @Test
    fun `previous month rollover csv export and safe cache clearing preserve permanent expense files`() = runTest {
        // Year boundary rollover check
        val prevJan = DateAndCurrencyUtils.previousMonthOf(2026, 1)
        assertEquals(2025, prevJan.year)
        assertEquals(12, prevJan.month)
        assertEquals("2025-12", prevJan.monthId)

        val prevDec = DateAndCurrencyUtils.previousMonthOf(2026, 12)
        assertEquals(2026, prevDec.year)
        assertEquals(11, prevDec.month)
        assertEquals("2026-11", prevDec.monthId)

        // Create month + entry with custom costs and export CSV + PDF
        val dec = repository.createMonth(2026, 12, context).getOrThrow()
        repository.upsertEntry(
            dec,
            ExpenseEntryInput(
                dayOfMonth = 7,
                autoAmount = 40.0,
                trainAmount = 0.0,
                metroAmount = 0.0,
                tiffinAmount = 0.0,
                busAmount = 0.0,
                launchAmount = 0.0,
                launchTag = "",
                extraAmount = 0.0,
                customCosts = listOf(CustomCostDraft(name = "Medicine", amount = 50.0)),
                note = ""
            ),
            null
        ).getOrThrow()
        val entries = repository.observeEntries(dec.id).first()

        val csvFile = MonthlyFileExporter.writeMonthlyCsvFile(context, dec, entries)
        val csvText = csvFile.readText()
        assertTrue(csvText.contains("Medicine: 50"))
        assertTrue(csvText.contains("90"))

        // Create a temporary exported PDF file in cacheDir/exports and a sample cache file
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val tempPdfFile = File(exportsDir, "December_2026_Expenses.pdf").apply {
            writeBytes(ByteArray(4096) { 2 })
        }
        val cacheFile = File(context.cacheDir, "sample_cache.dat").apply {
            writeBytes(ByteArray(2048) { 1 })
        }

        val beforeClear = StorageCacheManager.calculateStorage(context)
        assertTrue(beforeClear.tempFilesBytes >= 4096L)
        assertTrue(beforeClear.cacheFilesBytes >= 2048L)
        assertTrue(beforeClear.totalClearableBytes == beforeClear.tempFilesBytes + beforeClear.cacheFilesBytes)

        val clearResult = StorageCacheManager.clearTempAndCache(context)
        assertEquals(0, clearResult.failedFiles)
        assertTrue(clearResult.clearedBytes >= 6144L)
        assertFalse(cacheFile.exists())
        assertFalse(tempPdfFile.exists())
        assertEquals(0L, clearResult.remaining.totalClearableBytes)

        // Permanent CSV file in filesDir/YourExpenses MUST remain untouched
        assertTrue(csvFile.exists())
        assertTrue(csvFile.readText().contains("Medicine: 50"))
    }

    @Test
    fun `room migration 1 to 2 preserves existing v1 profile months and entries`() = runTest {
        val dbName = "migration_test_v1_to_v2.db"
        context.deleteDatabase(dbName)

        // Create a v1 SQLite database matching the exact Room v1 schema
        val rawDb = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `user_profile` (
                `id` INTEGER NOT NULL,
                `fullName` TEXT NOT NULL,
                `mobileNumber` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `expense_months` (
                `id` TEXT NOT NULL,
                `year` INTEGER NOT NULL,
                `month` INTEGER NOT NULL,
                `monthName` TEXT NOT NULL,
                `daysInMonth` INTEGER NOT NULL,
                `fileName` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `expense_entries` (
                `id` TEXT NOT NULL,
                `monthId` TEXT NOT NULL,
                `dayOfMonth` INTEGER NOT NULL,
                `autoAmount` REAL NOT NULL,
                `trainAmount` REAL NOT NULL,
                `metroAmount` REAL NOT NULL,
                `tiffinAmount` REAL NOT NULL,
                `busAmount` REAL NOT NULL,
                `launchAmount` REAL NOT NULL,
                `launchTag` TEXT NOT NULL,
                `extraAmount` REAL NOT NULL,
                `note` TEXT NOT NULL,
                `totalAmount` REAL NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`monthId`) REFERENCES `expense_months`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_expense_entries_monthId` ON `expense_entries` (`monthId`)"
        )
        rawDb.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_expense_entries_monthId_dayOfMonth` ON `expense_entries` (`monthId`, `dayOfMonth`)"
        )
        rawDb.execSQL(
            "INSERT INTO `user_profile` VALUES (1, 'Soumajit Maity', '7585081578', 100, 100)"
        )
        rawDb.execSQL(
            "INSERT INTO `expense_months` VALUES ('2026-11', 2026, 11, 'November', 30, 'November_2026_Expenses.csv', 100, 100)"
        )
        rawDb.execSQL(
            "INSERT INTO `expense_entries` VALUES ('2026-11_05', '2026-11', 5, 40.0, 20.0, 0.0, 30.0, 10.0, 0.0, '', 0.0, 'Existing v1 note', 100.0, 100, 100)"
        )
        rawDb.version = 1
        rawDb.close()

        val migratedDb = Room.databaseBuilder(context, ExpensesDatabase::class.java, dbName)
            .addMigrations(ExpensesDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val migratedRepo = ExpenseRepository(migratedDb.expensesDao())
            val profile = migratedRepo.observeProfile().first()
            assertEquals("Soumajit Maity", profile?.fullName)
            assertEquals("7585081578", profile?.mobileNumber)

            val entries = migratedRepo.observeEntries("2026-11").first()
            assertEquals(1, entries.size)
            assertEquals("Existing v1 note", entries[0].entry.note)
            assertEquals(100.0, entries[0].computedTotal(), 0.001)
            assertTrue(entries[0].sortedCustomCosts.isEmpty())

            // Verify custom costs can now be attached to migrated entry
            val novMonth = migratedRepo.observeMonths().first().first()
            migratedRepo.upsertEntry(
                novMonth,
                ExpenseEntryInput(
                    dayOfMonth = 5,
                    autoAmount = 40.0,
                    trainAmount = 20.0,
                    metroAmount = 0.0,
                    tiffinAmount = 30.0,
                    busAmount = 10.0,
                    launchAmount = 0.0,
                    launchTag = "",
                    extraAmount = 0.0,
                    customCosts = listOf(CustomCostDraft(name = "Medicine", amount = 50.0)),
                    note = "Existing v1 note"
                ),
                entries[0].entry
            ).getOrThrow()

            val updatedTotals = migratedRepo.observeMonthTotals().first()
            assertEquals(150.0, updatedTotals["2026-11"] ?: 0.0, 0.001)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `exported pdf manager creates unique filenames survives cache clear and deletes only selected pdf`() = runTest {
        val pdfDir = com.example.data.ExportedPdfManager.getExportedPdfsDirectory(context)
        pdfDir.listFiles()?.forEach { it.delete() }

        // Create monthly record to verify PDF deletion never touches database records
        val dec = repository.createMonth(2026, 12, context).getOrThrow()
        repository.upsertEntry(
            dec,
            ExpenseEntryInput(
                dayOfMonth = 7,
                autoAmount = 40.0,
                trainAmount = 20.0,
                metroAmount = 0.0,
                tiffinAmount = 0.0,
                busAmount = 0.0,
                launchAmount = 0.0,
                launchTag = "",
                extraAmount = 0.0,
                customCosts = listOf(CustomCostDraft(name = "Medicine", amount = 50.0)),
                note = "Client visit"
            ),
            null
        ).getOrThrow()

        // First export -> December_2026_Expense_Report.pdf
        val pdf1 = com.example.data.ExportedPdfManager.buildUniquePdfFile(context, "December", 2026)
        assertEquals("December_2026_Expense_Report.pdf", pdf1.name)
        pdf1.writeBytes(ByteArray(1536) { 7 })

        // Second export for same month -> December_2026_Expense_Report_02.pdf (does not overwrite first)
        val pdf2 = com.example.data.ExportedPdfManager.buildUniquePdfFile(context, "December", 2026)
        assertEquals("December_2026_Expense_Report_02.pdf", pdf2.name)
        pdf2.writeBytes(ByteArray(2048) { 8 })

        // Third export for same month -> December_2026_Expense_Report_03.pdf
        val pdf3 = com.example.data.ExportedPdfManager.buildUniquePdfFile(context, "December", 2026)
        assertEquals("December_2026_Expense_Report_03.pdf", pdf3.name)
        pdf3.writeBytes(ByteArray(2560) { 9 })

        val listedBeforeCacheClear = com.example.data.ExportedPdfManager.listExportedPdfs(context)
        assertEquals(3, listedBeforeCacheClear.size)
        assertTrue(listedBeforeCacheClear.all { it.monthYearLabel == "December 2026" })
        assertTrue(listedBeforeCacheClear.all { it.exportDateFormatted.isNotBlank() })

        // Clearing temp & cache MUST NOT delete exported PDFs
        val cacheDummy = File(context.cacheDir, "dummy_cache.bin").apply { writeBytes(ByteArray(512) { 1 }) }
        StorageCacheManager.clearTempAndCache(context)
        assertFalse(cacheDummy.exists())
        assertEquals(3, com.example.data.ExportedPdfManager.listExportedPdfs(context).size)
        assertTrue(pdf1.exists() && pdf2.exists() && pdf3.exists())

        // Deleting one PDF deletes ONLY that file and never touches expense records
        val targetItem = listedBeforeCacheClear.first { it.fileName == "December_2026_Expense_Report_02.pdf" }
        assertTrue(com.example.data.ExportedPdfManager.deletePdf(context, targetItem).isSuccess)
        assertFalse(pdf2.exists())
        assertTrue(pdf1.exists() && pdf3.exists())
        assertEquals(2, com.example.data.ExportedPdfManager.listExportedPdfs(context).size)

        // Attempting to delete already-deleted PDF fails gracefully
        assertTrue(com.example.data.ExportedPdfManager.deletePdf(context, targetItem).isFailure)

        // Original expense records remain completely untouched
        val entriesStillPresent = repository.observeEntries(dec.id).first()
        assertEquals(1, entriesStillPresent.size)
        assertEquals(110.0, entriesStillPresent.first().computedTotal(), 0.001)

        // Cleanup test files
        pdf1.delete()
        pdf3.delete()
    }
}
