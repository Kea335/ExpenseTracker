package com.example.expensetracker.presentation.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home_screen")
    object AddExpense : Screen("add_expense_screen?expenseId={expenseId}") {
        fun passId(id: Int? = null): String {
            return "add_expense_screen?expenseId=$id"
        }
    }
    object Reports : Screen("reports_screen")
}
