package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

/**
 * Perfume model - equivalent to Perfume.swift
 * Complete perfume data from Firestore
 */
@Serializable
data class Perfume(
    // Note: Don't use @DocumentId - ID is set manually from document.id after deserialization
    var id: String = "",
    val name: String = "",
    val brand: String = "",
    @get:PropertyName("brandName")
    @set:PropertyName("brandName")
    var brandName: String = "",
    val key: String = "",

    // Olfactory structure
    val family: String = "",
    val subfamilies: List<String> = emptyList(),
    @get:PropertyName("topNotes")
    @set:PropertyName("topNotes")
    var topNotes: List<String>? = null,
    @get:PropertyName("heartNotes")
    @set:PropertyName("heartNotes")
    var heartNotes: List<String>? = null,
    @get:PropertyName("baseNotes")
    @set:PropertyName("baseNotes")
    var baseNotes: List<String>? = null,

    // Performance (nullable - some perfumes may not have this data)
    val presence: String? = null,
    val duration: String? = null,

    // Context
    @get:PropertyName("recommendedSeason")
    @set:PropertyName("recommendedSeason")
    var recommendedSeason: List<String> = emptyList(),
    val occasion: List<String> = emptyList(),
    @get:PropertyName("associatedPersonalities")
    @set:PropertyName("associatedPersonalities")
    var associatedPersonalities: List<String> = emptyList(),

    // Metadata
    val popularity: Double? = null,
    // Valoración de la comunidad (Cloud Functions): ver PerfumeRating
    val ratingAverage: Double? = null,
    val ratingCount: Int? = null,
    val durationVotes: Map<String, Int>? = null,
    val presenceVotes: Map<String, Int>? = null,
    val year: Int? = null,
    @get:PropertyName("imageURL")
    @set:PropertyName("imageURL")
    var imageURL: String? = null,
    val gender: String = "unisex",
    val price: String? = null,
    val perfumists: List<String>? = null,

    // Market info
    @get:PropertyName("marketSegment")
    @set:PropertyName("marketSegment")
    var marketSegment: String? = null,
    val region: String? = null,
    @get:PropertyName("lineType")
    @set:PropertyName("lineType")
    var lineType: String? = null,
    val collection: String? = null,

    // Translations (multi-language support)
    val translations: Map<String, PerfumeTranslation>? = null,

    // Timestamps (handled separately for Firestore)
    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    @kotlinx.serialization.Transient
    var createdAt: Timestamp? = null,
    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    @kotlinx.serialization.Transient
    var updatedAt: Timestamp? = null
) {
    /**
     * Get localized name based on language
     */
    fun getLocalizedName(language: String = "es"): String {
        return translations?.get(language)?.name ?: name
    }

    /**
     * Get localized description based on language
     */
    fun getLocalizedDescription(language: String = "es"): String? {
        return translations?.get(language)?.description
    }

    /**
     * Get all notes combined
     */
    fun getAllNotes(): List<String> {
        return (topNotes.orEmpty() + heartNotes.orEmpty() + baseNotes.orEmpty()).distinct()
    }
}

/**
 * Perfume translation for multi-language support
 */
@Serializable
data class PerfumeTranslation(
    val name: String? = null,
    val description: String? = null
)
