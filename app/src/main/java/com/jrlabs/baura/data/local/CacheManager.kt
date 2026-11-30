package com.jrlabs.baura.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import com.jrlabs.baura.data.local.catalog.CatalogLocalStore
import com.jrlabs.baura.data.local.catalog.SyncCursor
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.utils.AppLogger
import androidx.datastore.preferences.core.intPreferencesKey
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * CacheManager - Equivalent to CacheManager.swift (Actor in Swift)
 * Provides permanent disk cache with no expiration.
 * Uses DataStore for preferences and file system for large data.
 *
 * Los ficheros van en filesDir (permanente): en cacheDir el sistema podía borrar el catálogo
 * y obligar a descargarlo entero otra vez (iOS lo movió de Library/Caches a Application Support).
 */

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "baura_cache")

@Singleton
class CacheManager @Inject constructor(
    @ApplicationContext private val context: Context
) : CatalogLocalStore {
    @PublishedApi
    internal val mutex = Mutex()

    @PublishedApi
    internal val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    @PublishedApi
    internal val cacheDir: File by lazy {
        // Las versiones anteriores guardaban en cacheDir: se borra (se vuelve a descargar con la v16)
        File(context.cacheDir, CACHE_DIRECTORY).takeIf { it.exists() }?.deleteRecursively()
        File(context.filesDir, CACHE_DIRECTORY).also { it.mkdirs() }
    }

    // MARK: - Keys
    private object Keys {
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val INDEX_VERSION = intPreferencesKey("metadata_index_version")
    }

    // MARK: - Save Operations

    /**
     * Save an object to disk cache using serializer
     */
    suspend fun <T> save(obj: T, key: String, serializer: KSerializer<T>) {
        mutex.withLock {
            try {
                val file = File(cacheDir, "$key.json")
                val jsonString = json.encodeToString(serializer, obj)
                file.writeText(jsonString)
            } catch (e: Exception) {
                AppLogger.error("CacheManager", "Cache operation failed", e)
            }
        }
    }

    /**
     * Save an object to disk cache (inline version)
     */
    suspend inline fun <reified T> save(obj: T, key: String): Boolean {
        return mutex.withLock {
            try {
                val file = File(cacheDir, "$key.json")
                val tmp = File(cacheDir, "$key.json.tmp")
                tmp.writeText(json.encodeToString(kotlinx.serialization.serializer<T>(), obj))
                // Escritura atómica: si la app muere a medias, el fichero anterior sigue entero
                if (!tmp.renameTo(file)) {
                    file.delete()
                    check(tmp.renameTo(file)) { "Could not move $tmp to $file" }
                }
                true
            } catch (e: Exception) {
                AppLogger.error("CacheManager", "Cache operation failed", e)
                false
            }
        }
    }

    /**
     * Load an object from disk cache using serializer
     */
    suspend fun <T> load(key: String, serializer: KSerializer<T>): T? {
        return mutex.withLock {
            try {
                val file = File(cacheDir, "$key.json")
                if (file.exists()) {
                    val jsonString = file.readText()
                    json.decodeFromString(serializer, jsonString)
                } else {
                    null
                }
            } catch (e: Exception) {
                AppLogger.error("CacheManager", "Cache operation failed", e)
                null
            }
        }
    }

    /**
     * Load an object from disk cache (inline version)
     */
    suspend inline fun <reified T> load(key: String): T? {
        return mutex.withLock {
            try {
                val file = File(cacheDir, "$key.json")
                if (file.exists()) {
                    val jsonString = file.readText()
                    json.decodeFromString(kotlinx.serialization.serializer<T>(), jsonString)
                } else {
                    null
                }
            } catch (e: Exception) {
                AppLogger.error("CacheManager", "Cache operation failed", e)
                null
            }
        }
    }

    /**
     * Delete a cached object
     */
    suspend fun delete(key: String) {
        mutex.withLock {
            try {
                val file = File(cacheDir, "$key.json")
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                AppLogger.error("CacheManager", "Cache operation failed", e)
            }
        }
    }

    /**
     * Check if cache exists for key
     */
    suspend fun exists(key: String): Boolean {
        return mutex.withLock {
            File(cacheDir, "$key.json").exists()
        }
    }

    // MARK: - Timestamp Operations

    /**
     * Save last sync timestamp
     */
    override suspend fun saveLastSyncTimestamp(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[Keys.LAST_SYNC_TIMESTAMP] = timestamp
        }
    }

    /**
     * Get last sync timestamp
     */
    override suspend fun getLastSyncTimestamp(): Long? {
        return context.dataStore.data.map { preferences ->
            preferences[Keys.LAST_SYNC_TIMESTAMP]
        }.first()
    }

    // MARK: - Catalog index (CatalogLocalStore)

    override suspend fun loadIndex(): List<PerfumeMetadata>? = load(KEY_PERFUME_METADATA)

    /** Mira el archivo, no lo lee: una lista vacía guardada ocupa 2 bytes ("[]") */
    override suspend fun hasIndex(): Boolean = mutex.withLock {
        File(cacheDir, "$KEY_PERFUME_METADATA.json").let { it.exists() && it.length() > EMPTY_LIST_BYTES }
    }

    override suspend fun saveIndex(index: List<PerfumeMetadata>): Boolean = save(index, KEY_PERFUME_METADATA)

    override suspend fun clearIndex() = delete(KEY_PERFUME_METADATA)

    override suspend fun getIndexVersion(): Int =
        context.dataStore.data.map { it[Keys.INDEX_VERSION] ?: 0 }.first()

    override suspend fun setIndexVersion(version: Int) {
        context.dataStore.edit { it[Keys.INDEX_VERSION] = version }
    }

    override suspend fun loadCursor(key: String): SyncCursor? =
        SyncCursor.decode(context.dataStore.data.map { it[stringPreferencesKey(key)] }.first())

    override suspend fun saveCursor(key: String, cursor: SyncCursor?) {
        context.dataStore.edit { preferences ->
            if (cursor == null) preferences.remove(stringPreferencesKey(key))
            else preferences[stringPreferencesKey(key)] = cursor.encode()
        }
    }

    // MARK: - Cache Management

    /**
     * Borra solo los datos del usuario, de cualquier cuenta (CacheManager.clearUserData en iOS).
     * El catálogo es público y se conserva: borrarlo al cerrar sesión obligaba a descargarlo entero.
     */
    suspend fun clearUserData() {
        val cleared = mutex.withLock {
            cacheDir.listFiles()
                ?.filter { file -> USER_KEY_PREFIXES.any { file.name.startsWith(it) } }
                ?.count { it.delete() } ?: 0
        }
        AppLogger.info("CacheManager", "User data cleared from cache ($cleared files)")
    }

    /**
     * Get total cache size in bytes
     */
    suspend fun getCacheSize(): Long {
        return mutex.withLock {
            cacheDir.walkTopDown()
                .filter { it.isFile }
                .map { it.length() }
                .sum()
        }
    }

    /**
     * Get formatted cache size string
     */
    suspend fun getFormattedCacheSize(): String {
        val bytes = getCacheSize()
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> "${bytes / (1024 * 1024)} MB"
        }
    }

    /**
     * Clear all cached data
     */
    suspend fun clearCache() {
        mutex.withLock {
            cacheDir.listFiles()?.forEach { it.delete() }
        }
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }

    /**
     * Clear specific cache by key pattern
     */
    suspend fun clearCacheByPattern(pattern: String) {
        mutex.withLock {
            cacheDir.listFiles()
                ?.filter { it.name.contains(pattern) }
                ?.forEach { it.delete() }
        }
    }

    companion object {
        private const val CACHE_DIRECTORY = "baura_cache"

        /** Prefijos de los ficheros con datos del usuario (el resto es catálogo público) */
        val USER_KEY_PREFIXES = listOf("user_profiles_cache", "user-", "tried_perfumes-", "wishlist-")

        // La versión del índice del catálogo está en MetadataIndexManager.CURRENT_INDEX_VERSION (como iOS)

        // Cache keys
        const val KEY_PERFUME_METADATA = "perfume_metadata_index"
        private const val EMPTY_LIST_BYTES = 2L
        const val KEY_BRANDS = "brands_cache"
        const val KEY_FAMILIES = "families_cache"
        const val KEY_NOTES = "notes_cache"
        const val KEY_QUESTIONS = "questions_cache"
        const val KEY_USER_PROFILES = "user_profiles_cache"
    }
}
