package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Duration/Longevity enum - equivalent to Duration.swift
 */
@Serializable
enum class Duration(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("short")
    SHORT("short", "Corta", "Short"),

    @SerialName("moderate")
    MODERATE("moderate", "Moderada", "Moderate"),

    @SerialName("long")
    LONG("long", "Larga", "Long"),

    @SerialName("veryLong")
    VERY_LONG("veryLong", "Muy Larga", "Very Long");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): Duration? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
