package com.relo.appie.presentation.ui.attendance

import com.relo.appie.domain.model.Attendance

/**
 * UI State for Attendance Screen
 */
sealed interface AttendanceUiState {
    data object Loading : AttendanceUiState
    data object NotMarked : AttendanceUiState
    data class CheckedIn(val attendance: Attendance) : AttendanceUiState
    data class CheckedOut(val attendance: Attendance) : AttendanceUiState
    data class Error(val message: String) : AttendanceUiState
}
