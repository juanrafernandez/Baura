package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ProfileService - Manages user profiles (personal and gift)
 * Equivalent to ProfileService.swift
 *
 * Uses local cache for instant loading on app start
 */
@Singleton
class ProfileService @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val cacheManager: CacheManager
) {
    private val currentUserId: String?
        get() = auth.currentUser?.uid

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Get all profiles for current user as Flow
     * Loads from local cache first (instant), then updates from Firestore
     * Waits for auth state if user is not yet authenticated
     */
    fun getProfilesFlow(): Flow<List<UnifiedProfile>> = callbackFlow {
        var firestoreListener: ListenerRegistration? = null
        var authListener: FirebaseAuth.AuthStateListener? = null

        fun startListeningToProfiles(userId: String) {
            // 1. First, load from local cache on IO thread (fast)
            serviceScope.launch {
                try {
                    val startTime = System.currentTimeMillis()
                    val cachedProfiles = cacheManager.load<List<UnifiedProfile>>(
                        "${CacheManager.KEY_USER_PROFILES}_$userId"
                    )
                    val elapsed = System.currentTimeMillis() - startTime
                    if (!cachedProfiles.isNullOrEmpty()) {
                        AppLogger.Profile.info("Profiles from LOCAL cache: ${cachedProfiles.size} (${elapsed}ms)")
                        trySend(cachedProfiles)
                    }
                } catch (e: Exception) {
                    AppLogger.Profile.error("Error loading from local cache", e)
                }
            }

            // 2. Then listen to Firestore for updates
            firestoreListener = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        AppLogger.Profile.error("Error listening to profiles", error)
                        return@addSnapshotListener
                    }
                    val profiles = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObject(UnifiedProfile::class.java)?.copy(id = doc.id)
                    }?.sortedByDescending { it.updatedDate?.seconds ?: 0L } ?: emptyList()

                    val fromCache = snapshot?.metadata?.isFromCache == true
                    val source = if (fromCache) "Firestore cache" else "server"
                    AppLogger.Profile.info("Profiles from $source: ${profiles.size}")
                    // Vacío desde la caché de Firestore (instalación nueva o sin red) no es "no tiene perfiles":
                    // Inicio mostraría la invitación a hacer el test a quien ya tiene perfiles. Se espera al servidor
                    if (fromCache && profiles.isEmpty()) return@addSnapshotListener
                    trySend(profiles)

                    // 3. Save to local cache when we get data from server
                    if (snapshot?.metadata?.isFromCache == false && profiles.isNotEmpty()) {
                        serviceScope.launch {
                            try {
                                cacheManager.save(profiles, "${CacheManager.KEY_USER_PROFILES}_$userId")
                                AppLogger.Profile.info("Saved ${profiles.size} profiles to local cache")
                            } catch (e: Exception) {
                                AppLogger.Profile.error("Error saving to local cache", e)
                            }
                        }
                    }
                }
        }

        val userId = currentUserId
        AppLogger.Profile.info(">>> getProfilesFlow called, userId=$userId")

        if (userId != null) {
            // User is already authenticated, start listening immediately
            startListeningToProfiles(userId)
        } else {
            // User not yet authenticated, wait for auth state change
            AppLogger.Profile.info(">>> userId is NULL, waiting for auth state...")
            trySend(emptyList()) // Send empty list initially

            authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                val newUserId = firebaseAuth.currentUser?.uid
                AppLogger.Profile.info(">>> Auth state changed, newUserId=$newUserId")
                if (newUserId != null) {
                    // User signed in, start listening to profiles
                    startListeningToProfiles(newUserId)
                    // Remove auth listener after we have a user
                    authListener?.let { auth.removeAuthStateListener(it) }
                    authListener = null
                } else {
                    // User signed out, send empty list
                    firestoreListener?.remove()
                    firestoreListener = null
                    trySend(emptyList())
                }
            }
            auth.addAuthStateListener(authListener!!)
        }

        awaitClose {
            firestoreListener?.remove()
            authListener?.let { auth.removeAuthStateListener(it) }
        }
    }

    /**
     * Get all profiles for current user
     */
    suspend fun getProfiles(): List<UnifiedProfile> {
        val userId = currentUserId ?: return emptyList()

        return try {
            val snapshot = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                doc.toObject(UnifiedProfile::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.updatedDate?.seconds ?: 0L }
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to get profiles", e)
            emptyList()
        }
    }

    /**
     * Get profile by ID
     */
    suspend fun getProfileById(profileId: String): UnifiedProfile? {
        val userId = currentUserId ?: return null

        return try {
            val snapshot = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .get()
                .await()

            snapshot.toObject(UnifiedProfile::class.java)?.copy(id = snapshot.id)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to get profile: $profileId", e)
            null
        }
    }

    /**
     * Create new profile
     */
    suspend fun createProfile(profile: UnifiedProfile): Result<String> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            val profileWithTimestamps = profile.copy(
                createdDate = Timestamp.now(),
                updatedDate = Timestamp.now()
            )

            val docRef = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .add(profileWithTimestamps)
                .await()

            AppLogger.Profile.created(docRef.id)
            Result.success(docRef.id)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to create profile", e)
            Result.failure(e)
        }
    }

    /**
     * Update existing profile
     */
    suspend fun updateProfile(profile: UnifiedProfile): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))
        val profileId = profile.id ?: return Result.failure(Exception("Profile ID is required"))

        return try {
            val profileWithTimestamp = profile.copy(updatedDate = Timestamp.now())

            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .set(profileWithTimestamp)
                .await()

            AppLogger.Profile.updated(profileId)
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to update profile: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Delete profile
     */
    suspend fun deleteProfile(profileId: String): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .delete()
                .await()

            AppLogger.Profile.deleted(profileId)
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to delete profile: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Get personal profiles only
     */
    suspend fun getPersonalProfiles(): List<UnifiedProfile> {
        return getProfiles().filter { it.profileType == "personal" }
    }

    /**
     * Get gift profiles only
     */
    suspend fun getGiftProfiles(): List<UnifiedProfile> {
        return getProfiles().filter { it.profileType == "gift" }
    }

    /**
     * Update profile order
     */
    suspend fun updateProfileOrder(profileId: String, order: Int): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update("orderIndex", order)
                .await()

            AppLogger.Profile.info("Updated order for profile $profileId to $order")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to update profile order: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Update dismissed perfume IDs for a profile
     * Equivalent to updateDismissedPerfumes in iOS ProfileService
     */
    suspend fun updateDismissedPerfumes(profileId: String, dismissedIds: List<String>): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            val updates = hashMapOf<String, Any>(
                "dismissedPerfumeIds" to dismissedIds,
                "updatedDate" to Timestamp.now()
            )

            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update(updates)
                .await()

            AppLogger.Profile.info("Updated dismissed perfumes for profile $profileId: ${dismissedIds.size} items")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to update dismissed perfumes: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Update view filters for a profile
     * Equivalent to updateViewFilters in iOS ProfileService
     */
    suspend fun updateViewFilters(profileId: String, filters: com.jrlabs.baura.data.model.ViewFilters?): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            val updates = hashMapOf<String, Any>("updatedDate" to Timestamp.now())

            if (filters != null && filters.hasActiveFilters) {
                val filtersMap = hashMapOf<String, Any?>()
                filters.selectedRegions?.let { filtersMap["selectedRegions"] = it }
                filters.selectedPopularityRanges?.let { filtersMap["selectedPopularityRanges"] = it }
                filters.selectedEraRanges?.let { filtersMap["selectedEraRanges"] = it }
                filters.groupByCollection?.let { filtersMap["groupByCollection"] = it }
                updates["viewFilters"] = filtersMap
            } else {
                // Remove viewFilters field if no active filters
                updates["viewFilters"] = com.google.firebase.firestore.FieldValue.delete()
            }

            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update(updates)
                .await()

            AppLogger.Profile.info("Updated view filters for profile $profileId")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to update view filters: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Clear dismissed perfumes for a profile
     */
    suspend fun clearDismissedPerfumes(profileId: String): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update(
                    mapOf(
                        "dismissedPerfumeIds" to com.google.firebase.firestore.FieldValue.delete(),
                        "updatedDate" to Timestamp.now()
                    )
                )
                .await()

            AppLogger.Profile.info("Cleared dismissed perfumes for profile $profileId")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to clear dismissed perfumes: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Clear view filters for a profile
     */
    suspend fun clearViewFilters(profileId: String): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update(
                    mapOf(
                        "viewFilters" to com.google.firebase.firestore.FieldValue.delete(),
                        "updatedDate" to Timestamp.now()
                    )
                )
                .await()

            AppLogger.Profile.info("Cleared view filters for profile $profileId")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to clear view filters: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Update recommendations for a profile with timestamp
     * Used for incremental recommendation updates
     * Equivalent to updateRecommendations in iOS ProfileService
     *
     * @param profileId The profile ID to update
     * @param recommendations The new recommendations
     * @return Result indicating success or failure
     */
    suspend fun updateRecommendations(
        profileId: String,
        recommendations: List<com.jrlabs.baura.data.model.RecommendedPerfume>
    ): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            val updates = hashMapOf<String, Any>(
                "recommendedPerfumes" to recommendations,
                "recommendationsUpdatedAt" to Timestamp.now(),
                "updatedDate" to Timestamp.now()
            )

            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update(updates)
                .await()

            AppLogger.Profile.info("Updated ${recommendations.size} recommendations for profile $profileId")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to update recommendations: $profileId", e)
            Result.failure(e)
        }
    }

    /**
     * Mark recommendations as updated (set timestamp only)
     * Use this when recommendations were already updated elsewhere
     *
     * @param profileId The profile ID to update
     * @return Result indicating success or failure
     */
    suspend fun markRecommendationsUpdated(profileId: String): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            val updates = hashMapOf<String, Any>(
                "recommendationsUpdatedAt" to Timestamp.now(),
                "updatedDate" to Timestamp.now()
            )

            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_PROFILES)
                .document(profileId)
                .update(updates)
                .await()

            AppLogger.Profile.info("Marked recommendations as updated for profile $profileId")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Profile.error("Failed to mark recommendations updated: $profileId", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_PROFILES = "profiles"
    }
}
