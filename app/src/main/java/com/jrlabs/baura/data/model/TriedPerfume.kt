package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

/**
 * TriedPerfume model - equivalent to TriedPerfume.swift
 * Perfume that user has tried with their evaluation and impressions
 *
 * Path: users/{userId}/tried_perfumes/{perfumeId}
 */
@Serializable
data class TriedPerfume(
    @DocumentId
    val id: String = "",

    @get:PropertyName("perfumeId")
    @set:PropertyName("perfumeId")
    var perfumeId: String = "",

    // Rating and notes (impressions)
    val rating: Double = 0.0,
    val notes: String = "",

    // Timestamps
    @get:PropertyName("triedAt")
    @set:PropertyName("triedAt")
    @kotlinx.serialization.Transient
    var triedAt: Timestamp? = null,

    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    @kotlinx.serialization.Transient
    var updatedAt: Timestamp? = null,

    // User evaluation (from Firestore questions)
    @get:PropertyName("userPersonalities")
    @set:PropertyName("userPersonalities")
    var userPersonalities: List<String> = emptyList(),

    @get:PropertyName("userPrice")
    @set:PropertyName("userPrice")
    var userPrice: String = "",

    @get:PropertyName("userSeasons")
    @set:PropertyName("userSeasons")
    var userSeasons: List<String> = emptyList(),

    @get:PropertyName("userPresence")
    @set:PropertyName("userPresence")
    var userPresence: String? = null,

    @get:PropertyName("userDuration")
    @set:PropertyName("userDuration")
    var userDuration: String? = null,

    @get:PropertyName("userOccasions")
    @set:PropertyName("userOccasions")
    var userOccasions: List<String>? = null,

    @get:PropertyName("userGender")
    @set:PropertyName("userGender")
    var userGender: String? = null,

    // Notes perceived by the user (selected from existing notes)
    @get:PropertyName("perceivedNotes")
    @set:PropertyName("perceivedNotes")
    var perceivedNotes: List<String>? = null,

    // Notes added by user (crowdsourcing) - classified by section
    @get:PropertyName("addedTopNotes")
    @set:PropertyName("addedTopNotes")
    var addedTopNotes: List<String>? = null,

    @get:PropertyName("addedHeartNotes")
    @set:PropertyName("addedHeartNotes")
    var addedHeartNotes: List<String>? = null,

    @get:PropertyName("addedBaseNotes")
    @set:PropertyName("addedBaseNotes")
    var addedBaseNotes: List<String>? = null,

    // Legacy/Android-specific fields for backwards compatibility
    @get:PropertyName("wouldBuyAgain")
    @set:PropertyName("wouldBuyAgain")
    @Deprecated("Use rating instead")
    var wouldBuyAgain: Boolean? = null,

    @get:PropertyName("isOwned")
    @set:PropertyName("isOwned")
    var isOwned: Boolean = false,

    // Cached perfume data for quick display (deprecated - use perfume lookup)
    @get:PropertyName("perfumeName")
    @set:PropertyName("perfumeName")
    @Deprecated("Use perfume lookup instead")
    var perfumeName: String? = null,

    @get:PropertyName("perfumeBrand")
    @set:PropertyName("perfumeBrand")
    @Deprecated("Use perfume lookup instead")
    var perfumeBrand: String? = null,

    @get:PropertyName("perfumeImageURL")
    @set:PropertyName("perfumeImageURL")
    @Deprecated("Use perfume lookup instead")
    var perfumeImageURL: String? = null
) {
    /**
     * Get formatted rating string
     */
    val ratingString: String
        get() = if (rating > 0) String.format("%.1f", rating) else "-"

    /**
     * Check equality by perfumeId (same as iOS)
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TriedPerfume) return false
        return perfumeId == other.perfumeId
    }

    override fun hashCode(): Int = perfumeId.hashCode()
}
