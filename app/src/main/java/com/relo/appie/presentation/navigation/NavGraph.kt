package com.relo.appie.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.ui.auth.AuthViewModel
import com.relo.appie.presentation.ui.auth.ForgotPasswordScreen
import com.relo.appie.presentation.ui.auth.LoginScreen
import com.relo.appie.presentation.ui.auth.RegisterScreen
// Removed old import - using DashboardScreen instead
import com.relo.appie.presentation.ui.attendance.AttendanceScreen
import com.relo.appie.presentation.ui.dashboard.DashboardScreen
import com.relo.appie.presentation.ui.project.AddProjectScreen
import com.relo.appie.presentation.ui.project.ProjectDetailScreen
import com.relo.appie.presentation.ui.project.ProjectListScreen
import com.relo.appie.presentation.ui.worker.AddWorkerScreen
import com.relo.appie.presentation.ui.worker.WorkerListScreen
import com.relo.appie.presentation.ui.expense.AddExpenseScreen
import com.relo.appie.presentation.ui.income.AddIncomeScreen
import com.relo.appie.presentation.ui.reports.ProjectReportsScreen
import com.relo.appie.presentation.ui.auth.UserTypeSelectionScreen
import com.relo.appie.presentation.ui.companion.CompanionProfileScreen
import com.relo.appie.presentation.ui.companion.CompanionHomeScreen
import com.relo.appie.domain.model.UserType

