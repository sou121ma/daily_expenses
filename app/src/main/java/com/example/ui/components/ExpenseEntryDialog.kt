package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DateAndCurrencyUtils
import com.example.data.ExpenseEntry
import com.example.data.ExpenseEntryInput
import com.example.data.ExpenseMonth
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ExpenseEntryDialog(
    month: ExpenseMonth,
    initialDay: Int,
    entriesByDay: Map<Int, ExpenseEntry>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (ExpenseEntryInput, ExpenseEntry?) -> Unit,
    onDelete: (Int) -> Unit
) {
    val totalDays = month.daysInMonth.toInt()
    val yearInt = month.year.toInt()
    val monthInt = month.month.toInt()

    var selectedDay by remember(initialDay) { mutableIntStateOf(initialDay.coerceIn(1, totalDays)) }
    var dayPickerExpanded by remember { mutableStateOf(false) }

    var autoText by remember { mutableStateOf("") }
    var trainText by remember { mutableStateOf("") }
    var metroText by remember { mutableStateOf("") }
    var tiffinText by remember { mutableStateOf("") }
    var busText by remember { mutableStateOf("") }
    var launchText by remember { mutableStateOf("") }
    var isBankLaunch by remember { mutableStateOf(false) }
    var extraText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val existingForDay = entriesByDay[selectedDay]

    LaunchedEffect(selectedDay, existingForDay) {
        if (existingForDay != null) {
            autoText = DateAndCurrencyUtils.formatAmountRaw(existingForDay.autoAmount)
            trainText = DateAndCurrencyUtils.formatAmountRaw(existingForDay.trainAmount)
            metroText = DateAndCurrencyUtils.formatAmountRaw(existingForDay.metroAmount)
            tiffinText = DateAndCurrencyUtils.formatAmountRaw(existingForDay.tiffinAmount)
            busText = DateAndCurrencyUtils.formatAmountRaw(existingForDay.busAmount)
            launchText = DateAndCurrencyUtils.formatAmountRaw(existingForDay.launchAmount)
            isBankLaunch = existingForDay.launchTag.equals("Bank", ignoreCase = true)
            extraText = DateAndCurrencyUtils.formatAmountRaw(existingForDay.extraAmount)
            noteText = existingForDay.note
        } else {
            autoText = ""
            trainText = ""
            metroText = ""
            tiffinText = ""
            busText = ""
            launchText = ""
            isBankLaunch = false
            extraText = ""
            noteText = ""
        }
    }

    val autoVal = parseAmount(autoText)
    val trainVal = parseAmount(trainText)
    val metroVal = parseAmount(metroText)
    val tiffinVal = parseAmount(tiffinText)
    val busVal = parseAmount(busText)
    val launchVal = if (isBankLaunch) 0.0 else parseAmount(launchText)
    val extraVal = parseAmount(extraText)
    val liveTotal = autoVal + trainVal + metroVal + tiffinVal + busVal + launchVal + extraVal

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp)
                .testTag("expense_entry_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (existingForDay == null) {
                            stringResource(R.string.expense_dialog_add_title)
                        } else {
                            stringResource(R.string.expense_dialog_edit_title)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("expense_dialog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_cancel)
                        )
                    }
                }

                // Scrollable Form Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Date Picker Row
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (selectedDay > 1) selectedDay-- },
                                enabled = selectedDay > 1,
                                modifier = Modifier.testTag("dialog_prev_day_button")
                            ) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous day")
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                TextButton(
                                    onClick = { dayPickerExpanded = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dialog_date_selector")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarToday,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = DateAndCurrencyUtils.formatExcelDate(yearInt, monthInt, selectedDay),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                DropdownMenu(
                                    expanded = dayPickerExpanded,
                                    onDismissRequest = { dayPickerExpanded = false },
                                    modifier = Modifier.heightIn(max = 320.dp)
                                ) {
                                    for (d in 1..totalDays) {
                                        val logged = entriesByDay.containsKey(d)
                                        val label = DateAndCurrencyUtils.formatExcelDate(yearInt, monthInt, d)
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (logged) "$label  •  Recorded" else label,
                                                    fontWeight = if (d == selectedDay) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                selectedDay = d
                                                dayPickerExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { if (selectedDay < totalDays) selectedDay++ },
                                enabled = selectedDay < totalDays,
                                modifier = Modifier.testTag("dialog_next_day_button")
                            ) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next day")
                            }
                        }
                    }

                    // 2-Column Category Inputs matching Excel columns
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AmountField(
                            value = autoText,
                            onValueChange = { autoText = sanitizeDecimal(it) },
                            label = stringResource(R.string.label_auto),
                            testTag = "input_auto",
                            modifier = Modifier.weight(1f)
                        )
                        AmountField(
                            value = trainText,
                            onValueChange = { trainText = sanitizeDecimal(it) },
                            label = stringResource(R.string.label_train),
                            testTag = "input_train",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AmountField(
                            value = metroText,
                            onValueChange = { metroText = sanitizeDecimal(it) },
                            label = stringResource(R.string.label_metro),
                            testTag = "input_metro",
                            modifier = Modifier.weight(1f)
                        )
                        AmountField(
                            value = tiffinText,
                            onValueChange = { tiffinText = sanitizeDecimal(it) },
                            label = stringResource(R.string.label_tiffin),
                            testTag = "input_tiffin",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AmountField(
                            value = busText,
                            onValueChange = { busText = sanitizeDecimal(it) },
                            label = stringResource(R.string.label_bus),
                            testTag = "input_bus",
                            modifier = Modifier.weight(1f)
                        )
                        AmountField(
                            value = extraText,
                            onValueChange = { extraText = sanitizeDecimal(it) },
                            label = stringResource(R.string.label_extra),
                            testTag = "input_extra",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Launch + Quick "Bank" Chip matching user's November sheet
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AmountField(
                            value = if (isBankLaunch) "" else launchText,
                            onValueChange = {
                                isBankLaunch = false
                                launchText = sanitizeDecimal(it)
                            },
                            label = stringResource(R.string.label_launch),
                            enabled = !isBankLaunch,
                            placeholder = if (isBankLaunch) "Bank" else "0",
                            testTag = "input_launch",
                            modifier = Modifier.weight(1.2f)
                        )
                        FilterChip(
                            selected = isBankLaunch,
                            onClick = {
                                isBankLaunch = !isBankLaunch
                                if (isBankLaunch) launchText = ""
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.label_launch_bank_chip),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("chip_launch_bank")
                        )
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(200) },
                        label = { Text(stringResource(R.string.label_note)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_note")
                    )

                    // Live Auto-Calculated Total Preview
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.label_auto_total),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = DateAndCurrencyUtils.formatInr(liveTotal),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("dialog_live_total_text")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (existingForDay != null) {
                        OutlinedButton(
                            onClick = { onDelete(selectedDay) },
                            enabled = !isSaving,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dialog_delete_entry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_entry),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dialog_cancel_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            val input = ExpenseEntryInput(
                                dayOfMonth = selectedDay,
                                autoAmount = autoVal,
                                trainAmount = trainVal,
                                metroAmount = metroVal,
                                tiffinAmount = tiffinVal,
                                busAmount = busVal,
                                launchAmount = launchVal,
                                launchTag = if (isBankLaunch) "Bank" else "",
                                extraAmount = extraVal,
                                note = noteText.trim()
                            )
                            onSave(input, existingForDay)
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("dialog_save_expense_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_save_changes))
                    }
                }
            }
        }
    }
}

@Composable
private fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = "0"
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        placeholder = { Text(placeholder) },
        enabled = enabled,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.testTag(testTag)
    )
}

private fun sanitizeDecimal(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            sb.append(ch)
        }
    }
    return sb.toString().take(9)
}

private fun parseAmount(raw: String): Double {
    val parsed = raw.trim().toDoubleOrNull() ?: 0.0
    return parsed.coerceIn(0.0, 1_000_000.0)
}
