package com.relo.appie.domain.model

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.GeoPoint
import com.google.firebase.firestore.ServerTimestamp

/**
 * Project model as per PRD Feature 3: Project Management
 * @Immutable - Compose stability optimization for project lists
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@Immutable
data class Project(
    val projectId: String = "",
    val userId: String = "",
    val projectName: String = "",
    val photos: List<ProjectPhoto> = emptyList(),
    val location: String = "",
    val coordinates: GeoPoint? = null,
    val clientName: String = "",
    val clientContact: String = "",
    val projectType: ProjectType = ProjectType.RESIDENTIAL,
    @ServerTimestamp val startDate: Timestamp? = null,
    @ServerTimestamp val expectedEndDate: Timestamp? = null,
    val estimatedBudget: Double = 0.0,
    val contractAmount: Double = 0.0,
    @Deprecated("Do not use. Use derived calculation from expenses collection instead.")
    val totalExpenses: Double = 0.0,
    
    val totalIncome: Double = 0.0,
    val status: ProjectStatus = ProjectStatus.PLANNING,
    val progress: Int = 0, // 0-100%
    val description: String = "",
    val assignedWorkerIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
data class ProjectPhoto(
    val photoId: String = "",
    val url: String = "",
    val thumbnail: String = "",
    @ServerTimestamp val uploadedAt: Timestamp? = null
)

enum class ProjectType {
    RESIDENTIAL,
    COMMERCIAL,
    RENOVATION,
    OTHER
}

enum class ProjectStatus {
    PLANNING,
    ONGOING,
    COMPLETED,
    ON_HOLD,
    CANCELLED
}
