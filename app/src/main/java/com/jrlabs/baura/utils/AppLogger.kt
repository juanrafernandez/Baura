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
        crashLog("INFO [$category]: $message")
    }

    /**
     * Log info message with default category
     */
    fun info(message: String) {
        Log.i("$TAG_PREFIX/Info", message)
        crashLog("INFO [Info]: $message")
    }

    /**
     * Log warning message
     */
    fun warning(category: String, message: String) {
        Log.w("$TAG_PREFIX/$category", message)
        crashLog("WARNING [$category]: $message")
    }

    /**
     * Log warning message with default category
     */
    fun warning(message: String) {
        Log.w("$TAG_PREFIX/Warning", message)
        crashLog("WARNING [Warning]: $message")
    }

    /**
     * Log error message with optional exception
     */
    fun error(category: String, message: String, exception: Throwable? = null) {
        Log.e("$TAG_PREFIX/$category", message, exception)
        crashLog("ERROR [$category]: $message")
        exception?.let { FirebaseCrashlytics.getInstance().recordException(it) }
    }

    /**
     * Log performance metric
     */
    fun performance(category: String, operation: String, durationMs: Long) {
        val message = "$operation completed in ${durationMs}ms"
        if (isDebugMode) {
            Log.d("$TAG_PREFIX/Performance/$category", message)
        }
        crashLog("PERF [$category]: $message")
    }

    /**
     * Set custom key for Crashlytics
     */
    fun setCustomKey(key: String, value: String) {
        FirebaseCrashlytics.getInstance().setCustomKey(key, redact(value))
    }

    /*
     * Sin setUserId: la política de privacidad (baura.app/privacidad) dice que los informes de fallos "no
     * incluyen tu nombre ni tu email y no se asocian a tu cuenta".
     */

    /** Lo que va a Crashlytics, sin emails ni ids de usuario (en logcat se ven completos para depurar) */
    private fun crashLog(message: String) {
        FirebaseCrashlytics.getInstance().log(redact(message))
    }

    private val EMAIL = Regex("[^\\s@<>]+@[^\\s@<>]+\\.[A-Za-z]{2,}")
    /** Ids de usuario de Firebase Auth: 28 letras y números (las keys de perfume llevan "_" y no encajan) */
    private val FIREBASE_UID = Regex("\\b[A-Za-z0-9]{28}\\b")

    /** Tapa emails e ids de usuario para que un informe de fallos no se pueda asociar a una cuenta */
    fun redact(message: String): String =
        message.replace(EMAIL, "<email>").replace(FIREBASE_UID, "<uid>")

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
