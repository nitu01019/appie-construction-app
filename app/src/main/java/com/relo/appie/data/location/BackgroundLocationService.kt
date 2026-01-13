package com.relo.appie.data.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.R
import com.relo.appie.presentation.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * BACKGROUND LOCATION SERVICE - Foreground Service for Continuous Tracking
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * This service runs in the foreground to ensure continuous location tracking
 * even when the app is in background. Required for Android 8.0+ to maintain
 * location updates.
 * 
 * SECURITY:
 * - Only starts when user explicitly enables location sharing
 * - Shows notification so user is always aware tracking is active
 * - Automatically stops when user checks out
 * 
 * SCALABILITY:
 * - Uses optimized update intervals from LocationConfig
 * - Batches Firestore writes to reduce costs
 * - Automatically adjusts based on battery/network state
 * 
 * MODULARITY:
 * - Uses LocationProvider for actual location fetching
 * - Uses LocationUploader for Firestore writes
 * - Easy to swap out components
 */
@AndroidEntryPoint
class BackgroundLocationService : Service() {
    
    @Inject
    lateinit var locationProvider: LocationProvider
    
    @Inject
    lateinit var locationUploader: LocationUploader
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var isTracking = false
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onCreate() {
        super.onCreate()
        android.util.Log.d(TAG, "🚀 BackgroundLocationService created")
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_TRACKING -> startTracking()
            ACTION_STOP_TRACKING -> stopTracking()
        }
        return START_STICKY
    }
    
    /**
     * Start location tracking
     */
    private fun startTracking() {
        if (isTracking) {
            android.util.Log.w(TAG, "⚠️ Already tracking, ignoring start request")
            return
        }
        
        android.util.Log.d(TAG, "▶️ Starting location tracking...")
        isTracking = true
        
        // Start as foreground service with notification
        startForeground(LocationConfig.FOREGROUND_NOTIFICATION_ID, createNotification())
        
        // Start location updates
        serviceScope.launch {
            locationProvider.getLocationUpdates(LocationConfig.BACKGROUND_UPDATE_INTERVAL_MS)
                .collect { result ->
                    when (result) {
                        is LocationResult.Success -> {
                            android.util.Log.d(TAG, "📍 Location update: ${result.location.latitude}, ${result.location.longitude}")
                            locationUploader.uploadLocation(result)
                        }
                        is LocationResult.Error -> {
                            android.util.Log.e(TAG, "❌ Location error: ${result.message}")
                            // Try fallback
                            tryFallbackLocation()
                        }
                    }
                }
        }
    }
    
    /**
     * Try to get location using fallback methods
     */
    private suspend fun tryFallbackLocation() {
        val result = locationProvider.getCurrentLocation()
        if (result is LocationResult.Success) {
            locationUploader.uploadLocation(result)
        }
    }
    
    /**
     * Stop location tracking
     */
    private fun stopTracking() {
        android.util.Log.d(TAG, "⏹️ Stopping location tracking...")
        isTracking = false
        serviceScope.coroutineContext.cancelChildren()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        android.util.Log.d(TAG, "🛑 BackgroundLocationService destroyed")
    }
    
    /**
     * Create notification channel for Android 8.0+
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                LocationConfig.NOTIFICATION_CHANNEL_ID,
                "Location Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when location tracking is active"
                setShowBadge(false)
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    /**
     * Create foreground service notification
     */
    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        return NotificationCompat.Builder(this, LocationConfig.NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Location Sharing Active")
            .setContentText("Your manager can see your location")
            .setSmallIcon(R.drawable.ic_location_small)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }
    
    companion object {
        private const val TAG = "BackgroundLocationSvc"
        
        const val ACTION_START_TRACKING = "com.relo.appie.START_LOCATION_TRACKING"
        const val ACTION_STOP_TRACKING = "com.relo.appie.STOP_LOCATION_TRACKING"
        
        /**
         * Start location tracking service
         */
        fun startTracking(context: Context) {
            val intent = Intent(context, BackgroundLocationService::class.java).apply {
                action = ACTION_START_TRACKING
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
        
        /**
         * Stop location tracking service
         */
        fun stopTracking(context: Context) {
            val intent = Intent(context, BackgroundLocationService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            context.startService(intent)
        }
    }
}
