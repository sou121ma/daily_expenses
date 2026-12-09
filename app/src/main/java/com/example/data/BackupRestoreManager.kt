package com.example.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID

data class ValidatedBackup(
    val profile: UserProfile?,
    val months: List<ExpenseMonth>,
    val entries: List<ExpenseEntry>,
    val customCosts: List<CustomCost>,
    val exportedAt: Long
) {
    val monthCount: Int get() = months.size
    val entryCount: Int get() = entries.size
    val customCostCount: Int get() = customCosts.size
}

object BackupRestoreManager {

    private const val APP_IDENTIFIER = "Your Expenses"
    private const val APP_VERSION = "1.1"
    private const val CURRENT_BACKUP_VERSION = 2
    private const val MAX_BACKUP_SIZE_BYTES = 20 * 1024 * 1024 // 20 MB safety guard

    /**
     * Serializes a v1.1 JSON backup containing profile, months, entries (using lunchAmount,
     * omitting legacy extraAmount/launchAmount/launchTag), and all customCosts.
     */
    fun serializeBackup(
        profile: UserProfile?,
        months: List<ExpenseMonth>,
        entriesByMonth: Map<String, List<ExpenseEntryWithCustomCosts>>
    ): String {
        val root = JSONObject()
        root.put("appName", APP_IDENTIFIER)
        root.put("appVersion", APP_VERSION)
        root.put("backupVersion", CURRENT_BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        if (profile != null) {
            val profileJson = JSONObject().apply {
                put("fullName", profile.fullName)
                put("mobileNumber", profile.mobileNumber)
                put("createdAt", profile.createdAt)
                put("updatedAt", profile.updatedAt)
            }
            root.put("profile", profileJson)
        } else {
            root.put("profile", JSONObject.NULL)
        }

        val monthsArray = JSONArray()
        months.sortedWith(compareByDescending<ExpenseMonth> { it.year }.thenByDescending { it.month })
            .forEach { month ->
                val monthEntries = entriesByMonth[month.id].orEmpty()
                    .sortedBy { it.entry.dayOfMonth }
                val totals = MonthTotals.fromEntries(monthEntries)

                val entriesArray = JSONArray()
                monthEntries.forEach { item ->
                    val e = item.entry
                    val customCostsArray = JSONArray()
                    item.sortedCustomCosts.forEach { cost ->
                        customCostsArray.put(
                            JSONObject().apply {
                                put("id", cost.id)
                                put("name", cost.name)
                                put("amount", cost.amount)
                                put("createdAt", cost.createdAt)
                            }
                        )
                    }
                    entriesArray.put(
                        JSONObject().apply {
                            put("id", e.id)
                            put("dayOfMonth", e.dayOfMonth)
                            put("autoAmount", e.autoAmount)
                            put("trainAmount", e.trainAmount)
                            put("metroAmount", e.metroAmount)
                            put("tiffinAmount", e.tiffinAmount)
                            put("busAmount", e.busAmount)
                            put("lunchAmount", e.lunchAmount)
                            put("customCosts", customCostsArray)
                            put("note", e.note)
                            put("totalAmount", item.computedTotal())
                            put("createdAt", e.createdAt)
                            put("updatedAt", e.updatedAt)
                        }
                    )
                }

                monthsArray.put(
                    JSONObject().apply {
                        put("id", month.id)
                        put("year", month.year)
                        put("month", month.month)
                        put("monthName", month.monthName)
                        put("daysInMonth", month.daysInMonth)
                        put("fileName", month.fileName)
                        put("createdAt", month.createdAt)
                        put("updatedAt", month.updatedAt)
                        put("monthGrandTotal", totals.grandTotal)
                        put("entries", entriesArray)
                    }
                )
            }
        root.put("months", monthsArray)

        return root.toString(2)
    }

    /**
     * Parses and validates both v1.1 (backupVersion 2) and legacy v1.0 (backupVersion 1) backups:
     * - Migrates legacy launchAmount -> lunchAmount
     * - Converts non-zero legacy extraAmount into a CustomCost named "Extra" with deterministic ID
     *   (never duplicating or overwriting existing custom costs)
     * - Drops legacy launchTag ("Bank") without migrating it to Lunch or customCosts
     * - Preserves original daily & monthly totals, profile, notes, IDs, and timestamps
     */
    fun parseAndValidateBackup(jsonString: String): Result<ValidatedBackup> {
        return try {
            if (jsonString.isBlank()) {
                return Result.failure(IllegalArgumentException("Backup file is empty."))
            }
            if (jsonString.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_SIZE_BYTES) {
                return Result.failure(IllegalArgumentException("Backup file is too large to restore."))
            }

            val root = JSONObject(jsonString)
            val appName = root.optString("appName", "")
            if (appName != APP_IDENTIFIER) {
                return Result.failure(
                    IllegalArgumentException("Invalid backup file: not a Your Expenses backup.")
                )
            }
            val backupVersion = root.optInt("backupVersion", -1)
            if (backupVersion < 1) {
                return Result.failure(
                    IllegalArgumentException("Invalid backup version in file.")
                )
            }
            val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

            // Validate profile (optional if null, strict if present)
            var validatedProfile: UserProfile? = null
            if (root.has("profile") && !root.isNull("profile")) {
                val pObj = root.getJSONObject("profile")
                val fullName = pObj.optString("fullName", "").trim()
                val mobileDigits = pObj.optString("mobileNumber", "").filter { it.isDigit() }
                if (fullName.isEmpty() || fullName.length > 80) {
                    return Result.failure(
                        IllegalArgumentException("Corrupted backup: invalid profile name.")
                    )
                }
                if (mobileDigits.length != 10) {
                    return Result.failure(
                        IllegalArgumentException("Corrupted backup: profile mobile number must be 10 digits.")
                    )
                }
                val now = System.currentTimeMillis()
                validatedProfile = UserProfile(
                    id = UserProfile.LOCAL_PROFILE_ID,
                    fullName = fullName,
                    mobileNumber = mobileDigits,
                    createdAt = pObj.optLong("createdAt", now),
                    updatedAt = pObj.optLong("updatedAt", now)
                )
            }

            if (!root.has("months") || root.isNull("months")) {
                return Result.failure(
                    IllegalArgumentException("Corrupted backup: missing monthly expense records.")
                )
            }

            val monthsArray = root.getJSONArray("months")
            val months = mutableListOf<ExpenseMonth>()
            val entries = mutableListOf<ExpenseEntry>()
            val customCosts = mutableListOf<CustomCost>()
            val seenMonthIds = mutableSetOf<String>()
            val seenCustomCostIds = mutableSetOf<String>()

            for (mIdx in 0 until monthsArray.length()) {
                val mObj = monthsArray.getJSONObject(mIdx)
                val year = mObj.getInt("year")
                val monthNum = mObj.getInt("month")
                if (year !in 2000..2100 || monthNum !in 1..12) {
                    return Result.failure(
                        IllegalArgumentException("Corrupted backup: invalid month/year at index $mIdx.")
                    )
                }
                val expectedDays = DateAndCurrencyUtils.daysInMonth(year, monthNum)
                val monthId = mObj.optString("id", "").ifBlank {
                    DateAndCurrencyUtils.monthDocId(year, monthNum)
                }
                if (!seenMonthIds.add(monthId)) {
                    return Result.failure(
                        IllegalArgumentException("Corrupted backup: duplicate month '$monthId'.")
                    )
                }
                val monthName = mObj.optString("monthName", "").ifBlank {
                    DateAndCurrencyUtils.monthName(monthNum)
                }
                val fileName = mObj.optString("fileName", "").ifBlank {
                    DateAndCurrencyUtils.buildCsvFileName(monthName, year)
                }
                val now = System.currentTimeMillis()
                months.add(
                    ExpenseMonth(
                        id = monthId,
                        year = year.toLong(),
                        month = monthNum.toLong(),
                        monthName = monthName,
                        daysInMonth = expectedDays.toLong(),
                        fileName = fileName,
                        createdAt = mObj.optLong("createdAt", now),
                        updatedAt = mObj.optLong("updatedAt", now)
                    )
                )

                val entriesArray = mObj.optJSONArray("entries") ?: JSONArray()
                val seenDaysInMonth = mutableSetOf<Int>()
                for (eIdx in 0 until entriesArray.length()) {
                    val eObj = entriesArray.getJSONObject(eIdx)
                    val day = eObj.getInt("dayOfMonth")
                    if (day !in 1..expectedDays) {
                        return Result.failure(
                            IllegalArgumentException("Corrupted backup: invalid day $day in $monthName $year.")
                        )
                    }
                    if (!seenDaysInMonth.add(day)) {
                        return Result.failure(
                            IllegalArgumentException("Corrupted backup: duplicate day $day in $monthName $year.")
                        )
                    }

                    val auto = readValidAmount(eObj, "autoAmount")
                    val train = readValidAmount(eObj, "trainAmount")
                    val metro = readValidAmount(eObj, "metroAmount")
                    val tiffin = readValidAmount(eObj, "tiffinAmount")
                    val bus = readValidAmount(eObj, "busAmount")
                    // Support v1.1 lunchAmount or migrate legacy v1.0 launchAmount
                    val lunch = if (eObj.has("lunchAmount") && !eObj.isNull("lunchAmount")) {
                        readValidAmount(eObj, "lunchAmount")
                    } else {
                        readValidAmount(eObj, "launchAmount")
                    }
                    // Legacy extraAmount (migrated to CustomCost named "Extra" if > 0)
                    val legacyExtra = readValidAmount(eObj, "extraAmount")
                    // Legacy launchTag ("Bank") is intentionally discarded in v1.1
                    val note = eObj.optString("note", "").trim().take(200)
                    val entryId = eObj.optString("id", "").ifBlank {
                        "${monthId}_${DateAndCurrencyUtils.dayDocId(day)}"
                    }
                    val entryCreatedAt = eObj.optLong("createdAt", now)
                    val entryUpdatedAt = eObj.optLong("updatedAt", now)

                    val customArray = eObj.optJSONArray("customCosts") ?: JSONArray()
                    val entryCustomCosts = mutableListOf<CustomCost>()
                    var customSum = 0.0
                    for (cIdx in 0 until customArray.length()) {
                        val cObj = customArray.getJSONObject(cIdx)
                        val costName = cObj.optString("name", "").trim()
                        if (costName.isEmpty() || costName.length > 80) {
                            return Result.failure(
                                IllegalArgumentException("Corrupted backup: invalid custom cost name on day $day of $monthName $year.")
                            )
                        }
                        val costAmount = readValidAmount(cObj, "amount")
                        val rawId = cObj.optString("id", "").trim()
                        val uniqueCostId = if (rawId.isNotEmpty() && seenCustomCostIds.add(rawId)) {
                            rawId
                        } else {
                            UUID.randomUUID().toString().also { seenCustomCostIds.add(it) }
                        }
                        customSum += costAmount
                        entryCustomCosts.add(
                            CustomCost(
                                id = uniqueCostId,
                                entryId = entryId,
                                monthId = monthId,
                                dayOfMonth = day.toLong(),
                                name = costName,
                                amount = costAmount,
                                createdAt = cObj.optLong("createdAt", entryCreatedAt + cIdx)
                            )
                        )
                    }

                    // Migrate non-zero legacy extraAmount into an appended CustomCost named "Extra"
                    // using a deterministic ID so re-importing never creates duplicates.
                    if (legacyExtra > 0.00001) {
                        val migratedExtraId = "migrated_extra_$entryId"
                        val alreadyMigrated = entryCustomCosts.any { it.id == migratedExtraId }
                        if (!alreadyMigrated && seenCustomCostIds.add(migratedExtraId)) {
                            val migratedTimestamp = (entryCustomCosts.maxOfOrNull { it.createdAt } ?: entryUpdatedAt) + 1L
                            entryCustomCosts.add(
                                CustomCost(
                                    id = migratedExtraId,
                                    entryId = entryId,
                                    monthId = monthId,
                                    dayOfMonth = day.toLong(),
                                    name = "Extra",
                                    amount = legacyExtra,
                                    createdAt = migratedTimestamp
                                )
                            )
                            customSum += legacyExtra
                        }
                    }

                    customCosts.addAll(entryCustomCosts)

                    val recomputedTotal = auto + train + metro + tiffin + bus + lunch + customSum
                    entries.add(
                        ExpenseEntry(
                            id = entryId,
                            monthId = monthId,
                            dayOfMonth = day.toLong(),
                            autoAmount = auto,
                            trainAmount = train,
                            metroAmount = metro,
                            tiffinAmount = tiffin,
                            busAmount = bus,
                            lunchAmount = lunch,
                            note = note,
                            totalAmount = recomputedTotal,
                            createdAt = entryCreatedAt,
                            updatedAt = entryUpdatedAt
                        )
                    )
                }
            }

            Result.success(
                ValidatedBackup(
                    profile = validatedProfile,
                    months = months,
                    entries = entries,
                    customCosts = customCosts,
                    exportedAt = exportedAt
                )
            )
        } catch (e: JSONException) {
            Result.failure(IllegalArgumentException("Corrupted JSON backup file: ${e.message}"))
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Failed to validate backup file: ${e.message}"))
        }
    }

    fun writeBackupToUri(context: Context, uri: Uri, jsonContent: String): Result<Unit> {
        return try {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return Result.failure(IllegalStateException("Could not open selected destination for writing."))
            stream.use { out ->
                out.write(jsonContent.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun readAndValidateBackupFromUri(context: Context, uri: Uri): Result<ValidatedBackup> {
        return try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return Result.failure(IllegalStateException("Could not open the selected backup file."))
            val content = stream.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }
            parseAndValidateBackup(content)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun readValidAmount(obj: JSONObject, key: String): Double {
        if (!obj.has(key) || obj.isNull(key)) return 0.0
        val value = obj.getDouble(key)
        require(!value.isNaN() && !value.isInfinite() && value >= 0.0 && value <= 1_000_000.0) {
            "Corrupted backup: invalid amount for '$key'."
        }
        return value
    }
}
