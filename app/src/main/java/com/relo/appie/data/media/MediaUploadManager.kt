package com.relo.appie.data.media

import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.MimeTypeMap
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.relo.appie.domain.model.MessageType
import com.relo.appie.util.NetworkStateManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 📤 MEDIA UPLOAD MANAGER - Enterprise-Grade Media Upload with Progress & Retry
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Handles all media uploads to Firebase Storage with:
 * - Progress tracking
 * - Automatic retry with exponential backoff
 * - Image compression before upload
 * - Thumbnail generation
 * - Concurrent upload management
 * - Offline queue support
 * - Upload cancellation
 * 
 * ARCHITECTURE:
 * ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
 * │                                                                                                 │
 * │   Media File ──▶ Compress ──▶ Generate Thumbnail ──▶ Upload Queue ──▶ Firebase Storage         │
 * │                                                            │                                    │
 * │                                                            ├──▶ Progress Updates               │
 * │                                                            └──▶ Retry on Failure               │
 * │                                                                                                 │
 * └─────────────────────────────────────────────────────────────────────────────────────────────────┘
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
@Singleton
class MediaUploadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val networkStateManager: NetworkStateManager
) {
    companion object {
        private const val TAG = "MediaUploadManager"
        
        // Upload configuration
        private const val MAX_CONCURRENT_UPLOADS = 3
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val INITIAL_RETRY_DELAY_MS = 1000L
        private const val MAX_RETRY_DELAY_MS = 30000L
        
        // Size limits
        private const val MAX_IMAGE_SIZE_MB = 10
        private const val MAX_VIDEO_SIZE_MB = 50
        private const val MAX_DOCUMENT_SIZE_MB = 25
        private const val MAX_AUDIO_SIZE_MB = 16
        
        // Compression settings
        private const val TARGET_IMAGE_WIDTH = 1920
        private const val TARGET_IMAGE_QUALITY = 85
        private const val THUMBNAIL_SIZE = 200
    }
    
    private val storage = FirebaseStorage.getInstance()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    // Active uploads tracking
    private val activeUploads = ConcurrentHashMap<String, UploadTask>()
    private val uploadStates = ConcurrentHashMap<String, MutableStateFlow<UploadState>>()
    
    // Upload queue for offline support
    private val _uploadQueue = MutableStateFlow<List<PendingUpload>>(emptyList())
    val uploadQueue: StateFlow<List<PendingUpload>> = _uploadQueue.asStateFlow()
    
    // Overall upload status
    private val _activeUploadCount = MutableStateFlow(0)
    val activeUploadCount: StateFlow<Int> = _activeUploadCount.asStateFlow()
    
    init {
        // Monitor network state and resume uploads when online
        scope.launch {
            networkStateManager.isOnline.collect { isOnline ->
                if (isOnline) {
                    resumePendingUploads()
                }
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // UPLOAD OPERATIONS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Upload media file and return download URL
     * @param uri Local file URI
     * @param messageId Associated message ID
     * @param messageType Type of message (IMAGE, VIDEO, AUDIO, DOCUMENT)
     * @param chatId Chat ID for organization
     * @return Flow of UploadState for progress tracking
     */
    fun uploadMedia(
        uri: Uri,
        messageId: String,
        messageType: MessageType,
        chatId: String
    ): Flow<UploadState> {
        val uploadId = messageId
        
        // Create state flow for this upload
        val stateFlow = MutableStateFlow<UploadState>(UploadState.Preparing)
        uploadStates[uploadId] = stateFlow
        
        scope.launch {
            try {
                // Validate file
                val validation = validateFile(uri, messageType)
                if (validation != null) {
                    stateFlow.value = UploadState.Failed(validation)
                    return@launch
                }
                
                // Process file (compress if needed)
                stateFlow.value = UploadState.Processing
                val processedFile = processFile(uri, messageType)
                
                // Generate thumbnail for images/videos
                val thumbnailUrl = if (messageType == MessageType.IMAGE || messageType == MessageType.VIDEO) {
                    generateAndUploadThumbnail(uri, chatId, uploadId)
                } else null
                
                // Upload to Firebase
                stateFlow.value = UploadState.Uploading(0f)
                val downloadUrl = uploadToFirebase(
                    processedFile,
                    chatId,
                    uploadId,
                    messageType,
                    stateFlow
                )
                
                stateFlow.value = UploadState.Success(
                    downloadUrl = downloadUrl,
                    thumbnailUrl = thumbnailUrl,
                    fileSize = processedFile.length(),
                    mimeType = getMimeType(processedFile)
                )
                
                // Cleanup processed file if it's different from original
                if (processedFile.absolutePath != uri.path) {
                    processedFile.delete()
                }
                
            } catch (e: CancellationException) {
                stateFlow.value = UploadState.Cancelled
            } catch (e: Exception) {
                Log.e(TAG, "Upload failed for $uploadId", e)
                stateFlow.value = UploadState.Failed(e.message ?: "Upload failed")
                
                // Add to pending queue if offline
                if (!networkStateManager.isOnline.value) {
                    addToPendingQueue(uri, messageId, messageType, chatId)
                }
            } finally {
                activeUploads.remove(uploadId)
                _activeUploadCount.value = activeUploads.size
            }
        }
        
        return stateFlow.asStateFlow()
    }
    
    /**
     * Upload file to Firebase Storage with progress tracking
     */
    private suspend fun uploadToFirebase(
        file: File,
        chatId: String,
        uploadId: String,
        messageType: MessageType,
        stateFlow: MutableStateFlow<UploadState>
    ): String = withContext(Dispatchers.IO) {
        var lastException: Exception? = null
        var retryDelay = INITIAL_RETRY_DELAY_MS
        
        repeat(MAX_RETRY_ATTEMPTS) { attempt ->
            try {
                val path = getStoragePath(chatId, uploadId, messageType, file.extension)
                val storageRef = storage.reference.child(path)
                
                val metadata = StorageMetadata.Builder()
                    .setContentType(getMimeType(file))
                    .setCustomMetadata("uploadId", uploadId)
                    .setCustomMetadata("chatId", chatId)
                    .build()
                
                val uploadTask = storageRef.putFile(Uri.fromFile(file), metadata)
                activeUploads[uploadId] = uploadTask
                _activeUploadCount.value = activeUploads.size
                
                // Track progress
                uploadTask.addOnProgressListener { snapshot ->
                    val progress = (100.0 * snapshot.bytesTransferred / snapshot.totalByteCount).toFloat()
                    stateFlow.value = UploadState.Uploading(progress)
                }
                
                // Wait for completion
                uploadTask.await()
                
                // Get download URL
                return@withContext storageRef.downloadUrl.await().toString()
                
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastException = e
                Log.w(TAG, "Upload attempt ${attempt + 1} failed, retrying in ${retryDelay}ms", e)
                
                if (attempt < MAX_RETRY_ATTEMPTS - 1) {
                    delay(retryDelay)
                    retryDelay = (retryDelay * 2).coerceAtMost(MAX_RETRY_DELAY_MS)
                }
            }
        }
        
        throw lastException ?: Exception("Upload failed after $MAX_RETRY_ATTEMPTS attempts")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // FILE PROCESSING
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Process file before upload (compress images, etc.)
     */
    private suspend fun processFile(uri: Uri, messageType: MessageType): File = withContext(Dispatchers.IO) {
        when (messageType) {
            MessageType.IMAGE -> {
                // Compress image using ImageCompressor object
                val compressedUri = com.relo.appie.util.ImageCompressor.compressImage(
                    context,
                    uri,
                    TARGET_IMAGE_WIDTH,
                    TARGET_IMAGE_QUALITY
                )
                // Convert Uri to File
                createTempFileFromUri(compressedUri)
            }
            else -> {
                // For other types, just copy to temp file
                createTempFileFromUri(uri)
            }
        }
    }
    
    /**
     * Generate and upload thumbnail
     */
    private suspend fun generateAndUploadThumbnail(
        uri: Uri,
        chatId: String,
        uploadId: String
    ): String? = withContext(Dispatchers.IO) {
        try {
            // Create thumbnail using ImageCompressor
            val thumbnailUri = com.relo.appie.util.ImageCompressor.compressImage(
                context,
                uri,
                THUMBNAIL_SIZE,
                70 // Lower quality for thumbnails
            )
            
            val thumbnailFile = createTempFileFromUri(thumbnailUri)
            val path = "chat/$chatId/thumbnails/${uploadId}_thumb.jpg"
            val storageRef = storage.reference.child(path)
            
            storageRef.putFile(Uri.fromFile(thumbnailFile)).await()
            thumbnailFile.delete()
            
            return@withContext storageRef.downloadUrl.await().toString()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate thumbnail", e)
            null
        }
    }
    
    /**
     * Create temp file from URI
     */
    private fun createTempFileFromUri(uri: Uri): File {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Cannot open URI: $uri")
        
        val extension = getExtensionFromUri(uri)
        val tempFile = File.createTempFile("upload_", ".$extension", context.cacheDir)
        
        tempFile.outputStream().use { output ->
            inputStream.copyTo(output)
        }
        inputStream.close()
        
        return tempFile
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // VALIDATION
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Validate file before upload
     */
    private fun validateFile(uri: Uri, messageType: MessageType): String? {
        val fileSize = getFileSize(uri)
        val maxSizeMB = when (messageType) {
            MessageType.IMAGE -> MAX_IMAGE_SIZE_MB
            MessageType.VIDEO -> MAX_VIDEO_SIZE_MB
            MessageType.DOCUMENT -> MAX_DOCUMENT_SIZE_MB
            MessageType.AUDIO -> MAX_AUDIO_SIZE_MB
            else -> MAX_DOCUMENT_SIZE_MB
        }
        
        val maxSizeBytes = maxSizeMB * 1024 * 1024L
        
        if (fileSize > maxSizeBytes) {
            return "File too large. Maximum size is ${maxSizeMB}MB"
        }
        
        if (fileSize == 0L) {
            return "File is empty"
        }
        
        return null
    }
    
    /**
     * Get file size from URI
     */
    private fun getFileSize(uri: Uri): Long {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use {
                it.statSize
            } ?: 0L
        } catch (e: Exception) {
            0L
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // UPLOAD MANAGEMENT
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Cancel an ongoing upload
     */
    fun cancelUpload(uploadId: String) {
        activeUploads[uploadId]?.cancel()
        uploadStates[uploadId]?.value = UploadState.Cancelled
        activeUploads.remove(uploadId)
        _activeUploadCount.value = activeUploads.size
        
        Log.d(TAG, "Cancelled upload: $uploadId")
    }
    
    /**
     * Cancel all uploads
     */
    fun cancelAllUploads() {
        activeUploads.forEach { (id, task) ->
            task.cancel()
            uploadStates[id]?.value = UploadState.Cancelled
        }
        activeUploads.clear()
        _activeUploadCount.value = 0
        
        Log.d(TAG, "Cancelled all uploads")
    }
    
    /**
     * Get upload state for a specific upload
     */
    fun getUploadState(uploadId: String): StateFlow<UploadState>? {
        return uploadStates[uploadId]?.asStateFlow()
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // OFFLINE QUEUE
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    /**
     * Add upload to pending queue for offline support
     */
    private fun addToPendingQueue(uri: Uri, messageId: String, messageType: MessageType, chatId: String) {
        val pending = PendingUpload(
            id = messageId,
            uri = uri.toString(),
            messageId = messageId,
            messageType = messageType,
            chatId = chatId,
            createdAt = System.currentTimeMillis()
        )
        
        _uploadQueue.value = _uploadQueue.value + pending
        Log.d(TAG, "Added to pending queue: $messageId")
    }
    
    /**
     * Resume pending uploads when online
     */
    private fun resumePendingUploads() {
        val pending = _uploadQueue.value
        if (pending.isEmpty()) return
        
        Log.d(TAG, "Resuming ${pending.size} pending uploads")
        
        pending.forEach { upload ->
            scope.launch {
                try {
                    val uri = Uri.parse(upload.uri)
                    uploadMedia(uri, upload.messageId, upload.messageType, upload.chatId)
                        .collect { state ->
                            if (state is UploadState.Success || state is UploadState.Cancelled) {
                                removefromPendingQueue(upload.id)
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to resume upload: ${upload.id}", e)
                }
            }
        }
    }
    
    /**
     * Remove from pending queue
     */
    private fun removefromPendingQueue(uploadId: String) {
        _uploadQueue.value = _uploadQueue.value.filter { it.id != uploadId }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // UTILITIES
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    private fun getStoragePath(chatId: String, uploadId: String, messageType: MessageType, extension: String): String {
        val folder = when (messageType) {
            MessageType.IMAGE -> "images"
            MessageType.VIDEO -> "videos"
            MessageType.AUDIO -> "audio"
            MessageType.DOCUMENT -> "documents"
            else -> "files"
        }
        return "chat/$chatId/$folder/${uploadId}.$extension"
    }
    
    private fun getMimeType(file: File): String {
        val extension = file.extension
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    }
    
    private fun getExtensionFromUri(uri: Uri): String {
        val mimeType = context.contentResolver.getType(uri)
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "bin"
    }
    
    fun destroy() {
        cancelAllUploads()
        scope.cancel()
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// DATA CLASSES
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

/**
 * Upload state sealed class
 */
sealed class UploadState {
    object Preparing : UploadState()
    object Processing : UploadState()
    data class Uploading(val progress: Float) : UploadState() // 0-100
    data class Success(
        val downloadUrl: String,
        val thumbnailUrl: String?,
        val fileSize: Long,
        val mimeType: String
    ) : UploadState()
    data class Failed(val error: String) : UploadState()
    object Cancelled : UploadState()
}

/**
 * Pending upload for offline queue
 */
data class PendingUpload(
    val id: String,
    val uri: String,
    val messageId: String,
    val messageType: MessageType,
    val chatId: String,
    val createdAt: Long
)
