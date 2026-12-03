package com.example.expensetracker.presentation.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.presentation.categories.CategoryDialog
import com.example.expensetracker.presentation.categories.nextFreeSlot
import com.example.expensetracker.presentation.components.CategoryIcons
import com.example.expensetracker.presentation.components.EmptyState
import com.example.expensetracker.ui.theme.LocalChartColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    onBack: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showNewCategory by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                EditorEvent.Done -> onBack()
                is EditorEvent.Message -> snackbar.showSnackbar(event.text)
            }
        }
    }

    val title = when {
        state.type == TransactionType.ADJUSTMENT -> "Balans düzəlişi"
        state.isEdit -> "Əməliyyatı düzəlt"
        else -> "Yeni əməliyyat"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    if (state.isEdit && !state.notFound) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Əməliyyatı sil")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            if (!state.loading && !state.notFound && state.type != TransactionType.ADJUSTMENT) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Button(
                        onClick = viewModel::save,
                        enabled = !state.saving,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .height(52.dp)
                    ) {
                        Text(if (state.isEdit) "Yadda saxla" else "Əlavə et", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.notFound -> EmptyState(
                    icon = Icons.Filled.SearchOff,
                    title = "Əməliyyat tapılmadı",
                    message = "Bu əməliyyat artıq silinib."
                )
                state.type == TransactionType.ADJUSTMENT -> AdjustmentDetails(state)
                else -> EditorForm(
                    state = state,
                    viewModel = viewModel,
                    onPickDate = { showDatePicker = true },
                    onPickTime = { showTimePicker = true },
                    onNewCategory = { showNewCategory = true }
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        // The picker works in UTC days; convert back to a calendar date, keeping the chosen time.
                        viewModel.setDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text("Seç") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Ləğv et") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = state.time.hour,
            initialMinute = state.time.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Saatı seçin") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setTime(LocalTime.of(timeState.hour, timeState.minute))
                    showTimePicker = false
                }) { Text("Seç") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Ləğv et") } }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text("Əməliyyat silinsin?") },
            text = { Text("Balanslar avtomatik yenidən hesablanacaq. Bu addımı geri qaytarmaq olmaz.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Ləğv et") } }
        )
    }

    if (showNewCategory) {
        CategoryDialog(
            initial = null,
            existingNames = state.categories.map { it.name },
            suggestedSlot = nextFreeSlot(state.categories),
            onDismiss = { showNewCategory = false },
            onSave = {
                viewModel.createCategory(it)
                showNewCategory = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditorForm(
    state: EditorState,
    viewModel: EditorViewModel,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
    onNewCategory: () -> Unit
) {
    val chart = LocalChartColors.current
    val types = listOf(
        TransactionType.EXPENSE to "Xərc",
        TransactionType.INCOME to "Gəlir",
        TransactionType.TRANSFER to "Köçürmə"
    )

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            types.forEachIndexed { index, (type, label) ->
                SegmentedButton(
                    selected = state.type == type,
                    onClick = { viewModel.setType(type) },
                    shape = SegmentedButtonDefaults.itemShape(index, types.size)
                ) { Text(label) }
            }
        }

        Spacer(Modifier.height(20.dp))
        val showAmountError = state.amountError != null && (state.showErrors || state.amountText.isNotBlank())
        OutlinedTextField(
            value = state.amountText,
            onValueChange = viewModel::setAmount,
            label = { Text("Məbləğ") },
            placeholder = { Text("0,00") },
            suffix = { Text(Money.CURRENCY, style = MaterialTheme.typography.titleLarge) },
            textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            isError = showAmountError,
            supportingText = {
                Text(if (showAmountError) state.amountError.orEmpty() else "Vergül və ya nöqtə ilə yaza bilərsiniz: 12,50")
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
        FieldLabel(
            when (state.type) {
                TransactionType.EXPENSE -> "Haradan ödənilir?"
                TransactionType.INCOME -> "Hara daxil olur?"
                else -> "İstiqamət"
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Account.values().forEach { account ->
                val balance = if (account == Account.MAIN) state.mainAvailable else state.savingsAvailable
                val label = if (state.type == TransactionType.TRANSFER) {
                    "${account.title} → ${account.other.title}"
                } else {
                    "${account.title} · ${Money.format(balance)}"
                }
                FilterChip(
                    selected = state.account == account,
                    onClick = { viewModel.setAccount(account) },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        state.fundsError?.let { message ->
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (state.type == TransactionType.TRANSFER) {
            Text(
                "Köçürmə hesablar arasında hərəkətdir — gəlir və ya xərc kimi sayılmır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (state.needsCategory) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FieldLabel("Kateqoriya", Modifier.weight(1f))
                TextButton(onClick = onNewCategory) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Yeni")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.categories.forEach { category ->
                    val color = chart.category(category.colorSlot)
                    FilterChip(
                        selected = state.categoryId == category.id,
                        onClick = { viewModel.setCategory(category.id) },
                        label = { Text(category.name) },
                        leadingIcon = {
                            Icon(
                                CategoryIcons.forKey(category.iconKey),
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }
            val categoryError = state.categoryError
            if (state.showErrors && categoryError != null) {
                Text(categoryError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(Modifier.height(16.dp))
        FieldLabel("Tarix və saat")
        val today = LocalDate.now()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = state.date == today, onClick = { viewModel.setDate(today) }, label = { Text("Bu gün") })
            FilterChip(
                selected = state.date == today.minusDays(1),
                onClick = { viewModel.setDate(today.minusDays(1)) },
                label = { Text("Dünən") }
            )
            AssistChip(
                onClick = onPickDate,
                label = { Text(AzDates.full(state.date)) },
                leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            AssistChip(
                onClick = onPickTime,
                label = { Text("%02d:%02d".format(state.time.hour, state.time.minute)) },
                leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }
        if (state.date.isAfter(today)) {
            Text(
                "Gələcək tarix seçilib — balansa həmin gündən təsir edəcək.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = state.note,
            onValueChange = viewModel::setNote,
            label = { Text("Qeyd (istəyə bağlı)") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun AdjustmentDetails(state: EditorState) {
    Column(Modifier.padding(20.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Tune, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(state.account.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    Money.format(state.adjustmentAmount, withSign = true),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${AzDates.full(state.date)}, ${"%02d:%02d".format(state.time.hour, state.time.minute)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.note.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(state.note, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Düzəliş hesab balansını real məbləğə uyğunlaşdırır və statistikaya düşmür. Dəyişmək üçün onu silib Əsas ekranda “Balansı düzəlt” ilə yenisini yaradın.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
