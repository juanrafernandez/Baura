package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Intensity enum - equivalent to Intensity.swift
 * Represents the intensity level of a perfume
 */
@Serializable
enum class Intensity(
    val value: String,
    val displayNameEs: String,
    val displayNameEn: String,
    val descriptionEs: String,
    val descriptionEn: String,
    val imageName: String
) {
    @SerialName("low")
    LOW(
        "low",
        "Baja",
        "Low",
        "Perfume muy suave, ideal para uso diario",
        "Very soft perfume, ideal for daily use",
        "intensity_low"
    ),

    @SerialName("medium")
    MEDIUM(
        "medium",
        "Media",
        "Medium",
        "Intensidad equilibrada",
        "Balanced intensity",
        "intensity_medium"
    ),

    @SerialName("high")
    HIGH(
        "high",
        "Alta",
        "High",
        "Perfume potente y duradero",
        "Powerful and long-lasting perfume",
        "intensity_high"
    ),

    @SerialName("very_high")
    VERY_HIGH(
        "very_high",
        "Muy Alta",
        "Very High",
        "Intensidad máxima, usar con moderación",
        "Maximum intensity, use sparingly",
        "intensity_very_high"
    );

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    fun description(language: String = "es"): String {
        return if (language == "en") descriptionEn else descriptionEs
    }

    companion object {
        fun fromValue(value: String): Intensity? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
