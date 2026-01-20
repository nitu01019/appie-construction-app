package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Income model as per PRD Feature 6: Income Management
 * @Immutable - Compose stability optimization for income lists
 * 
 * Tracks cash/payments received from clients for construction projects.
 * Includes full date/time tracking with day of week for comprehensive reporting.
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@Immutable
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
    
    // Enhanced date/time tracking fields
    val dayOfWeek: String = "",       // e.g., "Monday", "Tuesday"
    val dayOfWeekHindi: String = "",  // e.g., "सोमवार", "मंगलवार"
    val dateFormatted: String = "",   // e.g., "14 Jan 2026"
    val timeFormatted: String = "",   // e.g., "10:30 AM"
    val monthYear: String = "",       // e.g., "January 2026" - for grouping
    
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        /**
         * Create an Income entry with auto-populated date/time fields
         */
        fun createWithCurrentDateTime(
            userId: String,
            projectId: String,
            projectName: String,
            source: IncomeSource,
            amount: Double,
            clientName: String,
            paymentMethod: PaymentMethod,
            description: String,
            referenceNumber: String = "",
            proofPhoto: String = ""
        ): Income {
            val now = Date()
            val calendar = Calendar.getInstance().apply { time = now }
            
            // Day of week in English
            val dayFormat = SimpleDateFormat("EEEE", Locale.ENGLISH)
            val dayOfWeek = dayFormat.format(now)
            
            // Day of week in Hindi
            val dayOfWeekHindi = when (calendar.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> "रविवार"
                Calendar.MONDAY -> "सोमवार"
                Calendar.TUESDAY -> "मंगलवार"
                Calendar.WEDNESDAY -> "बुधवार"
                Calendar.THURSDAY -> "गुरुवार"
                Calendar.FRIDAY -> "शुक्रवार"
                Calendar.SATURDAY -> "शनिवार"
                else -> ""
            }
            
            // Formatted date
            val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
            val dateFormatted = dateFormat.format(now)
            
            // Formatted time
            val timeFormat = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
            val timeFormatted = timeFormat.format(now)
            
            // Month-Year for grouping
            val monthYearFormat = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH)
            val monthYear = monthYearFormat.format(now)
            
            return Income(
                userId = userId,
                projectId = projectId,
                projectName = projectName,
                source = source,
                amount = amount,
                clientName = clientName,
                paymentMethod = paymentMethod,
                description = description,
                referenceNumber = referenceNumber,
                proofPhoto = proofPhoto,
                dayOfWeek = dayOfWeek,
                dayOfWeekHindi = dayOfWeekHindi,
                dateFormatted = dateFormatted,
                timeFormatted = timeFormatted,
                monthYear = monthYear
            )
        }
    }
}

enum class IncomeSource {
    PROJECT_PAYMENT,    // Regular project payment from client
    ADVANCE_PAYMENT,    // Advance/upfront payment
    LOAN_RECEIVED,      // Loan received
    OTHER_INCOME        // Other income sources
}

/**
 * Display name for income source
 */
fun IncomeSource.displayName(): String {
    return when (this) {
        IncomeSource.PROJECT_PAYMENT -> "Project Payment"
        IncomeSource.ADVANCE_PAYMENT -> "Advance Payment"
        IncomeSource.LOAN_RECEIVED -> "Loan Received"
        IncomeSource.OTHER_INCOME -> "Other Income"
    }
}

/**
 * Hindi display name for income source
 */
fun IncomeSource.displayNameHindi(): String {
    return when (this) {
        IncomeSource.PROJECT_PAYMENT -> "प्रोजेक्ट पेमेंट"
        IncomeSource.ADVANCE_PAYMENT -> "एडवांस पेमेंट"
        IncomeSource.LOAN_RECEIVED -> "लोन"
        IncomeSource.OTHER_INCOME -> "अन्य आय"
    }
}
