package com.relo.appie.data.local.util

import androidx.room.TypeConverter
import com.relo.appie.data.local.entity.AttendanceType
import com.relo.appie.data.local.entity.QueueStatus
import com.relo.appie.domain.model.MessageStatus
import com.relo.appie.domain.model.MessageType

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ROOM TYPE CONVERTERS - Enum to String conversion for Room Database
 * ═══════════════════════════════════════════════════════════════════════════════
 */
class Converters {

    // ═══════════════════════════════════════════════════════════════════════════
    // MESSAGE CONVERTERS
    // ═══════════════════════════════════════════════════════════════════════════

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

    // ═══════════════════════════════════════════════════════════════════════════
    // ATTENDANCE QUEUE CONVERTERS
    // ═══════════════════════════════════════════════════════════════════════════

    @TypeConverter
    fun fromAttendanceType(value: AttendanceType): String {
        return value.name
    }

    @TypeConverter
    fun toAttendanceType(value: String): AttendanceType {
        return try {
            AttendanceType.valueOf(value)
        } catch (e: Exception) {
            AttendanceType.CHECK_IN // Fallback
        }
    }

    @TypeConverter
    fun fromQueueStatus(value: QueueStatus): String {
        return value.name
    }

    @TypeConverter
    fun toQueueStatus(value: String): QueueStatus {
        return try {
            QueueStatus.valueOf(value)
        } catch (e: Exception) {
            QueueStatus.PENDING // Fallback
        }
    }
}
