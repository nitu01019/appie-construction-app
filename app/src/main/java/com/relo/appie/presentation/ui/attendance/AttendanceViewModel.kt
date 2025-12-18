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
    private val workerRepository: WorkerRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _workersState = MutableStateFlow<Resource<List<Worker>>>(Resource.Loading())
    val workersState: StateFlow<Resource<List<Worker>>> = _workersState.asStateFlow()

    private val _attendanceState = MutableStateFlow<Resource<List<Attendance>>>(Resource.Loading())
    val attendanceState: StateFlow<Resource<List<Attendance>>> = _attendanceState.asStateFlow()

    private val _markAttendanceState = MutableStateFlow<Resource<Attendance>?>(null)
    val markAttendanceState: StateFlow<Resource<Attendance>?> = _markAttendanceState.asStateFlow()

    private val _selectedDate = MutableStateFlow(Date())
    val selectedDate: StateFlow<Date> = _selectedDate.asStateFlow()

    init {
        loadWorkers()
        loadAttendanceForToday()
    }

    fun loadWorkers() {
        viewModelScope.launch {
            val userId = auth.currentUser?.uid ?: return@launch
            workerRepository.getAllWorkers(userId).collect { resource ->
                _workersState.value = resource
            }
        }
    }

    fun loadAttendanceForDate(date: Date) {
        viewModelScope.launch {
            val userId = auth.currentUser?.uid ?: return@launch
            _selectedDate.value = date
            attendanceRepository.getAttendanceByDate(userId, date).collect { resource ->
                _attendanceState.value = resource
            }
        }
    }

    fun loadAttendanceForToday() {
        loadAttendanceForDate(Date())
    }

    fun markAttendance(
        worker: Worker,
        projectId: String,
        status: AttendanceStatus,
        regularHours: Double = 8.0,
        overtimeHours: Double = 0.0,
        notes: String = ""
    ) {
        viewModelScope.launch {
            val userId = auth.currentUser?.uid ?: return@launch
            
            val attendance = Attendance(
                workerId = worker.workerId,
                userId = userId,
                projectId = projectId,
                workerName = worker.name,
                date = Timestamp(_selectedDate.value),
                status = status,
                regularHours = regularHours,
                overtimeHours = overtimeHours,
                dailyWage = worker.dailyWage,
                notes = notes,
                markedAt = Timestamp.now(),
                markedBy = userId
            )

            attendanceRepository.markAttendance(attendance).collect { resource ->
                _markAttendanceState.value = resource
                
                // Reload attendance after successful marking
                if (resource is Resource.Success) {
                    loadAttendanceForDate(_selectedDate.value)
                }
            }
        }
    }

    fun updateAttendance(attendance: Attendance) {
        viewModelScope.launch {
            attendanceRepository.updateAttendance(attendance).collect { resource ->
                if (resource is Resource.Success) {
                    loadAttendanceForDate(_selectedDate.value)
                }
            }
        }
    }

    fun deleteAttendance(attendanceId: String) {
        viewModelScope.launch {
            attendanceRepository.deleteAttendance(attendanceId).collect { resource ->
                if (resource is Resource.Success) {
                    loadAttendanceForDate(_selectedDate.value)
                }
            }
        }
    }

    fun getWorkerAttendanceStatus(workerId: String): Attendance? {
        return when (val state = _attendanceState.value) {
            is Resource.Success -> state.data?.find { it.workerId == workerId }
            else -> null
        }
    }

    fun resetMarkAttendanceState() {
        _markAttendanceState.value = null
    }

    fun calculateWageForDay(
        dailyWage: Double,
        status: AttendanceStatus,
        overtimeHours: Double
    ): Double {
        return when (status) {
            AttendanceStatus.PRESENT -> {
                val hourlyRate = dailyWage / 8.0
                val overtimePay = overtimeHours * hourlyRate * 1.5
                dailyWage + overtimePay
            }
            AttendanceStatus.HALF_DAY -> dailyWage * 0.5
            AttendanceStatus.ABSENT -> 0.0
        }
    }
}
