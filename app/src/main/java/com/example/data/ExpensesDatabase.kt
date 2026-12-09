package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfile::class,
        ExpenseMonth::class,
        ExpenseEntry::class,
        CustomCost::class
    ],
    version = 3,
    exportSchema = false
)
abstract class ExpensesDatabase : RoomDatabase() {
    abstract fun expensesDao(): ExpensesDao

    companion object {
        @Volatile
        private var INSTANCE: ExpensesDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_custom_costs_entryId` ON `custom_costs` (`entryId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_custom_costs_monthId` ON `custom_costs` (`monthId`)"
                )
            }
        }

        /**
         * Version 1.1 non-destructive migration (v2 -> v3):
         * 1. Converts every non-zero legacy extraAmount into a CustomCost named "Extra"
         *    using a deterministic ID ('migrated_extra_' || entryId) so existing custom_costs
         *    are preserved and never overwritten or duplicated.
         * 2. Renames launchAmount -> lunchAmount, drops legacy extraAmount & launchTag,
         *    and preserves all daily & monthly totals without deleting any user records.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Step 1: Append non-zero legacy extraAmount values into custom_costs as "Extra"
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `custom_costs` (
                        `id`, `entryId`, `monthId`, `dayOfMonth`, `name`, `amount`, `createdAt`
                    )
                    SELECT
                        'migrated_extra_' || `id`,
                        `id`,
                        `monthId`,
                        `dayOfMonth`,
                        'Extra',
                        `extraAmount`,
                        `updatedAt`
                    FROM `expense_entries`
                    WHERE `extraAmount` > 0.00001
                    """.trimIndent()
                )

                // Step 2: Recreate expense_entries with lunchAmount and without extraAmount/launchTag
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expense_entries_v3` (
                        `id` TEXT NOT NULL,
                        `monthId` TEXT NOT NULL,
                        `dayOfMonth` INTEGER NOT NULL,
                        `autoAmount` REAL NOT NULL,
                        `trainAmount` REAL NOT NULL,
                        `metroAmount` REAL NOT NULL,
                        `tiffinAmount` REAL NOT NULL,
                        `busAmount` REAL NOT NULL,
                        `lunchAmount` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`monthId`) REFERENCES `expense_months`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO `expense_entries_v3` (
                        `id`, `monthId`, `dayOfMonth`,
                        `autoAmount`, `trainAmount`, `metroAmount`, `tiffinAmount`, `busAmount`,
                        `lunchAmount`, `note`, `totalAmount`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        e.`id`, e.`monthId`, e.`dayOfMonth`,
                        e.`autoAmount`, e.`trainAmount`, e.`metroAmount`, e.`tiffinAmount`, e.`busAmount`,
                        e.`launchAmount`, e.`note`,
                        (
                            e.`autoAmount` + e.`trainAmount` + e.`metroAmount` +
                            e.`tiffinAmount` + e.`busAmount` + e.`launchAmount` +
                            COALESCE((SELECT SUM(c.`amount`) FROM `custom_costs` c WHERE c.`entryId` = e.`id`), 0.0)
                        ),
                        e.`createdAt`, e.`updatedAt`
                    FROM `expense_entries` e
                    """.trimIndent()
                )

                db.execSQL("DROP TABLE `expense_entries`")
                db.execSQL("ALTER TABLE `expense_entries_v3` RENAME TO `expense_entries`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expense_entries_monthId` ON `expense_entries` (`monthId`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_expense_entries_monthId_dayOfMonth` ON `expense_entries` (`monthId`, `dayOfMonth`)"
                )
            }
        }

        fun getInstance(context: Context): ExpensesDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExpensesDatabase::class.java,
                    "your_expenses_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
