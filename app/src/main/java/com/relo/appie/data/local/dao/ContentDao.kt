package com.relo.appie.data.local.dao

import androidx.room.*
import com.relo.appie.data.local.entity.ContentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentDao {
    
    @Query("SELECT * FROM content ORDER BY date DESC")
    fun getAllContent(): Flow<List<ContentEntity>>
    
    @Query("SELECT * FROM content WHERE id = :id")
    suspend fun getContentById(id: String): ContentEntity?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(content: List<ContentEntity>)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(content: ContentEntity)
    
    @Query("DELETE FROM content")
    suspend fun deleteAll()
    
    @Query("UPDATE content SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: String)
    
    @Query("SELECT * FROM content WHERE isFavorite = 1")
    fun getFavorites(): Flow<List<ContentEntity>>
}
