package com.relo.appie.data.local.dao

import androidx.room.*
import com.relo.appie.data.local.entity.VoiceReminderEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO for Voice Reminders
 * Supports offline-first architecture
 */
@Dao
interface VoiceReminderDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: VoiceReminderEntity)
    
    @Query("SELECT * FROM voice_reminders WHERE userId = :userId ORDER BY reminderTimeMillis ASC")
    fun getAllByUser(userId: String): Flow<List<VoiceReminderEntity>>
    
    @Query("SELECT * FROM voice_reminders WHERE userId = :userId AND isCompleted = 0 ORDER BY reminderTimeMillis ASC")
    fun getPendingByUser(userId: String): Flow<List<VoiceReminderEntity>>
    
    @Query("SELECT * FROM voice_reminders WHERE id = :id")
    suspend fun getById(id: String): VoiceReminderEntity?
    
    @Query("UPDATE voice_reminders SET isCompleted = 1 WHERE id = :id")
    suspend fun markComplete(id: String)
    
    @Query("UPDATE voice_reminders SET isNotified = 1 WHERE id = :id")
    suspend fun markNotified(id: String)
    
    @Query("DELETE FROM voice_reminders WHERE id = :id")
    suspend fun delete(id: String)
    
    @Query("DELETE FROM voice_reminders WHERE isCompleted = 1 AND createdAt < :beforeTimestamp")
    suspend fun deleteOldCompleted(beforeTimestamp: Long)
    
    /**
     * Delete ALL voice reminders (for logout - complete data isolation)
     */
    @Query("DELETE FROM voice_reminders")
    suspend fun deleteAll()
}
