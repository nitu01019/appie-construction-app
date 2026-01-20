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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
// MOVED TO workers folder: AddWorkerScreen, WorkerListScreen, FindWorkScreen
// MOVED TO workers folder: HirerDashboardScreen, CreatePostingScreen, MyPostingsScreen
// MOVED TO workers folder: PostingDetailScreen, HirerProfileScreen, HirerLoginScreen, HirerRegisterScreen
// MOVED TO workers folder: FindWorkerScreen, FindWorkOptionsScreen, WorkerDetailScreen, WorkerProfileSetupScreen
import com.relo.appie.presentation.ui.reminders.RemindersScreen
import com.relo.appie.presentation.ui.splash.SplashScreen
import com.relo.appie.presentation.MainActivity



@Composable
fun NavGraph(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val currentUserState by authViewModel.currentUserState.collectAsStateWithLifecycle()
    
    // Show Lottie loading screen while checking auth state -- REMOVED (Handled in MainActivity now)
    // if (currentUserState is UiState.Loading) { ... }
    
    // REMOVED: Worker Session - moved to workers module
    val context = LocalContext.current
    
    // Check for Companion Session
    val companionSessionManager = androidx.compose.runtime.remember(context) {
        com.relo.appie.data.session.CompanionSessionManager(context.applicationContext)
    }
    
    // Notification Cache - for manager notification center
    val notificationCache = androidx.compose.runtime.remember(context) {
        com.relo.appie.data.local.preferences.NotificationCachePreferences(context.applicationContext)
    }
    val notificationCount by notificationCache.unreadCount.collectAsStateWithLifecycle(initialValue = 0)


    // Start destination logic with "Last Logged In" persistence:
    // We compare timestamps from:
    // 1. Firebase Auth (Contractor/Hirer/Manager)
    // 2. Companion Session
    // REMOVED: Worker Session - moved to workers module
    
    val companionLoginTime = companionSessionManager.getLoginTime()
    
    // Check Firebase Auth Synchronously
    val firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    val contractorLoginTime = firebaseUser?.metadata?.lastSignInTimestamp ?: 0L
    
    // Determine the most recent session - used after splash (Manager or Companion only)
    val maxTime = maxOf(contractorLoginTime, companionLoginTime)
    
    // Calculate destination after splash
    val destinationAfterSplash = if (maxTime > 0) {
        when (maxTime) {
            contractorLoginTime -> Screen.Dashboard.route
            companionLoginTime -> Screen.CompanionHome.route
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
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION TAP DEEP LINK - Navigate to chat when notification is tapped
    // Observes MainActivity.chatNavigationEvent and navigates accordingly
    // Supports both Manager (ProjectChat) and Companion (CompanionProjectChat)
    // ═══════════════════════════════════════════════════════════════════════════════
    LaunchedEffect(Unit) {
        MainActivity.chatNavigationEvent.collect { event ->
            android.util.Log.d("NavGraph", "📱 Received chat navigation event: projectId=${event.projectId}, isCompanion=${event.isCompanion}")
            
            try {
                val route = if (event.isCompanion) {
                    // Companion user - navigate to CompanionProjectChat
                    Screen.CompanionProjectChat.createRoute(
                        projectId = event.projectId,
                        projectName = event.projectName
                    )
                } else {
                    // Manager user - navigate to ProjectChat
                    Screen.ProjectChat.createRoute(
                        projectId = event.projectId,
                        projectName = event.projectName,
                        companionId = "",
                        companionName = ""
                    )
                }
                
                android.util.Log.d("NavGraph", "🚀 Navigating to: $route")
                
                // Navigate and clear the event
                navController.navigate(route) {
                    // Don't pop the entire back stack, just add on top
                    launchSingleTop = true
                }
                
                // Clear the navigation event after consuming
                MainActivity.clearNavigationEvent()
                
            } catch (e: Exception) {
                android.util.Log.e("NavGraph", "❌ Navigation error: ${e.message}")
            }
        }
    }
    
    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route, // Always start with beautiful splash
        // 🚀 BUTTER-SMOOTH NAVIGATION V2.0 - Industry-grade 120fps transitions
        // Uses optimized 220ms animations with custom CubicBezier easing curves
        // Consistent RIGHT-TO-LEFT pattern for all screens (WhatsApp/Telegram style)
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
                    // REMOVED: Hirer Login - moved to workers module
                    // Navigate to Role Selection (Hirer feature removed)
                },
                onDashboardSelected = {
                    // REMOVED: Worker Dashboard - moved to workers module
                    // Navigate to Role Selection (Worker Dashboard feature removed)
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
        
        // ═══════════════════════════════════════════════════════════════════════
        // REMOVED: Find Work, Hirer sections - moved to workers module
        // ═══════════════════════════════════════════════════════════════════════
        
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
                onNavigateToProfileCompletion = { loginMethod, name, email, phone ->
                    // BLOCKING navigation to profile completion for managers
                    // This screen cannot be bypassed until mandatory fields are complete
                    if (role != "companion") {
                        navController.navigate(
                            Screen.ProfileCompletion.createRoute(loginMethod, name, email, phone)
                        ) {
                            popUpTo(Screen.ProfileCheck.route) { inclusive = true }
                        }
                    } else {
                        // Companions use their own profile flow
                        navController.navigate(Screen.CompanionProfile.route) {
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
                },
                onNavigateToPhoneVerification = {
                    // Phone verification removed - go directly to dashboard
                    // Phone number is collected in profile completion screen
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.ProfileCheck.route) { inclusive = true }
                    }
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════════════
        // PROFILE COMPLETION - BLOCKING mandatory field collection for managers
        // ═══════════════════════════════════════════════════════════════════════════
        composable(
            route = Screen.ProfileCompletion.route,
            arguments = listOf(
                navArgument("loginMethod") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType },
                navArgument("email") { type = NavType.StringType },
                navArgument("phone") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val loginMethod = backStackEntry.arguments?.getString("loginMethod") ?: "email"
            val name = java.net.URLDecoder.decode(
                backStackEntry.arguments?.getString("name") ?: "_", "UTF-8"
            ).let { if (it == "_") "" else it }
            val email = java.net.URLDecoder.decode(
                backStackEntry.arguments?.getString("email") ?: "_", "UTF-8"
            ).let { if (it == "_") "" else it }
            val phone = java.net.URLDecoder.decode(
                backStackEntry.arguments?.getString("phone") ?: "_", "UTF-8"
            ).let { if (it == "_") "" else it }
            
            com.relo.appie.presentation.ui.auth.ProfileCompletionScreen(
                loginMethod = loginMethod,
                existingName = name,
                existingEmail = email,
                existingPhone = phone,
                onProfileComplete = {
                    // Only called when all mandatory fields are saved
                    // Profile is now complete - go to Dashboard
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.ProfileCompletion.route) { inclusive = true }
                        // Also clear ProfileCheck from backstack
                        popUpTo(Screen.ProfileCheck.route) { inclusive = true }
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
                    // COMPLETE LOGOUT: AppSessionManager clears ALL data
                    authViewModel.signOut()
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
                onNavigateToNotifications = {
                    // Navigate to companion notification center (separate from chat)
                    navController.navigateSafe(Screen.CompanionNotifications.route)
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
                    // COMPLETE LOGOUT: AppSessionManager clears ALL data
                    authViewModel.signOut()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        
        // Find Work (Companion) - Detail transitions
        // REMOVED: FindWorkScreen - moved to workers module
        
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
                onNavigateToChat = { navController.navigateSafe(Screen.Chat.route) },
                onNavigateToReminders = { navController.navigateSafe(Screen.Reminders.route) },
                onNavigateToCompanionMap = { navController.navigateSafe(Screen.CompanionMap.route) },
                onNavigateToWorkerSummary = { navController.navigateSafe(Screen.AllWorkerSummary.route) },
                onNavigateToNotifications = { navController.navigateSafe(Screen.NotificationCenter.route) },
                onNavigateToProfile = { navController.navigateSafe(Screen.Profile.route) },
                onNavigateToSettings = { navController.navigateSafe(Screen.Settings.route) },
                notificationCount = notificationCount,
                notificationCache = notificationCache,
                onLogout = {
                    // COMPLETE LOGOUT: AppSessionManager clears ALL data
                    authViewModel.signOut()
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
        
        // Settings Screen - Full app settings with debug options
        composable(
            route = Screen.Settings.route,
            enterTransition = { DetailTransitions.enter },
            exitTransition = { DetailTransitions.exit },
            popEnterTransition = { DetailTransitions.popEnter },
            popExitTransition = { DetailTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.settings.SettingsScreen(
                onNavigateToProfile = {
                    navController.navigateSafe(Screen.Profile.route)
                },
                onNavigateToPrivacyPolicy = {
                    navController.navigateSafe(Screen.PrivacyPolicy.route)
                },
                onNavigateToAccountDeletion = {
                    navController.navigateSafe(Screen.AccountDeletion.route)
                },
                onNavigateToAttendanceQueueDebug = {
                    navController.navigateSafe(Screen.AttendanceQueueDebug.route)
                },
                onNavigateBack = { navController.popBackSafe() },
                onLogout = {
                    // COMPLETE LOGOUT: AppSessionManager clears ALL data
                    authViewModel.signOut()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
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
        // 📋 PROJECT MANAGEMENT - 🚀 BUTTER-SMOOTH Premium Transitions V2.0
        // Uses specialized ProjectTransitions for seamless navigation
        // ═══════════════════════════════════════════════════════════════════
        
        // Project List - Premium smooth transitions
        composable(
            route = Screen.ProjectList.route,
            enterTransition = { ProjectTransitions.enterDetail },
            exitTransition = { ProjectTransitions.exitList },
            popEnterTransition = { ProjectTransitions.popEnterList },
            popExitTransition = { ProjectTransitions.popExitDetail }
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
        
        // Project Detail - Premium smooth transitions with parallax effect
        composable(
            route = Screen.ProjectDetail.route,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            enterTransition = { ProjectTransitions.enterDetail },
            exitTransition = { ProjectTransitions.exitList },
            popEnterTransition = { ProjectTransitions.popEnterList },
            popExitTransition = { ProjectTransitions.popExitDetail }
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
            com.relo.appie.presentation.ui.worker.CompanionListScreen(
                onNavigateBack = { navController.popBackSafe() },
                onNavigateToCompanionDetail = { companionId ->
                    navController.navigateSafe(Screen.CompanionDetail.createRoute(companionId))
                },
                onNavigateToAddCompanion = {
                    navController.navigateSafe(Screen.AddCompanion.route)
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
            com.relo.appie.presentation.ui.worker.AddCompanionScreen(
                onNavigateBack = { navController.popBackSafe() },
                onCompanionAdded = { 
                    // Go back to companion list after adding
                    navController.popBackSafe()
                }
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
        // 💬 CHAT / MESSAGING - 🚀 BUTTER-SMOOTH WhatsApp/Telegram-style transitions
        // Uses specialized ChatTransitions with 180ms duration & CubicBezier easing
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
        // 📱 COMPANION CHAT SCREENS - 🚀 BUTTER-SMOOTH WhatsApp/Telegram-style
        // Uses specialized ChatTransitions with 180ms duration & CubicBezier easing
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
                onNavigateToProjectChat = { projectId, projectName ->
                    navController.navigateSafe(
                        Screen.CompanionProjectChat.createRoute(projectId, projectName)
                    )
                }
            )
        }
        
        // Companion Notifications Center - Separate from Chat
        composable(
            route = Screen.CompanionNotifications.route,
            enterTransition = { ChatTransitions.enter },
            exitTransition = { ChatTransitions.exit },
            popEnterTransition = { ChatTransitions.popEnter },
            popExitTransition = { ChatTransitions.popExit }
        ) {
            com.relo.appie.presentation.ui.companion.CompanionNotificationScreen(
                onNavigateBack = { navController.popBackSafe() }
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
            @Suppress("UNUSED_VARIABLE") // Route param kept for URL structure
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
            val uiState by chatListViewModel.uiState.collectAsStateWithLifecycle()
            
            // Create ChatFolder list from UI state
            val chatFolders = remember(uiState) {
                val folders = mutableListOf<com.relo.appie.domain.model.ChatFolder>()
                // Add Global Chat
                // Global chat removed - only project chats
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
                onForwardComplete = { _, _ ->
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
                onNavigateToMessage = { chatType, chatId, _ ->
                    // Navigate to the appropriate chat (messageId reserved for scroll-to-message)
                    when (chatType) {
                        com.relo.appie.domain.model.ChatFolderType.GLOBAL -> {
                            // Global chat removed - navigate back
                            navController.popBackSafe()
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
        // REMOVED: WORKER NETWORK ROUTES - moved to workers module
        // FindWorkerScreen, WorkerDetailScreen, WorkerProfileSetupScreen
        // ═══════════════════════════════════════════════════════════════════
        
        // ═══════════════════════════════════════════════════════════════════
        // ═══════════════════════════════════════════════════════════════════
        // REMOVED: WORKER DASHBOARD ROUTES - moved to workers module
        // ═══════════════════════════════════════════════════════════════════
        
        /* REMOVED: Worker Dashboard Login and Dashboard screens
        composable(Screen.WorkerDashboardLogin.route) {
            // Worker login screen removed
        }
        */
        
        // Placeholder route for WorkerDashboardLogin - redirects to RoleSelection
        composable(Screen.WorkerDashboardLogin.route) {
            LaunchedEffect(Unit) {
                navController.navigate(Screen.RoleSelection.route) {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
        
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
                    // COMPLETE LOGOUT: AppSessionManager clears ALL data
                    authViewModel.signOut()
                    navController.navigate(Screen.RoleSelection.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        
        // ═══════════════════════════════════════════════════════════════════════════
        // DEBUG SCREENS - Development & Testing Tools
        // ═══════════════════════════════════════════════════════════════════════════
        
        // Attendance Queue Debug Screen
        composable(route = Screen.AttendanceQueueDebug.route) {
            com.relo.appie.presentation.ui.debug.AttendanceQueueDebugScreen(
                onNavigateBack = {
                    navController.popBackSafe()
                }
            )
        }
    }
}
