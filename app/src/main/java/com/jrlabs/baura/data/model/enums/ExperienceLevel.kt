package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Experience Level enum - equivalent to ExperienceLevel in iOS
 */
@Serializable
enum class ExperienceLevel(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("beginner")
    BEGINNER("beginner", "Principiante", "Beginner"),

    @SerialName("intermediate")
    INTERMEDIATE("intermediate", "Intermedio", "Intermediate"),

    @SerialName("advanced")
    ADVANCED("advanced", "Avanzado", "Advanced"),

    @SerialName("expert")
    EXPERT("expert", "Experto", "Expert");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): ExperienceLevel? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
