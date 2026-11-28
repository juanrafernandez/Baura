package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * EraRange enum - equivalent to EraRange.swift
 * Era/year ranges for filtering perfumes
 */
@Serializable
enum class EraRange(
    val value: String,
    val displayNameEs: String,
    val displayNameEn: String,
    val descriptionEs: String,
    val descriptionEn: String,
    val yearRange: IntRange
) {
    @SerialName("vintage")
    VINTAGE(
        "vintage",
        "Vintage",
        "Vintage",
        "Anteriores a 1990",
        "Before 1990",
        1900..1989
    ),

    @SerialName("classic")
    CLASSIC(
        "classic",
        "Clásicos",
        "Classic",
        "De 1990 a 2005",
        "From 1990 to 2005",
        1990..2004
    ),

    @SerialName("modern")
    MODERN(
        "modern",
        "Modernos",
        "Modern",
        "De 2005 a 2015",
        "From 2005 to 2015",
        2005..2014
    ),

    @SerialName("contemporary")
    CONTEMPORARY(
        "contemporary",
        "Contemporáneos",
        "Contemporary",
        "De 2015 a 2020",
        "From 2015 to 2020",
        2015..2019
    ),

    @SerialName("recent")
    RECENT(
        "recent",
        "Recientes",
        "Recent",
        "De 2020 en adelante",
        "From 2020 onwards",
        2020..2030
    );

    val imageName: String
        get() = "era_$value"

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    fun description(language: String = "es"): String {
        return if (language == "en") descriptionEn else descriptionEs
    }

    fun contains(year: Int): Boolean {
        return yearRange.contains(year)
    }

    companion object {
        fun fromValue(value: String): EraRange? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }

        fun fromDisplayName(displayName: String): EraRange? {
            return entries.find {
                it.displayNameEs.equals(displayName, ignoreCase = true) ||
                it.displayNameEn.equals(displayName, ignoreCase = true)
            }
        }

        fun matchesAny(year: Int?, selectedRanges: List<EraRange>): Boolean {
            if (selectedRanges.isEmpty()) return true
            if (year == null) return false
            return selectedRanges.any { it.contains(year) }
        }
    }
}
