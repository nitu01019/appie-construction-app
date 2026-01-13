package com.relo.appie.domain.repository

import com.relo.appie.domain.model.JobListing
import com.relo.appie.domain.model.JobSourceType
import com.relo.appie.domain.model.Location
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Repository for Find Work feature.
 * 
 * READ-ONLY: This repository only reads from Contractor and Hirer data sources.
 * It does NOT modify any source data - maintaining zero coupling.
 */
interface FindWorkRepository {
    
    /**
     * Get job listings from contractors (projects) near location.
     * 
     * @param location Worker's current location
     * @param radiusKm Search radius in kilometers
     * @return Flow of job listings from contractors
     */
    fun getContractorJobs(
        location: Location,
        radiusKm: Double = 50.0
    ): Flow<Resource<List<JobListing>>>
    
    /**
     * Get job listings from hirers (requirements) near location.
     * 
     * @param location Worker's current location
     * @param radiusKm Search radius in kilometers
     * @return Flow of job listings from hirers
     */
    fun getHirerRequirements(
        location: Location,
        radiusKm: Double = 50.0
    ): Flow<Resource<List<JobListing>>>
    
    /**
     * Get unified job listings from ALL sources.
     * Aggregates Contractor projects + Hirer requirements.
     * 
     * @param location Worker's current location
     * @param radiusKm Search radius in kilometers
     * @return Flow of combined job listings
     */
    fun getAllJobListings(
        location: Location,
        radiusKm: Double = 50.0
    ): Flow<Resource<List<JobListing>>>
    
    /**
     * Get detailed information for a specific job.
     * 
     * @param jobId The job ID
     * @param sourceType Whether it's from Contractor or Hirer
     * @return Flow of job details
     */
    fun getJobDetail(
        jobId: String, 
        sourceType: JobSourceType
    ): Flow<Resource<JobListing>>
    
    /**
     * Apply for a job / send work request.
     * 
     * @param jobId The job to apply for
     * @param sourceType Whether it's from Contractor or Hirer
     * @param workerId The worker applying
     * @param workerName Worker's name
     * @param workerPhone Worker's phone
     * @param workerLocation Worker's location
     * @return Success or error
     */
    suspend fun applyForJob(
        jobId: String,
        sourceType: JobSourceType,
        workerId: String,
        workerName: String,
        workerPhone: String,
        workerLocation: Location
    ): Flow<Resource<Unit>>
}
