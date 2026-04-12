package com.example.expensetracker.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ComparisonChart(
    income: Double,
    expense: Double,
    treasury: Double,
    modifier: Modifier = Modifier
) {
    val total = income + expense + treasury
    val incomeWeight = if (total > 0) (income / total).toFloat() else 0.33f
    val expenseWeight = if (total > 0) (expense / total).toFloat() else 0.33f
    val treasuryWeight = if (total > 0) (treasury / total).toFloat() else 0.34f

    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Maliyyə Balansı",
            style = MaterialTheme.typography.labelSmall,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Gray.copy(alpha = 0.1f))
        ) {
            if (incomeWeight > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(incomeWeight)
                        .background(Color(0xFF4CAF50)),
                    contentAlignment = Alignment.Center
                ) {
                    if (incomeWeight > 0.1f) Text("Gəlir", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (treasuryWeight > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(treasuryWeight)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    if (treasuryWeight > 0.1f) Text("Xəzinə", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (expenseWeight > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(expenseWeight)
                        .background(Color.Gray.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (expenseWeight > 0.1f) Text("Xərc", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LegendItem("Gəlir", "₼%.0f".format(income), Color(0xFF4CAF50))
            LegendItem("Xəzinə", "₼%.0f".format(treasury), MaterialTheme.colorScheme.primary)
            LegendItem("Xərc", "₼%.0f".format(expense), Color.Gray)
        }
    }
}

@Composable
fun LegendItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        }
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}
