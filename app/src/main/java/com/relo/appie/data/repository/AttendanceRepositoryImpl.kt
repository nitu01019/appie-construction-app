package com.relo.appie.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.relo.appie.domain.model.Attendance
import com.relo.appie.domain.model.AttendanceStatus
import com.relo.appie.domain.repository.AttendanceRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Date
import javax.inject.Inject

/**
 * Implementation of AttendanceRepository using Firebase Firestore
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
class AttendanceRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : AttendanceRepository {

    private val attendanceCollection = "attendance"

    override fun getAllAttendance(userId: String): Flow<Resource<List<Attendance>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(attendanceCollection)
            .whereEqualTo("userId", userId)
            // Removed orderBy to avoid composite index requirement
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val attendanceList = snapshot.documents.mapNotNull { 
                        it.toObject(Attendance::class.java) 
                    }.sortedByDescending { it.date?.seconds ?: 0 }
                    trySend(Resource.Success(attendanceList))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getAttendanceByWorker(workerId: String): Flow<Resource<List<Attendance>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(attendanceCollection)
            .whereEqualTo("workerId", workerId)
            // Removed orderBy to avoid composite index requirement
            // Sorting done client-side
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val attendanceList = snapshot.documents.mapNotNull { 
                        it.toObject(Attendance::class.java) 
                    }.sortedByDescending { it.date?.seconds ?: 0 }
                    trySend(Resource.Success(attendanceList))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getAttendanceByProject(projectId: String): Flow<Resource<List<Attendance>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(attendanceCollection)
            .whereEqualTo("projectId", projectId)
            // Removed orderBy to avoid composite index requirement
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val attendanceList = snapshot.documents.mapNotNull { 
                        it.toObject(Attendance::class.java) 
                    }.sortedByDescending { it.date?.seconds ?: 0 }
                    trySend(Resource.Success(attendanceList))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getAttendanceByDate(userId: String, date: Date): Flow<Resource<List<Attendance>>> = flow {
        emit(Resource.Loading())
        
        try {
            val startOfDay = getStartOfDay(date)
            val endOfDay = getEndOfDay(date)
            
            val snapshot = firestore.collection(attendanceCollection)
                .whereEqualTo("userId", userId)
                .whereGreaterThanOrEqualTo("date", Timestamp(startOfDay))
                .whereLessThanOrEqualTo("date", Timestamp(endOfDay))
                .get()
                .await()

            val attendanceList = snapshot.documents.mapNotNull { 
                it.toObject(Attendance::class.java) 
            }
            
            emit(Resource.Success(attendanceList))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load attendance for date"))
        }
    }

    override fun getAttendanceByWorkerAndDate(
        workerId: String, 
        date: Date
    ): Flow<Resource<Attendance?>> = flow {
        emit(Resource.Loading())
        
        try {
            val startOfDay = getStartOfDay(date)
            val endOfDay = getEndOfDay(date)
            
            val snapshot = firestore.collection(attendanceCollection)
                .whereEqualTo("workerId", workerId)
                .whereGreaterThanOrEqualTo("date", Timestamp(startOfDay))
                .whereLessThanOrEqualTo("date", Timestamp(endOfDay))
                .get()
                .await()

            val attendance = snapshot.documents.firstOrNull()?.toObject(Attendance::class.java)
            
            emit(Resource.Success(attendance))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to check attendance"))
        }
    }

    override suspend fun markAttendance(attendance: Attendance): Flow<Resource<Attendance>> = flow {
        emit(Resource.Loading())
        
        try {
            // Check if attendance already marked
            val startOfDay = getStartOfDay(attendance.date?.toDate() ?: Date())
            val endOfDay = getEndOfDay(attendance.date?.toDate() ?: Date())
            
            val existingSnapshot = firestore.collection(attendanceCollection)
                .whereEqualTo("workerId", attendance.workerId)
                .whereGreaterThanOrEqualTo("date", Timestamp(startOfDay))
                .whereLessThanOrEqualTo("date", Timestamp(endOfDay))
                .get()
                .await()

            if (!existingSnapshot.isEmpty) {
                emit(Resource.Error("Attendance already marked for this worker today"))
                return@flow
            }

            val docRef = firestore.collection(attendanceCollection).document()
            
            // Calculate wage for the day
            val wageForDay = calculateWageForDay(
                attendance.dailyWage,
                attendance.status,
                attendance.regularHours,
                attendance.overtimeHours
            )
            
            val attendanceWithId = attendance.copy(
                attendanceId = docRef.id,
                wageForDay = wageForDay
            )
            
            docRef.set(attendanceWithId).await()
            
            // Update worker's total days worked and outstanding payment
            updateWorkerStats(attendance.workerId, wageForDay)
            
            emit(Resource.Success(attendanceWithId))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to mark attendance"))
        }
    }

    override suspend fun updateAttendance(attendance: Attendance): Flow<Resource<Attendance>> = flow {
        emit(Resource.Loading())
        
        try {
            // Recalculate wage for the day
            val wageForDay = calculateWageForDay(
                attendance.dailyWage,
                attendance.status,
                attendance.regularHours,
                attendance.overtimeHours
            )
            
            val updatedAttendance = attendance.copy(wageForDay = wageForDay)
            
            firestore.collection(attendanceCollection)
                .document(attendance.attendanceId)
                .set(updatedAttendance)
                .await()
            
            emit(Resource.Success(updatedAttendance))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update attendance"))
        }
    }

    override suspend fun deleteAttendance(attendanceId: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(attendanceCollection)
                .document(attendanceId)
                .delete()
                .await()
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to delete attendance"))
        }
    }

    override fun getWorkerAttendanceSummary(workerId: String): Flow<Resource<Map<String, Any>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(attendanceCollection)
            .whereEqualTo("workerId", workerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val attendanceList = snapshot.documents.mapNotNull { 
                        it.toObject(Attendance::class.java) 
                    }
                    
                    val totalDays = attendanceList.count { it.status != AttendanceStatus.ABSENT }
                    val totalWages = attendanceList.sumOf { it.wageForDay }
                    val totalRegularHours = attendanceList.sumOf { it.regularHours }
                    val totalOvertimeHours = attendanceList.sumOf { it.overtimeHours }
                    
                    val summary = mapOf(
                        "totalDays" to totalDays,
                        "totalWages" to totalWages,
                        "totalRegularHours" to totalRegularHours,
                        "totalOvertimeHours" to totalOvertimeHours,
                        "presentDays" to attendanceList.count { it.status == AttendanceStatus.PRESENT },
                        "absentDays" to attendanceList.count { it.status == AttendanceStatus.ABSENT },
                        "halfDays" to attendanceList.count { it.status == AttendanceStatus.HALF_DAY }
                    )
                    trySend(Resource.Success(summary))
                }
            }
            
        awaitClose { registration.remove() }
    }

    /**
     * Calculate wage for a day based on status, hours, and overtime
     */
    private fun calculateWageForDay(
        dailyWage: Double,
        status: AttendanceStatus,
        @Suppress("UNUSED_PARAMETER") regularHours: Double,
        overtimeHours: Double
    ): Double {
        return when (status) {
            AttendanceStatus.PRESENT -> {
                // Base wage + overtime (1.5x hourly rate)
                val hourlyRate = dailyWage / 8.0
                val overtimePay = overtimeHours * hourlyRate * 1.5
                dailyWage + overtimePay
            }
            AttendanceStatus.HALF_DAY -> dailyWage * 0.5
            AttendanceStatus.ABSENT -> 0.0
            AttendanceStatus.CHECKED_IN -> 0.0
            AttendanceStatus.CHECKED_OUT -> 0.0
        }
    }

    /**
     * Update worker statistics after marking attendance
     */
    private suspend fun updateWorkerStats(workerId: String, wageForDay: Double) {
        try {
            val workerDoc = firestore.collection("workers")
                .document(workerId)
                .get()
                .await()

            val currentDays = workerDoc.getLong("totalDaysWorked")?.toInt() ?: 0
            val currentOutstanding = workerDoc.getDouble("outstandingPayment") ?: 0.0

            firestore.collection("workers")
                .document(workerId)
                .update(
                    mapOf(
                        "totalDaysWorked" to (currentDays + 1),
                        "outstandingPayment" to (currentOutstanding + wageForDay)
                    )
                )
                .await()
        } catch (e: Exception) {
            // Log error but don't fail the attendance marking
            println("Failed to update worker stats: ${e.message}")
        }
    }

    private fun getStartOfDay(date: Date): Date {
        val calendar = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.time
    }

    private fun getEndOfDay(date: Date): Date {
        val calendar = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return calendar.time
    }
}
