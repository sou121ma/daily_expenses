package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CreatorFooter

@Composable
fun ProfileSetupScreen(
    isSaving: Boolean,
    onSaveProfile: (fullName: String, mobileNumber: String) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var mobileNumber by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var mobileError by remember { mutableStateOf<String?>(null) }

    val nameRequiredMsg = stringResource(R.string.error_name_required)
    val mobileInvalidMsg = stringResource(R.string.error_mobile_invalid)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBox,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(28.dp)
                        )
                    }

                    Text(
                        text = stringResource(R.string.profile_setup_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.profile_setup_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it.take(80)
                            nameError = null
                        },
                        label = { Text(stringResource(R.string.label_full_name)) },
                        placeholder = { Text(stringResource(R.string.placeholder_full_name)) },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        isError = nameError != null,
                        supportingText = nameError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    OutlinedTextField(
                        value = mobileNumber,
                        onValueChange = { input ->
                            mobileNumber = input.filter { it.isDigit() }.take(10)
                            mobileError = null
                        },
                        label = { Text(stringResource(R.string.label_mobile_number)) },
                        placeholder = { Text(stringResource(R.string.placeholder_mobile_number)) },
                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                        isError = mobileError != null,
                        supportingText = {
                            Text(
                                text = mobileError ?: "${mobileNumber.length}/10 digits"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_mobile_input")
                    )

                    Button(
                        onClick = {
                            val trimmedName = fullName.trim()
                            val digitsMobile = mobileNumber.filter { it.isDigit() }
                            var valid = true
                            if (trimmedName.isEmpty()) {
                                nameError = nameRequiredMsg
                                valid = false
                            }
                            if (digitsMobile.length != 10) {
                                mobileError = mobileInvalidMsg
                                valid = false
                            }
                            if (valid) {
                                onSaveProfile(trimmedName, digitsMobile)
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("profile_continue_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.action_continue),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            CreatorFooter()
        }
    }
}

@Composable
fun EditProfileDialog(
    currentName: String,
    currentMobile: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (fullName: String, mobileNumber: String) -> Unit
) {
    var fullName by remember(currentName) { mutableStateOf(currentName) }
    var mobileNumber by remember(currentMobile) {
        mutableStateOf(currentMobile.filter { it.isDigit() }.take(10))
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    var mobileError by remember { mutableStateOf<String?>(null) }

    val nameRequiredMsg = stringResource(R.string.error_name_required)
    val mobileInvalidMsg = stringResource(R.string.error_mobile_invalid)

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.edit_profile_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it.take(80)
                        nameError = null
                    },
                    label = { Text(stringResource(R.string.label_full_name)) },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input")
                )
                OutlinedTextField(
                    value = mobileNumber,
                    onValueChange = { input ->
                        mobileNumber = input.filter { it.isDigit() }.take(10)
                        mobileError = null
                    },
                    label = { Text(stringResource(R.string.label_mobile_number)) },
                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                    isError = mobileError != null,
                    supportingText = {
                        Text(
                            text = mobileError ?: "${mobileNumber.length}/10 digits"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_mobile_input")
                )

                val savedDigits = currentMobile.filter { it.isDigit() }
                if (mobileNumber.isNotEmpty() && mobileNumber != savedDigits) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_mobile_change_warning")
                    ) {
                        Text(
                            text = stringResource(
                                R.string.profile_mobile_change_warning,
                                savedDigits
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = fullName.trim()
                    val digitsMobile = mobileNumber.filter { it.isDigit() }
                    var valid = true
                    if (trimmedName.isEmpty()) {
                        nameError = nameRequiredMsg
                        valid = false
                    }
                    if (digitsMobile.length != 10) {
                        mobileError = mobileInvalidMsg
                        valid = false
                    }
                    if (valid) {
                        onConfirm(trimmedName, digitsMobile)
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("edit_profile_confirm_button")
            ) {
                Text(stringResource(R.string.action_save_changes))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier.testTag("edit_profile_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
