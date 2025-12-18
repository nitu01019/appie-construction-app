package com.relo.appie.util

import java.text.SimpleDateFormat
import java.util.*

object DateUtils {
    
    private const val DEFAULT_DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss"
    private const val DISPLAY_DATE_FORMAT = "MMM dd, yyyy"
    private const val DISPLAY_TIME_FORMAT = "hh:mm a"
    
    fun formatDate(dateString: String, inputFormat: String = DEFAULT_DATE_FORMAT): String {
        return try {
            val inputFormatter = SimpleDateFormat(inputFormat, Locale.getDefault())
            val date = inputFormatter.parse(dateString)
            val outputFormatter = SimpleDateFormat(DISPLAY_DATE_FORMAT, Locale.getDefault())
            date?.let { outputFormatter.format(it) } ?: dateString
        } catch (e: Exception) {
            dateString
        }
    }
    
    fun formatDateTime(dateString: String, inputFormat: String = DEFAULT_DATE_FORMAT): String {
        return try {
            val inputFormatter = SimpleDateFormat(inputFormat, Locale.getDefault())
            val date = inputFormatter.parse(dateString)
            val outputFormatter = SimpleDateFormat("$DISPLAY_DATE_FORMAT $DISPLAY_TIME_FORMAT", Locale.getDefault())
            date?.let { outputFormatter.format(it) } ?: dateString
        } catch (e: Exception) {
            dateString
        }
    }
    
    fun getRelativeTime(dateString: String, inputFormat: String = DEFAULT_DATE_FORMAT): String {
        return try {
            val inputFormatter = SimpleDateFormat(inputFormat, Locale.getDefault())
            val date = inputFormatter.parse(dateString) ?: return dateString
            val now = Date()
            val diff = now.time - date.time
            
            val seconds = diff / 1000
            val minutes = seconds / 60
            val hours = minutes / 60
            val days = hours / 24
            
            when {
                seconds < 60 -> "Just now"
                minutes < 60 -> "$minutes minutes ago"
                hours < 24 -> "$hours hours ago"
                days < 7 -> "$days days ago"
                else -> formatDate(dateString, inputFormat)
            }
        } catch (e: Exception) {
            dateString
        }
    }
}
