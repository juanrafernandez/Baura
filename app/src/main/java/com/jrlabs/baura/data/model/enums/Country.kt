package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Country enum - equivalent to Country.swift
 * Represents countries for user profiles and perfume origins
 */
@Serializable
enum class Country(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("usa")
    USA("usa", "Estados Unidos", "United States"),

    @SerialName("spain")
    SPAIN("spain", "España", "Spain"),

    @SerialName("france")
    FRANCE("france", "Francia", "France"),

    @SerialName("germany")
    GERMANY("germany", "Alemania", "Germany"),

    @SerialName("italy")
    ITALY("italy", "Italia", "Italy"),

    @SerialName("uk")
    UK("uk", "Reino Unido", "United Kingdom"),

    @SerialName("canada")
    CANADA("canada", "Canadá", "Canada"),

    @SerialName("australia")
    AUSTRALIA("australia", "Australia", "Australia"),

    @SerialName("india")
    INDIA("india", "India", "India"),

    @SerialName("japan")
    JAPAN("japan", "Japón", "Japan"),

    @SerialName("china")
    CHINA("china", "China", "China"),

    @SerialName("mexico")
    MEXICO("mexico", "México", "Mexico"),

    @SerialName("brazil")
    BRAZIL("brazil", "Brasil", "Brazil"),

    @SerialName("argentina")
    ARGENTINA("argentina", "Argentina", "Argentina"),

    @SerialName("south_korea")
    SOUTH_KOREA("south_korea", "Corea del Sur", "South Korea"),

    @SerialName("south_africa")
    SOUTH_AFRICA("south_africa", "Sudáfrica", "South Africa"),

    @SerialName("russia")
    RUSSIA("russia", "Rusia", "Russia"),

    @SerialName("saudi_arabia")
    SAUDI_ARABIA("saudi_arabia", "Arabia Saudita", "Saudi Arabia"),

    @SerialName("uae")
    UAE("uae", "Emiratos Árabes Unidos", "United Arab Emirates"),

    @SerialName("egypt")
    EGYPT("egypt", "Egipto", "Egypt"),

    @SerialName("nigeria")
    NIGERIA("nigeria", "Nigeria", "Nigeria"),

    @SerialName("singapore")
    SINGAPORE("singapore", "Singapur", "Singapore"),

    @SerialName("new_zealand")
    NEW_ZEALAND("new_zealand", "Nueva Zelanda", "New Zealand"),

    @SerialName("sweden")
    SWEDEN("sweden", "Suecia", "Sweden"),

    @SerialName("norway")
    NORWAY("norway", "Noruega", "Norway"),

    @SerialName("denmark")
    DENMARK("denmark", "Dinamarca", "Denmark"),

    @SerialName("switzerland")
    SWITZERLAND("switzerland", "Suiza", "Switzerland"),

    @SerialName("portugal")
    PORTUGAL("portugal", "Portugal", "Portugal"),

    @SerialName("netherlands")
    NETHERLANDS("netherlands", "Países Bajos", "Netherlands"),

    @SerialName("belgium")
    BELGIUM("belgium", "Bélgica", "Belgium"),

    @SerialName("greece")
    GREECE("greece", "Grecia", "Greece"),

    @SerialName("turkey")
    TURKEY("turkey", "Turquía", "Turkey");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): Country? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
