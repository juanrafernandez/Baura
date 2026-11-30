package com.jrlabs.baura.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.model.WishlistItem
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.data.remote.WishlistService
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Enriched tried perfume with additional perfume details
 */
data class EnrichedTriedPerfume(
    val perfumeId: String,
    val perfumeName: String,
    val perfumeBrand: String,
    val perfumeImageURL: String?,
    val family: String?,
    val perfumeGender: String?,
    val personalRating: Double,
    val globalRating: Double?
)

/**
 * Enriched wishlist item with additional perfume details
 */
data class EnrichedWishlistItem(
    val perfumeId: String,
    val perfumeName: String,
    val perfumeBrand: String,
    val perfumeImageURL: String?,
    val family: String?,
    val globalRating: Double?
)

/**
 * LibraryViewModel - Manages library screen state
 *
 * OPTIMIZED: Uses MetadataIndexManager for instant local lookups (like iOS)
 * instead of making Firebase calls for each perfume.
 */
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val wishlistService: WishlistService,
    private val triedPerfumeService: TriedPerfumeService,
    private val metadataIndexManager: MetadataIndexManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        // Load wishlist with separate loading flag
        viewModelScope.launch {
            wishlistService.getWishlistFlow().collect { items ->
                // Enrich on IO thread using local metadata index (no Firebase calls!)
                val enrichedItems = enrichWishlistItemsFromIndex(items)
                _uiState.update {
                    it.copy(
                        wishlistItems = enrichedItems,
                        isLoadingWishlist = false,
                        hasLoadedWishlist = true
                    )
                }
            }
        }

        // Load tried perfumes with separate loading flag
        viewModelScope.launch {
            triedPerfumeService.getTriedPerfumesFlow().collect { items ->
                // Enrich on IO thread using local metadata index (no Firebase calls!)
                val enrichedItems = enrichTriedPerfumesFromIndex(items)
                _uiState.update {
                    it.copy(
                        triedPerfumes = enrichedItems,
                        isLoadingTriedPerfumes = false,
                        hasLoadedTriedPerfumes = true
                    )
                }
            }
        }
    }

    /**
     * Enrich tried perfumes using LOCAL metadata index (like iOS)
     * NO Firebase calls - instant lookup from memory cache
     * Sorted by personal rating (highest first), with 0-rated at the end
     */
    private suspend fun enrichTriedPerfumesFromIndex(items: List<TriedPerfume>): List<EnrichedTriedPerfume> {
        if (items.isEmpty()) return emptyList()

        val startTime = System.currentTimeMillis()
        val perfumeIds = items.map { it.perfumeId }

        // Fast local lookup from metadata index (O(n) memory search, no network!)
        val metadataMap = metadataIndexManager.getByIdsOrKeys(perfumeIds)

        val result = items.map { item ->
            val metadata = metadataMap[item.perfumeId]
            EnrichedTriedPerfume(
                perfumeId = item.perfumeId,
                perfumeName = metadata?.name ?: item.perfumeName ?: item.perfumeId.replace("_", " "),
                perfumeBrand = metadata?.toPerfume()?.brandName ?: item.perfumeBrand ?: "", // nombre de la marca, no su clave
                perfumeImageURL = metadata?.imageURL ?: item.perfumeImageURL,
                family = metadata?.family,
                perfumeGender = metadata?.gender,
                personalRating = item.rating,
                globalRating = metadata?.currentRating
            )
        }.sortedByDescending { it.personalRating }

        val elapsed = System.currentTimeMillis() - startTime
        AppLogger.debug("LibraryViewModel", "Enriched ${items.size} tried perfumes in ${elapsed}ms (local index)")

        return result
    }

    /**
     * Enrich wishlist items using LOCAL metadata index (like iOS)
     * NO Firebase calls - instant lookup from memory cache
     */
    private suspend fun enrichWishlistItemsFromIndex(items: List<WishlistItem>): List<EnrichedWishlistItem> {
        if (items.isEmpty()) return emptyList()

        val startTime = System.currentTimeMillis()
        val perfumeIds = items.map { it.perfumeId }

        // Fast local lookup from metadata index (O(n) memory search, no network!)
        val metadataMap = metadataIndexManager.getByIdsOrKeys(perfumeIds)

        val result = items.map { item ->
            val metadata = metadataMap[item.perfumeId]
            EnrichedWishlistItem(
                perfumeId = item.perfumeId,
                perfumeName = metadata?.name ?: item.perfumeName ?: item.perfumeId.replace("_", " "),
                perfumeBrand = metadata?.toPerfume()?.brandName ?: item.perfumeBrand ?: "", // nombre de la marca, no su clave
                perfumeImageURL = metadata?.imageURL ?: item.perfumeImageURL,
                family = metadata?.family,
                globalRating = metadata?.currentRating
            )
        }

        val elapsed = System.currentTimeMillis() - startTime
        AppLogger.debug("LibraryViewModel", "Enriched ${items.size} wishlist items in ${elapsed}ms (local index)")

        return result
    }

    fun removeFromWishlist(perfumeId: String) {
        viewModelScope.launch {
            wishlistService.removeFromWishlist(perfumeId)
        }
    }

    fun removeFromTried(perfumeId: String) {
        viewModelScope.launch {
            triedPerfumeService.removeTriedPerfume(perfumeId)
        }
    }
}

data class LibraryUiState(
    // Separate loading flags like iOS - distinguish "loading" from "empty after loaded"
    val isLoadingTriedPerfumes: Boolean = true,
    val isLoadingWishlist: Boolean = true,
    val hasLoadedTriedPerfumes: Boolean = false,
    val hasLoadedWishlist: Boolean = false,
    val wishlistItems: List<EnrichedWishlistItem> = emptyList(),
    val triedPerfumes: List<EnrichedTriedPerfume> = emptyList(),
    val error: String? = null
)
