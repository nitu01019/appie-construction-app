package com.relo.appie.presentation.navigation

/**
 * Screen routes for Navigation
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
sealed class Screen(val route: String) {
    // Authentication
    object Login : Screen("login")
    object Register : Screen("register")
    object ForgotPassword : Screen("forgot_password")
    
    // Main
    object Dashboard : Screen("dashboard")
    object Home : Screen("home")
    
    // Project
    object ProjectList : Screen("project_list")
    object ProjectDetail : Screen("project_detail/{projectId}") {
        fun createRoute(projectId: String) = "project_detail/$projectId"
    }
    object AddProject : Screen("add_project")
    
    // Worker
    object WorkerList : Screen("worker_list")
    object WorkerDetail : Screen("worker_detail/{workerId}") {
        fun createRoute(workerId: String) = "worker_detail/$workerId"
    }
    object AddWorker : Screen("add_worker")
    object Attendance : Screen("attendance")
    
    // Expense
    object ExpenseList : Screen("expense_list")
    object AddExpense : Screen("add_expense")
    object ExpenseReport : Screen("expense_report")
    
    // Income
    object IncomeList : Screen("income_list")
    object AddIncome : Screen("add_income")
    
    // Reports
    object FinancialReport : Screen("financial_report")
    object Analytics : Screen("analytics")
    
    // Settings
    object Settings : Screen("settings")
    object Profile : Screen("profile")
}
