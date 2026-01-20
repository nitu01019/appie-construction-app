package com.relo.appie.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.relo.appie.data.local.dao.AttendanceQueueDao
import com.relo.appie.data.local.dao.ContentDao
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.local.dao.VoiceReminderDao
import com.relo.appie.data.local.entity.AttendanceQueueEntity
import com.relo.appie.data.local.entity.ContentEntity
import com.relo.appie.data.local.entity.MessageEntity
import com.relo.appie.data.local.entity.VoiceReminderEntity
import com.relo.appie.data.local.util.Converters

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * APP DATABASE - Room Database for Offline Storage
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Entities:
 * - ContentEntity: Cached content items
 * - MessageEntity: Offline message queue
 * - VoiceReminderEntity: Voice reminders
 * - AttendanceQueueEntity: Offline attendance queue (check-in/check-out)
 * 
 * Version History:
 * - v4: Added MessageEntity, VoiceReminderEntity
 * - v5: Added AttendanceQueueEntity for offline attendance
 * - v6: Schema updates for AttendanceQueueEntity (debug features)
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Database(
    entities = [
        ContentEntity::class, 
        MessageEntity::class, 
        VoiceReminderEntity::class,
        AttendanceQueueEntity::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao
    abstract fun messageDao(): MessageDao
    abstract fun voiceReminderDao(): VoiceReminderDao
    abstract fun attendanceQueueDao(): AttendanceQueueDao
}
