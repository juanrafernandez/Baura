package com.jrlabs.baura.data.remote

import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.CacheAvailability
import com.jrlabs.baura.data.model.StartupError
import com.jrlabs.baura.data.model.StartupPhase
import com.jrlabs.baura.data.model.StartupProgress
import com.jrlabs.baura.data.model.StartupStrategy
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AppStartupService - Centralized service coordinating the app startup process
 * Equivalent to AppStartupService.swift in iOS
 *
 * Single Responsibility: Only handles startup logic, not UI
 *
 * Features:
 * - Determine startup strategy based on cache state
 * - Execute data loading according to strategy
 * - Background sync for users with cache
 * - Clear user cache on logout
 */
@Singleton
class AppStartupService @Inject constructor(
    private val cacheManager: CacheManager,
    private val metadataIndexManager: MetadataIndexManager
) {
    companion object {
        private const val TAG = "AppStartupService"
        private const val BACKGROUND_SYNC_THRESHOLD_SECONDS = 300L // 5 minutes
    }

    // Cache keys (centralized)
    private object CacheKeys {
        fun user(userId: String) = "user-$userId"
        fun triedPerfumes(userId: String) = "tried_perfumes-$userId"
        fun wishlist(userId: String) = "wishlist-$userId"
        const val METADATA_INDEX = "perfume_metadata_index"
        const val FAMILIES = "families_cache"
        const val BRANDS = "brands_cache"
    }

    // Published state
    private val _currentStrategy = MutableStateFlow<StartupStrategy?>(null)
    val currentStrategy: StateFlow<StartupStrategy?> = _currentStrategy.asStateFlow()

    private val _progress = MutableStateFlow(StartupProgress.initial)
    val progress: StateFlow<StartupProgress> = _progress.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<StartupError?>(null)
    val error: StateFlow<StartupError?> = _error.asStateFlow()

    /**
     * Determine startup strategy based on cache availability
     */
    suspend fun determineStrategy(userId: String): StartupStrategy = withContext(Dispatchers.IO) {
        AppLogger.info(TAG, "Determining strategy for user: $userId")

        val availability = checkCacheAvailability(userId)

        AppLogger.debug(TAG, "Cache availability:")
        AppLogger.debug(TAG, "   - User data: ${availability.hasUserData}")
        AppLogger.debug(TAG, "   - Metadata index: ${availability.hasMetadataIndex}")
        AppLogger.debug(TAG, "   - Tried perfumes: ${availability.hasTriedPerfumes}")
        AppLogger.debug(TAG, "   - Wishlist: ${availability.hasWishlist}")

        val strategy = when {
            availability.isEmpty -> StartupStrategy.FreshInstall
            availability.isComplete -> StartupStrategy.FullCache
            else -> StartupStrategy.PartialCache(availability)
        }

        AppLogger.info(TAG, "Strategy determined: $strategy")
        _currentStrategy.value = strategy
        strategy
    }

    /**
     * Execute startup according to determined strategy
     */
    suspend fun executeStartup(
        userId: String,
        strategy: StartupStrategy,
        onProgress: (StartupProgress) -> Unit
    ) {
        _isLoading.value = true
        _error.value = null

        try {
            when (strategy) {
                is StartupStrategy.FreshInstall -> {
                    executeFreshInstall(userId, onProgress)
                }
                is StartupStrategy.FullCache -> {
                    executeFullCacheLoad(userId, onProgress)
                }
                is StartupStrategy.PartialCache -> {
                    executePartialCacheLoad(userId, strategy.available, onProgress)
                }
                is StartupStrategy.Error -> {
                    _error.value = strategy.error
                    throw strategy.error
                }
            }
            onProgress(StartupProgress.complete)
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Fresh install flow: Download everything from Firestore
     */
    private suspend fun executeFreshInstall(
        userId: String,
        onProgress: (StartupProgress) -> Unit
    ) = withContext(Dispatchers.IO) {
        AppLogger.info(TAG, "Executing FRESH INSTALL flow")

        // Phase 1: Load metadata index (critical for HomeTab)
        onProgress(StartupProgress(
            phase = StartupPhase.LoadingMetadata,
            progress = 0.1f,
            message = "Descargando catálogo de perfumes..."
        ))

        try {
            metadataIndexManager.getAllMetadata()
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to load metadata", e)
            throw StartupError.FirestoreError("Error cargando catálogo: ${e.message}")
        }

        onProgress(StartupProgress(
            phase = StartupPhase.LoadingMetadata,
            progress = 0.4f,
            message = "Catálogo descargado"
        ))

        // Phase 2: Mark that user has cache (for next starts)
        cacheManager.saveLastSyncTimestamp()

        onProgress(StartupProgress(
            phase = StartupPhase.LoadingUserData,
            progress = 0.6f,
            message = "Preparando tu perfil..."
        ))

        // Phase 3: Secondary data will load in background later
        onProgress(StartupProgress(
            phase = StartupPhase.Complete,
            progress = 1f,
            message = "¡Listo!"
        ))

        AppLogger.info(TAG, "Fresh install complete")
    }

    /**
     * Full cache flow: Load from disk (instant)
     */
    private suspend fun executeFullCacheLoad(
        userId: String,
        onProgress: (StartupProgress) -> Unit
    ) = withContext(Dispatchers.IO) {
        AppLogger.info(TAG, "Executing FULL CACHE flow (instant)")

        onProgress(StartupProgress(
            phase = StartupPhase.LoadingMetadata,
            progress = 0.3f,
            message = "Cargando datos..."
        ))

        // Load metadata from cache (instant)
        try {
            metadataIndexManager.getAllMetadata()
        } catch (e: Exception) {
            AppLogger.warning(TAG, "Metadata cache miss, downloading...")
        }

        onProgress(StartupProgress(
            phase = StartupPhase.Complete,
            progress = 1f,
            message = "¡Listo!"
        ))

        // Schedule background sync
        syncInBackground(userId)

        AppLogger.info(TAG, "Full cache load complete")
    }

    /**
     * Partial cache flow: Load available and download missing
     */
    private suspend fun executePartialCacheLoad(
        userId: String,
        availability: CacheAvailability,
        onProgress: (StartupProgress) -> Unit
    ) = withContext(Dispatchers.IO) {
        AppLogger.info(TAG, "Executing PARTIAL CACHE flow")
        AppLogger.debug(TAG, "   - Missing user data: ${!availability.hasUserData}")
        AppLogger.debug(TAG, "   - Missing metadata: ${!availability.hasMetadataIndex}")

        // Load metadata (from cache or Firestore)
        onProgress(StartupProgress(
            phase = StartupPhase.LoadingMetadata,
            progress = 0f,
            message = if (availability.hasMetadataIndex) "Cargando catálogo..." else "Descargando catálogo..."
        ))

        try {
            metadataIndexManager.getAllMetadata()
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to load metadata", e)
        }

        // If missing user data, mark for creation
        if (!availability.hasUserData) {
            cacheManager.saveLastSyncTimestamp()
        }

        onProgress(StartupProgress(
            phase = StartupPhase.Complete,
            progress = 1f,
            message = "¡Listo!"
        ))

        AppLogger.info(TAG, "Partial cache load complete")
    }

    /**
     * Background sync without blocking UI
     */
    suspend fun syncInBackground(userId: String) = withContext(Dispatchers.IO) {
        val shouldSync = shouldPerformBackgroundSync(userId)

        if (!shouldSync) {
            AppLogger.debug(TAG, "Background sync skipped (recent sync exists)")
            return@withContext
        }

        AppLogger.info(TAG, "Starting background sync for user: $userId")

        // Sync metadata incremental
        try {
            metadataIndexManager.syncIfNeeded()
            AppLogger.info(TAG, "Metadata sync complete")
        } catch (e: Exception) {
            AppLogger.warning(TAG, "Metadata sync failed: ${e.message}")
        }

        // Update sync timestamp
        cacheManager.saveLastSyncTimestamp()
    }

    /**
     * Clear user cache (for logout)
     */
    suspend fun clearUserCache(userId: String) = withContext(Dispatchers.IO) {
        AppLogger.info(TAG, "Clearing cache for user: $userId")

        cacheManager.delete(CacheKeys.user(userId))
        cacheManager.delete(CacheKeys.triedPerfumes(userId))
        cacheManager.delete(CacheKeys.wishlist(userId))

        _currentStrategy.value = null
        _progress.value = StartupProgress.initial

        AppLogger.info(TAG, "User cache cleared")
    }

    /**
     * Convenience method: Determine strategy and execute in one step
     */
    suspend fun startApp(
        userId: String,
        onProgress: (StartupProgress) -> Unit
    ): StartupStrategy {
        val strategy = determineStrategy(userId)
        executeStartup(userId, strategy, onProgress)
        return strategy
    }

    // Private helpers

    private suspend fun checkCacheAvailability(userId: String): CacheAvailability {
        val hasUser = cacheManager.getLastSyncTimestamp() != null
        val hasMetadata = cacheManager.getLastSyncTimestamp() != null

        // For tried perfumes and wishlist, check if data exists
        // In a full implementation, you'd check specific cache keys
        val hasTried = hasUser // Simplified: assume tied to user
        val hasWishlist = hasUser // Simplified: assume tied to user
        val hasFamilies = hasMetadata
        val hasBrands = hasMetadata

        return CacheAvailability(
            hasUserData = hasUser,
            hasMetadataIndex = hasMetadata,
            hasTriedPerfumes = hasTried,
            hasWishlist = hasWishlist,
            hasFamilies = hasFamilies,
            hasBrands = hasBrands
        )
    }

    private suspend fun shouldPerformBackgroundSync(userId: String): Boolean {
        val lastSync = cacheManager.getLastSyncTimestamp() ?: return true
        val now = System.currentTimeMillis()
        val timeSinceLastSync = now - lastSync
        return timeSinceLastSync > TimeUnit.SECONDS.toMillis(BACKGROUND_SYNC_THRESHOLD_SECONDS)
    }
}
