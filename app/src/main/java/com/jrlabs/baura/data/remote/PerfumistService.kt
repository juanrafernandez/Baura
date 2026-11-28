package com.jrlabs.baura.data.remote

import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.jrlabs.baura.data.model.Perfumist
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * PerfumistService - Manages perfumist (fragrance creator) data
 * Equivalent to PerfumistService.swift in iOS
 *
 * Features:
 * - Fetch all perfumists with translations
 * - Fetch by name
 * - Fetch by keys (batch)
 * - Real-time listener
 */
@Singleton
class PerfumistService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "PerfumistService"
        private const val COLLECTION_PERFUMISTS = "perfumists"
        private const val FIRESTORE_IN_LIMIT = 30 // Firestore limits whereIn to 30 elements
    }

    /**
     * Get current language code
     */
    private val language: String
        get() = Locale.getDefault().language.takeIf { it in listOf("es", "en") } ?: "es"

    /**
     * Fetch all perfumists from Firestore
     * @return List of perfumists with localized names
     */
    suspend fun fetchPerfumists(): List<Perfumist> {
        return try {
            val snapshot = firestore.collection(COLLECTION_PERFUMISTS)
                .get()
                .await()

            val perfumists = snapshot.documents.mapNotNull { doc ->
                try {
                    Perfumist.fromFirestore(doc.id, doc.data ?: emptyMap(), language)
                } catch (e: Exception) {
                    AppLogger.warning(TAG, "Failed to parse perfumist ${doc.id}: ${e.message}")
                    null
                }
            }

            AppLogger.info(TAG, "Loaded ${perfumists.size} perfumists from Firebase")
            perfumists
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to fetch perfumists", e)
            emptyList()
        }
    }

    /**
     * Fetch a perfumist by name (searches in all translations)
     * @param name The name to search for (case-insensitive)
     * @return The matching perfumist or null
     */
    suspend fun fetchPerfumistByName(name: String): Perfumist? {
        return try {
            val snapshot = firestore.collection(COLLECTION_PERFUMISTS)
                .get()
                .await()

            for (doc in snapshot.documents) {
                val data = doc.data ?: continue

                @Suppress("UNCHECKED_CAST")
                val translations = data["translations"] as? Map<String, Any> ?: continue

                // Check ES name
                @Suppress("UNCHECKED_CAST")
                val esData = translations["es"] as? Map<String, Any>
                val esName = esData?.get("name") as? String
                if (esName?.lowercase() == name.lowercase()) {
                    return Perfumist.fromFirestore(doc.id, data, "es")
                }

                // Check EN name
                @Suppress("UNCHECKED_CAST")
                val enData = translations["en"] as? Map<String, Any>
                val enName = enData?.get("name") as? String
                if (enName?.lowercase() == name.lowercase()) {
                    return Perfumist.fromFirestore(doc.id, data, "en")
                }
            }

            AppLogger.debug(TAG, "Perfumist not found: $name")
            null
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to fetch perfumist by name: $name", e)
            null
        }
    }

    /**
     * Fetch perfumists by document IDs (keys)
     * Returns a dictionary [key: name] for found perfumists
     * Handles Firestore's 30-element limit for whereIn queries
     *
     * @param keys List of document IDs to fetch
     * @return Map of document ID to localized name
     */
    suspend fun fetchPerfumistsByKeys(keys: List<String>): Map<String, String> {
        if (keys.isEmpty()) return emptyMap()

        val result = mutableMapOf<String, String>()

        try {
            // Split into chunks of 30 (Firestore limit)
            val chunks = keys.chunked(FIRESTORE_IN_LIMIT)

            for (chunk in chunks) {
                val snapshot = firestore.collection(COLLECTION_PERFUMISTS)
                    .whereIn(FieldPath.documentId(), chunk)
                    .get()
                    .await()

                for (doc in snapshot.documents) {
                    val data = doc.data ?: continue

                    // Extract name from translations
                    @Suppress("UNCHECKED_CAST")
                    val translations = data["translations"] as? Map<String, Any> ?: continue
                    @Suppress("UNCHECKED_CAST")
                    val langData = translations[language] as? Map<String, Any>
                        ?: translations["es"] as? Map<String, Any>
                        ?: continue

                    val name = langData["name"] as? String
                    if (name != null) {
                        result[doc.id] = name
                    }
                }
            }

            AppLogger.info(TAG, "Fetched ${result.size} perfumists by keys")
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to fetch perfumists by keys", e)
        }

        return result
    }

    /**
     * Listen to perfumists changes in real-time
     * @return Flow of perfumist list updates
     */
    fun listenToPerfumistsChanges(): Flow<List<Perfumist>> = callbackFlow {
        val lang = language // Capture current language

        val listener = firestore.collection(COLLECTION_PERFUMISTS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.error(TAG, "Listener error", error)
                    return@addSnapshotListener
                }

                val perfumists = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        Perfumist.fromFirestore(doc.id, doc.data ?: emptyMap(), lang)
                    } catch (e: Exception) {
                        AppLogger.warning(TAG, "Failed to parse perfumist ${doc.id}")
                        null
                    }
                } ?: emptyList()

                trySend(perfumists)
            }

        awaitClose {
            listener.remove()
            AppLogger.debug(TAG, "Perfumists listener removed")
        }
    }

    /**
     * Listen to perfumists changes with callback (alternative API)
     * @param onResult Callback with Result containing list of perfumists
     * @return ListenerRegistration to remove the listener
     */
    fun listenToPerfumistsChanges(
        onResult: (Result<List<Perfumist>>) -> Unit
    ): ListenerRegistration {
        val lang = language

        return firestore.collection(COLLECTION_PERFUMISTS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                    return@addSnapshotListener
                }

                val perfumists = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        Perfumist.fromFirestore(doc.id, doc.data ?: emptyMap(), lang)
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()

                onResult(Result.success(perfumists))
            }
    }
}
