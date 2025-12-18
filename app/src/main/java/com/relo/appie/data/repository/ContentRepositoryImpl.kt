package com.relo.appie.data.repository

import com.relo.appie.data.local.dao.ContentDao
import com.relo.appie.data.local.entity.toContentItem
import com.relo.appie.data.local.entity.toEntity
import com.relo.appie.data.remote.api.ContentApi
import com.relo.appie.data.remote.dto.toContentItem
import com.relo.appie.domain.model.ContentItem
import com.relo.appie.domain.repository.ContentRepository
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ContentRepositoryImpl @Inject constructor(
    private val contentApi: ContentApi,
    private val contentDao: ContentDao
) : ContentRepository {

    override fun getContent(): Flow<Resource<List<ContentItem>>> = flow {
        emit(Resource.Loading())

        // First, emit cached data
        val cachedContent = contentDao.getAllContent().map { entities ->
            entities.map { it.toContentItem() }
        }

        cachedContent.collect { cached ->
            if (cached.isNotEmpty()) {
                emit(Resource.Success(cached))
            }

            // Then fetch from network
            try {
                val response = contentApi.getContent()
                if (response.isSuccessful) {
                    response.body()?.let { dtoList ->
                        val items = dtoList.map { it.toContentItem() }
                        // Cache the data
                        contentDao.insertAll(items.map { it.toEntity() })
                        emit(Resource.Success(items))
                    }
                } else {
                    emit(Resource.Error("Failed to load content", cached))
                }
            } catch (e: Exception) {
                emit(Resource.Error(e.localizedMessage ?: "Unknown error", cached))
            }
        }
    }

    override suspend fun getContentById(id: String): Resource<ContentItem> {
        return try {
            val cached = contentDao.getContentById(id)
            if (cached != null) {
                Resource.Success(cached.toContentItem())
            } else {
                Resource.Error("Content not found")
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Unknown error")
        }
    }

    override suspend fun refreshContent() {
        try {
            val response = contentApi.getContent()
            if (response.isSuccessful) {
                response.body()?.let { dtoList ->
                    val items = dtoList.map { it.toContentItem() }
                    contentDao.deleteAll()
                    contentDao.insertAll(items.map { it.toEntity() })
                }
            }
        } catch (e: Exception) {
            // Handle error silently for refresh
        }
    }

    override suspend fun toggleFavorite(id: String) {
        contentDao.toggleFavorite(id)
    }
}
