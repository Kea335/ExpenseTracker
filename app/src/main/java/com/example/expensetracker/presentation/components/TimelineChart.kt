package com.example.expensetracker.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.MaterialTheme
import com.example.expensetracker.data.local.dao.ExpenseWithCategory

@Composable
fun TimelineChart(
    expenses: List<ExpenseWithCategory>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    
    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val padding = 40f
        
        val sortedExpenses = expenses.sortedBy { it.timestamp }.takeLast(10)
        if (sortedExpenses.isEmpty()) return@Canvas

        val maxAmount = sortedExpenses.maxOf { it.amount }.toFloat()
        val minAmount = 0f
        
        val stepX = (width - 2 * padding) / (sortedExpenses.size - 1).coerceAtLeast(1)
        val rangeY = (maxAmount - minAmount).coerceAtLeast(1f)

        val points = sortedExpenses.mapIndexed { index, expense ->
            val x = padding + index * stepX
            val y = height - padding - ((expense.amount.toFloat() - minAmount) / rangeY * (height - 2 * padding))
            Offset(x, y)
        }

        // Draw line
        val path = Path().apply {
            points.forEachIndexed { index, offset ->
                if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
            }
        }
        
        drawPath(
            path = path,
            color = primaryColor,
            style = Stroke(width = 4f)
        )

        // Draw points and arrows
        points.forEachIndexed { index, offset ->
            drawCircle(
                color = if (sortedExpenses[index].isIncome) Color(0xFF4CAF50) else primaryColor,
                radius = 8f,
                center = offset
            )
            
            // Vertical arrows
            val arrowLength = 30f
            val isIncome = sortedExpenses[index].isIncome
            val startY = offset.y
            val endY = if (isIncome) offset.y - arrowLength else offset.y + arrowLength
            
            drawLine(
                color = if (isIncome) Color(0xFF4CAF50) else primaryColor,
                start = Offset(offset.x, startY),
                end = Offset(offset.x, endY),
                strokeWidth = 2f
            )
        }
    }
}
