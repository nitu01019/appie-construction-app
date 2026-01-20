package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable

/**
 * Contractor/Manager model
 * 
 * Profile is considered complete when:
 * - name is not blank
 * - phone is not blank
 * - email is not blank (usually from login)
 * 
 * NO phone OTP verification required - phone is just stored as contact info.
 */
@Immutable
data class Contractor(
    val uid: String = "",
    val contractorId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val profilePhoto: String = "",
    val location: String = "",
    val role: String = "contractor",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    // Contractor ID is the primary identifier
    
    /**
     * Check if profile is complete.
     * Returns true if name AND phone are filled.
     */
    fun isProfileComplete(): Boolean {
        return name.isNotBlank() && phone.isNotBlank()
    }
}
