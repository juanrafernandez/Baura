package com.jrlabs.baura.data.remote

import android.graphics.Bitmap
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.jrlabs.baura.config.Secrets
import com.jrlabs.baura.config.SecretsValidationResult
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * CloudinaryService - Handles image upload and deletion to Cloudinary
 * Equivalent to CloudinaryService.swift in iOS
 */
@Singleton
class CloudinaryService @Inject constructor() {

    companion object {
        private const val TAG = "CloudinaryService"
        private const val JPEG_QUALITY = 80
    }

    private var isInitialized = false

    /**
     * Initialize Cloudinary MediaManager
     * Must be called once, typically in Application.onCreate()
     */
    fun initialize(context: android.content.Context) {
        if (isInitialized) {
            AppLogger.debug(TAG, "CloudinaryService already initialized")
            return
        }

        // Validate secrets before initializing
        when (val validationResult = Secrets.validate()) {
            is SecretsValidationResult.Success -> {
                AppLogger.debug(TAG, "Secrets validation successful")
            }
            is SecretsValidationResult.Error -> {
                AppLogger.warning(TAG, "Cloudinary configuration error: $validationResult")
                AppLogger.warning(TAG, "Please ensure Secrets.kt is properly configured")
            }
        }

        try {
            val config = mapOf(
                "cloud_name" to Secrets.CLOUDINARY_CLOUD_NAME,
                "api_key" to Secrets.CLOUDINARY_API_KEY,
                "api_secret" to Secrets.CLOUDINARY_API_SECRET
            )
            MediaManager.init(context, config)
            isInitialized = true
            AppLogger.info(TAG, "CloudinaryService initialized with cloud: ${Secrets.CLOUDINARY_CLOUD_NAME}")
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to initialize Cloudinary", e)
        }
    }

    /**
     * Upload an image to Cloudinary
     * @param bitmap The bitmap image to upload
     * @param id Unique identifier for the upload (used for tracking)
     * @return The secure URL of the uploaded image
     */
    suspend fun uploadImage(bitmap: Bitmap, id: UUID = UUID.randomUUID()): String {
        if (!isInitialized) {
            throw CloudinaryException("CloudinaryService not initialized. Call initialize() first.")
        }

        // Convert Bitmap to JPEG byte array
        val byteArrayOutputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, byteArrayOutputStream)
        val imageData = byteArrayOutputStream.toByteArray()

        return suspendCancellableCoroutine { continuation ->
            val requestId = MediaManager.get().upload(imageData)
                .unsigned(Secrets.CLOUDINARY_UPLOAD_PRESET)
                .option("folder", Secrets.CLOUDINARY_FOLDER)
                .callback(object : UploadCallback {
                    override fun onStart(requestId: String) {
                        AppLogger.debug(TAG, "Upload started: $requestId")
                    }

                    override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {
                        val progress = (bytes * 100 / totalBytes).toInt()
                        AppLogger.debug(TAG, "Upload progress: $progress%")
                    }

                    override fun onSuccess(requestId: String, resultData: Map<*, *>) {
                        val secureUrl = resultData["secure_url"] as? String
                        if (secureUrl != null) {
                            AppLogger.info(TAG, "Upload successful: $secureUrl")
                            continuation.resume(secureUrl)
                        } else {
                            val error = CloudinaryException("No valid URL received from upload")
                            AppLogger.error(TAG, "Upload failed: No URL in response", error)
                            continuation.resumeWithException(error)
                        }
                    }

                    override fun onError(requestId: String, error: ErrorInfo) {
                        val exception = CloudinaryException("Upload failed: ${error.description}")
                        AppLogger.error(TAG, "Upload error: ${error.description}", exception)
                        continuation.resumeWithException(exception)
                    }

                    override fun onReschedule(requestId: String, error: ErrorInfo) {
                        AppLogger.warning(TAG, "Upload rescheduled: ${error.description}")
                    }
                })
                .dispatch()

            continuation.invokeOnCancellation {
                MediaManager.get().cancelRequest(requestId)
            }
        }
    }

    /**
     * Delete an image from Cloudinary by public ID
     * @param publicId The public ID of the image to delete
     */
    suspend fun deleteImage(publicId: String) {
        if (!isInitialized) {
            throw CloudinaryException("CloudinaryService not initialized. Call initialize() first.")
        }

        val publicIdWithFolder = "${Secrets.CLOUDINARY_FOLDER}/$publicId"

        // Note: Cloudinary Android SDK doesn't directly support delete operations
        // For production, you should either:
        // 1. Use a backend service to handle deletions
        // 2. Use Cloudinary's Admin API via HTTP client
        // This implementation logs the intent and throws an UnsupportedOperationException

        AppLogger.warning(TAG, "Image deletion requested for: $publicIdWithFolder")
        AppLogger.warning(TAG, "Note: Direct deletion requires Admin API access via backend service")

        // For now, we'll mark this as a limitation
        // In production, implement via backend or use HTTP client with Admin API
        throw UnsupportedOperationException(
            "Direct image deletion is not supported in Android SDK. " +
            "Use a backend service with Cloudinary Admin API."
        )
    }

    /**
     * Delete an image from Cloudinary by its URL
     * @param url The URL of the image to delete
     */
    suspend fun deleteImageByUrl(url: String) {
        val publicId = extractPublicId(url)
            ?: throw CloudinaryException("Could not extract Public ID from the provided URL")
        deleteImage(publicId)
    }

    /**
     * Extract the Public ID from a Cloudinary URL
     * @param url The Cloudinary image URL
     * @return The public ID or null if extraction fails
     */
    private fun extractPublicId(url: String): String? {
        return try {
            val uri = java.net.URI(url)
            val pathComponents = uri.path.split("/")
            val lastComponent = pathComponents.lastOrNull() ?: return null

            // Remove file extension
            val publicIdWithExtension = lastComponent
            publicIdWithExtension.substringBeforeLast(".")
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to extract public ID from URL: $url", e)
            null
        }
    }
}

/**
 * Exception class for Cloudinary operations
 */
class CloudinaryException(message: String, cause: Throwable? = null) : Exception(message, cause)
