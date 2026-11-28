package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Presence/Sillage enum - equivalent to Presence.swift
 */
@Serializable
enum class Presence(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("intimate")
    INTIMATE("intimate", "Íntimo", "Intimate"),

    @SerialName("moderate")
    MODERATE("moderate", "Moderado", "Moderate"),

    @SerialName("notable")
    NOTABLE("notable", "Notable", "Notable"),

    @SerialName("powerful")
    POWERFUL("powerful", "Potente", "Powerful");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): Presence? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
