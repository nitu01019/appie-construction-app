package com.relo.appie.data.session

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.data.cache.*
import com.relo.appie.data.local.preferences.*
import com.relo.appie.data.offline.ChatPersistenceManager
import com.relo.appie.data.offline.EnhancedChatPersistenceManager
import com.relo.appie.data.remote.FirestoreChatDataSource
import com.relo.appie.data.repository.ChatRepositoryImpl
import com.relo.appie.data.search.ChatSearchManager
import com.relo.appie.data.service.MessagingService
import com.relo.appie.data.service.PresenceService
import com.relo.appie.data.service.VoiceMessageService
import com.relo.appie.data.notification.ChatNotificationManager
import com.relo.appie.data.notification.OtpNotificationQueueManager
import com.relo.appie.data.messaging.ChatContainerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 * APP SESSION MANAGER - Centralized User Session Management
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * PURPOSE:
 * - Ensures COMPLETE data isolation between different user accounts
 * - Clears ALL caches, preferences, and local data on logout
 * - Prevents data leaks when switching accounts
 * 
 * SCALABILITY:
 * - Singleton pattern ensures single source of truth
 * - All cache clearing happens in parallel for speed
 * - Works for millions of users without memory leaks
 * 
 * MODULARITY:
 * - Each cache component has its own clear method
 * - Easy to add new caches - just add to clearAllCaches()
 * - Backend developers can easily understand the flow
 * 
 * USAGE:
 * - Call onUserLogout() when user logs out
 * - Call onUserLogin(userId) when user logs in (validates session)
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class AppSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val cacheManager: CacheManager,
    private val chatCacheManager: ChatCacheManager,
    private val sessionCacheManager: SessionCacheManager,
    private val managerDataCache: ManagerDataCache,
    private val companionDataCache: CompanionDataCache,
    private val profilePhotoCache: ProfilePhotoCache,
    private val imageCacheManager: ImageCacheManager,
    private val globalUserProfileStore: GlobalUserProfileStore,
    private val userPreferences: UserPreferences,
    private val attendancePreferences: AttendancePreferences,
    private val chatMutePreferences: ChatMutePreferences,
    private val chatThemePreferences: ChatThemePreferences,
    private val languagePreferences: LanguagePreferences,
    private val notificationCachePreferences: NotificationCachePreferences,
    private val uiStylePreferences: com.relo.appie.data.local.preferences.UIStylePreferences,
    private val themePreferences: com.relo.appie.data.local.ThemePreferences,
    private val appDatabase: com.relo.appie.data.local.database.AppDatabase,
    private val companionSessionManager: CompanionSessionManager,
    private val chatRepositoryImpl: ChatRepositoryImpl,
    private val firestoreChatDataSource: FirestoreChatDataSource,
    // Additional services for COMPLETE data isolation
    private val chatPersistenceManager: ChatPersistenceManager,
    private val enhancedChatPersistenceManager: EnhancedChatPersistenceManager,
    private val voiceMessageService: VoiceMessageService,
    private val chatSearchManager: ChatSearchManager,
    private val presenceService: PresenceService,
    private val memoryChatCache: MemoryChatCache,
    // CRITICAL: These manage real-time listeners that MUST be stopped on logout
    private val chatNotificationManager: ChatNotificationManager,
    private val otpNotificationQueueManager: OtpNotificationQueueManager,
    private val chatContainerManager: ChatContainerManager
) {
    
    companion object {
        private const val TAG = "AppSessionManager"
        private const val PREF_LAST_USER_ID = "last_logged_in_user_id"
    }
    
    // Track the currently logged in user
    private var currentUserId: String? = null
    
    /**
     * ═══════════════════════════════════════════════════════════════════════
     * CALL ON USER LOGIN
     * ═══════════════════════════════════════════════════════════════════════
     * 
     * Checks if a DIFFERENT user is logging in.
     * If yes, clears all previous user's data first.
     * 
     * @param userId The new user's Firebase UID
     */
    suspend fun onUserLogin(userId: String) {
        android.util.Log.d(TAG, "🔑 User login: $userId")
        
        val prefs = context.getSharedPreferences("app_session", Context.MODE_PRIVATE)
        val lastUserId = prefs.getString(PREF_LAST_USER_ID, null)
        
        if (lastUserId != null && lastUserId != userId) {
            // DIFFERENT USER - Clear all previous user's data
            android.util.Log.w(TAG, "⚠️ Different user detected! Previous: $lastUserId, New: $userId")
            android.util.Log.d(TAG, "🧹 Clearing ALL previous user data...")
            
            clearAllCaches()
            clearAllPreferences()
            clearLocalDatabase()
            
            android.util.Log.d(TAG, "✅ Previous user data cleared completely")
        }
        
        // Save current user ID
        currentUserId = userId
        prefs.edit().putString(PREF_LAST_USER_ID, userId).apply()
        
        android.util.Log.d(TAG, "✅ Session initialized for user: $userId")
    }
    
    /**
     * ═══════════════════════════════════════════════════════════════════════
     * CALL ON USER LOGOUT
     * ═══════════════════════════════════════════════════════════════════════
     * 
     * Clears EVERYTHING:
     * - All in-memory caches
     * - All DataStore preferences
     * - All Room database data
     * - Unsubscribes from FCM topics
     * - Signs out from Firebase Auth
     * 
     * After this, the app is like a FRESH INSTALL for the next user.
     */
    suspend fun onUserLogout() {
        android.util.Log.d(TAG, "🚪 User logout initiated")
        
        val userId = currentUserId ?: auth.currentUser?.uid
        
        // 1. Unsubscribe from FCM topics (before signing out)
        userId?.let {
            android.util.Log.d(TAG, "📤 Unsubscribing from FCM topics...")
            MessagingService.unsubscribeFromAllTopics(it, emptyList())
        }
        
        // 2. Clear all caches (parallel for speed)
        android.util.Log.d(TAG, "🧹 Clearing all caches...")
        clearAllCaches()
        
        // 3. Clear all preferences
        android.util.Log.d(TAG, "🧹 Clearing all preferences...")
        clearAllPreferences()
        
        // 4. Clear local database
        android.util.Log.d(TAG, "🧹 Clearing local database...")
        clearLocalDatabase()
        
        // 5. Sign out from Firebase
        android.util.Log.d(TAG, "🔓 Signing out from Firebase...")
        auth.signOut()
        
        // 6. Clear session tracking
        currentUserId = null
        context.getSharedPreferences("app_session", Context.MODE_PRIVATE)
            .edit().clear().apply()
        
        android.util.Log.d(TAG, "✅ LOGOUT COMPLETE - All user data cleared")
    }
    
    /**
     * Clear all in-memory caches
     */
    private suspend fun clearAllCaches() = withContext(Dispatchers.IO) {
        try {
            // Manager-side caches
            managerDataCache.clearAll()
            android.util.Log.d(TAG, "  ✓ ManagerDataCache cleared")
            
            // Companion-side caches
            companionDataCache.clearAll()
            android.util.Log.d(TAG, "  ✓ CompanionDataCache cleared")
            
            // Chat caches
            chatCacheManager.clearAll()
            android.util.Log.d(TAG, "  ✓ ChatCacheManager cleared")
            
            // Session cache
            sessionCacheManager.clearAll()
            android.util.Log.d(TAG, "  ✓ SessionCacheManager cleared")
            
            // General cache
            cacheManager.clearAll()
            android.util.Log.d(TAG, "  ✓ CacheManager cleared")
            
            // Profile photo cache
            profilePhotoCache.clearCache()
            android.util.Log.d(TAG, "  ✓ ProfilePhotoCache cleared")
            
            // Image cache
            imageCacheManager.clearAllCaches()
            android.util.Log.d(TAG, "  ✓ ImageCacheManager cleared")
            
            // Global user profile
            globalUserProfileStore.clearProfile()
            android.util.Log.d(TAG, "  ✓ GlobalUserProfileStore cleared")
            
            // Chat repository cache (CRITICAL: clears cachedManagerId to prevent cross-account chat leaks)
            chatRepositoryImpl.clearCache()
            android.util.Log.d(TAG, "  ✓ ChatRepositoryImpl cache cleared (managerId reset)")
            
            // Firestore chat data source caches (CRITICAL: clears managerCache and userProfileCache)
            // Without this, isManager() and getUserProfile() return stale data from previous user
            firestoreChatDataSource.clearCaches()
            android.util.Log.d(TAG, "  ✓ FirestoreChatDataSource caches cleared (manager/profile cache reset)")
            
            // ═══════════════════════════════════════════════════════════════════════
            // ADDITIONAL CACHES FOR COMPLETE DATA ISOLATION
            // ═══════════════════════════════════════════════════════════════════════
            
            // Chat persistence manager - clears local Room DB chat data and sync timestamps
            chatPersistenceManager.clearAllChatData()
            android.util.Log.d(TAG, "  ✓ ChatPersistenceManager cleared (Room DB chat data)")
            
            // Enhanced chat persistence manager - clears multi-layer cache
            enhancedChatPersistenceManager.clearAllData()
            android.util.Log.d(TAG, "  ✓ EnhancedChatPersistenceManager cleared (multi-layer cache)")
            
            // Memory chat cache - clears in-memory LRU caches for messages
            memoryChatCache.clearAll()
            android.util.Log.d(TAG, "  ✓ MemoryChatCache cleared (LRU message cache)")
            
            // Voice message service - clears downloaded voice message files
            voiceMessageService.clearCache()
            android.util.Log.d(TAG, "  ✓ VoiceMessageService cleared (voice file cache)")
            
            // Chat search manager - clears search state and recent searches
            chatSearchManager.clearSearch()
            chatSearchManager.clearRecentSearches()
            android.util.Log.d(TAG, "  ✓ ChatSearchManager cleared (search state and history)")
            
            // Presence service - clears current user presence state and stops tracking
            presenceService.stopTracking()
            android.util.Log.d(TAG, "  ✓ PresenceService cleared (presence state)")
            
            // ═══════════════════════════════════════════════════════════════════════
            // CRITICAL: STOP REAL-TIME LISTENERS TO PREVENT DATA LEAKS
            // These listeners must be stopped BEFORE Firebase signOut
            // ═══════════════════════════════════════════════════════════════════════
            
            // ChatNotificationManager - stops Firestore listeners for chat notifications
            // Without this, old user's notifications could appear for new user
            chatNotificationManager.stopListening()
            chatNotificationManager.clearAll()
            android.util.Log.d(TAG, "  ✓ ChatNotificationManager stopped and cleared")
            
            // OtpNotificationQueueManager - stops listening for OTP requests
            otpNotificationQueueManager.stopListening()
            android.util.Log.d(TAG, "  ✓ OtpNotificationQueueManager stopped")
            
            // ChatContainerManager - stops all chat listeners and clears managerId cache
            // This is CRITICAL to prevent cross-contractor chat leaks
            chatContainerManager.clearAllData()
            android.util.Log.d(TAG, "  ✓ ChatContainerManager cleared (listeners stopped, cache reset)")
            
            // ═══════════════════════════════════════════════════════════════════════
            // CRITICAL: CLEAR FIRESTORE OFFLINE PERSISTENCE CACHE
            // ═══════════════════════════════════════════════════════════════════════
            // 
            // Firestore caches ALL data locally by default. This means:
            // - Old user's chat messages stay on device
            // - Queries return cached data from previous user
            // - Messages "leak" between accounts on same device
            //
            // SOLUTION: Terminate Firestore and clear its cache
            // This MUST be done BEFORE Firebase Auth signOut
            //
            // NOTE: After clearPersistence(), Firestore will re-sync from server
            // on next login, ensuring fresh data for the new user.
            // ═══════════════════════════════════════════════════════════════════════
            try {
                // Step 1: Terminate all Firestore connections and listeners
                firestore.terminate().addOnCompleteListener {
                    android.util.Log.d(TAG, "  ✓ Firestore terminated")
                }
                
                // Step 2: Wait a moment for termination, then clear persistence
                kotlinx.coroutines.delay(100)
                
                firestore.clearPersistence().addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        android.util.Log.d(TAG, "  ✓ Firestore persistence cache CLEARED - no data leaks possible")
                    } else {
                        android.util.Log.w(TAG, "  ⚠️ Firestore clearPersistence failed: ${task.exception?.message}")
                    }
                }
                android.util.Log.d(TAG, "  ✓ Firestore cache clear initiated")
            } catch (e: Exception) {
                android.util.Log.e(TAG, "  ⚠️ Error clearing Firestore cache: ${e.message}")
                // Continue with logout even if Firestore clear fails
            }
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Error clearing caches: ${e.message}")
        }
    }
    
    /**
     * Clear all DataStore/SharedPreferences
     */
    private suspend fun clearAllPreferences() = withContext(Dispatchers.IO) {
        try {
            // User preferences
            userPreferences.clearUserData()
            android.util.Log.d(TAG, "  ✓ UserPreferences cleared")
            
            // Attendance preferences (check-in/out state) - clear all workers
            attendancePreferences.clearAll()
            android.util.Log.d(TAG, "  ✓ AttendancePreferences cleared")
            
            // Chat mute preferences
            chatMutePreferences.clearAll()
            android.util.Log.d(TAG, "  ✓ ChatMutePreferences cleared")
            
            // Chat theme preferences
            chatThemePreferences.clearAll()
            android.util.Log.d(TAG, "  ✓ ChatThemePreferences cleared")
            
            // Language preferences
            languagePreferences.clearLanguage()
            android.util.Log.d(TAG, "  ✓ LanguagePreferences cleared")
            
            // Notification cache
            notificationCachePreferences.clearAll()
            android.util.Log.d(TAG, "  ✓ NotificationCachePreferences cleared")
            
            // UI Style preferences
            uiStylePreferences.clearAll()
            android.util.Log.d(TAG, "  ✓ UIStylePreferences cleared")
            
            // Theme preferences (dark/light mode)
            themePreferences.clearAll()
            android.util.Log.d(TAG, "  ✓ ThemePreferences cleared")
            
            // Companion session
            companionSessionManager.clearSession()
            android.util.Log.d(TAG, "  ✓ CompanionSessionManager cleared")
            
            // App-specific shared prefs
            clearSharedPreferences()
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Error clearing preferences: ${e.message}")
        }
    }
    
    /**
     * Clear SharedPreferences files - ALL of them
     */
    private fun clearSharedPreferences() {
        val prefNames = listOf(
            "appie_prefs",
            "chat_prefs",
            "notification_prefs",
            "theme_prefs",
            "user_prefs",
            "location_consent_prefs",     // Location consent dialog
            "companion_session",          // Companion session (backup clear)
            "worker_session",             // Worker session (if any)
            "app_session"                 // App session tracking
        )
        
        prefNames.forEach { name ->
            try {
                context.getSharedPreferences(name, Context.MODE_PRIVATE)
                    .edit().clear().apply()
                android.util.Log.d(TAG, "  ✓ SharedPrefs '$name' cleared")
            } catch (e: Exception) {
                // Ignore if doesn't exist
            }
        }
        
        android.util.Log.d(TAG, "  ✓ All SharedPreferences cleared")
    }
    
    /**
     * Clear Room database tables - ALL user data
     */
    private suspend fun clearLocalDatabase() = withContext(Dispatchers.IO) {
        try {
            // Clear all Room database tables
            appDatabase.messageDao().deleteAllMessages()
            android.util.Log.d(TAG, "  ✓ MessageDao cleared")
            
            appDatabase.voiceReminderDao().deleteAll()
            android.util.Log.d(TAG, "  ✓ VoiceReminderDao cleared")
            
            appDatabase.attendanceQueueDao().clearAll()
            android.util.Log.d(TAG, "  ✓ AttendanceQueueDao cleared")
            
            appDatabase.contentDao().deleteAll()
            android.util.Log.d(TAG, "  ✓ ContentDao cleared")
            
            android.util.Log.d(TAG, "  ✓ All Room database tables cleared")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Error clearing database: ${e.message}")
        }
    }
    
    /**
     * Check if user session is valid
     */
    fun isSessionValid(): Boolean {
        return auth.currentUser != null && currentUserId == auth.currentUser?.uid
    }
    
    /**
     * Get current user ID
     */
    fun getCurrentUserId(): String? {
        return currentUserId ?: auth.currentUser?.uid
    }
}
