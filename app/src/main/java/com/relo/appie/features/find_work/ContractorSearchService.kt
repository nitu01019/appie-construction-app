package com.relo.appie.features.find_work

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.domain.model.UserType
import com.relo.appie.features.contractor_location.GeohashUtils
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scalability Feature: Paginated Contractor Search
 * Uses cursor-based pagination and geohash for efficient queries
 */
@Singleton
class ContractorSearchService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val PAGE_SIZE = 20
    private var lastDocument: DocumentSnapshot? = null
    
    /**
     * Search contractors with pagination
     * Returns contractors sorted by distance
     */
    fun searchContractors(
        companionLocation: Location,
        radiusKm: Double = 50.0,
        isNextPage: Boolean = false
    ): Flow<Resource<SearchResult>> = flow {
        emit(Resource.Loading())
        
        try {
            if (!isNextPage) {
                lastDocument = null
            }
            
            // Build query with pagination
            var query: Query = firestore.collection("users")
                .whereEqualTo("role", UserType.CONTRACTOR.name)
                .limit(PAGE_SIZE.toLong())
            
            // Use bounding box for location filter if coordinates available
            if (companionLocation.isValid()) {
                val bbox = GeohashUtils.getBoundingBox(
                    companionLocation.latitude,
                    companionLocation.longitude,
                    radiusKm
                )
                
                query = query
                    .whereGreaterThanOrEqualTo("location.latitude", bbox.minLat)
                    .whereLessThanOrEqualTo("location.latitude", bbox.maxLat)
            } else if (companionLocation.city.isNotBlank()) {
                // Fallback to city-based search
                query = query.whereEqualTo("location.city", companionLocation.city)
            }
            
            // Add cursor for pagination
            lastDocument?.let { doc ->
                query = query.startAfter(doc)
            }
            
            val snapshot = query.get().await()
            
            val contractors = snapshot.documents.mapNotNull { doc ->
                try {
                    val locationMap = doc.get("location") as? Map<*, *>
                    UserProfile(
                        id = doc.id,
                        userId = doc.id,
                        name = doc.getString("name") ?: "",
                        email = doc.getString("email") ?: "",
                        phone = doc.getString("phone") ?: "",
                        role = UserType.CONTRACTOR,
                        location = if (locationMap != null) {
                            Location(
                                latitude = (locationMap["latitude"] as? Double) ?: 0.0,
                                longitude = (locationMap["longitude"] as? Double) ?: 0.0,
                                city = (locationMap["city"] as? String) ?: "",
                                area = (locationMap["area"] as? String) ?: ""
                            )
                        } else {
                            Location()
                        }
                    )
                } catch (e: Exception) {
                    null
                }
            }
            
            // Sort by distance
            val sorted = if (companionLocation.isValid()) {
                contractors.sortedBy { it.location.distanceTo(companionLocation) }
            } else {
                contractors
            }
            
            // Update cursor
            if (snapshot.documents.isNotEmpty()) {
                lastDocument = snapshot.documents.last()
            }
            
            emit(Resource.Success(SearchResult(
                contractors = sorted,
                hasMore = snapshot.documents.size >= PAGE_SIZE
            )))
            
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Search failed"))
        }
    }
    
    /**
     * Reset pagination cursor
     */
    fun resetPagination() {
        lastDocument = null
    }
    
    data class SearchResult(
        val contractors: List<UserProfile>,
        val hasMore: Boolean
    )
}
