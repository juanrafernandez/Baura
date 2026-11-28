package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Price range enum - equivalent to Price.swift
 */
@Serializable
enum class Price(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("ultraBudget")
    ULTRA_BUDGET("ultraBudget", "Ultra Económico", "Ultra Budget"),

    @SerialName("budget")
    BUDGET("budget", "Económico", "Budget"),

    @SerialName("accessible")
    ACCESSIBLE("accessible", "Accesible", "Accessible"),

    @SerialName("premium")
    PREMIUM("premium", "Premium", "Premium"),

    @SerialName("luxury")
    LUXURY("luxury", "Lujo", "Luxury");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): Price? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
