package com.jrlabs.baura.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * PerfumeService - Handles perfume data operations
 * Equivalent to PerfumeService.swift
 */
@Singleton
class PerfumeService @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val metadataIndexManager: MetadataIndexManager
) {
    /**
     * Get all perfumes metadata from cache
     */
    suspend fun getAllMetadata(): List<PerfumeMetadata> {
        return metadataIndexManager.getAllMetadata()
    }

    /**
     * Get perfume by ID (full data from Firestore)
     */
    suspend fun getPerfumeById(id: String): Perfume? {
        return try {
            val snapshot = firestore.collection(COLLECTION_PERFUMES)
                .document(id)
                .get()
                .await()
            snapshot.toObject(Perfume::class.java)?.copy(id = snapshot.id)
        } catch (e: Exception) {
            AppLogger.Perfume.error("Failed to get perfume: $id", e)
            null
        }
    }

    /**
     * Get perfume by key (unique identifier)
     */
    suspend fun getPerfumeByKey(key: String): Perfume? {
        return try {
            val snapshot = firestore.collection(COLLECTION_PERFUMES)
                .whereEqualTo("key", key)
                .limit(1)
                .get()
                .await()

            snapshot.documents.firstOrNull()?.let { doc ->
                doc.toObject(Perfume::class.java)?.copy(id = doc.id)
            }
        } catch (e: Exception) {
            AppLogger.Perfume.error("Failed to get perfume by key: $key", e)
            null
        }
    }

    /**
     * Get multiple perfumes by IDs
     */
    suspend fun getPerfumesByIds(ids: List<String>): List<Perfume> {
        if (ids.isEmpty()) return emptyList()

        return try {
            // Firestore whereIn has a limit of 10, so we need to batch
            val batches = ids.chunked(10)
            val results = mutableListOf<Perfume>()

            for (batch in batches) {
                val snapshot = firestore.collection(COLLECTION_PERFUMES)
                    .whereIn("__name__", batch.map { firestore.collection(COLLECTION_PERFUMES).document(it) })
                    .get()
                    .await()

                val perfumes = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(Perfume::class.java)?.copy(id = doc.id)
                }
                results.addAll(perfumes)
            }

            results
        } catch (e: Exception) {
            AppLogger.Perfume.error("Failed to get perfumes by IDs", e)
            emptyList()
        }
    }

    /**
     * Search perfumes by name, brand, or family
     */
    suspend fun search(query: String): List<PerfumeMetadata> {
        val results = metadataIndexManager.search(query)
        AppLogger.Perfume.search(query, results.size)
        return results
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
        val results = metadataIndexManager.filter(
            families = families,
            genders = genders,
            seasons = seasons,
            occasions = occasions,
            prices = prices,
            brands = brands
        )
        AppLogger.Perfume.filter("combined", results.size)
        return results
    }

    /**
     * Get perfumes with pagination (from Firestore)
     */
    suspend fun getPerfumesPaginated(
        limit: Int = 50,
        lastPerfumeId: String? = null
    ): List<Perfume> {
        return try {
            var query = firestore.collection(COLLECTION_PERFUMES)
                .orderBy("name", Query.Direction.ASCENDING)
                .limit(limit.toLong())

            if (lastPerfumeId != null) {
                val lastDoc = firestore.collection(COLLECTION_PERFUMES)
                    .document(lastPerfumeId)
                    .get()
                    .await()
                query = query.startAfter(lastDoc)
            }

            val snapshot = query.get().await()
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(Perfume::class.java)?.copy(id = doc.id)
            }
        } catch (e: Exception) {
            AppLogger.Perfume.error("Failed to get paginated perfumes", e)
            emptyList()
        }
    }

    /**
     * Force refresh cache
     */
    suspend fun refreshCache(): Boolean {
        return metadataIndexManager.forceRefresh()
    }

    /**
     * Trae los cambios del catálogo (true si hubo alguno)
     */
    suspend fun syncCacheIfNeeded(): Boolean = try {
        metadataIndexManager.syncIncrementalChanges().isNotEmpty()
    } catch (e: Exception) {
        AppLogger.Perfume.error("Catalog sync failed", e)
        false
    }

    companion object {
        private const val COLLECTION_PERFUMES = "perfumes"
    }
}
