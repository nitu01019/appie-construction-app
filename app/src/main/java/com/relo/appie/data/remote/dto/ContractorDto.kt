package com.relo.appie.data.remote.dto

import com.relo.appie.domain.model.Contractor
import com.google.firebase.firestore.PropertyName

/**
 * ContractorDto - Data Transfer Object for Firestore
 * 
 * Phone number is stored as contact info only - NO OTP verification required.
 */
data class ContractorDto(
    @PropertyName("uid")
    val uid: String = "",

    @PropertyName("contractorId")
    val contractorId: String = "",

    @PropertyName("name")
    val name: String = "",

    @PropertyName("email")
    val email: String = "",

    @PropertyName("phone")
    val phone: String = "",

    @PropertyName("role")
    val role: String = "contractor",

    @PropertyName("profilePhoto")
    val profilePhoto: String = "",

    @PropertyName("createdAt")
    val createdAt: Long = 0L,

    @PropertyName("updatedAt")
    val updatedAt: Long = 0L
)

fun ContractorDto.toContractor(): Contractor {
    return Contractor(
        uid = uid,
        contractorId = contractorId,
        name = name,
        email = email,
        phone = phone,
        role = role,
        profilePhoto = profilePhoto,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

fun Contractor.toDto(): ContractorDto {
    return ContractorDto(
        uid = uid,
        contractorId = contractorId,
        name = name,
        email = email,
        phone = phone,
        role = role,
        profilePhoto = profilePhoto,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
