package com.relo.appie.domain.repository

import com.relo.appie.domain.model.ApplicationStatus
import com.relo.appie.domain.model.hire.HireProfile
import com.relo.appie.domain.model.JobApplication
import com.relo.appie.domain.model.RequirementPosting
import com.relo.appie.domain.model.*
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface HirerRepository {
    // Profile
    fun getHirerProfile(userId: String): Flow<Resource<HireProfile>>
    suspend fun createHirerProfile(profile: HireProfile): Flow<Resource<Unit>>
    suspend fun updateHirerProfile(profile: HireProfile): Flow<Resource<Unit>>
    
    // Requirements/Postings
    fun getMyPostings(hirerId: String): Flow<Resource<List<RequirementPosting>>>
    suspend fun createPosting(posting: RequirementPosting): Flow<Resource<Unit>>
    suspend fun updatePostingStatus(postingId: String, isActive: Boolean): Flow<Resource<Unit>>
    
    // Applications
    fun getApplicationsForPosting(postingId: String): Flow<Resource<List<JobApplication>>>
    fun getRecentApplications(hirerId: String): Flow<Resource<List<JobApplication>>>
    suspend fun updateApplicationStatus(applicationId: String, status: ApplicationStatus): Flow<Resource<Unit>>
    
    // Stats
    fun getHirerStats(hirerId: String): Flow<Resource<Map<String, Int>>>
    
    // View tracking
    suspend fun incrementViewCount(postingId: String): Flow<Resource<Unit>>
}
