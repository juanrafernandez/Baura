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
import com.jrlabs.baura.utils.AppLogger
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * CacheManager - Equivalent to CacheManager.swift (Actor in Swift)
 * Provides permanent disk cache with no expiration.
 * Uses DataStore for preferences and file system for large data.
 */

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "baura_cache")

@Singleton
class CacheManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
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
        File(context.cacheDir, CACHE_DIRECTORY).also { it.mkdirs() }
    }

    // MARK: - Keys
    private object Keys {
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val CACHE_VERSION = stringPreferencesKey("cache_version")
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
    suspend inline fun <reified T> save(obj: T, key: String) {
        mutex.withLock {
            try {
                val file = File(cacheDir, "$key.json")
                val jsonString = json.encodeToString(kotlinx.serialization.serializer<T>(), obj)
                file.writeText(jsonString)
            } catch (e: Exception) {
                AppLogger.error("CacheManager", "Cache operation failed", e)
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
    suspend fun saveLastSyncTimestamp(timestamp: Long = System.currentTimeMillis()) {
        context.dataStore.edit { preferences ->
            preferences[Keys.LAST_SYNC_TIMESTAMP] = timestamp
        }
    }

    /**
     * Get last sync timestamp
     */
    suspend fun getLastSyncTimestamp(): Long? {
        return context.dataStore.data.map { preferences ->
            preferences[Keys.LAST_SYNC_TIMESTAMP]
        }.first()
    }

    /**
     * Save cache version
     */
    suspend fun saveCacheVersion(version: String) {
        context.dataStore.edit { preferences ->
            preferences[Keys.CACHE_VERSION] = version
        }
    }

    /**
     * Get cache version
     */
    suspend fun getCacheVersion(): String? {
        return context.dataStore.data.map { preferences ->
            preferences[Keys.CACHE_VERSION]
        }.first()
    }

    // MARK: - Cache Management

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
        // v12: Corregido mapeo de imageURL (era image_url incorrecto)
        const val CURRENT_CACHE_VERSION = "v12"

        // Cache keys
        const val KEY_PERFUME_METADATA = "perfume_metadata_index"
        const val KEY_BRANDS = "brands_cache"
        const val KEY_FAMILIES = "families_cache"
        const val KEY_NOTES = "notes_cache"
        const val KEY_QUESTIONS = "questions_cache"
        const val KEY_USER_PROFILES = "user_profiles_cache"
    }
}
