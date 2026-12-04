package com.example.expensetracker.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.expensetracker.domain.analytics.CategoryShare
import com.example.expensetracker.domain.analytics.FinanceMath
import com.example.expensetracker.domain.analytics.HomeSummary
import com.example.expensetracker.domain.analytics.foldTail
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.presentation.components.BudgetMeter
import com.example.expensetracker.presentation.components.CategoryDonutCard
import com.example.expensetracker.presentation.components.ChartCard
import com.example.expensetracker.presentation.components.EmptyState
import com.example.expensetracker.presentation.components.LegendEntry
import com.example.expensetracker.presentation.components.SectionHeader
import com.example.expensetracker.presentation.components.StatTile
import com.example.expensetracker.presentation.components.SwipeToDelete
import com.example.expensetracker.presentation.components.TransactionRow
import com.example.expensetracker.presentation.components.charts.BarSeries
import com.example.expensetracker.presentation.components.charts.DonutChart
import com.example.expensetracker.presentation.components.charts.DonutSlice
import com.example.expensetracker.presentation.components.charts.GroupedBarChart
import com.example.expensetracker.presentation.components.charts.Sparkline
import com.example.expensetracker.presentation.components.deltaOf
import com.example.expensetracker.presentation.components.savingsDeleteBlockedMessage
import com.example.expensetracker.ui.theme.LocalChartColors
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Int) -> Unit,
    onStartTransfer: (TransactionType, Account) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onManageCategories: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAdjust by rememberSaveable { mutableStateOf(false) }

    /** False keeps the row: removing a deposit that was already spent would leave savings negative. */
    fun deleteWithUndo(tx: Transaction): Boolean {
        FinanceMath.savingsShortfallWithout(state.savingsBalance, tx)?.let { after ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(savingsDeleteBlockedMessage(after), duration = SnackbarDuration.Long)
            }
            return false
        }
        viewModel.delete(tx)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("Əməliyyat silindi", actionLabel = "Geri qaytar", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) viewModel.restore(tx)
        }
        return true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Zenith", fontWeight = FontWeight.ExtraBold)
                        val today = LocalDate.now()
                        Text(
                            "${today.dayOfMonth} ${AzDates.monthName(today)}, ${AzDates.weekday(today.dayOfWeek)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddTransaction,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Əməliyyat") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero") {
                BalanceHero(
                    state = state,
                    onAddToSavings = { onStartTransfer(TransactionType.TRANSFER, Account.MAIN) },
                    onTakeFromSavings = { onStartTransfer(TransactionType.TRANSFER, Account.SAVINGS) },
                    onPayFromSavings = { onStartTransfer(TransactionType.EXPENSE, Account.SAVINGS) },
                    onAdjust = { showAdjust = true }
                )
            }

            if (!state.loaded) return@LazyColumn

            if (!state.hasTransactions) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = "Xoş gəlmisiniz!",
                        message = "İlk gəlirinizi və ya xərcinizi əlavə edin — balans, büdcələr və qrafiklər burada görünəcək."
                    )
                }
                return@LazyColumn
            }

            item(key = "month") { MonthSummary(state) }

            item(key = "budgets") {
                BudgetsCard(state, onManageCategories)
            }

            item(key = "sixMonths") { SixMonthsCard(state) }

            if (state.monthCategories.isNotEmpty()) {
                item(key = "donut") { MonthCategoriesCard(state.monthCategories, state.monthExpense, state.monthLabel) }
            }

            item(key = "recentHeader") {
                SectionHeader("Son əməliyyatlar", actionLabel = "Hamısı", onAction = onSeeAllTransactions)
            }
            items(state.recent, key = { it.id }) { tx ->
                SwipeToDelete(onDelete = { deleteWithUndo(tx) }) {
                    TransactionRow(tx, onClick = { onOpenTransaction(tx.id) }, showDate = true)
                }
            }
        }
    }

    if (showAdjust) {
        AdjustBalanceDialog(
            state = state,
            onDismiss = { showAdjust = false },
            onConfirm = { account, actual ->
                viewModel.adjustBalance(account, actual)
                showAdjust = false
            }
        )
    }
}

