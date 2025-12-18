package com.relo.appie.domain.model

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
}
