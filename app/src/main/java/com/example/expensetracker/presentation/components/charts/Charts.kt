package com.example.expensetracker.presentation.components.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expensetracker.domain.model.AzDates
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.ui.theme.LocalChartColors
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt

// Shared mark specs: bars ≤ 24dp with a 4dp rounded data end, 2dp gaps between touching
// marks, 2dp lines, ≥ 8dp markers with a 2dp surface ring, hairline solid gridlines.

private val BAR_MAX = 24.dp
private val BAR_GAP = 2.dp
private val BAR_RADIUS = 4.dp
private val LINE_WIDTH = 2.dp
private val DOT_RADIUS = 4.dp
private val RING = 2.dp

// ======================= Donut =======================

data class DonutSlice(val label: String, val value: Long, val color: Color)

/** Part-to-whole for at most 6 slices (fold the tail before calling). Tap a slice to focus it. */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    centerLabel: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    thickness: Dp = 22.dp
) {
    val chart = LocalChartColors.current
    val total = slices.sumOf { it.value }.coerceAtLeast(1)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val distance = sqrt(dx * dx + dy * dy)
                        val outer = min(size.width, size.height) / 2f
                        val inner = outer - thickness.toPx() - 16.dp.toPx()
                        if (distance < inner || distance > outer + 8.dp.toPx()) {
                            currentOnSelect(null)
                            return@detectTapGestures
                        }
                        var angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 90f
                        if (angle < 0f) angle += 360f
                        var accumulated = 0f
                        val index = slices.indexOfFirst { slice ->
                            accumulated += slice.value.toFloat() / total * 360f
                            angle <= accumulated
                        }
                        currentOnSelect(if (index == currentSelected || index < 0) null else index)
                    }
                }
        ) {
            val stroke = thickness.toPx()
            val grow = 6.dp.toPx()
            val diameter = size.minDimension - stroke - grow * 2
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            if (slices.isEmpty()) {
                drawArc(chart.grid, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                return@Canvas
            }
            val gapDegrees = if (slices.size > 1) Math.toDegrees((BAR_GAP.toPx() / (diameter / 2f)).toDouble()).toFloat() else 0f
            var start = -90f
            slices.forEachIndexed { index, slice ->
                val sweep = slice.value.toFloat() / total * 360f * progress.value
                val visible = sweep - gapDegrees
                if (visible > 0f) {
                    val isSelected = index == selectedIndex
                    val dimmed = selectedIndex != null && !isSelected
                    drawArc(
                        color = if (dimmed) slice.color.copy(alpha = 0.3f) else slice.color,
                        startAngle = start + gapDegrees / 2f,
                        sweepAngle = visible,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = if (isSelected) stroke + grow else stroke)
                    )
                }
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                centerLabel,
                style = MaterialTheme.typography.labelMedium,
                color = chart.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Text(
                centerValue,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = chart.textPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ======================= Grouped / single bars =======================

data class BarSeries(val name: String, val color: Color)

/**
 * Vertical bars from one baseline. [values] is values[group][series]. One series = one colour
 * and no legend; two series sit side by side with a 2dp gap. Tap a group to read it.
 */
@Composable
fun GroupedBarChart(
    labels: List<String>,
    values: List<List<Long>>,
    series: List<BarSeries>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 190.dp
) {
    val chart = LocalChartColors.current
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, color = chart.textSecondary)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(values) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
    }
    val scale = remember(values) { niceScale(0, values.flatten().maxOrNull() ?: 0) }
    val tickLabels = remember(scale) { axisLabels(scale.ticks) }
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(labels.size) {
                detectTapGestures { offset ->
                    val left = tickLabels.maxOf { measurer.measure(it, labelStyle).size.width } + 8.dp.toPx()
                    val groupWidth = (size.width - left) / labels.size.coerceAtLeast(1)
                    val index = ((offset.x - left) / groupWidth).toInt()
                    val valid = offset.x >= left && index in labels.indices
                    currentOnSelect(if (!valid || index == currentSelected) null else index)
                }
            }
    ) {
        val tickLayouts = tickLabels.map { measurer.measure(it, labelStyle) }
        val left = (tickLayouts.maxOfOrNull { it.size.width } ?: 0) + 8.dp.toPx()
        val xLabelHeight = measurer.measure("Ag", labelStyle).size.height.toFloat()
        val top = xLabelHeight / 2f
        val bottom = size.height - xLabelHeight - 6.dp.toPx()
        val plotHeight = bottom - top
        val groupWidth = (size.width - left) / labels.size.coerceAtLeast(1)

        // Gridlines + y ticks
        scale.ticks.forEachIndexed { i, tick ->
            val y = bottom - scale.fraction(tick) * plotHeight
            drawLine(if (tick == 0L) chart.axis else chart.grid, Offset(left, y), Offset(size.width, y), strokeWidth = 1f)
            val layout = tickLayouts[i]
            drawText(layout, topLeft = Offset(left - 8.dp.toPx() - layout.size.width, y - layout.size.height / 2f))
        }

        // Selected group highlight
        selectedIndex?.takeIf { it in labels.indices }?.let { index ->
            drawRect(
                color = chart.textPrimary.copy(alpha = 0.06f),
                topLeft = Offset(left + index * groupWidth, top),
                size = Size(groupWidth, plotHeight)
            )
        }

        val k = series.size.coerceAtLeast(1)
        val gap = BAR_GAP.toPx()
        val barWidth = min(BAR_MAX.toPx(), (groupWidth * 0.72f - gap * (k - 1)) / k).coerceAtLeast(2f)
        val content = barWidth * k + gap * (k - 1)

        values.forEachIndexed { groupIndex, groupValues ->
            val x0 = left + groupIndex * groupWidth + (groupWidth - content) / 2f
            groupValues.forEachIndexed bar@{ seriesIndex, value ->
                if (value <= 0) return@bar
                val h = scale.fraction(value) * plotHeight * progress.value
                val x = x0 + seriesIndex * (barWidth + gap)
                val dimmed = selectedIndex != null && selectedIndex != groupIndex
                val color = series.getOrNull(seriesIndex)?.color ?: chart.rest
                drawTopRoundedBar(x, bottom - h, barWidth, h, if (dimmed) color.copy(alpha = 0.35f) else color)
            }
        }

        // X labels, thinned out when they would collide
        val labelLayouts = labels.map { measurer.measure(it, labelStyle) }
        val widest = labelLayouts.maxOfOrNull { it.size.width } ?: 0
        val step = ceil((widest + 6.dp.toPx()) / groupWidth).toInt().coerceAtLeast(1)
        labelLayouts.forEachIndexed { i, layout ->
            if (i % step != 0 && i != selectedIndex) return@forEachIndexed
            val cx = left + i * groupWidth + groupWidth / 2f
            drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, bottom + 6.dp.toPx()))
        }
    }
}

