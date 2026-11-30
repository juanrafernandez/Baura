package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.jrlabs.baura.config.AppConstants
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.domain.recommendation.RecommendationScoring
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

/**
 * RecommendationUpdateService - Manages incremental recommendation updates
 * Equivalent to RecommendationUpdateService.swift in iOS
 *
 * Compara profile.recommendationsUpdatedAt con el último cambio real del catálogo
 * (MetadataIndexManager.latestCatalogChange), no con la hora del último sync: esa avanza en cada
 * arranque aunque no llegue nada y obligaba a recalcular y reescribir todos los perfiles cada vez.
 * Si no hay perfumes cambiados, solo se guarda la fecha (markRecommendationsChecked), como iOS.
 *
 * This is efficient because:
 * - If no new perfumes in 30 days -> no recalculation needed
 * - If 100 new perfumes today -> processes only those 100, not all 8,000+
 */
@Singleton
class RecommendationUpdateService @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val metadataIndexManager: MetadataIndexManager
) {
    /** Reloj del móvil, sustituible en los tests */
    internal var now: () -> Long = System::currentTimeMillis

    companion object {
        private const val TAG = "RecommendationUpdateService"
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_PROFILES = "profiles"

        /**
         * Hay que recalcular si nunca se calcularon o si el catálogo cambió después.
         * Sin catálogo sincronizado no se puede comparar y no se recalcula.
         */
        fun needsUpdate(recommendationsUpdatedAtMillis: Long?, latestCatalogChangeMillis: Long?): Boolean {
            if (recommendationsUpdatedAtMillis == null) return true
            if (latestCatalogChangeMillis == null) return false
            return latestCatalogChangeMillis > recommendationsUpdatedAtMillis
        }

        /**
         * Fecha hasta la que quedan al día las recomendaciones: el último cambio del catálogo, en hora del
         * servidor (el `updatedAt` más reciente del índice o el cursor del sync, el mayor).
         *
         * No se usa el reloj del móvil: atrasado, la fecha quedaba antes del último cambio y se recalculaba en
         * cada arranque; adelantado, quedaba en el futuro y los cambios del catálogo anteriores a esa hora no se
         * veían hasta que el servidor la alcanzaba. Solo sin ninguna fecha del catálogo se usa [nowMillis].
         * Como nunca queda por debajo del último cambio, el siguiente arranque no recalcula (needsUpdate = false).
         */
        fun checkedAt(nowMillis: Long, allPerfumes: List<PerfumeMetadata>, latestCatalogChangeMillis: Long? = null): Long {
            val newestInIndex = allPerfumes.mapNotNull { it.updatedAt?.toDate()?.time }.maxOrNull()
            return listOfNotNull(newestInIndex, latestCatalogChangeMillis).maxOrNull() ?: nowMillis
        }
    }

    private val currentUserId: String?
        get() = auth.currentUser?.uid

    /** Equivale a RecommendationUpdateService.needsUpdate en iOS */
    suspend fun needsUpdate(profile: UnifiedProfile): Boolean {
        val recsDate = profile.recommendationsUpdatedAt?.toDate()?.time
        val latestChange = metadataIndexManager.latestCatalogChange()
        val result = needsUpdate(recsDate, latestChange)
        if (result) {
            AppLogger.info(TAG, "Perfil '${profile.name}' necesita actualizar recomendaciones (recs=$recsDate, catálogo=$latestChange)")
        }
        return result
    }

    /**
     * Get ONLY perfumes that changed since the specified date.
     * This is the key to efficiency: we don't recalculate everything, just the changes.
     *
     * @param since The date to check changes from
     * @param allPerfumes List of all perfumes from cache
     * @return List of perfumes that were updated/added after the specified date
     */
    fun getChangedPerfumes(
        since: Date,
        allPerfumes: List<PerfumeMetadata>
    ): List<PerfumeMetadata> {
        return allPerfumes.filter { perfume ->
            val updatedAt = perfume.updatedAt?.toDate()
            if (updatedAt == null) {
                false
            } else {
                updatedAt.after(since)
            }
        }.also {
            AppLogger.debug(TAG, "Perfumes changed since $since: ${it.size} of ${allPerfumes.size}")
        }
    }

    /**
     * Update recommendations INCREMENTALLY.
     *
     * Only processes perfumes that changed, preserving:
     * - Existing recommendations that didn't change
     * - Dismissed perfumes (dismissedPerfumeIds)
     * - User's filters
     *
     * @param profile The profile to update
     * @param allPerfumes All perfumes from cache
     * @return UpdateResult with the merged recommendations
     */
    fun updateRecommendationsIncrementally(
        profile: UnifiedProfile,
        allPerfumes: List<PerfumeMetadata>,
        /** Último cambio del catálogo (MetadataIndexManager.latestCatalogChange), en hora del servidor */
        latestCatalogChangeMillis: Long? = null
    ): UpdateResult {
        val startTime = System.currentTimeMillis()

        val dismissed = profile.dismissedPerfumeIds?.toSet() ?: emptySet()
        val currentRecs = profile.recommendedPerfumes?.toMutableList() ?: mutableListOf()

        // Determine since when to look for changes
        val sinceDate = profile.recommendationsUpdatedAt?.toDate() ?: Date(0)

        // Get ONLY modified/new perfumes
        val changedPerfumes = getChangedPerfumes(sinceDate, allPerfumes)

        val checkedAt = Date(checkedAt(now(), allPerfumes, latestCatalogChangeMillis))

        // Sin cambios: solo se actualiza la fecha
        if (changedPerfumes.isEmpty()) {
            AppLogger.debug(TAG, "No changes in catalog for profile '${profile.name}'")
            return UpdateResult(
                recommendations = currentRecs,
                updatedAt = checkedAt,
                perfumesEvaluated = 0,
                newPerfumesAdded = 0,
                perfumesUpdated = 0
            )
        }

        AppLogger.info(TAG, "Updating recommendations for '${profile.name}': ${changedPerfumes.size} perfumes changed")

        var newCount = 0
        var updatedCount = 0
        var removedCount = 0

        // Process ONLY changed perfumes
        for (metadata in changedPerfumes) {
            // Skip if dismissed by user
            if (dismissed.contains(metadata.key) || dismissed.contains(metadata.id)) {
                continue
            }

            // Si ya no pasa el filtro de género, se quita de las recomendaciones, como en iOS
            if (!matchesGenderFilter(metadata, profile.genderFilter)) {
                if (currentRecs.removeAll { it.perfumeId == metadata.key || it.perfumeId == metadata.id }) removedCount++
                continue
            }

            // Convert to Perfume for scoring
            val perfume = metadata.toPerfume()

            // Calculate new score
            val result = RecommendationScoring.calculatePerfumeMatch(perfume, profile)

            // Skip if excluded or score too low
            if (result.isExcluded || result.totalScore < AppConstants.Scoring.MINIMUM_MATCH_THRESHOLD) {
                // Remove from recommendations if it existed
                if (currentRecs.removeAll { it.perfumeId == metadata.key || it.perfumeId == metadata.id }) removedCount++
                continue
            }

            // Find if already exists in recommendations
            val existingIndex = currentRecs.indexOfFirst {
                it.perfumeId == metadata.key || it.perfumeId == metadata.id
            }

            if (existingIndex >= 0) {
                // Existing perfume: update score
                currentRecs[existingIndex] = currentRecs[existingIndex].copy(
                    matchPercentage = result.totalScore
                )
                updatedCount++
            } else {
                // New perfume: add
                currentRecs.add(
                    RecommendedPerfume(
                        perfumeId = metadata.key.ifEmpty { metadata.id },
                        matchPercentage = result.totalScore
                    )
                )
                newCount++
            }
        }

        // Sort by score descending
        currentRecs.sortByDescending { it.matchPercentage }

        val elapsed = System.currentTimeMillis() - startTime
        AppLogger.info(TAG, "Recommendations updated in ${elapsed}ms: +$newCount new, $updatedCount updated, -$removedCount removed")

        return UpdateResult(
            recommendations = currentRecs,
            updatedAt = checkedAt,
            perfumesEvaluated = changedPerfumes.size,
            newPerfumesAdded = newCount,
            perfumesUpdated = updatedCount,
            perfumesRemoved = removedCount
        )
    }

    /**
     * Check if perfume matches the profile's gender filter
     */
    private fun matchesGenderFilter(perfume: PerfumeMetadata, allowedGenders: List<String>?): Boolean {
        if (allowedGenders.isNullOrEmpty()) return true
        return allowedGenders.any { it.equals(perfume.gender, ignoreCase = true) }
    }

    /**
     * Save updated recommendations to Firestore
     *
     * @param profileId The profile ID to update
     * @param result The update result containing new recommendations
     * @return Result indicating success or failure
     */
    suspend fun saveUpdatedRecommendations(
        profileId: String,
        result: UpdateResult
    ): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            val updates = hashMapOf<String, Any>(
                "recommendedPerfumes" to result.recommendations.map { rec ->
                    mapOf(
                        "perfumeId" to rec.perfumeId,
                        "matchPercentage" to rec.matchPercentage,
                        "matchReasons" to rec.matchReasons,
                        "isPrimary" to rec.isPrimary
                    )
                },
                "recommendationsUpdatedAt" to Timestamp(result.updatedAt),
                "updatedDate" to Timestamp.now()
            )

            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update(updates)
                .await()

            AppLogger.info(TAG, "Saved ${result.recommendations.size} recommendations for profile $profileId")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to save recommendations: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Sin cambios para el perfil: guarda solo la fecha, sin reescribir las recomendaciones.
     * Equivale a ProfileService.markRecommendationsChecked en iOS.
     */
    suspend fun markRecommendationsChecked(profileId: String, at: Date): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))
        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update("recommendationsUpdatedAt", Timestamp(at))
                .await()
            AppLogger.debug(TAG, "Recommendations checked for profile $profileId")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to mark recommendations checked: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Result of an incremental update
     */
    data class UpdateResult(
        val recommendations: List<RecommendedPerfume>,
        val updatedAt: Date,
        val perfumesEvaluated: Int,
        val newPerfumesAdded: Int,
        val perfumesUpdated: Int,
        val perfumesRemoved: Int = 0
    ) {
        // Las bajas también cuentan, para que se guarde la lista sin el perfume quitado (como iOS, PR #23)
        val hasChanges: Boolean
            get() = newPerfumesAdded > 0 || perfumesUpdated > 0 || perfumesRemoved > 0
    }
}
