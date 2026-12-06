package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ExpenseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun monthsCol(uid: String) = userDoc(uid).collection("months")
    private fun entriesCol(uid: String, monthId: String) =
        monthsCol(uid).document(monthId).collection("entries")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfCurrentUser(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeMonths(userId: String): Flow<List<ExpenseMonth>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/months"
        emitAll(
            monthsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseMonth::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ExpenseMonth> { it.year }
                            .thenByDescending { it.month }
                    )
                }
                .catch { error ->
                    logStreamErrorIfCurrentUser(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeEntries(userId: String, monthId: String): Flow<List<ExpenseEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/months/$monthId/entries"
        emitAll(
            entriesCol(uid, monthId)
                .orderBy("dayOfMonth", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfCurrentUser(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveProfile(
        userId: String,
        fullName: String,
        mobileNumber: String,
        existingProfile: UserProfile?
    ): Result<Unit> {
        val trimmedName = fullName.trim()
        val trimmedMobile = mobileNumber.trim()
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(trimmedName.length in 1..80) { "Full name must be between 1 and 80 characters." }
            require(trimmedMobile.length in 7..20) { "Mobile number must be between 7 and 20 characters." }

            val ref = userDoc(uid)
            docPath = ref.path
            if (existingProfile == null) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to trimmedName,
                    "mobileNumber" to trimmedMobile,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "fullName" to trimmedName,
                    "mobileNumber" to trimmedMobile,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = if (existingProfile == null) OperationType.CREATE else OperationType.UPDATE
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }

    suspend fun createMonth(
        userId: String,
        year: Int,
        month: Int,
        appContext: Context
    ): Result<ExpenseMonth> {
        val docId = DateAndCurrencyUtils.monthDocId(year, month)
        var docPath = "users/$userId/months/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(year in 2000..2100) { "Year must be between 2000 and 2100." }
            require(month in 1..12) { "Month must be between 1 and 12." }

            val monthName = DateAndCurrencyUtils.monthName(month)
            val days = DateAndCurrencyUtils.daysInMonth(year, month)
            val fileName = DateAndCurrencyUtils.buildCsvFileName(monthName, year)
            val ref = monthsCol(uid).document(docId)
            docPath = ref.path

            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                val existing = existingSnap.toObject(
                    ExpenseMonth::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: ExpenseMonth(
                    id = docId,
                    userId = uid,
                    year = year.toLong(),
                    month = month.toLong(),
                    monthName = monthName,
                    daysInMonth = days.toLong(),
                    fileName = fileName
                )
                // Ensure the local folder CSV file exists
                val currentEntries = entriesCol(uid, docId).get().await()
                    .toObjects(ExpenseEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                MonthlyFileExporter.writeMonthlyCsvFile(appContext, existing, currentEntries)
                return Result.success(existing)
            }

            val payload = mapOf(
                "userId" to uid,
                "year" to year.toLong(),
                "month" to month.toLong(),
                "monthName" to monthName,
                "daysInMonth" to days.toLong(),
                "fileName" to fileName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()

            val createdMonth = ExpenseMonth(
                id = docId,
                userId = uid,
                year = year.toLong(),
                month = month.toLong(),
                monthName = monthName,
                daysInMonth = days.toLong(),
                fileName = fileName
            )
            MonthlyFileExporter.writeMonthlyCsvFile(appContext, createdMonth, emptyList())
            Result.success(createdMonth)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMonth(
        userId: String,
        month: ExpenseMonth,
        appContext: Context
    ): Result<Unit> {
        var docPath = "users/$userId/months/${month.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(month.id.isNotBlank()) { "Month ID cannot be blank." }

            val monthRef = monthsCol(uid).document(month.id)
            docPath = monthRef.path

            val entryDocs = entriesCol(uid, month.id).get().await().documents
            if (entryDocs.isNotEmpty()) {
                val batch = db.batch()
                entryDocs.forEach { batch.delete(it.reference) }
                batch.delete(monthRef)
                batch.commit().await()
            } else {
                monthRef.delete().await()
            }
            MonthlyFileExporter.deleteMonthlyCsvFile(appContext, month.fileName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertEntry(
        userId: String,
        month: ExpenseMonth,
        input: ExpenseEntryInput,
        existingEntry: ExpenseEntry?
    ): Result<Unit> {
        val dayId = DateAndCurrencyUtils.dayDocId(input.dayOfMonth)
        var docPath = "users/$userId/months/${month.id}/entries/$dayId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(month.id.isNotBlank()) { "Month ID cannot be blank." }
            require(input.dayOfMonth in 1..month.daysInMonth.toInt()) { "Invalid day of month." }
            validateAmount(input.autoAmount, "Auto")
            validateAmount(input.trainAmount, "Train")
            validateAmount(input.metroAmount, "Metro")
            validateAmount(input.tiffinAmount, "Tiffin")
            validateAmount(input.busAmount, "Bus")
            validateAmount(input.launchAmount, "Launch")
            validateAmount(input.extraAmount, "Extra")
            val trimmedTag = input.launchTag.trim().take(30)
            val trimmedNote = input.note.trim().take(200)
            val total = input.totalAmount
            require(total in 0.0..7_000_000.0) { "Total amount out of bounds." }

            val ref = entriesCol(uid, month.id).document(dayId)
            docPath = ref.path

            val existsOnServer = existingEntry != null || ref.get().await().exists()
            if (!existsOnServer) {
                val payload = mapOf(
                    "userId" to uid,
                    "monthId" to month.id,
                    "dayOfMonth" to input.dayOfMonth.toLong(),
                    "autoAmount" to input.autoAmount,
                    "trainAmount" to input.trainAmount,
                    "metroAmount" to input.metroAmount,
                    "tiffinAmount" to input.tiffinAmount,
                    "busAmount" to input.busAmount,
                    "launchAmount" to input.launchAmount,
                    "launchTag" to trimmedTag,
                    "extraAmount" to input.extraAmount,
                    "note" to trimmedNote,
                    "totalAmount" to total,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "autoAmount" to input.autoAmount,
                    "trainAmount" to input.trainAmount,
                    "metroAmount" to input.metroAmount,
                    "tiffinAmount" to input.tiffinAmount,
                    "busAmount" to input.busAmount,
                    "launchAmount" to input.launchAmount,
                    "launchTag" to trimmedTag,
                    "extraAmount" to input.extraAmount,
                    "note" to trimmedNote,
                    "totalAmount" to total,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = if (existingEntry == null) OperationType.CREATE else OperationType.UPDATE
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(
        userId: String,
        monthId: String,
        dayOfMonth: Int
    ): Result<Unit> {
        val dayId = DateAndCurrencyUtils.dayDocId(dayOfMonth)
        var docPath = "users/$userId/months/$monthId/entries/$dayId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val ref = entriesCol(uid, monthId).document(dayId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun validateAmount(value: Double, label: String) {
        require(!value.isNaN() && !value.isInfinite() && value >= 0.0 && value <= 1_000_000.0) {
            "$label amount must be between 0 and 1,000,000."
        }
    }

    private fun logStreamErrorIfCurrentUser(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
