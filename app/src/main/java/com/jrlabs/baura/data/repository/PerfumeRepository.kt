package com.jrlabs.baura.data.repository

import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.remote.PerfumeService
import javax.inject.Inject
import javax.inject.Singleton

/**
 * PerfumeRepository - Perfume data repository
 */
@Singleton
class PerfumeRepository @Inject constructor(
    private val perfumeService: PerfumeService,
    private val metadataIndexManager: MetadataIndexManager
) {
    suspend fun getAllMetadata(): List<PerfumeMetadata> = perfumeService.getAllMetadata()

    /**
     * Get all perfumes from the cached metadata
     * Converts PerfumeMetadata to Perfume objects for recommendation scoring
     */
    suspend fun getPerfumes(): List<Perfume> = perfumeService.getAllMetadata().map { it.toPerfume() }

    suspend fun getPerfumeById(id: String): Perfume? = perfumeService.getPerfumeById(id)

    suspend fun getPerfumeByKey(key: String): Perfume? = perfumeService.getPerfumeByKey(key)

    suspend fun getPerfumesByIds(ids: List<String>): List<Perfume> = perfumeService.getPerfumesByIds(ids)

    suspend fun search(query: String): List<PerfumeMetadata> = perfumeService.search(query)

    suspend fun filter(
        families: List<String>? = null,
        genders: List<String>? = null,
        seasons: List<String>? = null,
        occasions: List<String>? = null,
        prices: List<String>? = null,
        brands: List<String>? = null
    ): List<PerfumeMetadata> = perfumeService.filter(
        families = families,
        genders = genders,
        seasons = seasons,
        occasions = occasions,
        prices = prices,
        brands = brands
    )

    suspend fun getPerfumesPaginated(
        limit: Int = 50,
        lastPerfumeId: String? = null
    ): List<Perfume> = perfumeService.getPerfumesPaginated(limit, lastPerfumeId)

    suspend fun refreshCache(): Boolean = perfumeService.refreshCache()

    suspend fun syncCacheIfNeeded(): Boolean = perfumeService.syncCacheIfNeeded()

    suspend fun getCacheStats(): MetadataIndexManager.CacheStats = metadataIndexManager.getCacheStats()
}
