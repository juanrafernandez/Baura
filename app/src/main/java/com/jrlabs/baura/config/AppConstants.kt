package com.jrlabs.baura.config

/**
 * AppConstants - Equivalent to AppConstants.swift
 * Constantes centralizadas de la aplicación
 * Evita magic numbers dispersos en el código
 */
object AppConstants {

    // MARK: - App Info
    object App {
        const val NAME = "Baura"
        const val BUNDLE_ID = "com.jrlabs.baura"
    }

    // MARK: - Pagination
    object Pagination {
        /** Tamaño de página para recomendaciones iniciales */
        const val DEFAULT_PAGE_SIZE = 20

        /** Tamaño de página para exploración/scroll infinito */
        const val EXPLORE_PAGE_SIZE = 50

        /** Límite de resultados en búsquedas */
        const val SEARCH_RESULTS_LIMIT = 50
    }

    // MARK: - Cache
    object Cache {
        /** Tiempo de expiración del caché de perfumes (en milisegundos) */
        const val PERFUME_CACHE_TIMEOUT = 3600000L // 1 hora

        /** Tiempo de expiración del caché de preguntas (en milisegundos) */
        const val QUESTIONS_CACHE_TIMEOUT = 86400000L // 24 horas

        /** Versión actual del caché (incrementar para forzar recarga) */
        const val CURRENT_VERSION = 2
    }

    // MARK: - Timing
    object Timing {
        /** Delay para debouncing en búsquedas (en milisegundos) */
        const val SEARCH_DEBOUNCE_DELAY = 300L

        /** Delay para mostrar indicador de carga (en milisegundos) */
        const val LOADING_INDICATOR_DELAY = 100L

        /** Duración de animaciones estándar (en milisegundos) */
        const val STANDARD_ANIMATION_DURATION = 300

        /** Duración de animaciones rápidas (en milisegundos) */
        const val FAST_ANIMATION_DURATION = 150
    }

    // MARK: - Limits
    object Limits {
        /** Número máximo de perfiles por usuario */
        const val MAX_PROFILES = 10

        /** Número máximo de perfumes en wishlist */
        const val MAX_WISHLIST_ITEMS = 100

        /** Número máximo de familias seleccionables en filtros */
        const val MAX_FAMILY_SELECTIONS = 2

        /** Longitud máxima de impresiones/comentarios */
        const val MAX_IMPRESSIONS_LENGTH = 500
    }

    // MARK: - Image Cache (Coil)
    object ImageCache {
        /** Límite de memoria para caché de imágenes (en bytes) */
        const val MEMORY_LIMIT = 50 * 1024 * 1024L // 50 MB

        /** Límite de disco para caché de imágenes (en bytes) */
        const val DISK_LIMIT = 200 * 1024 * 1024L // 200 MB
    }

    // MARK: - Firebase
    object Firebase {
        /** Nombre de la colección de usuarios */
        const val USERS_COLLECTION = "users"

        /** Nombre de la colección de perfumes */
        const val PERFUMES_COLLECTION = "perfumes"

        /** Prefijo para colecciones de preguntas por idioma */
        const val QUESTIONS_COLLECTION_PREFIX = "questions_"
    }

    // MARK: - Scoring & Recommendations
    object Scoring {
        /** Penalización para familias excluidas (reduce al 20% del score original) */
        const val EXCLUDED_FAMILY_PENALTY = 0.2

        /** Umbral mínimo de match para mostrar recomendaciones (65%) */
        const val MINIMUM_MATCH_THRESHOLD = 65.0

        /** Umbral fallback cuando hay pocos resultados (50%) */
        const val FALLBACK_MATCH_THRESHOLD = 50.0

        /** Mínimo de recomendaciones antes de usar fallback */
        const val MIN_RECOMMENDATIONS_BEFORE_FALLBACK = 20

        /** Umbral mínimo para Flow C (experto) - usa penalizaciones suaves (30%) */
        const val MINIMUM_MATCH_THRESHOLD_FLOW_C = 30.0

        /** Umbral para considerar un match como "alto" (80%) */
        const val HIGH_MATCH_THRESHOLD = 80.0

        /** Escala de normalización para scores (0-100) */
        const val NORMALIZATION_SCALE = 100.0

        /** Número de recomendaciones a mostrar en logs de debug */
        const val DEBUG_RECOMMENDATIONS_LOG_LIMIT = 20

        /** Proporción de perfumes secundarios en diversidad (25%) */
        const val SECONDARY_PERFUME_RATIO = 0.25

        /** Multiplicador para subfamilias (50% del valor base) */
        const val SUBFAMILY_MULTIPLIER = 0.5

        /** Decremento por posición en subfamilias (20% menos por cada posición) */
        const val SUBFAMILY_POSITION_DECREMENT = 0.2

        // MARK: - Flow C Soft Penalties (penalizaciones suaves en vez de exclusiones duras)
        /** Penalización suave para familia excluida en Flow C (×0.2 = -80%) */
        const val FLOW_C_EXCLUDED_FAMILY_PENALTY = 0.2
        /** Penalización suave para subfamilia excluida en Flow C (×0.4 = -60%) */
        const val FLOW_C_EXCLUDED_SUBFAMILY_PENALTY = 0.4
        /** Penalización suave para nota excluida en Flow C (×0.3 = -70%) */
        const val FLOW_C_EXCLUDED_NOTE_PENALTY = 0.3
        /** Penalización suave para precio no preferido en Flow C (×0.75 = -25%) */
        const val FLOW_C_PRICE_PENALTY = 0.75
        /** Penalización suave para segmento no preferido en Flow C (×0.85 = -15%) */
        const val FLOW_C_SEGMENT_PENALTY = 0.85
        /** Penalización suave para lineType no preferido en Flow C (×0.9 = -10%) */
        const val FLOW_C_LINETYPE_PENALTY = 0.9
        /** Penalización suave para era no preferida en Flow C (×0.8 = -20%) */
        const val FLOW_C_ERA_PENALTY = 0.8
        /** Penalización suave para región no preferida en Flow C (×0.85 = -15%) */
        const val FLOW_C_REGION_PENALTY = 0.85
    }
}

/**
 * Estado unificado de carga para ViewModels
 * Evita múltiples propiedades de tipo Boolean (isLoading, isLoadingX, etc.)
 */
sealed class LoadingState {
    /** Estado inicial, sin actividad */
    data object Idle : LoadingState()

    /** Cargando datos */
    data object Loading : LoadingState()

    /** Cargando con mensaje específico */
    data class LoadingWithMessage(val message: String) : LoadingState()

    /** Carga completada exitosamente */
    data object Loaded : LoadingState()

    /** Error durante la carga */
    data class Error(val message: String) : LoadingState()

    /** Indica si está en proceso de carga */
    val isLoading: Boolean
        get() = this is Loading || this is LoadingWithMessage

    /** Indica si hubo un error */
    val hasError: Boolean
        get() = this is Error

    /** Mensaje de error si existe */
    val errorMessage: String?
        get() = (this as? Error)?.message
}

/**
 * Categorías de match para recomendaciones
 */
enum class MatchCategory {
    /** Score >= 80% */
    HIGH,

    /** Score >= 60% */
    MEDIUM,

    /** Score < 60% */
    LOW;

    companion object {
        fun from(score: Double): MatchCategory {
            return when {
                score >= AppConstants.Scoring.HIGH_MATCH_THRESHOLD -> HIGH
                score >= AppConstants.Scoring.MINIMUM_MATCH_THRESHOLD -> MEDIUM
                else -> LOW
            }
        }
    }
}
