package com.jrlabs.baura.utils

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * AppLogger - Centralized logging utility
 * Equivalent to AppLogger/LoggingService in iOS
 *
 * Usage:
 * - Use instead of Log.d() directly
 * - Integrates with Firebase Crashlytics for error reporting
 * - Provides consistent log formatting
 */
object AppLogger {

    private const val TAG_PREFIX = "Baura"
    private var isDebugMode = true

    /**
     * Enable or disable debug logging
     */
    fun setDebugMode(enabled: Boolean) {
        isDebugMode = enabled
    }

    /**
     * Log debug message (not sent to Crashlytics)
     */
    fun debug(category: String, message: String) {
        if (isDebugMode) {
            Log.d("$TAG_PREFIX/$category", message)
        }
    }

    /**
     * Log debug message with default category (not sent to Crashlytics)
     */
    fun debug(message: String) {
        if (isDebugMode) {
            Log.d("$TAG_PREFIX/Debug", message)
        }
    }

    /**
     * Log info message
     */
    fun info(category: String, message: String) {
        Log.i("$TAG_PREFIX/$category", message)
        FirebaseCrashlytics.getInstance().log("INFO [$category]: $message")
    }

    /**
     * Log info message with default category
     */
    fun info(message: String) {
        Log.i("$TAG_PREFIX/Info", message)
        FirebaseCrashlytics.getInstance().log("INFO [Info]: $message")
    }

    /**
     * Log warning message
     */
    fun warning(category: String, message: String) {
        Log.w("$TAG_PREFIX/$category", message)
        FirebaseCrashlytics.getInstance().log("WARNING [$category]: $message")
    }

    /**
     * Log warning message with default category
     */
    fun warning(message: String) {
        Log.w("$TAG_PREFIX/Warning", message)
        FirebaseCrashlytics.getInstance().log("WARNING [Warning]: $message")
    }

    /**
     * Log error message with optional exception
     */
    fun error(category: String, message: String, exception: Throwable? = null) {
        Log.e("$TAG_PREFIX/$category", message, exception)
        FirebaseCrashlytics.getInstance().apply {
            log("ERROR [$category]: $message")
            exception?.let { recordException(it) }
        }
    }

    /**
     * Log performance metric
     */
    fun performance(category: String, operation: String, durationMs: Long) {
        val message = "$operation completed in ${durationMs}ms"
        if (isDebugMode) {
            Log.d("$TAG_PREFIX/Performance/$category", message)
        }
        FirebaseCrashlytics.getInstance().log("PERF [$category]: $message")
    }

    /**
     * Set custom key for Crashlytics
     */
    fun setCustomKey(key: String, value: String) {
        FirebaseCrashlytics.getInstance().setCustomKey(key, value)
    }

    /**
     * Set user identifier for Crashlytics
     */
    fun setUserId(userId: String) {
        FirebaseCrashlytics.getInstance().setUserId(userId)
    }

    // MARK: - Category-specific loggers

    object Auth {
        private const val CATEGORY = "Auth"

        fun loginAttempt(method: String) = info(CATEGORY, "Login attempt via $method")
        fun loginSuccess(userId: String) = info(CATEGORY, "Login success: $userId")
        fun loginFailed(error: String) = warning(CATEGORY, "Login failed: $error")
        fun logout() = info(CATEGORY, "User logged out")
        fun info(message: String) = AppLogger.info(CATEGORY, message)
        fun error(message: String, e: Throwable?) = AppLogger.error(CATEGORY, message, e)
    }

    object Cache {
        private const val CATEGORY = "Cache"

        fun info(message: String) = AppLogger.info(CATEGORY, message)
        fun hit(key: String) = debug(CATEGORY, "Cache hit: $key")
        fun miss(key: String) = debug(CATEGORY, "Cache miss: $key")
        fun save(key: String) = debug(CATEGORY, "Cache save: $key")
        fun clear(key: String) = AppLogger.info(CATEGORY, "Cache cleared: $key")
        fun error(message: String, e: Throwable?) = AppLogger.error(CATEGORY, message, e)
    }

    object Perfume {
        private const val CATEGORY = "Perfume"

        fun loaded(count: Int) = info(CATEGORY, "Loaded $count perfumes")
        fun search(query: String, results: Int) = debug(CATEGORY, "Search '$query': $results results")
        fun filter(criteria: String, results: Int) = debug(CATEGORY, "Filter $criteria: $results results")
        fun error(message: String, e: Throwable?) = AppLogger.error(CATEGORY, message, e)
    }

    object Profile {
        private const val CATEGORY = "Profile"

        fun info(message: String) = AppLogger.info(CATEGORY, message)
        fun created(profileId: String) = info(CATEGORY, "Profile created: $profileId")
        fun updated(profileId: String) = info(CATEGORY, "Profile updated: $profileId")
        fun deleted(profileId: String) = info(CATEGORY, "Profile deleted: $profileId")
        fun error(message: String, e: Throwable?) = AppLogger.error(CATEGORY, message, e)
    }

    object Recommendation {
        private const val CATEGORY = "Recommendation"

        fun started() = debug(CATEGORY, "Recommendation calculation started")
        fun completed(count: Int, durationMs: Long) = performance(CATEGORY, "Generated $count recommendations", durationMs)
        fun error(message: String, e: Throwable?) = AppLogger.error(CATEGORY, message, e)
    }
}
