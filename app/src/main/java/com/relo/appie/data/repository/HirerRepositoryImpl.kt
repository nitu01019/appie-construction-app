package com.relo.appie.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.domain.model.*
import com.relo.appie.domain.model.hire.HireProfile
import com.relo.appie.domain.repository.HirerRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@Suppress("SpellCheckingInspection")
class HirerRepositoryImpl @Inject constructor(
    firestore: FirebaseFirestore
) : HirerRepository {

    private val hirersCollection = firestore.collection("hirers")
    private val requirementsCollection = firestore.collection("requirements")
    private val applicationsCollection = firestore.collection("job_applications")

    override fun getHirerProfile(userId: String): Flow<Resource<HireProfile>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = hirersCollection.document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to fetch profile"))
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val profile = snapshot.toObject(HireProfile::class.java)
                    if (profile != null) {
                        trySend(Resource.Success(profile))
                    } else {
                        trySend(Resource.Error("Profile data is invalid"))
                    }
                } else {
                    trySend(Resource.Error("Profile not found"))
                }
            }
            
        awaitClose { listener.remove() }
    }

    override suspend fun createHirerProfile(profile: HireProfile): Flow<Resource<Unit>> = callbackFlow {
        trySend(Resource.Loading())
        try {
            hirersCollection.document(profile.hirerId).set(profile).await()
            trySend(Resource.Success(Unit))
        } catch (e: Exception) {
            trySend(Resource.Error(e.message ?: "Failed to create profile"))
        }
        close()
    }

    override suspend fun updateHirerProfile(profile: HireProfile): Flow<Resource<Unit>> = callbackFlow {
        trySend(Resource.Loading())
        try {
            hirersCollection.document(profile.hirerId).set(profile).await()
            trySend(Resource.Success(Unit))
        } catch (e: Exception) {
            trySend(Resource.Error(e.message ?: "Failed to update profile"))
        }
        close()
    }

    override fun getMyPostings(hirerId: String): Flow<Resource<List<RequirementPosting>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = requirementsCollection
            .whereEqualTo("hirerId", hirerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to fetch postings"))
                    return@addSnapshotListener
                }

                val postings = snapshot?.toObjects(RequirementPosting::class.java) ?: emptyList()
                trySend(Resource.Success(postings.sortedByDescending { it.createdAt }))
            }
            
        awaitClose { listener.remove() }
    }

    override suspend fun createPosting(posting: RequirementPosting): Flow<Resource<Unit>> = callbackFlow {
        trySend(Resource.Loading())
        try {
            // Document ID is usually the posting ID
            requirementsCollection.document(posting.requirementId).set(posting).await()
            trySend(Resource.Success(Unit))
        } catch (e: Exception) {
            trySend(Resource.Error(e.message ?: "Failed to create posting"))
        }
        close()
    }

    override suspend fun updatePostingStatus(postingId: String, isActive: Boolean): Flow<Resource<Unit>> = callbackFlow {
        trySend(Resource.Loading())
        try {
            val status = if (isActive) RequirementStatus.OPEN else RequirementStatus.CLOSED
            requirementsCollection.document(postingId)
                .update("status", status)
                .await()
            trySend(Resource.Success(Unit))
        } catch (e: Exception) {
            trySend(Resource.Error(e.message ?: "Failed to update status"))
        }
        close()
    }

    override fun getApplicationsForPosting(postingId: String): Flow<Resource<List<JobApplication>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = applicationsCollection
            .whereEqualTo("jobId", postingId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to fetch applications"))
                    return@addSnapshotListener
                }

                val apps = snapshot?.toObjects(JobApplication::class.java) ?: emptyList()
                trySend(Resource.Success(apps))
            }
            
        awaitClose { listener.remove() }
    }

    override fun getRecentApplications(hirerId: String): Flow<Resource<List<JobApplication>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val listener = applicationsCollection
            .whereEqualTo("hirerId", hirerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to fetch applications"))
                    return@addSnapshotListener
                }

                val apps = snapshot?.toObjects(JobApplication::class.java) ?: emptyList()
                trySend(Resource.Success(apps.sortedByDescending { it.appliedAt }))
            }
            
        awaitClose { listener.remove() }
    }

    override suspend fun updateApplicationStatus(applicationId: String, status: ApplicationStatus): Flow<Resource<Unit>> = callbackFlow {
        trySend(Resource.Loading())
        try {
            applicationsCollection.document(applicationId)
                .update("status", status)
                .await()
            trySend(Resource.Success(Unit))
        } catch (e: Exception) {
            trySend(Resource.Error(e.message ?: "Failed to update application"))
        }
        close()
    }

    override fun getHirerStats(hirerId: String): Flow<Resource<Map<String, Int>>> = callbackFlow {
        trySend(Resource.Loading())
        
        // Listen to both postings and applications for real-time stats
        var activePosts = 0
        var totalApplicants = 0
        var totalViews = 0
        
        // Listener for postings
        val postingsListener = requirementsCollection
            .whereEqualTo("hirerId", hirerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Failed to get stats"))
                    return@addSnapshotListener
                }
                
                val postings = snapshot?.toObjects(RequirementPosting::class.java) ?: emptyList()
                activePosts = postings.count { it.status == RequirementStatus.OPEN }
                totalViews = postings.sumOf { it.viewCount }
                
                // Emit updated stats
                trySend(Resource.Success(mapOf(
                    "activePosts" to activePosts,
                    "totalViews" to totalViews,
                    "applicants" to totalApplicants
                )))
            }
        
        // Listener for applications (counts all applications for this hirer's jobs)
        val applicationsListener = applicationsCollection
            .whereEqualTo("hirerId", hirerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                
                totalApplicants = snapshot?.size() ?: 0
                
                // Emit updated stats
                trySend(Resource.Success(mapOf(
                    "activePosts" to activePosts,
                    "totalViews" to totalViews,
                    "applicants" to totalApplicants
                )))
            }
        
        awaitClose {
            postingsListener.remove()
            applicationsListener.remove()
        }
    }
    
    override suspend fun incrementViewCount(postingId: String): Flow<Resource<Unit>> = callbackFlow {
        trySend(Resource.Loading())
        try {
            requirementsCollection.document(postingId)
                .update("viewCount", com.google.firebase.firestore.FieldValue.increment(1))
                .await()
            trySend(Resource.Success(Unit))
        } catch (e: Exception) {
            trySend(Resource.Error(e.message ?: "Failed to increment view count"))
        }
        close()
    }
}
