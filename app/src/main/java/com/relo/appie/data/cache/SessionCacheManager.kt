package com.relo.appie.data.cache

import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.UserProfile
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Module 4: Session-Based Cache Manager
 * Reduces repeated Firestore reads during app session
 */
@Singleton
class SessionCacheManager @Inject constructor() {
    
    // Profile cache
    private var cachedUserProfile: UserProfile? = null
    private var profileCacheTime: Long = 0L
    
    // Location cache
    private var cachedLocation: Location? = null
    private var locationCacheTime: Long = 0L
    
    // Contractors cache (for Find Work)
    private var cachedContractors: List<UserProfile>? = null
    private var contractorsCacheTime: Long = 0L
    
    // Profile photo URL cache (for instant display)
    private var cachedProfilePhotoUrl: String? = null
    
    // Cache TTL (5 minutes for most data)
    private val PROFILE_TTL = 5 * 60 * 1000L    // 5 minutes
    private val LOCATION_TTL = 10 * 60 * 1000L  // 10 minutes
    private val CONTRACTORS_TTL = 2 * 60 * 1000L // 2 minutes (more dynamic)
    
    // === Profile Cache ===
    
    fun getCachedProfile(): UserProfile? {
        if (cachedUserProfile == null) return null
        if (System.currentTimeMillis() - profileCacheTime > PROFILE_TTL) {
            cachedUserProfile = null
            return null
        }
        return cachedUserProfile
    }
    
    fun cacheProfile(profile: UserProfile) {
        cachedUserProfile = profile
        profileCacheTime = System.currentTimeMillis()
    }
    
    // === Location Cache ===
    
    fun getCachedLocation(): Location? {
        if (cachedLocation == null) return null
        if (System.currentTimeMillis() - locationCacheTime > LOCATION_TTL) {
            cachedLocation = null
            return null
        }
        return cachedLocation
    }
    
    fun cacheLocation(location: Location) {
        cachedLocation = location
        locationCacheTime = System.currentTimeMillis()
    }
    
    fun invalidateLocationCache() {
        cachedLocation = null
        locationCacheTime = 0L
    }
    
    // === Contractors Cache ===
    
    fun getCachedContractors(): List<UserProfile>? {
        if (cachedContractors == null) return null
        if (System.currentTimeMillis() - contractorsCacheTime > CONTRACTORS_TTL) {
            cachedContractors = null
            return null
        }
        return cachedContractors
    }
    
    fun cacheContractors(contractors: List<UserProfile>) {
        cachedContractors = contractors
        contractorsCacheTime = System.currentTimeMillis()
    }
    
    // === Session Invalidation ===
    
    /**
     * Cache user profile (used by AppPreloader)
     */
    fun cacheUserProfile(profile: UserProfile) {
        cacheProfile(profile)
        cacheProfilePhotoUrl(profile.profilePhoto)
    }
    
    /**
     * Clear all caches on logout
     */
    fun clearAllCaches() {
        cachedUserProfile = null
        profileCacheTime = 0L
        
        cachedLocation = null
        locationCacheTime = 0L
        
        cachedContractors = null
        contractorsCacheTime = 0L
        
        cachedProfilePhotoUrl = null
    }
    
    /**
     * Alias for clearAllCaches (for consistency with other cache managers)
     */
    fun clearAll() = clearAllCaches()
    
    // === Profile Photo URL Cache (Instant Display) ===
    
    /**
     * Get cached profile photo URL for instant display
     */
    fun getCachedProfilePhotoUrl(): String? = cachedProfilePhotoUrl
    
    /**
     * Cache profile photo URL (call after profile load)
     */
    fun cacheProfilePhotoUrl(url: String?) {
        cachedProfilePhotoUrl = url
    }
    
    /**
     * Check if profile is cached and valid
     */
    fun hasValidProfileCache(): Boolean {
        return cachedUserProfile != null && 
               System.currentTimeMillis() - profileCacheTime <= PROFILE_TTL
    }
    
    /**
     * Check if location is cached and valid
     */
    fun hasValidLocationCache(): Boolean {
        return cachedLocation != null && 
               System.currentTimeMillis() - locationCacheTime <= LOCATION_TTL
    }
}
