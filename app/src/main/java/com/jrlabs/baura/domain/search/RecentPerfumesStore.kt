package com.jrlabs.baura.domain.search

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Últimos perfumes buscados desde Inicio. Solo en el dispositivo: es un historial de uso que no necesita
 * sincronizarse ni gastar lecturas de Firestore. Port de RecentPerfumesStore.swift.
 */
@Singleton
class RecentPerfumesStore internal constructor(private val prefs: SharedPreferences) {

    @Inject
    constructor(@ApplicationContext context: Context) :
        this(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    /** Keys de perfume, el más reciente primero */
    fun load(userId: String): List<String> =
        prefs.getString(KEY_PREFIX + userId, null)?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()

    /** Añade un perfume al principio; si ya estaba, lo sube. Mantiene como máximo [LIMIT] */
    fun add(perfumeKey: String, userId: String): List<String> {
        val updated = (listOf(perfumeKey) + load(userId).filter { it != perfumeKey }).take(LIMIT)
        prefs.edit().putString(KEY_PREFIX + userId, updated.joinToString(SEPARATOR)).apply()
        return updated
    }

    fun clear(userId: String) {
        prefs.edit().remove(KEY_PREFIX + userId).apply()
    }

    /** Borra los recientes de todas las cuentas (al cerrar sesión). El consejo ya visto no vuelve a salir */
    fun clearAll() {
        val seen = hasSeenSearchTip
        prefs.edit().clear().putBoolean(SEARCH_TIP_SEEN, seen).apply()
    }

    /** El consejo del botón de búsqueda solo se muestra la primera vez (TipKit en iOS) */
    var hasSeenSearchTip: Boolean
        get() = prefs.getBoolean(SEARCH_TIP_SEEN, false)
        set(value) = prefs.edit().putBoolean(SEARCH_TIP_SEEN, value).apply()

    companion object {
        const val LIMIT = 10
        private const val PREFS_NAME = "recent_perfume_searches"
        private const val KEY_PREFIX = "recentPerfumeSearches_"
        private const val SEARCH_TIP_SEEN = "hasSeenSearchTip"
        // Las keys del catálogo solo llevan letras, números y "_"
        private const val SEPARATOR = "\n"
    }
}
