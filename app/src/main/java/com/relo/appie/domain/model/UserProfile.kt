package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable

/**
 * User profile data - marked @Immutable for Compose stability
 * This prevents unnecessary recompositions when UserProfile is passed to Composables
 */
@Immutable
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val profilePhoto: String = "",
    val avatarUrl: String? = null,
    val role: String = "contractor", // Changed to String for Firestore compatibility
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val location: Any? = null, // Changed to Any? to handle String vs Object mismatch
    val createdAt: Long = System.currentTimeMillis()
) {
    // Helper to get Enum from String (case insensitive)
    val roleType: UserType
        get() = try {
            UserType.valueOf(role.uppercase())
        } catch (e: Exception) {
            UserType.CONTRACTOR
        }

    // Helper to get consistent Location object
    val locationObj: Location
        get() {
            return try {
                when (location) {
                    is Map<*, *> -> {
                        Location(
                            latitude = (location["latitude"] as? Double) ?: 0.0,
                            longitude = (location["longitude"] as? Double) ?: 0.0,
                            city = (location["city"] as? String) ?: "",
                            area = (location["area"] as? String) ?: ""
                        )
                    }
                    is String -> Location(city = location) // Fallback if just a string
                    else -> Location()
                }
            } catch (e: Exception) {
                Location()
            }
        }
}

enum class ThemePreference {
    LIGHT,
    DARK,
    SYSTEM
}

