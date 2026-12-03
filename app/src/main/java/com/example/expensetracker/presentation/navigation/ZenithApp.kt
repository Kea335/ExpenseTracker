package com.example.expensetracker.presentation.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.expensetracker.presentation.categories.CategoriesScreen
import com.example.expensetracker.presentation.editor.EditorScreen
import com.example.expensetracker.presentation.home.HomeScreen
import com.example.expensetracker.presentation.reports.ReportsScreen
import com.example.expensetracker.presentation.security.PinSetupScreen
import com.example.expensetracker.presentation.settings.SettingsScreen
import com.example.expensetracker.presentation.transactions.TransactionsScreen

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.HOME, "Əsas", Icons.Filled.Home),
    TopLevel(Routes.TRANSACTIONS, "Əməliyyatlar", Icons.AutoMirrored.Filled.ReceiptLong),
    TopLevel(Routes.REPORTS, "Hesabatlar", Icons.Filled.Insights),
    TopLevel(Routes.SETTINGS, "Ayarlar", Icons.Filled.Settings)
)

@Composable
fun ZenithApp() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBottomBar = topLevel.any { item -> destination?.hierarchy?.any { it.route == item.route } == true }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                    topLevel.forEach { item ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.route == item.route } == true,
                            onClick = { navController.navigateTopLevel(item.route) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding)
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onAddTransaction = { navController.navigate(Routes.editor()) },
                    onOpenTransaction = { navController.navigate(Routes.editor(id = it)) },
                    onStartTransfer = { type, account -> navController.navigate(Routes.editor(type = type, account = account)) },
                    onSeeAllTransactions = { navController.navigateTopLevel(Routes.TRANSACTIONS) },
                    onManageCategories = { navController.navigate(Routes.CATEGORIES) }
                )
            }
            composable(Routes.TRANSACTIONS) {
                TransactionsScreen(
                    onAddTransaction = { navController.navigate(Routes.editor()) },
                    onOpenTransaction = { navController.navigate(Routes.editor(id = it)) }
                )
            }
            composable(Routes.REPORTS) {
                ReportsScreen()
            }
            composable(Routes.SETTINGS) { entry ->
                val pinResult by entry.savedStateHandle.getStateFlow<String?>(Routes.PIN_RESULT, null).collectAsState()
                SettingsScreen(
                    onManageCategories = { navController.navigate(Routes.CATEGORIES) },
                    onPinFlow = { navController.navigate(Routes.pin(it)) },
                    resultMessage = pinResult,
                    onResultShown = { entry.savedStateHandle[Routes.PIN_RESULT] = null }
                )
            }
            composable(
                route = Routes.PIN,
                arguments = listOf(navArgument("mode") { type = NavType.StringType })
            ) {
                PinSetupScreen(
                    onBack = { navController.popBackStack() },
                    onDone = { message ->
                        navController.previousBackStackEntry?.savedStateHandle?.set(Routes.PIN_RESULT, message)
                        navController.popBackStack()
                    }
                )
            }
            composable(Routes.CATEGORIES) {
                CategoriesScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = Routes.EDITOR,
                arguments = listOf(
                    navArgument("id") {
                        type = NavType.IntType
                        defaultValue = -1
                    },
                    navArgument("type") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("account") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) {
                EditorScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
