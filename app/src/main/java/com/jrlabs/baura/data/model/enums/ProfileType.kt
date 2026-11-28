package com.jrlabs.baura.data.model.enums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Profile Type enum - equivalent to ProfileType in iOS
 */
@Serializable
enum class ProfileType(val value: String, val displayNameEs: String, val displayNameEn: String) {
    @SerialName("personal")
    PERSONAL("personal", "Personal", "Personal"),

    @SerialName("gift")
    GIFT("gift", "Regalo", "Gift");

    fun displayName(language: String = "es"): String {
        return if (language == "en") displayNameEn else displayNameEs
    }

    companion object {
        fun fromValue(value: String): ProfileType? {
            return entries.find { it.value.equals(value, ignoreCase = true) }
        }
    }
}
