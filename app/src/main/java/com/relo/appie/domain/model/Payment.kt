package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Payment model as per PRD Feature 4.4: Worker Payment Management
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@Immutable
data class Payment(
    val paymentId: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    @ServerTimestamp val paymentDate: Timestamp? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val referenceNumber: String = "",
    @ServerTimestamp val periodFrom: Timestamp? = null,
    @ServerTimestamp val periodTo: Timestamp? = null,
    val daysIncluded: Int = 0,
    val notes: String = "",
    val receiptUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
