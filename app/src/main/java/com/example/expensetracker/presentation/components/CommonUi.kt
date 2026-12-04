package com.example.expensetracker.presentation.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.expensetracker.domain.analytics.BudgetStatus
import com.example.expensetracker.domain.analytics.FinanceMath
import com.example.expensetracker.domain.model.Account
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.model.Transaction
import com.example.expensetracker.domain.model.TransactionType
import com.example.expensetracker.ui.theme.LocalChartColors
import kotlin.math.abs

// ---------- Transactions ----------

fun Transaction.title(): String = when (type) {
    TransactionType.INCOME, TransactionType.EXPENSE -> category?.name ?: "Kateqoriyasız"
    TransactionType.TRANSFER -> if (account == Account.MAIN) "Xəzinəyə köçürmə" else "Xəzinədən götürülüb"
    TransactionType.ADJUSTMENT -> "Balans düzəlişi · ${account.title}"
}

fun Transaction.amountText(): String = when (type) {
    TransactionType.INCOME -> Money.format(amountMinor, withSign = true)
    TransactionType.EXPENSE -> Money.format(-amountMinor)
    TransactionType.TRANSFER -> Money.format(amountMinor)
    TransactionType.ADJUSTMENT -> Money.format(amountMinor, withSign = true)
}

@Composable
fun TransactionRow(
    tx: Transaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDate: Boolean = false
) {
    val chart = LocalChartColors.current
    val (icon, tint) = when (tx.type) {
        TransactionType.INCOME, TransactionType.EXPENSE ->
            CategoryIcons.forKey(tx.category?.iconKey) to chart.category(tx.category?.colorSlot ?: -1)
        TransactionType.TRANSFER -> Icons.Filled.SwapHoriz to chart.savings
        TransactionType.ADJUSTMENT -> Icons.Filled.Tune to chart.rest
    }
    val accountHint = when {
        tx.type == TransactionType.EXPENSE && tx.account == Account.SAVINGS -> "Xəzinədən ödənilib"
        tx.type == TransactionType.INCOME && tx.account == Account.SAVINGS -> "Xəzinəyə"
        else -> null
    }
    val whenText = if (showDate) {
        "${AzDates.short(AzDates.toDate(tx.timestamp))}, ${AzDates.time(tx.timestamp)}"
    } else {
        AzDates.time(tx.timestamp)
    }
    val subtitle = listOfNotNull(tx.note.ifBlank { null }, accountHint, whenText).joinToString(" · ")
    val amountColor = when (tx.type) {
        TransactionType.INCOME -> chart.deltaGoodText
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBubble(icon = icon, color = tint, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    tx.title(),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                tx.amountText(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
        }
    }
}

@Composable
fun IconBubble(icon: ImageVector, color: Color, size: Dp = 40.dp, contentDescription: String? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = color, modifier = Modifier.size(size * 0.5f))
    }
}

/** Why a swipe-delete was refused: [after] is the savings balance the deletion would leave. */
fun savingsDeleteBlockedMessage(after: Long): String =
    "Silinmədi: xəzinə balansı ${Money.format(after)} olardı. Əvvəlcə xəzinədən edilən xərcləri düzəldin."

/** [onDelete] returns false to refuse; the row then slides back instead of disappearing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDelete(onDelete: () -> Boolean, content: @Composable () -> Unit) {
    val currentOnDelete by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            value == SwipeToDismissBoxValue.EndToStart && currentOnDelete()
        }
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LocalChartColors.current.critical)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sil", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = Color.White)
                }
            }
        }
    ) {
        content()
    }
}

// ---------- Layout helpers ----------

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBubble(icon = icon, color = MaterialTheme.colorScheme.primary, size = 64.dp)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

// ---------- Stat tiles ----------

data class DeltaInfo(val text: String, val isUp: Boolean, val isGood: Boolean, val isFlat: Boolean = false)

/** Signed change vs the previous period; null when there is nothing to compare with. */
fun deltaOf(current: Long, previous: Long, upIsGood: Boolean, versus: String): DeltaInfo? {
    if (previous <= 0) return null
    val change = (current - previous).toDouble() / previous
    if (abs(change) < 0.005) return DeltaInfo("Dəyişməyib ($versus)", isUp = false, isGood = true, isFlat = true)
    val up = change > 0
    // Against a tiny base a percentage stops meaning anything ("32500%"): say "N dəfə" instead.
    val amount = when {
        up && change >= 9.5 -> "${Math.round(change + 1)} dəfə çox"
        up && change >= 1.0 -> "${"%.1f".format(java.util.Locale("az"), change + 1).removeSuffix(",0")} dəfə çox"
        up -> "${FinanceMath.percent(change)} çox"
        else -> "${FinanceMath.percent(-change)} az"
    }
    return DeltaInfo(text = "$versus $amount", isUp = up, isGood = up == upIsGood)
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, delta: DeltaInfo? = null) {
    val chart = LocalChartColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            if (delta != null) {
                Spacer(Modifier.height(4.dp))
                val color = when {
                    delta.isFlat -> MaterialTheme.colorScheme.onSurfaceVariant
                    delta.isGood -> chart.deltaGoodText
                    else -> chart.deltaBadText
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when {
                            delta.isFlat -> Icons.AutoMirrored.Filled.TrendingFlat
                            delta.isUp -> Icons.AutoMirrored.Filled.TrendingUp
                            else -> Icons.AutoMirrored.Filled.TrendingDown
                        },
                        contentDescription = when {
                            delta.isFlat -> "Dəyişməyib"
                            delta.isUp -> "Artım"
                            else -> "Azalma"
                        },
                        tint = color,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(delta.text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 2)
                }
            }
        }
    }
}

