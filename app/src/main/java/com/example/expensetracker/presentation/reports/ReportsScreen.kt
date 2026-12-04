package com.example.expensetracker.presentation.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.expensetracker.domain.analytics.InsightTone
import com.example.expensetracker.domain.analytics.ReportData
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.model.Period
import com.example.expensetracker.domain.model.PeriodType
import com.example.expensetracker.presentation.components.BudgetMeter
import com.example.expensetracker.presentation.components.CategoryDonutCard
import com.example.expensetracker.presentation.components.ChartCard
import com.example.expensetracker.presentation.components.EmptyState
import com.example.expensetracker.presentation.components.LegendEntry
import com.example.expensetracker.presentation.components.StatTile
import com.example.expensetracker.presentation.components.charts.BarSeries
import com.example.expensetracker.presentation.components.charts.CalendarHeatmap
import com.example.expensetracker.presentation.components.charts.GroupedBarChart
import com.example.expensetracker.presentation.components.charts.LineChart
import com.example.expensetracker.presentation.components.deltaOf
import com.example.expensetracker.ui.theme.LocalChartColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(viewModel: ReportsViewModel = hiltViewModel()) {
    val period by viewModel.period.collectAsState()
    val report by viewModel.report.collectAsState()
    var showRangePicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Hesabatlar", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "period") {
                PeriodSelector(
                    period = period,
                    canGoNext = report?.canGoNext ?: false,
                    onType = viewModel::setType,
                    onPickRange = { showRangePicker = true },
                    onLastDays = viewModel::setLastDays,
                    onPrevious = viewModel::previous,
                    onNext = viewModel::next,
                    onCurrent = viewModel::goToCurrent
                )
            }
            val data = report ?: return@LazyColumn
            if (data.period != period) return@LazyColumn

            item(key = "summary") { SummaryTiles(data) }

            if (data.transactionCount == 0) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Filled.Insights,
                        title = "Bu dövrdə əməliyyat yoxdur",
                        message = "Başqa dövrə keçin və ya yeni əməliyyat əlavə edin."
                    )
                }
                return@LazyColumn
            }

            item(key = "insights") { InsightsCard(data) }

            if (data.expenseCategories.isNotEmpty()) {
                item(key = "donut") {
                    CategoryDonutCard(
                        title = "Xərclər kateqoriyalar üzrə",
                        subtitle = data.period.label(),
                        shares = data.expenseCategories,
                        total = data.expense,
                        totalLabel = "Cəmi xərc",
                        showChange = data.hasComparison
                    )
                }
            }

            item(key = "bars") { IncomeExpenseBars(data) }
            item(key = "line") { BalanceLine(data) }

            if (data.period.type == PeriodType.MONTH) {
                item(key = "heatmap") { SpendingCalendar(data) }
            }

            if (data.expense > 0) {
                item(key = "weekday") { WeekdayBars(data) }
            }

            if (data.budgets.isNotEmpty()) {
                item(key = "budgets") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("Büdcə icrası", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            data.budgets.forEach { BudgetMeter(it) }
                        }
                    }
                }
            }

            if (data.incomeCategories.isNotEmpty()) {
                item(key = "incomeDonut") {
                    CategoryDonutCard(
                        title = "Gəlir mənbələri",
                        subtitle = data.period.label(),
                        shares = data.incomeCategories,
                        total = data.income,
                        totalLabel = "Cəmi gəlir",
                        showChange = data.hasComparison
                    )
                }
            }
        }
    }

    if (showRangePicker) {
        RangePickerDialog(
            initial = period,
            onDismiss = { showRangePicker = false },
            onConfirm = { first, last ->
                viewModel.setRange(first, last)
                showRangePicker = false
            }
        )
    }
}

