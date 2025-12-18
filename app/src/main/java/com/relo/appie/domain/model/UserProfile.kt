package com.relo.appie.domain.model

data class UserProfile(
    val id: String,
    val name: String,
    val email: String,
    val phone: String = "",
    val profilePhoto: String = "",
    val avatarUrl: String? = null,
    val createdAt: String
)
