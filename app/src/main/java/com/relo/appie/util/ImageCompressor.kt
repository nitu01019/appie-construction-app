package com.relo.appie.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * ImageCompressor - Compresses images before upload to reduce latency.
 * 
 * Reduces typical 3-5MB photos to ~50-100KB, dramatically improving upload speed.
 */
object ImageCompressor {

    private const val MAX_DIMENSION = 512
    private const val COMPRESSION_QUALITY = 80

    /**
     * Compress image to a smaller file suitable for profile photos.
     * 
     * @param context Application context
     * @param uri Source image URI
     * @param maxDimension Maximum width/height (default 512px)
     * @param quality JPEG compression quality 0-100 (default 80)
     * @return Compressed image file URI
     */
    suspend fun compressImage(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_DIMENSION,
        quality: Int = COMPRESSION_QUALITY
    ): Uri {
        return try {
            // Decode with sampling to reduce memory usage
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream, null, options)
            }

            // Calculate sample size
            val sampleSize = calculateSampleSize(options, maxDimension)
            
            // Decode with sample size
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            
            val bitmap = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream, null, decodeOptions)
            } ?: throw Exception("Failed to decode image")

            // Scale to exact size if needed
            val scaledBitmap = scaleBitmap(bitmap, maxDimension)
            
            // Compress to JPEG
            val compressedFile = File(context.cacheDir, "compressed_${System.currentTimeMillis()}.jpg")
            FileOutputStream(compressedFile).use { outputStream ->
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            }

            // Clean up bitmaps
            if (scaledBitmap != bitmap) {
                scaledBitmap.recycle()
            }
            bitmap.recycle()

            Uri.fromFile(compressedFile)
        } catch (e: Exception) {
            android.util.Log.e("ImageCompressor", "Compression failed, using original", e)
            uri // Return original if compression fails
        }
    }

    private fun calculateSampleSize(options: BitmapFactory.Options, maxDimension: Int): Int {
        val height = options.outHeight
        val width = options.outWidth
        var sampleSize = 1

        if (height > maxDimension || width > maxDimension) {
            val halfHeight = height / 2
            val halfWidth = width / 2

            while ((halfHeight / sampleSize) >= maxDimension && (halfWidth / sampleSize) >= maxDimension) {
                sampleSize *= 2
            }
        }

        return sampleSize
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        if (width <= maxDimension && height <= maxDimension) {
            return bitmap
        }

        val ratio = min(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val newWidth = (width * ratio).toInt()
        val newHeight = (height * ratio).toInt()

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    /**
     * Get compressed image as byte array (for direct upload)
     */
    fun compressToByteArray(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_DIMENSION,
        quality: Int = COMPRESSION_QUALITY
    ): ByteArray? {
        return try {
            val options = BitmapFactory.Options().apply {
                inSampleSize = 2
            }
            
            val bitmap = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream, null, options)
            } ?: return null

            val scaledBitmap = scaleBitmap(bitmap, maxDimension)
            
            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            
            if (scaledBitmap != bitmap) {
                scaledBitmap.recycle()
            }
            bitmap.recycle()

            outputStream.toByteArray()
        } catch (e: Exception) {
            null
        }
    }
}
