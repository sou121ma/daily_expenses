package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DateAndCurrencyUtils
import com.example.data.ExpenseRepository
import com.example.data.ExportedPdfItem
import com.example.data.UiState
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExportedPdfFilesScreen
import com.example.ui.screens.MonthSheetScreen
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.theme.YourExpensesTheme
import com.example.ui.viewmodel.ExpensesViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YourExpensesTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    YourExpensesRoot()
                }
            }
        }
    }
}

@Composable
fun YourExpensesRoot() {
    val context = LocalContext.current
    val viewModel: ExpensesViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                ExpensesViewModel(
                    repository = ExpenseRepository(app.applicationContext),
                    appContext = app.applicationContext
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val monthsState by viewModel.monthsState.collectAsStateWithLifecycle()
    val monthTotals by viewModel.monthTotalsState.collectAsStateWithLifecycle()
    val selectedMonthId by viewModel.selectedMonthId.collectAsStateWithLifecycle()
    val entriesState by viewModel.selectedMonthEntriesState.collectAsStateWithLifecycle()
    val storageInfo by viewModel.storageInfo.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isExportingPdf by viewModel.isExportingPdf.collectAsStateWithLifecycle()
    val exportedPdfs by viewModel.exportedPdfs.collectAsStateWithLifecycle()
    val showExportedPdfsScreen by viewModel.showExportedPdfsScreen.collectAsStateWithLifecycle()
    val highlightedPdfPath by viewModel.highlightedPdfPath.collectAsStateWithLifecycle()
    val viewingPdf by viewModel.viewingPdf.collectAsStateWithLifecycle()
    val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
    val isClearingStorage by viewModel.isClearingStorage.collectAsStateWithLifecycle()
    val pendingRestoreBackup by viewModel.pendingRestoreBackup.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingSaveCopyPdf by remember { mutableStateOf<ExportedPdfItem?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.createBackupToUri(uri)
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareRestoreFromUri(uri)
        }
    }

    val savePdfCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pdfToCopy = pendingSaveCopyPdf
        pendingSaveCopyPdf = null
        if (uri != null && pdfToCopy != null) {
            viewModel.copyExportedPdfToUri(pdfToCopy, uri)
        }
    }

    val launchSavePdfCopy: (ExportedPdfItem) -> Unit = { item ->
        pendingSaveCopyPdf = item
        savePdfCopyLauncher.launch(item.fileName)
    }

    LaunchedEffect(viewModel) {
        viewModel.userMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    when (val prof = profileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = prof.message,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        is UiState.Success -> {
            val userProfile = prof.data
            if (userProfile == null) {
                ProfileSetupScreen(
                    isSaving = isSaving,
                    onSaveProfile = { name, mobile ->
                        viewModel.saveProfile(name, mobile)
                    }
                )
            } else {
                val months = (monthsState as? UiState.Success)?.data ?: emptyList()
                val activeMonth = selectedMonthId?.let { id -> months.firstOrNull { it.id == id } }
                val activePdfViewer = viewingPdf

                when {
                    activePdfViewer != null -> {
                        PdfViewerScreen(
                            pdfItem = activePdfViewer,
                            snackbarHostState = snackbarHostState,
                            onBack = { viewModel.closePdfViewer() },
                            onShare = { viewModel.shareExportedPdf(context, activePdfViewer) },
                            onSaveCopy = { launchSavePdfCopy(activePdfViewer) }
                        )
                    }

                    showExportedPdfsScreen -> {
                        ExportedPdfFilesScreen(
                            pdfFiles = exportedPdfs,
                            highlightedFilePath = highlightedPdfPath,
                            snackbarHostState = snackbarHostState,
                            onBack = { viewModel.closeExportedPdfsScreen() },
                            onViewPdf = { item -> viewModel.openPdfViewer(item) },
                            onSharePdf = { item -> viewModel.shareExportedPdf(context, item) },
                            onSavePdfCopy = { item -> launchSavePdfCopy(item) },
                            onDeletePdf = { item -> viewModel.deleteExportedPdf(item) }
                        )
                    }

                    activeMonth != null -> {
                        MonthSheetScreen(
                            month = activeMonth,
                            entriesState = entriesState,
                            isSaving = isSaving,
                            isExportingPdf = isExportingPdf,
                            snackbarHostState = snackbarHostState,
                            onBack = { viewModel.closeMonth() },
                            onSaveEntry = { input, existing, onSaved ->
                                viewModel.saveExpenseEntry(activeMonth, input, existing, onSaved)
                            },
                            onDeleteEntry = { day ->
                                viewModel.deleteExpenseEntry(activeMonth, day)
                            },
                            onExportPdf = { entries ->
                                viewModel.exportMonthlyPdf(activeMonth, entries)
                            },
                            onOpenExportedPdfs = {
                                viewModel.openExportedPdfsScreen()
                            },
                            onShareCsv = { entries ->
                                viewModel.shareMonthlyCsv(context, activeMonth, entries)
                            }
                        )
                    }

                    else -> {
                        DashboardScreen(
                            profile = userProfile,
                            monthsState = monthsState,
                            monthTotals = monthTotals,
                            storageInfo = storageInfo,
                            isSaving = isSaving,
                            isBackupBusy = isBackupBusy,
                            isClearingStorage = isClearingStorage,
                            pendingRestoreBackup = pendingRestoreBackup,
                            snackbarHostState = snackbarHostState,
                            onEditProfile = { name, mobile ->
                                viewModel.saveProfile(name, mobile)
                            },
                            onAddMonth = { year, month ->
                                viewModel.addNewMonth(year, month, openImmediately = true)
                            },
                            onOpenMonth = { month ->
                                viewModel.openMonth(month.id)
                            },
                            onDeleteMonth = { month ->
                                viewModel.deleteMonth(month)
                            },
                            onCreateBackup = {
                                createBackupLauncher.launch(DateAndCurrencyUtils.buildBackupFileName())
                            },
                            onRestoreBackup = {
                                restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onConfirmRestore = {
                                viewModel.confirmRestoreBackup()
                            },
                            onCancelRestore = {
                                viewModel.cancelPendingRestore()
                            },
                            onClearTempCache = {
                                viewModel.clearTemporaryFilesAndCache()
                            },
                            onNotifyMessage = { msg ->
                                viewModel.notifyMessage(msg)
                            }
                        )
                    }
                }
            }
        }
    }
}
