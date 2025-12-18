package com.relo.appie.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Expense model as per PRD Feature 5: Expense Management
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
data class Expense(
    val expenseId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val category: ExpenseCategory = ExpenseCategory.MATERIALS,
    val subcategory: String = "",
    val amount: Double = 0.0,
    @ServerTimestamp val date: Timestamp? = null,
    val vendorName: String = "",
    val description: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val receiptPhoto: String = "",
    val invoiceNumber: String = "",
    val isRecurring: Boolean = false,
    val recurringPeriod: String = "",
    val tags: List<String> = emptyList(),
    val location: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ExpenseCategory {
    MATERIALS,          // 🧱 Materials
    LABOR_WAGES,        // 👷 Labor Wages
    EQUIPMENT,          // 🏗️ Equipment/Machinery
    TRANSPORTATION,     // 🚚 Transportation
    FOOD,               // 🍽️ Food/Refreshments
    UTILITIES,          // 💡 Utilities
    ADMINISTRATIVE,     // 📋 Administrative
    TOOLS,              // 🔨 Tools Purchase
    SAFETY_EQUIPMENT,   // 🦺 Safety Equipment
    MISCELLANEOUS       // 📦 Miscellaneous
}

enum class PaymentMethod {
    CASH,
    BANK_TRANSFER,
    UPI,
    CHEQUE
}
