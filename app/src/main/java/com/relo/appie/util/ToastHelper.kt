package com.relo.appie.util

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/**
 * Toast Helper - Centralized toast messages for consistent UX
 */
object ToastHelper {
    
    // Success messages
    fun showSuccess(context: Context, message: String) {
        Toast.makeText(context, "✓ $message", Toast.LENGTH_SHORT).show()
    }
    
    fun showError(context: Context, message: String) {
        Toast.makeText(context, "✗ $message", Toast.LENGTH_LONG).show()
    }
    
    fun showInfo(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    
    // Specific success messages
    fun projectCreated(context: Context) = showSuccess(context, "Project created successfully!")
    fun projectUpdated(context: Context) = showSuccess(context, "Project updated!")
    fun projectDeleted(context: Context) = showSuccess(context, "Project deleted!")
    
    fun workerAdded(context: Context) = showSuccess(context, "Worker added successfully!")
    fun workerUpdated(context: Context) = showSuccess(context, "Worker updated!")
    fun workerDeleted(context: Context) = showSuccess(context, "Worker removed!")
    
    fun expenseAdded(context: Context) = showSuccess(context, "Expense added!")
    fun expenseUpdated(context: Context) = showSuccess(context, "Expense updated!")
    fun expenseDeleted(context: Context) = showSuccess(context, "Expense deleted!")
    
    fun attendanceMarked(context: Context) = showSuccess(context, "Attendance marked!")
    
    fun dataSaved(context: Context) = showSuccess(context, "Data saved!")
    fun dataLoaded(context: Context) = showInfo(context, "Data loaded from cache")
    
    fun voiceExpenseAdded(context: Context, amount: Double) = 
        showSuccess(context, "Added ₹${amount.toInt()} to expenses")
    
    fun voiceIncomeAdded(context: Context, amount: Double) = 
        showSuccess(context, "Added ₹${amount.toInt()} to income")
}

/**
 * Composable to show toast on success state
 */
@Composable
fun ShowSuccessToast(
    showToast: Boolean,
    message: String,
    onShown: () -> Unit
) {
    val context = LocalContext.current
    
    LaunchedEffect(showToast) {
        if (showToast) {
            ToastHelper.showSuccess(context, message)
            onShown()
        }
    }
}
