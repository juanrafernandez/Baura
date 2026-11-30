package com.jrlabs.baura.ui.screens.explore

/** Reglas de los filtros de Explorar que deben coincidir con iOS (ExploreTabView.swift) */
object ExploreFilterRules {

    /** Espera tras la última letra antes de filtrar (250 ms en iOS) */
    const val SEARCH_DEBOUNCE_MS = 250L

    /**
     * Estaciones que se pueden elegir: sin "todo el año" ni "ninguna", que no tenían traducción y salían tal
     * cual (`Season.filterableSeasons` en iOS)
     */
    val SEASON_OPTIONS = listOf("spring", "summer", "autumn", "winter")

    /** Valores de estela del catálogo ("overwhelming" se fusionó con "powerful": `Presence.filterableCases`) */
    val PRESENCE_OPTIONS = listOf("intimate", "moderate", "notable", "powerful")

    /** Estación del catálogo para los perfumes de todo el año */
    private const val ALL_YEAR = "all"

    /** Sin estaciones elegidas encaja todo; un perfume de todo el año encaja con cualquier estación */
    fun matchesSeason(perfumeSeasons: List<String>?, selected: List<String>): Boolean {
        if (selected.isEmpty()) return true
        val seasons = perfumeSeasons.orEmpty()
        return ALL_YEAR in seasons || seasons.any { it in selected }
    }
}
