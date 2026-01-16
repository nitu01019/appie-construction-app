package com.relo.appie

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.relo.appie.BuildConfig
import com.relo.appie.data.location.AutoLocationService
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
