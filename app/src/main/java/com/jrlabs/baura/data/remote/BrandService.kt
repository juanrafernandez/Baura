package com.jrlabs.baura.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.jrlabs.baura.data.model.Brand
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * BrandService - Manages brand data from Firestore
 * Equivalent to BrandService.swift in iOS
 *
 * Features:
 * - Fetch all brands with translations
 * - Fetch brand keys with associated perfumes
 * - Real-time listener for brand changes
 */
@Singleton
class BrandService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "BrandService"
        private const val COLLECTION_BRANDS = "brands"
    }

    /**
     * Get current language code
     */
    private val language: String
        get() = Locale.getDefault().language.takeIf { it in listOf("es", "en") } ?: "es"

    /**
     * Fetch all brands from Firestore
     * @return List of brands with localized names and descriptions
     */
    suspend fun fetchBrands(): List<Brand> {
        return try {
            val snapshot = firestore.collection(COLLECTION_BRANDS)
                .get()
                .await()

            val brands = snapshot.documents.mapNotNull { doc ->
                try {
                    val data = doc.data ?: return@mapNotNull null
                    Brand.fromFirestore(doc.id, data, language)
                } catch (e: Exception) {
                    AppLogger.warning(TAG, "Failed to parse brand ${doc.id}: ${e.message}")
                    null
                }
            }

            AppLogger.info(TAG, "Loaded ${brands.size} brands from Firebase")
            brands
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to fetch brands", e)
            emptyList()
        }
    }

    /**
     * Fetch brand keys that have associated perfumes
     * @return List of brand keys
     */
    suspend fun fetchBrandKeysWithPerfumes(): List<String> {
        return try {
            val snapshot = firestore.collection(COLLECTION_BRANDS)
                .get()
                .await()

            val brandKeys = snapshot.documents.mapNotNull { doc ->
                doc.data?.get("key") as? String
            }

            if (brandKeys.isEmpty()) {
                AppLogger.warning(TAG, "No brands found in Firestore")
            }

            brandKeys
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to fetch brand keys", e)
            emptyList()
        }
    }

    /**
     * Listen to brand changes in real-time
     * @return Flow of brand list updates
     */
    fun listenToBrandsChanges(): Flow<List<Brand>> = callbackFlow {
        val lang = language // Capture current language

        val listener = firestore.collection(COLLECTION_BRANDS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.error(TAG, "Listener error", error)
                    return@addSnapshotListener
                }

                val brands = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val data = doc.data ?: return@mapNotNull null
                        Brand.fromFirestore(doc.id, data, lang)
                    } catch (e: Exception) {
                        AppLogger.warning(TAG, "Failed to parse brand ${doc.id}")
                        null
                    }
                } ?: emptyList()

                trySend(brands)
            }

        awaitClose {
            listener.remove()
            AppLogger.debug(TAG, "Brands listener removed")
        }
    }

    /**
     * Listen to brand changes with callback (alternative API)
     * @param onResult Callback with Result containing list of brands
     * @return ListenerRegistration to remove the listener
     */
    fun listenToBrandsChanges(
        onResult: (Result<List<Brand>>) -> Unit
    ): ListenerRegistration {
        val lang = language

        return firestore.collection(COLLECTION_BRANDS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                    return@addSnapshotListener
                }

                val brands = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val data = doc.data ?: return@mapNotNull null
                        Brand.fromFirestore(doc.id, data, lang)
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()

                onResult(Result.success(brands))
            }
    }
}
