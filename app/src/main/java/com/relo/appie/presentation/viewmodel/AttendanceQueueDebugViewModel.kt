package com.relo.appie.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.attendance.AttendanceQueueManager
import com.relo.appie.data.local.dao.AttendanceQueueDao
import com.relo.appie.data.local.dao.QueueStats
import com.relo.appie.data.local.entity.AttendanceQueueEntity
import com.relo.appie.data.local.entity.AttendanceType
import com.relo.appie.data.local.entity.QueueStatus
import com.relo.appie.data.network.NetworkConnectivityObserver
import com.relo.appie.data.network.NetworkType
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ATTENDANCE QUEUE DEBUG VIEW MODEL
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Provides real-time queue statistics and control for debugging purposes.
 * 
 * Features:
 * - Live queue statistics (pending, processing, synced, failed)
 * - List of all queue items with details
 * - Network connectivity status
 * - Manual sync trigger
 * - Queue cleanup controls
 * 
 * Backend devs: Use this screen during development to monitor the queue.
 * Access via Settings → Debug → Attendance Queue (or shake device if enabled)
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@HiltViewModel
class AttendanceQueueDebugViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val attendanceQueueDao: AttendanceQueueDao,
    private val queueManager: AttendanceQueueManager,
    private val networkObserver: NetworkConnectivityObserver
) : ViewModel() {
    
    companion object {
        private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        private val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
        
        // Test worker names for simulation
        private val TEST_WORKER_NAMES = listOf(
            "Rajesh Kumar", "Amit Sharma", "Suresh Patel", "Vijay Singh", "Ravi Verma",
            "Prakash Gupta", "Sanjay Yadav", "Manoj Tiwari", "Deepak Mishra", "Anil Chauhan"
        )
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // STATE
    // ═══════════════════════════════════════════════════════════════════════════

    private val _uiState = MutableStateFlow(QueueDebugUiState())
    val uiState: StateFlow<QueueDebugUiState> = _uiState.asStateFlow()

    // Network state from observer
    val isConnected: StateFlow<Boolean> = networkObserver.isConnected
    val networkType: StateFlow<NetworkType> = networkObserver.networkType

    // Processing state from queue manager
    val isProcessing: StateFlow<Boolean> = queueManager.isProcessing
    val pendingCount: StateFlow<Int> = queueManager.pendingCount

    init {
        loadQueueData()
        observePendingItems()
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // PUBLIC ACTIONS
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Refresh all queue data
     */
    fun refresh() {
        loadQueueData()
    }

    /**
     * Force sync all pending items
     */
    fun forceSyncNow() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true)
            try {
                queueManager.forceSyncPending()
                loadQueueData()
            } finally {
                _uiState.value = _uiState.value.copy(isSyncing = false)
            }
        }
    }

    /**
     * Clear all synced items from queue
     */
    fun clearSyncedItems() {
        viewModelScope.launch {
            attendanceQueueDao.deleteAllSynced()
            loadQueueData()
        }
    }

    /**
     * Reset failed items to pending for retry
     */
    fun retryFailedItems() {
        viewModelScope.launch {
            attendanceQueueDao.resetFailedForRetry(maxRetries = 10)
            queueManager.forceSyncPending()
            loadQueueData()
        }
    }

    /**
     * Clear entire queue (use with caution!)
     */
    fun clearAllItems() {
        viewModelScope.launch {
            attendanceQueueDao.clearAll()
            loadQueueData()
        }
    }

    /**
     * Get items by status
     */
    fun filterByStatus(status: QueueStatus?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                selectedFilter = status,
                isLoading = true
            )
            
            val items = if (status == null) {
                // Get all items
                val pending = attendanceQueueDao.getByStatus(QueueStatus.PENDING)
                val processing = attendanceQueueDao.getByStatus(QueueStatus.PROCESSING)
                val synced = attendanceQueueDao.getByStatus(QueueStatus.SYNCED)
                val failed = attendanceQueueDao.getByStatus(QueueStatus.FAILED)
                pending + processing + synced + failed
            } else {
                attendanceQueueDao.getByStatus(status)
            }
            
            _uiState.value = _uiState.value.copy(
                queueItems = items.sortedByDescending { it.createdAt },
                isLoading = false
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    private fun loadQueueData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            try {
                val stats = attendanceQueueDao.getQueueStats()
                val allItems = mutableListOf<AttendanceQueueEntity>()
                
                // Collect all items
                allItems.addAll(attendanceQueueDao.getByStatus(QueueStatus.PENDING))
                allItems.addAll(attendanceQueueDao.getByStatus(QueueStatus.PROCESSING))
                allItems.addAll(attendanceQueueDao.getByStatus(QueueStatus.SYNCED))
                allItems.addAll(attendanceQueueDao.getByStatus(QueueStatus.FAILED))
                
                _uiState.value = _uiState.value.copy(
                    stats = stats,
                    queueItems = allItems.sortedByDescending { it.createdAt },
                    isLoading = false,
                    error = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message
                )
            }
        }
    }

    private fun observePendingItems() {
        viewModelScope.launch {
            attendanceQueueDao.observePendingItems().collect { _ ->
                // Auto-refresh when pending items change
                loadQueueData()
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // DEBUG FEATURES - Export & Simulate
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Export all queue data to JSON file
     * Returns the file path on success, null on failure
     */
    fun exportQueueData(): String? {
        return try {
            val items = _uiState.value.queueItems
            val stats = _uiState.value.stats
            
            val jsonObject = JSONObject().apply {
                put("exportedAt", System.currentTimeMillis())
                put("exportedAtFormatted", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()))
                
                // Stats
                put("stats", JSONObject().apply {
                    put("pending", stats.pending)
                    put("processing", stats.processing)
                    put("synced", stats.synced)
                    put("failed", stats.failed)
                    put("total", stats.pending + stats.processing + stats.synced + stats.failed)
                })
                
                // Items
                val itemsArray = JSONArray()
                items.forEach { item ->
                    itemsArray.put(JSONObject().apply {
                        put("queueId", item.queueId)
                        put("type", item.type.name)
                        put("status", item.status.name)
                        put("companionId", item.companionId)
                        put("companionName", item.companionName)
                        put("contractorId", item.contractorId)
                        put("dateString", item.dateString)
                        put("formattedTime", item.formattedTime)
                        put("timestamp", item.timestamp)
                        put("latitude", item.latitude)
                        put("longitude", item.longitude)
                        put("address", item.address)
                        put("dailyWage", item.dailyWage)
                        put("hoursWorked", item.hoursWorked)
                        put("todayEarnings", item.todayEarnings)
                        put("classification", item.classification)
                        put("retryCount", item.retryCount)
                        put("lastError", item.lastError ?: "")
                        put("createdAt", item.createdAt)
                        put("processedAt", item.processedAt ?: 0)
                        put("firestoreAttendanceId", item.firestoreAttendanceId ?: "")
                        put("firestoreNotificationId", item.firestoreNotificationId ?: "")
                    })
                }
                put("items", itemsArray)
            }
            
            // Write to file
            val fileName = "queue_export_${System.currentTimeMillis()}.json"
            val file = File(context.getExternalFilesDir(null), fileName)
            file.writeText(jsonObject.toString(2))
            
            file.absolutePath
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(error = "Export failed: ${e.message}")
            null
        }
    }

    /**
     * Simulate queue entries for testing
     * Creates test check-in/check-out entries with various statuses
     * 
     * @param count Number of entries to create
     * @param includeAllStatuses Whether to create entries with all status types
     */
    fun simulateQueueEntries(count: Int = 10, includeAllStatuses: Boolean = true) {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true)
                
                val now = System.currentTimeMillis()
                val today = dateFormat.format(Date(now))
                val statuses = if (includeAllStatuses) {
                    listOf(QueueStatus.PENDING, QueueStatus.PROCESSING, QueueStatus.SYNCED, QueueStatus.FAILED)
                } else {
                    listOf(QueueStatus.PENDING)
                }
                
                repeat(count) { index ->
                    val workerId = "test_worker_${UUID.randomUUID().toString().take(8)}"
                    val workerName = TEST_WORKER_NAMES[index % TEST_WORKER_NAMES.size]
                    val isCheckIn = index % 2 == 0
                    val type = if (isCheckIn) AttendanceType.CHECK_IN else AttendanceType.CHECK_OUT
                    val status = statuses[index % statuses.size]
                    val timestamp = now - (index * 60 * 1000) // Each entry 1 minute apart
                    
                    // Simulate location around Delhi
                    val latitude = 28.6139 + (Math.random() - 0.5) * 0.1
                    val longitude = 77.2090 + (Math.random() - 0.5) * 0.1
                    
                    val entity = AttendanceQueueEntity(
                        queueId = "${workerId}_${today}_${type.name}",
                        type = type,
                        companionId = workerId,
                        companionName = workerName,
                        contractorId = "test_contractor_123",
                        dailyWage = listOf(400.0, 500.0, 600.0, 750.0)[index % 4],
                        phone = "98765${(10000 + index).toString().takeLast(5)}",
                        latitude = latitude,
                        longitude = longitude,
                        address = "Test Location ${index + 1}, Delhi, India",
                        localPhotoUri = "/test/photo_${index}.jpg",
                        timestamp = timestamp,
                        dateString = today,
                        formattedTime = timeFormat.format(Date(timestamp)),
                        checkInTime = if (!isCheckIn) timestamp - (8 * 60 * 60 * 1000) else 0L,
                        hoursWorked = if (!isCheckIn) 8.0 + (Math.random() * 2) else 0.0,
                        todayEarnings = if (!isCheckIn) listOf(400.0, 500.0, 600.0, 750.0)[index % 4] else 0.0,
                        classification = if (!isCheckIn) listOf("FULL_DAY", "HALF_DAY")[index % 2] else "",
                        status = status,
                        retryCount = if (status == QueueStatus.FAILED) (1..4).random() else 0,
                        lastError = if (status == QueueStatus.FAILED) "Simulated network error" else null,
                        createdAt = timestamp,
                        processedAt = if (status == QueueStatus.SYNCED) timestamp + 5000 else null,
                        firestoreAttendanceId = if (status == QueueStatus.SYNCED) "sim_att_${UUID.randomUUID().toString().take(8)}" else null,
                        firestoreNotificationId = if (status == QueueStatus.SYNCED) "sim_notif_${UUID.randomUUID().toString().take(8)}" else null
                    )
                    
                    attendanceQueueDao.insert(entity)
                }
                
                loadQueueData()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Simulation failed: ${e.message}"
                )
            }
        }
    }

    /**
     * Get export file path for sharing
     */
    fun getExportDirectory(): File? {
        return context.getExternalFilesDir(null)
    }
}

/**
 * UI State for the debug screen
 */
data class QueueDebugUiState(
    val isLoading: Boolean = false,
    val isSyncing: Boolean = false,
    val stats: QueueStats = QueueStats(0, 0, 0, 0),
    val queueItems: List<AttendanceQueueEntity> = emptyList(),
    val selectedFilter: QueueStatus? = null,
    val error: String? = null
)
