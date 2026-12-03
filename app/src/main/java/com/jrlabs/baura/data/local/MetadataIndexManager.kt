package com.jrlabs.baura.data.local

import com.jrlabs.baura.data.local.catalog.CatalogLocalStore
import com.jrlabs.baura.data.local.catalog.CatalogRemoteSource
import com.jrlabs.baura.data.local.catalog.RemotePerfume
import com.jrlabs.baura.data.local.catalog.SyncCursor
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/**
 * MetadataIndexManager - port de MetadataIndexManager.swift (Actor)
 *
 * Índice ligero del catálogo con caché permanente + sync incremental:
 * - Si el índice guardado es de una versión anterior a [CURRENT_INDEX_VERSION], se descarga entero.
 * - Cargar de disco NO sincroniza: los cambios los trae [syncIncrementalChanges], que AppStartupService
 *   llama una vez por sesión y solo tras el login (antes del login Firestore rechaza las consultas).
 * - El sync parte de cursores con la hora del servidor (el `updatedAt` / `deletedAt` más reciente recibido),
 *   no del reloj del móvil, y quita los perfumes borrados (colección `deleted_perfumes`).
 * - Los cursores se guardan DESPUÉS de guardar la caché en disco.
 */
class MetadataIndexManager(
    private val store: CatalogLocalStore,
    private val remote: CatalogRemoteSource,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()
    private val syncLock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    // In-memory cache for fast access
    @Volatile
    private var memoryCache: List<PerfumeMetadata>? = null

    // La versión guardada solo cambia al descargar: no hace falta leerla de DataStore en cada llamada
    @Volatile
    private var versionVerified = false

    // Splash, pantallas y AppStartupService piden el índice casi a la vez: un solo sync en curso
    private var runningSync: Deferred<Set<String>>? = null

    // MARK: - Public Interface

    /** true si el índice guardado es de la versión actual (si no, [getMetadataIndex] lo descarga entero) */
    suspend fun hasCurrentIndex(): Boolean = store.getIndexVersion() >= CURRENT_INDEX_VERSION

    /**
     * true si hay índice en memoria o en disco (no lee Firestore). No lo carga: antes se leía e interpretaba
     * el índice entero (unos 14 MB) solo para saber si existía, justo antes de cargarlo de verdad al arrancar
     */
    suspend fun hasCachedIndex(): Boolean = memoryCache?.isNotEmpty() == true || store.hasIndex()

    /**
     * Índice completo (memoria → disco → Firestore). Lanza excepción si hay que descargarlo y falla.
     * Equivalent to getMetadataIndex() in iOS
     */
    suspend fun getMetadataIndex(): List<PerfumeMetadata> = mutex.withLock {
        // 0. PRIMERO verificar versión del cache (antes de cualquier cache)
        val savedVersion = if (versionVerified) CURRENT_INDEX_VERSION else store.getIndexVersion()
        if (savedVersion < CURRENT_INDEX_VERSION) {
            AppLogger.info(TAG, "Cache version outdated (v$savedVersion -> v$CURRENT_INDEX_VERSION) - forcing full download...")
            memoryCache = null
            return@withLock performFullDownload()
        }

        versionVerified = true

        // 1. Memoria (muy rápido)
        memoryCache?.let { return@withLock it }

        // 2. Caché permanente (disco). Los cambios los trae AppStartupService tras el login
        val diskCache = store.loadIndex()
        if (diskCache != null) {
            if (diskCache.isEmpty()) {
                AppLogger.warning(TAG, "Cache vacío detectado - forzando descarga completa...")
                return@withLock performFullDownload()
            }
            AppLogger.info(TAG, "Loaded ${diskCache.size} from permanent cache")
            memoryCache = diskCache
            return@withLock diskCache
        }

        // 3. Primera vez: descarga completa
        AppLogger.info(TAG, "First download - this will take a moment...")
        performFullDownload()
    }

    /**
     * Como [getMetadataIndex], pero devuelve una lista vacía si falla (para las pantallas).
     * La lista vacía no se guarda en memoria: la siguiente llamada lo vuelve a intentar.
     */
    suspend fun getAllMetadata(): List<PerfumeMetadata> = try {
        getMetadataIndex()
    } catch (e: Exception) {
        AppLogger.error(TAG, "Could not load metadata index", e)
        emptyList()
    }

    /**
     * Hora (del servidor, en ms) del cambio más reciente del catálogo que tiene este dispositivo.
     * No cambia si el sync no trae nada nuevo, a diferencia de la hora del último sync.
     * Sin cursor, usa el `updatedAt` más reciente del índice en memoria, como iOS.
     */
    suspend fun latestCatalogChange(): Long? =
        store.loadCursor(UPDATES_CURSOR_KEY)?.let { it.seconds * 1000 + it.nanoseconds / 1_000_000 }
            ?: memoryCache?.mapNotNull { it.updatedAt?.toDate()?.time }?.maxOrNull()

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

    /** Fuerza descarga completa (útil para debug o después de cambios masivos) */
    suspend fun forceRefresh(): Boolean = try {
        mutex.withLock {
            store.clearIndex()
            memoryCache = null
            performFullDownload()
        }
        true
    } catch (e: Exception) {
        AppLogger.error(TAG, "Force refresh failed", e)
        false
    }

    // MARK: - Full download

    /** Se llama con [mutex] cogido: si otra llamada lo pide a la vez, espera y encuentra el índice en memoria */
    private suspend fun performFullDownload(): List<PerfumeMetadata> {
        val startTime = now()
        val documents = remote.fetchAllPerfumes()
        AppLogger.warning(TAG, "FIRESTORE READ: ${documents.size} docs (FULL INDEX) in ${now() - startTime}ms")

        val metadata = documents.mapNotNull { it.metadata }
        // El catálogo nunca está vacío: un índice vacío es un fallo y no se guarda (si se guardara, Inicio y
        // Explorar se quedarían sin perfumes hasta reinstalar)
        if (metadata.isEmpty()) throw IOException("The perfume catalogue came back empty")

        if (!store.saveIndex(metadata)) throw IOException("Could not save metadata index to disk")
        // Desde el inicio de la descarga: lo que cambie mientras dura lo recoge el siguiente sync
        store.saveLastSyncTimestamp(startTime)
        // El siguiente sync parte del cambio más reciente recibido; los borrados, de ese mismo punto
        store.saveCursor(UPDATES_CURSOR_KEY, latestUpdate(documents))
        store.saveCursor(DELETIONS_CURSOR_KEY, null)
        store.setIndexVersion(CURRENT_INDEX_VERSION)
        versionVerified = true

        memoryCache = metadata
        AppLogger.info(TAG, "Cached ${metadata.size} perfumes permanently (disk + memory) - version $CURRENT_INDEX_VERSION")
        return metadata
    }

    // MARK: - Incremental sync

    /**
     * Trae solo los cambios desde el último sync: perfumes modificados/creados (`updatedAt`) y borrados
     * (`deleted_perfumes`: un borrado no aparece en la consulta por `updatedAt`).
     * Devuelve los ids y keys de los perfumes cambiados o borrados (vacío si no hubo cambios).
     * Si ya hay un sync en curso, espera a ese en vez de lanzar otro.
     */
    suspend fun syncIncrementalChanges(): Set<String> {
        val sync = syncLock.withLock {
            runningSync?.takeIf { it.isActive }
                ?: scope.async { performIncrementalSync() }.also { runningSync = it }
        }
        return sync.await()
    }

    private suspend fun performIncrementalSync(): Set<String> {
        val lastSync = store.getLastSyncTimestamp()
        if (lastSync == null) {
            AppLogger.debug(TAG, "No last sync timestamp, skipping incremental sync")
            return emptySet()
        }
        AppLogger.info(TAG, "Syncing changes since ${"%.1f".format((now() - lastSync) / 3_600_000.0)}h ago")

        val startTime = now()
        // Sin cursor guardado (no debería pasar tras la descarga completa de la v16): la hora del último sync
        val since = store.loadCursor(UPDATES_CURSOR_KEY) ?: SyncCursor.fromMillis(lastSync)
        val deletionsSince = store.loadCursor(DELETIONS_CURSOR_KEY) ?: since

        val documents = remote.fetchPerfumesUpdatedAfter(since)
        // null si la consulta falla: el sync de cambios sigue, pero sin avanzar el cursor de borrados
        val deletions = try {
            remote.fetchDeletionsAfter(deletionsSince)
        } catch (e: Exception) {
            AppLogger.warning(TAG, "Could not fetch deleted perfumes: ${e.message}")
            null
        }
        val deletedIds = deletions?.map { it.id }?.toSet()

        // Los cursores avanzan hasta lo último recibido (cada consulta, el suyo), pero solo cuando esos
        // cambios ya están en disco: si la app se cerrara antes, el siguiente sync los vuelve a pedir
        val latestUpdate = latestUpdate(documents) ?: since
        suspend fun advanceCursors() {
            store.saveCursor(UPDATES_CURSOR_KEY, latestUpdate)
            if (deletions != null) {
                store.saveCursor(DELETIONS_CURSOR_KEY, deletions.mapNotNull { it.deletedAt }.maxOrNull() ?: deletionsSince)
            }
        }

        if (documents.isEmpty() && deletedIds.isNullOrEmpty()) {
            advanceCursors()
            AppLogger.info(TAG, "No changes since last sync")
            if (deletedIds != null) store.saveLastSyncTimestamp(startTime)
            return emptySet()
        }

        AppLogger.warning(TAG, "FIRESTORE READ: ${documents.size} docs + ${deletedIds?.size ?: 0} deleted (INCREMENTAL) in ${now() - startTime}ms")
        val updated = documents.mapNotNull { it.metadata }

        return mutex.withLock {
            val cached = (memoryCache ?: store.loadIndex() ?: emptyList()).toMutableList()

            // Borrados primero (si un id borrado se vuelve a crear, el harness quita su registro)
            val countBeforeDeletes = cached.size
            if (!deletedIds.isNullOrEmpty()) cached.removeAll { it.id in deletedIds }
            val deletedCount = countBeforeDeletes - cached.size

            // Merge: actualizar existentes y añadir nuevos
            val positions = cached.withIndex().associate { (index, item) -> item.id to index }.toMutableMap()
            var updatedCount = 0
            var newCount = 0
            for (item in updated) {
                val index = positions[item.id]
                if (index != null) {
                    cached[index] = item
                    updatedCount++
                } else {
                    positions[item.id] = cached.size
                    cached.add(item)
                    newCount++
                }
            }

            // Si falla el guardado, los cursores no avanzan y se repiten estos cambios
            if (!store.saveIndex(cached)) throw IOException("Could not save metadata index to disk")
            advanceCursors()
            if (deletedIds != null) store.saveLastSyncTimestamp(startTime)
            memoryCache = cached

            AppLogger.info(TAG, "Synced: ${cached.size} total ($updatedCount updated, $newCount new, $deletedCount deleted)")
            updated.flatMap { listOf(it.id, it.key) }.filter { it.isNotEmpty() }.toSet() + deletedIds.orEmpty()
        }
    }

    private fun latestUpdate(documents: List<RemotePerfume>): SyncCursor? =
        documents.mapNotNull { it.updatedAt }.maxOrNull()

    /** Solo memoria (al borrar la caché desde Ajustes, para que se vuelva a leer de disco o Firestore) */
    fun clearMemory() {
        memoryCache = null
        versionVerified = false
    }

    /**
     * Get cache statistics
     */
    suspend fun getCacheStats(): CacheStats {
        val metadata = memoryCache ?: store.loadIndex()
        return CacheStats(
            perfumeCount = metadata?.size ?: 0,
            lastSyncTimestamp = store.getLastSyncTimestamp(),
            cacheVersion = "v${store.getIndexVersion()}",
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
        private const val TAG = "MetadataIndexManager"

        // Misma versión que iOS (MetadataIndexManager.currentCacheVersion). v16: nota viva y votos.
        // Subirla solo para cambios estructurales del modelo: obliga a descargar el índice entero.
        const val CURRENT_INDEX_VERSION = 16

        const val UPDATES_CURSOR_KEY = "metadata_index_updates_cursor"
        const val DELETIONS_CURSOR_KEY = "metadata_index_deletions_cursor"
    }
}
