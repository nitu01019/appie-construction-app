package com.relo.appie.presentation.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.ui.auth.AuthViewModel
import com.relo.appie.presentation.ui.auth.ForgotPasswordScreen
import com.relo.appie.presentation.ui.auth.LoginScreen
import com.relo.appie.presentation.ui.auth.ProfileCheckScreen
import com.relo.appie.presentation.ui.auth.RegisterScreen
import com.relo.appie.presentation.ui.auth.RoleSelectionScreen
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
import com.relo.appie.presentation.ui.hirer.HirerDashboardScreen
import com.relo.appie.presentation.ui.hirer.CreatePostingScreen
import com.relo.appie.presentation.ui.hirer.MyPostingsScreen
import com.relo.appie.presentation.ui.hirer.PostingDetailScreen
import com.relo.appie.presentation.ui.hirer.HirerProfileScreen
import com.relo.appie.presentation.ui.hirer.HirerLoginScreen
import com.relo.appie.presentation.ui.hirer.HirerRegisterScreen
import com.relo.appie.presentation.ui.worker.FindWorkerScreen
import com.relo.appie.presentation.ui.worker.FindWorkOptionsScreen
import com.relo.appie.presentation.ui.worker.WorkerDetailScreen
import com.relo.appie.presentation.ui.worker.WorkerProfileSetupScreen
import com.relo.appie.presentation.ui.reminders.RemindersScreen
import com.relo.appie.presentation.ui.splash.SplashScreen



