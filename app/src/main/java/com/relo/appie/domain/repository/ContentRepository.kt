package com.relo.appie.domain.repository

import com.relo.appie.domain.model.ContentItem
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow

interface ContentRepository {
    fun getContent(): Flow<Resource<List<ContentItem>>>
    suspend fun getContentById(id: String): Resource<ContentItem>
    suspend fun refreshContent()
    suspend fun toggleFavorite(id: String)
}
