package com.relo.appie.domain.model.hire

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Profile for a Hirer (person/business posting job requirements)
 * Completely separate from Contractor and Worker models
 * 
 * This is part of the isolated Hire Module for role-less hiring flow.
 */
data class HireProfile(
    val hirerId: String = "",
    val name: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    
    // Location
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val city: String = "",
    val area: String = "",
    val fullAddress: String = "",
    
    // Hirer classification
    val hirerType: HirerType = HirerType.INDIVIDUAL,
    val businessName: String = "",  // For shops/businesses
    
    // Auth
    val isVerified: Boolean = false,
    val otp: String? = null,
    val otpExpiresAt: Long? = null,
    
    // Stats
    val totalRequirementsPosted: Int = 0,
    val activeRequirements: Int = 0,
    
    // Timestamps
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Type of Hirer - for context and trust, not permissions.
 * Anyone can hire: Individual, Shop owner, Contractor, Vehicle owner, Business.
 */
enum class HirerType {
    INDIVIDUAL,      // Personal hiring (home, farm, etc.)
    SHOP_OWNER,      // Shop/retail owner
    CONTRACTOR,      // Construction contractor
    VEHICLE_OWNER,   // Truck/tractor owner
    BUSINESS,        // Company/HR
    OTHER;
    
    fun displayName(): String = when (this) {
        INDIVIDUAL -> "Individual"
        SHOP_OWNER -> "Shop Owner"
        CONTRACTOR -> "Contractor"
        VEHICLE_OWNER -> "Vehicle Owner"
        BUSINESS -> "Business / Company"
        OTHER -> "Other"
    }
}
