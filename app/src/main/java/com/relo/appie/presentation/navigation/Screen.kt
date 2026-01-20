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
    
    /**
     * Profile Completion Screen - BLOCKING mandatory field collection
     * 
     * STRICT RULES:
     * - Email login: name + phone MANDATORY
     * - Phone login: name MANDATORY, email OPTIONAL
     * - NO bypass - blocks until complete
     * - Persists across app restarts
     * 
     * Args:
     * - loginMethod: "email" or "phone"
     * - name: existing name (may be blank)
     * - email: existing email (may be blank)
     * - phone: existing phone (may be blank)
     */
    object ProfileCompletion : Screen("profile_completion/{loginMethod}/{name}/{email}/{phone}") {
        fun createRoute(
            loginMethod: String,
            name: String = "",
            email: String = "",
            phone: String = ""
        ): String {
            val encodedName = java.net.URLEncoder.encode(name.ifBlank { "_" }, "UTF-8")
            val encodedEmail = java.net.URLEncoder.encode(email.ifBlank { "_" }, "UTF-8")
            val encodedPhone = java.net.URLEncoder.encode(phone.ifBlank { "_" }, "UTF-8")
            return "profile_completion/$loginMethod/$encodedName/$encodedEmail/$encodedPhone"
        }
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
    object NotificationCenter : Screen("notification_center")
    
    // ═══════════════════════════════════════════════════════════════════
    // VOICE-ASSISTED SCREENS - Complete Voice Flow
    // ═══════════════════════════════════════════════════════════════════
    
    /** Voice Project Creation - Create projects using voice commands */
    object VoiceProject : Screen("voice_project")
    
    /** Voice Expense Recording - Record expenses using voice */
    object VoiceExpense : Screen("voice_expense?projectId={projectId}") {
        fun createRoute(projectId: String = "") = "voice_expense?projectId=$projectId"
    }
    
    /** Voice Income Recording - Record income using voice (general) */
    object VoiceIncome : Screen("voice_income?projectId={projectId}") {
        fun createRoute(projectId: String = "") = "voice_income?projectId=$projectId"
    }
    
    /** Voice Project Income - Record cash received from client for specific project */
    object VoiceProjectIncome : Screen("voice_project_income/{projectId}") {
        fun createRoute(projectId: String) = "voice_project_income/$projectId"
    }
    
    /** Add Project Income - Manual entry for cash received from client */
    object AddProjectIncome : Screen("add_project_income/{projectId}") {
        fun createRoute(projectId: String) = "add_project_income/$projectId"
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
    
    // Companion Chat List (WhatsApp-style list)
    object CompanionChatList : Screen("companion_chat_list")
    object CompanionNotifications : Screen("companion_notifications") // Companion notification center
    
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
    
    // Chat Theme Selection Screen
    object ChatTheme : Screen("chat_theme?chatId={chatId}") {
        fun createRoute(chatId: String? = null) = 
            if (chatId != null) "chat_theme?chatId=$chatId" else "chat_theme"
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
    
    /** 
     * On-Demand Worker Tracking - Track a SPECIFIC worker's location
     * 
     * KEY BEHAVIOR:
     * - Opens when manager clicks "Track Location" on a worker
     * - Fetches fresh GPS from worker every 30 seconds
     * - AUTO-CLOSES after 3 minutes (session timeout)
     * - Manager must reopen to track again
     * - NO unlimited tracking!
     */
    object OnDemandWorkerTracking : Screen("on_demand_tracking/{workerId}/{workerName}") {
        fun createRoute(workerId: String, workerName: String) = 
            "on_demand_tracking/$workerId/${java.net.URLEncoder.encode(workerName, "UTF-8")}"
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // COMPLIANCE SCREENS (Play Store Requirements)
    // ═══════════════════════════════════════════════════════════════════════
    
    /** Privacy Policy - Display privacy policy for Play Store compliance */
    object PrivacyPolicy : Screen("privacy_policy")
    
    /** Background Location - Justification screen before requesting permission */
    object BackgroundLocationPermission : Screen("background_location_permission")
    
    /** Account Deletion - Delete manager account (Play Store requirement) */
    object AccountDeletion : Screen("account_deletion")
    
    // ═══════════════════════════════════════════════════════════════════════
    // MESSAGE FORWARDING & STARRED MESSAGES
    // ═══════════════════════════════════════════════════════════════════════
    
    /** Forward Messages - Select target chats for forwarding messages */
    object ForwardMessages : Screen("forward_messages/{sourceType}/{sourceId}") {
        fun createRoute(sourceType: String, sourceId: String) = 
            "forward_messages/$sourceType/$sourceId"
    }
    
    /** Starred Messages - View all starred/favorite messages */
    object StarredMessages : Screen("starred_messages")
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // MANAGER DASHBOARD - Worker Count Summary & Analytics
    // ═══════════════════════════════════════════════════════════════════════════════
    
    /** Worker Count Summary - Manager view of daily/monthly worker counts per project */
    object WorkerCountSummary : Screen("worker_count_summary/{projectId}/{projectName}") {
        fun createRoute(projectId: String, projectName: String) = 
            "worker_count_summary/$projectId/${java.net.URLEncoder.encode(projectName, "UTF-8")}"
    }
    
    /** All Projects Worker Summary - Dashboard-level view of all worker counts */
    object AllWorkerSummary : Screen("all_worker_summary")
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // DEBUG SCREENS - Development & Testing Tools
    // ═══════════════════════════════════════════════════════════════════════════════
    
    /** Attendance Queue Debug - Monitor and manage the offline attendance queue */
    object AttendanceQueueDebug : Screen("attendance_queue_debug")
}

