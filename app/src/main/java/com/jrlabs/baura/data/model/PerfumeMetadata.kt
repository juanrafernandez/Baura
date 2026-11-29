package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

/**
 * PerfumeMetadata - Lightweight index model
 * Equivalent to PerfumeMetadata.swift
 * Used for efficient caching and searching (~200KB vs 10MB for full Perfume list)
 *
 * NOTE: No usar @DocumentId porque algunos documentos tienen un campo 'id'
 * dentro del documento que causa conflicto. El id se asigna manualmente
 * con doc.id después de parsear.
 */
@Serializable
data class PerfumeMetadata(
    // ID se asigna manualmente desde document.id (no usar @DocumentId)
    val id: String = "",
    val name: String = "",
    val brand: String = "",
    @get:PropertyName("brandName")
    @set:PropertyName("brandName")
    var brandName: String = "",
    val key: String = "",
    val gender: String = "",
    val family: String = "",

    // Optional fields for filtering
    val subfamilies: List<String>? = null,
    @get:PropertyName("topNotes")
    @set:PropertyName("topNotes")
    var topNotes: List<String>? = null,
    @get:PropertyName("heartNotes")
    @set:PropertyName("heartNotes")
    var heartNotes: List<String>? = null,
    @get:PropertyName("baseNotes")
    @set:PropertyName("baseNotes")
    var baseNotes: List<String>? = null,

    val presence: String? = null,
    val duration: String? = null,
    @get:PropertyName("recommendedSeason")
    @set:PropertyName("recommendedSeason")
    var recommendedSeason: List<String>? = null,
    val occasion: List<String>? = null,
    @get:PropertyName("associatedPersonalities")
    @set:PropertyName("associatedPersonalities")
    var associatedPersonalities: List<String>? = null,

    val price: String? = null,
    val popularity: Double? = null,
    // Nota viva de la comunidad (Cloud Functions); empieza en `popularity` y se mueve con las opiniones
    val ratingAverage: Double? = null,
    /** Valoraciones que cuentan en la nota viva (null sin valoraciones) */
    val ratingCount: Int? = null,
    /** Votos de duración y estela de los usuarios ({"long": 3, "moderate": 1}); la ficha ya trae el valor combinado */
    val durationVotes: Map<String, Int>? = null,
    val presenceVotes: Map<String, Int>? = null,
    val year: Int? = null,
    @get:PropertyName("imageURL")
    @set:PropertyName("imageURL")
    var imageURL: String? = null,
    @get:PropertyName("marketSegment")
    @set:PropertyName("marketSegment")
    var marketSegment: String? = null,
    val region: String? = null,
    @get:PropertyName("lineType")
    @set:PropertyName("lineType")
    var lineType: String? = null,
    val collection: String? = null,

    // Timestamp for incremental sync
    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    // Se guarda en la caché local: sin él, el recálculo incremental de recomendaciones no funciona
    @kotlinx.serialization.Serializable(with = com.jrlabs.baura.data.model.serialization.TimestampSerializer::class)
    var updatedAt: Timestamp? = null
) {
    /** Nota que se muestra y ordena: la viva si ya la hay, si no la popularidad (`currentRating` en iOS) */
    val currentRating: Double?
        get() = ratingAverage ?: popularity

    /**
     * Format brand key to display name
     * "chanel" -> "Chanel", "french_avenue" -> "French Avenue"
     */
    private fun formatBrandKey(key: String): String {
        return key.replace("_", " ")
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercase() }
            }
    }

    /**
     * Convert to full Perfume model (for display purposes)
     */
    fun toPerfume(): Perfume {
        return Perfume(
            id = id,
            name = name,
            brand = brand,
            brandName = brandName.ifEmpty { formatBrandKey(brand) },
            key = key,
            gender = gender,
            family = family,
            subfamilies = subfamilies ?: emptyList(),
            topNotes = topNotes,
            heartNotes = heartNotes,
            baseNotes = baseNotes,
            presence = presence ?: "",
            duration = duration ?: "",
            recommendedSeason = recommendedSeason ?: emptyList(),
            occasion = occasion ?: emptyList(),
            associatedPersonalities = associatedPersonalities ?: emptyList(),
            price = price,
            popularity = popularity,
            ratingAverage = ratingAverage,
            ratingCount = ratingCount,
            durationVotes = durationVotes,
            presenceVotes = presenceVotes,
            year = year,
            imageURL = imageURL,
            marketSegment = marketSegment,
            region = region,
            lineType = lineType,
            collection = collection,
            updatedAt = updatedAt
        )
    }

    companion object {
        /**
         * Create from full Perfume model
         */
        fun fromPerfume(perfume: Perfume): PerfumeMetadata {
            return PerfumeMetadata(
                id = perfume.id,
                name = perfume.name,
                brand = perfume.brand,
                brandName = perfume.brandName,
                key = perfume.key,
                gender = perfume.gender ?: "",
                family = perfume.family,
                subfamilies = perfume.subfamilies,
                topNotes = perfume.topNotes,
                heartNotes = perfume.heartNotes,
                baseNotes = perfume.baseNotes,
                presence = perfume.presence,
                duration = perfume.duration,
                recommendedSeason = perfume.recommendedSeason,
                occasion = perfume.occasion,
                associatedPersonalities = perfume.associatedPersonalities,
                price = perfume.price,
                popularity = perfume.popularity,
                ratingAverage = perfume.ratingAverage,
                ratingCount = perfume.ratingCount,
                durationVotes = perfume.durationVotes,
                presenceVotes = perfume.presenceVotes,
                year = perfume.year,
                imageURL = perfume.imageURL,
                marketSegment = perfume.marketSegment,
                region = perfume.region,
                lineType = perfume.lineType,
                collection = perfume.collection,
                updatedAt = perfume.updatedAt
            )
        }
    }
}
