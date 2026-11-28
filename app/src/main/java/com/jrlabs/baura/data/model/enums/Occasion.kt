package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Occasion enum - equivalent to Occasion.swift
 */
@Serializable
enum class Occasion(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("daily")
    DAILY("daily", "Diario", "Daily"),

    @SerialName("evening")
    EVENING("evening", "Noche", "Evening"),

    @SerialName("formal")
    FORMAL("formal", "Formal", "Formal"),

    @SerialName("casual")
    CASUAL("casual", "Casual", "Casual"),

    @SerialName("sport")
    SPORT("sport", "Deporte", "Sport");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): Occasion? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