private val lastDaysPresets = listOf(7, 30, 90)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodSelector(
    period: Period,
    canGoNext: Boolean,
    onType: (PeriodType) -> Unit,
    onPickRange: () -> Unit,
    onLastDays: (Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCurrent: () -> Unit
) {
    val today = LocalDate.now()
    val custom = period.type == PeriodType.CUSTOM
    Column {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            PeriodType.values().forEachIndexed { index, type ->
                SegmentedButton(
                    selected = period.type == type,
                    // "Aralıq" always opens the calendar, also to change a range already shown.
                    onClick = { if (type == PeriodType.CUSTOM) onPickRange() else onType(type) },
                    shape = SegmentedButtonDefaults.itemShape(index, PeriodType.values().size)
                ) { Text(type.title, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = "Əvvəlki dövr")
            }
            if (custom) {
                TextButton(onClick = onPickRange, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${period.label()} · ${period.dayCount} gün",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Text(
                    period.label(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
            IconButton(onClick = onNext, enabled = canGoNext) {
                Icon(Icons.Filled.ChevronRight, contentDescription = "Növbəti dövr")
            }
        }
        if (custom) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                lastDaysPresets.forEach { days ->
                    FilterChip(
                        selected = period == Period.lastDays(days, today),
                        onClick = { onLastDays(days) },
                        label = { Text("Son $days gün") }
                    )
                }
            }
        }
        if (today !in period) {
            TextButton(onClick = onCurrent, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(
                    when {
                        !custom -> "Cari dövrə qayıt"
                        period.dayCount == 1 -> "Bu günə qayıt"
                        else -> "Son ${period.dayCount} günə qayıt"
                    }
                )
            }
        }
    }
}

/**
 * Calendar for picking a report range; tapping one day and confirming gives a one-day range.
 * The Material picker works in UTC days, so dates are converted through UTC both ways.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangePickerDialog(
    initial: Period,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit
) {
    val today = LocalDate.now()
    val initialEnd = if (today in initial) today else initial.endInclusive
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initial.start.utcMillis(),
        initialSelectedEndDateMillis = initialEnd.utcMillis(),
        initialDisplayMode = DisplayMode.Picker
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val start = state.selectedStartDateMillis ?: return@TextButton
                    val end = state.selectedEndDateMillis ?: start
                    onConfirm(utcDate(start), utcDate(end))
                },
                enabled = state.selectedStartDateMillis != null
            ) { Text("Seç") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Ləğv et") } }
    ) {
        DateRangePicker(
            state = state,
            modifier = Modifier.weight(1f),
            title = {
                Text(
                    "Hesabat üçün tarix aralığı",
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                )
            },
            // In Azerbaijani like every other date in the app, whatever the device language.
            headline = {
                val start = state.selectedStartDateMillis?.let(::utcDate)
                val end = state.selectedEndDateMillis?.let(::utcDate)
                Text(
                    when {
                        start == null -> "Başlanğıc günü seçin"
                        end == null -> "${AzDates.full(start)} – son günü seçin"
                        else -> AzDates.range(start, end)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp)
                )
            }
        )
    }
}

private fun LocalDate.utcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun utcDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
private fun SummaryTiles(data: ReportData) {
    val versus = "${data.comparisonPhrase} görə"
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                "Gəlir",
                Money.format(data.income),
                Modifier.weight(1f),
                deltaOf(data.income, data.previousIncome, upIsGood = true, versus = versus)
            )
            StatTile(
                "Xərc",
                Money.format(data.expense),
                Modifier.weight(1f),
                deltaOf(data.expense, data.previousExpense, upIsGood = false, versus = versus)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Qalıq", Money.format(data.net, withSign = true), Modifier.weight(1f))
            StatTile("Gündəlik orta xərc", Money.format(data.averageDailyExpense), Modifier.weight(1f))
        }
    }
}

@Composable
private fun InsightsCard(data: ReportData) {
    val chart = LocalChartColors.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nə baş verir?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            data.insights.forEach { insight ->
                Row(verticalAlignment = Alignment.Top) {
                    val (icon, tint, label) = when (insight.tone) {
                        InsightTone.GOOD -> Triple(Icons.Filled.CheckCircle, chart.good, "Yaxşı")
                        InsightTone.WARNING -> Triple(Icons.Filled.Warning, chart.warning, "Diqqət")
                        InsightTone.INFO -> Triple(Icons.Filled.Lightbulb, chart.savings, "Məlumat")
                    }
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(insight.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun IncomeExpenseBars(data: ReportData) {
    val chart = LocalChartColors.current
    var selected by rememberSaveable(data.period) { mutableStateOf<Int?>(null) }
    val bars = data.bars
    ChartCard(
        title = "Gəlir və xərc",
        subtitle = data.barsSubtitle,
        description = "Gəlir və xərc sütun qrafiki. " + bars.joinToString("; ") {
            "${it.detailLabel}: gəlir ${Money.format(it.income)}, xərc ${Money.format(it.expense)}"
        },
        legend = listOf(LegendEntry("Gəlir", chart.income), LegendEntry("Xərc", chart.expense)),
        readout = selected?.let { bars.getOrNull(it) }?.let {
            "${it.detailLabel}: gəlir ${Money.format(it.income)} · xərc ${Money.format(it.expense)}"
        },
        tableHeader = listOf("Dövr", "Gəlir", "Xərc"),
        tableRows = bars.map { listOf(it.detailLabel, Money.format(it.income), Money.format(it.expense)) }
    ) {
        GroupedBarChart(
            labels = bars.map { it.label },
            values = bars.map { listOf(it.income, it.expense) },
            series = listOf(BarSeries("Gəlir", chart.income), BarSeries("Xərc", chart.expense)),
            selectedIndex = selected,
            onSelect = { selected = it }
        )
    }
}

@Composable
private fun BalanceLine(data: ReportData) {
    val chart = LocalChartColors.current
    var selected by rememberSaveable(data.period) { mutableStateOf<Int?>(null) }
    val points = data.balancePoints
    if (points.isEmpty()) return
    val labels = points.map { AzDates.short(it.date) }
    val first = points.first()
    val last = points.last()
    ChartCard(
        title = "Balansın dinamikası",
        subtitle = "Hər günün sonunda ümumi balans (cari hesab + xəzinə)",
        description = "Balans xətti qrafiki: ${AzDates.short(first.date)} tarixində ${Money.format(first.balance)}, " +
            "${AzDates.short(last.date)} tarixində ${Money.format(last.balance)}",
        readout = (selected?.let { points.getOrNull(it) } ?: last).let {
            "${AzDates.full(it.date)}: ${Money.format(it.balance)}"
        },
        tableHeader = listOf("Tarix", "Balans"),
        tableRows = points.filterIndexed { i, _ -> points.size <= 31 || i % 7 == 0 || i == points.lastIndex }
            .map { listOf(AzDates.full(it.date), Money.format(it.balance)) }
    ) {
        LineChart(
            values = points.map { it.balance },
            xLabels = labels,
            color = chart.savings,
            selectedIndex = selected,
            onSelect = { selected = it }
        )
    }
}

@Composable
private fun SpendingCalendar(data: ReportData) {
    var selected by rememberSaveable(data.period) { mutableStateOf<LocalDate?>(null) }
    val today = LocalDate.now()
    val busiest = data.dailyExpense.maxByOrNull { it.value }
    ChartCard(
        title = "Gündəlik xərc təqvimi",
        subtitle = busiest?.let { "Ən çox xərc: ${AzDates.short(it.key)} — ${Money.format(it.value)}" } ?: "Bu ay xərc yoxdur",
        description = "Ayın günləri üzrə xərc təqvimi. Ən çox xərc " +
            (busiest?.let { "${AzDates.full(it.key)} tarixində, ${Money.format(it.value)}" } ?: "yoxdur"),
        readout = selected?.let { "${AzDates.full(it)}: ${Money.format(data.dailyExpense[it] ?: 0)}" },
        tableHeader = listOf("Gün", "Xərc"),
        tableRows = data.dailyExpense.entries.sortedBy { it.key }.map { listOf(AzDates.full(it.key), Money.format(it.value)) }
    ) {
        CalendarHeatmap(
            month = data.period.start,
            values = data.dailyExpense,
            today = today,
            selected = selected,
            onSelect = { selected = it }
        )
    }
}

@Composable
private fun WeekdayBars(data: ReportData) {
    val chart = LocalChartColors.current
    var selected by rememberSaveable(data.period) { mutableStateOf<Int?>(null) }
    val days = DayOfWeek.values().toList()
    val busiest = data.weekdayExpense.withIndex().maxByOrNull { it.value }
    ChartCard(
        title = "Həftənin günləri üzrə xərc",
        subtitle = busiest?.takeIf { it.value > 0 }?.let { "Ən xərcli gün: ${AzDates.weekday(days[it.index])}" },
        description = "Həftənin günləri üzrə xərc. " + days.mapIndexed { i, d ->
            "${AzDates.weekday(d)}: ${Money.format(data.weekdayExpense[i])}"
        }.joinToString("; "),
        readout = selected?.let { "${AzDates.weekday(days[it])}: ${Money.format(data.weekdayExpense[it])}" },
        tableHeader = listOf("Gün", "Xərc"),
        tableRows = days.mapIndexed { i, d -> listOf(AzDates.weekday(d), Money.format(data.weekdayExpense[i])) }
    ) {
        GroupedBarChart(
            labels = days.map { AzDates.weekdayShort(it) },
            values = data.weekdayExpense.map { listOf(it) },
            series = listOf(BarSeries("Xərc", chart.expense)),
            selectedIndex = selected,
            onSelect = { selected = it },
            height = 160.dp
        )
    }
}
