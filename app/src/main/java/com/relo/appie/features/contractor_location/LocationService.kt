package com.relo.appie.features.contractor_location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.relo.appie.domain.model.Location
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Step 1: Location Service for Contractor
 * Handles device location capture with native GPS
 * No Firestore/DB calls in this service (Step 2 adds that)
 */
@Singleton
class LocationService @Inject constructor(
    private val application: Application
) {
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(application)
    
    /**
     * Check if location permission is granted
     */
    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            application,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * Get current device location
     * Returns Location with lat/lng and reverse-geocoded city/area
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Result<Location> {
        if (!hasLocationPermission()) {
            return Result.failure(Exception("Location permission not granted"))
        }
        
        return try {
            val cancellationToken = CancellationTokenSource()
            val locationResult = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationToken.token
            ).await()
            
            if (locationResult != null) {
                val lat = locationResult.latitude
                val lng = locationResult.longitude
                
                // Reverse geocode to get city/area
                val (city, area) = reverseGeocode(lat, lng)
                
                val location = Location(
                    latitude = lat,
                    longitude = lng,
                    city = city,
                    area = area,
                    updatedAt = System.currentTimeMillis()
                )
                
                Result.success(location)
            } else {
                Result.failure(Exception("Could not get device location"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Reverse geocode lat/lng to city and area names
     */
    private fun reverseGeocode(lat: Double, lng: Double): Pair<String, String> {
        return try {
            val geocoder = Geocoder(application, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            
            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                Pair(
                    address.locality ?: address.subAdminArea ?: "",
                    address.subLocality ?: address.thoroughfare ?: ""
                )
            } else {
                Pair("", "")
            }
        } catch (e: Exception) {
            Pair("", "")
        }
    }
    
    /**
     * Create location from manual input (fallback when permission denied)
     */
    fun createManualLocation(city: String, area: String): Location {
        return Location(
            latitude = 0.0,
            longitude = 0.0,
            city = city,
            area = area,
            updatedAt = System.currentTimeMillis()
        )
    }
}