private fun DrawScope.drawTopRoundedBar(x: Float, y: Float, width: Float, height: Float, color: Color) {
    val r = min(BAR_RADIUS.toPx(), min(width / 2f, height))
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                left = x,
                top = y,
                right = x + width,
                bottom = y + height,
                topLeftCornerRadius = CornerRadius(r, r),
                topRightCornerRadius = CornerRadius(r, r),
                bottomRightCornerRadius = CornerRadius.Zero,
                bottomLeftCornerRadius = CornerRadius.Zero
            )
        )
    }
    drawPath(path, color)
}

// ======================= Line =======================

/**
 * Single-series line with a 10% area wash, end marker, and a crosshair on tap / drag.
 * [xLabels] has one entry per value; only the first, middle and last are drawn.
 */
@Composable
fun LineChart(
    values: List<Long>,
    xLabels: List<String>,
    color: Color,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp
) {
    val chart = LocalChartColors.current
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, color = chart.textSecondary)
    val scale = remember(values) {
        if (values.isEmpty()) niceScale(0, 0) else niceScale(values.min(), values.max())
    }
    val tickLabels = remember(scale) { axisLabels(scale.ticks) }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(values) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }

    fun indexAt(x: Float, width: Float, left: Float): Int? {
        if (values.isEmpty()) return null
        if (values.size == 1) return 0
        val stepX = (width - left) / (values.size - 1)
        return ((x - left) / stepX).let { kotlin.math.round(it).toInt() }.coerceIn(0, values.size - 1)
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(values) {
                detectTapGestures { offset ->
                    val left = tickLabels.maxOf { measurer.measure(it, labelStyle).size.width } + 8.dp.toPx()
                    currentOnSelect(indexAt(offset.x, size.width - 8.dp.toPx(), left))
                }
            }
            .pointerInput(values) {
                detectHorizontalDragGestures(onDragEnd = {}) { change, _ ->
                    val left = tickLabels.maxOf { measurer.measure(it, labelStyle).size.width } + 8.dp.toPx()
                    currentOnSelect(indexAt(change.position.x, size.width - 8.dp.toPx(), left))
                }
            }
    ) {
        val tickLayouts = tickLabels.map { measurer.measure(it, labelStyle) }
        val left = (tickLayouts.maxOfOrNull { it.size.width } ?: 0) + 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val xLabelHeight = measurer.measure("Ag", labelStyle).size.height.toFloat()
        val top = xLabelHeight / 2f + DOT_RADIUS.toPx()
        val bottom = size.height - xLabelHeight - 6.dp.toPx()
        val plotHeight = bottom - top

        scale.ticks.forEachIndexed { i, tick ->
            val y = bottom - scale.fraction(tick) * plotHeight
            drawLine(if (tick == 0L) chart.axis else chart.grid, Offset(left, y), Offset(right, y), strokeWidth = 1f)
            val layout = tickLayouts[i]
            drawText(layout, topLeft = Offset(left - 8.dp.toPx() - layout.size.width, y - layout.size.height / 2f))
        }
        if (values.isEmpty()) return@Canvas

        val stepX = if (values.size > 1) (right - left) / (values.size - 1) else 0f
        val points = values.mapIndexed { i, v ->
            val x = if (values.size == 1) (left + right) / 2f else left + i * stepX
            val target = bottom - scale.fraction(v) * plotHeight
            Offset(x, bottom - (bottom - target) * progress.value)
        }

        if (points.size > 1) {
            val line = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(points.last().x, bottom)
                lineTo(points.first().x, bottom)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.16f), color.copy(alpha = 0.02f)), startY = top, endY = bottom))
            drawPath(line, color, style = Stroke(width = LINE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val marked = selectedIndex?.takeIf { it in points.indices }
        if (marked != null) {
            val p = points[marked]
            drawLine(chart.axis, Offset(p.x, top), Offset(p.x, bottom), strokeWidth = 1.dp.toPx())
            drawMarker(p, color, chart.surface)
        } else {
            drawMarker(points.last(), color, chart.surface)
        }

        // First / middle / last x labels
        val shown = listOf(0, values.lastIndex / 2, values.lastIndex).distinct()
        shown.forEach { i ->
            val text = xLabels.getOrNull(i) ?: return@forEach
            val layout = measurer.measure(text, labelStyle)
            val x = when (i) {
                0 -> points[i].x
                values.lastIndex -> points[i].x - layout.size.width
                else -> points[i].x - layout.size.width / 2f
            }.coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(x, bottom + 6.dp.toPx()))
        }
    }
}

