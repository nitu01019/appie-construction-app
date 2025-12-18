package com.relo.appie.features.contractor_location

import kotlin.math.abs
import kotlin.math.floor

/**
 * Scalability Feature: Geohash Utility
 * Enables efficient location-based queries using geohash indexing
 * Avoids expensive lat/lng range queries on Firestore
 */
object GeohashUtils {
    
    private const val BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz"
    private const val DEFAULT_PRECISION = 6 // ~1.2km accuracy
    
    /**
     * Encode lat/lng to geohash string
     * Precision 4 = ~39km, 5 = ~5km, 6 = ~1.2km, 7 = ~153m
     */
    fun encode(latitude: Double, longitude: Double, precision: Int = DEFAULT_PRECISION): String {
        var latRange = doubleArrayOf(-90.0, 90.0)
        var lngRange = doubleArrayOf(-180.0, 180.0)
        var isEven = true
        var bit = 0
        var ch = 0
        val geohash = StringBuilder()
        
        while (geohash.length < precision) {
            if (isEven) {
                val mid = (lngRange[0] + lngRange[1]) / 2
                if (longitude >= mid) {
                    ch = ch or (1 shl (4 - bit))
                    lngRange[0] = mid
                } else {
                    lngRange[1] = mid
                }
            } else {
                val mid = (latRange[0] + latRange[1]) / 2
                if (latitude >= mid) {
                    ch = ch or (1 shl (4 - bit))
                    latRange[0] = mid
                } else {
                    latRange[1] = mid
                }
            }
            
            isEven = !isEven
            
            if (bit < 4) {
                bit++
            } else {
                geohash.append(BASE32[ch])
                bit = 0
                ch = 0
            }
        }
        
        return geohash.toString()
    }
    
    /**
     * Get neighboring geohashes for search radius
     * Returns list of geohash prefixes to query
     */
    fun getNeighbors(geohash: String): List<String> {
        if (geohash.isEmpty()) return listOf(geohash)
        
        val prefix = geohash.dropLast(1)
        val lastChar = geohash.last()
        val idx = BASE32.indexOf(lastChar)
        
        val neighbors = mutableListOf(geohash)
        
        // Add adjacent geohashes
        if (idx > 0) neighbors.add(prefix + BASE32[idx - 1])
        if (idx < BASE32.length - 1) neighbors.add(prefix + BASE32[idx + 1])
        
        return neighbors
    }
    
    /**
     * Get geohash prefix for radius search
     * Shorter prefix = larger area
     */
    fun getPrefixForRadius(radiusKm: Double): Int {
        return when {
            radiusKm >= 40 -> 4
            radiusKm >= 5 -> 5
            radiusKm >= 1 -> 6
            else -> 7
        }
    }
    
    /**
     * Calculate bounding box for geohash prefix queries
     * Useful for Firestore range queries
     */
    fun getBoundingBox(
        latitude: Double,
        longitude: Double,
        radiusKm: Double
    ): BoundingBox {
        val latDelta = radiusKm / 111.0 // ~111km per degree latitude
        val lngDelta = radiusKm / (111.0 * kotlin.math.cos(Math.toRadians(latitude)))
        
        return BoundingBox(
            minLat = latitude - latDelta,
            maxLat = latitude + latDelta,
            minLng = longitude - lngDelta,
            maxLng = longitude + lngDelta
        )
    }
    
    data class BoundingBox(
        val minLat: Double,
        val maxLat: Double,
        val minLng: Double,
        val maxLng: Double
    )
}
