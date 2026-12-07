package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportedPdfItem(
    val filePath: String,
    val fileName: String,
    val monthYearLabel: String,
    val exportDateFormatted: String,
    val fileSizeBytes: Long,
    val lastModifiedMillis: Long
) {
    val file: File
        get() = File(filePath)
}

/**
 * Manages persistent, app-owned exported PDF files inside:
 *   filesDir/Your Expenses/Exported PDFs/
 *
 * Completely independent from Room database records and cache directories so
 * exported PDFs survive app restarts and cache clearing until manually deleted.
 */
object ExportedPdfManager {

    private const val ROOT_FOLDER = "Your Expenses"
    private const val PDF_SUBFOLDER = "Exported PDFs"

    private val REPORT_FILENAME_REGEX = Regex(
        """^([A-Za-z]+)_(\d{4})_Expense_Report(?:_\d+)?\.pdf$""",
        RegexOption.IGNORE_CASE
    )

    fun getExportedPdfsDirectory(context: Context): File {
        val dir = File(File(context.filesDir, ROOT_FOLDER), PDF_SUBFOLDER)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Allocates a unique PDF File inside Your Expenses/Exported PDFs/ without
     * overwriting any previously exported report for the same month:
     *   December_2026_Expense_Report.pdf
     *   December_2026_Expense_Report_02.pdf
     *   December_2026_Expense_Report_03.pdf
     */
    fun buildUniquePdfFile(context: Context, monthName: String, year: Int): File {
        val dir = getExportedPdfsDirectory(context)
        val safeMonth = monthName.trim().replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Month" }
        val basePrefix = "${safeMonth}_${year}_Expense_Report"

        val primary = File(dir, "$basePrefix.pdf")
        if (!primary.exists()) {
            return primary
        }

        for (index in 2..9999) {
            val suffix = String.format(Locale.US, "%02d", index)
            val candidate = File(dir, "${basePrefix}_$suffix.pdf")
            if (!candidate.exists()) {
                return candidate
            }
        }

        return File(dir, "${basePrefix}_${System.currentTimeMillis()}.pdf")
    }

    fun listExportedPdfs(context: Context): List<ExportedPdfItem> {
        val dir = getExportedPdfsDirectory(context)
        val files = dir.listFiles() ?: return emptyList()
        val dateFormatter = SimpleDateFormat("dd MMMM yyyy", Locale.ENGLISH)

        return files
            .filter { it.isFile && it.name.endsWith(".pdf", ignoreCase = true) && it.length() > 0L }
            .sortedWith(
                compareByDescending<File> { it.lastModified() }
                    .thenByDescending { it.name }
            )
            .map { file ->
                val modified = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                ExportedPdfItem(
                    filePath = file.absolutePath,
                    fileName = file.name,
                    monthYearLabel = parseMonthYearLabel(file.name),
                    exportDateFormatted = dateFormatter.format(Date(modified)),
                    fileSizeBytes = file.length().coerceAtLeast(0L),
                    lastModifiedMillis = modified
                )
            }
    }

    fun parseMonthYearLabel(fileName: String): String {
        val match = REPORT_FILENAME_REGEX.matchEntire(fileName)
        if (match != null) {
            val rawMonth = match.groupValues[1]
            val year = match.groupValues[2]
            val normalizedMonth = DateAndCurrencyUtils.MONTH_NAMES.firstOrNull {
                it.equals(rawMonth, ignoreCase = true)
            } ?: rawMonth
            return "$normalizedMonth $year"
        }
        return fileName.removeSuffix(".pdf").replace('_', ' ')
    }

    fun deletePdf(context: Context, item: ExportedPdfItem): Result<Unit> {
        return runCatching {
            val target = item.file
            if (!target.exists()) {
                throw IllegalStateException("PDF file is already missing.")
            }
            val expectedRoot = getExportedPdfsDirectory(context).canonicalPath
            val targetCanonical = target.canonicalPath
            if (!targetCanonical.startsWith(expectedRoot + File.separator)) {
                throw SecurityException("Refusing to delete file outside Exported PDFs folder.")
            }
            val deleted = target.delete()
            if (!deleted && target.exists()) {
                throw IllegalStateException("Could not delete ${item.fileName}.")
            }
        }
    }

    fun copyPdfToUri(context: Context, item: ExportedPdfItem, targetUri: Uri): Result<Unit> {
        return runCatching {
            val source = item.file
            if (!source.exists() || !source.canRead()) {
                throw IllegalStateException("PDF file is missing or inaccessible.")
            }
            val out = context.contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Unable to open destination location for writing.")
            out.use { outputStream ->
                FileInputStream(source).use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
                outputStream.flush()
            }
        }
    }

    fun sharePdf(context: Context, item: ExportedPdfItem): Result<Unit> {
        return runCatching {
            val file = item.file
            if (!file.exists() || !file.canRead()) {
                throw IllegalStateException("PDF file is missing or inaccessible.")
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, item.fileName.removeSuffix(".pdf"))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${item.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
