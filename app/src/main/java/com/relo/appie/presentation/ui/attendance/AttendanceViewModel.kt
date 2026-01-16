package com.relo.appie.presentation.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Attendance
import com.relo.appie.domain.model.AttendanceStatus
import com.relo.appie.domain.model.DailyWorkerCount
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.AttendanceRepository
import com.relo.appie.domain.repository.DailyWorkerCountRepository
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for Attendance Management
 * Handles marking attendance with wage calculations
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@HiltViewModel
class AttendanceViewModel @Inject constructor(
    private val attendanceRepository: AttendanceRepository,
    private val dailyWorkerCountRepository: DailyWorkerCountRepository,
    private val auth: FirebaseAuth
    // Note: In a real app, I'd inject a FileStorageRepository and LocationProvider here
) : ViewModel() {

    private val _uiState = MutableStateFlow<AttendanceUiState>(AttendanceUiState.Loading)
    val uiState: StateFlow<AttendanceUiState> = _uiState.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PROJECT SELECTION STATE (For multi-project companions)
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    private val _showProjectSelection = MutableStateFlow(false)
    val showProjectSelection: StateFlow<Boolean> = _showProjectSelection.asStateFlow()
    
    private val _projectSelectionAction = MutableStateFlow(ProjectSelectionAction.CHECK_IN)
    val projectSelectionAction: StateFlow<ProjectSelectionAction> = _projectSelectionAction.asStateFlow()
    
    private val _assignedProjects = MutableStateFlow<List<SelectableProject>>(emptyList())
    val assignedProjects: StateFlow<List<SelectableProject>> = _assignedProjects.asStateFlow()
    
    // Currently selected project for this session
    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()
    
    private val _selectedProjectName = MutableStateFlow<String?>(null)
    val selectedProjectName: StateFlow<String?> = _selectedProjectName.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // DAILY WORKER COUNT STATE
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    private val _workerCountState = MutableStateFlow<WorkerCountUiState>(WorkerCountUiState.Idle)
    val workerCountState: StateFlow<WorkerCountUiState> = _workerCountState.asStateFlow()
    
    private val _showWorkerCountDialog = MutableStateFlow(false)
    val showWorkerCountDialog: StateFlow<Boolean> = _showWorkerCountDialog.asStateFlow()

    // Keep track of current worker for this device/user
    private var currentWorkerId: String? = null
    
    // Pending checkout data (saved while showing worker count dialog)
    private var pendingCheckoutData: PendingCheckoutData? = null
    
    // Pending check-in data (saved while showing project selection)
    private var pendingCheckInData: PendingCheckInData? = null

    init {
        loadTodayStatus()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // PROJECT SELECTION METHODS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Set assigned projects for this companion
     * Call this after loading from Firestore or CompanionSessionManager
     */
    fun setAssignedProjects(projects: List<Pair<String, String>>) {
        _assignedProjects.value = projects.map { (id, name) ->
            SelectableProject(
                projectId = id,
                projectName = name,
                isCurrentProject = id == _selectedProjectId.value
            )
        }
        android.util.Log.d("AttendanceVM", "📋 Assigned ${projects.size} projects")
    }
    
    /**
     * Check if companion has multiple projects and needs selection
     */
    fun hasMultipleProjects(): Boolean {
        return _assignedProjects.value.size > 1
    }
    
    /**
     * Show project selection for check-in
     */
    fun showProjectSelectionForCheckIn(
        photoPath: String,
        latitude: Double,
        longitude: Double,
        address: String
    ) {
        if (hasMultipleProjects()) {
            // Save pending data and show selection sheet
            pendingCheckInData = PendingCheckInData(
                photoPath = photoPath,
                latitude = latitude,
                longitude = longitude,
                address = address
            )
            _projectSelectionAction.value = ProjectSelectionAction.CHECK_IN
            _showProjectSelection.value = true
        } else if (_assignedProjects.value.size == 1) {
            // Only one project - auto-select it
            val project = _assignedProjects.value.first()
            selectProjectAndCheckIn(project.projectId, project.projectName, photoPath, latitude, longitude, address)
        } else {
            // No projects assigned - still allow check-in without project
            performCheckIn(photoPath, latitude, longitude, address, null, null)
        }
    }
    
    /**
     * Show project selection for check-out
     */
    fun showProjectSelectionForCheckOut(
        photoPath: String,
        latitude: Double,
        longitude: Double,
        address: String
    ) {
        if (hasMultipleProjects()) {
            // Save pending data and show selection sheet
            pendingCheckoutData = PendingCheckoutData(
                photoPath = photoPath,
                latitude = latitude,
                longitude = longitude,
                address = address,
                attendance = (_uiState.value as? AttendanceUiState.CheckedIn)?.attendance ?: return
            )
            _projectSelectionAction.value = ProjectSelectionAction.CHECK_OUT
            _showProjectSelection.value = true
        } else {
            // Single or no project - proceed with current
            initiateCheckOut(photoPath, latitude, longitude, address)
        }
    }
    
    /**
     * Called when user selects a project from the bottom sheet
     */
    fun onProjectSelected(project: SelectableProject) {
        _selectedProjectId.value = project.projectId
        _selectedProjectName.value = project.projectName
        _showProjectSelection.value = false
        
        when (_projectSelectionAction.value) {
            ProjectSelectionAction.CHECK_IN -> {
                pendingCheckInData?.let { data ->
                    selectProjectAndCheckIn(
                        project.projectId,
                        project.projectName,
                        data.photoPath,
                        data.latitude,
                        data.longitude,
                        data.address
                    )
                }
                pendingCheckInData = null
            }
            ProjectSelectionAction.CHECK_OUT -> {
                // Update the checkout data with selected project
                pendingCheckoutData?.let { data ->
                    val updatedData = data.copy(
                        attendance = data.attendance.copy(projectId = project.projectId)
                    )
                    pendingCheckoutData = updatedData
                    // Show worker count dialog
                    _showWorkerCountDialog.value = true
                }
            }
        }
    }
    
    /**
     * Select project and perform check-in
     */
    private fun selectProjectAndCheckIn(
        projectId: String,
        projectName: String,
        photoPath: String,
        latitude: Double,
        longitude: Double,
        address: String
    ) {
        _selectedProjectId.value = projectId
        _selectedProjectName.value = projectName
        performCheckIn(photoPath, latitude, longitude, address, projectId, projectName)
    }
    
    /**
     * Dismiss project selection sheet
     */
    fun dismissProjectSelection() {
        _showProjectSelection.value = false
        pendingCheckInData = null
        // Don't clear pendingCheckoutData as it might still be needed
    }
    
    /**
     * Get the current project ID (for worker count submission)
     */
    fun getCurrentProjectId(): String? {
        return _selectedProjectId.value
    }
    
    /**
     * Get the current project name
     */
    fun getCurrentProjectName(): String? {
        return _selectedProjectName.value
    }

    fun loadTodayStatus() {
        viewModelScope.launch {
            _uiState.value = AttendanceUiState.Loading
            val userId = auth.currentUser?.uid
            
            if (userId == null) {
                _uiState.value = AttendanceUiState.Error("User not logged in")
                return@launch
            }

            // For now, assuming 1:1 mapping of User to Worker for the "Companion App" flow
            // In a real scenario, we might need to fetch the Worker profile associated with this User
            // For this implementation, we'll try to get attendance by USER ID first
            
            attendanceRepository.getAttendanceByDate(userId, Date()).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val todayAttendance = resource.data?.maxByOrNull { it.markedAt?.seconds ?: 0 }
                        
                        if (todayAttendance == null) {
                            _uiState.value = AttendanceUiState.NotMarked
                        } else {
                            when (todayAttendance.status) {
                                AttendanceStatus.CHECKED_IN -> {
                                    _uiState.value = AttendanceUiState.CheckedIn(todayAttendance)
                                }
                                AttendanceStatus.CHECKED_OUT, AttendanceStatus.PRESENT, AttendanceStatus.HALF_DAY -> {
                                    _uiState.value = AttendanceUiState.CheckedOut(todayAttendance)
                                }
                                else -> {
                                    _uiState.value = AttendanceUiState.NotMarked
                                }
                            }
                        }
                    }
                    is Resource.Error -> {
                        _uiState.value = AttendanceUiState.Error(resource.message ?: "Failed to load status")
                    }
                    is Resource.Loading -> {
                        _uiState.value = AttendanceUiState.Loading
                    }
                }
            }
        }
    }

    /**
     * Perform check-in with optional project selection
     * 
     * @param photoPath Path to check-in selfie
     * @param latitude GPS latitude
     * @param longitude GPS longitude
     * @param address Human-readable address
     * @param projectId Optional project ID (null if no project assigned)
     * @param projectName Optional project name
     */
    fun performCheckIn(
        photoPath: String, 
        @Suppress("UNUSED_PARAMETER") latitude: Double, 
        @Suppress("UNUSED_PARAMETER") longitude: Double, 
        address: String,
        projectId: String? = _selectedProjectId.value,
        projectName: String? = _selectedProjectName.value
    ) {
        viewModelScope.launch {
            _uiState.value = AttendanceUiState.Loading
            val userId = auth.currentUser?.uid ?: return@launch

            // TODO: Upload photo to storage and get URL
            val photoUrl = photoPath // Placeholder: In real app, upload this file
            
            // Store selected project for this session
            if (projectId != null) {
                _selectedProjectId.value = projectId
                _selectedProjectName.value = projectName
            }

            val newAttendance = Attendance(
                userId = userId,
                workerId = userId, // Assuming 1:1 for now
                workerName = "Current User", // Should fetch from profile
                date = Timestamp.now(),
                status = AttendanceStatus.CHECKED_IN,
                checkInTime = Timestamp.now(),
                checkInPhotoUrl = photoUrl,
                checkInAddress = address,
                markedAt = Timestamp.now(),
                markedBy = userId,
                projectId = projectId ?: "" // Store project ID in attendance
            )

            attendanceRepository.markAttendance(newAttendance).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.value = AttendanceUiState.CheckedIn(resource.data!!)
                        android.util.Log.d("AttendanceVM", "✅ Checked in to project: $projectName ($projectId)")
                    }
                    is Resource.Error -> {
                        _uiState.value = AttendanceUiState.Error(resource.message ?: "Check-in failed")
                    }
                    else -> {}
                }
            }
        }
    }

    /**
     * Initiate checkout - shows worker count dialog first
     * Call this when user taps "Check Out" button
     */
    fun initiateCheckOut(photoPath: String, latitude: Double, longitude: Double, address: String) {
        val currentState = _uiState.value
        if (currentState is AttendanceUiState.CheckedIn) {
            // Save checkout data for after worker count is submitted
            pendingCheckoutData = PendingCheckoutData(
                photoPath = photoPath,
                latitude = latitude,
                longitude = longitude,
                address = address,
                attendance = currentState.attendance
            )
            // Show worker count dialog
            _showWorkerCountDialog.value = true
        }
    }
    
    /**
     * Dismiss worker count dialog without submitting
     */
    fun dismissWorkerCountDialog() {
        _showWorkerCountDialog.value = false
        pendingCheckoutData = null
    }
    
    /**
     * Submit daily worker count and then perform checkout
     */
    fun submitWorkerCountAndCheckout(workerCount: DailyWorkerCount) {
        val checkoutData = pendingCheckoutData ?: return
        
        viewModelScope.launch {
            _workerCountState.value = WorkerCountUiState.Submitting
            
            // First, submit the worker count
            dailyWorkerCountRepository.submitDailyCount(workerCount).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        android.util.Log.d("AttendanceVM", "✅ Worker count submitted: ${workerCount.totalWorkers} workers, ₹${workerCount.totalWageForDay}")
                        _workerCountState.value = WorkerCountUiState.Submitted(resource.data!!)
                        _showWorkerCountDialog.value = false
                        
                        // Now perform the actual checkout
                        performActualCheckout(checkoutData)
                    }
                    is Resource.Error -> {
                        _workerCountState.value = WorkerCountUiState.Error(resource.message ?: "Failed to submit worker count")
                    }
                    is Resource.Loading -> {
                        _workerCountState.value = WorkerCountUiState.Submitting
                    }
                }
            }
        }
    }
    
    /**
     * Perform the actual checkout after worker count is submitted
     */
    private fun performActualCheckout(checkoutData: PendingCheckoutData) {
        viewModelScope.launch {
            val currentAttendance = checkoutData.attendance
            val photoUrl = checkoutData.photoPath

            // Calculate hours
            val checkInTime = currentAttendance.checkInTime?.toDate()?.time ?: System.currentTimeMillis()
            val now = System.currentTimeMillis()
            val hoursWorked = (now - checkInTime) / (1000.0 * 60 * 60)
            
            // Determine status based on hours
            val finalStatus = if (hoursWorked >= 8) AttendanceStatus.PRESENT else AttendanceStatus.HALF_DAY

            val updatedAttendance = currentAttendance.copy(
                status = finalStatus,
                checkOutTime = Timestamp.now(),
                checkOutPhotoUrl = photoUrl,
                checkOutAddress = checkoutData.address,
                regularHours = hoursWorked,
                wageForDay = 0.0
            )

            attendanceRepository.updateAttendance(updatedAttendance).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.value = AttendanceUiState.CheckedOut(resource.data!!)
                        pendingCheckoutData = null
                    }
                    is Resource.Error -> {
                        _uiState.value = AttendanceUiState.Error(resource.message ?: "Check-out failed")
                    }
                    else -> {}
                }
            }
        }
    }

    fun performCheckOut(photoPath: String, @Suppress("UNUSED_PARAMETER") latitude: Double, @Suppress("UNUSED_PARAMETER") longitude: Double, address: String) {
        val currentState = _uiState.value
        if (currentState is AttendanceUiState.CheckedIn) {
            viewModelScope.launch {
                val currentAttendance = currentState.attendance
                // TODO: Upload photo
                val photoUrl = photoPath

                // Calculate hours
                val checkInTime = currentAttendance.checkInTime?.toDate()?.time ?: System.currentTimeMillis()
                val now = System.currentTimeMillis()
                val hoursWorked = (now - checkInTime) / (1000.0 * 60 * 60)
                
                // Determine status based on hours
                val finalStatus = if (hoursWorked >= 8) AttendanceStatus.PRESENT else AttendanceStatus.HALF_DAY

                val updatedAttendance = currentAttendance.copy(
                    status = finalStatus,
                    checkOutTime = Timestamp.now(),
                    checkOutPhotoUrl = photoUrl,
                    checkOutAddress = address,
                    regularHours = hoursWorked,
                    wageForDay = 0.0 // wage logic can be re-calculated in repo or here
                )

                attendanceRepository.updateAttendance(updatedAttendance).collect { resource ->
                    when (resource) {
                        is Resource.Success -> {
                            _uiState.value = AttendanceUiState.CheckedOut(resource.data!!)
                        }
                        is Resource.Error -> {
                            _uiState.value = AttendanceUiState.Error(resource.message ?: "Check-out failed")
                        }
                        else -> {}
                    }
                }
            }
        }
    }
    
    /**
     * Get today's date string for worker count
     */
    fun getTodayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }
    
    /**
     * Reset worker count state
     */
    fun resetWorkerCountState() {
        _workerCountState.value = WorkerCountUiState.Idle
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// UI STATE CLASSES
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * State for daily worker count submission
 */
sealed class WorkerCountUiState {
    object Idle : WorkerCountUiState()
    object Submitting : WorkerCountUiState()
    data class Submitted(val workerCount: DailyWorkerCount) : WorkerCountUiState()
    data class Error(val message: String) : WorkerCountUiState()
}

/**
 * Data class to hold pending checkout information
 */
data class PendingCheckoutData(
    val photoPath: String,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val attendance: Attendance
)

/**
 * Data class to hold pending check-in information (while showing project selection)
 */
data class PendingCheckInData(
    val photoPath: String,
    val latitude: Double,
    val longitude: Double,
    val address: String
)
