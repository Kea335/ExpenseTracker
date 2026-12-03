package com.example.expensetracker.presentation.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.presentation.components.CategoryIcons
import com.example.expensetracker.ui.theme.LocalChartColors

private val colorNames = listOf("Mavi", "Narıncı", "Firuzəyi", "Sarı", "Çəhrayı", "Yaşıl", "Bənövşəyi", "Qırmızı")

/** Create or edit a category: name, icon, colour slot and an optional monthly budget. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryDialog(
    initial: Category?,
    existingNames: List<String>,
    suggestedSlot: Int,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit
) {
    val chart = LocalChartColors.current
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var iconKey by rememberSaveable { mutableStateOf(initial?.iconKey ?: "tag") }
    var slot by rememberSaveable { mutableStateOf(initial?.colorSlot ?: suggestedSlot) }
    var budgetText by rememberSaveable { mutableStateOf(initial?.monthlyBudgetMinor?.let { Money.toInput(it) } ?: "") }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val trimmed = name.trim()
    val nameError = when {
        trimmed.isEmpty() -> "Ad boş ola bilməz"
        trimmed.length > 30 -> "Ad ən çox 30 simvol ola bilər"
        existingNames.any { it.equals(trimmed, ignoreCase = true) && !it.equals(initial?.name, ignoreCase = true) } ->
            "Bu adda kateqoriya artıq var"
        else -> null
    }
    val budgetResult = if (budgetText.isBlank()) null else Money.parse(budgetText)
    val budgetError = (budgetResult as? Money.ParseResult.Error)?.message

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Yeni kateqoriya" else "Kateqoriyanı düzəlt") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ad") },
                    singleLine = true,
                    isError = showErrors && nameError != null,
                    supportingText = { if (showErrors && nameError != null) Text(nameError) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("Rəng", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    chart.categorical.forEachIndexed { index, color ->
                        val isSelected = slot == index
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(3.dp, if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                .clickable(role = Role.RadioButton) { slot = index }
                                .semantics {
                                    contentDescription = colorNames[index]
                                    selected = isSelected
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("İkon", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                val accent = chart.category(slot)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryIcons.all.forEach { (key, icon) ->
                        val isSelected = key == iconKey
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) accent else accent.copy(alpha = 0.12f))
                                .clickable(role = Role.RadioButton) { iconKey = key }
                                .semantics { selected = isSelected },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = key, tint = if (isSelected) Color.White else accent, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Aylıq büdcə (istəyə bağlı)") },
                    suffix = { Text(Money.CURRENCY) },
                    singleLine = true,
                    isError = budgetError != null,
                    supportingText = {
                        Text(budgetError ?: "Bu kateqoriyada ayda nə qədər xərcləmək istəyirsiniz")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                showErrors = true
                if (nameError == null && budgetError == null) {
                    onSave(
                        Category(
                            id = initial?.id ?: 0,
                            name = trimmed,
                            colorSlot = slot,
                            iconKey = iconKey,
                            monthlyBudgetMinor = (budgetResult as? Money.ParseResult.Ok)?.minor,
                            isSystem = initial?.isSystem ?: false
                        )
                    )
                }
            }) { Text("Yadda saxla") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Ləğv et") } }
    )
}

/** First colour slot no category uses yet, so new categories stay distinguishable. */
fun nextFreeSlot(categories: List<Category>): Int {
    val used = categories.map { it.colorSlot }.toSet()
    return (0 until 8).firstOrNull { it !in used } ?: (categories.size % 8)
}