/**
 * Navigation Graph for the app
 * Handles all screen navigation
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@Composable
fun NavGraph(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val currentUserState by authViewModel.currentUserState.collectAsState()
    
    // Show loading screen while checking auth state
    if (currentUserState is UiState.Loading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }
    
    // Determine start destination based on login state
    val startDestination = when (currentUserState) {
        is UiState.Success -> Screen.Dashboard.route
        else -> Screen.Login.route
    }
    
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Authentication Flow
        composable(Screen.Login.route) {
            LoginScreen(
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route) {
                        popUpTo(Screen.Login.route) { inclusive = false }
                    }
                },
                onNavigateToDashboard = {
                    // Navigate to user type selection first
                    navController.navigate(Screen.UserTypeSelection.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavigateToForgotPassword = {
                    navController.navigate(Screen.ForgotPassword.route)
                }
            )
        }
        
        composable(Screen.Register.route) {
            RegisterScreen(
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                },
                onNavigateToDashboard = {
                    // Navigate to user type selection first
                    navController.navigate(Screen.UserTypeSelection.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                }
            )
        }
        
        composable(Screen.ForgotPassword.route) {
            ForgotPasswordScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
        
        // Main Dashboard
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onNavigateToProjects = {
                    navController.navigate(Screen.ProjectList.route)
                },
                onNavigateToWorkers = {
                    navController.navigate(Screen.WorkerList.route)
                },
                onNavigateToAttendance = {
                    navController.navigate(Screen.Attendance.route)
                },
                onNavigateToExpenses = {
                    navController.navigate(Screen.AddExpense.route)
                },
                onNavigateToIncome = {
                    navController.navigate(Screen.AddIncome.route)
                },
                onNavigateToReports = {
                    navController.navigate(Screen.FinancialReport.route)
                },
                onNavigateToProfile = {
                    navController.navigate(Screen.Profile.route)
                },
                onLogout = {
                    authViewModel.signOut()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        
        composable(Screen.Home.route) {
            DashboardScreen(
                onNavigateToProjects = {
                    navController.navigate(Screen.ProjectList.route)
                },
                onNavigateToWorkers = {
                    navController.navigate(Screen.WorkerList.route)
                },
                onNavigateToAttendance = {
                    navController.navigate(Screen.Attendance.route)
                },
                onNavigateToExpenses = {
                    navController.navigate(Screen.AddExpense.route)
                },
                onNavigateToIncome = {
                    navController.navigate(Screen.AddIncome.route)
                },
                onNavigateToReports = {
                    navController.navigate(Screen.FinancialReport.route)
                },
                onNavigateToProfile = {
                    navController.navigate(Screen.Profile.route)
                },
                onLogout = {
                    authViewModel.signOut()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        
        // Project Management
        composable(Screen.ProjectList.route) {
            ProjectListScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAdd = { navController.navigate(Screen.AddProject.route) },
                onNavigateToDetail = { projectId ->
                    navController.navigate(Screen.ProjectDetail.createRoute(projectId))
                }
            )
        }
        
        composable(Screen.AddProject.route) {
            AddProjectScreen(
                onNavigateBack = { navController.popBackStack() },
                onProjectCreated = { projectId ->
                    navController.popBackStack()
                }
            )
        }
        
        composable(
            route = Screen.ProjectDetail.route,
            arguments = listOf(
                androidx.navigation.navArgument("projectId") { 
                    type = androidx.navigation.NavType.StringType 
                }
            )
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            ProjectDetailScreen(
                projectId = projectId,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAddExpense = { pId ->
                    navController.navigate("add_expense_project/$pId")
                }
            )
        }
        
        // Add Expense for specific project
        composable(
            route = "add_expense_project/{projectId}",
            arguments = listOf(
                androidx.navigation.navArgument("projectId") {
                    type = androidx.navigation.NavType.StringType
                }
            )
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            AddExpenseScreen(
                projectId = projectId,
                onNavigateBack = { navController.popBackStack() },
                onExpenseCreated = {
                    navController.popBackStack()
                }
            )
        }
        
        // Worker Management
        composable(Screen.WorkerList.route) {
            WorkerListScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAdd = { navController.navigate(Screen.AddWorker.route) },
                onNavigateToDetail = { workerId ->
                    // Detail screen not implemented yet - do nothing
                }
            )
        }
        
        composable(Screen.AddWorker.route) {
            AddWorkerScreen(
                onNavigateBack = { navController.popBackStack() },
                onWorkerCreated = {
                    navController.popBackStack()
                }
            )
        }
        
        // Attendance Management
        composable(Screen.Attendance.route) {
            AttendanceScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        // Expense Management
        composable(Screen.AddExpense.route) {
            AddExpenseScreen(
                onNavigateBack = { navController.popBackStack() },
                onExpenseCreated = {
                    navController.popBackStack()
                }
            )
        }
        
        // Income Management
        composable(Screen.AddIncome.route) {
            AddIncomeScreen(
                onNavigateBack = { navController.popBackStack() },
                onIncomeCreated = {
                    navController.popBackStack()
                }
            )
        }
        
        // TODO: Add remaining screens
        // - WorkerDetailScreen
        // - ExpenseListScreen
        // - IncomeListScreen
        
        // Financial Reports
        composable(Screen.FinancialReport.route) {
            ProjectReportsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        // User Type Selection (after login for new users)
        composable(Screen.UserTypeSelection.route) {
            UserTypeSelectionScreen(
                onTypeSelected = { userType ->
                    when (userType) {
                        UserType.CONTRACTOR -> {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(Screen.UserTypeSelection.route) { inclusive = true }
                            }
                        }
                        UserType.COMPANION -> {
                            navController.navigate(Screen.CompanionProfile.route) {
                                popUpTo(Screen.UserTypeSelection.route) { inclusive = true }
                            }
                        }
                    }
                }
            )
        }
        
        // Companion Flow
        composable(Screen.CompanionProfile.route) {
            CompanionProfileScreen(
                onProfileComplete = {
                    navController.navigate(Screen.CompanionHome.route) {
                        popUpTo(Screen.CompanionProfile.route) { inclusive = true }
                    }
                }
            )
        }
        
        composable(Screen.CompanionHome.route) {
            CompanionHomeScreen(
                onLogout = {
                    authViewModel.signOut()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}
