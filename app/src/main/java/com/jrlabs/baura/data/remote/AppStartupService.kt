package com.jrlabs.baura.data.remote

import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.CacheAvailability
import com.jrlabs.baura.data.model.StartupError
import com.jrlabs.baura.data.model.StartupPhase
import com.jrlabs.baura.data.model.StartupProgress
import com.jrlabs.baura.data.model.StartupStrategy
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * AppStartupService - port de AppStartupService.swift
 *
 * Coordina la carga del catálogo al arrancar, una vez por sesión y solo después del login
 * (antes del login Firestore rechaza las consultas):
 * - Índice al día en disco: se carga de disco y se traen los cambios en segundo plano (único sync del arranque).
 * - Sin índice o de una versión anterior: se descarga entero con pantalla de carga ([isDownloadingCatalog]).
 * - Al cerrar sesión solo se borran los datos del usuario; el catálogo se conserva.
 */
class AppStartupService(
    private val cacheManager: CacheManager,
    private val metadataIndexManager: MetadataIndexManager,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    companion object {
        private const val TAG = "AppStartupService"
    }

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _currentStrategy = MutableStateFlow<StartupStrategy?>(null)
    val currentStrategy: StateFlow<StartupStrategy?> = _currentStrategy.asStateFlow()

    private val _progress = MutableStateFlow(StartupProgress.initial)
    val progress: StateFlow<StartupProgress> = _progress.asStateFlow()

    /** true mientras se descarga el catálogo entero: la app muestra la pantalla de carga */
    private val _isDownloadingCatalog = MutableStateFlow(false)
    val isDownloadingCatalog: StateFlow<Boolean> = _isDownloadingCatalog.asStateFlow()

    private val _error = MutableStateFlow<StartupError?>(null)
    val error: StateFlow<StartupError?> = _error.asStateFlow()

    // Usuario para el que ya se lanzó el arranque en esta sesión (hasInitiatedStartup en iOS)
    private var startedForUser: String? = null
    private var startupJob: Job? = null

    /**
     * Llamar cuando hay un usuario con sesión iniciada. Solo arranca una vez por sesión y usuario.
     */
    @Synchronized
    fun onUserAuthenticated(userId: String): Job? {
        if (startedForUser == userId) {
            AppLogger.debug(TAG, "Startup already initiated, skipping")
            return null
        }
        startedForUser = userId
        return scope.launch {
            try {
                startApp(userId) { _progress.value = it }
            } catch (e: Exception) {
                AppLogger.error(TAG, "Startup failed", e)
            }
        }.also { startupJob = it }
    }

    /** Analiza el estado de la caché y decide la estrategia de inicio */
    suspend fun determineStrategy(userId: String): StartupStrategy {
        val availability = checkCacheAvailability(userId)
        AppLogger.debug(TAG, "Cache availability: user=${availability.hasUserData}, metadata=${availability.hasMetadataIndex}")

        val strategy = when {
            availability.isEmpty -> StartupStrategy.FreshInstall
            availability.isComplete -> StartupStrategy.FullCache
            else -> StartupStrategy.PartialCache(availability)
        }
        AppLogger.info(TAG, "Strategy determined: $strategy")
        _currentStrategy.value = strategy
        return strategy
    }

    /** Determina la estrategia y la ejecuta */
    suspend fun startApp(userId: String, onProgress: (StartupProgress) -> Unit = {}): StartupStrategy {
        val strategy = determineStrategy(userId)
        executeStartup(userId, strategy, onProgress)
        return strategy
    }

    suspend fun executeStartup(
        userId: String,
        strategy: StartupStrategy,
        onProgress: (StartupProgress) -> Unit
    ) {
        _error.value = null
        if (strategy is StartupStrategy.Error) {
            _error.value = strategy.error
            throw strategy.error
        }

        if (strategy.canShowMainTabImmediately) {
            // Catálogo al día en disco: se carga sin esperar a la red y los cambios llegan en segundo plano
            onProgress(StartupProgress(StartupPhase.LoadingMetadata, 0.3f, "Cargando datos..."))
            metadataIndexManager.getAllMetadata()
            onProgress(StartupProgress.complete)
            syncInBackground(userId)
        } else {
            // Sin catálogo al día no se entra: se descarga entero (y ya queda al día, sin sync)
            onProgress(StartupProgress(StartupPhase.LoadingMetadata, 0.1f, "Descargando catálogo de perfumes..."))
            _isDownloadingCatalog.value = true
            try {
                metadataIndexManager.getMetadataIndex()
            } catch (e: Exception) {
                AppLogger.error(TAG, "Failed to load metadata", e)
                val error = StartupError.FirestoreError("Error cargando catálogo: ${e.message}")
                _error.value = error
                throw error
            } finally {
                _isDownloadingCatalog.value = false
            }
            onProgress(StartupProgress.complete)
        }
        AppLogger.info(TAG, "Startup complete for strategy $strategy")
    }

    /**
     * Trae los cambios del catálogo. Es el único sync del arranque: cargar de disco ya no sincroniza.
     */
    suspend fun syncInBackground(userId: String) {
        AppLogger.info(TAG, "Starting background sync for user: $userId")
        try {
            val changed = metadataIndexManager.syncIncrementalChanges()
            AppLogger.info(TAG, "Metadata sync complete (${changed.size} changed)")
        } catch (e: Exception) {
            AppLogger.warning(TAG, "Metadata sync failed: ${e.message}")
        }
    }

    /** Limpia los datos del usuario al cerrar sesión. El catálogo se conserva. */
    suspend fun clearUserCache(userId: String) {
        AppLogger.info(TAG, "Clearing cache for user: $userId")
        synchronized(this) {
            startedForUser = null
            startupJob?.cancel()
            startupJob = null
        }
        cacheManager.clearUserData()
        _currentStrategy.value = null
        _progress.value = StartupProgress.initial
        _isDownloadingCatalog.value = false
    }

    private suspend fun checkCacheAvailability(userId: String): CacheAvailability {
        // Un índice de una versión anterior no cuenta: getMetadataIndex() lo descarga entero otra vez
        val hasMetadataIndex = cacheManager.getLastSyncTimestamp() != null &&
            metadataIndexManager.hasCurrentIndex() &&
            metadataIndexManager.hasCachedIndex()
        val hasUser = cacheManager.exists("${CacheManager.KEY_USER_PROFILES}_$userId")
        return CacheAvailability(
            hasUserData = hasUser,
            hasMetadataIndex = hasMetadataIndex,
            hasTriedPerfumes = false,
            hasWishlist = false,
            hasFamilies = hasMetadataIndex,
            hasBrands = hasMetadataIndex
        )
    }
}