@Composable
private fun BalanceHero(
    state: HomeSummary,
    onAddToSavings: () -> Unit,
    onTakeFromSavings: () -> Unit,
    onPayFromSavings: () -> Unit,
    onAdjust: () -> Unit
) {
    val gradient = Brush.linearGradient(listOf(Color(0xFFFF2B6D), Color(0xFF9E0F43)))
    val trend = state.balanceTrend.map { it.balance }
    val change = if (trend.size >= 2) trend.last() - trend.first() else 0L

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(gradient)
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("Ümumi balans", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                    Text(
                        Money.format(state.total),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1
                    )
                    if (state.hasTransactions) {
                        Text(
                            "${Money.format(change, withSign = true)} son 30 gündə",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
                if (state.hasTransactions) {
                    Sparkline(
                        values = trend,
                        color = Color.White,
                        ringColor = Color(0xFFC4155A),
                        modifier = Modifier
                            .width(110.dp)
                            .height(52.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccountTile("Cari hesab", state.mainBalance, Modifier.weight(1f))
                AccountTile("Xəzinə", state.savingsBalance, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HeroAction(Icons.Filled.ArrowDownward, "Xəzinəyə qoy", Modifier.weight(1f), onAddToSavings)
                HeroAction(Icons.Filled.ArrowUpward, "Xəzinədən götür", Modifier.weight(1f), onTakeFromSavings)
                HeroAction(Icons.Filled.Payments, "Xəzinədən ödə", Modifier.weight(1f), onPayFromSavings)
                HeroAction(Icons.Filled.Tune, "Balansı düzəlt", Modifier.weight(1f), onAdjust)
            }
        }
    }
}

@Composable
private fun AccountTile(label: String, amount: Long, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (label == "Xəzinə") {
                Icon(Icons.Filled.Savings, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
        }
        Text(
            Money.format(amount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun MonthSummary(state: HomeSummary) {
    Column {
        SectionHeader("Bu ay · ${state.monthLabel}")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Gəlir",
                value = Money.format(state.monthIncome),
                delta = deltaOf(state.monthIncome, state.previousMonthIncome, upIsGood = true, versus = "${state.comparisonPhrase} görə"),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "Xərc",
                value = Money.format(state.monthExpense),
                delta = deltaOf(state.monthExpense, state.previousMonthExpense, upIsGood = false, versus = "${state.comparisonPhrase} görə"),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        val net = state.monthIncome - state.monthExpense
        // Shown only once the month has both income and spending: with no expense yet it is
        // always a meaningless 100%.
        val rate = FinanceMath.savingsRate(state.monthIncome, state.monthExpense)
            ?.let { " · qənaət dərəcəsi ${FinanceMath.percent(it)}" }
            .orEmpty()
        StatTile(
            label = "Ayın qalığı (gəlir − xərc)",
            value = Money.format(net, withSign = true) + rate,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BudgetsCard(state: HomeSummary, onManageCategories: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Aylıq büdcələr", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = onManageCategories) { Text(if (state.budgets.isEmpty()) "Təyin et" else "İdarə et") }
            }
            if (state.budgets.isEmpty()) {
                Text(
                    "Kateqoriyalara aylıq limit qoyun — limitə yaxınlaşanda və aşanda burada xəbərdarlıq görəcəksiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    state.budgets.take(4).forEach { BudgetMeter(it) }
                }
            }
        }
    }
}

@Composable
private fun SixMonthsCard(state: HomeSummary) {
    val chart = LocalChartColors.current
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val bars = state.lastSixMonths
    val readout = selected?.let { bars.getOrNull(it) }?.let {
        "${it.detailLabel}: gəlir ${Money.format(it.income)} · xərc ${Money.format(it.expense)}"
    }
    ChartCard(
        title = "Son 6 ay: gəlir və xərc",
        subtitle = "Köçürmələr və düzəlişlər daxil deyil",
        description = "Son altı ayın gəlir və xərc sütun qrafiki. " + bars.joinToString("; ") {
            "${it.detailLabel}: gəlir ${Money.format(it.income)}, xərc ${Money.format(it.expense)}"
        },
        legend = listOf(LegendEntry("Gəlir", chart.income), LegendEntry("Xərc", chart.expense)),
        readout = readout,
        tableHeader = listOf("Ay", "Gəlir", "Xərc", "Qalıq"),
        tableRows = bars.map {
            listOf(it.detailLabel, Money.format(it.income), Money.format(it.expense), Money.format(it.income - it.expense, withSign = true))
        }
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
private fun MonthCategoriesCard(shares: List<CategoryShare>, total: Long, monthLabel: String) {
    CategoryDonutCard(
        title = "Bu ayın xərcləri",
        subtitle = "$monthLabel · kateqoriyalar üzrə",
        shares = shares,
        total = total,
        totalLabel = "Cəmi xərc"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdjustBalanceDialog(
    state: HomeSummary,
    onDismiss: () -> Unit,
    onConfirm: (Account, Long) -> Unit
) {
    var account by rememberSaveable { mutableStateOf(Account.MAIN) }
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val current = if (account == Account.MAIN) state.mainBalance else state.savingsBalance

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Balansı düzəlt") },
        text = {
            Column {
                Text(
                    "Hesabdakı real məbləği yazın. Fərq “balans düzəlişi” kimi qeyd olunacaq və gəlir/xərc statistikasına düşməyəcək.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    Account.values().forEachIndexed { index, item ->
                        SegmentedButton(
                            selected = account == item,
                            onClick = { account = item; error = null },
                            shape = SegmentedButtonDefaults.itemShape(index, Account.values().size)
                        ) { Text(item.title) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Tətbiqdəki balans: ${Money.format(current)}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = { Text("Faktiki balans") },
                    suffix = { Text(Money.CURRENCY) },
                    isError = error != null,
                    supportingText = { error?.let { Text(it) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val trimmed = text.trim()
                val negative = trimmed.startsWith("-") || trimmed.startsWith("−")
                if (negative && account == Account.SAVINGS) {
                    error = "Xəzinə balansı mənfi ola bilməz"
                    return@Button
                }
                val body = if (negative) trimmed.drop(1) else trimmed
                val isZero = body.replace(',', '.').toDoubleOrNull() == 0.0
                when (val parsed = Money.parse(body)) {
                    is Money.ParseResult.Ok -> onConfirm(account, if (negative) -parsed.minor else parsed.minor)
                    is Money.ParseResult.Error -> if (isZero) onConfirm(account, 0) else error = parsed.message
                }
            }) { Text("Yadda saxla") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Ləğv et") } }
    )
}
