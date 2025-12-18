package com.relo.appie.domain.repository

import android.net.Uri
import com.relo.appie.domain.model.Worker
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface WorkerRepository {
    fun getAllWorkers(contractorId: String): Flow<Resource<List<Worker>>>
    fun getWorkerById(workerId: String): Flow<Resource<Worker>>
    suspend fun addWorker(worker: Worker, photoUri: Uri? = null): Flow<Resource<Worker>>
    suspend fun updateWorker(worker: Worker, photoUri: Uri? = null): Flow<Resource<Worker>>
    suspend fun deleteWorker(workerId: String): Flow<Resource<Boolean>>
    suspend fun updateWorkerExpenses(workerId: String, amount: Double): Flow<Resource<Boolean>>
    
    // Auth Methods
    suspend fun generateOtp(workerId: String): Flow<Resource<String>>
    suspend fun verifyOtp(phone: String, otp: String): Flow<Resource<Worker>>
    suspend fun getWorkerByPhone(phone: String): Flow<Resource<Worker>>
}
