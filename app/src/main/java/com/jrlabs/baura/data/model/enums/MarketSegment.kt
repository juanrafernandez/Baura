package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Market Segment enum - equivalent to MarketSegment.swift
 */
@Serializable
enum class MarketSegment(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("mainstream")
    MAINSTREAM("mainstream", "Mainstream", "Mainstream"),

    @SerialName("designer")
    DESIGNER("designer", "Diseñador", "Designer"),

    @SerialName("niche")
    NICHE("niche", "Nicho", "Niche"),

    @SerialName("indie")
    INDIE("indie", "Indie", "Indie");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): MarketSegment? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
