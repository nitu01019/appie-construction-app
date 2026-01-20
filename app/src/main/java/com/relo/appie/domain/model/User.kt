package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * User model representing contractor/user profile
 * As per PRD Section: User Authentication
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@Immutable
data class User(
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val businessName: String = "",
    val profilePhoto: String = "",
    val gstNumber: String = "",
    val address: String = "",
    val bankDetails: BankDetails? = null,
    val companyLogo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val lastLogin: Timestamp? = null
)

@Immutable
data class BankDetails(
    val accountNumber: String = "",
    val ifscCode: String = "",
    val bankName: String = "",
    val accountHolderName: String = ""
)
