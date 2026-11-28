package com.jrlabs.baura.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/**
 * FamilyTranslations - Utility for translating olfactory family names
 * Equivalent to the family translation logic in iOS
 */
object FamilyTranslations {

    private val familyTranslations = mapOf(
        // Key -> (Spanish, English)
        "aquatic" to Pair("Acuáticos", "Aquatic"),
        "acuaticos" to Pair("Acuáticos", "Aquatic"),
        "acuático" to Pair("Acuáticos", "Aquatic"),
        "citrus" to Pair("Cítricos", "Citrus"),
        "citricos" to Pair("Cítricos", "Citrus"),
        "cítricos" to Pair("Cítricos", "Citrus"),
        "floral" to Pair("Florales", "Floral"),
        "florales" to Pair("Florales", "Floral"),
        "fruity" to Pair("Frutales", "Fruity"),
        "frutales" to Pair("Frutales", "Fruity"),
        "gourmand" to Pair("Gourmand", "Gourmand"),
        "green" to Pair("Verdes", "Green"),
        "verdes" to Pair("Verdes", "Green"),
        "oriental" to Pair("Orientales", "Oriental"),
        "orientales" to Pair("Orientales", "Oriental"),
        "spicy" to Pair("Especiados", "Spicy"),
        "especiados" to Pair("Especiados", "Spicy"),
        "woody" to Pair("Amaderados", "Woody"),
        "amaderados" to Pair("Amaderados", "Woody"),
        "aromatic" to Pair("Aromáticos", "Aromatic"),
        "aromaticos" to Pair("Aromáticos", "Aromatic"),
        "aromático" to Pair("Aromáticos", "Aromatic"),
        "chypre" to Pair("Chipre", "Chypre"),
        "chipre" to Pair("Chipre", "Chypre"),
        "fougere" to Pair("Fougère", "Fougère"),
        "fougère" to Pair("Fougère", "Fougère"),
        "leather" to Pair("Cuero", "Leather"),
        "cuero" to Pair("Cuero", "Leather"),
        "musk" to Pair("Almizcle", "Musk"),
        "almizcle" to Pair("Almizcle", "Musk"),
        "powdery" to Pair("Empolvados", "Powdery"),
        "empolvados" to Pair("Empolvados", "Powdery"),
        "tobacco" to Pair("Tabaco", "Tobacco"),
        "tabaco" to Pair("Tabaco", "Tobacco"),
        "vanilla" to Pair("Vainilla", "Vanilla"),
        "vainilla" to Pair("Vainilla", "Vanilla"),
        "amber" to Pair("Ámbar", "Amber"),
        "ambar" to Pair("Ámbar", "Amber"),
        "ámbar" to Pair("Ámbar", "Amber"),
        "balsamic" to Pair("Balsámicos", "Balsamic"),
        "balsamicos" to Pair("Balsámicos", "Balsamic"),
        "balsámicos" to Pair("Balsámicos", "Balsamic"),
        "fresh" to Pair("Frescos", "Fresh"),
        "frescos" to Pair("Frescos", "Fresh"),
        "ozonic" to Pair("Ozónicos", "Ozonic"),
        "ozonicos" to Pair("Ozónicos", "Ozonic"),
        "ozónicos" to Pair("Ozónicos", "Ozonic"),
        "sweet" to Pair("Dulces", "Sweet"),
        "dulces" to Pair("Dulces", "Sweet"),
        "warm" to Pair("Cálidos", "Warm"),
        "calidos" to Pair("Cálidos", "Warm"),
        "cálidos" to Pair("Cálidos", "Warm"),
        "earthy" to Pair("Terrosos", "Earthy"),
        "terrosos" to Pair("Terrosos", "Earthy"),
        "herbal" to Pair("Herbales", "Herbal"),
        "herbales" to Pair("Herbales", "Herbal"),
        "mineral" to Pair("Minerales", "Mineral"),
        "minerales" to Pair("Minerales", "Mineral"),
        "resinous" to Pair("Resinosos", "Resinous"),
        "resinosos" to Pair("Resinosos", "Resinous"),
        "smoky" to Pair("Ahumados", "Smoky"),
        "ahumados" to Pair("Ahumados", "Smoky")
    )

    /**
     * Get the translated family name based on locale
     * @param familyKey The family key from the database
     * @param isSpanish Whether to return Spanish (true) or English (false)
     */
    fun getTranslatedFamilyName(familyKey: String, isSpanish: Boolean): String {
        val key = familyKey.lowercase().trim()
        val translation = familyTranslations[key]

        return if (translation != null) {
            if (isSpanish) translation.first else translation.second
        } else {
            // Fallback: capitalize the key
            familyKey.replaceFirstChar { it.uppercase() }
        }
    }

    /**
     * Check if the current locale is Spanish
     */
    fun isSpanishLocale(locale: Locale): Boolean {
        return locale.language == "es"
    }
}

/**
 * Composable function to get translated family name based on current locale
 */
@Composable
fun getLocalizedFamilyName(familyKey: String): String {
    val configuration = LocalConfiguration.current
    val isSpanish = FamilyTranslations.isSpanishLocale(configuration.locales[0])
    return FamilyTranslations.getTranslatedFamilyName(familyKey, isSpanish)
}
