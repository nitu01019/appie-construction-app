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
import com.relo.appie.R
import com.relo.appie.presentation.MainActivity
import dagger.hilt.android.AndroidEntryPoint

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * BACKGROUND LOCATION SERVICE - MINIMAL Foreground Service (ON-DEMAND ONLY)
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * ⚠️ CRITICAL: This service does NOT continuously track location!
 * 
 * PURPOSE:
 * - Keeps foreground service alive so worker can respond to manager requests
 * - Location is fetched ONLY when manager triggers a request
 * - ZERO continuous location updates
 * - ZERO memory accumulation
 * - Phone storage is COMPLETELY SAFE
 * 
 * HOW IT WORKS:
 * 1. Worker checks in → Service starts (just notification, NO location tracking)
 * 2. Manager requests location → OnDemandLocationManager fetches fresh GPS
 * 3. Location sent to Firestore → Single document overwrite
 * 4. 3 minutes timeout → Document deleted, location cleared
 * 5. Worker checks out → Service stops
 * 
 * MEMORY USAGE: O(0) - No location stored until manager requests
 * FIRESTORE WRITES: Only when manager requests (~12/worker/day max)
 */
@AndroidEntryPoint
class BackgroundLocationService : Service() {
    
    // NOTE: LocationProvider NOT continuously used - only on-demand via OnDemandLocationManager
    
    private var isServiceRunning = false
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onCreate() {
        super.onCreate()
        android.util.Log.d(TAG, "🚀 BackgroundLocationService created (ON-DEMAND MODE - NO continuous tracking)")
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_TRACKING -> startService()
            ACTION_STOP_TRACKING -> stopService()
        }
        return START_STICKY
    }
    
    /**
     * Start foreground service - NO LOCATION TRACKING HERE
     * Location is fetched ONLY when manager requests via OnDemandLocationManager
     */
    private fun startService() {
        if (isServiceRunning) {
            android.util.Log.w(TAG, "⚠️ Service already running")
            return
        }
        
        android.util.Log.d(TAG, "▶️ Starting foreground service (ON-DEMAND location only - NO continuous tracking)")
        isServiceRunning = true
        
        // Start foreground service with notification
        // This keeps the service alive so we can respond to manager requests
        // BUT we do NOT start any location tracking here!
        startForeground(LocationConfig.FOREGROUND_NOTIFICATION_ID, createNotification())
        
        // ═══════════════════════════════════════════════════════════════════════════
        // ⚠️ IMPORTANT: NO LOCATION TRACKING CODE HERE!
        // Location is fetched ONLY when manager triggers via OnDemandLocationManager
        // This ensures:
        // - Zero memory usage when idle
        // - Zero battery drain from GPS
        // - Phone storage is completely safe
        // ═══════════════════════════════════════════════════════════════════════════
        
        android.util.Log.d(TAG, "✅ Service ready to respond to manager location requests")
    }
    
    /**
     * Stop foreground service
     */
    private fun stopService() {
        android.util.Log.d(TAG, "⏹️ Stopping foreground service...")
        isServiceRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        android.util.Log.d(TAG, "🛑 BackgroundLocationService destroyed (no cleanup needed - no data stored)")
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
