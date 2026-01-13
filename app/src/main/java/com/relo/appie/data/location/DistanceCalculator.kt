package com.relo.appie.data.location

import android.location.Location
import kotlin.math.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * DISTANCE CALCULATOR - Geospatial Utility Functions
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Provides accurate distance calculations between coordinates using:
 * - Haversine formula (great-circle distance)
 * - Vincenty formula (more accurate for long distances)
 * - Simple Euclidean approximation (fastest, for short distances)
 * 
 * USAGE FOR BACKEND TEAM:
 * ```kotlin
 * val distance = DistanceCalculator.calculateDistance(
 *     fromLat = companion.latitude,
 *     fromLon = companion.longitude,
 *     toLat = project.latitude,
 *     toLon = project.longitude
 * )
 * // Returns DistanceResult with meters, km, formatted string, and ETA
 * ```
 * 
 * SCALABILITY:
 * - Pure Kotlin functions, no external dependencies
 * - Thread-safe (no state)
 * - O(1) complexity for all calculations
 */
object DistanceCalculator {
    
    // Earth's radius in meters
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    
    // Average walking speed (m/s)
    private const val WALKING_SPEED_MS = 1.4
    
    // Average driving speed in city (m/s) - ~30 km/h
    private const val DRIVING_SPEED_MS = 8.33
    
    // Average bike speed (m/s) - ~15 km/h
    private const val BIKE_SPEED_MS = 4.17
    
    /**
     * Calculate distance between two coordinates using Haversine formula
     * Most accurate for distances under 500km
     * 
     * @param fromLat Starting latitude
     * @param fromLon Starting longitude
     * @param toLat Destination latitude
     * @param toLon Destination longitude
     * @return DistanceResult with all distance information
     */
    fun calculateDistance(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): DistanceResult {
        val distanceMeters = haversineDistance(fromLat, fromLon, toLat, toLon)
        val bearing = calculateBearing(fromLat, fromLon, toLat, toLon)
        
        return DistanceResult(
            meters = distanceMeters,
            kilometers = distanceMeters / 1000.0,
            miles = distanceMeters / 1609.344,
            bearing = bearing,
            direction = bearingToDirection(bearing),
            formattedDistance = formatDistance(distanceMeters),
            etaWalking = calculateEta(distanceMeters, WALKING_SPEED_MS),
            etaDriving = calculateEta(distanceMeters, DRIVING_SPEED_MS),
            etaBike = calculateEta(distanceMeters, BIKE_SPEED_MS)
        )
    }
    
    /**
     * Calculate distance using Android's Location class (uses Vincenty formula)
     * Most accurate method
     */
    fun calculateDistanceUsingLocation(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): DistanceResult {
        val results = FloatArray(3)
        Location.distanceBetween(fromLat, fromLon, toLat, toLon, results)
        
        val distanceMeters = results[0].toDouble()
        val initialBearing = results[1].toDouble()
        
        return DistanceResult(
            meters = distanceMeters,
            kilometers = distanceMeters / 1000.0,
            miles = distanceMeters / 1609.344,
            bearing = initialBearing,
            direction = bearingToDirection(initialBearing),
            formattedDistance = formatDistance(distanceMeters),
            etaWalking = calculateEta(distanceMeters, WALKING_SPEED_MS),
            etaDriving = calculateEta(distanceMeters, DRIVING_SPEED_MS),
            etaBike = calculateEta(distanceMeters, BIKE_SPEED_MS)
        )
    }
    
