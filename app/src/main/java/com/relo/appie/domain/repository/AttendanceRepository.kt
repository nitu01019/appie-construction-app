package com.relo.appie.domain.repository

import com.relo.appie.domain.model.Attendance
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow
import java.util.Date

/**
 * Attendance Repository Interface
 * Handles attendance marking and wage calculations as per PRD Feature 4.3
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
interface AttendanceRepository {
    /**
     * Get all attendance records for a contractor
     */
    fun getAllAttendance(userId: String): Flow<Resource<List<Attendance>>>
    
    /**
     * Get attendance records for a specific worker
     */
    fun getAttendanceByWorker(workerId: String): Flow<Resource<List<Attendance>>>
    
    /**
     * Get attendance records for a specific project
     */
    fun getAttendanceByProject(projectId: String): Flow<Resource<List<Attendance>>>
    
    /**
     * Get attendance records for a specific date
     */
    fun getAttendanceByDate(userId: String, date: Date): Flow<Resource<List<Attendance>>>
    
    /**
     * Get attendance for a worker on a specific date
     */
    fun getAttendanceByWorkerAndDate(workerId: String, date: Date): Flow<Resource<Attendance?>>
    
    /**
     * Mark attendance for a worker
     */
    suspend fun markAttendance(attendance: Attendance): Flow<Resource<Attendance>>
    
    /**
     * Update attendance record
     */
    suspend fun updateAttendance(attendance: Attendance): Flow<Resource<Attendance>>
    
    /**
     * Delete attendance record
     */
    suspend fun deleteAttendance(attendanceId: String): Flow<Resource<Boolean>>
    
    /**
     * Get attendance summary for a worker (total days, total wages)
     */
    fun getWorkerAttendanceSummary(workerId: String): Flow<Resource<Map<String, Any>>>
}
