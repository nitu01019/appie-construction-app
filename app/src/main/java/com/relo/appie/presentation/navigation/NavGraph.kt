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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.UserType
import com.relo.appie.presentation.ui.auth.AuthViewModel
import com.relo.appie.presentation.ui.auth.ForgotPasswordScreen
import com.relo.appie.presentation.ui.auth.LoginScreen
import com.relo.appie.presentation.ui.auth.ProfileCheckScreen
import com.relo.appie.presentation.ui.auth.RegisterScreen
import com.relo.appie.presentation.ui.auth.RoleSelectionScreen
import com.relo.appie.presentation.ui.attendance.AttendanceScreen
import com.relo.appie.presentation.ui.companion.CompanionHomeScreen
import com.relo.appie.presentation.ui.companion.CompanionProfileScreen
import com.relo.appie.presentation.ui.contractor.ContractorProfileScreen
import com.relo.appie.presentation.ui.dashboard.DashboardScreen
import com.relo.appie.presentation.ui.expense.AddExpenseScreen
import com.relo.appie.presentation.ui.income.AddIncomeScreen
import com.relo.appie.presentation.ui.project.AddProjectScreen
import com.relo.appie.presentation.ui.project.ProjectDetailScreen
import com.relo.appie.presentation.ui.project.ProjectListScreen
import com.relo.appie.presentation.ui.profile.ProfileScreen
import com.relo.appie.presentation.ui.reports.ProjectReportsScreen
import com.relo.appie.presentation.ui.worker.AddWorkerScreen
import com.relo.appie.presentation.ui.worker.WorkerListScreen
import com.relo.appie.presentation.ui.companion.FindWorkScreen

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
    
    // Start destination: RoleSelection if not logged in, Dashboard if logged in
    val startDestination = when (currentUserState) {
        is UiState.Success -> Screen.Dashboard.route
        else -> Screen.RoleSelection.route
    }
    
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Role Selection (First Screen)
        composable(Screen.RoleSelection.route) {
            RoleSelectionScreen(
                onContractorSelected = {
                    navController.navigate(Screen.Login.createRoute("contractor"))
                },
                onCompanionSelected = {
                    navController.navigate(Screen.CompanionLogin.route)
                },
                onFindWorkSelected = {
                    // Navigate directly to FindWork screen (no login required)
                    navController.navigate(Screen.FindWork.route)
                }
            )
        }
        
        // Companion Login (Phone + OTP)
        composable(Screen.CompanionLogin.route) {
            com.relo.appie.presentation.ui.companion.CompanionLoginScreen(
                onNavigateBack = { navController.popBackStack() },
                onLoginSuccess = {
                    navController.navigate(Screen.CompanionHome.route) {
                        popUpTo(Screen.RoleSelection.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Login with role parameter (Contractor only now effectively)
        composable(
            route = Screen.Login.route,
            arguments = listOf(navArgument("role") { type = NavType.StringType })
        ) { backStackEntry ->
            val role = backStackEntry.arguments?.getString("role") ?: "contractor"
            
            LoginScreen(
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.createRoute(role)) {
                        popUpTo(Screen.Login.route) { inclusive = false }
                    }
                },
                onNavigateToDashboard = {
                    // Navigate to profile check - it will determine if profile is complete
                    navController.navigate(Screen.ProfileCheck.createRoute(role)) {
                        popUpTo(Screen.RoleSelection.route) { inclusive = true }
                    }
                },
                onNavigateToForgotPassword = {
                    navController.navigate(Screen.ForgotPassword.route)
                }
            )
        }
        
        // Register with role parameter
        composable(
            route = Screen.Register.route,
            arguments = listOf(navArgument("role") { type = NavType.StringType })
        ) { backStackEntry ->
            val role = backStackEntry.arguments?.getString("role") ?: "contractor"
            
            RegisterScreen(
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.createRoute(role)) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                },
                onNavigateToDashboard = {
                    // Navigate to profile check - it will determine if profile is complete
                    navController.navigate(Screen.ProfileCheck.createRoute(role)) {
                        popUpTo(Screen.RoleSelection.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Profile Check - determines if profile is complete and routes accordingly
        composable(
            route = Screen.ProfileCheck.route,
            arguments = listOf(navArgument("role") { type = NavType.StringType })
        ) { backStackEntry ->
            val role = backStackEntry.arguments?.getString("role") ?: "contractor"
            
            ProfileCheckScreen(
                onNavigateToProfile = {
                    if (role == "companion") {
                        navController.navigate(Screen.CompanionProfile.route) {
                            popUpTo(Screen.ProfileCheck.route) { inclusive = true }
                        }
                    } else {
                        navController.navigate(Screen.ContractorProfile.route) {
                            popUpTo(Screen.ProfileCheck.route) { inclusive = true }
                        }
                    }
                },
                onNavigateToDashboard = {
                    if (role == "companion") {
                        navController.navigate(Screen.CompanionHome.route) {
                            popUpTo(Screen.ProfileCheck.route) { inclusive = true }
                        }
                    } else {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.ProfileCheck.route) { inclusive = true }
                        }
                    }
                }
            )
        }
        
        composable(Screen.ForgotPassword.route) {
            ForgotPasswordScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        // Contractor Profile Setup
        composable(Screen.ContractorProfile.route) {
            ContractorProfileScreen(
                onProfileComplete = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.ContractorProfile.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Companion Profile Setup
        composable(Screen.CompanionProfile.route) {
            CompanionProfileScreen(
                onProfileComplete = {
                    navController.navigate(Screen.CompanionHome.route) {
                        popUpTo(Screen.CompanionProfile.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Companion Home
        composable(Screen.CompanionHome.route) {
            CompanionHomeScreen(
                onLogout = {
                    authViewModel.signOut()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToFindWork = {
                    navController.navigate(Screen.FindWork.route)
                }
            )
        }
        
        // Find Work (Companion)
        composable(Screen.FindWork.route) {
            FindWorkScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        // Contractor Dashboard
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onNavigateToProjects = { navController.navigate(Screen.ProjectList.route) },
                onNavigateToCompanions = { navController.navigate(Screen.CompanionList.route) },
                onNavigateToAttendance = { navController.navigate(Screen.Attendance.route) },
                onNavigateToExpenses = { navController.navigate(Screen.AddExpense.route) },
                onNavigateToIncome = { navController.navigate(Screen.AddIncome.route) },
                onNavigateToReports = { navController.navigate(Screen.FinancialReport.route) },
                onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                onLogout = {
                    authViewModel.signOut()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        
        // Profile Screen
        composable(Screen.Profile.route) {
            ProfileScreen(
                onNavigateBack = { navController.popBackStack() }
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
        
        composable(
            route = Screen.ProjectDetail.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            ProjectDetailScreen(
                projectId = projectId,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAddExpense = { navController.navigate(Screen.AddExpense.route) }
            )
        }
        
        composable(Screen.AddProject.route) {
            AddProjectScreen(
                onNavigateBack = { navController.popBackStack() },
                onProjectCreated = { 
                    navController.popBackStack()
                }
            )
        }
        
        // Companion Management
        composable(Screen.CompanionList.route) {
            WorkerListScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAdd = { navController.navigate(Screen.AddCompanion.route) },
                onNavigateToDetail = { companionId ->
                    navController.navigate(Screen.CompanionDetail.createRoute(companionId))
                }
            )
        }
        
        composable(Screen.AddCompanion.route) {
            AddWorkerScreen(
                onNavigateBack = { navController.popBackStack() },
                onCompanionCreated = { navController.popBackStack() }
            )
        }
        
        // Attendance
        composable(Screen.Attendance.route) {
            AttendanceScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        // Expenses
        composable(Screen.AddExpense.route) {
            AddExpenseScreen(
                projectId = "",
                onNavigateBack = { navController.popBackStack() },
                onExpenseCreated = { navController.popBackStack() }
            )
        }
        
        // Income
        composable(Screen.AddIncome.route) {
            AddIncomeScreen(
                onNavigateBack = { navController.popBackStack() },
                onIncomeCreated = { navController.popBackStack() }
            )
        }
        
        // Reports
        composable(Screen.FinancialReport.route) {
            ProjectReportsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
