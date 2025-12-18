package com.relo.appie.domain.repository

import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun getAllProjects(contractorId: String): Flow<Resource<List<Project>>>
    fun getRunningProjects(contractorId: String): Flow<Resource<List<Project>>>
    fun getProjectById(projectId: String): Flow<Resource<Project>>
    suspend fun addProject(project: Project): Flow<Resource<Project>>
    suspend fun updateProject(project: Project): Flow<Resource<Project>>
    suspend fun deleteProject(projectId: String): Flow<Resource<Boolean>>
    suspend fun updateProjectStatus(projectId: String, status: ProjectStatus): Flow<Resource<Boolean>>
}
