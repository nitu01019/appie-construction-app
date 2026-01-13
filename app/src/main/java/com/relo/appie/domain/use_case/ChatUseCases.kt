package com.relo.appie.domain.use_case

import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.repository.ChatRepository
import java.io.File

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHAT USE CASES
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Clean Architecture use cases for chat operations.
 * Each use case handles a single operation with validation.
 */

/**
 * Send text message to Global Chat
 */
class SendTextMessageUseCase(
    private val repository: ChatRepository
) {
    suspend operator fun invoke(text: String): Result<String> {
        if (text.isBlank()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        return repository.sendGlobalMessage(text)
    }
}

/**
 * Send text message to Project Chat
 */
class SendProjectMessageUseCase(
    private val repository: ChatRepository
) {
    suspend operator fun invoke(projectId: String, text: String): Result<String> {
        if (text.isBlank()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        if (projectId.isBlank()) return Result.failure(IllegalArgumentException("Project ID required"))
        return repository.sendProjectMessage(projectId, text)
    }
}

/**
 * Send voice note to Global Chat
 */
class SendVoiceNoteUseCase(
    private val repository: ChatRepository
) {
    suspend operator fun invoke(
        audioFile: File, 
        durationSec: Int, 
        waveform: List<Int>
    ): Result<String> {
        if (!audioFile.exists()) return Result.failure(IllegalArgumentException("File not found"))
        
        return repository.sendGlobalMedia(
            file = audioFile,
            type = MessageType.AUDIO,
            durationSec = durationSec,
            waveform = waveform
        )
    }
}

/**
 * Send voice note to Project Chat
 */
class SendProjectVoiceNoteUseCase(
    private val repository: ChatRepository
) {
    suspend operator fun invoke(
        projectId: String,
        audioFile: File, 
        durationSec: Int, 
        waveform: List<Int>
    ): Result<String> {
        if (!audioFile.exists()) return Result.failure(IllegalArgumentException("File not found"))
        if (projectId.isBlank()) return Result.failure(IllegalArgumentException("Project ID required"))
        
        return repository.sendProjectMedia(
            projectId = projectId,
            file = audioFile,
            type = MessageType.AUDIO,
            durationSec = durationSec,
            waveform = waveform
        )
    }
}
