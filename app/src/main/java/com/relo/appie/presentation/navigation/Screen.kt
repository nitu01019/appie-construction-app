package com.relo.appie.presentation.navigation

/**
 * Screen routes for Navigation
 */
sealed class Screen(val route: String) {
    // Splash Screen (First Screen - Beautiful animated splash)
    object Splash : Screen("splash")
    
    // Role Selection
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
    object CompanionPermission : Screen("companion_permission")
    
    // Contractor Profile Setup
    object ContractorProfile : Screen("contractor_profile")
    
    // Main (Contractor)
    object Dashboard : Screen("dashboard")
    object Home : Screen("home")
    
    // Companion
    object CompanionProfile : Screen("companion_profile")
    object CompanionAppProfile : Screen("companion_app_profile") // New Read-Only Profile View
    object CompanionHome : Screen("companion_home")
    object FindWork : Screen("find_work")
    
    /** Find Work Options - Choose between browse jobs or create profile */
    object FindWorkOptions : Screen("find_work_options")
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
    object AddExpense : Screen("add_expense?projectId={projectId}") {
        fun createRoute(projectId: String = "") = "add_expense?projectId=$projectId"
    }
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
    
    // Voice Reminders
    object Reminders : Screen("reminders")
    
    // ═══════════════════════════════════════════════════════════════════
    // VOICE-ASSISTED SCREENS - Complete Voice Flow
    // ═══════════════════════════════════════════════════════════════════
    
    /** Voice Project Creation - Create projects using voice commands */
    object VoiceProject : Screen("voice_project")
    
    /** Voice Expense Recording - Record expenses using voice */
    object VoiceExpense : Screen("voice_expense?projectId={projectId}") {
        fun createRoute(projectId: String = "") = "voice_expense?projectId=$projectId"
    }
    
    /** Voice Income Recording - Record income using voice */
    object VoiceIncome : Screen("voice_income?projectId={projectId}") {
        fun createRoute(projectId: String = "") = "voice_income?projectId=$projectId"
    }
    
    // Hirer Portal
    object HirerDashboard : Screen("hirer_dashboard")
    object CreatePosting : Screen("create_posting")
    object MyPostings : Screen("my_postings")
    object PostingDetail : Screen("posting_detail/{postingId}") {
        fun createRoute(postingId: String) = "posting_detail/$postingId"
    }
    object Applicants : Screen("applicants/{postingId}")
    object ApplicantDetail : Screen("applicant_detail/{applicationId}")
    object HirerProfile : Screen("hirer_profile")
    object HirerLogin : Screen("hirer_login")
    object HirerRegister : Screen("hirer_register")

    // Chat / Messaging
    object Chat : Screen("chat") // Defaults to list
    object ChatDetail : Screen("chat/{chatId}/{companionName}/{userRole}") {
        fun createRoute(chatId: String, companionName: String, userRole: String) = "chat/$chatId/$companionName/$userRole"
    }
    
    // Global Chat (All companions broadcast)
    object GlobalChat : Screen("global_chat")
    
    // Companion Chat List (WhatsApp-style list)
    object CompanionChatList : Screen("companion_chat_list")
    
    // Companion Global Chat (Companion's view of global chat)
    object CompanionGlobalChat : Screen("companion_global_chat")
    
    // Project-Specific Chat
    object ProjectChat : Screen("project_chat/{projectId}/{projectName}/{companionId}/{companionName}") {
        fun createRoute(projectId: String, projectName: String, companionId: String, companionName: String) = 
            "project_chat/$projectId/$projectName/$companionId/$companionName"
    }
    
    // Companion Project Chat (Companion's view of project chat)
    object CompanionProjectChat : Screen("companion_project_chat/{projectId}/{projectName}") {
        fun createRoute(projectId: String, projectName: String) = 
            "companion_project_chat/$projectId/$projectName"
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // WORKER NETWORK - Hyperlocal Worker Discovery
    // ═══════════════════════════════════════════════════════════════════
    
    /** Worker Profile Setup (First time for workers) */
    object WorkerProfileSetup : Screen("worker_profile_setup/{phone}") {
        fun createRoute(phone: String) = "worker_profile_setup/$phone"
    }
    
    /** Worker Home (After profile setup) */
    object WorkerHome : Screen("worker_home/{workerId}") {
        fun createRoute(workerId: String) = "worker_home/$workerId"
    }
    
    /** Find Worker - For Hirers to discover workers */
    object FindWorker : Screen("find_worker")
    
    /** Worker Detail - Full profile view */
    object WorkerDetail : Screen("worker_detail/{workerId}") {
        fun createRoute(workerId: String) = "worker_detail/$workerId"
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // WORKER DASHBOARD - Booking System Integration
    // ═══════════════════════════════════════════════════════════════════
    
    /** Worker Dashboard - Main screen for workers to manage bookings */
    object WorkerDashboard : Screen("worker_dashboard/{workerId}") {
        fun createRoute(workerId: String) = "worker_dashboard/$workerId"
    }
    
    /** Worker Dashboard Login - Code login for dashboard access */
    object WorkerDashboardLogin : Screen("worker_dashboard_login")
    
    /** Worker Language Selection - Choose app language before dashboard */
    object WorkerLanguageSelection : Screen("worker_language_selection/{workerId}?fromDashboard={fromDashboard}") {
        fun createRoute(workerId: String, fromDashboard: Boolean = false) = 
            "worker_language_selection/$workerId?fromDashboard=$fromDashboard"
    }
    
    /** Worker Onboarding - Shows earning potential before dashboard */
    object WorkerOnboarding : Screen("worker_onboarding/{workerId}") {
        fun createRoute(workerId: String) = "worker_onboarding/$workerId"
    }
    
    /** Worker Location Confirm - Confirm work city */
    object WorkerLocationConfirm : Screen("worker_location_confirm/{workerId}") {
        fun createRoute(workerId: String) = "worker_location_confirm/$workerId"
    }
    
    /** Worker Selfie Capture - Take profile photo */
    object WorkerSelfieCapture : Screen("worker_selfie_capture/{workerId}") {
        fun createRoute(workerId: String) = "worker_selfie_capture/$workerId"
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // COMPANION LOCATION TRACKING
    // ═══════════════════════════════════════════════════════════════════════
    
    /** Companion Map - Live location tracking of all companions on Google Maps */
    object CompanionMap : Screen("companion_map")
    
    // ═══════════════════════════════════════════════════════════════════════
    // COMPLIANCE SCREENS (Play Store Requirements)
    // ═══════════════════════════════════════════════════════════════════════
    
    /** Privacy Policy - Display privacy policy for Play Store compliance */
    object PrivacyPolicy : Screen("privacy_policy")
    
    /** Background Location - Justification screen before requesting permission */
    object BackgroundLocationPermission : Screen("background_location_permission")
    
    /** Account Deletion - Delete manager account (Play Store requirement) */
    object AccountDeletion : Screen("account_deletion")
}

