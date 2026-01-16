package com.relo.appie.data.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.relo.appie.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service that runs a short on-demand location sharing session.
 *
 * Behavior (per PRD):
 * - Start immediately when worker accepts request
 * - Upload location every 90 seconds
 * - Stop automatically after ~4 minutes
 */
@AndroidEntryPoint
class OnDemandLocationTrackingService : Service() {

    @Inject lateinit var locationProvider: LocationProvider
    @Inject lateinit var locationUploader: LocationUploader

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val requesterId = intent?.getStringExtra(EXTRA_REQUESTER_ID).orEmpty()
        val sessionId = intent?.getStringExtra(EXTRA_SESSION_ID).orEmpty()

        startForeground(NOTIFICATION_ID, buildNotification())

        scope.launch {
            runSession(requesterId = requesterId, sessionId = sessionId)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private suspend fun runSession(requesterId: String, sessionId: String) {
        val start = System.currentTimeMillis()

        // 4 minutes total
        val durationMs = SESSION_DURATION_MS
        val intervalMs = SESSION_INTERVAL_MS

        // Upload immediately, then every interval until duration exceeded
        while (System.currentTimeMillis() - start <= durationMs) {
            try {
                when (val result = locationProvider.getCurrentLocation()) {
                    is LocationResult.Success -> {
                        // Force upload (bypass quota throttling) for on-demand session
                        locationUploader.forceUpload(result.location, result.provider)
                    }
                    is LocationResult.Error -> {
                        // Best-effort fallback
                        android.util.Log.w(TAG, "On-demand location error: ${result.message}")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w(TAG, "On-demand location failed: ${e.message}")
            }

            // Wait until next interval; if duration is exceeded, the loop exits.
            delay(intervalMs)
        }

        android.util.Log.d(TAG, "On-demand location session completed (requesterId=$requesterId, sessionId=$sessionId)")
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "On-demand location",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when temporary location sharing is active"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_location_small)
            .setContentTitle("Sharing location")
            .setContentText("Sharing your location for a few minutes")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "OnDemandLocService"

        private const val CHANNEL_ID = "on_demand_location"
        private const val NOTIFICATION_ID = 2201

        // ⚠️ IMPORTANT: Must match OnDemandLocationManager.ACTIVE_SESSION_INTERVAL_MS (30 sec)
        // 30 seconds interval = 6 writes per 3-minute session (production-level, no excessive writes)
        private const val SESSION_INTERVAL_MS = 30_000L // Changed from 90s to 30s per PRD
        private const val SESSION_DURATION_MS = 180_000L // 3 minutes (was 4 min, now matches manager)

        private const val EXTRA_REQUESTER_ID = "requesterId"
        private const val EXTRA_SESSION_ID = "sessionId"

        fun start(context: Context, requesterId: String, sessionId: String) {
            val intent = Intent(context, OnDemandLocationTrackingService::class.java).apply {
                putExtra(EXTRA_REQUESTER_ID, requesterId)
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
