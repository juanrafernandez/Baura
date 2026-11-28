package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Origin enum - equivalent to Origin.swift
 * Region/Origin of perfume by perfumery tradition
 * DB values: european, arabian, american, asian
 */
@Serializable
enum class Origin(
    val value: String,
    val displayNameEs: String,
    val displayNameEn: String,
    val descriptionEs: String,
    val descriptionEn: String
) {
    @SerialName("european")
    EUROPEAN(
        "european",
        "Europeo",
        "European",
        "Tradición europea",
        "European tradition"
    ),

    @SerialName("american")
    AMERICAN(
        "american",
        "Americano",
        "American",
        "Tradición americana",
        "American tradition"
    ),

    @SerialName("arabian")
    ARABIAN(
        "arabian",
        "Oriental/Árabe",
        "Arabian/Oriental",
        "Tradición del Golfo y Medio Oriente",
        "Gulf and Middle East tradition"
    ),

    @SerialName("asian")
    ASIAN(
        "asian",
        "Asiático",
        "Asian",
        "Tradición asiática",
        "Asian tradition"
    );

    val imageName: String
        get() = "origin_$value"

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    fun description(language: String = "es"): String {
        return if (language == "en") descriptionEn else descriptionEs
    }

    companion object {
        fun fromValue(value: String): Origin? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }

        fun fromDisplayName(displayName: String): Origin? {
            return entries.find {
                it.displayNameEs.equals(displayName, ignoreCase = true) ||
                it.displayNameEn.equals(displayName, ignoreCase = true)
            }
        }

        fun matchesAny(region: String?, selectedOrigins: List<Origin>): Boolean {
            if (selectedOrigins.isEmpty()) return true
            if (region == null) return false
            return selectedOrigins.any { it.value.equals(region, ignoreCase = true) }
        }
    }
}
