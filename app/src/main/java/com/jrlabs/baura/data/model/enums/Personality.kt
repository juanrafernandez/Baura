package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Personality enum - equivalent to Personality.swift
 */
@Serializable
enum class Personality(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("elegant")
    ELEGANT("elegant", "Elegante", "Elegant"),

    @SerialName("romantic")
    ROMANTIC("romantic", "Romántico", "Romantic"),

    @SerialName("adventurous")
    ADVENTUROUS("adventurous", "Aventurero", "Adventurous"),

    @SerialName("creative")
    CREATIVE("creative", "Creativo", "Creative"),

    @SerialName("passionate")
    PASSIONATE("passionate", "Apasionado", "Passionate"),

    @SerialName("mysterious")
    MYSTERIOUS("mysterious", "Misterioso", "Mysterious"),

    @SerialName("fun")
    FUN("fun", "Divertido", "Fun"),

    @SerialName("confident")
    CONFIDENT("confident", "Seguro", "Confident"),

    @SerialName("relaxed")
    RELAXED("relaxed", "Relajado", "Relaxed"),

    @SerialName("dynamic")
    DYNAMIC("dynamic", "Dinámico", "Dynamic");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): Personality? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
