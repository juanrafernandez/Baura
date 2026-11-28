package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Gender enum - equivalent to Gender.swift
 */
@Serializable
enum class Gender(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("masculine")
    MASCULINE("masculine", "Masculino", "Masculine"),

    @SerialName("feminine")
    FEMININE("feminine", "Femenino", "Feminine"),

    @SerialName("unisex")
    UNISEX("unisex", "Unisex", "Unisex");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): Gender? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
