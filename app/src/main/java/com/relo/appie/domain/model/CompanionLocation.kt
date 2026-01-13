package com.relo.appie.domain.model

/**
 * Real-time location data for companion tracking
 * Used by managers to view live locations of companions on map
 */
data class CompanionLocation(
    val companionId: String = "",
    val companionName: String = "",
    val profilePhoto: String = "",
    val phone: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val city: String = "",
    val area: String = "",
    val lastUpdated: Long = 0L,
    val isOnline: Boolean = false,
    val isCheckedIn: Boolean = false,
    val skill: String = "",
    val availability: WorkerAvailability = WorkerAvailability.OFFLINE
) {
    /**
     * Check if location is valid (has coordinates)
     */
    fun hasValidLocation(): Boolean = latitude != 0.0 && longitude != 0.0
    
    /**
     * Get formatted last updated time
     */
    fun getLastUpdatedText(): String {
        if (lastUpdated == 0L) return "Never"
        
        val now = System.currentTimeMillis()
        val diff = now - lastUpdated
        
        return when {
            diff < 60_000 -> "Just now"
            diff < 3600_000 -> "${diff / 60_000} min ago"
            diff < 86400_000 -> "${diff / 3600_000} hr ago"
            else -> "${diff / 86400_000} days ago"
        }
    }
    
    /**
     * Get display address
     */
    fun getDisplayAddress(): String {
        return when {
            area.isNotEmpty() && city.isNotEmpty() -> "$area, $city"
            city.isNotEmpty() -> city
            area.isNotEmpty() -> area
            else -> "Location unavailable"
        }
    }
}
