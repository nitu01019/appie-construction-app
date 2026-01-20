package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * DailyAccounting - Stores daily expense and income totals
 * Enables voice-based quick accounting
 * @Immutable - Compose stability optimization for dashboard
 */
@Immutable
data class DailyAccounting(
    val id: String = "",
    val userId: String = "",
    val date: String = "",  // Format: "yyyy-MM-dd"
    val totalExpenses: Double = 0.0,
    val totalIncome: Double = 0.0,
    val expenseEntries: List<AccountingEntry> = emptyList(),
    val incomeEntries: List<AccountingEntry> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val netProfit: Double
        get() = totalIncome - totalExpenses
}

/**
 * Individual accounting entry with amount and timestamp
 * @Immutable - Compose stability optimization
 */
@Immutable
data class AccountingEntry(
    val amount: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis(),
    val source: String = "voice"  // "voice" or "manual"
)

/**
 * Monthly accounting summary
 * @Immutable - Compose stability optimization
 */
@Immutable
data class MonthlyAccounting(
    val month: Int = 0,
    val year: Int = 0,
    val totalExpenses: Double = 0.0,
    val totalIncome: Double = 0.0,
    val daysWithData: Int = 0
) {
    val netProfit: Double
        get() = totalIncome - totalExpenses
}
