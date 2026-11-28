package com.jrlabs.baura.data.model

/**
 * EvaluationStep - Types of steps available in the tried perfume evaluation onboarding
 * Equivalent to OnboardingStepType in iOS
 *
 * Each case corresponds to a stepType in Firebase (collection: questions, category: evaluation)
 * or to a local step (perceivedNotes, impressionsAndRating)
 */
enum class EvaluationStep(val stepType: String) {
    PRESENCE("presence"),           // Combination of intensity + projection
    DURATION("duration"),
    PRICE("price"),
    OCCASION("occasion"),
    SEASON("season"),
    GENDER("gender"),
    PERCEIVED_NOTES("perceivedNotes"),      // Local step: selection of perceived notes
    IMPRESSIONS_AND_RATING("impressionsAndRating");

    /**
     * Navigation title for each step
     */
    val navigationTitle: String
        get() = when (this) {
            PRESENCE -> "Presencia"
            DURATION -> "Duración"
            PRICE -> "Calidad-Precio"
            OCCASION -> "Ocasión"
            SEASON -> "Estación"
            GENDER -> "Recomendación"
            PERCEIVED_NOTES -> "Notas Percibidas"
            IMPRESSIONS_AND_RATING -> "Impresiones"
        }

    /**
     * Whether this step loads from Firebase
     */
    val isFirebaseQuestion: Boolean
        get() = when (this) {
            PERCEIVED_NOTES, IMPRESSIONS_AND_RATING -> false
            else -> true
        }

    companion object {
        fun fromStepType(stepType: String): EvaluationStep? {
            return entries.find { it.stepType == stepType }
        }
    }
}

/**
 * Context in which the onboarding is used
 */
enum class EvaluationContext {
    TRIED_PERFUME_OPINION,  // For "My Opinion" - full evaluation
    FULL_EVALUATION,        // Full evaluation - all questions
    QUICK_EVALUATION;       // Quick evaluation - only essentials

    /**
     * Steps to show according to context
     */
    val steps: List<EvaluationStep>
        get() = when (this) {
            TRIED_PERFUME_OPINION, FULL_EVALUATION -> listOf(
                EvaluationStep.PRESENCE,
                EvaluationStep.DURATION,
                EvaluationStep.PRICE,
                EvaluationStep.OCCASION,
                EvaluationStep.SEASON,
                EvaluationStep.GENDER,
                EvaluationStep.PERCEIVED_NOTES,
                EvaluationStep.IMPRESSIONS_AND_RATING
            )
            QUICK_EVALUATION -> listOf(
                EvaluationStep.PRESENCE,
                EvaluationStep.DURATION,
                EvaluationStep.IMPRESSIONS_AND_RATING
            )
        }
}

/**
 * Configuration for the reusable onboarding
 */
data class EvaluationConfiguration(
    val context: EvaluationContext,
    val steps: List<EvaluationStep>
) {
    /**
     * Initialize with a predefined context
     */
    constructor(context: EvaluationContext) : this(context, context.steps)

    /**
     * Initialize with custom steps
     */
    constructor(customSteps: List<EvaluationStep>) : this(EvaluationContext.FULL_EVALUATION, customSteps)

    /**
     * Total number of steps
     */
    val totalSteps: Int
        get() = steps.size

    /**
     * Check if a step should be shown
     */
    fun shouldShow(stepType: EvaluationStep): Boolean {
        return steps.contains(stepType)
    }

    /**
     * Get the index (1-based) of a step in the sequence
     */
    fun stepIndex(stepType: EvaluationStep): Int? {
        val index = steps.indexOf(stepType)
        return if (index >= 0) index + 1 else null
    }

    /**
     * Get the next step type
     */
    fun nextStep(currentStep: EvaluationStep): EvaluationStep? {
        val currentIndex = steps.indexOf(currentStep)
        if (currentIndex < 0 || currentIndex >= steps.lastIndex) return null
        return steps[currentIndex + 1]
    }

    /**
     * Check if it's the last step
     */
    fun isLastStep(stepType: EvaluationStep): Boolean {
        return steps.lastOrNull() == stepType
    }
}