private fun DrawScope.drawMarker(center: Offset, color: Color, ring: Color) {
    drawCircle(ring, radius = DOT_RADIUS.toPx() + RING.toPx(), center = center)
    drawCircle(color, radius = DOT_RADIUS.toPx(), center = center)
}

// ======================= Sparkline =======================

@Composable
fun Sparkline(values: List<Long>, color: Color, ringColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val lo = values.min()
        val hi = values.max()
        val span = (hi - lo).coerceAtLeast(1).toFloat()
        val pad = DOT_RADIUS.toPx() + RING.toPx()
        val stepX = (size.width - pad * 2) / (values.size - 1)
        val points = values.mapIndexed { i, v ->
            Offset(pad + i * stepX, pad + (size.height - pad * 2) * (1f - (v - lo) / span))
        }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(area, color.copy(alpha = 0.12f))
        drawPath(line, color, style = Stroke(width = LINE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawMarker(points.last(), color, ringColor)
    }
}

// ======================= Calendar heatmap =======================

/**
 * One month of daily spending on a single-hue sequential ramp (5 steps, darker/brighter = more).
 * Empty days use a neutral cell; future days are outlined only.
 */
@Composable
fun CalendarHeatmap(
    month: LocalDate,
    values: Map<LocalDate, Long>,
    today: LocalDate,
    selected: LocalDate?,
    onSelect: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier
) {
    val chart = LocalChartColors.current
    val first = month.withDayOfMonth(1)
    val daysInMonth = first.lengthOfMonth()
    val leading = first.dayOfWeek.value - 1
    val max = values.values.maxOrNull() ?: 0L
    val cells: List<LocalDate?> = List(leading) { null } + (1..daysInMonth).map { first.withDayOfMonth(it) }
    val rows = cells.chunked(7)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DayOfWeek.values().forEach { day ->
                Text(
                    AzDates.weekdayShort(day),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = chart.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        rows.forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { i ->
                    val date = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        if (date != null) {
                            val value = values[date] ?: 0L
                            val isFuture = date.isAfter(today)
                            val fill = when {
                                isFuture && value == 0L -> Color.Transparent
                                value <= 0L -> chart.heatEmpty
                                else -> chart.heat[heatBin(value, max, chart.heat.size)]
                            }
                            val textColor = if (fill == Color.Transparent || fill == chart.heatEmpty) {
                                chart.textSecondary
                            } else if (fill.luminance() > 0.45f) {
                                Color(0xFF0B0B0B)
                            } else {
                                Color.White
                            }
                            val borderColor = when (date) {
                                selected -> MaterialTheme.colorScheme.primary
                                today -> chart.textPrimary
                                else -> if (isFuture) chart.grid else Color.Transparent
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(fill)
                                    .border(
                                        width = if (date == selected || date == today) 2.dp else 1.dp,
                                        color = borderColor,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable { onSelect(if (date == selected) null else date) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Boş", style = MaterialTheme.typography.labelSmall, color = chart.textSecondary)
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(chart.heatEmpty))
            Spacer(Modifier.width(12.dp))
            Text("Az", style = MaterialTheme.typography.labelSmall, color = chart.textSecondary)
            Spacer(Modifier.width(4.dp))
            chart.heat.forEach { c ->
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(c))
                Spacer(Modifier.width(2.dp))
            }
            Spacer(Modifier.width(2.dp))
            Text("Çox", style = MaterialTheme.typography.labelSmall, color = chart.textSecondary)
        }
    }
}

private fun heatBin(value: Long, max: Long, bins: Int): Int {
    if (max <= 0) return 0
    val fraction = value.toDouble() / max
    return (ceil(fraction * bins).toInt() - 1).coerceIn(0, bins - 1)
}
