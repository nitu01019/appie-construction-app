package com.relo.appie.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.domain.model.*
import com.relo.appie.domain.repository.FindWorkRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of FindWorkRepository with CACHING.
 * 
 * Aggregates job listings from:
 * - Contractors: Active projects that need workers
 * - Hirers: Open job requirements
 * 
 * CACHING STRATEGY (LinkedIn-style):
 * 1. Return cached data IMMEDIATELY for smooth UI
 * 2. Fetch fresh data in background
 * 3. Cache TTL: 5 minutes for job listings
 * 4. Pre-render: Jobs are cached in ready-to-display format
 * 
 * READ-ONLY: Does not modify source collections.
 */
@Singleton
class FindWorkRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : FindWorkRepository {
    
    companion object {
        private const val CONTRACTORS_COLLECTION = "contractors"
        private const val PROJECTS_COLLECTION = "projects"
        private const val HIRERS_COLLECTION = "hirers"
        private const val REQUIREMENTS_COLLECTION = "requirements"
        private const val WORK_REQUESTS_COLLECTION = "work_requests"
        private const val JOB_APPLICATIONS_COLLECTION = "job_applications"
        
        // Cache settings
        private const val CACHE_TTL_MS = 5 * 60 * 1000L  // 5 minutes
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // IN-MEMORY CACHE (LinkedIn-style partial pre-rendering)
    // ═══════════════════════════════════════════════════════════════════
    private var cachedJobs: List<JobListing> = emptyList()
    private var cacheTimestamp: Long = 0
    
    /**
     * Check if cache is valid (within TTL)
     */
    private fun isCacheValid(): Boolean {
        return cachedJobs.isNotEmpty() && 
               (System.currentTimeMillis() - cacheTimestamp) < CACHE_TTL_MS
    }
    
    /**
     * Update cache with fresh data
     */
    private fun updateCache(jobs: List<JobListing>) {
        cachedJobs = jobs
        cacheTimestamp = System.currentTimeMillis()
    }
    
    override fun getContractorJobs(
        location: Location,
        radiusKm: Double
    ): Flow<Resource<List<JobListing>>> = flow {
        emit(Resource.Loading())
        try {
            val jobs = fetchContractorJobs(location, radiusKm)
            emit(Resource.Success(jobs))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to fetch contractor jobs"))
        }
    }
    
    override fun getHirerRequirements(
        location: Location,
        radiusKm: Double
    ): Flow<Resource<List<JobListing>>> = flow {
        emit(Resource.Loading())
        try {
            val jobs = fetchHirerRequirements(location, radiusKm)
            emit(Resource.Success(jobs))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to fetch hirer requirements"))
        }
    }
    
    override fun getAllJobListings(
        location: Location,
        radiusKm: Double
    ): Flow<Resource<List<JobListing>>> = flow {
        // ═══════════════════════════════════════════════════════════════
        // CACHE-FIRST STRATEGY (LinkedIn-style)
        // 1. Return cached data IMMEDIATELY for instant UI
        // 2. Fetch fresh data from Firestore
        // 3. Emit fresh data and update cache
        // ═══════════════════════════════════════════════════════════════
        
        // Step 1: Return cached data immediately if available
        if (isCacheValid()) {
            emit(Resource.Success(cachedJobs))
        } else if (cachedJobs.isNotEmpty()) {
            // Cache expired but has data - show stale while refreshing
            emit(Resource.Success(cachedJobs))
        } else {
            // No cache - show loading
            emit(Resource.Loading())
        }
        
        // Step 2: Fetch fresh data from database
        try {
            val allJobs = coroutineScope {
                val contractorJobsDeferred = async { fetchContractorJobs(location, radiusKm) }
                val hirerJobsDeferred = async { fetchHirerRequirements(location, radiusKm) }
                
                contractorJobsDeferred.await() + hirerJobsDeferred.await()
            }
            
            // Step 3: Update cache and emit fresh data
            updateCache(allJobs)
            emit(Resource.Success(allJobs))
        } catch (e: Exception) {
            // If fetch fails but we have cache, don't emit error
            if (cachedJobs.isEmpty()) {
                emit(Resource.Error(e.message ?: "Failed to fetch job listings"))
            }
            // Otherwise, we already emitted cached data above
        }
    }
    
    override fun getJobDetail(
        jobId: String,
        sourceType: JobSourceType
    ): Flow<Resource<JobListing>> = flow {
        emit(Resource.Loading())
        try {
            val job = when (sourceType) {
                JobSourceType.CONTRACTOR -> fetchContractorJobDetail(jobId)
                JobSourceType.HIRER -> fetchHirerJobDetail(jobId)
            }
            if (job != null) {
                emit(Resource.Success(job))
            } else {
                emit(Resource.Error("Job not found"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to fetch job details"))
        }
    }
    
    override suspend fun applyForJob(
        jobId: String,
        sourceType: JobSourceType,
        workerId: String,
        workerName: String,
        workerPhone: String,
        workerLocation: Location
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val applicationId = firestore.collection(JOB_APPLICATIONS_COLLECTION).document().id
            
            val application = hashMapOf(
                "applicationId" to applicationId,
                "jobId" to jobId,
                "sourceType" to sourceType.name,
                "workerId" to workerId,
                "workerName" to workerName,
                "workerPhone" to workerPhone,
                "workerLocation" to mapOf(
                    "latitude" to workerLocation.latitude,
                    "longitude" to workerLocation.longitude,
                    "city" to workerLocation.city,
                    "area" to workerLocation.area
                ),
                "status" to "PENDING",
                "createdAt" to System.currentTimeMillis()
            )
            
            firestore.collection(JOB_APPLICATIONS_COLLECTION)
                .document(applicationId)
                .set(application)
                .await()
            
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to apply for job"))
        }
    }
    
    /**
     * Fetch active projects from contractors and transform to JobListing.
     * 
     * Strategy: Query projects with status = ONGOING and transform each to JobListing.
     * Also fetch contractor info to populate postedByName.
     */
    // ═══════════════════════════════════════════════════════════════════
    // PRIVATE FETCH METHODS
    // ═══════════════════════════════════════════════════════════════════

    private suspend fun fetchContractorJobs(location: Location, radiusKm: Double): List<JobListing> {
        val jobs = mutableListOf<JobListing>()
        
        try {
            // Get ongoing projects
            val projectsSnapshot = firestore.collection(PROJECTS_COLLECTION)
                .whereEqualTo("status", ProjectStatus.ONGOING.name)
                .get()
                .await()
            
            for (projectDoc in projectsSnapshot.documents) {
                try {
                    val project = projectDoc.toObject(Project::class.java) ?: continue
                    
                    // Parse location from project
                    val projectLocation = parseProjectLocation(project)
                    
                    // Check distance if we have valid coordinates
                    if (location.hasValidCoordinates() && projectLocation.hasValidCoordinates()) {
                        val distance = location.distanceTo(projectLocation)
                        if (distance > radiusKm) continue
                    }
                    
                    // Get contractor info
                    val contractorName = getContractorName(project.userId)
                    
                    // Transform to JobListing
                    val jobListing = JobListing(
                        id = project.projectId,
                        sourceType = JobSourceType.CONTRACTOR,
                        sourceId = project.userId,
                        title = "${project.projectName} - Workers Needed",
                        description = project.description,
                        postedByName = contractorName,
                        postedByPhone = "", // Don't expose phone in listing
                        requiredSkill = SkillCategory.GENERAL, // Default for projects
                        location = projectLocation,
                        workAddress = project.location,
                        payAmount = 500.0, // Default daily wage, should come from project settings
                        payType = PayType.DAILY,
                        startDate = project.startDate?.toDate()?.time ?: System.currentTimeMillis(),
                        isImmediate = true,
                        createdAt = project.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        status = JobStatus.OPEN
                    )
                    
                    jobs.add(jobListing)
                } catch (e: Exception) {
                    // Skip invalid projects
                    continue
                }
            }
        } catch (e: Exception) {
            // Log error but don't fail - we can still show hirer jobs
            e.printStackTrace()
        }
        
        return jobs
    }
    
    /**
     * Fetch open requirements from hirers and transform to JobListing.
     * MVP: Fetch ALL jobs, no filtering by status or distance
     */
    @Suppress("UNUSED_PARAMETER")
    private suspend fun fetchHirerRequirements(location: Location, radiusKm: Double): List<JobListing> {
        val jobs = mutableListOf<JobListing>()
        
        try {
            // MVP: Get ALL requirements (no status filter)
            android.util.Log.d("FindWork", "Fetching from collection: $REQUIREMENTS_COLLECTION")
            val requirementsSnapshot = firestore.collection(REQUIREMENTS_COLLECTION)
                .get()
                .await()
            
            android.util.Log.d("FindWork", "Found ${requirementsSnapshot.documents.size} documents")
            
            for (reqDoc in requirementsSnapshot.documents) {
                try {
                    android.util.Log.d("FindWork", "Document ID: ${reqDoc.id}, data: ${reqDoc.data}")
                    val requirement = reqDoc.toObject(RequirementPosting::class.java) ?: continue
                    android.util.Log.d("FindWork", "Parsed requirement: ${requirement.title}")
                    
                    // MVP: Skip distance check - show everything
                    
                    // Transform to JobListing
                    val title = requirement.customRoleTitle 
                        ?: requirement.hireType.displayName()
                    
                    val jobListing = JobListing(
                        id = requirement.requirementId,
                        sourceType = JobSourceType.HIRER,
                        sourceId = requirement.hirerId,
                        title = if (requirement.title.isNotBlank()) requirement.title else title,
                        description = requirement.description,
                        postedByName = requirement.hirerName,
                        postedByPhone = requirement.hirerPhone,
                        requiredSkill = requirement.hireType.toSkillCategory(),
                        numberOfPositions = requirement.numberOfWorkers,
                        experienceRequired = requirement.experienceRequired,
                        location = requirement.location,
                        workAddress = requirement.workAddress,
                        payAmount = requirement.payAmount,
                        payType = requirement.payType,
                        startDate = requirement.startDate,
                        endDate = requirement.endDate,
                        isImmediate = requirement.immediate,
                        workingHours = requirement.workingHours,
                        createdAt = requirement.createdAt,
                        status = mapRequirementStatus(requirement.status),
                        applicantsCount = requirement.applicantsCount
                    )
                    
                    jobs.add(jobListing)
                } catch (e: Exception) {
                    // Skip invalid requirements
                    continue
                }
            }
        } catch (e: Exception) {
            // Log error but don't fail
            e.printStackTrace()
        }
        
        return jobs
    }
    
    private suspend fun fetchContractorJobDetail(projectId: String): JobListing? {
        val projectDoc = firestore.collection(PROJECTS_COLLECTION)
            .document(projectId)
            .get()
            .await()
        
        val project = projectDoc.toObject(Project::class.java) ?: return null
        val contractorName = getContractorName(project.userId)
        val projectLocation = parseProjectLocation(project)
        
        return JobListing(
            id = project.projectId,
            sourceType = JobSourceType.CONTRACTOR,
            sourceId = project.userId,
            title = "${project.projectName} - Workers Needed",
            description = project.description,
            postedByName = contractorName,
            requiredSkill = SkillCategory.GENERAL,
            location = projectLocation,
            workAddress = project.location,
            payAmount = 500.0,
            payType = PayType.DAILY,
            startDate = project.startDate?.toDate()?.time ?: System.currentTimeMillis(),
            isImmediate = true,
            createdAt = project.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            status = if (project.status == ProjectStatus.ONGOING) JobStatus.OPEN else JobStatus.CLOSED
        )
    }
    
    private suspend fun fetchHirerJobDetail(requirementId: String): JobListing? {
        val reqDoc = firestore.collection(REQUIREMENTS_COLLECTION)
            .document(requirementId)
            .get()
            .await()
        
        val requirement = reqDoc.toObject(RequirementPosting::class.java) ?: return null
        val title = requirement.customRoleTitle ?: requirement.hireType.displayName()
        
        return JobListing(
            id = requirement.requirementId,
            sourceType = JobSourceType.HIRER,
            sourceId = requirement.hirerId,
            title = if (requirement.title.isNotBlank()) requirement.title else title,
            description = requirement.description,
            postedByName = requirement.hirerName,
            postedByPhone = requirement.hirerPhone,
            requiredSkill = requirement.hireType.toSkillCategory(),
            numberOfPositions = requirement.numberOfWorkers,
            experienceRequired = requirement.experienceRequired,
            location = requirement.location,
            workAddress = requirement.workAddress,
            payAmount = requirement.payAmount,
            payType = requirement.payType,
            startDate = requirement.startDate,
            endDate = requirement.endDate,
            isImmediate = requirement.immediate,
            workingHours = requirement.workingHours,
            createdAt = requirement.createdAt,
            status = mapRequirementStatus(requirement.status),
            applicantsCount = requirement.applicantsCount
        )
    }
    
    private suspend fun getContractorName(userId: String): String {
        return try {
            val contractorDoc = firestore.collection(CONTRACTORS_COLLECTION)
                .document(userId)
                .get()
                .await()
            contractorDoc.getString("name") ?: "Contractor"
        } catch (e: Exception) {
            "Contractor"
        }
    }
    
    private fun parseProjectLocation(project: Project): Location {
        return if (project.coordinates != null) {
            Location(
                latitude = project.coordinates.latitude,
                longitude = project.coordinates.longitude,
                city = project.location.split(",").firstOrNull()?.trim() ?: "",
                area = ""
            )
        } else {
            Location(city = project.location)
        }
    }
    
    private fun mapRequirementStatus(status: RequirementStatus): JobStatus {
        return when (status) {
            RequirementStatus.OPEN -> JobStatus.OPEN
            RequirementStatus.FILLED -> JobStatus.FILLED
            RequirementStatus.CLOSED, RequirementStatus.EXPIRED -> JobStatus.CLOSED
        }
    }
}
