package com.example.expensetracker.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.expensetracker.presentation.home.HomeScreen
import com.example.expensetracker.presentation.add_expense.AddExpenseScreen
import com.example.expensetracker.presentation.reports.ReportsScreen
import com.example.expensetracker.ui.theme.ExpenseTrackerTheme

@Composable
fun ExpenseNavGraph(navController: NavHostController) {
    var isDarkTheme by remember { mutableStateOf(true) }

    ExpenseTrackerTheme(darkTheme = isDarkTheme) {
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route
        ) {
            composable(route = Screen.Home.route) {
                HomeScreen(
                    onNavigateToAddExpense = {
                        navController.navigate(Screen.AddExpense.passId())
                    },
                    onEditExpense = { id ->
                        navController.navigate(Screen.AddExpense.passId(id))
                    },
                    onNavigateToReports = {
                        navController.navigate(Screen.Reports.route)
                    },
                    isDarkTheme = isDarkTheme,
                    onThemeToggle = { isDarkTheme = !isDarkTheme }
                )
            }
            composable(
                route = Screen.AddExpense.route,
                arguments = listOf(
                    navArgument("expenseId") {
                        type = NavType.IntType
                        defaultValue = -1
                    }
                )
            ) { backStackEntry ->
                val expenseId = backStackEntry.arguments?.getInt("expenseId") ?: -1
                AddExpenseScreen(
                    expenseId = if (expenseId == -1) null else expenseId,
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }
            composable(route = Screen.Reports.route) {
                ReportsScreen(
                    onNavigateBack = {
                        navController.popBackStack()
                    },
                    onEditExpense = { id ->
                        navController.navigate(Screen.AddExpense.passId(id))
                    }
                )
            }
        }
    }
}
