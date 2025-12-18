package com.relo.appie.data.remote.dto

data class RegisterRequest(
    val name: String,
    val email: String,
    val phone: String,
    val password: String,
    val profilePhoto: String? = null
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class LoginWithContractorIdRequest(
    val contractorId: String,
    val password: String
)

data class AuthResponse(
    val success: Boolean,
    val message: String,
    val contractor: ContractorDto? = null,
    val token: String? = null
)
