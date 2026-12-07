package com.example.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object DateAndCurrencyUtils {

    val MONTH_NAMES: List<String> = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    data class CurrentDateInfo(
        val year: Int,
        val month: Int, // 1..12
        val dayOfMonth: Int,
        val monthName: String,
        val daysInMonth: Int,
        val formattedToday: String
    )

    data class YearMonthInfo(
        val year: Int,
        val month: Int, // 1..12
        val monthName: String,
        val monthId: String
    )

    fun currentDateInfo(): CurrentDateInfo {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val name = monthName(month)
        val days = daysInMonth(year, month)
        val formatter = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH)
        return CurrentDateInfo(
            year = year,
            month = month,
            dayOfMonth = day,
            monthName = name,
            daysInMonth = days,
            formattedToday = formatter.format(cal.time)
        )
    }

    fun previousMonthOf(year: Int, month: Int): YearMonthInfo {
        val prevYear = if (month <= 1) year - 1 else year
        val prevMonth = if (month <= 1) 12 else month - 1
        return YearMonthInfo(
            year = prevYear,
            month = prevMonth,
            monthName = monthName(prevMonth),
            monthId = monthDocId(prevYear, prevMonth)
        )
    }

    fun currentMonthOf(year: Int, month: Int): YearMonthInfo {
        return YearMonthInfo(
            year = year,
            month = month,
            monthName = monthName(month),
            monthId = monthDocId(year, month)
        )
    }

    fun monthName(month: Int): String =
        MONTH_NAMES.getOrElse((month - 1).coerceIn(0, 11)) { "January" }

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance(Locale.ENGLISH)
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun formatExcelDate(year: Int, month: Int, dayOfMonth: Int): String {
        val cal = Calendar.getInstance(Locale.ENGLISH)
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
        val fmt = SimpleDateFormat("EEEE, d MMMM, yyyy", Locale.ENGLISH)
        return fmt.format(cal.time)
    }

    fun formatCardDate(year: Int, month: Int, dayOfMonth: Int): String {
        return "$dayOfMonth ${monthName(month)} $year"
    }

    fun formatShortDate(year: Int, month: Int, dayOfMonth: Int): String {
        val cal = Calendar.getInstance(Locale.ENGLISH)
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
        val fmt = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH)
        return fmt.format(cal.time)
    }

    fun dayOfWeekShort(year: Int, month: Int, dayOfMonth: Int): String {
        val cal = Calendar.getInstance(Locale.ENGLISH)
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
        val fmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        return fmt.format(cal.time)
    }

    fun monthDocId(year: Int, month: Int): String =
        String.format(Locale.US, "%04d-%02d", year, month)

    fun dayDocId(dayOfMonth: Int): String =
        String.format(Locale.US, "day_%02d", dayOfMonth)

    fun buildCsvFileName(monthName: String, year: Int): String =
        "Total_Expense_${monthName}_${year}.csv"

    fun buildPdfFileName(monthName: String, year: Int): String =
        "Your_Expenses_${monthName}_${year}.pdf"

    fun buildBackupFileName(cal: Calendar = Calendar.getInstance()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return "Your_Expenses_Backup_${fmt.format(cal.time)}.json"
    }

    fun formatStorageSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "$safe B"
        val kb = safe / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatAmountRaw(amount: Double): String {
        if (abs(amount) < 0.005) return ""
        val rounded = amount.roundToLong()
        return if (abs(amount - rounded.toDouble()) < 0.005) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
    }

    fun formatInr(amount: Double): String {
        val safe = if (abs(amount) < 0.005) 0.0 else amount
        val rounded = safe.roundToLong()
        val isWhole = abs(safe - rounded.toDouble()) < 0.005
        val symbols = DecimalFormatSymbols(Locale.ENGLISH)
        val formattedNumber = if (isWhole) {
            formatIndianGrouping(rounded)
        } else {
            val wholePart = safe.toLong()
            val fracPart = DecimalFormat(".00", symbols).format(safe - wholePart)
            "${formatIndianGrouping(wholePart)}$fracPart"
        }
        return "₹ $formattedNumber"
    }

    private fun formatIndianGrouping(value: Long): String {
        val negative = value < 0
        val digits = abs(value).toString()
        if (digits.length <= 3) return if (negative) "-$digits" else digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val grouped = remaining.reversed().chunked(2).joinToString(",").reversed()
        val result = "$grouped,$lastThree"
        return if (negative) "-$result" else result
    }
}