// ---------- Budget meter ----------

@Composable
fun BudgetMeter(status: BudgetStatus, modifier: Modifier = Modifier) {
    val chart = LocalChartColors.current
    val ratio = status.ratio
    val (fill, icon, text) = when {
        ratio > 1f -> Triple(chart.critical, Icons.Filled.Error, "Limit aşılıb: ${Money.format(-status.remaining)} artıq")
        ratio >= 0.8f -> Triple(chart.warning, Icons.Filled.Warning, "Limitə az qalıb: ${Money.format(status.remaining)}")
        else -> Triple(chart.good, Icons.Filled.CheckCircle, "${Money.format(status.remaining)} qalıb")
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(
                icon = CategoryIcons.forKey(status.category.iconKey),
                color = chart.category(status.category.colorSlot),
                size = 28.dp
            )
            Spacer(Modifier.width(10.dp))
            Text(
                status.category.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${Money.format(status.spent)} / ${Money.format(status.limit)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(fill.copy(alpha = 0.2f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fill)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = fill, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "$text · ${FinanceMath.percent(ratio.toDouble())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------- Chart card with legend + table view ----------

data class LegendEntry(val label: String, val color: Color)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Legend(entries: List<LegendEntry>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        entries.forEach { entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(entry.color)
                )
                Spacer(Modifier.width(6.dp))
                Text(entry.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Card for every chart: title, optional legend, a readout line for the tapped value and a
 * table view twin, so no value is reachable only by colour or by tapping.
 */
@Composable
fun ChartCard(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    legend: List<LegendEntry> = emptyList(),
    readout: String? = null,
    tableHeader: List<String>? = null,
    tableRows: List<List<String>> = emptyList(),
    content: @Composable () -> Unit
) {
    var showTable by rememberSaveable(title) { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (subtitle != null) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (tableHeader != null) {
                    IconButton(onClick = { showTable = !showTable }) {
                        Icon(
                            if (showTable) Icons.Filled.BarChart else Icons.Filled.TableChart,
                            contentDescription = if (showTable) "Qrafiki göstər" else "Cədvəl kimi göstər",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (showTable && tableHeader != null) {
                Spacer(Modifier.height(8.dp))
                DataTable(tableHeader, tableRows)
            } else {
                if (legend.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Legend(legend)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    readout ?: "Dəyəri görmək üçün qrafikə toxunun",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (readout != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (readout != null) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.semantics { contentDescription = description }) { content() }
            }
        }
    }
}

@Composable
fun DataTable(header: List<String>, rows: List<List<String>>) {
    Column(Modifier.fillMaxWidth()) {
        TableLine(header, isHeader = true)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (rows.isEmpty()) {
            Text(
                "Məlumat yoxdur",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        rows.forEach { row ->
            TableLine(row, isHeader = false)
        }
    }
}

@Composable
private fun TableLine(cells: List<String>, isHeader: Boolean) {
    Row(Modifier.padding(vertical = 6.dp)) {
        cells.forEachIndexed { index, cell ->
            Text(
                cell,
                modifier = Modifier.weight(if (index == 0) 1.4f else 1f),
                style = if (isHeader) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
                color = if (isHeader) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textAlign = if (index == 0) TextAlign.Start else TextAlign.End,
                fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}
