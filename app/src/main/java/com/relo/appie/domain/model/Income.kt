package com.relo.appie.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Income model as per PRD Feature 6: Income Management
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
data class Income(
    val incomeId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val source: IncomeSource = IncomeSource.PROJECT_PAYMENT,
    val amount: Double = 0.0,
    @ServerTimestamp val date: Timestamp? = null,
    val clientName: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val referenceNumber: String = "",
    val proofPhoto: String = "",
    val description: String = "",
    val invoiceGenerated: Boolean = false,
    val invoiceNumber: String = "",
    val invoiceUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class IncomeSource {
    PROJECT_PAYMENT,
    ADVANCE_PAYMENT,
    LOAN_RECEIVED,
    OTHER_INCOME
}
