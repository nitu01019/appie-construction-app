package com.relo.appie

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.relo.appie.BuildConfig
import com.relo.appie.data.location.AutoLocationService
import com.relo.appie.data.network.NetworkConnectivityObserver
import com.relo.appie.data.notification.NotificationChannelManager
import com.relo.appie.data.remote.google.GoogleAuthClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PersistentCacheSettings
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * ConstructionManagerApp - Main Application class
 * Initializes Firebase and app-wide configurations
 * 
 * LOCATION TRACKING: Automatically fetches location on:
 * - App start
 * - App comes to foreground
 * - Every 5 minutes while app is open
 * 
 * NETWORK CONNECTIVITY: Observes network changes and:
 * - Triggers attendance queue sync when network becomes available
 * - Provides offline status for UI indicators
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltAndroidApp
class ConstructionManagerApp : Application() {
    
    // Auto location service will be injected after Hilt initialization
    @Inject
    lateinit var autoLocationService: AutoLocationService
    
    // Google Auth Client for pre-warming (INSTANT Google Sign-In)
    @Inject
    lateinit var googleAuthClient: GoogleAuthClient
    
    // Network connectivity observer for offline-first sync
    @Inject
    lateinit var networkConnectivityObserver: NetworkConnectivityObserver
    
    // Notification channel manager - creates all notification channels at startup
    @Inject
    lateinit var notificationChannelManager: NotificationChannelManager
    
    private val appScope = CoroutineScope(Dispatchers.IO)
    
    override fun onCreate() {
        super.onCreate()
        
        // Perform heavy initialization off the main thread
        appScope.launch {
            try {
                // Initialize Firebase with error handling
                if (FirebaseApp.getApps(this@ConstructionManagerApp).isEmpty()) {
                    FirebaseApp.initializeApp(this@ConstructionManagerApp)
                }
                
                // Enable Firestore offline persistence
                try {
                    enableFirestoreOffline()
                } catch (e: Exception) {
                    // Already initialized, ignore
                }
                
                // ═══════════════════════════════════════════════════════════════════════════
                // CREATE NOTIFICATION CHANNELS - Required for Android 8.0+
                // This ensures all FCM notifications display correctly with proper sounds,
                // vibration patterns, and priorities. MUST be called at app startup!
                // ═══════════════════════════════════════════════════════════════════════════
                try {
                    delay(300) // Small delay to let Hilt inject dependencies
                    if (::notificationChannelManager.isInitialized) {
                        notificationChannelManager.createAllChannels()
                        android.util.Log.d("ConstructionManagerApp", "📢 Notification channels created - FCM ready!")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ConstructionManagerApp", "⚠️ Notification channel creation failed: ${e.message}")
                }
                
                // ═══════════════════════════════════════════════════════════════════════════
                // PRE-WARM GOOGLE AUTH - Makes "Continue with Google" INSTANT!
                // This initializes CredentialManager and builds the request in background
                // so when user clicks sign-in, it's ready immediately (no delay)
                // ═══════════════════════════════════════════════════════════════════════════
                try {
                    delay(500) // Small delay to let Hilt inject dependencies
                    if (::googleAuthClient.isInitialized) {
                        googleAuthClient.preWarm()
                        android.util.Log.d("ConstructionManagerApp", "🚀 Google Auth pre-warmed - Sign-in will be INSTANT!")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ConstructionManagerApp", "⚠️ Google Auth pre-warm failed: ${e.message}")
                }
                
                // Initialize background notification workers
                try {
                    com.relo.appie.worker.NotificationScheduler.scheduleAllReminders(this@ConstructionManagerApp)
                } catch (e: Exception) {
                    // Scheduler failed, app will still work
                }
                
                // ═══════════════════════════════════════════════════════════════════════════
                // START NETWORK CONNECTIVITY OBSERVER - Auto-sync when network available
                // This enables offline-first attendance: check-ins/check-outs are queued
                // locally and synced automatically when network is restored
                // ═══════════════════════════════════════════════════════════════════════════
                try {
                    delay(500) // Small delay to let Hilt inject dependencies
                    if (::networkConnectivityObserver.isInitialized) {
                        networkConnectivityObserver.startObserving()
                        android.util.Log.d("ConstructionManagerApp", "🌐 Network observer started - auto-sync enabled")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ConstructionManagerApp", "⚠️ Network observer failed: ${e.message}")
                }
                
                // Wait for Hilt to inject dependencies, then fetch location
                delay(1500) // Give time for DI initialization (reduced from 2000ms)
                fetchLocationOnAppStart()
                
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    android.util.Log.e("ConstructionManagerApp", "Critical initialization error", e)
                }
            }
        }
        
        // Register lifecycle observer for foreground/background tracking
        ProcessLifecycleOwner.get().lifecycle.addObserver(AppLifecycleObserver())
    }
    
    /**
     * Fetch location immediately when app starts
     */
    private fun fetchLocationOnAppStart() {
        try {
            if (::autoLocationService.isInitialized) {
                android.util.Log.d("ConstructionManagerApp", "🚀 Auto-fetching location on app start")
                autoLocationService.fetchAndUploadLocation()
            }
        } catch (e: Exception) {
            android.util.Log.e("ConstructionManagerApp", "❌ Failed to fetch location on start: ${e.message}")
        }
    }
    
    /**
     * Lifecycle observer to fetch location when app comes to foreground
     */
    inner class AppLifecycleObserver : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            // App came to foreground
            android.util.Log.d("ConstructionManagerApp", "📱 App came to foreground")
            appScope.launch {
                try {
                    if (::autoLocationService.isInitialized) {
                        autoLocationService.fetchAndUploadLocation()
                    }
                } catch (e: Exception) {
                    // Ignore errors
                }
            }
        }
        
        override fun onStop(owner: LifecycleOwner) {
            // App went to background - do one final location update
            android.util.Log.d("ConstructionManagerApp", "📱 App went to background")
            appScope.launch {
                try {
                    if (::autoLocationService.isInitialized) {
                        autoLocationService.fetchAndUploadLocation()
                    }
                } catch (e: Exception) {
                    // Ignore errors
                }
            }
        }
    }
    
    /**
     * Enable Firestore offline persistence for better UX
     * As per PRD: Offline-first architecture
     */
    private fun enableFirestoreOffline() {
        try {
            // Use -1L for unlimited cache (CACHE_SIZE_UNLIMITED constant)
            val cacheSettings = PersistentCacheSettings.newBuilder()
                .setSizeBytes(-1L)
                .build()
            
            val settings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(cacheSettings)
                .build()
            
            FirebaseFirestore.getInstance().firestoreSettings = settings
        } catch (e: Exception) {
            // Already initialized, ignore
        }
    }
}
