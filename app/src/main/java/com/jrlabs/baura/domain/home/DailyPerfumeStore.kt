package com.jrlabs.baura.domain.home

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Estado del perfume del día, solo en el dispositivo y por usuario. Port de DailyPerfumeStore.swift:
 * - el perfume fijado hoy: se mantiene todo el día aunque cambien los probados (si se quita uno de probados
 *   vuelve a las recomendaciones y, sin fijarlo, la rotación caería en otro perfume);
 * - el límite: tras "Ya lo conozco" o "No es para mí" entra el siguiente, hasta [PER_DAY] al día.
 *   Es un ritual corto, no una lista que se agota.
 */
@Singleton
class DailyPerfumeStore internal constructor(private val prefs: SharedPreferences) {

    @Inject
    constructor(@ApplicationContext context: Context) :
        this(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    /** Perfume fijado hoy: de qué perfil y cuál */
    data class PinnedPick(val profileId: String, val perfumeId: String)

    /** Reacciones que han pasado al siguiente perfume hoy */
    fun reactions(userId: String, today: LocalDate = LocalDate.now()): Int {
        val day = DailyPerfumePicker.dayIndex(today)
        if (prefs.getInt(REACTIONS_DAY + userId, -1) != day) return 0
        return prefs.getInt(REACTIONS_COUNT + userId, 0)
    }

    /** Ya ha visto todos los perfumes de hoy */
    fun isExhausted(userId: String, today: LocalDate = LocalDate.now()): Boolean =
        reactions(userId, today) >= PER_DAY

    fun addReaction(userId: String, today: LocalDate = LocalDate.now()): Int =
        saveReactions(reactions(userId, today) + 1, userId, today)

    /** Al deshacer una reacción */
    fun removeReaction(userId: String, today: LocalDate = LocalDate.now()): Int =
        saveReactions(maxOf(reactions(userId, today) - 1, 0), userId, today)

    fun pinnedPick(userId: String, today: LocalDate = LocalDate.now()): PinnedPick? {
        if (prefs.getInt(PICK_DAY + userId, -1) != DailyPerfumePicker.dayIndex(today)) return null
        val profileId = prefs.getString(PICK_PROFILE + userId, null) ?: return null
        val perfumeId = prefs.getString(PICK_PERFUME + userId, null) ?: return null
        return PinnedPick(profileId, perfumeId)
    }

    fun pin(pick: PinnedPick, userId: String, today: LocalDate = LocalDate.now()) {
        prefs.edit()
            .putInt(PICK_DAY + userId, DailyPerfumePicker.dayIndex(today))
            .putString(PICK_PROFILE + userId, pick.profileId)
            .putString(PICK_PERFUME + userId, pick.perfumeId)
            .apply()
    }

    /** Borra el estado de todas las cuentas (al cerrar sesión). El aviso de "No es para mí" ya visto se mantiene */
    fun clearAll() {
        val confirmed = hasConfirmedDismiss
        prefs.edit().clear().putBoolean(CONFIRMED_DISMISS, confirmed).apply()
    }

    /** El primer "No es para mí" pide confirmación; después ya no (`hasConfirmedDailyDismiss` en iOS) */
    var hasConfirmedDismiss: Boolean
        get() = prefs.getBoolean(CONFIRMED_DISMISS, false)
        set(value) = prefs.edit().putBoolean(CONFIRMED_DISMISS, value).apply()

    private fun saveReactions(count: Int, userId: String, today: LocalDate): Int {
        prefs.edit()
            .putInt(REACTIONS_DAY + userId, DailyPerfumePicker.dayIndex(today))
            .putInt(REACTIONS_COUNT + userId, count)
            .apply()
        return count
    }

    companion object {
        /** Perfumes que se pueden ver al día (el del día y los que entran al reaccionar) */
        const val PER_DAY = 3

        private const val PREFS_NAME = "daily_perfume"
        private const val REACTIONS_DAY = "dailyPerfumeReactions_day_"
        private const val REACTIONS_COUNT = "dailyPerfumeReactions_count_"
        private const val PICK_DAY = "dailyPerfumePick_day_"
        private const val PICK_PROFILE = "dailyPerfumePick_profile_"
        private const val PICK_PERFUME = "dailyPerfumePick_perfume_"
        private const val CONFIRMED_DISMISS = "hasConfirmedDailyDismiss"
    }
}
