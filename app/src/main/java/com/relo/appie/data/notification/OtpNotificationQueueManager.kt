package com.relo.appie.data.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.relo.appie.R
import com.relo.appie.data.local.preferences.NotificationCachePreferences
import com.relo.appie.data.remote.otp.OtpSession
import com.relo.appie.data.remote.otp.OtpSessionService
import com.relo.appie.presentation.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP NOTIFICATION QUEUE MANAGER - COMPLETE NOTIFICATION SYSTEM
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * BEHAVIOR:
 * 1. New OTP arrives → Show popup bar at top (slides in smoothly)
 * 2. Popup stays for 2-3 seconds
 * 3. If not interacted:
 *    - Auto-dismiss from screen
 *    - Save to notification cache (for notification center bell icon)
 *    - Increment badge count
 *    - Show system notification
 * 4. If swiped/dismissed:
 *    - Mark as "seen"
 *    - Save to cache
 *    - No system notification
 * 5. Notification Center:
 *    - Shows all OTP notifications (pending + expired)
 *    - Badge count = unread notifications
 *    - Clicking shows OTP details (if not expired)
 *    - Expired OTPs show greyed/disabled
 * 
 * FIRESTORE SYNC:
 * - Real-time listener on otp_sessions
 * - Badge count syncs with notification cache
 * - Persists across app restarts
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class OtpNotificationQueueManager @Inject constructor(
    private val context: Context,
    private val otpSessionService: OtpSessionService,
    private val notificationCache: NotificationCachePreferences
) {
    companion object {
        private const val TAG = "OtpQueueManager"
        private const val OTP_CHANNEL_ID = "otp_alerts"
        private const val OTP_CHANNEL_NAME = "OTP Login Requests"
        
        // Time before moving to notification tray (2 seconds)
        const val ON_SCREEN_TIMEOUT_MS = 2000L
    }
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var listenerJob: Job? = null
    private var currentManagerId: String = ""
    
    // ═══════════════════════════════════════════════════════════════════════════
    // STATE FLOWS
    // ═══════════════════════════════════════════════════════════════════════════
    
    // Current OTP sessions from Firestore (live)
    private val _pendingOtpSessions = MutableStateFlow<List<OtpSession>>(emptyList())
    val pendingOtpSessions: StateFlow<List<OtpSession>> = _pendingOtpSessions.asStateFlow()
    
    // Current OTP being shown on screen (popup bar)
    private val _currentOnScreenOtp = MutableStateFlow<OtpNotification?>(null)
    val currentOnScreenOtp: StateFlow<OtpNotification?> = _currentOnScreenOtp.asStateFlow()
    
    // Badge count for notification bell icon (from cache)
    val unreadBadgeCount = notificationCache.unreadCount
    
    // OTPs already shown (to avoid re-showing)
    private val shownOtpIds = mutableSetOf<String>()
    
    // Dismissed OTP IDs (swiped away by user)
    private val dismissedOtpIds = mutableSetOf<String>()
    
    // Auto-dismiss job for current on-screen OTP
    private var autoDismissJob: Job? = null
    
    init {
        createNotificationChannel()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // START/STOP LISTENING
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Start listening for OTP sessions for this manager
     * Call this when manager logs in
     */
    fun startListening(managerId: String) {
        if (managerId.isBlank()) {
            Log.w(TAG, "Cannot start listening - managerId is blank")
            return
        }
        
        // Stop previous listener if manager changed
        if (currentManagerId != managerId) {
            stopListening()
            currentManagerId = managerId
        }
        
        Log.d(TAG, "═══════════════════════════════════════════════════")
        Log.d(TAG, "🔔 Starting OTP listener for manager: $managerId")
        Log.d(TAG, "═══════════════════════════════════════════════════")
        
        listenerJob = scope.launch {
            otpSessionService.listenForOtpSessions(managerId).collect { sessions ->
                processNewSessions(sessions)
            }
        }
    }
    
    /**
     * Stop listening for OTP sessions
     * Call this when manager logs out
     */
    fun stopListening() {
        Log.d(TAG, "🛑 Stopping OTP listener")
        listenerJob?.cancel()
        listenerJob = null
        autoDismissJob?.cancel()
        autoDismissJob = null
        currentManagerId = ""
    }
    
    /**
     * Clear all state (on logout)
     */
    fun clearAll() {
        stopListening()
        _pendingOtpSessions.value = emptyList()
        _currentOnScreenOtp.value = null
        shownOtpIds.clear()
        dismissedOtpIds.clear()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // PROCESS INCOMING OTP SESSIONS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Process new OTP sessions from Firestore real-time listener
     */
    private fun processNewSessions(sessions: List<OtpSession>) {
        Log.d(TAG, "═══════════════════════════════════════════════════")
        Log.d(TAG, "📬 Processing ${sessions.size} OTP session(s)")
        
        sessions.forEach { session ->
            Log.d(TAG, "   📄 Session: ${session.sessionId}")
            Log.d(TAG, "      Companion: ${session.companionName}")
            Log.d(TAG, "      OTP: ${session.otp}")
            Log.d(TAG, "      Status: ${session.status}")
            Log.d(TAG, "      Expired: ${session.isExpired()}")
        }
        
        // Filter out expired sessions
        val validSessions = sessions.filter { session ->
            !session.isExpired()
        }
        
        Log.d(TAG, "   ✅ ${validSessions.size} valid (non-expired) session(s)")
        
        _pendingOtpSessions.value = validSessions
        
        // Find truly NEW sessions (not yet shown)
        val newSessions = validSessions.filter { session ->
            !shownOtpIds.contains(session.sessionId)
        }
        
        Log.d(TAG, "   🆕 ${newSessions.size} new session(s) to show")
        Log.d(TAG, "   📌 Already shown IDs: $shownOtpIds")
        Log.d(TAG, "   👁️ Currently showing: ${_currentOnScreenOtp.value?.id}")
        
        // If nothing is currently showing, show the newest new session
        if (_currentOnScreenOtp.value == null && newSessions.isNotEmpty()) {
            val newest = newSessions.maxByOrNull { it.createdAt }
            if (newest != null) {
                showOnScreen(newest)
            }
        } else if (newSessions.isNotEmpty()) {
            // Queue new sessions - they'll be shown after current one dismisses
            // Save them to cache so they appear in notification center
            scope.launch(Dispatchers.IO) {
                newSessions.forEach { session ->
                    saveToNotificationCache(session, showedOnScreen = false)
                }
            }
            newSessions.forEach { session ->
                shownOtpIds.add(session.sessionId)
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // POPUP BAR DISPLAY
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Show OTP on screen as popup bar with auto-dismiss timer
     */
    private fun showOnScreen(session: OtpSession) {
        Log.d(TAG, "═══════════════════════════════════════════════════")
        Log.d(TAG, "📱 SHOWING OTP ON SCREEN!")
        Log.d(TAG, "   👤 Companion: ${session.companionName}")
        Log.d(TAG, "   🔑 OTP: ${session.otp}")
        Log.d(TAG, "   📞 Phone: ${session.companionPhone}")
        Log.d(TAG, "═══════════════════════════════════════════════════")
        
        val notification = OtpNotification(
            id = session.sessionId,
            otp = session.otp,
            companionPhone = session.companionPhone,
            companionName = session.companionName,
            createdAt = session.createdAt,
            expiresAt = session.expiresAt,
            source = "otp_sessions"
        )
        
        shownOtpIds.add(session.sessionId)
        _currentOnScreenOtp.value = notification
        
        // Mark as viewed in Firestore (for analytics)
        scope.launch(Dispatchers.IO) {
            otpSessionService.markSessionViewed(session.sessionId)
        }
        
        // Start auto-dismiss timer (2 seconds)
        autoDismissJob?.cancel()
        autoDismissJob = scope.launch {
            delay(ON_SCREEN_TIMEOUT_MS)
            
            // Check if still showing this OTP (user didn't interact)
            if (_currentOnScreenOtp.value?.id == session.sessionId) {
                Log.d(TAG, "⏰ Auto-dismiss timeout - moving to tray: ${session.companionName}")
                moveToNotificationTray(notification, userDismissed = false)
            }
        }
    }
    
    /**
     * Move OTP from popup to notification tray (system notification + cache)
     */
    private fun moveToNotificationTray(otp: OtpNotification, userDismissed: Boolean) {
        // Remove from on-screen
        if (_currentOnScreenOtp.value?.id == otp.id) {
            _currentOnScreenOtp.value = null
        }
        
        // Save to notification cache (for notification center)
        scope.launch(Dispatchers.IO) {
            saveToNotificationCache(otp, showedOnScreen = true, userSeen = userDismissed)
        }
        
        // Show system notification if user didn't actively dismiss
        if (!userDismissed && !otp.isExpired()) {
            showSystemNotification(otp)
        }
        
        // Show next pending OTP (if any)
        showNextPendingOtp()
    }
    
    /**
     * Save OTP notification to local cache for notification center
     */
    private suspend fun saveToNotificationCache(session: OtpSession, showedOnScreen: Boolean) {
        val cached = NotificationCachePreferences.CachedNotification(
            id = session.sessionId,
            type = NotificationCachePreferences.NotificationType.OTP_REQUEST,
            title = "🔐 Login OTP Request",
            message = "${session.companionName} wants to login",
            timestamp = session.createdAt,
            isRead = false,
            data = mapOf(
                "otp" to session.otp,
                "companionPhone" to session.companionPhone,
                "companionName" to session.companionName,
                "expiresAt" to session.expiresAt.toString(),
                "showedOnScreen" to showedOnScreen.toString()
            )
        )
        
        notificationCache.addNotification(cached)
        Log.d(TAG, "💾 Saved OTP to notification cache: ${session.companionName}")
    }
    
    /**
     * Save OTP notification to local cache (from OtpNotification)
     */
    private suspend fun saveToNotificationCache(otp: OtpNotification, showedOnScreen: Boolean, userSeen: Boolean) {
        val cached = NotificationCachePreferences.CachedNotification(
            id = otp.id,
            type = NotificationCachePreferences.NotificationType.OTP_REQUEST,
            title = "🔐 Login OTP Request",
            message = "${otp.companionName} wants to login",
            timestamp = otp.createdAt,
            isRead = userSeen, // Mark as read if user actively dismissed
            data = mapOf(
                "otp" to otp.otp,
                "companionPhone" to otp.companionPhone,
                "companionName" to otp.companionName,
                "expiresAt" to otp.expiresAt.toString(),
                "showedOnScreen" to showedOnScreen.toString()
            )
        )
        
        notificationCache.addNotification(cached)
        Log.d(TAG, "💾 Saved OTP to notification cache: ${otp.companionName} (seen=$userSeen)")
    }
    
    /**
     * Show next pending OTP on screen (if any queued)
     */
    private fun showNextPendingOtp() {
        val next = _pendingOtpSessions.value.firstOrNull { session ->
            !dismissedOtpIds.contains(session.sessionId) &&
            !shownOtpIds.contains(session.sessionId) &&
            !session.isExpired()
        }
        
        if (next != null) {
            showOnScreen(next)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // USER INTERACTIONS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * User viewed/tapped the OTP popup - cancels auto-dismiss
     */
    fun onOtpViewed(otpId: String) {
        Log.d(TAG, "👁️ OTP viewed: $otpId")
        autoDismissJob?.cancel()
    }
    
    /**
     * User dismissed the OTP popup (swipe or X button)
     */
    fun dismissOtp(otpId: String, markAsRead: Boolean = true) {
        Log.d(TAG, "❌ OTP dismissed by user: $otpId (markAsRead=$markAsRead)")
        
        dismissedOtpIds.add(otpId)
        autoDismissJob?.cancel()
        
        val currentOtp = _currentOnScreenOtp.value
        
        // Remove from on-screen
        if (currentOtp?.id == otpId) {
            _currentOnScreenOtp.value = null
            
            // Save to cache with seen status
            scope.launch {
                saveToNotificationCache(currentOtp, showedOnScreen = true, userSeen = markAsRead)
            }
        }
        
        // Remove from pending list
        _pendingOtpSessions.value = _pendingOtpSessions.value.filter { it.sessionId != otpId }
        
        // Cancel any system notification for this OTP
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(otpId.hashCode())
        
        // Show next pending OTP
        showNextPendingOtp()
    }
    
    /**
     * Keep OTP on screen (user is interacting - e.g., copying OTP)
     */
    fun keepOnScreen(otpId: String) {
        Log.d(TAG, "📌 Keeping OTP on screen: $otpId")
        autoDismissJob?.cancel()
    }
    
    /**
     * Mark a notification as read (from notification center)
     */
    fun markAsRead(otpId: String) {
        scope.launch {
            notificationCache.markAsRead(otpId)
        }
    }
    
    /**
     * Mark all OTP notifications as read
     */
    fun markAllAsRead() {
        scope.launch {
            notificationCache.markAllAsRead()
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // SYSTEM NOTIFICATION
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Show Android system notification (in notification tray)
     */
    private fun showSystemNotification(otp: OtpNotification) {
        Log.d(TAG, "🔔 Showing system notification: ${otp.companionName}")
        
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("otp_notification_id", otp.id)
            putExtra("open_notification_center", true)
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            otp.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val remainingSeconds = otp.getRemainingSeconds()
        val mins = remainingSeconds / 60
        val secs = remainingSeconds % 60
        
        val notification = NotificationCompat.Builder(context, OTP_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("🔐 Login OTP Request")
            .setContentText("${otp.companionName} wants to login")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("${otp.companionName} is requesting to login.\n\nOTP: ${otp.otp}\n\nExpires in ${mins}m ${secs}s"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 300, 100, 300))
            .setDefaults(NotificationCompat.DEFAULT_SOUND)
            .setGroup("otp_requests")
            .build()
        
        notificationManager.notify(otp.id.hashCode(), notification)
    }
    
    /**
     * Create notification channel for Android 8+
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                OTP_CHANNEL_ID,
                OTP_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Login OTP requests from companions"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 100, 300)
                setShowBadge(true)
            }
            
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // UTILITY
    // ═══════════════════════════════════════════════════════════════════════════
    
    /**
     * Get pending OTP count (for badge)
     */
    fun getPendingCount(): Int = _pendingOtpSessions.value.count { !it.isExpired() }
    
    /**
     * Check if there are any active OTP sessions
     */
    fun hasActiveOtpSessions(): Boolean = _pendingOtpSessions.value.any { !it.isExpired() }
}

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * OTP NOTIFICATION DATA CLASS - For UI display
 * ═══════════════════════════════════════════════════════════════════════════════
 */
data class OtpNotification(
    val id: String,
    val otp: String,
    val companionPhone: String,
    val companionName: String,
    val createdAt: Long,
    val expiresAt: Long,
    val read: Boolean = false,
    val source: String = "otp_sessions"
) {
    /**
     * Check if OTP has expired
     */
    fun isExpired(): Boolean = System.currentTimeMillis() > expiresAt
    
    /**
     * Get remaining seconds until expiry
     */
    fun getRemainingSeconds(): Long = ((expiresAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
    
    /**
     * Get formatted remaining time (e.g., "1:30")
     */
    fun getFormattedRemainingTime(): String {
        val total = getRemainingSeconds()
        val minutes = total / 60
        val seconds = total % 60
        return "${minutes}:${seconds.toString().padStart(2, '0')}"
    }
}
