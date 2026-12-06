package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object MonthlyFileExporter {

    private const val FOLDER_NAME = "YourExpenses"
    private const val PDF_CACHE_FOLDER = "exports"

    fun getExpensesFolder(context: Context): File {
        val folder = File(context.filesDir, FOLDER_NAME)
        if (!folder.exists()) {
            folder.mkdirs()
        }
        return folder
    }

    fun getMonthlyCsvFile(context: Context, fileName: String): File =
        File(getExpensesFolder(context), fileName)

    /**
     * Automatically creates or updates the Excel-compatible CSV file inside the
     * app's YourExpenses folder, matching the exact reference sheet columns:
     * Date, Auto, Train, Metro, Tiffin, Bus, Launch, Extra, Total + TOTAL footer row.
     */
    fun writeMonthlyCsvFile(
        context: Context,
        month: ExpenseMonth,
        entries: List<ExpenseEntry>
    ): File {
        val file = getMonthlyCsvFile(context, month.fileName)
        val entryByDay = entries.associateBy { it.dayOfMonth.toInt() }
        val yearInt = month.year.toInt()
        val monthInt = month.month.toInt()
        val totalDays = month.daysInMonth.toInt()
        val totals = MonthTotals.fromEntries(entries)

        val sb = StringBuilder()
        sb.appendLine(",Date ,Auto ,Train,Metro,Tiffin,Bus,Launch,Extra,Total")
        for (day in 1..totalDays) {
            val dateText = DateAndCurrencyUtils.formatExcelDate(yearInt, monthInt, day)
            val entry = entryByDay[day]
            if (entry == null) {
                sb.appendLine(",\"$dateText\",,,,,,,, ₹ - ")
            } else {
                val autoStr = DateAndCurrencyUtils.formatAmountRaw(entry.autoAmount)
                val trainStr = DateAndCurrencyUtils.formatAmountRaw(entry.trainAmount)
                val metroStr = DateAndCurrencyUtils.formatAmountRaw(entry.metroAmount)
                val tiffinStr = DateAndCurrencyUtils.formatAmountRaw(entry.tiffinAmount)
                val busStr = DateAndCurrencyUtils.formatAmountRaw(entry.busAmount)
                val launchStr = when {
                    entry.launchTag.isNotBlank() && entry.launchAmount <= 0.005 -> escapeCsv(entry.launchTag)
                    entry.launchTag.isNotBlank() -> escapeCsv("${entry.launchTag} (${DateAndCurrencyUtils.formatAmountRaw(entry.launchAmount)})")
                    else -> DateAndCurrencyUtils.formatAmountRaw(entry.launchAmount)
                }
                val extraStr = DateAndCurrencyUtils.formatAmountRaw(entry.extraAmount)
                val rowTotal = entry.computedTotal()
                val totalStr = if (rowTotal <= 0.005) " ₹ - " else "\" ${DateAndCurrencyUtils.formatInr(rowTotal)} \""
                sb.appendLine(",\"$dateText\",$autoStr,$trainStr,$metroStr,$tiffinStr,$busStr,$launchStr,$extraStr,$totalStr")
            }
        }
        sb.appendLine(
            ",TOTAL,${formatTotalCell(totals.autoTotal)},${formatTotalCell(totals.trainTotal)}," +
                "${formatTotalCell(totals.metroTotal)},${formatTotalCell(totals.tiffinTotal)}," +
                "${formatTotalCell(totals.busTotal)},${formatTotalCell(totals.launchTotal)}," +
                "${formatTotalCell(totals.extraTotal)},\" ${DateAndCurrencyUtils.formatInr(totals.grandTotal)} \""
        )

        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun deleteMonthlyCsvFile(context: Context, fileName: String) {
        val file = getMonthlyCsvFile(context, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    /**
     * Generates a polished, printable A4 portrait PDF working list / monthly expense report
     * with user credentials, full day-by-day grid, totals row, and creator footer.
     */
    fun generateMonthlyPdf(
        context: Context,
        profile: UserProfile?,
        month: ExpenseMonth,
        entries: List<ExpenseEntry>
    ): File {
        val exportDir = File(context.cacheDir, PDF_CACHE_FOLDER)
        if (!exportDir.exists()) exportDir.mkdirs()
        val pdfFile = File(exportDir, DateAndCurrencyUtils.buildPdfFileName(month.monthName, month.year.toInt()))

        val pageWidth = 595 // A4 portrait points (72 dpi)
        val pageHeight = 842
        val marginX = 24f
        val tableWidth = pageWidth - marginX * 2f

        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val headerBgPaint = Paint().apply { color = Color.parseColor("#0D4A3E") }
        val tableHeaderPaint = Paint().apply { color = Color.parseColor("#185E50") }
        val totalRowPaint = Paint().apply { color = Color.parseColor("#E1F2EC") }
        val zebraRowPaint = Paint().apply { color = Color.parseColor("#F5F8F6") }
        val gridLinePaint = Paint().apply {
            color = Color.parseColor("#CBD6D0")
            strokeWidth = 0.6f
            style = Paint.Style.STROKE
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1F0E4")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F7D47A")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val colHeaderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#141D1A")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val cellNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#141D1A")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        val totalTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#062922")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val totalNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#062922")
            textSize = 8.3f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#54655E")
            textSize = 7.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val totals = MonthTotals.fromEntries(entries)
        val entryByDay = entries.associateBy { it.dayOfMonth.toInt() }
        val yearInt = month.year.toInt()
        val monthInt = month.month.toInt()
        val totalDays = month.daysInMonth.toInt()

        // Top Header Banner
        canvas.drawRoundRect(marginX, 20f, pageWidth - marginX, 86f, 8f, 8f, headerBgPaint)
        canvas.drawText("YOUR EXPENSES — MONTHLY SHEET", marginX + 14f, 41f, titlePaint)
        val monthTitle = "${month.monthName} $yearInt  •  $totalDays Days  •  ${totals.loggedDaysCount} Logged Days"
        canvas.drawText(monthTitle, marginX + 14f, 57f, subtitlePaint)
        val ownerLine = buildString {
            append("Name: ")
            append(profile?.fullName?.ifBlank { "—" } ?: "—")
            append("   |   Mobile: ")
            append(profile?.mobileNumber?.ifBlank { "—" } ?: "—")
        }
        canvas.drawText(ownerLine, marginX + 14f, 73f, subtitlePaint)
        canvas.drawText("TOTAL", pageWidth - marginX - 14f, 43f, subtitlePaint.apply { textAlign = Paint.Align.RIGHT })
        subtitlePaint.textAlign = Paint.Align.LEFT
        canvas.drawText(DateAndCurrencyUtils.formatInr(totals.grandTotal), pageWidth - marginX - 14f, 65f, goldPaint)

        // Column definitions (total = 547pt)
        val colWidths = floatArrayOf(137f, 46f, 46f, 46f, 46f, 46f, 52f, 48f, 80f)
        val headers = listOf("Date", "Auto", "Train", "Metro", "Tiffin", "Bus", "Launch", "Extra", "Total")

        var y = 98f
        val headerHeight = 20f
        canvas.drawRect(marginX, y, marginX + tableWidth, y + headerHeight, tableHeaderPaint)

        var x = marginX
        for (i in headers.indices) {
            if (i == 0) {
                colHeaderTextPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(headers[i], x + 6f, y + 13f, colHeaderTextPaint)
            } else {
                colHeaderTextPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(headers[i], x + colWidths[i] - 5f, y + 13f, colHeaderTextPaint)
            }
            x += colWidths[i]
        }
        y += headerHeight

        val rowHeight = 20.5f
        for (day in 1..totalDays) {
            if (day % 2 == 0) {
                canvas.drawRect(marginX, y, marginX + tableWidth, y + rowHeight, zebraRowPaint)
            }
            canvas.drawRect(marginX, y, marginX + tableWidth, y + rowHeight, gridLinePaint)

            val entry = entryByDay[day]
            val dateStr = DateAndCurrencyUtils.formatExcelDate(yearInt, monthInt, day)
            val baseline = y + 13.5f
            var cx = marginX

            // Date cell
            canvas.drawText(dateStr, cx + 5f, baseline, cellTextPaint)
            cx += colWidths[0]

            val values = if (entry == null) {
                listOf("", "", "", "", "", "", "", "₹ -")
            } else {
                val launchCell = when {
                    entry.launchTag.isNotBlank() && entry.launchAmount <= 0.005 -> entry.launchTag.take(8)
                    entry.launchTag.isNotBlank() -> "${entry.launchTag.take(4)} ${DateAndCurrencyUtils.formatAmountRaw(entry.launchAmount)}"
                    else -> DateAndCurrencyUtils.formatAmountRaw(entry.launchAmount)
                }
                val rowSum = entry.computedTotal()
                listOf(
                    DateAndCurrencyUtils.formatAmountRaw(entry.autoAmount),
                    DateAndCurrencyUtils.formatAmountRaw(entry.trainAmount),
                    DateAndCurrencyUtils.formatAmountRaw(entry.metroAmount),
                    DateAndCurrencyUtils.formatAmountRaw(entry.tiffinAmount),
                    DateAndCurrencyUtils.formatAmountRaw(entry.busAmount),
                    launchCell,
                    DateAndCurrencyUtils.formatAmountRaw(entry.extraAmount),
                    if (rowSum <= 0.005) "₹ -" else DateAndCurrencyUtils.formatInr(rowSum)
                )
            }

            for (idx in values.indices) {
                val width = colWidths[idx + 1]
                canvas.drawLine(cx, y, cx, y + rowHeight, gridLinePaint)
                canvas.drawText(values[idx], cx + width - 5f, baseline, cellNumPaint)
                cx += width
            }
            y += rowHeight
        }

        // Bold TOTAL footer row
        val totalHeight = 24f
        canvas.drawRect(marginX, y, marginX + tableWidth, y + totalHeight, totalRowPaint)
        canvas.drawRect(marginX, y, marginX + tableWidth, y + totalHeight, gridLinePaint)
        val totalBaseline = y + 15.5f
        var tx = marginX
        canvas.drawText("TOTAL", tx + 6f, totalBaseline, totalTextPaint)
        tx += colWidths[0]

        val totalCells = listOf(
            formatTotalCell(totals.autoTotal),
            formatTotalCell(totals.trainTotal),
            formatTotalCell(totals.metroTotal),
            formatTotalCell(totals.tiffinTotal),
            formatTotalCell(totals.busTotal),
            formatTotalCell(totals.launchTotal),
            formatTotalCell(totals.extraTotal),
            DateAndCurrencyUtils.formatInr(totals.grandTotal)
        )
        for (idx in totalCells.indices) {
            val width = colWidths[idx + 1]
            canvas.drawLine(tx, y, tx, y + totalHeight, gridLinePaint)
            canvas.drawText(totalCells[idx], tx + width - 5f, totalBaseline, totalNumPaint)
            tx += width
        }

        // Footer attribution
        val footerY = pageHeight - 16f
        canvas.drawText("Created by Soumajit Maity  •  Mobile: 7585081578", marginX, footerY, footerPaint)
        footerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("File: ${month.fileName}", pageWidth - marginX, footerY, footerPaint)

        pdfDocument.finishPage(page)
        FileOutputStream(pdfFile).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()
        return pdfFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun formatTotalCell(amount: Double): String {
        val raw = DateAndCurrencyUtils.formatAmountRaw(amount)
        return raw.ifEmpty { "0" }
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
