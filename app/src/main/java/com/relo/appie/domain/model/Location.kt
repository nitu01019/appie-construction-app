package com.relo.appie.domain.model

/**
 * Location data for contractors and companions
 * Used for location-based matching (no Google Maps)
 */
data class Location(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val city: String = "",
    val area: String = "",
    val valid: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    /**
     * Calculate distance to another location using Haversine formula
     * Returns distance in kilometers
     */
    fun distanceTo(other: Location): Double {
        val earthRadius = 6371.0 // km
        
        val lat1Rad = Math.toRadians(latitude)
        val lat2Rad = Math.toRadians(other.latitude)
        val deltaLat = Math.toRadians(other.latitude - latitude)
        val deltaLng = Math.toRadians(other.longitude - longitude)
        
        val a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2) +
                Math.cos(lat1Rad) * Math.cos(lat2Rad) *
                Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2)
        
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        
        return earthRadius * c
    }
    
    fun hasValidCoordinates(): Boolean = latitude != 0.0 && longitude != 0.0
}
