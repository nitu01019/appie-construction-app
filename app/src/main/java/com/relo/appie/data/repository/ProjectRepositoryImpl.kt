package com.relo.appie.data.repository

import com.relo.appie.data.cache.CacheManager
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.util.Resource
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class ProjectRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheManager: CacheManager
) : ProjectRepository {

    private val projectsCollection = "projects"

    override fun getAllProjects(contractorId: String): Flow<Resource<List<Project>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(projectsCollection)
            .whereEqualTo("userId", contractorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val projects = snapshot.documents.mapNotNull { 
                        it.toObject(Project::class.java) 
                    }
                    trySend(Resource.Success(projects))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getRunningProjects(contractorId: String): Flow<Resource<List<Project>>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(projectsCollection)
            .whereEqualTo("userId", contractorId)
            .whereEqualTo("status", ProjectStatus.ONGOING.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val projects = snapshot.documents.mapNotNull { 
                        it.toObject(Project::class.java) 
                    }
                    trySend(Resource.Success(projects))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override fun getProjectById(projectId: String): Flow<Resource<Project>> = callbackFlow {
        trySend(Resource.Loading())
        
        val registration = firestore.collection(projectsCollection)
            .document(projectId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Resource.Error(error.message ?: "Sync error"))
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    val project = snapshot.toObject(Project::class.java)
                    if (project != null) {
                        trySend(Resource.Success(project))
                    } else {
                        trySend(Resource.Error("Project logic error"))
                    }
                } else {
                    trySend(Resource.Error("Project not found"))
                }
            }
            
        awaitClose { registration.remove() }
    }

    override suspend fun addProject(project: Project): Flow<Resource<Project>> = flow {
        emit(Resource.Loading())
        
        try {
            val docRef = firestore.collection(projectsCollection).document()
            val projectWithId = project.copy(projectId = docRef.id)
            
            docRef.set(projectWithId).await()
            
            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_PROJECTS)
            
            emit(Resource.Success(projectWithId))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to add project"))
        }
    }

    override suspend fun updateProject(project: Project): Flow<Resource<Project>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(projectsCollection)
                .document(project.projectId)
                .set(project)
                .await()
            
            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_PROJECTS)
            
            emit(Resource.Success(project))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update project"))
        }
    }

    override suspend fun deleteProject(projectId: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(projectsCollection)
                .document(projectId)
                .delete()
                .await()
            
            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_PROJECTS)
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to delete project"))
        }
    }

    override suspend fun updateProjectStatus(projectId: String, status: ProjectStatus): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading())
        
        try {
            firestore.collection(projectsCollection)
                .document(projectId)
                .update("status", status.name)
                .await()
            
            // Invalidate cache
            cacheManager.invalidatePrefix(CacheManager.KEY_PROJECTS)
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update project status"))
        }
    }
}
