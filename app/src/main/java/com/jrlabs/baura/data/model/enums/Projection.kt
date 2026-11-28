package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Projection enum - equivalent to Projection.swift
 * Represents the projection/sillage level of a perfume
 */
@Serializable
enum class Projection(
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
        "Se queda muy cerca de la piel",
        "Stays very close to the skin",
        "projection_low"
    ),

    @SerialName("moderate")
    MODERATE(
        "moderate",
        "Moderada",
        "Moderate",
        "Proyección equilibrada",
        "Balanced projection",
        "projection_moderate"
    ),

    @SerialName("high")
    HIGH(
        "high",
        "Alta",
        "High",
        "Se percibe a distancia media",
        "Noticeable at medium distance",
        "projection_high"
    ),

    @SerialName("explosive")
    EXPLOSIVE(
        "explosive",
        "Explosiva",
        "Explosive",
        "Llena la habitación",
        "Fills the room",
        "projection_explosive"
    );

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    fun description(language: String = "es"): String {
        return if (language == "en") descriptionEn else descriptionEs
    }

    companion object {
        val defaultValue: Projection = MODERATE

        fun fromValue(value: String): Projection? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
