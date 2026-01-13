package com.relo.appie.data.local.util

import androidx.room.TypeConverter
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType

class Converters {

    @TypeConverter
    fun fromMessageType(value: MessageType): String {
        return value.name
    }

    @TypeConverter
    fun toMessageType(value: String): MessageType {
        return try {
            MessageType.valueOf(value)
        } catch (e: Exception) {
            MessageType.TEXT // Fallback
        }
    }

    @TypeConverter
    fun fromMessageStatus(value: MessageStatus): String {
        return value.name
    }

    @TypeConverter
    fun toMessageStatus(value: String): MessageStatus {
        return try {
            MessageStatus.valueOf(value)
        } catch (e: Exception) {
            MessageStatus.PENDING // Fallback
        }
    }
}
