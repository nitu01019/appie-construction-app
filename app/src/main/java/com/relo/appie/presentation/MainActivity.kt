package com.relo.appie.presentation

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.relo.appie.presentation.navigation.NavGraph
import com.relo.appie.presentation.ui.auth.AuthViewModel
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.theme.ConstructionManagerTheme
import dagger.hilt.android.AndroidEntryPoint
import com.relo.appie.presentation.theme.ThemeViewModel
import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.relo.appie.data.notification.OtpNotificationQueueManager
import com.relo.appie.data.notification.ChatNotificationManager
import com.relo.appie.data.notification.CheckInOutNotificationQueueManager
import com.relo.appie.data.repository.ChatRepositoryImpl
import com.relo.appie.presentation.components.OtpOnScreenPopup
// ChatNotificationPopup removed - using only WhatsApp-style system notifications for chat
import com.relo.appie.presentation.components.CheckInOutOnScreenPopup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.delay
import com.relo.appie.data.remote.google.GoogleAuthClient
import com.relo.appie.util.PermissionManager
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import com.relo.appie.data.notification.WhatsAppStyleNotificationManager
import com.relo.appie.presentation.navigation.Screen

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    
    // Inject GoogleAuthClient for pre-warming
    @Inject lateinit var googleAuthClient: GoogleAuthClient
    
    // Inject OTP Queue Manager for on-screen notifications
    @Inject lateinit var otpQueueManager: OtpNotificationQueueManager
    
    // Inject Chat Notification Manager for chat message popups
    @Inject lateinit var chatNotificationManager: ChatNotificationManager
    
    // Inject Check-In/Out Notification Queue Manager for attendance popups
    @Inject lateinit var checkInOutQueueManager: CheckInOutNotificationQueueManager
    
    // Inject Project Chat Notification Service for always-on chat message listening
    @Inject lateinit var projectChatNotificationService: com.relo.appie.data.service.ProjectChatNotificationService
    
    // Inject ChatRepository for session integrity checks
    @Inject lateinit var chatRepository: ChatRepositoryImpl
    
    // Track if app is ready - set to true immediately for instant launch
    @Volatile
    private var isAppReady = false
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION TAP NAVIGATION - Deep link to chat when notification is tapped
    // ═══════════════════════════════════════════════════════════════════════════════
    
    /**
     * Navigation event data class for notification deep links
     * Supports both Manager (ProjectChat) and Companion (CompanionProjectChat) navigation
     */
    data class ChatNavigationEvent(
        val projectId: String,
        val projectName: String,
        val isCompanion: Boolean
    )
    
    companion object {
        private const val TAG = "MainActivity"
        
        // SharedFlow to emit navigation events that NavGraph observes
        private val _chatNavigationEvent = MutableSharedFlow<ChatNavigationEvent>(replay = 1)
        val chatNavigationEvent = _chatNavigationEvent.asSharedFlow()
        
        /**
         * Clear pending navigation after it's been consumed
         */
        fun clearNavigationEvent() {
            _chatNavigationEvent.resetReplayCache()
        }
    }
    
    /**
     * Handle notification tap when app is already running (brought to foreground)
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent) // Update the intent
        handleNotificationIntent(intent)
    }
    
    /**
     * Process notification intent and emit navigation event
     * Called from both onCreate (cold start) and onNewIntent (warm start)
     */
    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        
        val openProjectChat = intent.getBooleanExtra("open_project_chat", false)
        if (!openProjectChat) return
        
        val projectId = intent.getStringExtra(WhatsAppStyleNotificationManager.EXTRA_PROJECT_ID)
        val projectName = intent.getStringExtra(WhatsAppStyleNotificationManager.EXTRA_PROJECT_NAME) ?: "Project Chat"
        
        if (projectId.isNullOrEmpty()) {
            Log.w(TAG, "⚠️ Notification tap: Missing projectId")
            return
        }
        
        Log.d(TAG, "📱 Notification tap: Navigating to chat - projectId=$projectId, projectName=$projectName")
        
        // Determine if user is Companion or Manager
        val firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        val isCompanion = firebaseUser == null
        
        // Emit navigation event
        CoroutineScope(Dispatchers.Main).launch {
            _chatNavigationEvent.emit(ChatNavigationEvent(
                projectId = projectId,
                projectName = projectName,
                isCompanion = isCompanion
            ))
            Log.d(TAG, "✅ Navigation event emitted: isCompanion=$isCompanion")
        }
        
        // Clear the intent extras to prevent re-navigation on config change
        intent.removeExtra("open_project_chat")
        intent.removeExtra(WhatsAppStyleNotificationManager.EXTRA_PROJECT_ID)
        intent.removeExtra(WhatsAppStyleNotificationManager.EXTRA_PROJECT_NAME)
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        // Install splash screen BEFORE super.onCreate() - this is critical for instant splash
        val splashScreen = installSplashScreen()
        
        super.onCreate(savedInstanceState)
        
        // PRE-WARM Google Sign-In in background for instant response when user clicks
        CoroutineScope(Dispatchers.IO).launch {
            googleAuthClient.preWarm()
        }
        
        // INSTANT DISMISS: Remove native splash immediately - Compose splash handles the design
        // Native splash is just white background, Compose splash shows the beautiful UI
        splashScreen.setKeepOnScreenCondition { false } // Dismiss immediately
        isAppReady = true
        
        enableEdgeToEdge()
        
        // Handle notification tap intent (cold start)
        handleNotificationIntent(intent)
        
        setContent {
            val themeViewModel: ThemeViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            val authViewModel: AuthViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            
            val isDarkMode by themeViewModel.isDarkMode.collectAsStateWithLifecycle()
            
            // App is already ready - Compose splash handles the display
            // No delay needed here
            
            ConstructionManagerTheme(
                darkTheme = isDarkMode
            ) {
                // ═══════════════════════════════════════════════════════════════════
                // UNIFIED PERMISSION REQUEST - ALL PERMISSIONS AT APP STARTUP
                // Camera, Microphone, Location - requested ONCE, never again
                // ═══════════════════════════════════════════════════════════════════
                val context = LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { permissions ->
                    // Mark that we've requested permissions (even if denied)
                    PermissionManager.markPermissionsRequested(context)
                    
                    val allGranted = permissions.values.all { it }
                    if (!allGranted) {
                        @Suppress("UNUSED_VARIABLE")
                        val deniedCount = permissions.values.count { !it }
                        Toast.makeText(
                            context,
                            "Some features may be limited. You can enable permissions in Settings.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                // Request ALL permissions ONCE at first app launch
                LaunchedEffect(Unit) {
                    // Only request if we haven't requested before
                    if (!PermissionManager.werePermissionsRequested(context)) {
                        // Request ALL app permissions at once
                        permissionLauncher.launch(PermissionManager.getAllAppPermissions())
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Main app navigation - shown immediately after native splash
                    // NavGraph determines start destination synchronously using cached sessions
                    val navController = rememberNavController()
                    
                    // Wrap with OTP notification overlay
                    // OTP popups appear at top of screen for 2 seconds, then move to notification tray
                    Box(modifier = Modifier.fillMaxSize()) {
                        NavGraph(
                            navController = navController,
                            authViewModel = authViewModel
                        )
                        
                        // OTP On-Screen Popup Overlay
                        val currentOtp by otpQueueManager.currentOnScreenOtp.collectAsState()
                        
                        OtpOnScreenPopup(
                            otp = currentOtp,
                            onDismiss = { otpId ->
                                otpQueueManager.dismissOtp(otpId, markAsRead = true)
                            },
                            onView = { otpId ->
                                otpQueueManager.onOtpViewed(otpId)
                            },
                            onKeepOnScreen = { otpId ->
                                otpQueueManager.keepOnScreen(otpId)
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                        )
                        
                        // Chat Notification Popup removed - using only WhatsApp-style system notifications
                        // The ChatNotificationManager now shows notifications directly in the system tray
                        // via WhatsAppStyleNotificationManager for a cleaner, single notification experience
                        
                        // Check-In/Out Notification Popup Overlay
                        // Shows companion check-in/check-out with location info for 2 seconds
                        val currentCheckInOutNotification by checkInOutQueueManager.currentOnScreenNotification.collectAsState()
                        
                        CheckInOutOnScreenPopup(
                            notification = currentCheckInOutNotification,
                            onDismiss = { notificationId ->
                                checkInOutQueueManager.dismissNotification(notificationId, markAsRead = true)
                            },
                            onView = { notificationId ->
                                checkInOutQueueManager.onNotificationViewed(notificationId)
                            },
                            onKeepOnScreen = { notificationId ->
                                checkInOutQueueManager.keepOnScreen(notificationId)
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                        )
                    }
                    
                    // Start OTP and Chat notification listeners when user is logged in
                    // Supports BOTH: Managers (Firebase Auth) AND Companions (OTP Session)
                    LaunchedEffect(Unit) {
                        // ═══════════════════════════════════════════════════════════════════
                        // SAFEGUARD: Validate session integrity on app startup
                        // This catches stale cache from previous user (e.g., app crashed during logout)
                        // ═══════════════════════════════════════════════════════════════════
                        val isSessionValid = chatRepository.validateSessionIntegrity()
                        if (!isSessionValid) {
                            android.util.Log.w("MainActivity", "⚠️ Session integrity check failed - stale cache cleared")
                            // Cache was cleared, continue with fresh state
                        }
                        
                        // Check Firebase Auth first (for managers)
                        val firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                        if (firebaseUser != null) {
                            // Manager logged in via Firebase Auth
                            otpQueueManager.startListening(firebaseUser.uid)
                            checkInOutQueueManager.startListening(firebaseUser.uid) // Listen for check-in/out notifications
                            chatNotificationManager.startListening()
                            projectChatNotificationService.startListening() // Always-on project chat listener
                        } else {
                            // Check Companion Session (for workers logged in via OTP)
                            val companionId = com.relo.appie.data.session.CompanionSessionManager(context).getWorkerId()
                            if (!companionId.isNullOrEmpty()) {
                                // Companion logged in via OTP - start chat notifications
                                // Note: OTP queue and Check-In/Out queue are for managers only
                                chatNotificationManager.startListening()
                                projectChatNotificationService.startListening() // Always-on project chat listener for companion too
                            }
                        }
                    }
                    
                    // Stop listeners on dispose
                    DisposableEffect(Unit) {
                        onDispose {
                            // Don't stop listening - let background handle it
                            // chatNotificationManager.stopListening() // Called on logout instead
                        }
                    }
                }
            }
        }
    }
}
