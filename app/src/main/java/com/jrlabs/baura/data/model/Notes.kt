package com.jrlabs.baura.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

/**
 * Note model - Aromatic note
 * Equivalent to Notes.swift
 */
@Serializable
data class Note(
    @DocumentId
    val id: String = "",
    val name: String = "",
    val key: String = "",
    val category: String? = null, // top, heart, base
    val family: String? = null,
    val description: String? = null,
    @get:PropertyName("imageURL")
    @set:PropertyName("imageURL")
    var imageURL: String? = null,
    @get:PropertyName("perfumeCount")
    @set:PropertyName("perfumeCount")
    var perfumeCount: Int = 0,
    val translations: Map<String, NoteTranslation>? = null
) {
    /**
     * Get localized name
     */
    fun getLocalizedName(language: String = "es"): String {
        return translations?.get(language)?.name ?: name
    }

    /**
     * Get localized description
     */
    fun getLocalizedDescription(language: String = "es"): String? {
        return translations?.get(language)?.description ?: description
    }
}

/**
 * Note translation
 */
@Serializable
data class NoteTranslation(
    val name: String? = null,
    val description: String? = null
)
