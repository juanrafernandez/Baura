package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * LineType enum - equivalent to LineType.swift
 * Type of perfume line/collection
 * DB values: mainline, exclusive, private, limited
 */
@Serializable
enum class LineType(
    val value: String,
    val displayNameEs: String,
    val displayNameEn: String,
    val badgeTextEs: String?,
    val badgeTextEn: String?,
    val badgeIcon: String?
) {
    @SerialName("mainline")
    MAINLINE(
        "mainline",
        "Línea Principal",
        "Mainline",
        null,
        null,
        null
    ),

    @SerialName("exclusive")
    EXCLUSIVE(
        "exclusive",
        "Colección Exclusiva",
        "Exclusive Collection",
        "Exclusiva",
        "Exclusive",
        "star.fill"
    ),

    @SerialName("private")
    PRIVATE_COLLECTION(
        "private",
        "Colección Privada",
        "Private Collection",
        "Privada",
        "Private",
        "lock.fill"
    ),

    @SerialName("limited")
    LIMITED(
        "limited",
        "Edición Limitada",
        "Limited Edition",
        "Limitada",
        "Limited",
        "hourglass"
    );

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    fun badgeText(language: String = "es"): String? {
        return if (language == "en") badgeTextEn else badgeTextEs
    }

    companion object {
        fun fromValue(value: String): LineType? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
