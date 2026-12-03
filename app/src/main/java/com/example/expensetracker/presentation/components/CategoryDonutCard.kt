package com.example.expensetracker.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.expensetracker.domain.analytics.CategoryShare
import com.example.expensetracker.domain.analytics.FinanceMath
import com.example.expensetracker.domain.analytics.foldTail
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.presentation.components.charts.DonutChart
import com.example.expensetracker.presentation.components.charts.DonutSlice
import com.example.expensetracker.ui.theme.LocalChartColors

/**
 * Category share as a donut (max 6 slices, the tail folded into "Qalanları") with a ranked
 * legend underneath that carries the names, shares and amounts in text colours.
 * [showChange] adds the change vs the previous period to the table view.
 */
@Composable
fun CategoryDonutCard(
    title: String,
    subtitle: String,
    shares: List<CategoryShare>,
    total: Long,
    totalLabel: String,
    showChange: Boolean = false
) {
    val chart = LocalChartColors.current
    var selected by rememberSaveable(title) { mutableStateOf<Int?>(null) }
    val folded = shares.foldTail(6)
    val slices = folded.map { DonutSlice(it.name, it.amount, chart.category(it.colorSlot)) }
    val focus = selected?.let { folded.getOrNull(it) }

    ChartCard(
        title = title,
        subtitle = subtitle,
        description = "$title halqa qrafiki. " + folded.joinToString("; ") {
            "${it.name}: ${Money.format(it.amount)}, ${FinanceMath.percent(it.share.toDouble())}"
        },
        readout = focus?.let { "${it.name}: ${Money.format(it.amount)} · ${FinanceMath.percent(it.share.toDouble())}" },
        tableHeader = if (showChange) listOf("Kateqoriya", "Məbləğ", "Pay", "Əvvəlki") else listOf("Kateqoriya", "Məbləğ", "Pay"),
        tableRows = shares.map {
            val base = listOf(it.name, Money.format(it.amount), FinanceMath.percent(it.share.toDouble()))
            if (showChange) base + Money.format(it.previousAmount) else base
        }
    ) {
        Column {
            DonutChart(
                slices = slices,
                selectedIndex = selected,
                onSelect = { selected = it },
                centerLabel = focus?.name ?: totalLabel,
                centerValue = Money.format(focus?.amount ?: total),
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(12.dp))
            // Legend doubles as a ranked list: names and numbers in text colours, identity in the swatch.
            folded.forEachIndexed { index, share ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selected = if (selected == index) null else index }
                        .background(
                            if (selected == index) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f) else Color.Transparent
                        )
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(chart.category(share.colorSlot))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(share.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        FinanceMath.percent(share.share.toDouble()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(Money.format(share.amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