@Composable
fun NavGraph(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val currentUserState by authViewModel.currentUserState.collectAsState()
    
    // Show Lottie loading screen while checking auth state -- REMOVED (Handled in MainActivity now)
    // if (currentUserState is UiState.Loading) { ... }
    
    // Check for Worker Session (for persistent worker login)
    val context = LocalContext.current
    val workerSessionManager = androidx.compose.runtime.remember(context) {
        com.relo.appie.data.session.WorkerSessionManager(context.applicationContext)
    }
    val loginWorkerId = workerSessionManager.getWorkerId()
    
    // Check for Companion Session
    val companionSessionManager = androidx.compose.runtime.remember(context) {
        com.relo.appie.data.session.CompanionSessionManager(context.applicationContext)
    }
    
    // Notification Cache - for manager notification center
    val notificationCache = androidx.compose.runtime.remember(context) {
        com.relo.appie.data.local.preferences.NotificationCachePreferences(context.applicationContext)
    }
    val notificationCount by notificationCache.unreadCount.collectAsState(initial = 0)


    // Start destination logic with "Last Logged In" persistence:
    // We compare timestamps from:
    // 1. Firebase Auth (Contractor/Hirer/Manager)
    // 2. Worker Session (Manager Code Login)
    // 3. Companion Session
    
    val workerLoginTime = workerSessionManager.getLoginTime()
    val companionLoginTime = companionSessionManager.getLoginTime()
    
    // Check Firebase Auth Synchronously
    val firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    val contractorLoginTime = firebaseUser?.metadata?.lastSignInTimestamp ?: 0L
    
    // Determine the most recent session - used after splash
    val maxTime = maxOf(contractorLoginTime, workerLoginTime, companionLoginTime)
    
    // Calculate destination after splash
    val destinationAfterSplash = if (maxTime > 0) {
        when (maxTime) {
            contractorLoginTime -> Screen.Dashboard.route
            companionLoginTime -> Screen.CompanionHome.route
            workerLoginTime -> {
                if (!loginWorkerId.isNullOrEmpty()) Screen.WorkerDashboard.createRoute(loginWorkerId)
                else Screen.Dashboard.route // Fallback
            }
            else -> Screen.RoleSelection.route
        }
    } else {
        Screen.RoleSelection.route
    }
    
    // Auto-navigate validation to ensure we are on the right screen if state updates late
    LaunchedEffect(currentUserState) {
        // If Firebase Auth loads late and is Success, and we are at RoleSelection, go to Dashboard
        if (currentUserState is UiState.Success) {
             val currentRoute = navController.currentBackStackEntry?.destination?.route
             if (currentRoute == Screen.RoleSelection.route) {
                 navController.navigate(Screen.Dashboard.route) {
                     popUpTo(Screen.RoleSelection.route) { inclusive = true }
                 }
             }
        }
    }
    
    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route, // Always start with beautiful splash
        // 🚀 ULTRA-SMOOTH NAVIGATION - Industry-grade 60fps transitions
        // Uses optimized 250ms animations with FastOutSlowInEasing for butter-smooth feel
        enterTransition = { standardEnterTransition() },
        exitTransition = { standardExitTransition() },
        popEnterTransition = { standardPopEnterTransition() },
        popExitTransition = { standardPopExitTransition() }
    ) {
        // Splash Screen - Beautiful animated splash with backlit logo
        composable(Screen.Splash.route) {
            SplashScreen(
                onSplashComplete = {
                    navController.navigate(destinationAfterSplash) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Role Selection
        composable(Screen.RoleSelection.route) {
            RoleSelectionScreen(
                onContractorSelected = {
                    navController.navigateSafe(Screen.Login.createRoute("contractor"))
                },
                onCompanionSelected = {
                    navController.navigateSafe(Screen.CompanionLogin.route)
                },
                onFindWorkSelected = {
                    navController.navigateSafe(Screen.FindWorkOptions.route)
                },
                onHirerSelected = {
                    // Navigate to Hirer Login for proper auth
                    navController.navigateSafe(Screen.HirerLogin.route)
                },
                onDashboardSelected = {
                    // Check if already logged in - go directly to dashboard
                    val savedWorkerId = workerSessionManager.getWorkerId()
                    if (!savedWorkerId.isNullOrEmpty()) {
                        navController.navigate(Screen.WorkerDashboard.createRoute(savedWorkerId)) {
                            popUpTo(Screen.RoleSelection.route) { inclusive = false }
                        }
                    } else {
                        navController.navigateSafe(Screen.WorkerDashboardLogin.route)
                    }
                }
            )
        }
        
        // Companion Login (Phone + OTP)
        composable(Screen.CompanionLogin.route) {
            val permissionContext = LocalContext.current
            
            com.relo.appie.presentation.ui.companion.CompanionLoginScreen(
                onNavigateBack = { navController.popBackSafe() },
                onLoginSuccess = {
                    // Check if permissions already granted (from app startup)
                    val hasPermissions = com.relo.appie.util.PermissionManager.hasCameraPermission(permissionContext) &&
                            com.relo.appie.util.PermissionManager.hasLocationPermission(permissionContext)
                    
                    if (hasPermissions) {
                        // Skip permission screen - go directly to home
                        navController.navigate(Screen.CompanionHome.route) {
                            popUpTo(Screen.RoleSelection.route) { inclusive = true }
                        }
                    } else {
                        // Show permission screen only if permissions missing
                        navController.navigate(Screen.CompanionPermission.route) {
                            popUpTo(Screen.RoleSelection.route) { inclusive = true }
                        }
                    }
                }
            )
        }
        
        // Companion Permission Screen (after OTP login, before dashboard)
        composable(Screen.CompanionPermission.route) {
            com.relo.appie.presentation.ui.companion.CompanionPermissionScreen(
                onAllPermissionsGranted = {
                    navController.navigate(Screen.CompanionHome.route) {
                        popUpTo(Screen.CompanionPermission.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Find Work Options (Choose: Browse Jobs or Create Profile)
        composable(Screen.FindWorkOptions.route) {
            FindWorkOptionsScreen(
                onBrowseJobs = {
                    // Go to Find Work screen (browse daily jobs)
                    navController.navigateSafe(Screen.FindWork.route)
                },
                onCreateProfile = { 
                    // Go to Worker Profile Setup with phone OTP first
                    // For now, navigate directly to profile setup with placeholder
                    navController.navigateSafe(Screen.WorkerProfileSetup.createRoute("placeholder"))
                },
                onBack = { navController.popBackSafe() }
            )
        }
        
        // Hirer Login
        composable(Screen.HirerLogin.route) {
            HirerLoginScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToRegister = { 
                    navController.navigateSafe(Screen.HirerRegister.route) 
                },
                onLoginSuccess = { _ ->
                    navController.navigate(Screen.HirerDashboard.route) {
                        popUpTo(Screen.RoleSelection.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Hirer Register (Shop Owner)
        composable(Screen.HirerRegister.route) {
            HirerRegisterScreen(
                onNavigateBack = { navController.popBackSafe() },
                onRegisterSuccess = {
                    navController.navigate(Screen.HirerDashboard.route) {
                        popUpTo(Screen.RoleSelection.route) { inclusive = true }
                    }
                }
            )
        }
        
        // Hirer Portal Routes
        composable(Screen.HirerDashboard.route) {
            HirerDashboardScreen(
                onNavigateToCreate = { navController.navigateSafe(Screen.CreatePosting.route) },
                onNavigateToMyPostings = { navController.navigateSafe(Screen.MyPostings.route) },
                onNavigateToPostingDetail = { id -> navController.navigateSafe(Screen.PostingDetail.createRoute(id)) },
                onNavigateToProfile = { navController.navigateSafe(Screen.HirerProfile.route) },
                onNavigateToFindWorker = { navController.navigateSafe(Screen.FindWorker.route) }
            )
        }
        
        composable(Screen.CreatePosting.route) {
            CreatePostingScreen(
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        composable(Screen.MyPostings.route) {
            MyPostingsScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToDetail = { id -> navController.navigateSafe(Screen.PostingDetail.createRoute(id)) }
            )
        }
        
        composable(
            route = Screen.PostingDetail.route,
            arguments = listOf(navArgument("postingId") { type = NavType.StringType })
        ) { backStackEntry ->
            val postingId = backStackEntry.arguments?.getString("postingId") ?: return@composable
            PostingDetailScreen(
                postingId = postingId,
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        composable(Screen.HirerProfile.route) {
            HirerProfileScreen(
                onNavigateBack = { navController.popBackSafe() },
                onLogout = { 
                    // INDUSTRY-LEVEL LOGOUT: Clear ALL sessions
                    authViewModel.signOut()
                    companionSessionManager.clearSession()
                    workerSessionManager.logout()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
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
                onNavigateBack = { navController.popBackSafe() }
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
        
        // ═══════════════════════════════════════════════════════════════════
        // 📱 COMPANION SCREENS - Ultra-smooth navigation
        // ═══════════════════════════════════════════════════════════════════
        
        // Companion Home - Instant tab-style transition
        composable(
            route = Screen.CompanionHome.route,
            enterTransition = { TabTransitions.enter },
            exitTransition = { TabTransitions.exit },
            popEnterTransition = { TabTransitions.popEnter },
            popExitTransition = { TabTransitions.popExit }
        ) {
            val viewModel: com.relo.appie.presentation.ui.companion.CompanionViewModel = hiltViewModel()
            
            CompanionHomeScreen(
                viewModel = viewModel,
                onLogout = {
                    // INDUSTRY-LEVEL LOGOUT: Clear ALL sessions
                    authViewModel.signOut()
                    companionSessionManager.clearSession()
                    workerSessionManager.logout()
                    // Clear location consent on logout
                    com.relo.appie.presentation.ui.compliance.clearLocationConsent(navController.context)
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToFindWork = {
                    navController.navigateSafe(Screen.FindWork.route)
                },
                onNavigateToProfile = {
                    navController.navigateSafe(Screen.CompanionAppProfile.route)
                },
                onNavigateToChat = {
                    navController.navigateSafe(Screen.CompanionChatList.route)
                },
                onNavigateToPrivacyPolicy = {
                    navController.navigateSafe(Screen.PrivacyPolicy.route)
                }
            )
        }
        
        // Companion Profile View (Read Only) - Drawer-style from left
        composable(
            route = Screen.CompanionAppProfile.route,
            enterTransition = { ProfileTransitions.enter },
            exitTransition = { ProfileTransitions.exit },
            popEnterTransition = { ProfileTransitions.popEnter },
            popExitTransition = { ProfileTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.companion.CompanionProfileViewScreen(
                onNavigateBack = { navController.popBackSafe() },
                onLogout = {
                    // INDUSTRY-LEVEL LOGOUT: Clear ALL sessions
                    authViewModel.signOut()
                    companionSessionManager.clearSession()
                    workerSessionManager.logout()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        
        // Find Work (Companion) - Detail transitions
        composable(
            route = Screen.FindWork.route,
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) {
            FindWorkScreen(
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // 🏢 MANAGER / CONTRACTOR SCREENS - Professional smooth navigation
        // ═══════════════════════════════════════════════════════════════════
        
        // Contractor Dashboard - Instant tab-style (main screen)
        composable(
            route = Screen.Dashboard.route,
            enterTransition = { TabTransitions.enter },
            exitTransition = { TabTransitions.exit },
            popEnterTransition = { TabTransitions.popEnter },
            popExitTransition = { TabTransitions.popExit }
        ) {
            DashboardScreen(
                onNavigateToProjects = { navController.navigateSafe(Screen.ProjectList.route) },
                onNavigateToCompanions = { navController.navigateSafe(Screen.CompanionList.route) },
                onNavigateToAttendance = { navController.navigateSafe(Screen.Attendance.route) },
                onNavigateToExpenses = { projectId -> navController.navigateSafe(Screen.AddExpense.createRoute(projectId)) },
                onNavigateToIncome = { projectId -> navController.navigateSafe(Screen.VoiceProjectIncome.createRoute(projectId)) },
                onNavigateToReports = { navController.navigateSafe(Screen.FinancialReport.route) },
                onNavigateToChat = { navController.navigateSafe(Screen.GlobalChat.route) },
                onNavigateToReminders = { navController.navigateSafe(Screen.Reminders.route) },
                onNavigateToCompanionMap = { navController.navigateSafe(Screen.CompanionMap.route) },
                onNavigateToWorkerSummary = { navController.navigateSafe(Screen.AllWorkerSummary.route) },
                onNavigateToNotifications = { navController.navigateSafe(Screen.NotificationCenter.route) },
                onNavigateToProfile = { navController.navigateSafe(Screen.Profile.route) },
                notificationCount = notificationCount,
                notificationCache = notificationCache,
                onLogout = {
                    // INDUSTRY-LEVEL LOGOUT: Clear ALL sessions to prevent cross-login issues
                    authViewModel.signOut()
                    companionSessionManager.clearSession()
                    workerSessionManager.logout()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        
        // Profile Screen - Drawer-style from left
        composable(
            route = Screen.Profile.route,
            enterTransition = { ProfileTransitions.enter },
            exitTransition = { ProfileTransitions.exit },
            popEnterTransition = { ProfileTransitions.popEnter },
            popExitTransition = { ProfileTransitions.popExit }
        ) {
            ProfileScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToAccountDeletion = {
                    navController.navigateSafe(Screen.AccountDeletion.route)
                }
            )
        }
        
        // Voice Reminders Screen - Detail transitions
        composable(
            route = Screen.Reminders.route,
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) {
            RemindersScreen(
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // Notification Center - Modal style
        composable(
            route = Screen.NotificationCenter.route,
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.notifications.NotificationCenterScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToGlobalChat = { 
                    navController.popBackSafe()
                    navController.navigateSafe(Screen.GlobalChat.route) 
                },
                onNavigateToProjectChat = { projectId, projectName ->
                    navController.popBackSafe()
                    // Navigate to project chat - need to find companion info
                    navController.navigateSafe(
                        Screen.ProjectChat.createRoute(projectId, projectName, "", "")
                    )
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // 📋 PROJECT MANAGEMENT - Smooth detail transitions
        // ═══════════════════════════════════════════════════════════════════
        
        // Project List
        composable(
            route = Screen.ProjectList.route,
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) {
            ProjectListScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToAdd = { navController.navigateSafe(Screen.AddProject.route) },
                onNavigateToDetail = { projectId ->
                    navController.navigateSafe(Screen.ProjectDetail.createRoute(projectId))
                },
                onNavigateToVoiceProject = { navController.navigateSafe(Screen.VoiceProject.route) }
            )
        }
        
        // Project Detail
        composable(
            route = Screen.ProjectDetail.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            ProjectDetailScreen(
                projectId = projectId,
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToAddExpense = { navController.navigateSafe(Screen.AddExpense.createRoute(projectId)) },
                onNavigateToVoiceExpense = { navController.navigateSafe(Screen.VoiceExpense.createRoute(projectId)) },
                onNavigateToAddIncome = { navController.navigateSafe(Screen.VoiceProjectIncome.createRoute(projectId)) },
                onNavigateToProjectChat = { projId, projName, compId, compName ->
                    navController.navigateSafe(Screen.ProjectChat.createRoute(projId, projName, compId, compName))
                },
                onNavigateToWorkerCountSummary = { projId, projName ->
                    navController.navigateSafe(Screen.WorkerCountSummary.createRoute(projId, projName))
                }
            )
        }
        
        // Voice Project Income - Cash received from client for specific project
        composable(
            route = Screen.VoiceProjectIncome.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            com.relo.appie.presentation.ui.income.VoiceProjectIncomeScreen(
                projectId = projectId,
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // Add Project - Modal style
        composable(
            route = Screen.AddProject.route,
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) {
            AddProjectScreen(
                onNavigateBack = { navController.popBackSafe() },
                onProjectCreated = { 
                    navController.popBackSafe()
                }
            )
        }
        
        // Voice-Assisted Project Creation (Enhanced - Single-line + Step-by-step)
        composable(
            route = Screen.VoiceProject.route,
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.voice.EnhancedVoiceProjectScreen(
                onNavigateBack = { navController.popBackSafe() },
                onProjectCreated = { 
                    navController.popBackSafe()
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // 👷 COMPANION MANAGEMENT - Smooth detail transitions
        // ═══════════════════════════════════════════════════════════════════
        
        // Companion List
        composable(
            route = Screen.CompanionList.route,
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) {
            WorkerListScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToAdd = { navController.navigateSafe(Screen.AddCompanion.route) },
                onNavigateToDetail = { companionId ->
                    navController.navigateSafe(Screen.CompanionDetail.createRoute(companionId))
                }
            )
        }
        
        // Companion Detail
        composable(
            route = Screen.CompanionDetail.route,
            arguments = listOf(navArgument("companionId") { type = NavType.StringType }),
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) { backStackEntry ->
            val companionId = backStackEntry.arguments?.getString("companionId") ?: ""
            com.relo.appie.presentation.ui.worker.CompanionDetailScreen(
                companionId = companionId,
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // Add Companion - Modal style
        composable(
            route = Screen.AddCompanion.route,
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) {
            AddWorkerScreen(
                onNavigateBack = { navController.popBackSafe() },
                onCompanionCreated = { navController.popBackSafe() }
            )
        }
        
        // Online Attendance Dashboard (replaces manual AttendanceScreen)
        composable(
            route = Screen.Attendance.route,
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.attendance.OnlineAttendanceDashboard(
                onNavigateBack = { navController.popBackSafe() },
                onCompanionClick = { companionId ->
                    navController.navigateSafe(Screen.CompanionDetail.createRoute(companionId))
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // 💰 EXPENSES & INCOME - Modal style for forms
        // ═══════════════════════════════════════════════════════════════════
        
        // Add Expense
        composable(
            route = Screen.AddExpense.route,
            arguments = listOf(navArgument("projectId") { 
                type = NavType.StringType 
                defaultValue = ""
                nullable = true
            }),
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            
            AddExpenseScreen(
                projectId = projectId,
                onNavigateBack = { navController.popBackSafe() },
                onExpenseCreated = { navController.popBackSafe() }
            )
        }
        
        // Add Income
        composable(
            route = Screen.AddIncome.route,
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) {
            AddIncomeScreen(
                onNavigateBack = { navController.popBackSafe() },
                onIncomeCreated = { navController.popBackSafe() }
            )
        }
        
        // Voice-Assisted Expense Recording (Enhanced Voice Input)
        composable(
            route = Screen.VoiceExpense.route,
            arguments = listOf(navArgument("projectId") { 
                type = NavType.StringType
                defaultValue = ""
            }),
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            com.relo.appie.presentation.ui.expense.VoiceExpenseScreen(
                projectId = projectId,
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // Voice-Assisted Income Recording
        composable(
            route = Screen.VoiceIncome.route,
            arguments = listOf(navArgument("projectId") { 
                type = NavType.StringType
                defaultValue = ""
            }),
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            com.relo.appie.presentation.ui.voice.VoiceIncomeScreen(
                projectId = projectId,
                onNavigateBack = { navController.popBackSafe() },
                onIncomeCreated = { navController.popBackSafe() }
            )
        }
        
        // Reports - Detail transitions
        composable(
            route = Screen.FinancialReport.route,
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) {
            ProjectReportsScreen(
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // 💬 CHAT / MESSAGING - WhatsApp-style smooth transitions
        // ═══════════════════════════════════════════════════════════════════
        
        composable(
            route = Screen.Chat.route,
            enterTransition = { ChatTransitions.enter },
            exitTransition = { ChatTransitions.exit },
            popEnterTransition = { ChatTransitions.popEnter },
            popExitTransition = { ChatTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.chat.ChatListScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToChat = { chatId, name ->
                    navController.navigateSafe(Screen.ChatDetail.createRoute(chatId, name, "contractor"))
                }
            )
        }
        
        composable(
            route = Screen.ChatDetail.route,
            arguments = listOf(
                navArgument("chatId") { type = NavType.StringType },
                navArgument("companionName") { type = NavType.StringType },
                navArgument("userRole") { type = NavType.StringType }
            ),
            enterTransition = { ChatTransitions.enter },
            exitTransition = { ChatTransitions.exit },
            popEnterTransition = { ChatTransitions.popEnter },
            popExitTransition = { ChatTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.chat.ChatScreen(
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // Global Chat (Broadcast to all companions) - Smooth chat transitions
        composable(
            route = Screen.GlobalChat.route,
            enterTransition = { ChatTransitions.enter },
            exitTransition = { ChatTransitions.exit },
            popEnterTransition = { ChatTransitions.popEnter },
            popExitTransition = { ChatTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.chat.GlobalChatScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToChatTheme = {
                    navController.navigateSafe(Screen.ChatTheme.createRoute(null))
                }
            )
        }
        
        // Project-Specific Chat - Smooth chat transitions
        composable(
            route = Screen.ProjectChat.route,
            arguments = listOf(
                navArgument("projectId") { type = NavType.StringType },
                navArgument("projectName") { type = NavType.StringType },
                navArgument("companionId") { type = NavType.StringType },
                navArgument("companionName") { type = NavType.StringType }
            ),
            enterTransition = { ChatTransitions.enter },
            exitTransition = { ChatTransitions.exit },
            popEnterTransition = { ChatTransitions.popEnter },
            popExitTransition = { ChatTransitions.popExit }
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            val projectName = backStackEntry.arguments?.getString("projectName") ?: ""
            val companionId = backStackEntry.arguments?.getString("companionId") ?: ""
            val companionName = backStackEntry.arguments?.getString("companionName") ?: ""
            
            com.relo.appie.presentation.ui.project.ProjectChatScreen(
                projectId = projectId,
                projectName = projectName,
                companionId = companionId,
                companionName = companionName,
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToChatTheme = { chatId ->
                    navController.navigateSafe(Screen.ChatTheme.createRoute(chatId))
                }
            )
        }
        
        // Chat Theme Selection Screen - Modal style transition
        composable(
            route = Screen.ChatTheme.route,
            arguments = listOf(
                navArgument("chatId") { 
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            ),
            enterTransition = { ModalTransitions.enter },
            exitTransition = { ModalTransitions.exit },
            popEnterTransition = { ModalTransitions.popEnter },
            popExitTransition = { ModalTransitions.popExit }
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString("chatId")
            
            com.relo.appie.presentation.ui.chat.ChatThemeScreen(
                chatId = chatId,
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // 📱 COMPANION CHAT SCREENS - Ultra-smooth WhatsApp-style
        // ═══════════════════════════════════════════════════════════════════
        
        // Companion Chat List (WhatsApp-style)
        composable(
            route = Screen.CompanionChatList.route,
            enterTransition = { ChatTransitions.enter },
            exitTransition = { ChatTransitions.exit },
            popEnterTransition = { ChatTransitions.popEnter },
            popExitTransition = { ChatTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.companion.CompanionChatListScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToGlobalChat = {
                    navController.navigateSafe(Screen.CompanionGlobalChat.route)
                },
                onNavigateToProjectChat = { projectId, projectName ->
                    navController.navigateSafe(
                        Screen.CompanionProjectChat.createRoute(projectId, projectName)
                    )
                }
            )
        }
        
        // Companion Project Chat - Smooth transitions
        composable(
            route = Screen.CompanionProjectChat.route,
            arguments = listOf(
                navArgument("projectId") { type = NavType.StringType },
                navArgument("projectName") { type = NavType.StringType }
            ),
            enterTransition = { ChatTransitions.enter },
            exitTransition = { ChatTransitions.exit },
            popEnterTransition = { ChatTransitions.popEnter },
            popExitTransition = { ChatTransitions.popExit }
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            val projectName = backStackEntry.arguments?.getString("projectName") ?: ""
            
            com.relo.appie.presentation.ui.companion.CompanionProjectChatScreen(
                projectId = projectId,
                projectName = projectName,
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToChatTheme = { chatId ->
                    navController.navigateSafe(Screen.ChatTheme.createRoute(chatId))
                },
                onForwardMessages = { messages ->
                    // Store messages in savedStateHandle for forward screen
                    navController.currentBackStackEntry?.savedStateHandle?.set("forward_messages", messages)
                    navController.navigateSafe(Screen.ForwardMessages.createRoute("project", projectId))
                }
            )
        }
        
        // Companion Global Chat with forwarding support - Smooth transitions
        composable(
            route = Screen.CompanionGlobalChat.route,
            enterTransition = { ChatTransitions.enter },
            exitTransition = { ChatTransitions.exit },
            popEnterTransition = { ChatTransitions.popEnter },
            popExitTransition = { ChatTransitions.popExit }
        ) {
            val managerId = companionSessionManager.getContractorId() ?: ""
            
            com.relo.appie.presentation.ui.companion.CompanionGlobalChatScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToChatTheme = {
                    navController.navigateSafe(Screen.ChatTheme.createRoute(null))
                },
                onForwardMessages = { messages ->
                    // Store messages in savedStateHandle for forward screen
                    navController.currentBackStackEntry?.savedStateHandle?.set("forward_messages", messages)
                    navController.navigateSafe(Screen.ForwardMessages.createRoute("global", managerId))
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // MESSAGE FORWARDING & STARRED MESSAGES
        // ═══════════════════════════════════════════════════════════════════
        
        // Forward Messages Screen - Select target chats
        composable(
            route = Screen.ForwardMessages.route,
            arguments = listOf(
                navArgument("sourceType") { type = NavType.StringType },
                navArgument("sourceId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val sourceType = backStackEntry.arguments?.getString("sourceType") ?: "global"
            val sourceId = backStackEntry.arguments?.getString("sourceId") ?: ""
            
            // Get messages from previous screen's savedStateHandle
            val messagesToForward = navController.previousBackStackEntry
                ?.savedStateHandle
                ?.get<List<com.relo.appie.domain.model.Message>>("forward_messages")
                ?: emptyList()
            
            // Get companion data for sender info
            val companionId = companionSessionManager.getWorkerId() ?: ""
            val companionName = companionSessionManager.getWorkerName() ?: "Companion"
            val managerId = companionSessionManager.getContractorId() ?: ""
            
            // Build chat folders list from uiState
            val chatListViewModel: com.relo.appie.presentation.ui.companion.CompanionChatListViewModel = hiltViewModel()
            val uiState by chatListViewModel.uiState.collectAsState()
            
            // Create ChatFolder list from UI state
            val chatFolders = remember(uiState) {
                val folders = mutableListOf<com.relo.appie.domain.model.ChatFolder>()
                // Add Global Chat
                folders.add(com.relo.appie.domain.model.ChatFolder(
                    id = managerId,
                    name = "Global Chat",
                    type = com.relo.appie.domain.model.ChatFolderType.GLOBAL,
                    unreadCount = uiState.globalChatUnreadCount,
                    lastMessage = uiState.globalChatLastMessage ?: ""
                ))
                // Add Project Chats
                uiState.projectChats.forEach { project ->
                    folders.add(com.relo.appie.domain.model.ChatFolder(
                        id = project.projectId,
                        name = project.projectName,
                        type = com.relo.appie.domain.model.ChatFolderType.PROJECT,
                        unreadCount = project.unreadCount,
                        lastMessage = project.lastMessage ?: ""
                    ))
                }
                folders.toList()
            }
            
            com.relo.appie.presentation.ui.chat.ForwardTargetSelectionScreen(
                messagesToForward = messagesToForward,
                availableChats = chatFolders,
                currentChatId = sourceId,
                managerId = managerId,
                senderId = companionId,
                senderName = companionName,
                senderRole = com.relo.appie.domain.model.SenderRole.COMPANION,
                onForwardComplete = { successCount, failCount ->
                    // Navigate back to chat after forwarding
                    navController.popBackSafe()
                },
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // Starred Messages Screen
        composable(Screen.StarredMessages.route) {
            val companionId = companionSessionManager.getWorkerId() ?: ""
            
            com.relo.appie.presentation.ui.chat.StarredMessagesScreen(
                userId = companionId,
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToMessage = { chatType, chatId, messageId ->
                    // Navigate to the appropriate chat
                    when (chatType) {
                        com.relo.appie.domain.model.ChatFolderType.GLOBAL -> {
                            navController.navigateSafe(Screen.CompanionGlobalChat.route)
                        }
                        com.relo.appie.domain.model.ChatFolderType.PROJECT -> {
                            // Need project name - can get from chat folders or just use ID
                            navController.navigateSafe(
                                Screen.CompanionProjectChat.createRoute(chatId, "Project")
                            )
                        }
                    }
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // MANAGER DASHBOARD - Worker Count Summary
        // ═══════════════════════════════════════════════════════════════════
        
        // Worker Count Summary Screen - Manager view of daily/monthly worker counts
        composable(
            route = Screen.WorkerCountSummary.route,
            arguments = listOf(
                navArgument("projectId") { type = NavType.StringType },
                navArgument("projectName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            val projectName = try {
                java.net.URLDecoder.decode(
                    backStackEntry.arguments?.getString("projectName") ?: "Project",
                    "UTF-8"
                )
            } catch (e: Exception) {
                backStackEntry.arguments?.getString("projectName") ?: "Project"
            }
            
            com.relo.appie.presentation.ui.manager.WorkerCountSummaryScreen(
                projectId = projectId,
                projectName = projectName,
                onNavigateBack = { navController.popBackSafe() }
            )
        }
        
        // All Projects Worker Summary - Dashboard level view
        composable(Screen.AllWorkerSummary.route) {
            com.relo.appie.presentation.ui.manager.AllWorkerSummaryScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToProject = { projectId, projectName ->
                    navController.navigateSafe(Screen.WorkerCountSummary.createRoute(projectId, projectName))
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // WORKER NETWORK ROUTES
        // ═══════════════════════════════════════════════════════════════════
        
        // Find Worker (For Hirer)
        composable(Screen.FindWorker.route) {
            FindWorkerScreen(
                onNavigateBack = { navController.popBackSafe() },
                onWorkerClick = { worker ->
                    navController.navigateSafe(Screen.WorkerDetail.createRoute(worker.workerId))
                }
            )
        }
        
        // Worker Detail
        composable(
            route = Screen.WorkerDetail.route,
            arguments = listOf(navArgument("workerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val workerId = backStackEntry.arguments?.getString("workerId") ?: return@composable
            // Use ViewModel to load worker and show detail
            val viewModel: com.relo.appie.presentation.ui.worker.WorkerNetworkViewModel = hiltViewModel()
            val profileState by viewModel.profileState.collectAsState()
            
            LaunchedEffect(workerId) {
                viewModel.loadProfile(workerId)
            }
            
            when (val state = profileState) {
                is UiState.Success -> {
                    WorkerDetailScreen(
                        worker = state.data,
                        onNavigateBack = { navController.popBackSafe() },
                        onRequestWork = { worker ->
                            // TODO: Show work request dialog
                            android.widget.Toast.makeText(
                                navController.context,
                                "Work request sent to ${worker.name}",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                else -> {}
            }
        }
        
        // Worker Profile Setup
        composable(
            route = Screen.WorkerProfileSetup.route,
            arguments = listOf(navArgument("phone") { type = NavType.StringType })
        ) { backStackEntry ->
            val phone = backStackEntry.arguments?.getString("phone") ?: ""
            WorkerProfileSetupScreen(
                phone = phone,
                onProfileCreated = { profile ->
                    // Profile created! Navigate to Language Selection first
                    val workerId = profile.workerId.ifEmpty { profile.phone }
                    navController.navigate(Screen.WorkerLanguageSelection.createRoute(workerId)) {
                        popUpTo(Screen.RoleSelection.route) { inclusive = false }
                    }
                },
                onBack = { navController.popBackSafe() }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════
        // WORKER DASHBOARD ROUTES
        // ═══════════════════════════════════════════════════════════════════
        
        // Worker Dashboard Login (Code-based)
        composable(Screen.WorkerDashboardLogin.route) {
            val workerAuthViewModel: com.relo.appie.presentation.ui.worker.WorkerAuthViewModel = hiltViewModel()
            
            // Auto-login check: if already logged in, go directly to dashboard
            LaunchedEffect(Unit) {
                if (workerAuthViewModel.isLoggedIn()) {
                    val savedId = workerAuthViewModel.getSavedWorkerId()
                    if (!savedId.isNullOrEmpty()) {
                        navController.navigate(Screen.WorkerDashboard.createRoute(savedId)) {
                            popUpTo(Screen.WorkerDashboardLogin.route) { inclusive = true }
                        }
                    }
                }
            }
            
            com.relo.appie.presentation.ui.worker.WorkerLoginScreen(
                onLoginSuccess = { workerId ->
                    // Check if language already selected
                    val languagePrefs = com.relo.appie.data.local.preferences.LanguagePreferences(
                        navController.context.applicationContext
                    )
                    if (languagePrefs.isLanguageSelected()) {
                        // Go directly to dashboard
                        navController.navigate(Screen.WorkerDashboard.createRoute(workerId)) {
                            popUpTo(Screen.RoleSelection.route) { inclusive = false }
                        }
                    } else {
                        // Show language selection first
                        navController.navigate(Screen.WorkerLanguageSelection.createRoute(workerId)) {
                            popUpTo(Screen.RoleSelection.route) { inclusive = false }
                        }
                    }
                },
                onBack = { navController.popBackSafe() },
                onCreateProfile = {
                    // Navigate to Find Work flow to create profile
                    navController.navigate(Screen.FindWorkOptions.route)
                }
            )
        }
        
        // Worker Language Selection Screen
        composable(
            route = Screen.WorkerLanguageSelection.route,
            arguments = listOf(
                navArgument("workerId") { type = NavType.StringType },
                navArgument("fromDashboard") { 
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val workerId = backStackEntry.arguments?.getString("workerId") ?: return@composable
            val isFromDashboard = backStackEntry.arguments?.getBoolean("fromDashboard") ?: false
            
            com.relo.appie.presentation.ui.worker.LanguageSelectionScreen(
                onLanguageSelected = { language ->
                    // Save selected language
                    val languagePrefs = com.relo.appie.data.local.preferences.LanguagePreferences(
                        navController.context.applicationContext
                    )
                    languagePrefs.setLanguage(language.code)
                    
                    if (isFromDashboard) {
                        // Coming from dashboard - just go back to dashboard with new language
                        // Signal dashboard to refresh
                        navController.previousBackStackEntry?.savedStateHandle?.set("language_changed", true)
                        navController.popBackSafe()
                    } else {
                        // First time - go through full onboarding
                        navController.navigate(Screen.WorkerOnboarding.createRoute(workerId)) {
                            popUpTo(Screen.RoleSelection.route) { inclusive = false }
                        }
                    }
                },
                onBack = { navController.popBackSafe() }
            )
        }
        
        // Worker Onboarding Screen (shows earning potential)
        composable(
            route = Screen.WorkerOnboarding.route,
            arguments = listOf(navArgument("workerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val workerId = backStackEntry.arguments?.getString("workerId") ?: return@composable
            
            com.relo.appie.presentation.ui.worker.WorkerOnboardingScreen(
                onGetStarted = {
                    // Navigate to location confirm
                    navController.navigate(Screen.WorkerLocationConfirm.createRoute(workerId))
                },
                onBack = {
                    // Explicit navigation back to language selection (popBackStack may not work with popUpTo)
                    navController.navigate(Screen.WorkerLanguageSelection.createRoute(workerId)) {
                        popUpTo(Screen.WorkerOnboarding.createRoute(workerId)) { inclusive = true }
                    }
                }
            )
        }
        
        // Worker Location Confirmation Screen
        composable(
            route = Screen.WorkerLocationConfirm.route,
            arguments = listOf(navArgument("workerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val workerId = backStackEntry.arguments?.getString("workerId") ?: return@composable
            
            com.relo.appie.presentation.ui.worker.onboarding.LocationConfirmScreen(
                workerId = workerId,
                onConfirm = { _ ->
                    // Navigate to selfie capture
                    navController.navigate(Screen.WorkerSelfieCapture.createRoute(workerId))
                },
                onBack = {
                    navController.popBackSafe()
                },
                onChangeCity = {
                    // TODO: Open city picker
                }
            )
        }
        
        // Worker Selfie Capture Screen
        composable(
            route = Screen.WorkerSelfieCapture.route,
            arguments = listOf(navArgument("workerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val workerId = backStackEntry.arguments?.getString("workerId") ?: return@composable
            
            com.relo.appie.presentation.ui.worker.onboarding.SelfieCaptureScreen(
                onPhotoTaken = { _ ->
                    // TODO: Save photo to Firebase
                    // Navigate to dashboard
                    navController.navigate(Screen.WorkerDashboard.createRoute(workerId)) {
                        popUpTo(Screen.RoleSelection.route) { inclusive = false }
                    }
                },
                onBack = {
                    navController.popBackSafe()
                }
            )
        }
        
        // Worker Dashboard Main Screen
        composable(
            route = Screen.WorkerDashboard.route,
            arguments = listOf(navArgument("workerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val workerId = backStackEntry.arguments?.getString("workerId") ?: return@composable
            val workerAuthViewModel: com.relo.appie.presentation.ui.worker.WorkerAuthViewModel = hiltViewModel()
            
            com.relo.appie.presentation.ui.worker.WorkerDashboardScreen(
                workerId = workerId,
                onNavigateToProfile = {
                    // TODO: Navigate to worker profile edit screen
                },
                onChangeLanguage = {
                    // Navigate to language selection screen with fromDashboard flag
                    navController.navigate(Screen.WorkerLanguageSelection.createRoute(workerId, fromDashboard = true))
                },
                onLogout = {
                    // Clear worker session first
                    // INDUSTRY-LEVEL LOGOUT: Clear ALL sessions
                    workerAuthViewModel.logout()
                    companionSessionManager.clearSession()
                    // Also clear language preference on logout
                    val languagePrefs = com.relo.appie.data.local.preferences.LanguagePreferences(
                        navController.context.applicationContext
                    )
                    languagePrefs.clearLanguage()
                    authViewModel.signOut()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════════
        // COMPANION LOCATION TRACKING
        // ═══════════════════════════════════════════════════════════════════════
        
        // Companion Map Screen - Live location tracking on Google Maps
        composable(route = Screen.CompanionMap.route) {
            com.relo.appie.presentation.ui.location.CompanionMapScreen(
                onNavigateBack = {
                    navController.popBackSafe()
                },
                onTrackWorkerLocation = { workerId, workerName ->
                    // Navigate to On-Demand tracking screen (3 min session, auto-close)
                    navController.navigateSafe(
                        Screen.OnDemandWorkerTracking.createRoute(workerId, workerName)
                    )
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════════
        // ON-DEMAND WORKER TRACKING (3-minute session, auto-close)
        // ═══════════════════════════════════════════════════════════════════════
        
        /**
         * On-Demand Worker Tracking Screen
         * - Tracks specific worker for max 3 minutes
         * - Fetches fresh GPS every 30 seconds
         * - AUTO-CLOSES when timeout reached
         * - NO unlimited tracking!
         */
        composable(
            route = Screen.OnDemandWorkerTracking.route,
            arguments = listOf(
                navArgument("workerId") { type = NavType.StringType },
                navArgument("workerName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val workerId = backStackEntry.arguments?.getString("workerId") ?: ""
            val workerName = java.net.URLDecoder.decode(
                backStackEntry.arguments?.getString("workerName") ?: "",
                "UTF-8"
            )
            com.relo.appie.presentation.ui.location.OnDemandWorkerTrackingScreen(
                workerId = workerId,
                workerName = workerName,
                onNavigateBack = {
                    navController.popBackSafe()
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════════
        // COMPLIANCE SCREENS (Play Store Requirements)
        // ═══════════════════════════════════════════════════════════════════════
        
        // Privacy Policy Screen
        composable(route = Screen.PrivacyPolicy.route) {
            com.relo.appie.presentation.ui.compliance.PrivacyPolicyScreen(
                onNavigateBack = {
                    navController.popBackSafe()
                }
            )
        }
        
        // Background Location Permission Screen
        composable(route = Screen.BackgroundLocationPermission.route) {
            com.relo.appie.presentation.ui.compliance.BackgroundLocationScreen(
                onPermissionGranted = {
                    navController.popBackSafe()
                },
                onSkip = {
                    navController.popBackSafe()
                },
                onNavigateBack = {
                    navController.popBackSafe()
                }
            )
        }
        
        // Account Deletion Screen (Play Store requirement)
        composable(route = Screen.AccountDeletion.route) {
            com.relo.appie.presentation.ui.compliance.AccountDeletionScreen(
                onNavigateBack = {
                    navController.popBackSafe()
                },
                onAccountDeleted = {
                    // Clear all sessions and navigate to role selection
                    authViewModel.signOut()
                    companionSessionManager.clearSession()
                    workerSessionManager.logout()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}
