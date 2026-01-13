package com.relo.appie.data.service

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.relo.appie.data.media.MediaManager
import com.relo.appie.data.media.VoiceRecordingResult
import com.relo.appie.data.remote.FirestoreChatDataSource
import com.relo.appie.domain.model.ChatFolderType
import com.relo.appie.domain.model.MessageType
import com.relo.appie.domain.model.SenderRole
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * CHAT MEDIA SERVICE - Unified Media Handling for Chat
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * RESPONSIBILITIES:
 * 1. Voice Recording - Start/Stop/Cancel voice notes
 * 2. Image Sending - Compress & upload images
 * 3. Video Sending - Process & upload videos with thumbnails
 * 4. Document Sending - Handle PDFs, APKs, and other files
 * 5. Upload Progress - Real-time progress tracking
 * 
 * ARCHITECTURE:
 * ┌─────────────────────────────────────────────────────────────────────────────┐
 * │                         MEDIA SENDING FLOW                                  │
 * ├─────────────────────────────────────────────────────────────────────────────┤
 * │ 1. User selects media (image/video/doc) or records voice                   │
 * │ 2. Media processed locally (compressed, thumbnail generated)               │
 * │ 3. Upload to Firebase Storage with progress tracking                       │
 * │ 4. Get download URL                                                        │
 * │ 5. Save message to Firestore with media URL                                │
 * │ 6. Message appears in real-time for all recipients                         │
 * └─────────────────────────────────────────────────────────────────────────────┘
 * 
 * STORAGE PATHS:
 * - Global Chat: chat_media/global/{managerId}/{messageId}/[media|thumbnail]
 * - Project Chat: chat_media/projects/{projectId}/{messageId}/[media|thumbnail]
 * 
 * SECURITY:
 * - All uploads authenticated via Firebase Auth
 * - Storage rules restrict access by user role
 * - File size limits enforced client-side
 * 
 * SCALABILITY:
 * - Firebase Storage auto-scales (CDN backed)
 * - Compression reduces bandwidth by 70-90%
 * - Thumbnails enable fast previews
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class ChatMediaService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaManager: MediaManager,
    private val firestoreDataSource: FirestoreChatDataSource,
    private val auth: FirebaseAuth,
    private val storage: FirebaseStorage
) {
    companion object {
        private const val TAG = "ChatMediaService"
        
        // Storage paths
        private const val CHAT_MEDIA_ROOT = "chat_media"
        private const val GLOBAL_FOLDER = "global"
        private const val PROJECTS_FOLDER = "projects"
        
        // MIME types
        private const val MIME_IMAGE_JPEG = "image/jpeg"
        private const val MIME_VIDEO_MP4 = "video/mp4"
        private const val MIME_AUDIO_M4A = "audio/mp4"
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // STATE
    // ═══════════════════════════════════════════════════════════════════════════

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDuration = MutableStateFlow(0)
    val recordingDuration: StateFlow<Int> = _recordingDuration.asStateFlow()

    private val _uploadProgress = MutableStateFlow(0f)
    val uploadProgress: StateFlow<Float> = _uploadProgress.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private var currentRecordingResult: VoiceRecordingResult? = null

    // ═══════════════════════════════════════════════════════════════════════════
    // 🎙️ VOICE RECORDING
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Start recording a voice note
     */
    fun startVoiceRecording(): Result<Unit> {
        return try {
            val result = mediaManager.startVoiceRecording()
            if (result.isSuccess) {
                _isRecording.value = true
                _recordingDuration.value = 0
                android.util.Log.d(TAG, "🎙️ Voice recording started")
                Result.success(Unit)
            } else {
                Result.failure(result.exceptionOrNull() ?: Exception("Failed to start recording"))
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to start recording: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Stop recording and get the result (don't send yet)
     */
    fun stopVoiceRecording(): Result<VoiceRecordingResult> {
        return try {
            val result = mediaManager.stopVoiceRecording()
            _isRecording.value = false
            
            if (result.isSuccess) {
                currentRecordingResult = result.getOrNull()
                android.util.Log.d(TAG, "🎙️ Voice recording stopped: ${currentRecordingResult?.durationSec}s")
            }
            result
        } catch (e: Exception) {
            _isRecording.value = false
            android.util.Log.e(TAG, "❌ Failed to stop recording: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Cancel the current recording
     */
    fun cancelVoiceRecording() {
        mediaManager.cancelVoiceRecording()
        _isRecording.value = false
        _recordingDuration.value = 0
        currentRecordingResult = null
        android.util.Log.d(TAG, "🎙️ Voice recording cancelled")
    }

    /**
     * Get current recording amplitude for waveform visualization
     */
    fun getRecordingAmplitude(): Int {
        return mediaManager.getRecordingAmplitude()
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📤 SEND VOICE NOTE
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Send voice note to Global Chat
     */
    suspend fun sendVoiceToGlobalChat(
        managerId: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole
    ): Result<String> = withContext(Dispatchers.IO) {
        val recording = currentRecordingResult
            ?: return@withContext Result.failure(Exception("No recording available"))
        
        sendMediaToGlobalChat(
            managerId = managerId,
            file = recording.file,
            type = MessageType.AUDIO,
            mimeType = MIME_AUDIO_M4A,
            senderName = senderName,
            senderPhoto = senderPhoto,
            senderRole = senderRole,
            durationSec = recording.durationSec,
            waveform = recording.waveform
        ).also {
            currentRecordingResult = null
        }
    }

    /**
     * Send voice note to Project Chat
     */
    suspend fun sendVoiceToProjectChat(
        projectId: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole
    ): Result<String> = withContext(Dispatchers.IO) {
        val recording = currentRecordingResult
            ?: return@withContext Result.failure(Exception("No recording available"))
        
        sendMediaToProjectChat(
            projectId = projectId,
            file = recording.file,
            type = MessageType.AUDIO,
            mimeType = MIME_AUDIO_M4A,
            senderName = senderName,
            senderPhoto = senderPhoto,
            senderRole = senderRole,
            durationSec = recording.durationSec,
            waveform = recording.waveform
        ).also {
            currentRecordingResult = null
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📤 SEND IMAGE
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Send image to Global Chat
     * Compresses image before upload
     */
    suspend fun sendImageToGlobalChat(
        managerId: String,
        imageUri: Uri,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        caption: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        _isSending.value = true
        _uploadProgress.value = 0f
        
        try {
            // Compress image
            android.util.Log.d(TAG, "🖼️ Compressing image...")
            val compressionResult = mediaManager.compressImage(imageUri)
            if (compressionResult.isFailure) {
                return@withContext Result.failure(compressionResult.exceptionOrNull()!!)
            }
            
            val compressed = compressionResult.getOrThrow()
            
            sendMediaToGlobalChat(
                managerId = managerId,
                file = compressed.compressedFile,
                thumbnailFile = compressed.thumbnailFile,
                type = MessageType.IMAGE,
                mimeType = MIME_IMAGE_JPEG,
                senderName = senderName,
                senderPhoto = senderPhoto,
                senderRole = senderRole,
                width = compressed.width,
                height = compressed.height,
                caption = caption
            )
        } finally {
            _isSending.value = false
        }
    }

    /**
     * Send image to Project Chat
     */
    suspend fun sendImageToProjectChat(
        projectId: String,
        imageUri: Uri,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        caption: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        _isSending.value = true
        _uploadProgress.value = 0f
        
        try {
            // Compress image
            android.util.Log.d(TAG, "🖼️ Compressing image for project chat...")
            val compressionResult = mediaManager.compressImage(imageUri)
            if (compressionResult.isFailure) {
                return@withContext Result.failure(compressionResult.exceptionOrNull()!!)
            }
            
            val compressed = compressionResult.getOrThrow()
            
            sendMediaToProjectChat(
                projectId = projectId,
                file = compressed.compressedFile,
                thumbnailFile = compressed.thumbnailFile,
                type = MessageType.IMAGE,
                mimeType = MIME_IMAGE_JPEG,
                senderName = senderName,
                senderPhoto = senderPhoto,
                senderRole = senderRole,
                width = compressed.width,
                height = compressed.height,
                caption = caption
            )
        } finally {
            _isSending.value = false
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📤 SEND VIDEO
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Send video to Global Chat
     */
    suspend fun sendVideoToGlobalChat(
        managerId: String,
        videoUri: Uri,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        caption: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        _isSending.value = true
        _uploadProgress.value = 0f
        
        try {
            // Process video (get metadata + thumbnail)
            android.util.Log.d(TAG, "🎬 Processing video...")
            val processResult = mediaManager.processVideo(videoUri)
            if (processResult.isFailure) {
                return@withContext Result.failure(processResult.exceptionOrNull()!!)
            }
            
            val processed = processResult.getOrThrow()
            
            sendMediaToGlobalChat(
                managerId = managerId,
                file = processed.videoFile,
                thumbnailFile = processed.thumbnailFile,
                type = MessageType.VIDEO,
                mimeType = MIME_VIDEO_MP4,
                senderName = senderName,
                senderPhoto = senderPhoto,
                senderRole = senderRole,
                width = processed.width,
                height = processed.height,
                durationSec = processed.durationSec,
                caption = caption
            )
        } finally {
            _isSending.value = false
        }
    }

    /**
     * Send video to Project Chat
     */
    suspend fun sendVideoToProjectChat(
        projectId: String,
        videoUri: Uri,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        caption: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        _isSending.value = true
        _uploadProgress.value = 0f
        
        try {
            android.util.Log.d(TAG, "🎬 Processing video for project chat...")
            val processResult = mediaManager.processVideo(videoUri)
            if (processResult.isFailure) {
                return@withContext Result.failure(processResult.exceptionOrNull()!!)
            }
            
            val processed = processResult.getOrThrow()
            
            sendMediaToProjectChat(
                projectId = projectId,
                file = processed.videoFile,
                thumbnailFile = processed.thumbnailFile,
                type = MessageType.VIDEO,
                mimeType = MIME_VIDEO_MP4,
                senderName = senderName,
                senderPhoto = senderPhoto,
                senderRole = senderRole,
                width = processed.width,
                height = processed.height,
                durationSec = processed.durationSec,
                caption = caption
            )
        } finally {
            _isSending.value = false
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 📤 SEND DOCUMENT (PDF, APK, etc.)
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Send document to Global Chat
     */
    suspend fun sendDocumentToGlobalChat(
        managerId: String,
        documentUri: Uri,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole
    ): Result<String> = withContext(Dispatchers.IO) {
        _isSending.value = true
        _uploadProgress.value = 0f
        
        try {
            android.util.Log.d(TAG, "📄 Processing document...")
            val processResult = mediaManager.processDocument(documentUri)
            if (processResult.isFailure) {
                return@withContext Result.failure(processResult.exceptionOrNull()!!)
            }
            
            val processed = processResult.getOrThrow()
            
            sendMediaToGlobalChat(
                managerId = managerId,
                file = processed.file,
                type = MessageType.DOCUMENT,
                mimeType = processed.mimeType,
                senderName = senderName,
                senderPhoto = senderPhoto,
                senderRole = senderRole,
                fileName = processed.fileName,
                fileSize = processed.fileSizeBytes
            )
        } finally {
            _isSending.value = false
        }
    }

    /**
     * Send document to Project Chat
     */
    suspend fun sendDocumentToProjectChat(
        projectId: String,
        documentUri: Uri,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole
    ): Result<String> = withContext(Dispatchers.IO) {
        _isSending.value = true
        _uploadProgress.value = 0f
        
        try {
            android.util.Log.d(TAG, "📄 Processing document for project chat...")
            val processResult = mediaManager.processDocument(documentUri)
            if (processResult.isFailure) {
                return@withContext Result.failure(processResult.exceptionOrNull()!!)
            }
            
            val processed = processResult.getOrThrow()
            
            sendMediaToProjectChat(
                projectId = projectId,
                file = processed.file,
                type = MessageType.DOCUMENT,
                mimeType = processed.mimeType,
                senderName = senderName,
                senderPhoto = senderPhoto,
                senderRole = senderRole,
                fileName = processed.fileName,
                fileSize = processed.fileSizeBytes
            )
        } finally {
            _isSending.value = false
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 🔧 CORE MEDIA SENDING LOGIC
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Core function to send any media to Global Chat
     */
    private suspend fun sendMediaToGlobalChat(
        managerId: String,
        file: File,
        type: MessageType,
        mimeType: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        thumbnailFile: File? = null,
        width: Int = 0,
        height: Int = 0,
        durationSec: Int = 0,
        waveform: List<Int>? = null,
        fileName: String? = null,
        fileSize: Long = 0,
        caption: String? = null
    ): Result<String> {
        val userId = auth.currentUser?.uid
            ?: return Result.failure(Exception("User not logged in"))
        
        val messageId = UUID.randomUUID().toString()
        val storagePath = "$CHAT_MEDIA_ROOT/$GLOBAL_FOLDER/$managerId/$messageId"
        
        return try {
            android.util.Log.d(TAG, "☁️ Uploading media to global chat: $storagePath")
            
            // Upload thumbnail first (if exists)
            var thumbnailUrl: String? = null
            if (thumbnailFile != null && thumbnailFile.exists()) {
                val thumbResult = mediaManager.uploadMedia(
                    file = thumbnailFile,
                    path = "$storagePath/thumbnail.jpg",
                    mimeType = MIME_IMAGE_JPEG
                )
                thumbnailUrl = thumbResult.getOrNull()
            }
            
            // Upload main media with progress
            val mediaResult = mediaManager.uploadMedia(
                file = file,
                path = "$storagePath/media",
                mimeType = mimeType,
                onProgress = { progress ->
                    _uploadProgress.value = progress
                }
            )
            
            if (mediaResult.isFailure) {
                return Result.failure(mediaResult.exceptionOrNull()!!)
            }
            
            val mediaUrl = mediaResult.getOrThrow()
            
            // Save message to Firestore
            android.util.Log.d(TAG, "💾 Saving media message to Firestore...")
            firestoreDataSource.sendGlobalMediaMessage(
                managerId = managerId,
                senderId = userId,
                senderName = senderName,
                senderPhoto = senderPhoto,
                senderRole = senderRole,
                type = type,
                mediaUrl = mediaUrl,
                thumbnailUrl = thumbnailUrl,
                width = width,
                height = height,
                durationSec = durationSec,
                waveform = waveform,
                fileName = fileName,
                fileSize = fileSize,
                caption = caption
            )
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to send media: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Core function to send any media to Project Chat
     */
    private suspend fun sendMediaToProjectChat(
        projectId: String,
        file: File,
        type: MessageType,
        mimeType: String,
        senderName: String,
        senderPhoto: String?,
        senderRole: SenderRole,
        thumbnailFile: File? = null,
        width: Int = 0,
        height: Int = 0,
        durationSec: Int = 0,
        waveform: List<Int>? = null,
        fileName: String? = null,
        fileSize: Long = 0,
        caption: String? = null
    ): Result<String> {
        val userId = auth.currentUser?.uid
            ?: return Result.failure(Exception("User not logged in"))
        
        val messageId = UUID.randomUUID().toString()
        val storagePath = "$CHAT_MEDIA_ROOT/$PROJECTS_FOLDER/$projectId/$messageId"
        
        return try {
            android.util.Log.d(TAG, "☁️ Uploading media to project chat: $storagePath")
            
            // Upload thumbnail first (if exists)
            var thumbnailUrl: String? = null
            if (thumbnailFile != null && thumbnailFile.exists()) {
                val thumbResult = mediaManager.uploadMedia(
                    file = thumbnailFile,
                    path = "$storagePath/thumbnail.jpg",
                    mimeType = MIME_IMAGE_JPEG
                )
                thumbnailUrl = thumbResult.getOrNull()
            }
            
            // Upload main media with progress
            val mediaResult = mediaManager.uploadMedia(
                file = file,
                path = "$storagePath/media",
                mimeType = mimeType,
                onProgress = { progress ->
                    _uploadProgress.value = progress
                }
            )
            
            if (mediaResult.isFailure) {
                return Result.failure(mediaResult.exceptionOrNull()!!)
            }
            
            val mediaUrl = mediaResult.getOrThrow()
            
            // Save message to Firestore
            android.util.Log.d(TAG, "💾 Saving media message to Firestore...")
            firestoreDataSource.sendProjectMediaMessage(
                projectId = projectId,
                senderId = userId,
                senderName = senderName,
                senderPhoto = senderPhoto,
                senderRole = senderRole,
                type = type,
                mediaUrl = mediaUrl,
                thumbnailUrl = thumbnailUrl,
                width = width,
                height = height,
                durationSec = durationSec,
                waveform = waveform,
                fileName = fileName,
                fileSize = fileSize,
                caption = caption
            )
        } catch (e: Exception) {
            android.util.Log.e(TAG, "❌ Failed to send media: ${e.message}")
            Result.failure(e)
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 🧹 CLEANUP
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Clean up temporary files
     */
    fun cleanup() {
        mediaManager.cleanupTempFiles()
        currentRecordingResult = null
        _uploadProgress.value = 0f
        _isSending.value = false
    }
}
