package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

private const val TAG = "ImageUtils"
private const val MAX_IMAGE_DIMENSION_PX = 1280
private const val JPEG_QUALITY = 84

object ImageUtils {

    fun createCameraCaptureFile(context: Context): File {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return File(dir, "capture_${System.currentTimeMillis()}.jpg")
    }

    fun getUriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

    /**
     * Copies and downscales an image from a content Uri (Photo Picker or Camera) into
     * app-private filesDir so it stays safely below payload limits and persists in local history.
     */
    suspend fun persistAndResizeImage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            try {
                val bitmap = decodeScaledBitmap(context, sourceUri) ?: return@withContext null
                val targetDir = File(context.filesDir, "chat_images").apply { mkdirs() }
                val targetFile = File(targetDir, "img_${UUID.randomUUID()}.jpg")
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }
                bitmap.recycle()
                targetFile.absolutePath
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist image attachment", e)
                null
            }
        }

    suspend fun loadBitmapFromPath(path: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load bitmap from path", e)
            null
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val width = boundsOpts.outWidth
        val height = boundsOpts.outHeight
        if (width <= 0 || height <= 0) return null

        var sampleSize = 1
        while (max(width / sampleSize, height / sampleSize) > MAX_IMAGE_DIMENSION_PX * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val maxSide = max(decoded.width, decoded.height)
        if (maxSide <= MAX_IMAGE_DIMENSION_PX) return decoded

        val scale = MAX_IMAGE_DIMENSION_PX.toFloat() / maxSide.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        val scaled = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (scaled !== decoded) {
            decoded.recycle()
        }
        return scaled
    }
}
