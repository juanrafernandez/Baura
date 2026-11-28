package com.jrlabs.baura.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.jrlabs.baura.data.model.Family
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * FamilyService - Manages olfactory family data from Firestore
 * Equivalent to FamilyService.swift in iOS
 *
 * Features:
 * - Fetch all families with translations
 * - Real-time listener for family changes
 */
@Singleton
class FamilyService @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FamilyService"
        private const val COLLECTION_FAMILIES = "families"
    }

    /**
     * Get current language code
     */
    private val language: String
        get() = Locale.getDefault().language.takeIf { it in listOf("es", "en") } ?: "es"

    /**
     * Fetch all families from Firestore
     * @return List of families with localized names and descriptions
     */
    suspend fun fetchFamilies(): List<Family> {
        return try {
            AppLogger.debug(TAG, "Fetching from 'families' collection, language: $language")

            val snapshot = firestore.collection(COLLECTION_FAMILIES)
                .get()
                .await()

            AppLogger.debug(TAG, "Got ${snapshot.documents.size} documents from Firestore")

            val families = snapshot.documents.mapNotNull { doc ->
                try {
                    val data = doc.data ?: return@mapNotNull null
                    Family.fromFirestore(doc.id, data, language)
                } catch (e: Exception) {
                    AppLogger.warning(TAG, "Failed to parse family ${doc.id}: ${e.message}")
                    null
                }
            }

            AppLogger.info(TAG, "Loaded ${families.size} families from Firebase")
            families
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to fetch families", e)
            emptyList()
        }
    }

    /**
     * Listen to family changes in real-time
     * @return Flow of family list updates
     */
    fun listenToFamiliesChanges(): Flow<List<Family>> = callbackFlow {
        val lang = language // Capture current language

        val listener = firestore.collection(COLLECTION_FAMILIES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.error(TAG, "Listener error", error)
                    return@addSnapshotListener
                }

                val families = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val data = doc.data ?: return@mapNotNull null
                        Family.fromFirestore(doc.id, data, lang)
                    } catch (e: Exception) {
                        AppLogger.warning(TAG, "Failed to parse family ${doc.id}")
                        null
                    }
                } ?: emptyList()

                trySend(families)
            }

        awaitClose {
            listener.remove()
            AppLogger.debug(TAG, "Families listener removed")
        }
    }

    /**
     * Listen to family changes with callback (alternative API)
     * @param onResult Callback with Result containing list of families
     * @return ListenerRegistration to remove the listener
     */
    fun listenToFamiliesChanges(
        onResult: (Result<List<Family>>) -> Unit
    ): ListenerRegistration {
        val lang = language

        return firestore.collection(COLLECTION_FAMILIES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onResult(Result.failure(error))
                    return@addSnapshotListener
                }

                val families = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val data = doc.data ?: return@mapNotNull null
                        Family.fromFirestore(doc.id, data, lang)
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()

                onResult(Result.success(families))
            }
    }
}
