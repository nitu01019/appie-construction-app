package com.relo.appie.presentation.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Attendance
import com.relo.appie.domain.model.AttendanceStatus
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.AttendanceRepository
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Date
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
    private val auth: FirebaseAuth
    // Note: In a real app, I'd inject a FileStorageRepository and LocationProvider here
) : ViewModel() {

    private val _uiState = MutableStateFlow<AttendanceUiState>(AttendanceUiState.Loading)
    val uiState: StateFlow<AttendanceUiState> = _uiState.asStateFlow()

    // Keep track of current worker for this device/user
    private var currentWorkerId: String? = null

    init {
        loadTodayStatus()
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

    fun performCheckIn(photoPath: String, @Suppress("UNUSED_PARAMETER") latitude: Double, @Suppress("UNUSED_PARAMETER") longitude: Double, address: String) {
        viewModelScope.launch {
            _uiState.value = AttendanceUiState.Loading
            val userId = auth.currentUser?.uid ?: return@launch

            // TODO: Upload photo to storage and get URL
            val photoUrl = photoPath // Placeholder: In real app, upload this file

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
                markedBy = userId
            )

            attendanceRepository.markAttendance(newAttendance).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.value = AttendanceUiState.CheckedIn(resource.data!!)
                    }
                    is Resource.Error -> {
                        _uiState.value = AttendanceUiState.Error(resource.message ?: "Check-in failed")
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
}
