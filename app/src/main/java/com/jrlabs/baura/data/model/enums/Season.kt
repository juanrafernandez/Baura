package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Season enum - equivalent to Season.swift
 */
@Serializable
enum class Season(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("spring")
    SPRING("spring", "Primavera", "Spring"),

    @SerialName("summer")
    SUMMER("summer", "Verano", "Summer"),

    @SerialName("fall")
    FALL("fall", "Otoño", "Fall"),

    @SerialName("winter")
    WINTER("winter", "Invierno", "Winter");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): Season? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
