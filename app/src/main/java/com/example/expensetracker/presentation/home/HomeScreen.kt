package com.example.expensetracker.presentation.home

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.expensetracker.data.local.dao.ExpenseWithCategory
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.example.expensetracker.data.local.entity.CategoryEntity
import com.example.expensetracker.presentation.components.ComparisonChart
import com.example.expensetracker.presentation.components.AbstractChart
import com.example.expensetracker.presentation.components.TimelineChart
import kotlinx.coroutines.flow.map
import com.example.expensetracker.ui.theme.ExpenseTrackerTheme
import com.example.expensetracker.presentation.components.AnimatedPieChart
import com.example.expensetracker.presentation.components.BarChart
import androidx.compose.material.icons.filled.Delete
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// Brand colors
val AppBlack = Color(0xFF121212)
val AppDeepGray = Color(0xFF1E1E1E)
val AppPink = Color(0xFFFF2B6D)
val AppWhite = Color(0xFFF5F5F5)

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onNavigateToAddExpense: () -> Unit,
    onEditExpense: (Int) -> Unit,
    onNavigateToReports: () -> Unit,
    isDarkTheme: Boolean,
    onThemeToggle: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val expenses by viewModel.expenses.collectAsState()
    val balance by viewModel.balance.collectAsState()
    val totalIncome by viewModel.totalIncome.collectAsState()
    val totalExpense by viewModel.totalExpense.collectAsState()
    val expenseByCategory by viewModel.expenseByCategory.collectAsState()
    val treasuryBalance by viewModel.treasury.collectAsState()
    val allCategories by viewModel.categories.collectAsState()
    
    var showDeleteDialog by remember { mutableStateOf<ExpenseWithCategory?>(null) }
    var showTreasuryDialog by remember { mutableStateOf<Boolean>(false) }
    var treasuryAmount by remember { mutableStateOf("") }
    var treasuryNote by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Int?>(null) }
    var treasuryActionType by remember { mutableStateOf(0) } // 0: Add, 1: Withdraw, 2: Transfer to Income, 3: Pay for Expense
    
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { 
                    Text("Xərc Master", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground, letterSpacing = 2.sp)
                },
                navigationIcon = {
                    IconButton(onClick = onThemeToggle) {
                        Icon(
                            if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Tema",
                            tint = AppPink
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToReports) {
                        Icon(Icons.Default.Assessment, contentDescription = "Hesabatlar", tint = AppPink)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
                FloatingActionButton(
                    onClick = onNavigateToAddExpense,
                    containerColor = AppPink,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Əlavə Et")
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    BalanceCard(balance, totalIncome, totalExpense)
                }

                item {
                    TreasuryCard(
                        balance = treasuryBalance,
                        onAction = { type ->
                            treasuryActionType = type
                            showTreasuryDialog = true
                        }
                    )
                }

                if (expenseByCategory.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                        SectionTitle("Statistika")
                        
                        val pagerState = rememberPagerState(pageCount = { 5 })
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                        ) { page ->
                            ChartContainer(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                                when (page) {
                                    0 -> {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("Kategoriya Üzrə", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                                            Spacer(modifier = Modifier.height(16.dp))
                                            AnimatedPieChart(
                                                modifier = Modifier.size(120.dp),
                                                data = expenseByCategory.map { Pair(Color(it.third), it.second) },
                                                strokeWidth = 30f
                                            )
                                        }
                                    }
                                    1 -> {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("Top Xərclər", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                                            Spacer(modifier = Modifier.height(16.dp))
                                            BarChart(
                                                modifier = Modifier.height(120.dp),
                                                data = expenseByCategory.take(5)
                                            )
                                        }
                                    }
                                    2 -> {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("Zenith Dalgaları", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                                            AbstractChart(
                                                modifier = Modifier.size(150.dp),
                                                data = expenseByCategory.map { Pair(Color(it.third), it.second) }
                                            )
                                        }
                                    }
                                    3 -> {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("Maliyyə Balansı (Zaman)", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                                            TimelineChart(
                                                expenses = expenses,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    4 -> {
                                        ComparisonChart(
                                            income = totalIncome,
                                            expense = totalExpense,
                                            treasury = treasuryBalance,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                        
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            repeat(5) { iteration ->
                                val color = if (pagerState.currentPage == iteration) AppPink else Color.Gray.copy(alpha = 0.3f)
                                Box(
                                    modifier = Modifier
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .size(8.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(32.dp))
                    SectionTitle("Son Əməliyyatlar")
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (expenses.isEmpty()) {
                    item {
                        EmptyState()
                    }
                } else {
                    items(expenses, key = { it.id }) { expense ->
                        SwipeToDeleteExpense(
                            expense = expense,
                            onDelete = { showDeleteDialog = expense },
                            onEdit = { onEditExpense(expense.id) }
                        )
                    }
                }
            }

            if (showTreasuryDialog) {
                AlertDialog(
                    onDismissRequest = { showTreasuryDialog = false },
                    title = { 
                        Text(when(treasuryActionType) {
                            0 -> "Xəzinəyə Əlavə Et"
                            1 -> "Xəzinədən Götür"
                            2 -> "Xəzinədən Gəlirə Transfer"
                            else -> "Xəzinə ilə Ödə"
                        })
                    },
                    text = {
                        Column {
                            OutlinedTextField(
                                value = treasuryAmount,
                                onValueChange = { treasuryAmount = it },
                                label = { Text("Məbləğ") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            if (treasuryActionType == 3) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = treasuryNote,
                                    onValueChange = { treasuryNote = it },
                                    label = { Text("Qeyd") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                // Category Selection
                                Text("Kateqoriya seçin:", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
                                Column {
                                    allCategories.chunked(3).forEach { rowCategories ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            rowCategories.forEach { cat ->
                                                FilterChip(
                                                    selected = selectedCategoryId == cat.id,
                                                    onClick = { selectedCategoryId = cat.id },
                                                    label = { Text(cat.name, fontSize = 10.sp) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val amt = treasuryAmount.toDoubleOrNull() ?: 0.0
                                when(treasuryActionType) {
                                    0 -> viewModel.addToTreasury(amt)
                                    1 -> viewModel.withdrawFromTreasury(amt)
                                    2 -> viewModel.transferTreasuryToIncome(amt)
                                    3 -> selectedCategoryId?.let { viewModel.payFromTreasury(amt, it, treasuryNote) }
                                }
                                showTreasuryDialog = false
                                treasuryAmount = ""
                                treasuryNote = ""
                                selectedCategoryId = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppPink)
                        ) {
                            Text("Təsdiqlə")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showTreasuryDialog = false }) {
                            Text("Ləğv et")
                        }
                    }
                )
            }

            if (showDeleteDialog != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteDialog = null },
                    title = { Text("Təsdiqlə") },
                    text = { Text("Bu əməliyyatı silmək istədiyinizə əminsiniz?") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteDialog?.let { viewModel.deleteExpense(it) }
                                showDeleteDialog = null
                            }
                        ) {
                            Text("Sil", color = AppPink)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteDialog = null }) {
                            Text("Ləğv et")
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    textContentColor = Color.Gray
                )
            }
        }
    }

@Composable
fun BalanceCard(balance: Double, income: Double, expense: Double) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Cari Balans",
                style = MaterialTheme.typography.labelLarge,
                color = Color.Gray
            )
            Text(
                text = "₼ %.2f".format(balance),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                FinancialInfoItem("Gəlir", income, Icons.AutoMirrored.Filled.TrendingUp, Color(0xFF4CAF50))
                VerticalDivider(modifier = Modifier.height(40.dp), color = Color.Gray.copy(alpha = 0.3f))
                FinancialInfoItem("Xərc", expense, Icons.AutoMirrored.Filled.TrendingDown, AppPink)
            }
        }
    }
}

@Composable
fun FinancialInfoItem(label: String, amount: Double, icon: ImageVector, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Text("₼ %.2f".format(amount), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        letterSpacing = 0.5.sp
    )
}

@Composable
fun ChartContainer(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun TreasuryCard(balance: Double, onAction: (Int) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = AppPink.copy(alpha = 0.05f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, AppPink.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Xəzinə", style = MaterialTheme.typography.labelMedium, color = AppPink)
                    Text(
                        "₼ %.2f".format(balance),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { onAction(0) },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(AppPink)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Əlavə et", tint = Color.White)
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionChip("Götür", Icons.AutoMirrored.Filled.TrendingUp) { onAction(1) }
                ActionChip("Gəlirə", Icons.Default.Assessment) { onAction(2) }
                ActionChip("Xərcə", Icons.AutoMirrored.Filled.TrendingDown) { onAction(3) }
            }
        }
    }
}

@Composable
fun ActionChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.5f)),
        modifier = Modifier.height(32.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = AppPink)
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteExpense(
    expense: ExpenseWithCategory,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                false // Important: keep it false so it snaps back after we trigger the delete dialog
            } else false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(AppPink.copy(alpha = 0.8f))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color.White)
            }
        },
        content = {
            ExpenseItem(expense, onClick = onEdit)
        }
    )
}

@Composable
fun ExpenseItem(expense: ExpenseWithCategory, onClick: () -> Unit) {
    val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    val dateString = formatter.format(Date(expense.timestamp))
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (expense.isTreasuryRelated) AppPink.copy(alpha = 0.1f)
                        else Color(expense.categoryColor).copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (expense.isTreasuryRelated) {
                    Icon(
                        if (expense.isIncome) Icons.Default.Assessment else Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = null,
                        tint = AppPink,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text(
                        text = expense.categoryName.take(1),
                        color = Color(expense.categoryColor),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (expense.isTreasuryRelated) {
                        if (expense.isIncome) "Xəzinədən Gəlirə" else "Xəzinədən Xərc"
                    } else expense.categoryName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (expense.note.isNotBlank()) expense.note else dateString,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    maxLines = 1,
                )
            }
            Text(
                text = "${if (expense.isIncome) "+" else "-"}%.2f ₼".format(expense.amount),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = if (expense.isIncome) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun EmptyState() {
    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Text("Hələ ki, heç bir əməliyyat yoxdur.", color = Color.Gray)
    }
}
