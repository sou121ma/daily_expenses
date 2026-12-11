package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupRestoreManager
import com.example.data.DateAndCurrencyUtils
import com.example.data.ExpenseEntry
import com.example.data.ExpenseEntryInput
import com.example.data.ExpenseEntryWithCustomCosts
import com.example.data.ExpenseMonth
import com.example.data.ExpenseRepository
import com.example.data.ExportedPdfItem
import com.example.data.ExportedPdfManager
import com.example.data.MonthlyFileExporter
import com.example.data.StorageCacheManager
import com.example.data.StorageInfo
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.ValidatedBackup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class ExpensesViewModel(
    private val repository: ExpenseRepository,
    private val appContext: Context
) : ViewModel() {

    private val _selectedMonthId = MutableStateFlow<String?>(null)
    val selectedMonthId: StateFlow<String?> = _selectedMonthId.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isExportingPdf = MutableStateFlow(false)
    val isExportingPdf: StateFlow<Boolean> = _isExportingPdf.asStateFlow()

    private val _exportedPdfs = MutableStateFlow<List<ExportedPdfItem>>(emptyList())
    val exportedPdfs: StateFlow<List<ExportedPdfItem>> = _exportedPdfs.asStateFlow()

    private val _showExportedPdfsScreen = MutableStateFlow(false)
    val showExportedPdfsScreen: StateFlow<Boolean> = _showExportedPdfsScreen.asStateFlow()

    private val _highlightedPdfPath = MutableStateFlow<String?>(null)
    val highlightedPdfPath: StateFlow<String?> = _highlightedPdfPath.asStateFlow()

    private val _viewingPdf = MutableStateFlow<ExportedPdfItem?>(null)
    val viewingPdf: StateFlow<ExportedPdfItem?> = _viewingPdf.asStateFlow()

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    private val _pendingRestoreBackup = MutableStateFlow<ValidatedBackup?>(null)
    val pendingRestoreBackup: StateFlow<ValidatedBackup?> = _pendingRestoreBackup.asStateFlow()

    private val _storageInfo = MutableStateFlow(StorageInfo())
    val storageInfo: StateFlow<StorageInfo> = _storageInfo.asStateFlow()

    private val _isClearingStorage = MutableStateFlow(false)
    val isClearingStorage: StateFlow<Boolean> = _isClearingStorage.asStateFlow()

    private val _userMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val userMessages: SharedFlow<String> = _userMessages.asSharedFlow()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile()
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error loading local profile", error)
            emit(UiState.Error(error.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val monthsState: StateFlow<UiState<List<ExpenseMonth>>> = repository.observeMonths()
        .map<List<ExpenseMonth>, UiState<List<ExpenseMonth>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error loading local monthly sheets", error)
            emit(UiState.Error(error.message ?: "Failed to load monthly sheets"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val monthTotalsState: StateFlow<Map<String, Double>> = repository.observeMonthTotals()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing month totals", error)
            emit(emptyMap())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val selectedMonthEntriesState: StateFlow<UiState<List<ExpenseEntryWithCustomCosts>>> =
        _selectedMonthId
            .flatMapLatest { monthId ->
                if (monthId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeEntries(monthId)
                        .onEach { entries ->
                            val month = (monthsState.value as? UiState.Success)?.data
                                ?.firstOrNull { it.id == monthId }
                            if (month != null) {
                                syncCsvInBackground(month, entries)
                            }
                        }
                        .map<List<ExpenseEntryWithCustomCosts>, UiState<List<ExpenseEntryWithCustomCosts>>> {
                            UiState.Success(it)
                        }
                        .catch { error ->
                            if (error is CancellationException) throw error
                            Log.w(TAG, "Error loading local entries for $monthId", error)
                            emit(UiState.Error(error.message ?: "Failed to load expenses"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        refreshStorageInfo()
        refreshExportedPdfs()
    }

    fun openMonth(monthId: String) {
        _selectedMonthId.value = monthId
    }

    fun closeMonth() {
        _selectedMonthId.value = null
        refreshStorageInfo()
    }

    fun saveProfile(fullName: String, mobileNumber: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProfile(
                fullName = fullName,
                mobileNumber = mobileNumber
            )
            _isSaving.value = false
            result.onSuccess {
                _userMessages.tryEmit("Profile সফলভাবে Save হয়েছে")
                onSaved()
            }.onFailure { err ->
                _userMessages.tryEmit(err.message ?: "Profile Save করা যায়নি")
            }
        }
    }

    fun addNewMonth(year: Int, month: Int, openImmediately: Boolean = true) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createMonth(
                year = year,
                month = month,
                appContext = appContext
            )
            _isSaving.value = false
            result.onSuccess { created ->
                _userMessages.tryEmit("${created.monthName} ${created.year} তৈরি হয়েছে")
                if (openImmediately) {
                    _selectedMonthId.value = created.id
                }
            }.onFailure { err ->
                _userMessages.tryEmit(err.message ?: "নতুন মাস তৈরি করা যায়নি")
            }
        }
    }

    fun deleteMonth(month: ExpenseMonth) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteMonth(month, appContext)
            _isSaving.value = false
            result.onSuccess {
                if (_selectedMonthId.value == month.id) {
                    _selectedMonthId.value = null
                }
                _userMessages.tryEmit("${month.monthName} ${month.year} Delete করা হয়েছে")
            }.onFailure { err ->
                _userMessages.tryEmit(err.message ?: "মাস Delete করা যায়নি")
            }
        }
    }

    fun saveExpenseEntry(
        month: ExpenseMonth,
        input: ExpenseEntryInput,
        existingEntry: ExpenseEntry?,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.upsertEntry(
                month = month,
                input = input,
                existingEntry = existingEntry
            )
            _isSaving.value = false
            result.onSuccess {
                val dateLabel = DateAndCurrencyUtils.formatShortDate(
                    month.year.toInt(),
                    month.month.toInt(),
                    input.dayOfMonth
                )
                _userMessages.tryEmit(
                    "Saved $dateLabel (${DateAndCurrencyUtils.formatInr(input.totalAmount)})"
                )
                onSaved()
            }.onFailure { err ->
                _userMessages.tryEmit(err.message ?: "Could not save expense")
            }
        }
    }

    fun deleteExpenseEntry(month: ExpenseMonth, dayOfMonth: Int) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteEntry(month.id, dayOfMonth)
            _isSaving.value = false
            result.onSuccess {
                val dateLabel = DateAndCurrencyUtils.formatShortDate(
                    month.year.toInt(),
                    month.month.toInt(),
                    dayOfMonth
                )
                _userMessages.tryEmit("Deleted expense for $dateLabel")
            }.onFailure { err ->
                _userMessages.tryEmit(err.message ?: "Could not delete expense")
            }
        }
    }

    fun refreshExportedPdfs() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                ExportedPdfManager.listExportedPdfs(appContext)
            }
            _exportedPdfs.value = list
        }
    }

    fun openExportedPdfsScreen() {
        _highlightedPdfPath.value = null
        refreshExportedPdfs()
        _showExportedPdfsScreen.value = true
    }

    fun closeExportedPdfsScreen() {
        _showExportedPdfsScreen.value = false
        _highlightedPdfPath.value = null
    }

    fun openPdfViewer(item: ExportedPdfItem) {
        if (!item.file.exists() || !item.file.canRead()) {
            _userMessages.tryEmit("PDF file is missing or inaccessible.")
            refreshExportedPdfs()
            return
        }
        _viewingPdf.value = item
    }

    fun closePdfViewer() {
        _viewingPdf.value = null
        refreshExportedPdfs()
    }

    fun exportMonthlyPdf(
        month: ExpenseMonth,
        entries: List<ExpenseEntryWithCustomCosts>
    ) {
        if (_isExportingPdf.value) return
        val profile = (profileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _isExportingPdf.value = true
            try {
                val pdfFile = withContext(Dispatchers.IO) {
                    MonthlyFileExporter.generateMonthlyPdf(appContext, profile, month, entries)
                }
                val updatedList = withContext(Dispatchers.IO) {
                    ExportedPdfManager.listExportedPdfs(appContext)
                }
                _exportedPdfs.value = updatedList
                _highlightedPdfPath.value = pdfFile.absolutePath
                _showExportedPdfsScreen.value = true
                _userMessages.tryEmit("Exported ${pdfFile.name}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to export PDF", e)
                _userMessages.tryEmit("PDF export failed: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                _isExportingPdf.value = false
            }
        }
    }

    fun shareExportedPdf(context: Context, item: ExportedPdfItem) {
        val result = ExportedPdfManager.sharePdf(context, item)
        result.onFailure { err ->
            Log.w(TAG, "Failed to share PDF", err)
            _userMessages.tryEmit(err.message ?: "Unable to share PDF file")
            refreshExportedPdfs()
        }
    }

    fun copyExportedPdfToUri(item: ExportedPdfItem, targetUri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ExportedPdfManager.copyPdfToUri(appContext, item, targetUri)
            }
            result.onSuccess {
                _userMessages.tryEmit("Saved a copy of ${item.fileName}")
            }.onFailure { err ->
                Log.w(TAG, "Failed to copy PDF to SAF URI", err)
                _userMessages.tryEmit("Save failed: ${err.message ?: "Unable to copy PDF"}")
                refreshExportedPdfs()
            }
        }
    }

    fun deleteExportedPdf(item: ExportedPdfItem) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ExportedPdfManager.deletePdf(appContext, item)
            }
            val updatedList = withContext(Dispatchers.IO) {
                ExportedPdfManager.listExportedPdfs(appContext)
            }
            _exportedPdfs.value = updatedList
            if (_viewingPdf.value?.filePath == item.filePath) {
                _viewingPdf.value = null
            }
            if (_highlightedPdfPath.value == item.filePath) {
                _highlightedPdfPath.value = null
            }
            result.onSuccess {
                _userMessages.tryEmit("Deleted ${item.fileName}")
            }.onFailure { err ->
                _userMessages.tryEmit(err.message ?: "Could not delete PDF file")
            }
        }
    }

    fun shareMonthlyCsv(
        context: Context,
        month: ExpenseMonth,
        entries: List<ExpenseEntryWithCustomCosts>
    ) {
        viewModelScope.launch {
            try {
                val csvFile = withContext(Dispatchers.IO) {
                    MonthlyFileExporter.writeMonthlyCsvFile(appContext, month, entries)
                }
                MonthlyFileExporter.shareFile(
                    context = context,
                    file = csvFile,
                    mimeType = "text/csv",
                    chooserTitle = "Share ${month.fileName}"
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to share CSV", e)
                _userMessages.tryEmit("CSV share failed: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    // --- Backup & Restore (SAF) ---

    fun createBackupToUri(uri: Uri) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            val result = withContext(Dispatchers.IO) {
                val jsonRes = repository.buildBackupJson()
                jsonRes.fold(
                    onSuccess = { json -> BackupRestoreManager.writeBackupToUri(appContext, uri, json) },
                    onFailure = { Result.failure(it) }
                )
            }
            _isBackupBusy.value = false
            result.onSuccess {
                _userMessages.tryEmit("JSON Backup সফলভাবে Save হয়েছে")
            }.onFailure { err ->
                Log.e(TAG, "Backup failed", err)
                _userMessages.tryEmit("Backup ব্যর্থ হয়েছে: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun prepareRestoreFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            val result = withContext(Dispatchers.IO) {
                BackupRestoreManager.readAndValidateBackupFromUri(appContext, uri)
            }
            _isBackupBusy.value = false
            result.onSuccess { validated ->
                _pendingRestoreBackup.value = validated
            }.onFailure { err ->
                Log.w(TAG, "Backup validation failed", err)
                _userMessages.tryEmit(err.message ?: "সঠিক Backup JSON ফাইল সিলেক্ট করুন")
            }
        }
    }

    fun cancelPendingRestore() {
        _pendingRestoreBackup.value = null
    }

    fun confirmRestoreBackup() {
        val backup = _pendingRestoreBackup.value ?: return
        viewModelScope.launch {
            _isBackupBusy.value = true
            val result = repository.restoreValidatedBackup(backup, appContext)
            _isBackupBusy.value = false
            _pendingRestoreBackup.value = null
            result.onSuccess {
                _selectedMonthId.value = null
                refreshStorageInfo()
                _userMessages.tryEmit(
                    "Backup Restore সফল: ${backup.monthCount} মাস, ${backup.entryCount} দিন এবং ${backup.customCostCount} Custom Cost পাওয়া গেছে"
                )
            }.onFailure { err ->
                Log.e(TAG, "Restore transaction failed", err)
                _userMessages.tryEmit("Restore ব্যর্থ হয়েছে: ${err.message ?: "কোনো ডেটা পরিবর্তন হয়নি"}")
            }
        }
    }

    // --- Storage & Cache Management ---

    fun refreshStorageInfo() {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) {
                StorageCacheManager.calculateStorage(appContext)
            }
            _storageInfo.value = info
        }
    }

    fun clearTemporaryFilesAndCache() {
        viewModelScope.launch {
            _isClearingStorage.value = true
            val clearResult = withContext(Dispatchers.IO) {
                StorageCacheManager.clearTempAndCache(appContext)
            }
            _storageInfo.value = clearResult.remaining
            _isClearingStorage.value = false

            when {
                clearResult.failedFiles > 0 && clearResult.deletedFiles == 0 -> {
                    _userMessages.tryEmit("Could not delete ${clearResult.failedFiles} cache/temp file(s).")
                }
                clearResult.failedFiles > 0 -> {
                    _userMessages.tryEmit(
                        "Cleared ${DateAndCurrencyUtils.formatStorageSize(clearResult.clearedBytes)}, " +
                            "but ${clearResult.failedFiles} file(s) could not be removed."
                    )
                }
                clearResult.deletedFiles == 0 && clearResult.clearedBytes == 0L -> {
                    _userMessages.tryEmit("Temporary files and cache are already empty.")
                }
                else -> {
                    _userMessages.tryEmit(
                        "Cleared ${DateAndCurrencyUtils.formatStorageSize(clearResult.clearedBytes)} of temporary files & cache."
                    )
                }
            }
        }
    }

    fun notifyMessage(message: String) {
        _userMessages.tryEmit(message)
    }

    private fun syncCsvInBackground(month: ExpenseMonth, entries: List<ExpenseEntryWithCustomCosts>) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                MonthlyFileExporter.writeMonthlyCsvFile(appContext, month, entries)
            } catch (e: Exception) {
                Log.w(TAG, "Background CSV sync warning: ${e.message}")
            }
        }
    }

    private companion object {
        const val TAG = "ExpensesVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
