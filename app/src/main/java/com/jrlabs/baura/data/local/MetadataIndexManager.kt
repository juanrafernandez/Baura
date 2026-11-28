package com.jrlabs.baura.data.local

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MetadataIndexManager - Equivalent to MetadataIndexManager.swift (Actor)
 * Manages a lightweight index of perfume metadata for efficient searching and filtering.
 * Implements incremental sync to minimize data transfer.
 */
@Singleton
class MetadataIndexManager @Inject constructor(
    private val cacheManager: CacheManager,
    private val firestore: FirebaseFirestore
) {
    private val mutex = Mutex()

    // In-memory cache for fast access
    private var memoryCache: List<PerfumeMetadata>? = null
    private var lastSyncTime: Long = 0

    // MARK: - Public Interface

    /**
     * Get all perfume metadata from cache
     * Returns cached data if available, otherwise syncs from Firestore
     * Equivalent to getMetadataIndex() in iOS
     */
    suspend fun getAllMetadata(): List<PerfumeMetadata> {
        return mutex.withLock {
            // 0. PRIMERO verificar versión del cache (antes de cualquier cache)
            val savedVersion = cacheManager.getCacheVersion()
            if (savedVersion != CacheManager.CURRENT_CACHE_VERSION) {
                AppLogger.info("MetadataIndexManager", "Cache version outdated ($savedVersion -> ${CacheManager.CURRENT_CACHE_VERSION}) - forcing full download...")
                memoryCache = null
                val metadata = performFullSync()
                memoryCache = metadata
                return@withLock metadata
            }

            // 1. Return memory cache if available (muy rápido)
            memoryCache?.let {
                AppLogger.debug("MetadataIndexManager", "Returned from MEMORY cache (${it.size} perfumes)")
                return@withLock it
            }

            // 2. Try to load from disk cache
            val diskCache = cacheManager.load<List<PerfumeMetadata>>(CacheManager.KEY_PERFUME_METADATA)
            if (diskCache != null && diskCache.isNotEmpty()) {
                AppLogger.info("MetadataIndexManager", "Loaded ${diskCache.size} from permanent cache")
                memoryCache = diskCache

                // Auto-sync en background (no bloqueante) - igual que iOS
                // Solo sincroniza si han pasado más de 24 horas
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        syncIfNeeded()
                    } catch (e: Exception) {
                        AppLogger.warning("MetadataIndexManager", "Background sync failed: ${e.message}")
                    }
                }

                return@withLock diskCache
            }

            // 3. Primera vez: descarga completa
            AppLogger.info("MetadataIndexManager", "First download - this will take a moment...")
            val metadata = performFullSync()
            memoryCache = metadata
            metadata
        }
    }

    /**
     * Search perfumes by query
     */
    suspend fun search(query: String): List<PerfumeMetadata> {
        val allMetadata = getAllMetadata()
        val lowercaseQuery = query.lowercase()

        return allMetadata.filter { perfume ->
            perfume.name.lowercase().contains(lowercaseQuery) ||
            perfume.brand.lowercase().contains(lowercaseQuery) ||
            perfume.family.lowercase().contains(lowercaseQuery)
        }
    }

    /**
     * Filter perfumes by criteria
     */
    suspend fun filter(
        families: List<String>? = null,
        genders: List<String>? = null,
        seasons: List<String>? = null,
        occasions: List<String>? = null,
        prices: List<String>? = null,
        brands: List<String>? = null
    ): List<PerfumeMetadata> {
        var result = getAllMetadata()

        families?.takeIf { it.isNotEmpty() }?.let { filterFamilies ->
            result = result.filter { it.family in filterFamilies || it.subfamilies?.any { sf -> sf in filterFamilies } == true }
        }

        genders?.takeIf { it.isNotEmpty() }?.let { filterGenders ->
            result = result.filter { it.gender in filterGenders }
        }

        seasons?.takeIf { it.isNotEmpty() }?.let { filterSeasons ->
            result = result.filter { perfume ->
                perfume.recommendedSeason?.any { it in filterSeasons } == true
            }
        }

        occasions?.takeIf { it.isNotEmpty() }?.let { filterOccasions ->
            result = result.filter { perfume ->
                perfume.occasion?.any { it in filterOccasions } == true
            }
        }

        prices?.takeIf { it.isNotEmpty() }?.let { filterPrices ->
            result = result.filter { it.price in filterPrices }
        }

        brands?.takeIf { it.isNotEmpty() }?.let { filterBrands ->
            result = result.filter { it.brand in filterBrands }
        }

        return result
    }

    /**
     * Get perfume metadata by ID
     */
    suspend fun getById(id: String): PerfumeMetadata? {
        return getAllMetadata().find { it.id == id }
    }

    /**
     * Get perfume metadata by ID or key
     * perfumeId can be either the document ID or the key field
     */
    suspend fun getByIdOrKey(perfumeId: String): PerfumeMetadata? {
        return getAllMetadata().find { it.id == perfumeId || it.key == perfumeId }
    }

    /**
     * Get multiple perfumes by IDs or keys
     */
    suspend fun getByIdsOrKeys(perfumeIds: List<String>): Map<String, PerfumeMetadata> {
        val allMetadata = getAllMetadata()
        val result = mutableMapOf<String, PerfumeMetadata>()

        for (perfumeId in perfumeIds) {
            allMetadata.find { it.id == perfumeId || it.key == perfumeId }?.let {
                result[perfumeId] = it
            }
        }

        return result
    }

    /**
     * Force refresh from Firestore
     */
    suspend fun forceRefresh(): Boolean {
        return mutex.withLock {
            try {
                val metadata = performFullSync()
                memoryCache = metadata
                true
            } catch (e: Exception) {
                AppLogger.error("MetadataIndexManager", "Force refresh failed", e)
                false
            }
        }
    }

    /**
     * Perform incremental sync if needed (24h threshold)
     * Returns true if sync was performed
     * Equivalent to iOS shouldPerformBackgroundSync + syncIncrementalChanges
     */
    suspend fun syncIfNeeded(): Boolean {
        val lastSync = cacheManager.getLastSyncTimestamp() ?: 0
        val now = System.currentTimeMillis()
        val hoursSinceLastSync = (now - lastSync) / 3600000.0

        // Sync if more than 24 hours since last sync
        if (now - lastSync > TimeUnit.HOURS.toMillis(24)) {
            AppLogger.info("MetadataIndexManager", "Background sync triggered (${String.format("%.1f", hoursSinceLastSync)}h since last sync)")
            return performIncrementalSync()
        }

        AppLogger.debug("MetadataIndexManager", "Background sync skipped (only ${String.format("%.1f", hoursSinceLastSync)}h since last sync, need 24h)")
        return false
    }

    // MARK: - Private Methods

    private suspend fun performFullSync(): List<PerfumeMetadata> = withContext(Dispatchers.IO) {
        try {
            AppLogger.info("MetadataIndexManager", "Starting full sync...")

            // IMPORTANTE: No usar orderBy porque Firebase excluye documentos
            // que no tienen ese campo (ej: perfumes sin updatedAt)
            val snapshot = firestore.collection(COLLECTION_PERFUMES)
                .get()
                .await()

            val metadata = snapshot.documents.mapNotNull { doc ->
                try {
                    doc.toObject(PerfumeMetadata::class.java)?.copy(id = doc.id)
                } catch (e: Exception) {
                    AppLogger.warning("MetadataIndexManager", "Failed to parse perfume: ${doc.id}")
                    null
                }
            }

            // Save to disk cache
            cacheManager.save(metadata, CacheManager.KEY_PERFUME_METADATA)
            cacheManager.saveLastSyncTimestamp()
            cacheManager.saveCacheVersion(CacheManager.CURRENT_CACHE_VERSION)

            AppLogger.info("MetadataIndexManager", "Full sync completed: ${metadata.size} perfumes")
            metadata
        } catch (e: Exception) {
            AppLogger.error("MetadataIndexManager", "Full sync failed", e)
            emptyList()
        }
    }

    private suspend fun performIncrementalSync(): Boolean = withContext(Dispatchers.IO) {
        try {
            val lastSync = cacheManager.getLastSyncTimestamp()
            if (lastSync == null) {
                AppLogger.debug("MetadataIndexManager", "No last sync timestamp, skipping incremental sync")
                return@withContext false
            }

            val lastSyncTimestamp = Timestamp(lastSync / 1000, ((lastSync % 1000) * 1_000_000).toInt())
            val hoursSinceSync = (System.currentTimeMillis() - lastSync) / 3600000.0
            AppLogger.info("MetadataIndexManager", "Syncing changes since ${String.format("%.1f", hoursSinceSync)}h ago")

            val snapshot = firestore.collection(COLLECTION_PERFUMES)
                .whereGreaterThan("updatedAt", lastSyncTimestamp)
                .get()
                .await()

            if (snapshot.isEmpty) {
                AppLogger.info("MetadataIndexManager", "No changes since last sync")
                cacheManager.saveLastSyncTimestamp()
                return@withContext false
            }

            AppLogger.info("MetadataIndexManager", "FIRESTORE READ: ${snapshot.documents.size} docs (INCREMENTAL)")

            val updatedPerfumes = snapshot.documents.mapNotNull { doc ->
                try {
                    doc.toObject(PerfumeMetadata::class.java)?.copy(id = doc.id)
                } catch (e: Exception) {
                    AppLogger.warning("MetadataIndexManager", "Error decoding metadata ${doc.id}")
                    null
                }
            }

            // Cargar caché actual y hacer merge
            val currentCache = memoryCache ?: cacheManager.load<List<PerfumeMetadata>>(CacheManager.KEY_PERFUME_METADATA) ?: emptyList()

            // Merge: actualizar existentes y añadir nuevos
            var updatedCount = 0
            var newCount = 0
            val mutableCache = currentCache.toMutableList()

            for (item in updatedPerfumes) {
                val index = mutableCache.indexOfFirst { it.id == item.id }
                if (index >= 0) {
                    mutableCache[index] = item
                    updatedCount++
                } else {
                    mutableCache.add(item)
                    newCount++
                }
            }

            // Guardar caché actualizada (disco)
            cacheManager.save(mutableCache, CacheManager.KEY_PERFUME_METADATA)
            cacheManager.saveLastSyncTimestamp()

            // ✅ Actualizar cache en memoria también
            memoryCache = mutableCache

            AppLogger.info("MetadataIndexManager", "Synced: ${mutableCache.size} total ($updatedCount updated, $newCount new)")
            true
        } catch (e: Exception) {
            AppLogger.warning("MetadataIndexManager", "Incremental sync failed: ${e.message}")
            false
        }
    }

    /**
     * Clear all cached metadata
     */
    suspend fun clearCache() {
        mutex.withLock {
            memoryCache = null
            cacheManager.delete(CacheManager.KEY_PERFUME_METADATA)
        }
    }

    /**
     * Get cache statistics
     */
    suspend fun getCacheStats(): CacheStats {
        val metadata = memoryCache ?: cacheManager.load<List<PerfumeMetadata>>(CacheManager.KEY_PERFUME_METADATA)
        val lastSync = cacheManager.getLastSyncTimestamp()
        val version = cacheManager.getCacheVersion()

        return CacheStats(
            perfumeCount = metadata?.size ?: 0,
            lastSyncTimestamp = lastSync,
            cacheVersion = version,
            isLoaded = memoryCache != null
        )
    }

    data class CacheStats(
        val perfumeCount: Int,
        val lastSyncTimestamp: Long?,
        val cacheVersion: String?,
        val isLoaded: Boolean
    )

    companion object {
        private const val COLLECTION_PERFUMES = "perfumes"
    }
}
