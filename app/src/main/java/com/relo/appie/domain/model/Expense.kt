package com.relo.appie.domain.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Expense model - Simplified for contractor use
 */
data class Expense(
    val expenseId: String = "",
    val userId: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val category: ExpenseCategory = ExpenseCategory.MISCELLANEOUS,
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

/**
 * Expense categories for contractor projects
 */
enum class ExpenseCategory {
    CEMENT,           // Cement
    IRON,             // Iron/Steel
    SAND,             // Sand  
    WORKER_WAGES,     // Worker Wages
    TRANSPORT,        // Truck/Tractor/Transport
    MISCELLANEOUS     // Miscellaneous
}

enum class PaymentMethod {
    CASH,
    BANK_TRANSFER,
    UPI,
    CHEQUE
}

/**
 * Helper to get display name for expense category
 */
fun ExpenseCategory.displayName(): String {
    return when (this) {
        ExpenseCategory.CEMENT -> "Cement"
        ExpenseCategory.IRON -> "Iron/Steel"
        ExpenseCategory.SAND -> "Sand"
        ExpenseCategory.WORKER_WAGES -> "Worker Wages"
        ExpenseCategory.TRANSPORT -> "Transport"
        ExpenseCategory.MISCELLANEOUS -> "Miscellaneous"
    }
}

/**
 * Helper to get Material icon for expense category
 */
fun ExpenseCategory.icon(): ImageVector {
    return when (this) {
        ExpenseCategory.CEMENT -> Icons.Default.Warehouse
        ExpenseCategory.IRON -> Icons.Default.Construction
        ExpenseCategory.SAND -> Icons.Default.Terrain
        ExpenseCategory.WORKER_WAGES -> Icons.Default.Person
        ExpenseCategory.TRANSPORT -> Icons.Default.LocalShipping
        ExpenseCategory.MISCELLANEOUS -> Icons.Default.MoreHoriz
    }
}
