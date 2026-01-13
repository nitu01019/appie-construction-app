package com.relo.appie.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.relo.appie.data.local.dao.ContentDao
import com.relo.appie.data.local.dao.MessageDao
import com.relo.appie.data.local.dao.VoiceReminderDao
import com.relo.appie.data.local.entity.ContentEntity
import com.relo.appie.data.local.entity.MessageEntity
import com.relo.appie.data.local.entity.VoiceReminderEntity
import com.relo.appie.data.local.util.Converters

@Database(
    entities = [ContentEntity::class, MessageEntity::class, VoiceReminderEntity::class],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao
    abstract fun messageDao(): MessageDao
    abstract fun voiceReminderDao(): VoiceReminderDao
}