    /**
     * Haversine formula for calculating great-circle distance
     * Assumes spherical Earth (accurate within 0.5%)
     */
    private fun haversineDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) *
                cos(Math.toRadians(lat2)) *
                sin(dLon / 2).pow(2)
        
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        
        return EARTH_RADIUS_METERS * c
    }
    
    /**
     * Calculate bearing (compass direction) from point A to point B
     * Returns degrees (0-360) where 0 = North, 90 = East, etc.
     */
    fun calculateBearing(
        fromLat: Double, fromLon: Double,
        toLat: Double, toLon: Double
    ): Double {
        val lat1 = Math.toRadians(fromLat)
        val lat2 = Math.toRadians(toLat)
        val dLon = Math.toRadians(toLon - fromLon)
        
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        
        val bearing = Math.toDegrees(atan2(y, x))
        return (bearing + 360) % 360 // Normalize to 0-360
    }
    
    /**
     * Convert bearing to human-readable direction
     */
    fun bearingToDirection(bearing: Double): String {
        return when {
            bearing < 22.5 || bearing >= 337.5 -> "N"
            bearing < 67.5 -> "NE"
            bearing < 112.5 -> "E"
            bearing < 157.5 -> "SE"
            bearing < 202.5 -> "S"
            bearing < 247.5 -> "SW"
            bearing < 292.5 -> "W"
            else -> "NW"
        }
    }
    
    /**
     * Convert bearing to full direction name
     */
    fun bearingToFullDirection(bearing: Double): String {
        return when {
            bearing < 22.5 || bearing >= 337.5 -> "North"
            bearing < 67.5 -> "Northeast"
            bearing < 112.5 -> "East"
            bearing < 157.5 -> "Southeast"
            bearing < 202.5 -> "South"
            bearing < 247.5 -> "Southwest"
            bearing < 292.5 -> "West"
            else -> "Northwest"
        }
    }
    
    /**
     * Format distance for display
     */
    fun formatDistance(meters: Double): String {
        return when {
            meters < 1000 -> "${meters.roundToInt()} m"
            meters < 10000 -> String.format("%.1f km", meters / 1000)
            else -> "${(meters / 1000).roundToInt()} km"
        }
    }
    
    /**
     * Calculate ETA based on distance and speed
     */
    private fun calculateEta(distanceMeters: Double, speedMs: Double): EtaResult {
        val seconds = (distanceMeters / speedMs).roundToInt()
        val minutes = seconds / 60
        val hours = minutes / 60
        
        return EtaResult(
            totalSeconds = seconds,
            totalMinutes = minutes,
            hours = hours,
            remainingMinutes = minutes % 60,
            formatted = formatEta(seconds)
        )
    }
    
    /**
     * Format ETA for display
     */
    private fun formatEta(totalSeconds: Int): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes} min"
            else -> "< 1 min"
        }
    }
    
    /**
     * Check if companion is within range of project site
     */
    fun isWithinRange(
        companionLat: Double,
        companionLon: Double,
        projectLat: Double,
        projectLon: Double,
        radiusMeters: Double = LocationConfig.DEFAULT_GEOFENCE_RADIUS_METERS.toDouble()
    ): Boolean {
        val distance = haversineDistance(companionLat, companionLon, projectLat, projectLon)
        return distance <= radiusMeters
    }
    
    /**
     * Find nearest project from list
     */
    fun findNearestProject(
        companionLat: Double,
        companionLon: Double,
        projects: List<ProjectLocation>
    ): NearestProjectResult? {
        if (projects.isEmpty()) return null
        
        var nearest: ProjectLocation? = null
        var minDistance = Double.MAX_VALUE
        
        projects.forEach { project ->
            val distance = haversineDistance(
                companionLat, companionLon,
                project.latitude, project.longitude
            )
            if (distance < minDistance) {
                minDistance = distance
                nearest = project
            }
        }
        
        return nearest?.let {
            NearestProjectResult(
                project = it,
                distance = calculateDistance(companionLat, companionLon, it.latitude, it.longitude)
            )
        }
    }
    
    /**
     * Sort companions by distance from a point
     */
    fun sortByDistance(
        companions: List<CompanionWithLocation>,
        fromLat: Double,
        fromLon: Double
    ): List<CompanionWithDistance> {
        return companions.map { companion ->
            CompanionWithDistance(
                companion = companion,
                distance = calculateDistance(
                    fromLat, fromLon,
                    companion.latitude, companion.longitude
                )
            )
        }.sortedBy { it.distance.meters }
    }
}

/**
 * Result class for distance calculations
 */
data class DistanceResult(
    val meters: Double,
    val kilometers: Double,
    val miles: Double,
    val bearing: Double,
    val direction: String,
    val formattedDistance: String,
    val etaWalking: EtaResult,
    val etaDriving: EtaResult,
    val etaBike: EtaResult
)

/**
 * Result class for ETA calculations
 */
data class EtaResult(
    val totalSeconds: Int,
    val totalMinutes: Int,
    val hours: Int,
    val remainingMinutes: Int,
    val formatted: String
)

/**
 * Helper class for project location
 */
data class ProjectLocation(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Result for nearest project search
 */
data class NearestProjectResult(
    val project: ProjectLocation,
    val distance: DistanceResult
)

/**
 * Helper class for companion with location
 */
data class CompanionWithLocation(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Companion with calculated distance
 */
data class CompanionWithDistance(
    val companion: CompanionWithLocation,
    val distance: DistanceResult
)
