package com.relo.appie

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import dagger.hilt.android.HiltAndroidApp

/**
 * ConstructionManagerApp - Main Application class
 * Initializes Firebase and app-wide configurations
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltAndroidApp
class ConstructionManagerApp : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        android.util.Log.d("ConstructionManagerApp", "App onCreate started")
        
        try {
            // Initialize Firebase with error handling
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
                android.util.Log.d("ConstructionManagerApp", "Firebase initialized successfully")
            } else {
                android.util.Log.d("ConstructionManagerApp", "Firebase already initialized")
            }
            
            // Enable Firestore offline persistence
            try {
                enableFirestoreOffline()
                android.util.Log.d("ConstructionManagerApp", "Firestore offline enabled")
            } catch (e: Exception) {
                android.util.Log.w("ConstructionManagerApp", "Firestore offline not enabled: ${e.message}")
            }
        } catch (e: Exception) {
            android.util.Log.e("ConstructionManagerApp", "Critical initialization error", e)
            e.printStackTrace()
            // Don't crash - continue with limited functionality
        }
        
        android.util.Log.d("ConstructionManagerApp", "App onCreate completed")
    }
    
    /**
     * Enable Firestore offline persistence for better UX
     * As per PRD: Offline-first architecture
     */
    private fun enableFirestoreOffline() {
        try {
            val settings = FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true)
                .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                .build()
            
            FirebaseFirestore.getInstance().firestoreSettings = settings
        } catch (e: Exception) {
            android.util.Log.e("ConstructionManagerApp", "Firestore offline error", e)
            // Already initialized, ignore
        }
    }
}
