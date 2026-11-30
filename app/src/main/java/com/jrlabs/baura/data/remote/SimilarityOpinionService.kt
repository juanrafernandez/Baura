package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.jrlabs.baura.data.model.CommunitySimilarity
import com.jrlabs.baura.data.model.SimilarityOpinion
import com.jrlabs.baura.data.model.VotesDistribution
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SimilarityOpinionService - Manages similarity opinions between perfumes
 * Equivalent to SimilarityOpinionService.swift in iOS
 *
 * Features:
 * - Save user's similarity opinion with transaction
 * - Remove similarity opinion with community update
 * - Fetch community similarities for a perfume
 * - Get user's existing opinions
 */
@Singleton
class SimilarityOpinionService @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val TAG = "SimilarityOpinionService"
        private const val COLLECTION_USERS = "users"
        private const val SUBCOLLECTION_OPINIONS = "similarity_opinions"
        private const val COLLECTION_COMMUNITY = "community_similarities"
    }

    private val currentUserId: String?
        get() = auth.currentUser?.uid

    /**
     * Save or update a similarity opinion.
     * Uses a Firestore transaction to ensure consistency between user opinion and community data.
     *
     * @param perfumeAdded Key of the perfume the user added
     * @param similarTo Key of the perfume it reminds them of
     * @param similarityPercent Similarity percentage (0-100)
     */
    suspend fun saveSimilarityOpinion(
        perfumeAdded: String,
        similarTo: String,
        similarityPercent: Int
    ): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("User not authenticated"))

        val opinionDocId = SimilarityOpinion.generateOpinionId(perfumeAdded, similarTo)
        val communityDocId = CommunitySimilarity.generateCommunityId(perfumeAdded, similarTo)

        val userOpinionRef = firestore
            .collection(COLLECTION_USERS)
            .document(userId)
            .collection(SUBCOLLECTION_OPINIONS)
            .document(opinionDocId)

        val communityRef = firestore
            .collection(COLLECTION_COMMUNITY)
            .document(communityDocId)

        return try {
            firestore.runTransaction { transaction ->
                // ========================================
                // PHASE 1: ALL READS FIRST
                // ========================================
                val existingOpinionDoc = transaction.get(userOpinionRef)
                val communityDoc = transaction.get(communityRef)

                // ========================================
                // PHASE 2: PROCESS DATA
                // ========================================
                val isUpdate = existingOpinionDoc.exists()
                val previousPercent: Int? = if (isUpdate) {
                    existingOpinionDoc.getLong("similarityPercent")?.toInt()
                } else null

                val now = Timestamp.now()
                val clampedPercent = similarityPercent.coerceIn(0, 100)

                // ========================================
                // PHASE 3: ALL WRITES
                // ========================================

                // 3a. Save/update user opinion
                val opinionData = hashMapOf(
                    "perfumeAdded" to perfumeAdded,
                    "similarTo" to similarTo,
                    "similarityPercent" to clampedPercent,
                    "createdAt" to if (isUpdate) existingOpinionDoc.getTimestamp("createdAt") else now,
                    "updatedAt" to now
                )
                transaction.set(userOpinionRef, opinionData)

                // 3b. Update community aggregated data
                if (communityDoc.exists()) {
                    var totalVotes = communityDoc.getLong("totalVotes")?.toInt() ?: 0
                    var avgSimilarity = communityDoc.getDouble("avgSimilarity") ?: 0.0

                    if (isUpdate && previousPercent != null) {
                        // Adjust average: remove old value, add new
                        val sum = avgSimilarity * totalVotes
                        val newSum = sum - previousPercent + clampedPercent
                        avgSimilarity = if (totalVotes > 0) newSum / totalVotes else clampedPercent.toDouble()
                    } else {
                        // New vote: recalculate average
                        val sum = avgSimilarity * totalVotes
                        totalVotes += 1
                        avgSimilarity = (sum + clampedPercent) / totalVotes
                    }

                    // Update votes distribution
                    @Suppress("UNCHECKED_CAST")
                    val distributionMap = communityDoc.get("votesDistribution") as? Map<String, Any?>
                    val distribution = VotesDistribution.fromMap(distributionMap)
                    if (isUpdate && previousPercent != null) {
                        distribution.removeVote(previousPercent)
                    }
                    distribution.addVote(clampedPercent)

                    transaction.update(communityRef, mapOf(
                        "avgSimilarity" to avgSimilarity,
                        "totalVotes" to totalVotes,
                        "lastUpdated" to now,
                        "votesDistribution" to distribution.toMap()
                    ))
                } else {
                    // Create new community document
                    val sorted = listOf(perfumeAdded, similarTo).sorted()
                    val distribution = VotesDistribution()
                    distribution.addVote(clampedPercent)

                    transaction.set(communityRef, hashMapOf(
                        "perfumeA" to sorted[0],
                        "perfumeB" to sorted[1],
                        "avgSimilarity" to clampedPercent.toDouble(),
                        "totalVotes" to 1,
                        "lastUpdated" to now,
                        "votesDistribution" to distribution.toMap()
                    ))
                }
            }.await()

            AppLogger.info(TAG, "Saved similarity opinion: $perfumeAdded -> $similarTo ($similarityPercent%)")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to save similarity opinion", e)
            Result.failure(e)
        }
    }

    /**
     * Remove a similarity opinion.
     * Updates community data and removes the user's opinion.
     *
     * @param perfumeA First perfume key
     * @param perfumeB Second perfume key
     */
    suspend fun removeSimilarityOpinion(perfumeA: String, perfumeB: String): Result<Unit> =
        removeSimilarityOpinionById(SimilarityOpinion.generateOpinionId(perfumeA, perfumeB))

    /**
     * Remove a similarity opinion by its document id, retracting the vote from the community
     * aggregate (removeSimilarityOpinion(userId:opinionId:) in iOS). Used when deleting the account.
     */
    suspend fun removeSimilarityOpinionById(opinionId: String): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("User not authenticated"))

        val opinionRef = firestore
            .collection(COLLECTION_USERS)
            .document(userId)
            .collection(SUBCOLLECTION_OPINIONS)
            .document(opinionId)

        // Get opinion data before deleting
        val opinionDoc = try {
            opinionRef.get().await()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        if (!opinionDoc.exists()) {
            return Result.success(Unit) // Nothing to delete
        }

        val perfumeA = opinionDoc.getString("perfumeAdded")
        val perfumeB = opinionDoc.getString("similarTo")
        val similarityPercent = opinionDoc.getLong("similarityPercent")?.toInt()
        if (perfumeA == null || perfumeB == null || similarityPercent == null) {
            return Result.failure(Exception("Invalid opinion data"))
        }

        val communityId = CommunitySimilarity.generateCommunityId(perfumeA, perfumeB)
        val communityRef = firestore.collection(COLLECTION_COMMUNITY).document(communityId)

        return try {
            firestore.runTransaction { transaction ->
                // Read first
                val communityDoc = transaction.get(communityRef)

                // Update community data
                if (communityDoc.exists()) {
                    var totalVotes = communityDoc.getLong("totalVotes")?.toInt() ?: 0
                    var avgSimilarity = communityDoc.getDouble("avgSimilarity") ?: 0.0

                    if (totalVotes > 1) {
                        // Recalculate average
                        val sum = avgSimilarity * totalVotes
                        totalVotes -= 1
                        avgSimilarity = (sum - similarityPercent) / totalVotes

                        @Suppress("UNCHECKED_CAST")
                        val distributionMap = communityDoc.get("votesDistribution") as? Map<String, Any?>
                        val distribution = VotesDistribution.fromMap(distributionMap)
                        distribution.removeVote(similarityPercent)

                        transaction.update(communityRef, mapOf(
                            "avgSimilarity" to avgSimilarity,
                            "totalVotes" to totalVotes,
                            "lastUpdated" to Timestamp.now(),
                            "votesDistribution" to distribution.toMap()
                        ))
                    } else {
                        // Last vote, delete community document
                        transaction.delete(communityRef)
                    }
                }

                // Delete user's opinion
                transaction.delete(opinionRef)
            }.await()

            AppLogger.info(TAG, "Removed similarity opinion: $opinionId")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to remove similarity opinion", e)
            Result.failure(e)
        }
    }

    /**
     * Fetch community similarities for a perfume.
     *
     * @param perfumeKey Key of the perfume to find similarities for
     * @param limit Maximum number of results
     * @return List of community similarities ordered by total votes
     */
    suspend fun fetchCommunitySimilarities(
        perfumeKey: String,
        limit: Int = 20
    ): List<CommunitySimilarity> {
        return try {
            // Firestore doesn't support OR queries, so we need two queries
            val queryA = firestore.collection(COLLECTION_COMMUNITY)
                .whereEqualTo("perfumeA", perfumeKey)
                .orderBy("totalVotes", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get()
                .await()

            val queryB = firestore.collection(COLLECTION_COMMUNITY)
                .whereEqualTo("perfumeB", perfumeKey)
                .orderBy("totalVotes", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get()
                .await()

            val results = mutableListOf<CommunitySimilarity>()
            val seenIds = mutableSetOf<String>()

            // Combine results avoiding duplicates
            for (doc in queryA.documents + queryB.documents) {
                val docId = doc.id
                if (docId in seenIds) continue

                val similarity = doc.toObject(CommunitySimilarity::class.java)
                if (similarity != null) {
                    results.add(similarity.copy(id = docId))
                    seenIds.add(docId)
                }
            }

            // Sort by votes and limit
            val sorted = results
                .sortedByDescending { it.totalVotes }
                .take(limit)

            AppLogger.info(TAG, "Fetched ${sorted.size} community similarities for $perfumeKey")
            sorted
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to fetch community similarities", e)
            emptyList()
        }
    }

    /**
     * Get user's existing similarity opinion for a perfume pair.
     *
     * @param perfumeA First perfume key
     * @param perfumeB Second perfume key
     * @return The existing opinion or null if none exists
     */
    suspend fun getUserOpinion(perfumeA: String, perfumeB: String): SimilarityOpinion? {
        val userId = currentUserId ?: return null

        val opinionId = SimilarityOpinion.generateOpinionId(perfumeA, perfumeB)

        return try {
            val doc = firestore
                .collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_OPINIONS)
                .document(opinionId)
                .get()
                .await()

            if (doc.exists()) {
                doc.toObject(SimilarityOpinion::class.java)?.copy(id = doc.id)
            } else {
                null
            }
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to get user opinion", e)
            null
        }
    }

    /**
     * Get all similarity opinions from the current user.
     *
     * @return List of user's similarity opinions
     */
    suspend fun getUserOpinions(): List<SimilarityOpinion> {
        val userId = currentUserId ?: return emptyList()

        return try {
            val snapshot = firestore
                .collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_OPINIONS)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                doc.toObject(SimilarityOpinion::class.java)?.copy(id = doc.id)
            }
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to get user opinions", e)
            emptyList()
        }
    }

    /** Votos del usuario en los que interviene este perfume, en cualquiera de los dos lados (como iOS) */
    suspend fun fetchOpinionsForPerfume(perfumeKey: String): List<SimilarityOpinion> =
        getUserOpinions().filter { it.perfumeAdded == perfumeKey || it.similarTo == perfumeKey }

    /**
     * Check if user has any opinions for a specific perfume.
     *
     * @param perfumeKey The perfume to check
     * @return True if user has at least one opinion involving this perfume
     */
    suspend fun hasOpinionForPerfume(perfumeKey: String): Boolean {
        val userId = currentUserId ?: return false

        return try {
            // Check opinions where this perfume was the one added
            val asAdded = firestore
                .collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_OPINIONS)
                .whereEqualTo("perfumeAdded", perfumeKey)
                .limit(1)
                .get()
                .await()

            if (!asAdded.isEmpty) return true

            // Check opinions where this perfume was the similar one
            val asSimilar = firestore
                .collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_OPINIONS)
                .whereEqualTo("similarTo", perfumeKey)
                .limit(1)
                .get()
                .await()

            !asSimilar.isEmpty
        } catch (e: Exception) {
            AppLogger.error(TAG, "Failed to check opinion for perfume", e)
            false
        }
    }
}

/**
 * Extension function to copy CommunitySimilarity with a new ID
 */
private fun CommunitySimilarity.copy(id: String): CommunitySimilarity {
    return CommunitySimilarity(
        id = id,
        perfumeA = this.perfumeA,
        perfumeB = this.perfumeB,
        avgSimilarity = this.avgSimilarity,
        totalVotes = this.totalVotes,
        lastUpdated = this.lastUpdated,
        votesDistribution = this.votesDistribution
    )
}

/**
 * Extension function to copy SimilarityOpinion with a new ID
 */
private fun SimilarityOpinion.copy(id: String): SimilarityOpinion {
    return SimilarityOpinion(
        id = id,
        perfumeAdded = this.perfumeAdded,
        similarTo = this.similarTo,
        similarityPercent = this.similarityPercent,
        createdAt = this.createdAt,
        updatedAt = this.updatedAt
    )
}
