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
     * app's YourExpenses folder, preserving the reference sheet columns plus
     * Custom Costs breakdown & Custom Total.
     */
    fun writeMonthlyCsvFile(
        context: Context,
        month: ExpenseMonth,
        entries: List<ExpenseEntryWithCustomCosts>
    ): File {
        val file = getMonthlyCsvFile(context, month.fileName)
        val entryByDay = entries.associateBy { it.entry.dayOfMonth.toInt() }
        val yearInt = month.year.toInt()
        val monthInt = month.month.toInt()
        val totalDays = month.daysInMonth.toInt()
        val totals = MonthTotals.fromEntries(entries)

        val sb = StringBuilder()
        sb.appendLine(",Date ,Auto ,Train,Metro,Tiffin,Bus,Launch,Extra,Custom Costs,Custom Total,Total")
        for (day in 1..totalDays) {
            val dateText = DateAndCurrencyUtils.formatExcelDate(yearInt, monthInt, day)
            val item = entryByDay[day]
            if (item == null) {
                sb.appendLine(",\"$dateText\",,,,,,,,,, ₹ - ")
            } else {
                val entry = item.entry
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
                val customDetails = item.sortedCustomCosts.joinToString("; ") { cost ->
                    "${cost.name}: ${DateAndCurrencyUtils.formatAmountRaw(cost.amount).ifEmpty { "0" }}"
                }
                val customTotalStr = DateAndCurrencyUtils.formatAmountRaw(item.customCostsTotal)
                val rowTotal = item.computedTotal()
                val totalStr = if (rowTotal <= 0.005) " ₹ - " else "\" ${DateAndCurrencyUtils.formatInr(rowTotal)} \""
                sb.appendLine(
                    ",\"$dateText\",$autoStr,$trainStr,$metroStr,$tiffinStr,$busStr,$launchStr,$extraStr," +
                        "${escapeCsv(customDetails)},$customTotalStr,$totalStr"
                )
            }
        }
        sb.appendLine(
            ",TOTAL,${formatTotalCell(totals.autoTotal)},${formatTotalCell(totals.trainTotal)}," +
                "${formatTotalCell(totals.metroTotal)},${formatTotalCell(totals.tiffinTotal)}," +
                "${formatTotalCell(totals.busTotal)},${formatTotalCell(totals.launchTotal)}," +
                "${formatTotalCell(totals.extraTotal)},,${formatTotalCell(totals.customTotal)}," +
                "\" ${DateAndCurrencyUtils.formatInr(totals.grandTotal)} \""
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
     * Generates a printable A4 portrait PDF monthly expense report with user credentials,
     * full day-by-day expense grid + monthly totals, Custom Costs Breakdown page(s),
     * and Daily Remarks & Notes page(s). Saves persistently in:
     *   filesDir/Your Expenses/Exported PDFs/{Month}_{Year}_Expense_Report[_NN].pdf
     */
    fun generateMonthlyPdf(
        context: Context,
        profile: UserProfile?,
        month: ExpenseMonth,
        entries: List<ExpenseEntryWithCustomCosts>
    ): File {
        val pdfFile = ExportedPdfManager.buildUniquePdfFile(
            context = context,
            monthName = month.monthName,
            year = month.year.toInt()
        )

        val pageWidth = 595 // A4 portrait points (72 dpi)
        val pageHeight = 842
        val marginX = 22f
        val tableWidth = pageWidth - marginX * 2f

        val pdfDocument = PdfDocument()

        try {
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
                textSize = 15.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D1F0E4")
                textSize = 9.2f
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
                textSize = 7.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141D1A")
                textSize = 7.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val cellBoldTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141D1A")
                textSize = 8.4f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val cellNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141D1A")
                textSize = 7.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
            }
            val totalTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#062922")
                textSize = 8.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val totalNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#062922")
                textSize = 7.8f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#54655E")
                textSize = 7.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            val totals = MonthTotals.fromEntries(entries)
            val entryByDay = entries.associateBy { it.entry.dayOfMonth.toInt() }
            val yearInt = month.year.toInt()
            val monthInt = month.month.toInt()
            val totalDays = month.daysInMonth.toInt()

            // --- PAGE 1: Full Monthly Day-by-Day Table ---
            var pageNumber = 1
            val page1 = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            val canvas = page1.canvas

            canvas.drawRoundRect(marginX, 20f, pageWidth - marginX, 86f, 8f, 8f, headerBgPaint)
            canvas.drawText("YOUR EXPENSES — MONTHLY REPORT", marginX + 14f, 41f, titlePaint)
            val monthTitle = "${month.monthName} $yearInt  •  $totalDays Days  •  ${totals.loggedDaysCount} Logged Days"
            canvas.drawText(monthTitle, marginX + 14f, 57f, subtitlePaint)
            val ownerLine = buildString {
                append("Name: ")
                append(profile?.fullName?.ifBlank { "—" } ?: "—")
                append("   |   Mobile: ")
                append(profile?.mobileNumber?.ifBlank { "—" } ?: "—")
            }
            canvas.drawText(ownerLine, marginX + 14f, 73f, subtitlePaint)
            subtitlePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("TOTAL", pageWidth - marginX - 14f, 43f, subtitlePaint)
            subtitlePaint.textAlign = Paint.Align.LEFT
            canvas.drawText(DateAndCurrencyUtils.formatInr(totals.grandTotal), pageWidth - marginX - 14f, 65f, goldPaint)

            // Column definitions (sum = 551pt = 595 - 44)
            val colWidths = floatArrayOf(125f, 42f, 42f, 42f, 42f, 42f, 46f, 42f, 52f, 76f)
            val headers = listOf("Date", "Auto", "Train", "Metro", "Tiffin", "Bus", "Launch", "Extra", "Custom", "Total")

            var y = 98f
            val headerHeight = 20f
            canvas.drawRect(marginX, y, marginX + tableWidth, y + headerHeight, tableHeaderPaint)

            var x = marginX
            for (i in headers.indices) {
                if (i == 0) {
                    colHeaderTextPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(headers[i], x + 5f, y + 13f, colHeaderTextPaint)
                } else {
                    colHeaderTextPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(headers[i], x + colWidths[i] - 4f, y + 13f, colHeaderTextPaint)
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

                val item = entryByDay[day]
                val dateStr = DateAndCurrencyUtils.formatShortDate(yearInt, monthInt, day) + ", $yearInt"
                val baseline = y + 13.5f
                var cx = marginX

                canvas.drawText(dateStr, cx + 5f, baseline, cellTextPaint)
                cx += colWidths[0]

                val values = if (item == null) {
                    listOf("", "", "", "", "", "", "", "", "₹ -")
                } else {
                    val entry = item.entry
                    val launchCell = when {
                        entry.launchTag.isNotBlank() && entry.launchAmount <= 0.005 -> entry.launchTag.take(7)
                        entry.launchTag.isNotBlank() -> "${entry.launchTag.take(4)} ${DateAndCurrencyUtils.formatAmountRaw(entry.launchAmount)}"
                        else -> DateAndCurrencyUtils.formatAmountRaw(entry.launchAmount)
                    }
                    val rowSum = item.computedTotal()
                    listOf(
                        DateAndCurrencyUtils.formatAmountRaw(entry.autoAmount),
                        DateAndCurrencyUtils.formatAmountRaw(entry.trainAmount),
                        DateAndCurrencyUtils.formatAmountRaw(entry.metroAmount),
                        DateAndCurrencyUtils.formatAmountRaw(entry.tiffinAmount),
                        DateAndCurrencyUtils.formatAmountRaw(entry.busAmount),
                        launchCell,
                        DateAndCurrencyUtils.formatAmountRaw(entry.extraAmount),
                        DateAndCurrencyUtils.formatAmountRaw(item.customCostsTotal),
                        if (rowSum <= 0.005) "₹ -" else DateAndCurrencyUtils.formatInr(rowSum)
                    )
                }

                for (idx in values.indices) {
                    val width = colWidths[idx + 1]
                    canvas.drawLine(cx, y, cx, y + rowHeight, gridLinePaint)
                    canvas.drawText(values[idx], cx + width - 4f, baseline, cellNumPaint)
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
            canvas.drawText("TOTAL", tx + 5f, totalBaseline, totalTextPaint)
            tx += colWidths[0]

            val totalCells = listOf(
                formatTotalCell(totals.autoTotal),
                formatTotalCell(totals.trainTotal),
                formatTotalCell(totals.metroTotal),
                formatTotalCell(totals.tiffinTotal),
                formatTotalCell(totals.busTotal),
                formatTotalCell(totals.launchTotal),
                formatTotalCell(totals.extraTotal),
                formatTotalCell(totals.customTotal),
                DateAndCurrencyUtils.formatInr(totals.grandTotal)
            )
            for (idx in totalCells.indices) {
                val width = colWidths[idx + 1]
                canvas.drawLine(tx, y, tx, y + totalHeight, gridLinePaint)
                canvas.drawText(totalCells[idx], tx + width - 4f, totalBaseline, totalNumPaint)
                tx += width
            }

            drawPdfFooter(canvas, marginX, pageWidth, pageHeight, pdfFile.name, footerPaint)
            pdfDocument.finishPage(page1)

            // --- ADDITIONAL PAGE(S): Custom Costs Breakdown ---
            val daysWithCustomCosts = entries
                .filter { it.customCosts.isNotEmpty() }
                .sortedBy { it.entry.dayOfMonth }

            if (daysWithCustomCosts.isNotEmpty()) {
                val flatRows = mutableListOf<Triple<String, String, Double>>()
                for (item in daysWithCustomCosts) {
                    val dateLabel = DateAndCurrencyUtils.formatCardDate(yearInt, monthInt, item.entry.dayOfMonth.toInt())
                    for (cost in item.sortedCustomCosts) {
                        flatRows.add(Triple(dateLabel, cost.name, cost.amount))
                    }
                }

                val customColWidths = floatArrayOf(130f, 321f, 100f)
                val customRowHeight = 21f
                val maxY = pageHeight - 62f

                var rowIndex = 0
                while (rowIndex < flatRows.size) {
                    pageNumber++
                    val cPage = pdfDocument.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    )
                    val cCanvas = cPage.canvas

                    cCanvas.drawRoundRect(marginX, 20f, pageWidth - marginX, 74f, 8f, 8f, headerBgPaint)
                    cCanvas.drawText("CUSTOM COSTS BREAKDOWN", marginX + 14f, 42f, titlePaint)
                    cCanvas.drawText(
                        "${month.monthName} $yearInt  •  ${flatRows.size} Custom Cost Items",
                        marginX + 14f,
                        59f,
                        subtitlePaint
                    )
                    cCanvas.drawText(
                        DateAndCurrencyUtils.formatInr(totals.customTotal),
                        pageWidth - marginX - 14f,
                        56f,
                        goldPaint
                    )

                    var cy = 88f
                    cCanvas.drawRect(marginX, cy, marginX + tableWidth, cy + 20f, tableHeaderPaint)
                    colHeaderTextPaint.textAlign = Paint.Align.LEFT
                    cCanvas.drawText("Date", marginX + 6f, cy + 13f, colHeaderTextPaint)
                    cCanvas.drawText("Custom Cost Name", marginX + customColWidths[0] + 6f, cy + 13f, colHeaderTextPaint)
                    colHeaderTextPaint.textAlign = Paint.Align.RIGHT
                    cCanvas.drawText("Amount", marginX + tableWidth - 6f, cy + 13f, colHeaderTextPaint)
                    cy += 20f

                    var localRow = 0
                    while (rowIndex < flatRows.size && cy + customRowHeight <= maxY) {
                        val (dateLabel, costName, costAmount) = flatRows[rowIndex]
                        if (localRow % 2 == 1) {
                            cCanvas.drawRect(marginX, cy, marginX + tableWidth, cy + customRowHeight, zebraRowPaint)
                        }
                        cCanvas.drawRect(marginX, cy, marginX + tableWidth, cy + customRowHeight, gridLinePaint)

                        val base = cy + 14f
                        cCanvas.drawText(dateLabel, marginX + 6f, base, cellBoldTextPaint)
                        cCanvas.drawLine(marginX + customColWidths[0], cy, marginX + customColWidths[0], cy + customRowHeight, gridLinePaint)
                        cCanvas.drawText(costName.take(58), marginX + customColWidths[0] + 6f, base, cellTextPaint)
                        val amtColX = marginX + customColWidths[0] + customColWidths[1]
                        cCanvas.drawLine(amtColX, cy, amtColX, cy + customRowHeight, gridLinePaint)
                        cCanvas.drawText(DateAndCurrencyUtils.formatInr(costAmount), marginX + tableWidth - 6f, base, cellNumPaint)

                        cy += customRowHeight
                        rowIndex++
                        localRow++
                    }

                    if (rowIndex == flatRows.size) {
                        cCanvas.drawRect(marginX, cy, marginX + tableWidth, cy + 24f, totalRowPaint)
                        cCanvas.drawRect(marginX, cy, marginX + tableWidth, cy + 24f, gridLinePaint)
                        cCanvas.drawText("TOTAL CUSTOM COSTS", marginX + 6f, cy + 15.5f, totalTextPaint)
                        cCanvas.drawText(
                            DateAndCurrencyUtils.formatInr(totals.customTotal),
                            marginX + tableWidth - 6f,
                            cy + 15.5f,
                            totalNumPaint
                        )
                    }

                    drawPdfFooter(cCanvas, marginX, pageWidth, pageHeight, "${pdfFile.name} (Page $pageNumber)", footerPaint)
                    pdfDocument.finishPage(cPage)
                }
            }

            // --- ADDITIONAL PAGE(S): Daily Remarks & Duty Notes ---
            val daysWithRemarks = entries
                .filter { it.entry.note.isNotBlank() }
                .sortedBy { it.entry.dayOfMonth }

            if (daysWithRemarks.isNotEmpty()) {
                val remarkColWidths = floatArrayOf(125f, 336f, 90f)
                val maxNoteTextWidth = remarkColWidths[1] - 12f
                val lineHeight = 11.5f
                val maxY = pageHeight - 50f

                var remarkIndex = 0
                while (remarkIndex < daysWithRemarks.size) {
                    pageNumber++
                    val rPage = pdfDocument.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    )
                    val rCanvas = rPage.canvas

                    rCanvas.drawRoundRect(marginX, 20f, pageWidth - marginX, 74f, 8f, 8f, headerBgPaint)
                    rCanvas.drawText("DAILY REMARKS & DUTY NOTES", marginX + 14f, 42f, titlePaint)
                    rCanvas.drawText(
                        "${month.monthName} $yearInt  •  ${daysWithRemarks.size} Days with Remarks",
                        marginX + 14f,
                        59f,
                        subtitlePaint
                    )
                    rCanvas.drawText(
                        DateAndCurrencyUtils.formatInr(totals.grandTotal),
                        pageWidth - marginX - 14f,
                        56f,
                        goldPaint
                    )

                    var ry = 88f
                    rCanvas.drawRect(marginX, ry, marginX + tableWidth, ry + 20f, tableHeaderPaint)
                    colHeaderTextPaint.textAlign = Paint.Align.LEFT
                    rCanvas.drawText("Date", marginX + 6f, ry + 13f, colHeaderTextPaint)
                    rCanvas.drawText("Duty / Remark Note", marginX + remarkColWidths[0] + 6f, ry + 13f, colHeaderTextPaint)
                    colHeaderTextPaint.textAlign = Paint.Align.RIGHT
                    rCanvas.drawText("Day Total", marginX + tableWidth - 6f, ry + 13f, colHeaderTextPaint)
                    ry += 20f

                    var localRow = 0
                    while (remarkIndex < daysWithRemarks.size) {
                        val item = daysWithRemarks[remarkIndex]
                        val dateLabel = DateAndCurrencyUtils.formatCardDate(
                            yearInt,
                            monthInt,
                            item.entry.dayOfMonth.toInt()
                        )
                        val wrappedLines = wrapPdfText(item.entry.note.trim(), cellTextPaint, maxNoteTextWidth)
                        val rowH = maxOf(22f, wrappedLines.size * lineHeight + 10f)
                        if (localRow > 0 && ry + rowH > maxY) {
                            break
                        }

                        if (localRow % 2 == 1) {
                            rCanvas.drawRect(marginX, ry, marginX + tableWidth, ry + rowH, zebraRowPaint)
                        }
                        rCanvas.drawRect(marginX, ry, marginX + tableWidth, ry + rowH, gridLinePaint)

                        rCanvas.drawText(dateLabel, marginX + 6f, ry + 14f, cellBoldTextPaint)
                        rCanvas.drawLine(marginX + remarkColWidths[0], ry, marginX + remarkColWidths[0], ry + rowH, gridLinePaint)

                        var textY = ry + 13.5f
                        for (line in wrappedLines) {
                            rCanvas.drawText(line, marginX + remarkColWidths[0] + 6f, textY, cellTextPaint)
                            textY += lineHeight
                        }

                        val totalColX = marginX + remarkColWidths[0] + remarkColWidths[1]
                        rCanvas.drawLine(totalColX, ry, totalColX, ry + rowH, gridLinePaint)
                        rCanvas.drawText(
                            DateAndCurrencyUtils.formatInr(item.computedTotal()),
                            marginX + tableWidth - 6f,
                            ry + 14f,
                            cellNumPaint
                        )

                        ry += rowH
                        remarkIndex++
                        localRow++
                    }

                    drawPdfFooter(rCanvas, marginX, pageWidth, pageHeight, "${pdfFile.name} (Page $pageNumber)", footerPaint)
                    pdfDocument.finishPage(rPage)
                }
            }

            FileOutputStream(pdfFile).use { out ->
                pdfDocument.writeTo(out)
                out.flush()
            }
            return pdfFile
        } catch (e: Exception) {
            if (pdfFile.exists()) {
                runCatching { pdfFile.delete() }
            }
            throw e
        } finally {
            pdfDocument.close()
        }
    }

    private fun wrapPdfText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return listOf("")
        val result = mutableListOf<String>()
        for (paragraph in text.split('\n')) {
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                result.add("")
                continue
            }
            var currentLine = StringBuilder()
            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    currentLine = StringBuilder(candidate)
                } else {
                    if (currentLine.isNotEmpty()) {
                        result.add(currentLine.toString())
                    }
                    // Handle single very long token gracefully
                    if (paint.measureText(word) <= maxWidth) {
                        currentLine = StringBuilder(word)
                    } else {
                        var chunk = StringBuilder()
                        for (ch in word) {
                            if (paint.measureText(chunk.toString() + ch) <= maxWidth) {
                                chunk.append(ch)
                            } else {
                                if (chunk.isNotEmpty()) result.add(chunk.toString())
                                chunk = StringBuilder().append(ch)
                            }
                        }
                        currentLine = chunk
                    }
                }
            }
            if (currentLine.isNotEmpty()) {
                result.add(currentLine.toString())
            }
        }
        return result.ifEmpty { listOf("") }
    }

    private fun drawPdfFooter(
        canvas: android.graphics.Canvas,
        marginX: Float,
        pageWidth: Int,
        pageHeight: Int,
        rightText: String,
        footerPaint: Paint
    ) {
        val footerY = pageHeight - 16f
        footerPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("Created by Soumajit Maity  •  Mobile: 7585081578", marginX, footerY, footerPaint)
        footerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("File: $rightText", pageWidth - marginX, footerY, footerPaint)
        footerPaint.textAlign = Paint.Align.LEFT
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
