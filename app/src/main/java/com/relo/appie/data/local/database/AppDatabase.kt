package com.relo.appie.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.relo.appie.data.local.dao.ContentDao
import com.relo.appie.data.local.entity.ContentEntity

@Database(
    entities = [ContentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao
}
