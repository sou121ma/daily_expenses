package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateAndCurrencyUtils
import com.example.data.ExpenseEntry
import com.example.data.ExpenseEntryInput
import com.example.data.ExpenseEntryWithCustomCosts
import com.example.data.ExpenseMonth
import com.example.data.MonthTotals
import com.example.data.UiState
import com.example.ui.components.AppIcons
import com.example.ui.components.CreatorFooter
import com.example.ui.components.ExpenseEntryDialog
import com.example.ui.theme.DeepForestHeroEnd
import com.example.ui.theme.DeepForestHeroStart
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WarmGoldAccent

private enum class SheetViewMode { CARDS, TABLE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthSheetScreen(
    month: ExpenseMonth,
    entriesState: UiState<List<ExpenseEntryWithCustomCosts>>,
    isSaving: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveEntry: (ExpenseEntryInput, ExpenseEntry?, () -> Unit) -> Unit,
    onDeleteEntry: (Int) -> Unit,
    onExportPdf: (List<ExpenseEntryWithCustomCosts>) -> Unit,
    onShareCsv: (List<ExpenseEntryWithCustomCosts>) -> Unit
) {
    BackHandler(onBack = onBack)

    val todayInfo = remember { DateAndCurrencyUtils.currentDateInfo() }
    val yearInt = month.year.toInt()
    val monthInt = month.month.toInt()
    val totalDays = month.daysInMonth.toInt()

    val entries = (entriesState as? UiState.Success)?.data ?: emptyList()
    val entriesByDay = remember(entries) { entries.associateBy { it.entry.dayOfMonth.toInt() } }
    val totals = remember(entries) { MonthTotals.fromEntries(entries) }
    val allCalendarDays = remember(totalDays) { (1..totalDays).toList() }

    var viewMode by remember { mutableStateOf(SheetViewMode.CARDS) }
    var dialogOpenDay by remember { mutableStateOf<Int?>(null) }
    var dayPendingDelete by remember { mutableStateOf<Int?>(null) }

    val defaultAddDay = remember(month.id, entriesByDay) {
        if (todayInfo.year == yearInt && todayInfo.month == monthInt) {
            todayInfo.dayOfMonth.coerceIn(1, totalDays)
        } else {
            (1..totalDays).firstOrNull { !entriesByDay.containsKey(it) } ?: 1
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("sheet_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "${month.monthName} $yearInt",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$totalDays Days • ${totals.loggedDaysCount} Logged",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onShareCsv(entries) },
                        modifier = Modifier.testTag("sheet_share_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.cd_share_csv),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { onExportPdf(entries) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .heightIn(min = 40.dp)
                            .testTag("sheet_export_pdf_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Pdf,
                            contentDescription = stringResource(R.string.cd_export_pdf),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_export_pdf),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { dialogOpenDay = defaultAddDay },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add_expense)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("sheet_add_expense_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 860.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Month Summary Banner + Category Breakdown Strip
                item(key = "summary_banner") {
                    MonthTotalsSummaryCard(
                        month = month,
                        totals = totals
                    )
                }

                // 2. View Mode Selector (Daily Cards vs Excel Sheet — NO Logged/All Days toggle)
                item(key = "view_controls") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = viewMode == SheetViewMode.CARDS,
                            onClick = { viewMode = SheetViewMode.CARDS },
                            label = { Text(stringResource(R.string.view_mode_cards)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.List,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("view_mode_cards_chip")
                        )
                        FilterChip(
                            selected = viewMode == SheetViewMode.TABLE,
                            onClick = { viewMode = SheetViewMode.TABLE },
                            label = { Text(stringResource(R.string.view_mode_table)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = AppIcons.Table,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("view_mode_table_chip")
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "All $totalDays Days",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 3. Content Area (Always displays ALL calendar dates 1..totalDays in chronological order)
                when (entriesState) {
                    is UiState.Loading -> {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item(key = "error") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = entriesState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (viewMode == SheetViewMode.TABLE) {
                            item(key = "excel_table") {
                                ExcelTableView(
                                    month = month,
                                    entriesByDay = entriesByDay,
                                    totals = totals,
                                    onDayRowClick = { day -> dialogOpenDay = day }
                                )
                            }
                        } else {
                            items(
                                items = allCalendarDays,
                                key = { day -> "day_card_$day" }
                            ) { day ->
                                DayExpenseCard(
                                    year = yearInt,
                                    month = monthInt,
                                    day = day,
                                    item = entriesByDay[day],
                                    onEdit = { dialogOpenDay = day },
                                    onDelete = { dayPendingDelete = day }
                                )
                            }
                        }
                    }
                }

                // 4. Creator Footer & Help Me Section
                item(key = "sheet_footer") {
                    CreatorFooter()
                }
            }
        }
    }

    // Popup Add / Edit Expense Dialog
    val openDay = dialogOpenDay
    if (openDay != null) {
        ExpenseEntryDialog(
            month = month,
            initialDay = openDay,
            entriesByDay = entriesByDay,
            isSaving = isSaving,
            onDismiss = { dialogOpenDay = null },
            onSave = { input, existing ->
                onSaveEntry(input, existing) {
                    dialogOpenDay = null
                }
            },
            onDelete = { day ->
                dialogOpenDay = null
                dayPendingDelete = day
            }
        )
    }

    // Delete Entry Confirmation Dialog
    val deleteDay = dayPendingDelete
    if (deleteDay != null) {
        val dateText = DateAndCurrencyUtils.formatExcelDate(yearInt, monthInt, deleteDay)
        AlertDialog(
            onDismissRequest = { dayPendingDelete = null },
            title = { Text(stringResource(R.string.confirm_delete_entry_title)) },
            text = { Text(stringResource(R.string.confirm_delete_entry_body, dateText)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(deleteDay)
                        dayPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_entry_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { dayPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun MonthTotalsSummaryCard(
    month: ExpenseMonth,
    totals: MonthTotals
) {
    val categoryTotals = remember(totals) {
        listOf(
            "Auto" to totals.autoTotal,
            "Train" to totals.trainTotal,
            "Metro" to totals.metroTotal,
            "Tiffin" to totals.tiffinTotal,
            "Bus" to totals.busTotal,
            "Launch" to totals.launchTotal,
            "Extra" to totals.extraTotal,
            "Custom" to totals.customTotal
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(colors = listOf(DeepForestHeroStart, DeepForestHeroEnd))
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "TOTAL ${month.monthName.uppercase()} ${month.year}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = DateAndCurrencyUtils.formatInr(totals.grandTotal),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = WarmGoldAccent,
                            modifier = Modifier.testTag("sheet_grand_total_text")
                        )
                    }

                    val dailyAvg = if (totals.loggedDaysCount > 0) {
                        totals.grandTotal / totals.loggedDaysCount
                    } else 0.0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Avg / Active Day",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Text(
                                text = DateAndCurrencyUtils.formatInr(dailyAvg),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }

                // Auto-synced local folder file pill
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.2f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Document,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Auto-saved: YourExpenses/${month.fileName}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily
                            ),
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Horizontal Category Totals Strip (includes Custom Costs total)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(categoryTotals) { (label, amount) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DateAndCurrencyUtils.formatInr(amount),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayExpenseCard(
    year: Int,
    month: Int,
    day: Int,
    item: ExpenseEntryWithCustomCosts?,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dow = remember(year, month, day) { DateAndCurrencyUtils.dayOfWeekShort(year, month, day) }
    val cardDate = remember(year, month, day) { DateAndCurrencyUtils.formatCardDate(year, month, day) }
    val entry = item?.entry
    val customCosts = item?.sortedCustomCosts.orEmpty()
    val total = item?.computedTotal() ?: 0.0
    val hasData = item != null && (total > 0.0 || entry?.launchTag?.isNotBlank() == true || entry?.note?.isNotBlank() == true || customCosts.isNotEmpty())

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .testTag("day_expense_card_$day"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasData) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasData) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .width(46.dp)
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = dow.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasData) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = day.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (hasData) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cardDate,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Daily Total: ${DateAndCurrencyUtils.formatInr(total)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (hasData) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("day_total_$day")
                        )
                    }
                    if (!hasData) {
                        Text(
                            text = stringResource(R.string.day_empty_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_entry_$day")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.cd_edit_entry),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (entry != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_entry_$day")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.cd_delete_entry),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (entry != null) {
                val badges = buildList {
                    if (entry.autoAmount > 0.0) add("Auto: ₹${DateAndCurrencyUtils.formatAmountRaw(entry.autoAmount)}")
                    if (entry.trainAmount > 0.0) add("Train: ₹${DateAndCurrencyUtils.formatAmountRaw(entry.trainAmount)}")
                    if (entry.metroAmount > 0.0) add("Metro: ₹${DateAndCurrencyUtils.formatAmountRaw(entry.metroAmount)}")
                    if (entry.tiffinAmount > 0.0) add("Tiffin: ₹${DateAndCurrencyUtils.formatAmountRaw(entry.tiffinAmount)}")
                    if (entry.busAmount > 0.0) add("Bus: ₹${DateAndCurrencyUtils.formatAmountRaw(entry.busAmount)}")
                    if (entry.launchTag.isNotBlank() && entry.launchAmount <= 0.0) {
                        add("Launch: ${entry.launchTag}")
                    } else if (entry.launchAmount > 0.0) {
                        add("Launch: ₹${DateAndCurrencyUtils.formatAmountRaw(entry.launchAmount)}")
                    }
                    if (entry.extraAmount > 0.0) add("Extra: ₹${DateAndCurrencyUtils.formatAmountRaw(entry.extraAmount)}")
                }

                if (badges.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        badges.forEach { text ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Custom Costs Display Block
                if (customCosts.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp)
                            .testTag("day_custom_costs_$day")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_custom_costs_colon),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            customCosts.forEach { cost ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "• ${cost.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = DateAndCurrencyUtils.formatInr(cost.amount),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                if (entry.note.isNotBlank()) {
                    Text(
                        text = "Note: ${entry.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExcelTableView(
    month: ExpenseMonth,
    entriesByDay: Map<Int, ExpenseEntryWithCustomCosts>,
    totals: MonthTotals,
    onDayRowClick: (Int) -> Unit
) {
    val yearInt = month.year.toInt()
    val monthInt = month.month.toInt()
    val totalDays = month.daysInMonth.toInt()
    val hScroll = rememberScrollState()

    val dateColW = 136.dp
    val numColW = 60.dp
    val customColW = 68.dp
    val totalColW = 86.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("excel_table_view"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            // Table Header Row
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableCell("Date", dateColW, Color.White, FontWeight.Bold, TextAlign.Start)
                TableCell("Auto", numColW, Color.White, FontWeight.Bold, TextAlign.End)
                TableCell("Train", numColW, Color.White, FontWeight.Bold, TextAlign.End)
                TableCell("Metro", numColW, Color.White, FontWeight.Bold, TextAlign.End)
                TableCell("Tiffin", numColW, Color.White, FontWeight.Bold, TextAlign.End)
                TableCell("Bus", numColW, Color.White, FontWeight.Bold, TextAlign.End)
                TableCell("Launch", numColW, Color.White, FontWeight.Bold, TextAlign.End)
                TableCell("Extra", numColW, Color.White, FontWeight.Bold, TextAlign.End)
                TableCell("Custom", customColW, Color.White, FontWeight.Bold, TextAlign.End)
                TableCell("Total", totalColW, WarmGoldAccent, FontWeight.Bold, TextAlign.End)
            }

            // Day Rows 1..daysInMonth
            for (day in 1..totalDays) {
                val item = entriesByDay[day]
                val entry = item?.entry
                val rowBg = if (day % 2 == 0) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surface
                }
                val shortDate = DateAndCurrencyUtils.formatShortDate(yearInt, monthInt, day)
                val rowTotal = item?.computedTotal() ?: 0.0
                val launchDisplay = when {
                    entry == null -> ""
                    entry.launchTag.isNotBlank() && entry.launchAmount <= 0.0 -> entry.launchTag
                    else -> DateAndCurrencyUtils.formatAmountRaw(entry.launchAmount)
                }

                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .clickable { onDayRowClick(day) }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TableCell(shortDate, dateColW, MaterialTheme.colorScheme.onSurface, FontWeight.Medium, TextAlign.Start)
                    TableCell(entry?.let { DateAndCurrencyUtils.formatAmountRaw(it.autoAmount) } ?: "", numColW, MaterialTheme.colorScheme.onSurface, FontWeight.Normal, TextAlign.End)
                    TableCell(entry?.let { DateAndCurrencyUtils.formatAmountRaw(it.trainAmount) } ?: "", numColW, MaterialTheme.colorScheme.onSurface, FontWeight.Normal, TextAlign.End)
                    TableCell(entry?.let { DateAndCurrencyUtils.formatAmountRaw(it.metroAmount) } ?: "", numColW, MaterialTheme.colorScheme.onSurface, FontWeight.Normal, TextAlign.End)
                    TableCell(entry?.let { DateAndCurrencyUtils.formatAmountRaw(it.tiffinAmount) } ?: "", numColW, MaterialTheme.colorScheme.onSurface, FontWeight.Normal, TextAlign.End)
                    TableCell(entry?.let { DateAndCurrencyUtils.formatAmountRaw(it.busAmount) } ?: "", numColW, MaterialTheme.colorScheme.onSurface, FontWeight.Normal, TextAlign.End)
                    TableCell(launchDisplay, numColW, MaterialTheme.colorScheme.onSurface, FontWeight.Normal, TextAlign.End)
                    TableCell(entry?.let { DateAndCurrencyUtils.formatAmountRaw(it.extraAmount) } ?: "", numColW, MaterialTheme.colorScheme.onSurface, FontWeight.Normal, TextAlign.End)
                    TableCell(item?.let { DateAndCurrencyUtils.formatAmountRaw(it.customCostsTotal) } ?: "", customColW, MaterialTheme.colorScheme.onSurface, FontWeight.Normal, TextAlign.End)
                    TableCell(
                        text = if (rowTotal <= 0.005) "₹ -" else DateAndCurrencyUtils.formatInr(rowTotal),
                        width = totalColW,
                        color = if (rowTotal > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        weight = FontWeight.SemiBold,
                        align = TextAlign.End
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            }

            // Bold TOTAL Footer Row
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val fg = MaterialTheme.colorScheme.onPrimaryContainer
                TableCell("TOTAL", dateColW, fg, FontWeight.Bold, TextAlign.Start)
                TableCell(DateAndCurrencyUtils.formatAmountRaw(totals.autoTotal).ifEmpty { "0" }, numColW, fg, FontWeight.Bold, TextAlign.End)
                TableCell(DateAndCurrencyUtils.formatAmountRaw(totals.trainTotal).ifEmpty { "0" }, numColW, fg, FontWeight.Bold, TextAlign.End)
                TableCell(DateAndCurrencyUtils.formatAmountRaw(totals.metroTotal).ifEmpty { "0" }, numColW, fg, FontWeight.Bold, TextAlign.End)
                TableCell(DateAndCurrencyUtils.formatAmountRaw(totals.tiffinTotal).ifEmpty { "0" }, numColW, fg, FontWeight.Bold, TextAlign.End)
                TableCell(DateAndCurrencyUtils.formatAmountRaw(totals.busTotal).ifEmpty { "0" }, numColW, fg, FontWeight.Bold, TextAlign.End)
                TableCell(DateAndCurrencyUtils.formatAmountRaw(totals.launchTotal).ifEmpty { "0" }, numColW, fg, FontWeight.Bold, TextAlign.End)
                TableCell(DateAndCurrencyUtils.formatAmountRaw(totals.extraTotal).ifEmpty { "0" }, numColW, fg, FontWeight.Bold, TextAlign.End)
                TableCell(DateAndCurrencyUtils.formatAmountRaw(totals.customTotal).ifEmpty { "0" }, customColW, fg, FontWeight.Bold, TextAlign.End)
                TableCell(DateAndCurrencyUtils.formatInr(totals.grandTotal), totalColW, fg, FontWeight.Bold, TextAlign.End)
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: Dp,
    color: Color,
    weight: FontWeight,
    align: TextAlign
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = weight
        ),
        color = color,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}
