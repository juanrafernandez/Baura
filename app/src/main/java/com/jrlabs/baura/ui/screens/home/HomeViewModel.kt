package com.jrlabs.baura.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.WishlistItem
import com.jrlabs.baura.data.remote.ProfileService
import com.jrlabs.baura.data.remote.RecommendationUpdateService
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.data.remote.UserService
import com.jrlabs.baura.data.remote.WishlistService
import com.jrlabs.baura.utils.AppLogger
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * HomeViewModel - Manages home screen state
 * Equivalent to combined state from iOS HomeTabView
 *
 * Optimized for fast loading:
 * - Pre-loads metadata cache in parallel with other data
 * - Avoids redundant getAllMetadata() calls
 * - Uses cached metadata for perfume lookups
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val userService: UserService,
    private val profileService: ProfileService,
    private val wishlistService: WishlistService,
    private val triedPerfumeService: TriedPerfumeService,
    private val metadataIndexManager: MetadataIndexManager,
    private val cacheManager: CacheManager,
    private val recommendationUpdateService: RecommendationUpdateService,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    // Pre-loaded metadata cache for fast lookups - using HashMap for O(1) access
    private var metadataById: Map<String, com.jrlabs.baura.data.model.PerfumeMetadata> = emptyMap()
    private var metadataByKey: Map<String, com.jrlabs.baura.data.model.PerfumeMetadata> = emptyMap()
    private var metadataCacheLoaded = false

    // Track pending profiles for perfume lookup after metadata loads
    private var pendingProfiles: List<UnifiedProfile>? = null

    init {
        AppLogger.debug("HomeViewModel", ">>> HomeViewModel CREATED at ${System.currentTimeMillis()}")
        // CACHE-FIRST strategy like iOS: load from local cache IMMEDIATELY
        loadFromCacheFirst()
    }

    /**
     * iOS-like CACHE-FIRST strategy:
     * 1. Load profiles from local cache IMMEDIATELY (instant)
     * 2. Then listen to Firestore for updates in background
     */
    private fun loadFromCacheFirst() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            _uiState.update { it.copy(isLoading = false) }
            loadData()
            return
        }

        // Load from LOCAL cache FIRST on IO thread (instant < 100ms)
        viewModelScope.launch(Dispatchers.IO) {
            val startTime = System.currentTimeMillis()
            AppLogger.debug("HomeViewModel", ">>> CACHE-FIRST: Attempting to load from cache for userId=$userId")
            try {
                val cacheKey = "${CacheManager.KEY_USER_PROFILES}_$userId"
                AppLogger.debug("HomeViewModel", ">>> CACHE-FIRST: Cache key = $cacheKey")
                val cachedProfiles = cacheManager.load<List<UnifiedProfile>>(cacheKey)
                val elapsed = System.currentTimeMillis() - startTime
                AppLogger.debug("HomeViewModel", ">>> CACHE-FIRST: Load completed in ${elapsed}ms, profiles=${cachedProfiles?.size ?: 0}")

                if (!cachedProfiles.isNullOrEmpty()) {
                    AppLogger.debug("HomeViewModel", ">>> CACHE-FIRST: ${cachedProfiles.size} profiles in ${elapsed}ms")
                    withContext(Dispatchers.Main) {
                        _uiState.update { state ->
                            state.copy(
                                profiles = cachedProfiles,
                                currentProfile = state.currentProfile ?: cachedProfiles.firstOrNull(),
                                isLoading = false,
                                hasLoadedProfiles = true  // Mark as loaded
                            )
                        }
                    }
                    pendingProfiles = cachedProfiles

                    // Pre-load metadata and build perfumes cache
                    loadMetadataAndBuildCache(cachedProfiles)
                } else {
                    AppLogger.debug("HomeViewModel", ">>> No cached profiles, waiting for Firestore")
                    // Keep isLoading = true until Firestore responds
                }
            } catch (e: Exception) {
                AppLogger.error("HomeViewModel", "Cache load failed", e)
            }

            // Then start listening to Firestore for updates (in background)
            withContext(Dispatchers.Main) {
                loadData()
            }
        }
    }

    /**
     * Load metadata and build perfumes cache (runs on IO thread)
     */
    private suspend fun loadMetadataAndBuildCache(profiles: List<UnifiedProfile>) {
        try {
            if (!metadataCacheLoaded) {
                val allMetadata = metadataIndexManager.getAllMetadata()
                metadataById = allMetadata.associateBy { it.id }
                metadataByKey = allMetadata.associateBy { it.key }

                // Debug: log all versace perfumes
                val versacePerfumes = allMetadata.filter { it.brand.contains("versace", ignoreCase = true) }
                AppLogger.debug("HomeViewModel", "Versace perfumes found: ${versacePerfumes.size}")
                versacePerfumes.forEach {
                    AppLogger.debug("HomeViewModel", "  Versace: id=${it.id}, key=${it.key}, name=${it.name}")
                }
                metadataCacheLoaded = true
                AppLogger.debug("HomeViewModel", "Pre-loaded ${allMetadata.size} perfumes into memory cache")
            }

            // Use current profiles from uiState if provided list is empty
            // This handles the race condition where metadata loads before profiles arrive
            val profilesToUse = profiles.ifEmpty { _uiState.value.profiles }
            val perfumesCache = loadPerfumesFromCache(profilesToUse)
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(perfumesCache = perfumesCache) }
            }
        } catch (e: Exception) {
            AppLogger.error("HomeViewModel", "Error loading metadata", e)
        }
    }

    private fun loadData() {
        // Load user (non-blocking)
        viewModelScope.launch {
            userService.getCurrentUserFlow().collect { user ->
                _uiState.update { it.copy(userName = user?.firstName) }
            }
        }

        // Listen to profiles from Firestore (updates after cache)
        viewModelScope.launch {
            profileService.getProfilesFlow().collect { profiles ->
                AppLogger.debug("HomeViewModel", ">>> Firestore profiles: ${profiles.size}")
                _uiState.update { state ->
                    state.copy(
                        profiles = profiles,
                        currentProfile = state.currentProfile ?: profiles.firstOrNull(),
                        isLoading = false,
                        hasLoadedProfiles = true  // Mark as loaded
                    )
                }

                pendingProfiles = profiles

                if (metadataCacheLoaded) {
                    updatePerfumesCache(profiles)
                }

                // Check for profiles that need recommendation updates
                checkProfilesForRecommendationUpdates(profiles)
            }
        }

        // Load metadata in background if not already loaded
        viewModelScope.launch(Dispatchers.IO) {
            if (!metadataCacheLoaded) {
                loadMetadataAndBuildCache(pendingProfiles ?: emptyList())
            }
        }

        // Load wishlist (non-blocking)
        viewModelScope.launch {
            wishlistService.getWishlistFlow().collect { items ->
                _uiState.update { it.copy(wishlistItems = items) }
            }
        }

        // Load tried perfumes (non-blocking)
        viewModelScope.launch {
            triedPerfumeService.getTriedPerfumesFlow().collect { items ->
                _uiState.update { it.copy(triedPerfumes = items) }
            }
        }
    }

    /**
     * Update perfumes cache after metadata is loaded - runs on IO thread
     */
    private fun updatePerfumesCache(profiles: List<UnifiedProfile>) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val perfumesCache = loadPerfumesFromCache(profiles)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                _uiState.update { it.copy(perfumesCache = perfumesCache) }
            }
        }
    }

    /**
     * Check profiles for recommendation updates and trigger incremental updates if needed.
     * Uses catalog-based comparison (not fixed time intervals).
     */
    private fun checkProfilesForRecommendationUpdates(profiles: List<UnifiedProfile>) {
        viewModelScope.launch(Dispatchers.IO) {
            val profilesNeedingUpdate = mutableListOf<UnifiedProfile>()

            for (profile in profiles) {
                if (recommendationUpdateService.needsUpdate(profile)) {
                    profilesNeedingUpdate.add(profile)
                }
            }

            if (profilesNeedingUpdate.isNotEmpty()) {
                AppLogger.debug("HomeViewModel", "Profiles needing recommendation update: ${profilesNeedingUpdate.size}")
                for (profile in profilesNeedingUpdate) {
                    val recsDate = profile.recommendationsUpdatedAt?.toDate()
                    val dateInfo = recsDate?.toString() ?: "never"
                    AppLogger.debug("HomeViewModel", "  - ${profile.name} (${profile.id}): last update $dateInfo")
                }

                // Update UI state with profiles needing updates
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(profilesNeedingUpdate = profilesNeedingUpdate.mapNotNull { p -> p.id }) }
                }

                // Trigger incremental updates in background
                for (profile in profilesNeedingUpdate) {
                    checkAndUpdateRecommendationsIfNeeded(profile)
                }
            } else {
                AppLogger.debug("HomeViewModel", "All profiles have up-to-date recommendations")
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(profilesNeedingUpdate = emptyList()) }
                }
            }
        }
    }

    /**
     * Check and update recommendations for a single profile if needed.
     * This is the core incremental update logic.
     */
    private suspend fun checkAndUpdateRecommendationsIfNeeded(profile: UnifiedProfile) {
        try {
            val profileId = profile.id ?: return

            // 1. Check if needs update (already done in caller, but double-check)
            if (!recommendationUpdateService.needsUpdate(profile)) {
                AppLogger.debug("HomeViewModel", "Recommendations up-to-date for profile: ${profile.name}")
                return
            }

            // 2. Get all perfumes from metadata cache
            val allPerfumes = metadataIndexManager.getAllMetadata()
            if (allPerfumes.isEmpty()) {
                AppLogger.warning("HomeViewModel", "No perfumes in cache, skipping update")
                return
            }

            // 3. Update incrementally (only processes changed perfumes)
            val result = recommendationUpdateService.updateRecommendationsIncrementally(
                profile = profile,
                allPerfumes = allPerfumes
            )

            // 4. Save if there were changes or if this is first time
            if (result.hasChanges || profile.recommendationsUpdatedAt == null) {
                val saveResult = recommendationUpdateService.saveUpdatedRecommendations(
                    profileId = profileId,
                    result = result
                )

                if (saveResult.isSuccess) {
                    AppLogger.info("HomeViewModel", "Profile '${profile.name}' updated: " +
                        "+${result.newPerfumesAdded} new, ${result.perfumesUpdated} modified")

                    // Remove from pending list
                    withContext(Dispatchers.Main) {
                        _uiState.update { state ->
                            state.copy(
                                profilesNeedingUpdate = state.profilesNeedingUpdate.filter { it != profileId }
                            )
                        }
                    }
                } else {
                    AppLogger.error("HomeViewModel", "Failed to save updated recommendations", saveResult.exceptionOrNull())
                }
            } else {
                // Sin cambios: solo la fecha, sin reescribir todas las recomendaciones
                recommendationUpdateService.markRecommendationsChecked(profileId, result.updatedAt)
                withContext(Dispatchers.Main) {
                    _uiState.update { state ->
                        state.copy(profilesNeedingUpdate = state.profilesNeedingUpdate.filter { it != profileId })
                    }
                }
            }

        } catch (e: Exception) {
            AppLogger.error("HomeViewModel", "Error updating recommendations for profile ${profile.name}", e)
        }
    }

    /**
     * Fast perfume lookup using pre-cached metadata with O(1) HashMap lookup
     * Returns empty map if metadata not yet loaded (non-blocking)
     */
    private fun loadPerfumesFromCache(profiles: List<UnifiedProfile>): Map<String, Perfume> {
        // Don't block - if metadata not loaded, return empty (will be updated later)
        if (!metadataCacheLoaded || metadataById.isEmpty()) {
            return emptyMap()
        }

        // Collect all unique perfume IDs from recommendations
        val perfumeIds = profiles
            .flatMap { it.recommendedPerfumes ?: emptyList() }
            .map { it.perfumeId }
            .distinct()

        if (perfumeIds.isEmpty()) return emptyMap()

        // O(1) HashMap lookup for each perfume (instead of O(n) find)
        val result = mutableMapOf<String, Perfume>()
        val notFound = mutableListOf<String>()
        for (perfumeId in perfumeIds) {
            // Try by ID first, then by key
            val metadata = metadataById[perfumeId] ?: metadataByKey[perfumeId]
            if (metadata != null) {
                result[perfumeId] = metadata.toPerfume()
            } else {
                notFound.add(perfumeId)
            }
        }

        AppLogger.debug("HomeViewModel", "Fast lookup: found ${result.size}/${perfumeIds.size} perfumes")
        if (notFound.isNotEmpty()) {
            AppLogger.debug("HomeViewModel", "NOT FOUND perfumes: $notFound")
        }
        return result
    }

    fun selectProfile(profile: UnifiedProfile) {
        _uiState.update { it.copy(currentProfile = profile) }
    }

    fun refresh() {
        loadData()
    }

    /**
     * Update dismissed perfume IDs for a profile
     */
    fun updateDismissedPerfumes(profileId: String, dismissedIds: Set<String>) {
        viewModelScope.launch {
            val result = profileService.updateDismissedPerfumes(profileId, dismissedIds.toList())
            if (result.isFailure) {
                AppLogger.error("HomeViewModel", "Failed to update dismissed perfumes", result.exceptionOrNull())
            }
        }
    }

    /**
     * Update view filters for a profile
     */
    fun updateViewFilters(
        profileId: String,
        selectedRegions: List<String>?,
        selectedPopularityRanges: List<String>?,
        selectedEraRanges: List<String>?,
        groupByCollection: Boolean?
    ) {
        viewModelScope.launch {
            val filters = if (selectedRegions.isNullOrEmpty() &&
                selectedPopularityRanges.isNullOrEmpty() &&
                selectedEraRanges.isNullOrEmpty() &&
                groupByCollection != true) {
                null
            } else {
                com.jrlabs.baura.data.model.ViewFilters(
                    selectedRegions = selectedRegions?.takeIf { it.isNotEmpty() },
                    selectedPopularityRanges = selectedPopularityRanges?.takeIf { it.isNotEmpty() },
                    selectedEraRanges = selectedEraRanges?.takeIf { it.isNotEmpty() },
                    groupByCollection = groupByCollection?.takeIf { it }
                )
            }

            val result = profileService.updateViewFilters(profileId, filters)
            if (result.isFailure) {
                AppLogger.error("HomeViewModel", "Failed to update view filters", result.exceptionOrNull())
            }
        }
    }
}

/**
 * Home screen UI state
 */
data class HomeUiState(
    val isLoading: Boolean = true,  // Start with loading = true to avoid flash of empty state
    val hasLoadedProfiles: Boolean = false,  // Track if profiles have been loaded at least once
    val userName: String? = null,
    val profiles: List<UnifiedProfile> = emptyList(),
    val currentProfile: UnifiedProfile? = null,
    val wishlistItems: List<WishlistItem> = emptyList(),
    val triedPerfumes: List<TriedPerfume> = emptyList(),
    val perfumesCache: Map<String, Perfume> = emptyMap(),
    val profilesNeedingUpdate: List<String> = emptyList(),  // Profile IDs that need recommendation updates
    val error: String? = null
)
