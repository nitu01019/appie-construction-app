package com.relo.appie.domain.model

data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val profilePhoto: String = "",
    val avatarUrl: String? = null,
    val role: UserType = UserType.CONTRACTOR,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val location: Location = Location(),
    val createdAt: Long = System.currentTimeMillis()
)

enum class ThemePreference {
    LIGHT,
    DARK,
    SYSTEM
}

