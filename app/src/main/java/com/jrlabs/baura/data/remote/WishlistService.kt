package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.jrlabs.baura.data.model.WishlistItem
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WishlistService - Manages user's wishlist
 * Equivalent to WishlistService.swift
 */
@Singleton
class WishlistService @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val currentUserId: String?
        get() = auth.currentUser?.uid

    /**
     * Get wishlist items as Flow
     * Uses MetadataChanges.INCLUDE to get cached data first
     */
    fun getWishlistFlow(): Flow<List<WishlistItem>> = callbackFlow {
        val userId = currentUserId
        if (userId == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = firestore.collection(COLLECTION_USERS)
            .document(userId)
            .collection(COLLECTION_WISHLIST)
            .orderBy("addedAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    AppLogger.error("WishlistService", "Error listening to wishlist", error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(WishlistItem::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                trySend(items)
            }

        awaitClose { listener.remove() }
    }

    /**
     * Get all wishlist items
     */
    suspend fun getWishlist(): List<WishlistItem> {
        val userId = currentUserId ?: return emptyList()

        return try {
            val snapshot = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_WISHLIST)
                .orderBy("addedAt", Query.Direction.DESCENDING)
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                doc.toObject(WishlistItem::class.java)?.copy(id = doc.id)
            }
        } catch (e: Exception) {
            AppLogger.error("WishlistService", "Failed to get wishlist", e)
            emptyList()
        }
    }

    /**
     * Check if perfume is in wishlist
     * Document ID is the perfumeId itself
     */
    suspend fun isInWishlist(perfumeId: String): Boolean {
        val userId = currentUserId ?: return false

        return try {
            val doc = firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_WISHLIST)
                .document(perfumeId)
                .get()
                .await()
            doc.exists()
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Add perfume to wishlist
     * Document ID is the perfumeId itself
     */
    suspend fun addToWishlist(
        perfumeId: String,
        notes: String? = null,
        priority: Int = 0
    ): Result<String> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            val now = Timestamp.now()
            // Only save required fields (matching iOS structure)
            val data = mapOf(
                "perfumeId" to perfumeId,
                "notes" to (notes ?: ""),
                "priority" to priority,
                "addedAt" to now,
                "updatedAt" to now
            )

            // Use perfumeId as document ID
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_WISHLIST)
                .document(perfumeId)
                .set(data)
                .await()

            Result.success(perfumeId)
        } catch (e: Exception) {
            AppLogger.error("WishlistService", "Failed to add to wishlist", e)
            Result.failure(e)
        }
    }

    /**
     * Remove perfume from wishlist
     * Document ID is the perfumeId itself
     */
    suspend fun removeFromWishlist(perfumeId: String): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_WISHLIST)
                .document(perfumeId)
                .delete()
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error("WishlistService", "Failed to remove from wishlist", e)
            Result.failure(e)
        }
    }

    /**
     * Update wishlist item notes
     */
    suspend fun updateNotes(itemId: String, notes: String): Result<Unit> {
        val userId = currentUserId ?: return Result.failure(Exception("No user logged in"))

        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_WISHLIST)
                .document(itemId)
                .update("notes", notes)
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error("WishlistService", "Failed to update notes", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_WISHLIST = "wishlist"
    }
}
