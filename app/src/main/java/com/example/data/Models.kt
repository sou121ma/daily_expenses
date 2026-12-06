package com.example.data

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Keep
@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = LOCAL_PROFILE_ID,
    val fullName: String = "",
    val mobileNumber: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val LOCAL_PROFILE_ID = 1
    }
}

@Keep
@Entity(tableName = "expense_months")
data class ExpenseMonth(
    @PrimaryKey val id: String = "",
    val year: Long = 2026L,
    val month: Long = 1L,
    val monthName: String = "",
    val daysInMonth: Long = 30L,
    val fileName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Keep
@Entity(
    tableName = "expense_entries",
    foreignKeys = [
        ForeignKey(
            entity = ExpenseMonth::class,
            parentColumns = ["id"],
            childColumns = ["monthId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["monthId"]),
        Index(value = ["monthId", "dayOfMonth"], unique = true)
    ]
)
data class ExpenseEntry(
    @PrimaryKey val id: String = "",
    val monthId: String = "",
    val dayOfMonth: Long = 1L,
    val autoAmount: Double = 0.0,
    val trainAmount: Double = 0.0,
    val metroAmount: Double = 0.0,
    val tiffinAmount: Double = 0.0,
    val busAmount: Double = 0.0,
    val launchAmount: Double = 0.0,
    val launchTag: String = "",
    val extraAmount: Double = 0.0,
    val note: String = "",
    val totalAmount: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun computedTotal(): Double =
        autoAmount + trainAmount + metroAmount + tiffinAmount + busAmount + launchAmount + extraAmount
}

data class ExpenseEntryInput(
    val dayOfMonth: Int,
    val autoAmount: Double,
    val trainAmount: Double,
    val metroAmount: Double,
    val tiffinAmount: Double,
    val busAmount: Double,
    val launchAmount: Double,
    val launchTag: String,
    val extraAmount: Double,
    val note: String
) {
    val totalAmount: Double
        get() = autoAmount + trainAmount + metroAmount + tiffinAmount + busAmount + launchAmount + extraAmount
}

data class MonthTotals(
    val autoTotal: Double = 0.0,
    val trainTotal: Double = 0.0,
    val metroTotal: Double = 0.0,
    val tiffinTotal: Double = 0.0,
    val busTotal: Double = 0.0,
    val launchTotal: Double = 0.0,
    val extraTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val loggedDaysCount: Int = 0
) {
    companion object {
        fun fromEntries(entries: List<ExpenseEntry>): MonthTotals {
            var auto = 0.0
            var train = 0.0
            var metro = 0.0
            var tiffin = 0.0
            var bus = 0.0
            var launch = 0.0
            var extra = 0.0
            var grand = 0.0
            var count = 0
            for (e in entries) {
                val rowSum = e.computedTotal()
                auto += e.autoAmount
                train += e.trainAmount
                metro += e.metroAmount
                tiffin += e.tiffinAmount
                bus += e.busAmount
                launch += e.launchAmount
                extra += e.extraAmount
                grand += rowSum
                if (rowSum > 0.0 || e.launchTag.isNotBlank() || e.note.isNotBlank()) {
                    count++
                }
            }
            return MonthTotals(
                autoTotal = auto,
                trainTotal = train,
                metroTotal = metro,
                tiffinTotal = tiffin,
                busTotal = bus,
                launchTotal = launch,
                extraTotal = extra,
                grandTotal = grand,
                loggedDaysCount = count
            )
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
