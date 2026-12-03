package com.example.expensetracker.presentation.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.domain.model.Category
import com.example.expensetracker.domain.model.Money
import com.example.expensetracker.domain.repository.FinanceRepository
import com.example.expensetracker.presentation.components.CategoryIcons
import com.example.expensetracker.presentation.components.IconBubble
import com.example.expensetracker.ui.theme.LocalChartColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoryRow(val category: Category, val transactionCount: Int)

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val repository: FinanceRepository
) : ViewModel() {

    val rows: StateFlow<List<CategoryRow>> = combine(repository.categories, repository.transactions) { categories, txs ->
        val counts = txs.groupingBy { it.category?.id }.eachCount()
        categories.map { CategoryRow(it, counts[it.id] ?: 0) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun save(category: Category) {
        viewModelScope.launch {
            runCatching { repository.saveCategory(category) }
                .onSuccess { _messages.send("“${category.name}” yadda saxlanıldı") }
                .onFailure { _messages.send("Xəta: ${it.message}") }
        }
    }

    fun delete(category: Category) {
        viewModelScope.launch {
            runCatching { repository.deleteCategory(category.id) }
                .onSuccess { _messages.send("“${category.name}” silindi") }
                .onFailure { _messages.send("Silinmədi: ${it.message}") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val rows by viewModel.rows.collectAsState()
    val chart = LocalChartColors.current
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<Category?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CategoryRow?>(null) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Kateqoriyalar və büdcələr", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { creating = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Filled.Add, contentDescription = "Kateqoriya əlavə et") }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    "Toxunaraq adı, rəngi, ikonu və aylıq büdcəni dəyişin. Silinən kateqoriyanın əməliyyatları itmir — “Digər”ə köçürülür.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(rows, key = { it.category.id }) { row ->
                val category = row.category
                Surface(
                    onClick = { editing = category },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                        leadingContent = {
                            IconBubble(CategoryIcons.forKey(category.iconKey), chart.category(category.colorSlot), size = 40.dp)
                        },
                        headlineContent = { Text(category.name, fontWeight = FontWeight.SemiBold) },
                        supportingContent = {
                            val budget = category.monthlyBudgetMinor?.let { "Büdcə: ${Money.format(it)}/ay" } ?: "Büdcə yoxdur"
                            Text("$budget · ${row.transactionCount} əməliyyat")
                        },
                        trailingContent = {
                            if (category.isSystem) {
                                Icon(Icons.Filled.Lock, contentDescription = "Silinə bilməz", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                IconButton(onClick = { deleting = row }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "${category.name} kateqoriyasını sil")
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    val categories = rows.map { it.category }
    if (creating || editing != null) {
        CategoryDialog(
            initial = editing,
            existingNames = categories.map { it.name },
            suggestedSlot = nextFreeSlot(categories),
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = {
                viewModel.save(it)
                creating = false
                editing = null
            }
        )
    }

    deleting?.let { row ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text("“${row.category.name}” silinsin?") },
            text = {
                Text(
                    if (row.transactionCount > 0) {
                        "Bu kateqoriyadakı ${row.transactionCount} əməliyyat silinməyəcək, “Digər” kateqoriyasına köçürüləcək."
                    } else {
                        "Bu kateqoriyada əməliyyat yoxdur."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(row.category)
                    deleting = null
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Ləğv et") } }
        )
    }
}
