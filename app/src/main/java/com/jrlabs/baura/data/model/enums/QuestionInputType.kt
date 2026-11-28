package com.jrlabs.baura.data.model.enums

/**
 * QuestionInputType - Defines how each question captures user input
 * Equivalent to QuestionInputType.swift
 *
 * Determines:
 * - UI component to render
 * - Selection behavior (single vs multiple)
 * - Whether it contributes to profile scoring
 */
enum class QuestionInputType(val rawValue: String) {
    // Selection Types
    SINGLE_CHOICE("single_choice"),
    MULTIPLE_CHOICE("multiple_choice"),
    ROUTING("routing"),

    // Autocomplete Types
    AUTOCOMPLETE_NOTES("autocomplete_notes"),
    AUTOCOMPLETE_BRANDS("autocomplete_brands"),
    AUTOCOMPLETE_PERFUMES("autocomplete_perfumes"),

    // Input Types
    TEXT_INPUT("text_input"),
    MI_OPINION("mi_opinion");

    /**
     * Whether this type uses autocomplete functionality
     */
    val isAutocomplete: Boolean
        get() = this in listOf(AUTOCOMPLETE_NOTES, AUTOCOMPLETE_BRANDS, AUTOCOMPLETE_PERFUMES)

    /**
     * Whether this type allows multiple selections
     */
    val allowsMultipleSelection: Boolean
        get() = this in listOf(MULTIPLE_CHOICE, AUTOCOMPLETE_NOTES, AUTOCOMPLETE_BRANDS, AUTOCOMPLETE_PERFUMES)

    /**
     * Whether this type contributes to profile scoring
     * Routing questions don't contribute to the profile
     */
    val contributesToProfile: Boolean
        get() = this != ROUTING

    companion object {
        /**
         * Get QuestionInputType from string value
         * Maps both questionType and stepType fields
         */
        fun fromString(value: String?): QuestionInputType {
            if (value == null) return SINGLE_CHOICE

            return when (value.lowercase()) {
                "single_choice", "single" -> SINGLE_CHOICE
                "multiple_choice", "multiple" -> MULTIPLE_CHOICE
                "routing" -> ROUTING
                "autocomplete_notes", "notes" -> AUTOCOMPLETE_NOTES
                "autocomplete_brands", "brands" -> AUTOCOMPLETE_BRANDS
                "autocomplete_perfumes", "perfumes" -> AUTOCOMPLETE_PERFUMES
                "text_input", "text" -> TEXT_INPUT
                "mi_opinion", "opinion" -> MI_OPINION
                else -> SINGLE_CHOICE
            }
        }
    }
}
