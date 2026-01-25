package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.jrlabs.baura.data.local.CacheManager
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
 * IMPORTANT: Uses catalog-based comparison, NOT fixed time intervals.
 * - Compares profile.recommendationsUpdatedAt with catalog.lastSyncTimestamp
 * - Only processes perfumes that changed since last update
 * - Merges new recommendations with existing ones
 *
 * This is efficient because:
 * - If no new perfumes in 30 days -> no recalculation needed
 * - If 100 new perfumes today -> processes only those 100, not all 8,000+
 */
@Singleton
class RecommendationUpdateService @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val cacheManager: CacheManager
) {
    companion object {
        private const val TAG = "RecommendationUpdateService"
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_PROFILES = "profiles"

        // Minimum score threshold to include in recommendations
        private const val MINIMUM_MATCH_THRESHOLD = 60.0
    }

    private val currentUserId: String?
        get() = auth.currentUser?.uid

    /**
     * Check if a profile's recommendations need updating.
     *
     * IMPORTANT: Compares with the catalog's last sync timestamp,
     * NOT with a fixed time interval like 7 days.
     *
     * @param profile The profile to check
     * @return true if recommendations need updating
     */
    suspend fun needsUpdate(profile: UnifiedProfile): Boolean {
        // If never updated, needs full update
        val recsDate = profile.recommendationsUpdatedAt?.toDate()
        if (recsDate == null) {
            AppLogger.debug(TAG, "Profile '${profile.name}' has no recommendationsUpdatedAt -> needs update")
            return true
        }

        // Get catalog's last sync timestamp
        val lastCatalogSync = cacheManager.getLastSyncTimestamp()
        if (lastCatalogSync == null) {
            AppLogger.debug(TAG, "No catalog sync timestamp -> can't compare")
            return false
        }

        val catalogSyncDate = Date(lastCatalogSync)

        // If catalog was synced AFTER recommendations, there might be changes
        val needsUpdate = catalogSyncDate.after(recsDate)
        AppLogger.debug(TAG, "Profile '${profile.name}': recsDate=$recsDate, catalogSync=$catalogSyncDate, needsUpdate=$needsUpdate")

        return needsUpdate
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
        allPerfumes: List<PerfumeMetadata>
    ): UpdateResult {
        val startTime = System.currentTimeMillis()

        val dismissed = profile.dismissedPerfumeIds?.toSet() ?: emptySet()
        val currentRecs = profile.recommendedPerfumes?.toMutableList() ?: mutableListOf()

        // Determine since when to look for changes
        val sinceDate = profile.recommendationsUpdatedAt?.toDate() ?: Date(0)

        // Get ONLY modified/new perfumes
        val changedPerfumes = getChangedPerfumes(sinceDate, allPerfumes)

        // If no changes, just update timestamp
        if (changedPerfumes.isEmpty()) {
            AppLogger.debug(TAG, "No changes in catalog for profile '${profile.name}'")
            return UpdateResult(
                recommendations = currentRecs,
                updatedAt = Date(),
                perfumesEvaluated = 0,
                newPerfumesAdded = 0,
                perfumesUpdated = 0
            )
        }

        AppLogger.info(TAG, "Updating recommendations for '${profile.name}': ${changedPerfumes.size} perfumes changed")

        var newCount = 0
        var updatedCount = 0

        // Process ONLY changed perfumes
        for (metadata in changedPerfumes) {
            // Skip if dismissed by user
            if (dismissed.contains(metadata.key) || dismissed.contains(metadata.id)) {
                continue
            }

            // Check gender filter
            if (!matchesGenderFilter(metadata, profile.genderFilter)) {
                continue
            }

            // Convert to Perfume for scoring
            val perfume = metadata.toPerfume()

            // Calculate new score
            val result = RecommendationScoring.calculatePerfumeMatch(perfume, profile)

            // Skip if excluded or score too low
            if (result.isExcluded || result.totalScore < MINIMUM_MATCH_THRESHOLD) {
                // Remove from recommendations if it existed
                currentRecs.removeAll { it.perfumeId == metadata.key || it.perfumeId == metadata.id }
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
        AppLogger.info(TAG, "Recommendations updated in ${elapsed}ms: +$newCount new, $updatedCount updated")

        return UpdateResult(
            recommendations = currentRecs,
            updatedAt = Date(),
            perfumesEvaluated = changedPerfumes.size,
            newPerfumesAdded = newCount,
            perfumesUpdated = updatedCount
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
     * Result of an incremental update
     */
    data class UpdateResult(
        val recommendations: List<RecommendedPerfume>,
        val updatedAt: Date,
        val perfumesEvaluated: Int,
        val newPerfumesAdded: Int,
        val perfumesUpdated: Int
    ) {
        val hasChanges: Boolean
            get() = newPerfumesAdded > 0 || perfumesUpdated > 0
    }
}
