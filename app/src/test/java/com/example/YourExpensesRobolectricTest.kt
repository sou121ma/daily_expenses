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
import com.example.data.ExportedPdfManager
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
    fun `app version metadata is updated to version V2_0`() {
        assertEquals("V2.0", BuildConfig.VERSION_NAME)
        assertEquals(3, BuildConfig.VERSION_CODE)
    }

    @Test
    fun `first time instructions appear only when zero months exist and hide after month creation or restore`() = runTest {
        repository.saveProfile("Soumajit Maity", "7585081578").getOrThrow()

        // Newly registered user with zero months -> show first-time instructions
        val initialMonths = repository.observeMonths().first()
        assertTrue(com.example.ui.components.shouldShowFirstTimeInstructions(initialMonths.size))

        // Creating a month immediately hides instructions
        val dec = repository.createMonth(2026, 12, context).getOrThrow()
        val afterCreate = repository.observeMonths().first()
        assertFalse(com.example.ui.components.shouldShowFirstTimeInstructions(afterCreate.size))

        // Verify website URL constants match configured Modern & Classic endpoints
        assertEquals("https://sou121ma.thsite.top/your_expence2", com.example.ui.components.WebsiteUrls.MODERN_VIEW)
        assertEquals("https://sou121ma.thsite.top/your_expence2/admin", com.example.ui.components.WebsiteUrls.MODERN_ADMIN)
        assertEquals("https://sou121ma.thsite.top/your_expence", com.example.ui.components.WebsiteUrls.CLASSIC_VIEW)
        assertEquals("https://sou121ma.thsite.top/your_expence/admin", com.example.ui.components.WebsiteUrls.CLASSIC_ADMIN)

        // Delete month -> zero months again -> instructions re-eligible until restored
        repository.deleteMonth(dec, context).getOrThrow()
        assertTrue(com.example.ui.components.shouldShowFirstTimeInstructions(repository.observeMonths().first().size))
    }

    @Test
    fun `add edit delete multiple custom costs and lunch field verify daily and monthly totals`() = runTest {
        val decMonth = repository.createMonth(2026, 12, context).getOrThrow()

        // Base categories: Auto 40 + Train 20 + Metro 30 + Tiffin 50 + Bus 20 + Lunch 60 = 220
        // Custom costs: Medicine 50 + Stationery 30 + Mobile Recharge 199 + Other 100 = 379
        // Expected Daily Total = 599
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
            lunchAmount = 60.0,
            customCosts = listOf(med, stat, recharge, other),
            note = "Office duty"
        )
        assertTrue(repository.upsertEntry(decMonth, addInput, null).isSuccess)

        val entriesAfterAdd = repository.observeEntries(decMonth.id).first()
        assertEquals(1, entriesAfterAdd.size)
        val day7 = entriesAfterAdd.first()
        assertEquals(60.0, day7.entry.lunchAmount, 0.001)
        assertEquals(4, day7.sortedCustomCosts.size)
        assertEquals(379.0, day7.customCostsTotal, 0.001)
        assertEquals(599.0, day7.computedTotal(), 0.001)

        val monthTotalsAfterAdd = repository.observeMonthTotals().first()
        assertEquals(599.0, monthTotalsAfterAdd[decMonth.id] ?: 0.0, 0.001)

        // Edit Medicine (50 -> 75) and Delete Stationery (30)
        // New custom total = 75 + 199 + 100 = 374; New daily total = 220 + 374 = 594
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
        assertEquals(594.0, updatedDay7.computedTotal(), 0.001)

        val agg = MonthTotals.fromEntries(entriesAfterEdit)
        assertEquals(60.0, agg.lunchTotal, 0.001)
        assertEquals(374.0, agg.customTotal, 0.001)
        assertEquals(594.0, agg.grandTotal, 0.001)

        val monthTotalsAfterEdit = repository.observeMonthTotals().first()
        assertEquals(594.0, monthTotalsAfterEdit[decMonth.id] ?: 0.0, 0.001)

        // Delete entry cascades and deletes all custom costs
        assertTrue(repository.deleteEntry(decMonth.id, 7).isSuccess)
        assertTrue(repository.observeEntries(decMonth.id).first().isEmpty())
    }

    @Test
    fun `backup and atomic restore preserve profile months entries lunch notes custom costs and omit legacy keys`() = runTest {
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
                lunchAmount = 55.0,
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
                lunchAmount = 45.0,
                customCosts = listOf(
                    CustomCostDraft(id = "dec_c1", name = "Medicine", amount = 50.0, createdAt = 20L),
                    CustomCostDraft(id = "dec_c2", name = "Stationery", amount = 30.0, createdAt = 21L)
                ),
                note = "December duty"
            ),
            null
        ).getOrThrow()

        // Create v1.1 JSON backup and verify schema
        val backupJson = repository.buildBackupJson().getOrThrow()
        assertTrue(backupJson.contains("\"appVersion\": \"1.1\""))
        assertTrue(backupJson.contains("\"lunchAmount\""))
        assertFalse(backupJson.contains("\"extraAmount\""))
        assertFalse(backupJson.contains("\"launchAmount\""))
        assertFalse(backupJson.contains("\"launchTag\""))

        // Reject corrupted backups cleanly
        assertTrue(BackupRestoreManager.parseAndValidateBackup("").isFailure)
        assertTrue(BackupRestoreManager.parseAndValidateBackup("{not-json").isFailure)
        assertTrue(BackupRestoreManager.parseAndValidateBackup("""{"appName":"OtherApp","backupVersion":1,"months":[]}""").isFailure)
        assertTrue(
            BackupRestoreManager.parseAndValidateBackup(
                backupJson.replace("\"amount\": 50", "\"amount\": -10")
            ).isFailure
        )

        // Mutate database and add an unrelated month (Oct 2026) before restore
        repository.deleteMonth(nov, context).getOrThrow()
        repository.deleteMonth(dec, context).getOrThrow()
        val oct = repository.createMonth(2026, 10, context).getOrThrow()
        repository.upsertEntry(
            oct,
            ExpenseEntryInput(
                dayOfMonth = 1,
                autoAmount = 25.0,
                trainAmount = 0.0,
                metroAmount = 0.0,
                tiffinAmount = 0.0,
                busAmount = 0.0,
                lunchAmount = 0.0,
                customCosts = emptyList(),
                note = ""
            ),
            null
        ).getOrThrow()
        repository.saveProfile("Other User", "9999999999").getOrThrow()

        // Validate & restore backup atomically without wiping unrelated October month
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
        assertEquals(3, restoredMonths.size)

        val restoredDecEntries = repository.observeEntries("2026-12").first()
        assertEquals(1, restoredDecEntries.size)
        assertEquals("December duty", restoredDecEntries[0].entry.note)
        assertEquals(45.0, restoredDecEntries[0].entry.lunchAmount, 0.001)
        assertEquals(2, restoredDecEntries[0].sortedCustomCosts.size)
        assertEquals("Medicine", restoredDecEntries[0].sortedCustomCosts[0].name)
        assertEquals(50.0, restoredDecEntries[0].sortedCustomCosts[0].amount, 0.001)
        assertEquals("Stationery", restoredDecEntries[0].sortedCustomCosts[1].name)
        assertEquals(30.0, restoredDecEntries[0].sortedCustomCosts[1].amount, 0.001)
        assertEquals(285.0, restoredDecEntries[0].computedTotal(), 0.001)

        val totals = repository.observeMonthTotals().first()
        assertEquals(25.0, totals["2026-10"] ?: 0.0, 0.001)
        assertEquals(260.0, totals["2026-11"] ?: 0.0, 0.001)
        assertEquals(285.0, totals["2026-12"] ?: 0.0, 0.001)
    }

    @Test
    fun `legacy v1_0 json backup migrates launchAmount and non-zero extraAmount without duplicates on re-import`() = runTest {
        val legacyV1Json = """
            {
              "appName": "Your Expenses",
              "backupVersion": 1,
              "exportedAt": 1765000000000,
              "profile": {
                "fullName": "Soumajit Maity",
                "mobileNumber": "7585081578",
                "createdAt": 1000,
                "updatedAt": 2000
              },
              "months": [
                {
                  "id": "2026-12",
                  "year": 2026,
                  "month": 12,
                  "monthName": "December",
                  "daysInMonth": 31,
                  "fileName": "December_2026_Expenses.csv",
                  "createdAt": 1000,
                  "updatedAt": 2000,
                  "entries": [
                    {
                      "id": "2026-12_05",
                      "dayOfMonth": 5,
                      "autoAmount": 40,
                      "trainAmount": 20,
                      "metroAmount": 0,
                      "tiffinAmount": 30,
                      "busAmount": 10,
                      "launchAmount": 60,
                      "launchTag": "",
                      "extraAmount": 30,
                      "note": "Legacy day with extra",
                      "totalAmount": 240,
                      "createdAt": 1000,
                      "updatedAt": 2000,
                      "customCosts": [
                        {
                          "id": "c_med",
                          "name": "Medicine",
                          "amount": 50,
                          "createdAt": 1500
                        }
                      ]
                    },
                    {
                      "id": "2026-12_06",
                      "dayOfMonth": 6,
                      "autoAmount": 20,
                      "trainAmount": 0,
                      "metroAmount": 0,
                      "tiffinAmount": 0,
                      "busAmount": 0,
                      "launchAmount": 0,
                      "launchTag": "Bank",
                      "extraAmount": 0,
                      "note": "Bank lunch day",
                      "totalAmount": 20,
                      "createdAt": 1000,
                      "updatedAt": 2000,
                      "customCosts": []
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        // First import of legacy v1.0 backup
        val parsed1 = BackupRestoreManager.parseAndValidateBackup(legacyV1Json).getOrThrow()
        assertEquals(2, parsed1.entryCount)
        assertEquals(2, parsed1.customCostCount) // Medicine + migrated Extra
        repository.restoreValidatedBackup(parsed1, context).getOrThrow()

        // Second import of exact same legacy v1.0 backup (idempotency check)
        val parsed2 = BackupRestoreManager.parseAndValidateBackup(legacyV1Json).getOrThrow()
        repository.restoreValidatedBackup(parsed2, context).getOrThrow()

        val entries = repository.observeEntries("2026-12").first()
        assertEquals(2, entries.size)

        val day5 = entries.first { it.entry.dayOfMonth == 5L }
        assertEquals(60.0, day5.entry.lunchAmount, 0.001)
        assertEquals(2, day5.sortedCustomCosts.size) // No duplicates!
        assertEquals("Medicine", day5.sortedCustomCosts[0].name)
        assertEquals(50.0, day5.sortedCustomCosts[0].amount, 0.001)
        assertEquals("Extra", day5.sortedCustomCosts[1].name)
        assertEquals(30.0, day5.sortedCustomCosts[1].amount, 0.001)
        assertEquals(240.0, day5.computedTotal(), 0.001)

        val day6 = entries.first { it.entry.dayOfMonth == 6L }
        assertEquals(0.0, day6.entry.lunchAmount, 0.001)
        assertTrue(day6.sortedCustomCosts.isEmpty()) // Bank tag dropped, zero extra NOT migrated
        assertEquals(20.0, day6.computedTotal(), 0.001)

        val monthTotals = repository.observeMonthTotals().first()
        assertEquals(260.0, monthTotals["2026-12"] ?: 0.0, 0.001)
    }

    @Test
    fun `previous month rollover csv export uses lunch header and safe cache clearing preserves permanent files`() = runTest {
        val prevJan = DateAndCurrencyUtils.previousMonthOf(2026, 1)
        assertEquals(2025, prevJan.year)
        assertEquals(12, prevJan.month)
        assertEquals("2025-12", prevJan.monthId)

        val prevDec = DateAndCurrencyUtils.previousMonthOf(2026, 12)
        assertEquals(2026, prevDec.year)
        assertEquals(11, prevDec.month)
        assertEquals("2026-11", prevDec.monthId)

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
                lunchAmount = 70.0,
                customCosts = listOf(CustomCostDraft(name = "Medicine", amount = 50.0)),
                note = ""
            ),
            null
        ).getOrThrow()
        val entries = repository.observeEntries(dec.id).first()

        val csvFile = MonthlyFileExporter.writeMonthlyCsvFile(context, dec, entries)
        val csvText = csvFile.readText()
        val headerLine = csvText.lines().first()
        assertTrue(headerLine.contains("Lunch"))
        assertFalse(headerLine.contains("Launch"))
        assertFalse(headerLine.contains("Extra"))
        assertTrue(csvText.contains("Medicine: 50"))
        assertTrue(csvText.contains("160"))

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

        assertTrue(csvFile.exists())
        assertTrue(csvFile.readText().contains("Medicine: 50"))
    }

    @Test
    fun `room migration 1 to 3 preserves v1 profile months and migrates extra and launch to v3`() = runTest {
        val dbName = "migration_test_v1_to_v3.db"
        context.deleteDatabase(dbName)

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
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_entries_monthId` ON `expense_entries` (`monthId`)")
        rawDb.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_expense_entries_monthId_dayOfMonth` ON `expense_entries` (`monthId`, `dayOfMonth`)")
        rawDb.execSQL("INSERT INTO `user_profile` VALUES (1, 'Soumajit Maity', '7585081578', 100, 100)")
        rawDb.execSQL("INSERT INTO `expense_months` VALUES ('2026-11', 2026, 11, 'November', 30, 'November_2026_Expenses.csv', 100, 100)")
        rawDb.execSQL(
            "INSERT INTO `expense_entries` VALUES ('2026-11_05', '2026-11', 5, 40.0, 20.0, 0.0, 30.0, 10.0, 50.0, '', 25.0, 'Existing v1 note', 175.0, 100, 100)"
        )
        rawDb.version = 1
        rawDb.close()

        val migratedDb = Room.databaseBuilder(context, ExpensesDatabase::class.java, dbName)
            .addMigrations(ExpensesDatabase.MIGRATION_1_2, ExpensesDatabase.MIGRATION_2_3)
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
            assertEquals(50.0, entries[0].entry.lunchAmount, 0.001)
            assertEquals(1, entries[0].sortedCustomCosts.size)
            assertEquals("Extra", entries[0].sortedCustomCosts[0].name)
            assertEquals(25.0, entries[0].sortedCustomCosts[0].amount, 0.001)
            assertEquals(175.0, entries[0].computedTotal(), 0.001)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `room migration 2 to 3 appends non-zero extra to existing custom costs migrates launch and drops bank tag`() = runTest {
        val dbName = "migration_test_v2_to_v3.db"
        context.deleteDatabase(dbName)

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
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_entries_monthId` ON `expense_entries` (`monthId`)")
        rawDb.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_expense_entries_monthId_dayOfMonth` ON `expense_entries` (`monthId`, `dayOfMonth`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `custom_costs` (
                `id` TEXT NOT NULL,
                `entryId` TEXT NOT NULL,
                `monthId` TEXT NOT NULL,
                `dayOfMonth` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `amount` REAL NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`entryId`) REFERENCES `expense_entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_costs_entryId` ON `custom_costs` (`entryId`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_costs_monthId` ON `custom_costs` (`monthId`)")

        rawDb.execSQL("INSERT INTO `user_profile` VALUES (1, 'Soumajit Maity', '7585081578', 100, 100)")
        rawDb.execSQL("INSERT INTO `expense_months` VALUES ('2026-12', 2026, 12, 'December', 31, 'December_2026_Expenses.csv', 100, 100)")
        // Day 1: Auto 40 + Launch 60 + Extra 30 + existing CustomCost Medicine 50 = 180
        rawDb.execSQL(
            "INSERT INTO `expense_entries` VALUES ('2026-12_01', '2026-12', 1, 40.0, 0.0, 0.0, 0.0, 0.0, 60.0, '', 30.0, 'Day 1 note', 180.0, 100, 200)"
        )
        rawDb.execSQL(
            "INSERT INTO `custom_costs` VALUES ('cc_med', '2026-12_01', '2026-12', 1, 'Medicine', 50.0, 150)"
        )
        // Day 2: Auto 20 + Bank launchTag (0 cash) + Extra 0 = 20
        rawDb.execSQL(
            "INSERT INTO `expense_entries` VALUES ('2026-12_02', '2026-12', 2, 20.0, 0.0, 0.0, 0.0, 0.0, 0.0, 'Bank', 0.0, 'Bank day', 20.0, 100, 200)"
        )
        rawDb.version = 2
        rawDb.close()

        val migratedDb = Room.databaseBuilder(context, ExpensesDatabase::class.java, dbName)
            .addMigrations(ExpensesDatabase.MIGRATION_1_2, ExpensesDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val migratedRepo = ExpenseRepository(migratedDb.expensesDao())
            val entries = migratedRepo.observeEntries("2026-12").first()
            assertEquals(2, entries.size)

            val day1 = entries.first { it.entry.dayOfMonth == 1L }
            assertEquals(60.0, day1.entry.lunchAmount, 0.001)
            assertEquals(2, day1.sortedCustomCosts.size)
            assertEquals("Medicine", day1.sortedCustomCosts[0].name)
            assertEquals(50.0, day1.sortedCustomCosts[0].amount, 0.001)
            assertEquals("Extra", day1.sortedCustomCosts[1].name)
            assertEquals(30.0, day1.sortedCustomCosts[1].amount, 0.001)
            assertEquals(180.0, day1.computedTotal(), 0.001)

            val day2 = entries.first { it.entry.dayOfMonth == 2L }
            assertEquals(0.0, day2.entry.lunchAmount, 0.001)
            assertTrue(day2.sortedCustomCosts.isEmpty())
            assertEquals(20.0, day2.computedTotal(), 0.001)

            val totals = migratedRepo.observeMonthTotals().first()
            assertEquals(200.0, totals["2026-12"] ?: 0.0, 0.001)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `exported pdf manager creates unique filenames survives cache clear and deletes only selected pdf`() = runTest {
        val pdfDir = ExportedPdfManager.getExportedPdfsDirectory(context)
        pdfDir.listFiles()?.forEach { it.delete() }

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
                lunchAmount = 50.0,
                customCosts = listOf(CustomCostDraft(name = "Medicine", amount = 50.0)),
                note = "Client visit"
            ),
            null
        ).getOrThrow()

        val pdf1 = ExportedPdfManager.buildUniquePdfFile(context, "December", 2026)
        assertEquals("December_2026_Expense_Report.pdf", pdf1.name)
        pdf1.writeBytes(ByteArray(1536) { 7 })

        val pdf2 = ExportedPdfManager.buildUniquePdfFile(context, "December", 2026)
        assertEquals("December_2026_Expense_Report_02.pdf", pdf2.name)
        pdf2.writeBytes(ByteArray(2048) { 8 })

        val pdf3 = ExportedPdfManager.buildUniquePdfFile(context, "December", 2026)
        assertEquals("December_2026_Expense_Report_03.pdf", pdf3.name)
        pdf3.writeBytes(ByteArray(2560) { 9 })

        val listedBeforeCacheClear = ExportedPdfManager.listExportedPdfs(context)
        assertEquals(3, listedBeforeCacheClear.size)
        assertTrue(listedBeforeCacheClear.all { it.monthYearLabel == "December 2026" })
        assertTrue(listedBeforeCacheClear.all { it.exportDateFormatted.isNotBlank() })

        val cacheDummy = File(context.cacheDir, "dummy_cache.bin").apply { writeBytes(ByteArray(512) { 1 }) }
        StorageCacheManager.clearTempAndCache(context)
        assertFalse(cacheDummy.exists())
        assertEquals(3, ExportedPdfManager.listExportedPdfs(context).size)
        assertTrue(pdf1.exists() && pdf2.exists() && pdf3.exists())

        val targetItem = listedBeforeCacheClear.first { it.fileName == "December_2026_Expense_Report_02.pdf" }
        assertTrue(ExportedPdfManager.deletePdf(context, targetItem).isSuccess)
        assertFalse(pdf2.exists())
        assertTrue(pdf1.exists() && pdf3.exists())
        assertEquals(2, ExportedPdfManager.listExportedPdfs(context).size)

        assertTrue(ExportedPdfManager.deletePdf(context, targetItem).isFailure)

        val entriesStillPresent = repository.observeEntries(dec.id).first()
        assertEquals(1, entriesStillPresent.size)
        assertEquals(160.0, entriesStillPresent.first().computedTotal(), 0.001)

        pdf1.delete()
        pdf3.delete()
    }
}
