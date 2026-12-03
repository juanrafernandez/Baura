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
import com.jrlabs.baura.R
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.remote.NotesService
import com.jrlabs.baura.domain.home.DailyPerfumePick
import com.jrlabs.baura.domain.home.DailyPerfumeStore
import com.jrlabs.baura.domain.home.HomeContent
import com.jrlabs.baura.domain.home.HomeContentBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private val auth: FirebaseAuth,
    private val dailyStore: DailyPerfumeStore,
    private val notesService: NotesService,
    private val recentPerfumesStore: com.jrlabs.baura.domain.search.RecentPerfumesStore,
    private val searchIndex: com.jrlabs.baura.domain.search.PerfumeSearchIndex
) : ViewModel() {

    /** El consejo del botón de búsqueda, solo la primera vez */
    private val _showSearchTip = MutableStateFlow(!recentPerfumesStore.hasSeenSearchTip)
    val showSearchTip: StateFlow<Boolean> = _showSearchTip.asStateFlow()

    fun onSearchTipSeen() {
        recentPerfumesStore.hasSeenSearchTip = true
        _showSearchTip.value = false
    }

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    // Pre-loaded metadata cache for fast lookups - using HashMap for O(1) access
    private var metadataById: Map<String, com.jrlabs.baura.data.model.PerfumeMetadata> = emptyMap()
    private var metadataByKey: Map<String, com.jrlabs.baura.data.model.PerfumeMetadata> = emptyMap()
    private var metadataCacheLoaded = false

    // Track pending profiles for perfume lookup after metadata loads
    private var pendingProfiles: List<UnifiedProfile>? = null

    // Catálogo completo para la novedad del día y nombres de notas para la tarjeta ancha
    private var catalog: List<PerfumeMetadata> = emptyList()
    private var noteNames: Map<String, String> = emptyMap()
    private var contentJob: Job? = null
    private var undoAction: (suspend () -> Unit)? = null
    private var undoCounter = 0L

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
                // Sin catálogo (falló la descarga) no se da por cargado: Inicio avisa y deja reintentar,
                // en vez de quedarse en blanco para siempre
                if (allMetadata.isEmpty()) {
                    AppLogger.warning("HomeViewModel", "Catalog unavailable, Home will offer a retry")
                    withContext(Dispatchers.Main) { _uiState.update { it.copy(catalogFailed = true) } }
                    return
                }
                metadataById = allMetadata.associateBy { it.id }
                metadataByKey = allMetadata.associateBy { it.key }
                catalog = allMetadata
                metadataCacheLoaded = true
                // La búsqueda rápida se abre al instante: el buscador se prepara ya, en segundo plano
                viewModelScope.launch { searchIndex.matcher() }
                AppLogger.debug("HomeViewModel", "Pre-loaded ${allMetadata.size} perfumes into memory cache")
            }

            // Use current profiles from uiState if provided list is empty
            // This handles the race condition where metadata loads before profiles arrive
            val profilesToUse = profiles.ifEmpty { _uiState.value.profiles }
            val perfumesCache = loadPerfumesFromCache(profilesToUse)
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(perfumesCache = perfumesCache, isCatalogReady = metadataById.isNotEmpty(), catalogFailed = false)
                }
            }
            refreshContent()
        } catch (e: Exception) {
            AppLogger.error("HomeViewModel", "Error loading metadata", e)
        }
    }

    private fun loadData() {
        // Load user (non-blocking)
        viewModelScope.launch {
            // Mientras llega el documento del usuario, el nombre que ya tiene Firebase Auth en el móvil (con
            // Google lo tiene siempre). Un documento sin nombre no borra el que ya se muestra
            authFirstName()?.let { name -> _uiState.update { it.copy(userName = it.userName ?: name) } }
            userService.getCurrentUserFlow().collect { user ->
                val name = user?.firstName?.takeIf { it.isNotBlank() }
                if (name != null) _uiState.update { it.copy(userName = name) }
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
                refreshContent()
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
                refreshContent()
            }
        }

        // Load tried perfumes (non-blocking)
        viewModelScope.launch {
            triedPerfumeService.getTriedPerfumesFlow().collect { items ->
                _uiState.update { it.copy(triedPerfumes = items) }
                refreshContent()
            }
        }

        // Nombres de las notas (solo para la tarjeta ancha de la segunda fila)
        viewModelScope.launch(Dispatchers.IO) {
            noteNames = try {
                notesService.getAllNotes().associate { it.key to it.name }
            } catch (e: Exception) {
                AppLogger.error("HomeViewModel", "Could not load notes", e)
                emptyMap()
            }
            refreshContent()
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
                allPerfumes = allPerfumes,
                latestCatalogChangeMillis = metadataIndexManager.latestCatalogChange()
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

    /** Vuelve a intentar cargar el catálogo tras un fallo (botón "Reintentar" de Inicio) */
    fun retryCatalog() {
        _uiState.update { it.copy(catalogFailed = false) }
        viewModelScope.launch(Dispatchers.IO) {
            if (!metadataCacheLoaded) loadMetadataAndBuildCache(pendingProfiles ?: emptyList())
        }
    }

    // MARK: - Perfume del día (P1.1, como HomeTabView.swift)

    private val userId: String? get() = auth.currentUser?.uid

    private fun personalProfiles(state: HomeUiState = _uiState.value) =
        state.profiles.filter { it.profileType.equals("personal", ignoreCase = true) }

    private fun authFirstName(): String? =
        auth.currentUser?.displayName?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }

    private fun lookup(idOrKey: String): PerfumeMetadata? = metadataById[idOrKey] ?: metadataByKey[idOrKey]

    /** Recalcula el contenido de Inicio con el último estado (la última petición cancela las anteriores) */
    private fun refreshContent() {
        contentJob?.cancel()
        contentJob = viewModelScope.launch(Dispatchers.Default) {
            if (!metadataCacheLoaded) return@launch
            val state = _uiState.value
            val uid = userId
            val content = HomeContentBuilder.build(
                personalProfiles = personalProfiles(state),
                tried = state.triedPerfumes,
                wishlist = state.wishlistItems,
                catalog = catalog,
                lookup = ::lookup,
                pinned = uid?.let { dailyStore.pinnedPick(it) }
            )
            // Se fija el que se muestra para el resto del día
            val pick = content.dailyPick
            if (uid != null && pick != null && pick.profile.id != null) {
                dailyStore.pin(DailyPerfumeStore.PinnedPick(pick.profile.id!!, pick.recommendation.perfumeId), uid)
            }
            val showcase = SHOWCASE_KEYS.mapNotNull { lookup(it) }
            val reactions = uid?.let { dailyStore.reactions(it) } ?: 0
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(content = content, isContentReady = true, showcase = showcase, reactionsToday = reactions)
                }
            }
        }
    }

    /** Hasta 3 notas, primero corazón y fondo (las que definen el perfume); solo las que tienen nombre */
    fun mainNotes(perfume: PerfumeMetadata): String? {
        val keys = (perfume.heartNotes.orEmpty() + perfume.baseNotes.orEmpty() + perfume.topNotes.orEmpty()).distinct()
        val names = keys.mapNotNull { noteNames[it]?.takeIf { name -> name.isNotBlank() } }.take(3)
        return names.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    /** "Me interesa": a la lista de deseos, con deshacer */
    fun onInterested() {
        val perfume = _uiState.value.content.dailyPerfume ?: return
        AppLogger.info("HomeViewModel", "Daily perfume: interested '${perfume.key}'")
        viewModelScope.launch {
            wishlistService.addToWishlist(perfume.id).onSuccess {
                offerUndo(R.string.home_added_to_wishlist) { wishlistService.removeFromWishlist(perfume.id) }
            }
        }
    }

    /** "Ya lo conozco": a probados (por key, como iOS), fuera de la lista de deseos y se propone opinar */
    fun onKnown() {
        val perfume = _uiState.value.content.dailyPerfume ?: return
        if (perfume.key.isEmpty()) return
        AppLogger.info("HomeViewModel", "Daily perfume: known '${perfume.key}'")
        viewModelScope.launch {
            val added = triedPerfumeService.addTriedPerfume(TriedPerfume(id = perfume.key, perfumeId = perfume.key))
            if (added.isFailure) {
                AppLogger.error("HomeViewModel", "Could not mark as tried", added.exceptionOrNull())
                return@launch
            }
            // La lista de deseos guarda por id y probados por key: se quita cualquier entrada que coincida
            val wishlistIds = _uiState.value.wishlistItems.map { it.perfumeId }.toSet()
            setOf(perfume.id, perfume.key).filter { it in wishlistIds }.forEach { wishlistService.removeFromWishlist(it) }
            countReaction(+1)
            _uiState.update { it.copy(perfumeForOpinion = perfume) }
        }
    }

    fun onOpinionAccepted() {
        val perfume = _uiState.value.perfumeForOpinion ?: return
        _uiState.update { it.copy(perfumeForOpinion = null, evaluationToOpen = perfume.key) }
    }

    fun onEvaluationOpened() = _uiState.update { it.copy(evaluationToOpen = null) }

    /** "Ahora no": se puede deshacer el marcado como probado */
    fun onOpinionDeclined() {
        val perfume = _uiState.value.perfumeForOpinion ?: return
        _uiState.update { it.copy(perfumeForOpinion = null) }
        offerUndo(R.string.home_marked_tried) {
            triedPerfumeService.removeTriedPerfume(perfume.key)
            countReaction(-1)
        }
    }

    /** "No es para mí": la primera vez se avisa de que el perfil no lo volverá a recomendar */
    fun onNotForMe() {
        val pick = _uiState.value.content.dailyPick ?: return
        if (dailyStore.hasConfirmedDismiss) dismiss(pick) else _uiState.update { it.copy(dismissToConfirm = pick) }
    }

    fun onDismissConfirmed() {
        val pick = _uiState.value.dismissToConfirm ?: return
        dailyStore.hasConfirmedDismiss = true
        _uiState.update { it.copy(dismissToConfirm = null) }
        dismiss(pick)
    }

    fun onDismissCancelled() = _uiState.update { it.copy(dismissToConfirm = null) }

    private fun dismiss(pick: DailyPerfumePick) {
        val profileId = pick.profile.id ?: return
        val perfumeId = pick.recommendation.perfumeId
        AppLogger.info("HomeViewModel", "Daily perfume: not for me '$perfumeId'")
        viewModelScope.launch {
            val current = currentDismissed(profileId)
            profileService.updateDismissedPerfumes(profileId, (current + perfumeId).distinct()).onSuccess {
                countReaction(+1)
                offerUndo(R.string.home_dismissed) {
                    profileService.updateDismissedPerfumes(profileId, currentDismissed(profileId) - perfumeId)
                    countReaction(-1)
                }
            }
        }
    }

    private fun currentDismissed(profileId: String): List<String> =
        _uiState.value.profiles.firstOrNull { it.id == profileId }?.dismissedPerfumeIds.orEmpty()

    fun onUndo(id: Long) {
        if (_uiState.value.pendingUndo?.id != id) return
        val action = undoAction
        undoAction = null
        _uiState.update { it.copy(pendingUndo = null) }
        action?.let { viewModelScope.launch { it() } }
    }

    /** El aviso de deshacer dura 5 s, como en iOS */
    private fun offerUndo(messageRes: Int, action: suspend () -> Unit) {
        val id = ++undoCounter
        undoAction = action
        _uiState.update { it.copy(pendingUndo = HomeUndo(id, messageRes)) }
        viewModelScope.launch {
            delay(UNDO_DURATION_MS)
            if (_uiState.value.pendingUndo?.id == id) {
                undoAction = null
                _uiState.update { it.copy(pendingUndo = null) }
            }
        }
    }

    private fun countReaction(delta: Int) {
        val uid = userId ?: return
        val count = if (delta > 0) dailyStore.addReaction(uid) else dailyStore.removeReaction(uid)
        _uiState.update { it.copy(reactionsToday = count) }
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
/** Reacción al perfume del día que se puede deshacer durante unos segundos */
data class HomeUndo(val id: Long, val messageRes: Int)

private const val UNDO_DURATION_MS = 5_000L

/**
 * Perfumes conocidos de estilos distintos para la portada sin perfil: centro, izquierda, derecha
 * (los mismos que DailyPerfumeEmptyCard.showcaseKeys en iOS, con las fotos revisadas a mano)
 */
private val SHOWCASE_KEYS = listOf("tom_ford_black_orchid", "yves_saint_laurent_libre", "creed_aventus")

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
    val error: String? = null,
    // Perfume del día y segunda fila
    val content: HomeContent = HomeContent(),
    val isCatalogReady: Boolean = false,
    // El contenido ya se ha calculado al menos una vez con el catálogo: antes, "no hay recomendaciones" mentiría
    val isContentReady: Boolean = false,
    // No se pudo descargar el catálogo: Inicio muestra un aviso con "Reintentar"
    val catalogFailed: Boolean = false,
    val showcase: List<PerfumeMetadata> = emptyList(),
    val reactionsToday: Int = 0,
    val pendingUndo: HomeUndo? = null,
    val dismissToConfirm: DailyPerfumePick? = null,
    val perfumeForOpinion: PerfumeMetadata? = null,
    val evaluationToOpen: String? = null
)
