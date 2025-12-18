package com.relo.appie.data.repository

import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.domain.repository.ProjectRepository
import com.relo.appie.util.Resource
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class ProjectRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : ProjectRepository {

    private val projectsCollection = "projects"

    override fun getAllProjects(contractorId: String): Flow<Resource<List<Project>>> = flow {
        emit(Resource.Loading())
        
        try {
            val snapshot = firestore.collection(projectsCollection)
                .whereEqualTo("contractorId", contractorId)
                .get()
                .await()

            val projects = snapshot.documents.mapNotNull { 
                it.toObject(Project::class.java) 
            }
            
            emit(Resource.Success(projects))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load projects"))
        }
    }

    override fun getRunningProjects(contractorId: String): Flow<Resource<List<Project>>> = flow {
        emit(Resource.Loading())
        
        try {
            val snapshot = firestore.collection(projectsCollection)
                .whereEqualTo("contractorId", contractorId)
                .whereEqualTo("status", ProjectStatus.ONGOING.name)
                .get()
                .await()

            val projects = snapshot.documents.mapNotNull { 
                it.toObject(Project::class.java) 
            }
            
            emit(Resource.Success(projects))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load running projects"))
        }
    }

    override fun getProjectById(projectId: String): Flow<Resource<Project>> = flow {
        emit(Resource.Loading())
        
        try {
            val doc = firestore.collection(projectsCollection)
                .document(projectId)
                .get()
                .await()

            val project = doc.toObject(Project::class.java)
            if (project != null) {
                emit(Resource.Success(project))
            } else {
                emit(Resource.Error("Project not found"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to load project"))
        }
    }

    override suspend fun addProject(project: Project): Flow<Resource<Project>> = flow {
        emit(Resource.Loading())
        
        try {
            val docRef = firestore.collection(projectsCollection).document()
            val projectWithId = project.copy(projectId = docRef.id)
            
            docRef.set(projectWithId).await()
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
            
            emit(Resource.Success(true))
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Failed to update project status"))
        }
    }
}
