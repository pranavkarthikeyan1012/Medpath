package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ProfilePhotoManager {
    private const val PROFILE_DIR = "profile_photos"
    private const val CAMERA_DIR = "camera_captures"

    fun createCameraCaptureUri(context: Context, patientId: String): Uri? {
        return try {
            val dir = File(context.cacheDir, CAMERA_DIR).apply { if (!exists()) mkdirs() }
            val file = File(dir, "capture_${patientId}_${System.currentTimeMillis()}.jpg")
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Copies a selected Photo Picker URI or camera capture URI into app-private storage
     * so the photo persists safely across app restarts without broad storage permissions.
     */
    fun saveProfilePhotoFromUri(context: Context, sourceUri: Uri, patientId: String): String? {
        return try {
            val input = context.contentResolver.openInputStream(sourceUri) ?: return null
            val bitmap = BitmapFactory.decodeStream(input)
            input.close()
            if (bitmap != null) {
                saveProfileBitmap(context, bitmap, patientId)
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun saveProfileBitmap(context: Context, bitmap: Bitmap, patientId: String): String? {
        return try {
            val dir = File(context.filesDir, PROFILE_DIR).apply { if (!exists()) mkdirs() }
            val safeId = patientId.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val target = File(dir, "avatar_${safeId}_${System.currentTimeMillis()}.jpg")
            // Scale down nicely for fast UI display
            val maxDim = 512
            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else bitmap

            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            Uri.fromFile(target).toString()
        } catch (_: Exception) {
            null
        }
    }

    fun deleteProfilePhoto(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        try {
            val parsed = Uri.parse(uriString)
            if (parsed.scheme == "file" && parsed.path != null) {
                File(parsed.path!!).delete()
            }
        } catch (_: Exception) {
        }
    }
}
