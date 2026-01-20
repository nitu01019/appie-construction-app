package com.relo.appie.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// Definition of the DataStore
private val Context.attendanceDataStore: DataStore<Preferences> by preferencesDataStore(name = "attendance_prefs")

@Singleton
class AttendancePreferences @Inject constructor(
    private val context: Context
) {
    /**
     * Per-Worker Keys: Each worker has their own state stored separately.
     * Format: "{workerId}_{key}"
     */
    private fun statusKey(workerId: String) = stringPreferencesKey("${workerId}_status")
    private fun checkInTimeKey(workerId: String) = longPreferencesKey("${workerId}_checkin")
    private fun checkOutTimeKey(workerId: String) = longPreferencesKey("${workerId}_checkout")
    private fun dateKey(workerId: String) = stringPreferencesKey("${workerId}_date")

    // Data class to hold the full state
    data class LocalAttendanceState(
        val status: String = "NOT_STARTED",
        val checkInTime: Long = 0L,
        val checkOutTime: Long = 0L,
        val dateString: String = "",
        val workerId: String = ""
    )

    /**
     * Get the current local attendance state as a Flow FOR A SPECIFIC WORKER
     */
    fun attendanceStateForWorker(workerId: String): Flow<LocalAttendanceState> = 
        context.attendanceDataStore.data.map { prefs ->
            LocalAttendanceState(
                status = prefs[statusKey(workerId)] ?: "NOT_STARTED",
                checkInTime = prefs[checkInTimeKey(workerId)] ?: 0L,
                checkOutTime = prefs[checkOutTimeKey(workerId)] ?: 0L,
                dateString = prefs[dateKey(workerId)] ?: "",
                workerId = workerId
            )
        }

    /**
     * Get state synchronously for a specific worker (for one-shot checks)
     */
    suspend fun getAttendanceState(workerId: String): LocalAttendanceState {
        val prefs = context.attendanceDataStore.data.first()
        return LocalAttendanceState(
            status = prefs[statusKey(workerId)] ?: "NOT_STARTED",
            checkInTime = prefs[checkInTimeKey(workerId)] ?: 0L,
            checkOutTime = prefs[checkOutTimeKey(workerId)] ?: 0L,
            dateString = prefs[dateKey(workerId)] ?: "",
            workerId = workerId
        )
    }

    /**
     * Save Check-In State FOR A SPECIFIC WORKER
     */
    suspend fun setCheckIn(workerId: String, timestamp: Long, dateString: String) {
        context.attendanceDataStore.edit { prefs ->
            prefs[statusKey(workerId)] = "CHECKED_IN"
            prefs[checkInTimeKey(workerId)] = timestamp
            prefs[dateKey(workerId)] = dateString
            // Reset checkout time just in case
            prefs.remove(checkOutTimeKey(workerId))
        }
        android.util.Log.d("AttendancePrefs", "💾 Saved CHECKED_IN for worker=$workerId, date=$dateString")
    }

    /**
     * Save Check-Out State FOR A SPECIFIC WORKER
     */
    suspend fun setCheckOut(workerId: String, timestamp: Long, dateString: String) {
        context.attendanceDataStore.edit { prefs ->
            prefs[statusKey(workerId)] = "CHECKED_OUT"
            prefs[checkOutTimeKey(workerId)] = timestamp
            prefs[dateKey(workerId)] = dateString
        }
        android.util.Log.d("AttendancePrefs", "💾 Saved CHECKED_OUT for worker=$workerId, date=$dateString")
    }

    /**
     * Clear State FOR A SPECIFIC WORKER (New Day or Logout)
     */
    suspend fun clearState(workerId: String) {
        context.attendanceDataStore.edit { prefs ->
            prefs.remove(statusKey(workerId))
            prefs.remove(checkInTimeKey(workerId))
            prefs.remove(checkOutTimeKey(workerId))
            prefs.remove(dateKey(workerId))
        }
        android.util.Log.d("AttendancePrefs", "🧹 Cleared state for worker=$workerId")
    }
    
    /**
     * Clear ALL attendance preferences (on logout)
     */
    suspend fun clearAll() {
        context.attendanceDataStore.edit { prefs ->
            prefs.clear()
        }
        android.util.Log.d("AttendancePrefs", "🧹 Cleared ALL attendance preferences")
    }
}

