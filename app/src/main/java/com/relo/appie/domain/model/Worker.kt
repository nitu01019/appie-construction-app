package com.relo.appie.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Worker model as per PRD Feature 4: Worker Management
 * 
 * CRITICAL: Every worker MUST have a contractorId.
 * This links the worker to the contractor who added them.
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
data class Worker(
    val workerId: String = "",
    
    // MANDATORY: The contractor who owns/added this worker
    val contractorId: String = "",
    
    // Optional: Firebase Auth userId if worker creates their own account
    val userId: String = "",
    
    val name: String = "",
    val photo: String = "",
    val phone: String = "",
    val address: String = "",
    val idProofType: IdProofType = IdProofType.AADHAR,
    val idProofNumber: String = "",
    val specialization: WorkerSpecialization = WorkerSpecialization.HELPER,
    val dailyWage: Double = 0.0,
    val paymentType: PaymentType = PaymentType.DAILY,
    val bankDetails: BankDetails? = null,
    val emergencyContact: String = "",
    @ServerTimestamp val joinDate: Timestamp? = null,
    val status: WorkerStatus = WorkerStatus.ACTIVE,
    val totalEarnings: Double = 0.0,
    val totalDaysWorked: Int = 0,
    val outstandingPayment: Double = 0.0,
    val rating: Double = 0.0,
    val otp: String? = null,
    val otpExpiresAt: Long? = null,
    val isVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class WorkerSpecialization {
    MASON,          // राजमिस्त्री
    CARPENTER,      // बढ़ई
    ELECTRICIAN,    // बिजली मिस्त्री
    PLUMBER,        // प्लंबर
    PAINTER,        // पेंटर
    HELPER,         // मजदूर
    SUPERVISOR,     // सुपरवाइजर
    DRIVER,         // ड्राइवर
    OTHER
}

enum class PaymentType {
    DAILY,
    WEEKLY,
    MONTHLY
}

enum class IdProofType {
    AADHAR,
    PAN,
    VOTER_ID,
    DRIVING_LICENSE
}

enum class WorkerStatus {
    ACTIVE,
    INACTIVE,
    TERMINATED
}
