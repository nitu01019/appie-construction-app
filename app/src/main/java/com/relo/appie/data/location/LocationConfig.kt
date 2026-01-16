package com.relo.appie.data.location

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * LOCATION CONFIGURATION - Enterprise Grade Settings
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Centralized configuration for location tracking.
 * Easy to understand and modify by backend team.
 * 
 * SCALABILITY: These settings are optimized for millions of users
 * - Batched updates reduce Firestore writes
 * - Adaptive intervals based on movement
 * - Network-aware update frequency
 */
object LocationConfig {
    
    // ═══════════════════════════════════════════════════════════════════════════
    // UPDATE INTERVALS (in milliseconds)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /** How often to request location updates when app is in foreground */
    const val FOREGROUND_UPDATE_INTERVAL_MS = 30_000L // 30 seconds
    
    /** 
     * How often to request location updates when app is in background
     * REAL-TIME TRACKING: Updated to 30 seconds for live companion tracking
     * Manager can see companion location in real-time while they're checked-in
     */
    const val BACKGROUND_UPDATE_INTERVAL_MS = 30_000L // 30 seconds (was 5 minutes)
    
    /** Fastest interval - won't get updates faster than this */
    const val FASTEST_UPDATE_INTERVAL_MS = 15_000L // 15 seconds
    
    /** WorkManager periodic work interval (minimum 15 minutes per Android) */
    const val WORK_MANAGER_INTERVAL_MINUTES = 15L
    
    // ═══════════════════════════════════════════════════════════════════════════
    // FIRESTORE BATCH SETTINGS (for scalability to millions)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /** 
     * Minimum distance (meters) before uploading new location to Firestore
     * QUOTA OPTIMIZED: 100m to reduce writes while still tracking meaningful movement
     * At walking speed (5km/h), this triggers ~50 writes/hour max
     */
    const val MIN_DISTANCE_FOR_UPDATE_METERS = 100f // Optimized for quota (was 10f)
    
    /**
     * Minimum time (ms) between Firestore uploads
     * QUOTA OPTIMIZED: 5 minutes = 288 writes/user/day (well under quota)
     * Still provides good tracking granularity for most use cases
     */
    const val MIN_TIME_BETWEEN_UPLOADS_MS = 300_000L // 5 minutes (was 30 seconds)
    
    /**
     * Maximum time without location update before forcing an upload
     * QUOTA OPTIMIZED: 15 minutes when stationary
     * Reduces writes when user is not moving
     */
    const val MAX_TIME_WITHOUT_UPDATE_MS = 900_000L // 15 minutes (was 2 minutes)
    
    // ═══════════════════════════════════════════════════════════════════════════
    // LOCATION ACCURACY SETTINGS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /** Primary: High accuracy (GPS + WiFi + Cell) */
    const val PRIORITY_HIGH_ACCURACY = 100
    
    /** Fallback 1: Balanced power (WiFi + Cell, no GPS) */
    const val PRIORITY_BALANCED = 102
    
    /** Fallback 2: Low power (Cell tower only) */
    const val PRIORITY_LOW_POWER = 104
    
    /** Fallback 3: Passive (piggyback on other apps' location requests) */
    const val PRIORITY_PASSIVE = 105
    
    /** Minimum acceptable accuracy in meters */
    const val MIN_ACCURACY_METERS = 100f
    
    /** Maximum acceptable accuracy for high-quality location */
    const val HIGH_ACCURACY_THRESHOLD_METERS = 20f
    
    // ═══════════════════════════════════════════════════════════════════════════
    // CELL TOWER / NETWORK FALLBACK SETTINGS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /** Enable cell tower location when GPS is off */
    const val ENABLE_CELL_TOWER_FALLBACK = true
    
    /** Enable WiFi-based location */
    const val ENABLE_WIFI_FALLBACK = true
    
    /** Timeout for each location provider (ms) */
    const val LOCATION_TIMEOUT_MS = 30_000L
    
    /** Number of retries before falling back to next provider */
    const val MAX_RETRIES_PER_PROVIDER = 2
    
    // ═══════════════════════════════════════════════════════════════════════════
    // NOTIFICATION SETTINGS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /** Notification channel ID for foreground service */
    const val NOTIFICATION_CHANNEL_ID = "location_tracking_channel"
    
    /** Notification ID for foreground service */
    const val FOREGROUND_NOTIFICATION_ID = 1001
    
    /** FCM topic for location wake-up notifications */
    const val FCM_LOCATION_TOPIC = "location_updates"
    
    // ═══════════════════════════════════════════════════════════════════════════
    // FIRESTORE COLLECTION PATHS
    // ═══════════════════════════════════════════════════════════════════════════
    
    /** Collection for companion/worker data */
    const val COLLECTION_WORKERS = "workers"
    const val COLLECTION_COMPANIONS = "companions"
    
    /** Subcollection for location history (for analytics) */
    const val SUBCOLLECTION_LOCATION_HISTORY = "locationHistory"
    
    /** Field name for current location in worker document */
    const val FIELD_LOCATION = "location"
    
    // ═══════════════════════════════════════════════════════════════════════════
    // GEOFENCING (for project sites)
    // ═══════════════════════════════════════════════════════════════════════════
    
    /** Default geofence radius around project sites */
    const val DEFAULT_GEOFENCE_RADIUS_METERS = 200f
    
    /** Maximum number of active geofences (Android limit is 100) */
    const val MAX_GEOFENCES = 50
}
