package com.jrlabs.baura.data.model

/**
 * StartupStrategy - Defines possible app startup states
 * Equivalent to StartupStrategy.swift in iOS
 *
 * Used by AppStartupService to determine what data to load and how
 */
sealed class StartupStrategy {
    /**
     * Fresh install: No cache, requires full download
     * UI: Show loading screen with animation
     */
    data object FreshInstall : StartupStrategy()

    /**
     * Partial cache: Some data available, some not
     * UI: Show MainTabView with skeletons in sections without data
     */
    data class PartialCache(val available: CacheAvailability) : StartupStrategy()

    /**
     * Full cache: All essential data available
     * UI: Show MainTabView immediately
     */
    data object FullCache : StartupStrategy()

    /**
     * Error during cache verification
     * UI: Show error with retry option
     */
    data class Error(val error: StartupError) : StartupStrategy()

    val requiresLoadingScreen: Boolean
        get() = when (this) {
            is FreshInstall -> true
            is PartialCache -> !available.hasMetadataIndex
            is FullCache, is Error -> false
        }

    /** Sin catálogo al día no se entra: las pantallas saldrían sin datos mientras se descarga (como iOS) */
    val canShowMainTabImmediately: Boolean
        get() = when (this) {
            is FullCache -> true
            is PartialCache -> available.hasMetadataIndex
            is FreshInstall, is Error -> false
        }
}

/**
 * CacheAvailability - Detail of which caches are available
 */
data class CacheAvailability(
    val hasUserData: Boolean,
    val hasMetadataIndex: Boolean,
    val hasTriedPerfumes: Boolean,
    val hasWishlist: Boolean,
    val hasFamilies: Boolean,
    val hasBrands: Boolean
) {
    val isComplete: Boolean
        get() = hasUserData && hasMetadataIndex

    val isEmpty: Boolean
        get() = !hasUserData && !hasMetadataIndex && !hasTriedPerfumes && !hasWishlist

    companion object {
        val none = CacheAvailability(
            hasUserData = false,
            hasMetadataIndex = false,
            hasTriedPerfumes = false,
            hasWishlist = false,
            hasFamilies = false,
            hasBrands = false
        )

        val full = CacheAvailability(
            hasUserData = true,
            hasMetadataIndex = true,
            hasTriedPerfumes = true,
            hasWishlist = true,
            hasFamilies = true,
            hasBrands = true
        )
    }
}

/**
 * StartupError - Specific errors during startup process
 */
sealed class StartupError : Exception() {
    data object NoUserId : StartupError() {
        private fun readResolve(): Any = NoUserId
        override val message: String = "No se encontró el ID de usuario"
    }

    data object CacheCorrupted : StartupError() {
        private fun readResolve(): Any = CacheCorrupted
        override val message: String = "Los datos en caché están corruptos"
    }

    data object NetworkUnavailable : StartupError() {
        private fun readResolve(): Any = NetworkUnavailable
        override val message: String = "Sin conexión a internet"
    }

    data class FirestoreError(val errorMessage: String) : StartupError() {
        override val message: String = "Error de base de datos: $errorMessage"
    }

    data object Timeout : StartupError() {
        private fun readResolve(): Any = Timeout
        override val message: String = "La carga tardó demasiado tiempo"
    }

    data class Unknown(val errorMessage: String) : StartupError() {
        override val message: String = errorMessage
    }

    val isRecoverable: Boolean
        get() = when (this) {
            is NetworkUnavailable, is Timeout -> true
            is NoUserId, is CacheCorrupted, is FirestoreError, is Unknown -> false
        }

    val localizedDescription: String
        get() = message ?: "Error desconocido"
}

/**
 * StartupProgress - Loading progress for UI feedback
 */
data class StartupProgress(
    val phase: StartupPhase,
    val progress: Float, // 0.0 - 1.0
    val message: String
) {
    companion object {
        val initial = StartupProgress(
            phase = StartupPhase.DetectingCache,
            progress = 0f,
            message = "Preparando..."
        )

        val complete = StartupProgress(
            phase = StartupPhase.Complete,
            progress = 1f,
            message = "¡Listo!"
        )
    }
}

/**
 * StartupPhase - Phases of the startup process
 */
enum class StartupPhase {
    DetectingCache,
    LoadingUserData,
    LoadingMetadata,
    LoadingLibrary,
    SyncingBackground,
    Complete
}
