package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.ExpenseRepository
import com.example.data.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MonthSheetScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.theme.YourExpensesTheme
import com.example.ui.viewmodel.ExpensesViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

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
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var autoSignInChecked by remember { mutableStateOf(Firebase.auth.currentUser != null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { autoSignInChecked = true },
                onUnauthenticated = { autoSignInChecked = true },
                scope = scope
            )
        } else {
            autoSignInChecked = true
        }
    }

    val user = currentUser
    if (!autoSignInChecked && user == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateFlow updates automatically */ })
    } else {
        val uid = user.uid
        val displayNameHint = user.displayName ?: ""
        key(uid) {
            AuthenticatedExpensesApp(
                currentUserId = uid,
                defaultDisplayName = displayNameHint,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedExpensesApp(
    currentUserId: String,
    defaultDisplayName: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: ExpensesViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ExpensesViewModel(
                    repository = ExpenseRepository(db),
                    currentUserId = currentUserId,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val monthsState by viewModel.monthsState.collectAsStateWithLifecycle()
    val selectedMonthId by viewModel.selectedMonthId.collectAsStateWithLifecycle()
    val entriesState by viewModel.selectedMonthEntriesState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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
                    initialName = defaultDisplayName,
                    isSaving = isSaving,
                    onSaveProfile = { name, mobile ->
                        viewModel.saveProfile(name, mobile)
                    }
                )
            } else {
                val months = (monthsState as? UiState.Success)?.data ?: emptyList()
                val activeMonth = selectedMonthId?.let { id -> months.firstOrNull { it.id == id } }

                if (activeMonth != null) {
                    MonthSheetScreen(
                        month = activeMonth,
                        entriesState = entriesState,
                        isSaving = isSaving,
                        snackbarHostState = snackbarHostState,
                        onBack = { viewModel.closeMonth() },
                        onSaveEntry = { input, existing, onSaved ->
                            viewModel.saveExpenseEntry(activeMonth, input, existing, onSaved)
                        },
                        onDeleteEntry = { day ->
                            viewModel.deleteExpenseEntry(activeMonth, day)
                        },
                        onExportPdf = { entries ->
                            viewModel.exportAndSharePdf(context, activeMonth, entries)
                        },
                        onShareCsv = { entries ->
                            viewModel.shareMonthlyCsv(context, activeMonth, entries)
                        }
                    )
                } else {
                    DashboardScreen(
                        profile = userProfile,
                        monthsState = monthsState,
                        isSaving = isSaving,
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
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}
