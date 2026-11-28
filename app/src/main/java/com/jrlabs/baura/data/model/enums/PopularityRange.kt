package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * PopularityRange enum - equivalent to PopularityRange.swift
 * Popularity ranges for filtering perfumes (0-10 scale)
 */
@Serializable
enum class PopularityRange(
    val value: String,
    val displayNameEs: String,
    val displayNameEn: String,
    val descriptionEs: String,
    val descriptionEn: String,
    val range: ClosedFloatingPointRange<Double>
) {
    @SerialName("hidden")
    HIDDEN(
        "hidden",
        "Joyas ocultas",
        "Hidden gems",
        "Perfumes poco conocidos pero interesantes",
        "Little-known but interesting perfumes",
        0.0..3.0
    ),

    @SerialName("emerging")
    EMERGING(
        "emerging",
        "Emergentes",
        "Emerging",
        "Ganando reconocimiento",
        "Gaining recognition",
        3.0..5.0
    ),

    @SerialName("popular")
    POPULAR(
        "popular",
        "Populares",
        "Popular",
        "Ampliamente conocidos",
        "Widely known",
        5.0..7.0
    ),

    @SerialName("trending")
    TRENDING(
        "trending",
        "En tendencia",
        "Trending",
        "Los más buscados actualmente",
        "Currently most sought after",
        7.0..8.5
    ),

    @SerialName("iconic")
    ICONIC(
        "iconic",
        "Icónicos",
        "Iconic",
        "Clásicos y bestsellers",
        "Classics and bestsellers",
        8.5..10.0
    );

    val imageName: String
        get() = "popularity_$value"

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    fun description(language: String = "es"): String {
        return if (language == "en") descriptionEn else descriptionEs
    }

    fun contains(popularity: Double): Boolean {
        return popularity >= range.start && popularity <= range.endInclusive
    }

    companion object {
        fun fromValue(value: String): PopularityRange? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }

        fun fromDisplayName(displayName: String): PopularityRange? {
            return entries.find {
                it.displayNameEs.equals(displayName, ignoreCase = true) ||
                it.displayNameEn.equals(displayName, ignoreCase = true)
            }
        }

        fun matchesAny(popularity: Double, selectedRanges: List<PopularityRange>): Boolean {
            if (selectedRanges.isEmpty()) return true
            return selectedRanges.any { it.contains(popularity) }
        }
    }
}
