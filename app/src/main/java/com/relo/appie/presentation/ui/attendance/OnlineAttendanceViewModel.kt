package com.relo.appie.presentation.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.relo.appie.domain.model.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/**
 * Data class for Companion attendance display
 */
data class CompanionAttendanceData(
    val companionId: String = "",
    val name: String = "",
    val attendanceStatus: String = "NOT_MARKED",
    val checkInTime: String? = null,
    val checkOutTime: String? = null,
    val photoUrl: String? = null,
    val checkInPhotoUrl: String? = null,
    val checkOutPhotoUrl: String? = null
)

/**
 * Data class for attendance notifications
 */
data class AttendanceNotification(
    val id: String = "",
    val companionName: String = "",
    val action: String = "",
    val time: String = "",
    val photoUrl: String? = null
)

/**
 * ViewModel for Online Attendance Dashboard
 * Uses Firestore listeners for real-time updates
 */
@HiltViewModel
class OnlineAttendanceViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _companionsState = MutableStateFlow<UiState<List<CompanionAttendanceData>>>(UiState.Loading)
    val companionsState: StateFlow<UiState<List<CompanionAttendanceData>>> = _companionsState.asStateFlow()
    
    private val _notificationsState = MutableStateFlow<UiState<List<AttendanceNotification>>>(UiState.Empty)
    val notificationsState: StateFlow<UiState<List<AttendanceNotification>>> = _notificationsState.asStateFlow()
    
    private var workersListener: ListenerRegistration? = null
    private var attendanceListener: ListenerRegistration? = null
    private var notificationsListener: ListenerRegistration? = null
    
    private val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
    
    init {
        loadCompanionsWithAttendance()
        loadNotifications()
    }
    
    /**
     * Load companions and their attendance status with real-time listener
     */
    private fun loadCompanionsWithAttendance() {
        val userId = auth.currentUser?.uid ?: return
        
        android.util.Log.d("OnlineAttendanceVM", "Loading companions for contractor: $userId")
        
        // Listen to workers collection
        workersListener = firestore.collection("workers")
            .whereEqualTo("contractorId", userId)
            .addSnapshotListener { workersSnapshot, error ->
                if (error != null) {
                    android.util.Log.e("OnlineAttendanceVM", "Error loading workers: ${error.message}")
                    _companionsState.value = UiState.Error(error.message ?: "Error loading companions")
                    return@addSnapshotListener
                }
                
                val workers = workersSnapshot?.documents?.mapNotNull { doc ->
                    val workerId = doc.getString("workerId")?.takeIf { it.isNotBlank() } ?: doc.id
                    val name = doc.getString("name") ?: "Unknown"
                    
                    // Skip if ID is still empty or blank
                    if (workerId.isBlank()) return@mapNotNull null
                    
                    CompanionAttendanceData(
                        companionId = workerId,
                        name = name,
                        attendanceStatus = "NOT_MARKED"
                    )
                } ?: emptyList()
                
                android.util.Log.d("OnlineAttendanceVM", "Loaded ${workers.size} workers")
                
                // Now get today's attendance for these workers
                loadTodayAttendance(workers)
            }
    }
    
    /**
     * Load today's attendance and merge with companions
     */
    private fun loadTodayAttendance(workers: List<CompanionAttendanceData>) {
        val workerIds = workers.map { it.companionId }
        if (workerIds.isEmpty()) {
            _companionsState.value = UiState.Success(workers)
            return
        }
        
        val userId = auth.currentUser?.uid ?: return
        
        attendanceListener?.remove()
        // Query attendance by contractorId AND dateString for accurate results
        attendanceListener = firestore.collection("attendance")
            .whereEqualTo("contractorId", userId)
            .whereEqualTo("dateString", today)
            .addSnapshotListener { attendanceSnapshot, error ->
                if (error != null) {
                    android.util.Log.e("OnlineAttendanceVM", "Error loading attendance: ${error.message}")
                    _companionsState.value = UiState.Success(workers)
                    return@addSnapshotListener
                }
                
                val attendanceMap = mutableMapOf<String, Map<String, Any?>>()
                attendanceSnapshot?.documents?.forEach { doc ->
                    val workerId = doc.getString("workerId") ?: return@forEach
                    val status = doc.getString("status") ?: "NOT_MARKED"
                    val attendanceType = doc.getString("attendanceType")
                    // Use attendanceType (FULL_DAY/HALF_DAY/ABSENT) if available, else use status
                    val displayStatus = when {
                        attendanceType == "FULL_DAY" -> "FULL_DAY"
                        attendanceType == "HALF_DAY" -> "HALF_DAY"
                        attendanceType == "ABSENT" -> "ABSENT"
                        status == "CHECKED_OUT" -> "CHECKED_OUT"
                        status == "CHECKED_IN" -> "CHECKED_IN"
                        else -> "NOT_MARKED"
                    }
                    attendanceMap[workerId] = mapOf(
                        "status" to displayStatus,
                        "checkInTime" to doc.getTimestamp("checkInTime"),
                        "checkOutTime" to doc.getTimestamp("checkOutTime"),
                        "photoUrl" to doc.getString("photoUrl"),
                        "checkInPhotoUrl" to doc.getString("checkInPhotoUrl"),
                        "checkOutPhotoUrl" to doc.getString("checkOutPhotoUrl")
                    )
                }
                
                android.util.Log.d("OnlineAttendanceVM", "Attendance records for today: ${attendanceMap.size}")
                android.util.Log.d("OnlineAttendanceVM", "Attendance workerIds: ${attendanceMap.keys}")
                android.util.Log.d("OnlineAttendanceVM", "Workers companionIds: ${workerIds}")
                
                // Merge workers with attendance
                val mergedData = workers.map { worker ->
                    val attendance = attendanceMap[worker.companionId]
                    if (attendance != null) {
                        val checkInTimestamp = attendance["checkInTime"] as? com.google.firebase.Timestamp
                        val checkOutTimestamp = attendance["checkOutTime"] as? com.google.firebase.Timestamp
                        
                        worker.copy(
                            attendanceStatus = (attendance["status"] as? String) ?: "NOT_MARKED",
                            checkInTime = checkInTimestamp?.toDate()?.let { timeFormat.format(it) },
                            checkOutTime = checkOutTimestamp?.toDate()?.let { timeFormat.format(it) },
                            photoUrl = attendance["photoUrl"] as? String,
                            checkInPhotoUrl = attendance["checkInPhotoUrl"] as? String,
                            checkOutPhotoUrl = attendance["checkOutPhotoUrl"] as? String
                        )
                    } else {
                        worker
                    }
                }
                
                _companionsState.value = UiState.Success(mergedData)
                android.util.Log.d("OnlineAttendanceVM", "Merged data: ${mergedData.map { "${it.name}:${it.attendanceStatus}" }}")
            }
    }
    
    /**
     * Load attendance notifications for this contractor
     */
    private fun loadNotifications() {
        val userId = auth.currentUser?.uid ?: return
        
        notificationsListener = firestore.collection("users")
            .document(userId)
            .collection("notifications")
            .whereIn("type", listOf("CHECKIN", "CHECKOUT", "ATTENDANCE"))
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("OnlineAttendanceVM", "Error loading notifications: ${error.message}")
                    return@addSnapshotListener
                }
                
                val notifications = snapshot?.documents?.mapNotNull { doc ->
                    val payload = doc.get("actionPayload") as? Map<*, *>
                    val timestamp = doc.getTimestamp("timestamp")
                    
                    val companionName = payload?.get("companionName") as? String 
                        ?: doc.getString("title")?.substringAfter(": ") 
                        ?: "Companion"
                    
                    val type = doc.getString("type") ?: ""
                    val action = when {
                        type == "CHECKIN" -> "checked in"
                        type == "CHECKOUT" -> "checked out"
                        else -> "marked attendance"
                    }
                    
                    AttendanceNotification(
                        id = doc.id,
                        companionName = companionName,
                        action = action,
                        time = timestamp?.toDate()?.let { timeFormat.format(it) } ?: "",
                        photoUrl = payload?.get("photoUrl") as? String
                    )
                } ?: emptyList()
                
                _notificationsState.value = if (notifications.isEmpty()) {
                    UiState.Empty
                } else {
                    UiState.Success(notifications)
                }
                
                android.util.Log.d("OnlineAttendanceVM", "Loaded ${notifications.size} notifications")
            }
    }
    
    fun refresh() {
        _companionsState.value = UiState.Loading
        loadCompanionsWithAttendance()
        loadNotifications()
    }
    
    override fun onCleared() {
        workersListener?.remove()
        attendanceListener?.remove()
        notificationsListener?.remove()
        super.onCleared()
    }
}
