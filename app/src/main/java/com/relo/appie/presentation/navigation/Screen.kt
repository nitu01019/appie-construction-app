package com.relo.appie.presentation.navigation

/**
 * Screen routes for Navigation
 */
sealed class Screen(val route: String) {
    // Role Selection (First Screen)
    object RoleSelection : Screen("role_selection")
    
    // Authentication
    object Login : Screen("login/{role}") {
        fun createRoute(role: String) = "login/$role"
    }
    object Register : Screen("register/{role}") {
        fun createRoute(role: String) = "register/$role"
    }
    object ForgotPassword : Screen("forgot_password")
    object ProfileCheck : Screen("profile_check/{role}") {
        fun createRoute(role: String) = "profile_check/$role"
    }
    object UserTypeSelection : Screen("user_type_selection")
    
    // Companion Auth
    object CompanionLogin : Screen("companion_login")
    
    // Contractor Profile Setup
    object ContractorProfile : Screen("contractor_profile")
    
    // Main (Contractor)
    object Dashboard : Screen("dashboard")
    object Home : Screen("home")
    
    // Companion
    object CompanionProfile : Screen("companion_profile")
    object CompanionHome : Screen("companion_home")
    object FindWork : Screen("find_work")
    
    // Project
    object ProjectList : Screen("project_list")
    object ProjectDetail : Screen("project_detail/{projectId}") {
        fun createRoute(projectId: String) = "project_detail/$projectId"
    }
    object AddProject : Screen("add_project")
    
    // Companion Management
    object CompanionList : Screen("companion_list")
    object CompanionDetail : Screen("companion_detail/{companionId}") {
        fun createRoute(companionId: String) = "companion_detail/$companionId"
    }
    object AddCompanion : Screen("add_companion")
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
    
    // Contractor Pings
    object WorkRequests : Screen("work_requests")
}

